# Melox for Windows

一个基于 Compose Multiplatform、Miuix、Rust 和 VLC 的 Windows 本地音乐播放器。

**中文** | [English](./README.en.md) | [日本語](./README.ja.md)

## 项目简介

本项目以 [Melox](https://github.com/Inefy-03/Melox) 的界面与交互为参考，为 Windows 提供本地音乐播放、音乐库管理和歌词显示功能。它不是 Melox 的官方 Windows 版本。

主要功能：

- 本地音乐扫描、播放队列、歌单、专辑、艺术家和文件夹管理。
- 手机、平板和桌面尺寸的响应式 Miuix 界面，以及玻璃、流光和模糊效果。
- 歌曲智能过渡衔接（实验性功能）、交叉淡入、变速。
- LRC、TTML、逐字歌词、翻译和播放页动态歌词。
- 原生桌面歌词，支持透明/深色/浅色卡片、逐字高亮、长歌词横向滚动、多显示器 DPI、暂停/全屏隐藏和鼠标穿透。
- 托盘、系统媒体控制、任务栏按钮、单实例和后台播放。

## 界面预览

<table>
  <tr>
    <td><img src="./screenshot/1.jpg" width="400" alt="首页"></td>
    <td><img src="./screenshot/2.jpg" width="400" alt="歌曲列表"></td>
  </tr>
  <tr>
    <td><img src="./screenshot/3.jpg" width="400" alt="专辑页面"></td>
    <td><img src="./screenshot/4.jpg" width="400" alt="播放页与歌词"></td>
  </tr>
</table>

## 运行要求

- Windows 10 或 Windows 11（64 位）
- 使用 MSI 安装包时无需另行安装 Java、VLC 或其他运行组件
- 支持 MP3、FLAC、WAV、AAC、ALAC、M4A、MP4、OGG、Opus 等常见本地音频格式

## 构建

构建环境：

- JDK 21
- Rust stable（MSVC 工具链）
- Visual Studio 2022 C++ Build Tools 和 Windows SDK
- 项目使用 `D:\Android` 下的 JDK、Cargo、Rustup 和 MSVC 路径；其他环境请先修改 `windows/build.gradle.kts` 中对应路径

执行：

```bash
cd windows
../gradlew test packageMsi
```

MSI 输出到 `windows/build/compose/binaries/main/msi/`。VLC 运行库会由构建脚本下载并裁剪，桌面歌词组件会由 Cargo 自动编译并一并打包。

## 开源致谢

- [Melox](https://github.com/Inefy-03/Melox) - 原始界面与功能参考
- [Miuix](https://github.com/compose-miuix-ui/miuix) - UI 组件与设计体系
- [Lyrics UpFront](https://github.com/ijuice-j/lyrics-upfront) - 原生桌面歌词组件基础
- [VLC](https://www.videolan.org/vlc/) / [vlcj](https://github.com/caprica/vlcj) - 音频播放
- [SMTC_Windows](https://github.com/KRTirtho/smtc_windows) - 系统媒体控制

完整第三方组件与许可见应用内“设置 → 关于应用 → 开放源代码许可”。

## 开发者与许可

开发者：[Aphasia](https://github.com/kvetc)

由 Kimi K3.1 Pro 辅助开发。

本项目使用 [GPL-3.0](./LICENSE) 许可证。
