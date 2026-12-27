#!/bin/sh
# 构建内置 QEMU(arm64,来自 Termux qemu-system-arm-headless 11.1.4 及依赖闭包,
# 库名去掉版本号后缀并修补 DT_NEEDED/RUNPATH=$ORIGIN)+ 内置内核的启动 APP。
# 前置: app/jniLibs/arm64-v8a/lib*.so 与 app/assets/{zImage,versatile-pb.dtb,ramdisk.img,qemu/keymaps/en-us}
# 这两处是构建产物,不进 git(见 .gitignore),来源与生成方法见 README。
set -e
TC=$HOME/workspace/apk-decompiler/toolchain
export JAVA_HOME=$TC/jdk17; export PATH=$JAVA_HOME/bin:$PATH
cd "$(dirname "$0")"
mkdir -p build/classes
$JAVA_HOME/bin/javac -encoding UTF-8 -source 8 -target 8 -cp $TC/platform/android-34/android.jar -d build/classes src/com/plank/android22lite/MainActivity.java
$TC/build-tools/d8 --lib $TC/platform/android-34/android.jar --output build build/classes/com/plank/android22lite/*.class
$TC/build-tools/aapt2 link -o build/unsigned.apk -I $TC/platform/android-34/android.jar --manifest AndroidManifest.xml -A assets --min-sdk-version 26 --target-sdk-version 34
cd build && zip -q unsigned.apk classes.dex && cd ..
# 内置 QEMU 与依赖库放 lib/arm64-v8a/,extractNativeLibs=true 时安装解压到
# nativeLibraryDir(可执行目录),APP 直接 exec libqemu-system-arm.so
mkdir -p build/lib/arm64-v8a
cp jniLibs/arm64-v8a/*.so build/lib/arm64-v8a/
cd build && zip -q -r unsigned.apk lib && cd ..
$TC/build-tools/zipalign -f 4 build/unsigned.apk build/aligned.apk
$TC/build-tools/apksigner sign --ks $HOME/workspace/apk-decompiler/debug.keystore --ks-pass pass:android --key-pass pass:android --out android22lite-launcher.apk build/aligned.apk
ls -lh android22lite-launcher.apk
