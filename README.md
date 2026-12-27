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
`app/` 是启动器 APK 源码：**QEMU 和内核都内置，不用 Termux**。自己导入 system.img，点「启动」APP 内直接跑 QEMU（versatilepb + arm926 + 256MB），VNC 画面在 APP 内显示（可触摸，有返回/主页/菜单键），串口日志在下方。

- 内置 QEMU：arm64 `qemu-system-arm` 11.1.4，取自 Termux 包及依赖闭包（71 个 .so，库名去版本号、修补 DT_NEEDED/RUNPATH），以 native library 形式打包解压到可执行目录直接 exec。来源与许可证见 `app/NOTICE.md`。
- 内置内核：Linux 5.10.276 versatile 自编译 zImage + versatile-pb.dtb，开了 binder/ashmem/fbdev（DRM PL111 仿真 800x600）/MMC/PS2 等；宿主 QEMU 验证过内核能启动、/dev/binder|ashmem|fb0 齐全。
- 内置 ramdisk.img（本项目 AOSP 编译产物）。
- APK 约 25MB（arm64 only）。构建：备好 `app/jniLibs/` 与 `app/assets/`（不进 git，见 build-apk.sh 注释）后跑 `app/build-apk.sh`。
- 没真机实测：APP 内 QEMU 能否在你的手机上跑起来、system.img（YAFFS）能否进桌面都未验证，报错截图/日志发我。
