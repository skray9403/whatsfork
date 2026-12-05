#!/usr/bin/env bash
# Discovers, validates, checksums, and publishes installable APKs from a trusted
# default-branch CI run to the persistent rolling `ci-latest` GitHub Release.
set -euo pipefail

ARTIFACT_DIR="${ARTIFACT_DIR:-downloaded-apks}"
REPO_FULL_NAME="${REPO_FULL_NAME:-${GITHUB_REPOSITORY:-}}"
REPO_NAME="${REPO_NAME:-${REPO_FULL_NAME##*/}}"
COMMIT_SHA="${COMMIT_SHA:-unknown}"
SHORT_SHA="${COMMIT_SHA:0:7}"
RUN_NUMBER="${RUN_NUMBER:-0}"
RUN_URL="${RUN_URL:-}"
BRANCH="${BRANCH:-main}"
RELEASE_TAG="ci-latest"
RELEASE_TITLE="Latest CI Build"
GITHUB_OUTPUT="${GITHUB_OUTPUT:-/dev/null}"

write_output() {
  printf '%s=%s\n' "$1" "$2" >> "$GITHUB_OUTPUT"
}

fail_publish() {
  local reason="$1"
  local detail="$2"
  echo "::warning::APK release publish failed (${reason}): ${detail}"
  write_output "published" "false"
  write_output "failure_reason" "$reason"
  write_output "failure_detail" "$detail"
  exit 1
}

if [ -z "$REPO_FULL_NAME" ] || [ -z "$REPO_NAME" ]; then
  fail_publish "config_error" "REPO_FULL_NAME is not set"
fi

if [ ! -d "$ARTIFACT_DIR" ]; then
  fail_publish "apk_missing" "Artifact directory '${ARTIFACT_DIR}' does not exist"
fi

# Discover installable APKs while excluding test APKs, intermediates, and ABI/density splits
mapfile -t ALL_APKS < <(find "$ARTIFACT_DIR" -type f -name '*.apk' | sort)
if [ "${#ALL_APKS[@]}" -eq 0 ]; then
  fail_publish "apk_missing" "No .apk files found in '${ARTIFACT_DIR}'"
fi

CANDIDATE_APKS=()
UNIVERSAL_APKS=()
for apk in "${ALL_APKS[@]}"; do
  base="$(basename "$apk")"
  lower="$(printf '%s' "$base" | tr '[:upper:]' '[:lower:]')"
  # Exclude test APKs and unsigned/unaligned intermediates
  if [[ "$lower" == *"androidtest"* ]] || [[ "$lower" == *"-test"* ]] || [[ "$lower" == *"unsigned"* ]] || [[ "$lower" == *"unaligned"* ]]; then
    continue
  fi
  # Exclude individual split APKs unless explicitly universal
  if [[ "$lower" == *"universal"* ]]; then
    UNIVERSAL_APKS+=("$apk")
    continue
  fi
  if [[ "$lower" =~ (armeabi|arm64-v8a|x86_64|x86|mdpi|hdpi|xhdpi|xxhdpi|xxxhdpi) ]]; then
    continue
  fi
  CANDIDATE_APKS+=("$apk")
done

if [ "${#UNIVERSAL_APKS[@]}" -gt 0 ]; then
  SELECTED_APKS=("${UNIVERSAL_APKS[@]}")
else
  SELECTED_APKS=("${CANDIDATE_APKS[@]}")
fi

if [ "${#SELECTED_APKS[@]}" -eq 0 ]; then
  fail_publish "apk_missing" "No standalone installable APK found (only test, intermediate, or split APKs present)"
fi

STAGE_DIR="$(mktemp -d)"
trap 'rm -rf "$STAGE_DIR"' EXIT

REPO_SLUG="$(printf '%s' "$REPO_NAME" | tr '[:upper:]' '[:lower:]' | tr -cd 'a-z0-9._-')"
UPLOAD_FILES=()
VARIANT_LIST=()
ACTION_PARTS=()
CHECKSUM_LINES=""
PRIMARY_APK_URL=""
APK_COUNT=0

for apk in "${SELECTED_APKS[@]}"; do
  # Basic validation: file size > 100KB and valid APK zip containing AndroidManifest.xml
  size_bytes="$(stat -c%s "$apk" 2>/dev/null || stat -f%z "$apk")"
  if [ "$size_bytes" -lt 102400 ]; then
    fail_publish "apk_invalid" "APK $(basename "$apk") is unexpectedly small (${size_bytes} bytes)"
  fi
  if ! python3 - "$apk" << 'PYEOF'
import sys, zipfile
path = sys.argv[1]
with zipfile.ZipFile(path, 'r') as zf:
    names = set(zf.namelist())
    if 'AndroidManifest.xml' not in names:
        sys.exit(2)
    has_sig = any(n.startswith('META-INF/') and (n.endswith('.RSA') or n.endswith('.DSA') or n.endswith('.EC') or n == 'META-INF/MANIFEST.MF') for n in names) or (b'APK Sig Block 42' in open(path, 'rb').read())
    if not has_sig:
        sys.exit(3)
PYEOF
  then
    fail_publish "apk_invalid" "APK $(basename "$apk") failed ZIP/AndroidManifest/signature integrity check"
  fi

  base="$(basename "$apk" .apk)"
  lower="$(printf '%s' "$base" | tr '[:upper:]' '[:lower:]')"
  if [[ "$lower" == *"release"* ]]; then
    variant_slug="release"
    variant_label="Release"
  elif [[ "$lower" == *"debug"* ]]; then
    variant_slug="debug"
    variant_label="Debug"
  else
    variant_slug="$(printf '%s' "$lower" | sed -E 's/^app-//; s/[^a-z0-9._-]+/-/g')"
    [ -z "$variant_slug" ] && variant_slug="app"
    variant_label="$(printf '%s' "$variant_slug" | awk '{print toupper(substr($0,1,1)) substr($0,2)}')"
  fi

  dest_name="${REPO_SLUG}-${variant_slug}.apk"
  dest_path="${STAGE_DIR}/${dest_name}"
  cp "$apk" "$dest_path"

  sha256_val="$(sha256sum "$dest_path" | awk '{print $1}')"
  printf '%s  %s\n' "$sha256_val" "$dest_name" > "${dest_path}.sha256"

  UPLOAD_FILES+=("$dest_path" "${dest_path}.sha256")
  VARIANT_LIST+=("$variant_label")
  APK_COUNT=$((APK_COUNT + 1))

  direct_url="https://github.com/${REPO_FULL_NAME}/releases/download/${RELEASE_TAG}/${dest_name}"
  if [ -z "$PRIMARY_APK_URL" ]; then
    PRIMARY_APK_URL="$direct_url"
  fi
  if [ "${#SELECTED_APKS[@]}" -eq 1 ]; then
    ACTION_PARTS+=("view, Download APK, ${direct_url}")
  else
    ACTION_PARTS+=("view, Download ${variant_label} APK, ${direct_url}")
  fi

  size_mb="$(awk "BEGIN {printf \"%.1f MB\", ${size_bytes}/1048576}")"
  CHECKSUM_LINES+="- \`${dest_name}\` (${variant_label}, ${size_mb}) — SHA-256: \`${sha256_val}\`"$'\n'
done

RELEASE_URL="https://github.com/${REPO_FULL_NAME}/releases/tag/${RELEASE_TAG}"
BUILD_TIME_UTC="$(date -u '+%Y-%m-%d %H:%M:%S UTC')"
NOTES_FILE="${STAGE_DIR}/release-notes.md"
cat > "$NOTES_FILE" << EOF
Rolling CI prerelease automatically updated from \`${BRANCH}\`.

- **Commit:** \`${SHORT_SHA}\`
- **Workflow Run:** [#${RUN_NUMBER}](${RUN_URL})
- **Updated:** ${BUILD_TIME_UTC}

### Installable APKs & SHA-256 Checksums
${CHECKSUM_LINES}
EOF

# Create rolling release if it does not yet exist; otherwise update metadata
if gh release view "$RELEASE_TAG" --repo "$REPO_FULL_NAME" > /dev/null 2>&1; then
  if ! gh release edit "$RELEASE_TAG" \
    --repo "$REPO_FULL_NAME" \
    --title "$RELEASE_TITLE" \
    --prerelease \
    --latest=false \
    --notes-file "$NOTES_FILE"; then
    fail_publish "release_upload_failed" "Failed to update existing ${RELEASE_TAG} release metadata"
  fi
else
  if ! gh release create "$RELEASE_TAG" \
    --repo "$REPO_FULL_NAME" \
    --target "$BRANCH" \
    --title "$RELEASE_TITLE" \
    --prerelease \
    --latest=false \
    --notes-file "$NOTES_FILE"; then
    fail_publish "release_upload_failed" "Failed to create ${RELEASE_TAG} release"
  fi
fi

# Upload APKs and SHA-256 checksums, replacing any previous same-name assets
if ! gh release upload "$RELEASE_TAG" "${UPLOAD_FILES[@]}" \
  --repo "$REPO_FULL_NAME" \
  --clobber; then
  fail_publish "release_upload_failed" "Failed to upload APK assets to ${RELEASE_TAG}"
fi

# Verify primary asset is listed on the release
PRIMARY_ASSET_NAME="${PRIMARY_APK_URL##*/}"
if ! gh release view "$RELEASE_TAG" --repo "$REPO_FULL_NAME" --json assets --jq '.assets[].name' | grep -Fxq "$PRIMARY_ASSET_NAME"; then
  fail_publish "release_upload_failed" "Uploaded asset '${PRIMARY_ASSET_NAME}' was not found on release '${RELEASE_TAG}'"
fi

VARIANTS_JOINED="$(IFS=', '; echo "${VARIANT_LIST[*]}")"
ACTIONS_JOINED=""
for part in "${ACTION_PARTS[@]}"; do
  if [ -n "$ACTIONS_JOINED" ]; then
    ACTIONS_JOINED+="; "
  fi
  ACTIONS_JOINED+="$part"
done

write_output "published" "true"
write_output "apk_count" "$APK_COUNT"
write_output "apk_variants" "$VARIANTS_JOINED"
write_output "apk_actions" "$ACTIONS_JOINED"
write_output "apk_primary_url" "$PRIMARY_APK_URL"
write_output "release_url" "$RELEASE_URL"

echo "Published ${APK_COUNT} APK(s) (${VARIANTS_JOINED}) to ${RELEASE_URL}"
