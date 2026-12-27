# 内置组件来源

启动 APP 内置以下第三方组件（构建产物不进 git，Release APK 内含）：

- QEMU `qemu-system-arm` 11.1.4（arm64）：取自 Termux 包
  `qemu-system-arm-headless` 及依赖闭包（glib、pixman、slirp、gnutls 等 71 个 .so）。
  库文件名去掉版本号后缀（如 `libz.so.1` → `libz.so`）并修补 ELF
  `DT_NEEDED`/`RUNPATH=$ORIGIN`，以便 Android 把它们当 native library
  解压到可执行的 nativeLibraryDir 后直接 exec。
  QEMU 许可证 GPL-2.0，源码：https://www.qemu.org/download/#source
  Termux 打包源码：https://github.com/termux/termux-packages
- Linux 内核 zImage + versatile-pb.dtb：versatile_defconfig 基础上打开
  binder/ashmem 等 Android 选项自编译，GPL-2.0，
  源码：https://www.kernel.org/
- ramdisk.img：本项目 AOSP 2.2.3 编译产物（generic-eng）。
- qemu/keymaps/en-us：QEMU 自带键盘映射。

APP 本身代码 MIT © 2026 鈴木。
