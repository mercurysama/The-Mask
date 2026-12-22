#!/usr/bin/env bash
# Offline, once the official Android SDK and Gradle distribution are present.
set -euo pipefail
: "${ANDROID_HOME:?Specify the Android SDK}"
: "${KOTLIN_LIB_DIR:?Specify the Gradle 8.10.2 lib directory}"
: "${THE_MASK_DEBUG_KEYSTORE:?Specify your local debug keystore (outside Git)}"
cd "$(dirname "$0")/.."
sdk="$ANDROID_HOME/platforms/android-35/android.jar"
bt="$ANDROID_HOME/build-tools/35.0.0"
std="$KOTLIN_LIB_DIR/kotlin-stdlib-1.9.24.jar"
out=app/build/local
mkdir -p "$out"/{res,gen,classes,dex}
sed 's#<manifest xmlns:#<manifest package="com.mercurysama.themask" xmlns:#' app/src/main/AndroidManifest.xml > "$out/AndroidManifest.xml"
"$bt/aapt2" compile --dir app/src/main/res -o "$out/resources.zip"
"$bt/aapt2" link -I "$sdk" --manifest "$out/AndroidManifest.xml" --java "$out/gen" --min-sdk-version 26 --target-sdk-version 35 --version-code 3 --version-name 0.2.0 -o "$out/base.apk" "$out/resources.zip"
javac --release 17 -classpath "$sdk" -d "$out/classes" $(find "$out/gen" -name '*.java')
java -cp "$KOTLIN_LIB_DIR/*" org.jetbrains.kotlin.cli.jvm.K2JVMCompiler -no-reflect -no-stdlib -jvm-target 17 -classpath "$sdk:$std:$out/classes" -d "$out/classes" $(find app/src/main/java -name '*.kt')
jar cf "$out/classes.jar" -C "$out/classes" .
"$bt/d8" --release --min-api 26 --lib "$sdk" --output "$out/dex" "$out/classes.jar" "$std"
cp "$out/base.apk" "$out/unsigned.apk"
(cd "$out/dex"; zip -q -j ../unsigned.apk classes*.dex)
"$bt/zipalign" -f -p 4 "$out/unsigned.apk" "$out/aligned.apk"
"$bt/apksigner" sign --ks "$THE_MASK_DEBUG_KEYSTORE" --ks-key-alias androiddebugkey --ks-pass pass:android --key-pass pass:android --out "$out/The_Mask_0.2.0_prueba.apk" "$out/aligned.apk"
"$bt/apksigner" verify --verbose --print-certs "$out/The_Mask_0.2.0_prueba.apk"
