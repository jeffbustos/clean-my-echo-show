#!/bin/bash
# Builds SpaceBlackGestures.apk (a static, code-free resource overlay for the framework) into build/
# Needs the Android SDK with build-tools 34.0.0 and platform android-34. Signs with the local
# debug key: preinstalled /product overlays don't need the platform key.
set -euo pipefail
cd "$(dirname "$0")"
SDK="${ANDROID_HOME:-$HOME/Library/Android/sdk}"
BT="$SDK/build-tools/34.0.0"
mkdir -p build
"$BT/aapt2" compile --dir res -o build/res.zip
"$BT/aapt2" link -o build/unsigned.apk --manifest AndroidManifest.xml \
  -I "$SDK/platforms/android-34/android.jar" build/res.zip
"$BT/zipalign" -f -p 4 build/unsigned.apk build/aligned.apk
"$BT/apksigner" sign --ks "$HOME/.android/debug.keystore" --ks-pass pass:android \
  --out build/SpaceBlackGestures.apk build/aligned.apk
rm -f build/unsigned.apk build/aligned.apk build/res.zip build/*.idsig
shasum -a 256 build/SpaceBlackGestures.apk
