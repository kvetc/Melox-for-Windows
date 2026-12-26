package com.melox.player.library

import com.melox.player.model.Track
import java.nio.file.Files
import java.nio.file.Path
import java.nio.file.StandardCopyOption
import java.util.Properties

class LibraryStore(private val directory: Path) {
    private val file = directory.resolve("library.properties")

    fun load(): List<Track> = runCatching {
        if (!Files.isRegularFile(file)) return emptyList()
        val properties = Properties()
        Files.newInputStream(file).use(properties::load)
        val count = properties.getProperty("track.count")?.toIntOrNull()?.coerceIn(0, 100_000) ?: 0
        (0 until count).mapNotNull { index -> readTrackProperties(properties, "track.$index") }
    }.getOrDefault(emptyList())

    fun save(tracks: List<Track>) {
        runCatching {
            Files.createDirectories(directory)
            val properties = Properties()
            properties.setProperty("track.count", tracks.size.toString())
            tracks.forEachIndexed { index, track -> writeTrackProperties(properties, "track.$index", track) }
            val temporary = directory.resolve("library.properties.tmp")
            Files.newOutputStream(temporary).use { properties.store(it, "Melox library") }
            runCatching { Files.move(temporary, file, StandardCopyOption.ATOMIC_MOVE, StandardCopyOption.REPLACE_EXISTING) }
                .getOrElse { Files.move(temporary, file, StandardCopyOption.REPLACE_EXISTING) }
        }
    }
}

internal fun writeTrackProperties(properties: Properties, prefix: String, track: Track) {
    properties.setProperty("$prefix.path", track.id)
    properties.setProperty("$prefix.title", track.title)
    track.artist?.let { properties.setProperty("$prefix.artist", it) }
    track.album?.let { properties.setProperty("$prefix.album", it) }
    track.albumArtist?.let { properties.setProperty("$prefix.albumArtist", it) }
    properties.setProperty("$prefix.duration", track.durationMs.toString())
    properties.setProperty("$prefix.modified", track.modifiedMs.toString())
    properties.setProperty("$prefix.created", track.createdMs.toString())
    properties.setProperty("$prefix.size", track.fileSizeBytes.toString())
    track.bitrateBitsPerSecond?.let { properties.setProperty("$prefix.bitrate", it.toString()) }
    track.sampleRateHz?.let { properties.setProperty("$prefix.sampleRate", it.toString()) }
    track.bitDepth?.let { properties.setProperty("$prefix.bitDepth", it.toString()) }
    track.year?.let { properties.setProperty("$prefix.year", it.toString()) }
    track.trackNumber?.let { properties.setProperty("$prefix.trackNumber", it.toString()) }
    track.discNumber?.let { properties.setProperty("$prefix.discNumber", it.toString()) }
    track.replayGainDb?.let { properties.setProperty("$prefix.replayGain", it.toString()) }
}

internal fun readTrackProperties(properties: Properties, prefix: String): Track? {
    val path = properties.getProperty("$prefix.path")?.takeIf(String::isNotBlank)?.let(Path::of) ?: return null
    return Track.fallback(path).copy(
        title = properties.getProperty("$prefix.title", path.fileName.toString()),
        artist = properties.getProperty("$prefix.artist"),
        album = properties.getProperty("$prefix.album"),
        albumArtist = properties.getProperty("$prefix.albumArtist"),
        durationMs = properties.getProperty("$prefix.duration")?.toLongOrNull() ?: 0L,
        modifiedMs = properties.getProperty("$prefix.modified")?.toLongOrNull() ?: 0L,
        createdMs = properties.getProperty("$prefix.created")?.toLongOrNull() ?: 0L,
        fileSizeBytes = properties.getProperty("$prefix.size")?.toLongOrNull() ?: 0L,
        bitrateBitsPerSecond = properties.getProperty("$prefix.bitrate")?.toIntOrNull(),
        sampleRateHz = properties.getProperty("$prefix.sampleRate")?.toIntOrNull(),
        bitDepth = properties.getProperty("$prefix.bitDepth")?.toIntOrNull(),
        year = properties.getProperty("$prefix.year")?.toIntOrNull(),
        trackNumber = properties.getProperty("$prefix.trackNumber")?.toIntOrNull(),
        discNumber = properties.getProperty("$prefix.discNumber")?.toIntOrNull(),
        replayGainDb = properties.getProperty("$prefix.replayGain")?.toDoubleOrNull(),
    )
}
