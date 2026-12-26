# 第三方组件与许可说明

本项目的应用代码以 GNU General Public License v3.0（GPL-3.0）发布，完整条款见仓库根目录的 `LICENSE`。

## AndroidX、Jetpack Compose 与 Kotlin

- AndroidX / Jetpack Compose / Material Components：Apache License 2.0。
- Kotlin 标准库与 kotlinx.coroutines：Apache License 2.0。
- AndroidX DocumentFile：Apache License 2.0。

这些组件通过 Gradle 依赖声明使用，没有复制或修改其源代码。

## 音频转码：FFmpegKit 维护分支

设备内转码使用 Maven Central 的 `dev.ffmpegkit-maintained:ffmpeg-kit-audio:8.1.9`。

- 这是 FFmpegKit 的社区维护分支，保留原 `com.arthenica.ffmpegkit` API，不是已退役的 Arthenica 发布物。
- 项目：<https://github.com/ffmpegkit-maintained/ffmpeg>
- `ffmpeg-kit-audio` 为 LGPL-3.0 构建，包含 FFmpeg 与音频相关组件；它不启用 x264/x265 等 GPL 视频编码器。
- AAR 内随包提供 `res/raw/license.txt`、`license_lame.txt`、`license_opus.txt`、`license_libvorbis.txt`、`license_soxr.txt` 等原文；应用或再分发时应一并保留这些随 AAR 打包的许可资源。
- FFmpegKit 维护分支在 README 中列出了其对应源码、补丁与再构建说明；`ffmpeg-kit-audio` 8.1.9 的对应源码可从上述仓库及其发布页获取。

该 AAR 打包了 `arm64-v8a` 与 `x86_64` 的 FFmpeg/FFmpegKit 原生库，因此本应用的 APK 同时包含这两个 ABI。

## 仅用于测试的本机 FFmpeg

电脑上的 `ffmpeg` / `ffprobe` 可执行文件没有被复制进仓库或 APK。它们只在运行 JVM 集成测试或人工验收时由测试进程调用，由使用者自行安装并适用其各自许可。

