#!/bin/bash
# Build from the exact device JAR. Preserve every archive entry other than classes2.dex.
set -euo pipefail
source_dir=$(cd "$(dirname "$0")" && pwd)
original=$1
output=$2
sdk=${ANDROID_HOME:-$HOME/Library/Android/sdk}
bt="$sdk/build-tools/34.0.0"
export JAVA_HOME=${JAVA_HOME:-/Library/Java/JavaVirtualMachines/temurin-17.jdk/Contents/Home}
apktool=${APKTOOL:-$HOME/SpaceBlack/tools/apktool/apktool_3.0.3.jar}
expected=5e424eacd7bce8c0a755525f4b1f0ddadb6d5f63449c68e35818da12bf7a2605
actual=$(shasum -a 256 "$original" | awk '{print $1}')
[[ "$actual" == "$expected" ]]
stage=$(mktemp -d)
trap 'rm -rf "$stage"' EXIT
mkdir -p "$stage"/{classes,dex}
cp "$original" "$stage/services.apk"
"$JAVA_HOME/bin/java" -jar "$apktool" d -r "$stage/services.apk" -o "$stage/decoded"
# SDK stubs omit this Android 11 platform method. Compile the signature only;
# the stub is never passed to d8 or packaged into services.jar.
mkdir -p "$stage/stubs/android/os"
echo 'package android.os; public class SystemProperties { public static native String get(String k,String d); }' > "$stage/stubs/android/os/SystemProperties.java"
"$JAVA_HOME/bin/javac" --release 8 -d "$stage/stubs" "$stage/stubs/android/os/SystemProperties.java"
"$JAVA_HOME/bin/javac" --release 8 -cp "$stage/stubs:$sdk/platforms/android-34/android.jar" -d "$stage/classes" "$source_dir/EchoAppLayout.java"
"$bt/d8" --min-api 30 --lib "$sdk/platforms/android-34/android.jar" --output "$stage/dex" "$stage/classes/com/android/server/wm/EchoAppLayout.class"
(cd "$stage/dex" && zip -q "$stage/helper.apk" classes.dex)
"$JAVA_HOME/bin/java" -jar "$apktool" d -r "$stage/helper.apk" -o "$stage/helper"
smalidir="$stage/decoded/smali_classes2/com/android/server/wm"
cp "$stage/helper/smali/com/android/server/wm/EchoAppLayout.smali" "$smalidir/"
python3 "$source_dir/patch.py" "$smalidir/ActivityRecord.smali"
"$JAVA_HOME/bin/java" -jar "$apktool" b "$stage/decoded" -o "$stage/compiled.apk"
unzip -p "$stage/compiled.apk" classes2.dex > "$stage/classes2.dex"
cp "$original" "$stage/final.jar"
(cd "$stage" && zip -q -0 final.jar classes2.dex)
"$bt/zipalign" -f 4 "$stage/final.jar" "$output"
