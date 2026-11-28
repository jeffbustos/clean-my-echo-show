#!/bin/bash
# Builds a patched SystemUI.apk for LineageOS 18.1 Kiosk Satellite 2026.11.2 (checkers) into build/.
# Inputs kept outside the repo (device firmware and signing material):
#   SYSTEMUI_APK  the device's original /system_ext/priv-app/SystemUI/SystemUI.apk (default ~/SpaceBlack/systemui-backup/SystemUI.apk)
#   APKTOOL       apktool jar (default ~/SpaceBlack/tools/apktool/apktool_3.0.3.jar)
#   KEYDIR        AOSP platform test key, platform.pk8 + platform.x509.pem (default ~/SpaceBlack/tools/aosp-testkey).
#                 This build is signed with it (ro.build.tags=test-keys), so the patched SystemUI keeps its platform identity.
set -euo pipefail
cd "$(dirname "$0")"
SDK="${ANDROID_HOME:-$HOME/Library/Android/sdk}"; BT="$SDK/build-tools/34.0.0"; JAR="$SDK/platforms/android-34/android.jar"
JAVA_HOME="${JAVA_HOME:-/Library/Java/JavaVirtualMachines/temurin-17.jdk/Contents/Home}"
SYSTEMUI_APK="${SYSTEMUI_APK:-$HOME/SpaceBlack/systemui-backup/SystemUI.apk}"
APKTOOL="${APKTOOL:-$HOME/SpaceBlack/tools/apktool/apktool_3.0.3.jar}"
KEYDIR="${KEYDIR:-$HOME/SpaceBlack/tools/aosp-testkey}"
echo "fc9382495d9fcfb6d76965afabfecb111998c3060dbc8747071c2338451d7598  $SYSTEMUI_APK" | shasum -a 256 -c -   # the build this patch was written for

rm -rf build && mkdir -p build/classes build/dex
# 1. SbNav helper -> classes2.dex
"$JAVA_HOME/bin/javac" --release 8 -classpath "$JAR" -d build/classes $(find src -name '*.java')
"$BT/d8" --min-api 30 --lib "$JAR" --output build/dex $(find build/classes -name '*.class')
mv build/dex/classes.dex build/dex/classes2.dex
# 2. SystemUI code with the two hooks (resources untouched)
"$JAVA_HOME/bin/java" -jar "$APKTOOL" d -r -f -o build/decoded "$SYSTEMUI_APK" >/dev/null
python3 patch.py build/decoded/smali/com/android/systemui/statusbar/phone/NavigationBarView.smali
"$JAVA_HOME/bin/java" -jar "$APKTOOL" b -o build/unsigned.apk build/decoded >/dev/null
(cd build/dex && zip -q ../unsigned.apk classes2.dex)
# 3. Align and sign with the platform key
"$BT/zipalign" -f -p 4 build/unsigned.apk build/aligned.apk
"$BT/apksigner" sign --key "$KEYDIR/platform.pk8" --cert "$KEYDIR/platform.x509.pem" --out build/SystemUI.apk build/aligned.apk
rm -rf build/unsigned.apk build/aligned.apk build/*.idsig build/classes build/decoded
"$BT/apksigner" verify --print-certs build/SystemUI.apk | grep "SHA-256"
shasum -a 256 build/SystemUI.apk
