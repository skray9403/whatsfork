#!/usr/bin/env bash
set -euo pipefail

# Build arm64-v8a and armeabi-v7a shared libraries for Android via cargo-ndk
OUT_DIR="../app/src/main/jniLibs"
mkdir -p "$OUT_DIR"

cargo ndk \
  -t arm64-v8a \
  -t armeabi-v7a \
  --platform 29 \
  -o "$OUT_DIR" \
  build --release

echo "Built libwhatsfork_bridge.so into $OUT_DIR"
