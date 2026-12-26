package com.melox.player.model

import com.melox.player.MusicSortConfig
import com.melox.player.MusicSortField

fun Iterable<Track>.sortedByMusic(config: MusicSortConfig): List<Track> {
    val comparator = when (config.field) {
        MusicSortField.TITLE -> compareBy<Track> { it.title.lowercase() }
        MusicSortField.ARTIST -> compareBy<Track> { it.artist.orEmpty().lowercase() }
        MusicSortField.FILE_NAME -> compareBy<Track> { it.path.fileName.toString().lowercase() }
        MusicSortField.FILE_SIZE -> compareBy<Track> { it.fileSizeBytes }
        MusicSortField.DATE_ADDED -> compareBy<Track> { it.createdMs }
        MusicSortField.DATE_MODIFIED -> compareBy<Track> { it.modifiedMs }
        MusicSortField.DURATION -> compareBy<Track> { it.durationMs }
    }.thenBy { it.title.lowercase() }
    return sortedWith(if (config.descending) comparator.reversed() else comparator)
}
