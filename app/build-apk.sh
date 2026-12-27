#!/bin/sh
set -e
TC=$HOME/workspace/apk-decompiler/toolchain
export JAVA_HOME=$TC/jdk17; export PATH=$JAVA_HOME/bin:$PATH
cd "$(dirname "$0")"
mkdir -p build/classes
$JAVA_HOME/bin/javac -encoding UTF-8 -source 8 -target 8 -cp $TC/platform/android-34/android.jar -d build/classes src/com/plank/android22lite/MainActivity.java
$TC/build-tools/d8 --lib $TC/platform/android-34/android.jar --output build build/classes/com/plank/android22lite/*.class
$TC/build-tools/aapt2 link -o build/unsigned.apk -I $TC/platform/android-34/android.jar --manifest AndroidManifest.xml --min-sdk-version 26 --target-sdk-version 34
cd build && zip -q unsigned.apk classes.dex && cd ..
$TC/build-tools/zipalign -f 4 build/unsigned.apk build/aligned.apk
$TC/build-tools/apksigner sign --ks $HOME/workspace/apk-decompiler/debug.keystore --ks-pass pass:android --key-pass pass:android --out android22lite-launcher.apk build/aligned.apk
ls -lh android22lite-launcher.apk
