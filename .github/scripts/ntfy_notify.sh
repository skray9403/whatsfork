#!/usr/bin/env bash
# Shared ntfy.sh publisher for GitHub Developer Command Centre.
# Reads all inputs from environment variables to prevent shell injection and
# avoid exposing secrets in process arguments or workflow logs.
set -euo pipefail

NTFY_SERVER="${NTFY_SERVER:-https://ntfy.sh}"
NTFY_SERVER="${NTFY_SERVER%/}"
NTFY_TOPIC="${NTFY_TOPIC:-}"
NTFY_TOKEN="${NTFY_TOKEN:-}"
NTFY_TITLE="${NTFY_TITLE:-GitHub Notification}"
NTFY_MESSAGE="${NTFY_MESSAGE:-}"
NTFY_PRIORITY="${NTFY_PRIORITY:-3}"
NTFY_TAGS="${NTFY_TAGS:-}"
NTFY_CLICK="${NTFY_CLICK:-}"
NTFY_ACTIONS="${NTFY_ACTIONS:-}"
NTFY_DRY_RUN="${NTFY_DRY_RUN:-false}"
NTFY_STRICT="${NTFY_STRICT:-false}"

sanitize_header() {
  local val="${1:-}"
  # Replace newlines/carriage returns/tabs with single spaces and strip control chars
  val="$(printf '%s' "$val" | tr '\r\n\t' '   ' | tr -cd '\040-\176' | sed -E 's/  +/ /g; s/^ //; s/ $//')"
  printf '%s' "$val"
}

truncate_str() {
  local val="${1:-}"
  local max_len="${2:-120}"
  if [ "${#val}" -gt "$max_len" ]; then
    printf '%s...' "${val:0:$((max_len - 3))}"
  else
    printf '%s' "$val"
  fi
}

# Validate priority (must be 1-5)
case "$NTFY_PRIORITY" in
  1|2|3|4|5) ;;
  *) NTFY_PRIORITY="3" ;;
esac

TITLE_CLEAN="$(truncate_str "$(sanitize_header "$NTFY_TITLE")" 120)"
TAGS_CLEAN="$(sanitize_header "$NTFY_TAGS")"
CLICK_CLEAN="$(sanitize_header "$NTFY_CLICK")"
ACTIONS_CLEAN="$(sanitize_header "$NTFY_ACTIONS")"

if [ -z "$NTFY_MESSAGE" ]; then
  NTFY_MESSAGE="$TITLE_CLEAN"
fi

# Cap message body length to keep mobile notifications concise
if [ "${#NTFY_MESSAGE}" -gt 2000 ]; then
  NTFY_MESSAGE="${NTFY_MESSAGE:0:1997}..."
fi

if [ "$NTFY_DRY_RUN" = "true" ]; then
  echo "[ntfy dry-run] Server: ${NTFY_SERVER}"
  echo "[ntfy dry-run] Topic configured: $([ -n "$NTFY_TOPIC" ] && echo yes || echo no)"
  echo "[ntfy dry-run] Token configured: $([ -n "$NTFY_TOKEN" ] && echo yes || echo no)"
  echo "[ntfy dry-run] Title: ${TITLE_CLEAN}"
  echo "[ntfy dry-run] Priority: ${NTFY_PRIORITY}"
  [ -n "$TAGS_CLEAN" ] && echo "[ntfy dry-run] Tags: ${TAGS_CLEAN}"
  [ -n "$CLICK_CLEAN" ] && echo "[ntfy dry-run] Click: ${CLICK_CLEAN}"
  [ -n "$ACTIONS_CLEAN" ] && echo "[ntfy dry-run] Actions: ${ACTIONS_CLEAN}"
  echo "[ntfy dry-run] Body:"
  printf '%s\n' "$NTFY_MESSAGE"
  exit 0
fi

if [ -z "$NTFY_TOPIC" ]; then
  echo "::notice::NTFY_TOPIC secret is not configured; skipping ntfy notification."
  exit 0
fi

# Ensure topic contains no whitespace or path traversal characters
TOPIC_CLEAN="$(printf '%s' "$NTFY_TOPIC" | tr -d '[:space:]')"
if [ -z "$TOPIC_CLEAN" ] || [[ "$TOPIC_CLEAN" == *"/"* ]]; then
  echo "::warning::NTFY_TOPIC contains invalid characters; skipping ntfy notification."
  exit 0
fi

# Build curl config via temporary file (chmod 600) so secrets never appear in argv/ps
CURL_CFG="$(mktemp)"
BODY_FILE="$(mktemp)"
trap 'rm -f "$CURL_CFG" "$BODY_FILE"' EXIT
chmod 600 "$CURL_CFG" "$BODY_FILE"

printf '%s' "$NTFY_MESSAGE" > "$BODY_FILE"

{
  printf 'url = "%s/%s"\n' "$NTFY_SERVER" "$TOPIC_CLEAN"
  printf 'request = "POST"\n'
  printf 'header = "Title: %s"\n' "${TITLE_CLEAN//\"/\\\"}"
  printf 'header = "Priority: %s"\n' "$NTFY_PRIORITY"
  if [ -n "$TAGS_CLEAN" ]; then
    printf 'header = "Tags: %s"\n' "${TAGS_CLEAN//\"/\\\"}"
  fi
  if [ -n "$CLICK_CLEAN" ]; then
    printf 'header = "Click: %s"\n' "${CLICK_CLEAN//\"/\\\"}"
  fi
  if [ -n "$ACTIONS_CLEAN" ]; then
    printf 'header = "Actions: %s"\n' "${ACTIONS_CLEAN//\"/\\\"}"
  fi
  if [ -n "$NTFY_TOKEN" ]; then
    printf 'header = "Authorization: Bearer %s"\n' "${NTFY_TOKEN//\"/\\\"}"
  fi
} > "$CURL_CFG"

set +e
curl --fail --silent --show-error \
  --connect-timeout 10 \
  --max-time 20 \
  --retry 3 \
  --retry-delay 2 \
  --config "$CURL_CFG" \
  --data-binary "@${BODY_FILE}" \
  > /dev/null
CURL_EXIT=$?
set -e

if [ "$CURL_EXIT" -ne 0 ]; then
  echo "::warning::Failed to deliver ntfy notification (curl exit ${CURL_EXIT})."
  if [ "$NTFY_STRICT" = "true" ]; then
    exit "$CURL_EXIT"
  fi
  exit 0
fi

echo "ntfy notification delivered successfully."
