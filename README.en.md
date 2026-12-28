# Melox for Windows

A Windows local music player built with Compose Multiplatform, Miuix, Rust, and VLC.

[中文](./README.md) | **English** | [日本語](./README.ja.md)

## Overview

This project brings the interface and interaction ideas of [Melox](https://github.com/Inefy-03/Melox) to Windows. It is an independent implementation, not an official Windows release of Melox.

Features include a responsive Miuix music library, playlists and queue management, LRC/TTML lyrics with word-level highlighting, and a native desktop lyrics window with multiple card styles, long-text scrolling, per-monitor DPI, pause/fullscreen hiding, and mouse pass-through.

Audio features include smart track transitions (experimental), crossfade, and variable playback speed.

## Screenshots

<table>
  <tr>
    <td><img src="./screenshot/1.jpg" width="400" alt="Home"></td>
    <td><img src="./screenshot/2.jpg" width="400" alt="Track list"></td>
  </tr>
  <tr>
    <td><img src="./screenshot/3.jpg" width="400" alt="Albums"></td>
    <td><img src="./screenshot/4.jpg" width="400" alt="Player and lyrics"></td>
  </tr>
</table>

## Requirements

- 64-bit Windows 10 or Windows 11
- The MSI package includes Java, VLC, and all required runtime components
- Supports common local audio formats including MP3, FLAC, WAV, AAC, ALAC, M4A, MP4, OGG, and Opus

## Build

Requirements: JDK 21, Rust stable with MSVC, Visual Studio 2022 C++ Build Tools, and the Windows SDK.

The build script uses toolchain paths under `D:\Android`. Adjust those paths in `windows/build.gradle.kts` for your environment, then run:

```bash
cd windows
../gradlew test packageMsi
```

The MSI is written to `windows/build/compose/binaries/main/msi/`. The build downloads and trims VLC, and compiles the Rust desktop lyrics component automatically.

## Acknowledgements

- [Melox](https://github.com/Inefy-03/Melox) - original design and functionality reference
- [Miuix](https://github.com/compose-miuix-ui/miuix) - UI components and design system
- [Lyrics UpFront](https://github.com/ijuice-j/lyrics-upfront) - native desktop lyrics foundation
- [VLC](https://www.videolan.org/vlc/) / [vlcj](https://github.com/caprica/vlcj) - audio playback
- [SMTC_Windows](https://github.com/KRTirtho/smtc_windows) - system media controls

Developer: [Aphasia](https://github.com/kvetc)

Assisted development by Kimi K3.1 Pro.

Licensed under [GPL-3.0](./LICENSE).
