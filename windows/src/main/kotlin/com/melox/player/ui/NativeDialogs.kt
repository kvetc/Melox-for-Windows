package com.melox.player.ui

import com.melox.player.playlist.PlaylistFileFormat
import java.nio.file.Path

fun chooseMusicFolder(initialDirectory: Path): Path? = chooseWithWindowsFileDialog(
    title = "选择音乐目录",
    initialDirectory = initialDirectory,
    pickFolders = true,
)

fun choosePlaylistCover(initialDirectory: Path): Path? = chooseWithWindowsFileDialog(
    title = "选择歌单封面（最大 10 MB）",
    initialDirectory = initialDirectory,
    filterName = "图片文件",
    filterPattern = "*.png;*.jpg;*.jpeg;*.webp;*.bmp;*.gif",
)

fun choosePlaylistImport(initialDirectory: Path): Path? = chooseWithWindowsFileDialog(
    title = "导入歌单",
    initialDirectory = initialDirectory,
    filterName = "歌单文件 (M3U8 / M3U / TXT)",
    filterPattern = "*.m3u8;*.m3u;*.txt",
)

fun chooseArtworkSave(title: String, extension: String, initialDirectory: Path): Path? {
    val safeName = safeArtworkFileName(title)
    return chooseWithWindowsFileDialog(
        title = "保存封面",
        initialDirectory = initialDirectory,
        filterName = "${extension.uppercase()} 图片",
        filterPattern = "*.$extension",
        defaultFileName = "$safeName.$extension",
        defaultExtension = extension,
    )
}

fun choosePlaylistExport(name: String, format: PlaylistFileFormat, initialDirectory: Path): Path? {
    val safeName = name.replace('/', '_').replace('\\', '_').replace('\n', ' ').replace('\r', ' ')
    return chooseWithWindowsFileDialog(
        title = "导出歌单",
        initialDirectory = initialDirectory,
        filterName = "${format.extension.uppercase()} 歌单",
        filterPattern = "*.${format.extension}",
        defaultFileName = "$safeName.${format.extension}",
        defaultExtension = format.extension,
    )
}
