#!/bin/bash
# Builds MSNCards.apk (a mutable resource overlay for the Microsoft Start / MSN app) into build/
#   build.sh /path/to/com.microsoft.amp.apps.bingnews.apk /path/to/framework-res.apk
# The overlay's layout is generated from the app's own layout by make.py, so the repository holds
# no Microsoft resources. Use the app version and the Echo's framework-res.apk named in README.md.
# Needs the Android SDK (build-tools 34.0.0, platform android-34), JDK 17, Python 3 and apktool 3.0.3.
set -euo pipefail
cd "$(dirname "$0")"
app=$(cd "$(dirname "$1")" && pwd)/$(basename "$1")
framework=$(cd "$(dirname "$2")" && pwd)/$(basename "$2")
SDK="${ANDROID_HOME:-$HOME/Library/Android/sdk}"
BT="$SDK/build-tools/34.0.0"
export JAVA_HOME="${JAVA_HOME:-/Library/Java/JavaVirtualMachines/temurin-17.jdk/Contents/Home}"
APKTOOL="${APKTOOL:-$HOME/SpaceBlack/tools/apktool/apktool_3.0.3.jar}"
rm -rf build && mkdir -p build/framework
"$JAVA_HOME/bin/java" -jar "$APKTOOL" if "$framework" -p build/framework
"$JAVA_HOME/bin/java" -jar "$APKTOOL" d -s -f -p build/framework "$app" -o build/decoded
python3 make.py build/decoded build/res
"$BT/aapt2" compile --dir build/res -o build/res.zip
"$BT/aapt2" link --package-id 0x80 -I "$app" --manifest AndroidManifest.xml \
  -I "$SDK/platforms/android-34/android.jar" -o build/unsigned.apk build/res.zip
"$BT/zipalign" -f 4 build/unsigned.apk build/aligned.apk
"$BT/apksigner" sign --ks "$HOME/.android/debug.keystore" --ks-pass pass:android \
  --out build/MSNCards.apk build/aligned.apk
rm -rf build/unsigned.apk build/aligned.apk build/res.zip build/*.idsig build/framework
shasum -a 256 build/MSNCards.apk
