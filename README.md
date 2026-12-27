# Android 2.2 Lite

基于 AOSP Froyo (Android 2.2) 的极度精简版：只保留桌面 Launcher + SystemUI，目标 128MB 内存可跑，编译量小（约 20GB 磁盘）。

## 特点
- 只保留用户空间 + UI：Launcher + SystemUI
- 砍掉：电话、相机、浏览器、GMS、蓝牙、NFC 等（见 docs/removed.md）
- 低内存配置：Dalvik heap 32m，system 分区 128MB
- 演示程序：终端画状态栏+桌面，Termux 可跑

## 构建完整系统
```sh
./build.sh
```
需要约 20GB 磁盘。Actions 跑不了完整 AOSP 编译，仓库提供精简配置+脚本+可直接跑的演示，不是刷机包。

## 演示
Release 下载 android22lite-arm64，Termux 里：
```sh
chmod +x android22lite-arm64 && ./android22lite-arm64
```

## License
MIT © 2026 鈴木

## 配套启动 APP
`app/` 是启动器 APK 源码：自己导入 system.img（可选 ramdisk.img、内核 zImage），生成 QEMU 启动命令，复制到 Termux 运行（先 `pkg install qemu-system-arm-headless`），画面走 VNC 127.0.0.1:5901。QEMU 不内置（太大），靠 Termux。Release 附 APK。
