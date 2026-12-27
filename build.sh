#!/bin/sh
# Android 2.2 Lite one-click build (needs ~20GB disk)
set -e
mkdir -p ~/aosp-froyo && cd ~/aosp-froyo
repo init -u https://android.googlesource.com/platform/manifest -b android-2.2.3_r2 --depth=1
repo sync -c -j4
cp -r "$OLDPWD/device/lite" device/lite 2>/dev/null || true
. build/envsetup.sh
lunch lite-eng
make -j4
echo "Done: out/target/product/lite/"
