#!/bin/bash
# Builds CompactControls.apk (a mutable, code-free resource overlay for Spotify) into build/
# Needs the Android SDK with build-tools 34.0.0 and platform android-34. Signs with the local debug key.
set -euo pipefail
cd "$(dirname "$0")"
SDK="${ANDROID_HOME:-$HOME/Library/Android/sdk}"
BT="$SDK/build-tools/34.0.0"
export JAVA_HOME="${JAVA_HOME:-/Library/Java/JavaVirtualMachines/temurin-17.jdk/Contents/Home}"
mkdir -p build
"$BT/aapt2" compile --dir res -o build/res.zip
"$BT/aapt2" link -o build/unsigned.apk --manifest AndroidManifest.xml \
  -I "$SDK/platforms/android-34/android.jar" build/res.zip
"$BT/zipalign" -f 4 build/unsigned.apk build/aligned.apk
"$BT/apksigner" sign --ks "$HOME/.android/debug.keystore" --ks-pass pass:android \
  --out build/CompactControls.apk build/aligned.apk
rm -f build/unsigned.apk build/aligned.apk build/res.zip build/*.idsig
shasum -a 256 build/CompactControls.apk
