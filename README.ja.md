# Melox for Windows

Compose Multiplatform、Miuix、Rust、VLC を使用した Windows 向けローカル音楽プレーヤーです。

[中文](./README.md) | [English](./README.en.md) | **日本語**

## 概要

[Melox](https://github.com/Inefy-03/Melox) の画面と操作を参考に、Windows 向けに実装した独立プロジェクトです。Melox 公式の Windows 版ではありません。

レスポンシブな Miuix 音楽ライブラリ、歌单と再生キュー、LRC/TTML 歌詞、逐字ハイライトに対応しています。ネイティブのデスクトップ歌詞ウィンドウは、複数のカードスタイル、長文スクロール、マルチディスプレイ DPI、一時停止・全画面時の非表示、マウスパススルーに対応しています。

音声機能には、スマートな曲間トランジション（実験的機能）、クロスフェード、再生速度変更も含まれます。

## 画面プレビュー

<table>
  <tr>
    <td><img src="./screenshot/1.jpg" width="400" alt="ホーム"></td>
    <td><img src="./screenshot/2.jpg" width="400" alt="曲一覧"></td>
  </tr>
  <tr>
    <td><img src="./screenshot/3.jpg" width="400" alt="アルバム一覧"></td>
    <td><img src="./screenshot/4.jpg" width="400" alt="再生画面と歌詞"></td>
  </tr>
</table>

## 動作要件

- 64 ビット版 Windows 10 / Windows 11
- MSI には Java、VLC、必要なランタイムが含まれます
- MP3、FLAC、WAV、AAC、ALAC、M4A、MP4、OGG、Opus などの一般的な音声形式に対応

## ビルド

JDK 21、Rust stable（MSVC）、Visual Studio 2022 C++ Build Tools、Windows SDK が必要です。

ビルドスクリプトは `D:\Android` 以下のツールパスを使用します。環境に合わせて `windows/build.gradle.kts` のパスを変更し、次を実行してください。

```bash
cd windows
../gradlew test packageMsi
```

MSI は `windows/build/compose/binaries/main/msi/` に出力されます。VLC は自動でダウンロードされ、デスクトップ歌詞コンポーネントは Cargo で自動的にビルドされます。

## 謝辞

- [Melox](https://github.com/Inefy-03/Melox) - 元となる画面と機能の参考
- [Miuix](https://github.com/compose-miuix-ui/miuix) - UI コンポーネントとデザインシステム
- [Lyrics UpFront](https://github.com/ijuice-j/lyrics-upfront) - デスクトップ歌詞の基盤
- [VLC](https://www.videolan.org/vlc/) / [vlcj](https://github.com/caprica/vlcj) - 音声再生
- [SMTC_Windows](https://github.com/KRTirtho/smtc_windows) - システムメディア制御

開発者：[Aphasia](https://github.com/kvetc)

Kimi K3.1 Pro による開発支援。

[GPL-3.0](./LICENSE) ライセンスで公開しています。
