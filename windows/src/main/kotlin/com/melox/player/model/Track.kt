package com.melox.player.model

import java.nio.file.Path
import kotlin.io.path.nameWithoutExtension

data class Track(
    val path: Path,
    val title: String,
    val artist: String?,
    val album: String?,
    val durationMs: Long,
    val modifiedMs: Long,
    val createdMs: Long = 0L,
    val albumArtist: String? = null,
    val fileSizeBytes: Long = 0L,
    val bitrateBitsPerSecond: Int? = null,
    val sampleRateHz: Int? = null,
    val bitDepth: Int? = null,
    val year: Int? = null,
    val trackNumber: Int? = null,
    val discNumber: Int? = null,
    val replayGainDb: Double? = null,
) {
    val id: String get() = path.toAbsolutePath().normalize().toString()

    companion object {
        fun fallback(path: Path): Track = Track(
            path = path,
            title = path.nameWithoutExtension,
            artist = null,
            album = null,
            durationMs = 0L,
            modifiedMs = 0L,
        )
    }
}
