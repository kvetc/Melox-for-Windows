package com.melox.player.playlist

import com.melox.player.UserPlaylist
import com.melox.player.model.Track
import java.nio.file.Files
import java.nio.file.Path
import java.nio.file.StandardCopyOption
import java.util.Properties

class PlaylistStore(
    private val directory: Path,
) {
    private val file = directory.resolve("playlists.properties")

    fun load(): List<UserPlaylist> = runCatching {
        if (!Files.isRegularFile(file)) return emptyList()
        val properties = Properties()
        Files.newInputStream(file).use(properties::load)
        val count = properties.getProperty("playlist.count")?.toIntOrNull()?.coerceIn(0, 10_000) ?: 0
        (0 until count).mapNotNull { index -> readPlaylist(properties, index) }
    }.getOrDefault(emptyList())

    fun save(playlists: List<UserPlaylist>) {
        runCatching {
            Files.createDirectories(directory)
            val properties = Properties()
            properties.setProperty("playlist.count", playlists.size.toString())
            playlists.forEachIndexed { index, playlist ->
                val prefix = "playlist.$index"
                properties.setProperty("$prefix.id", playlist.id)
                properties.setProperty("$prefix.name", playlist.name)
                playlist.customCover?.let { properties.setProperty("$prefix.cover", it.toString()) }
                properties.setProperty("$prefix.track.count", playlist.tracks.size.toString())
                playlist.tracks.forEachIndexed { trackIndex, track ->
                    writeTrack(properties, "$prefix.track.$trackIndex", track)
                }
            }
            val temporary = directory.resolve("playlists.properties.tmp")
            Files.newOutputStream(temporary).use { properties.store(it, "Melox playlists") }
            runCatching { Files.move(temporary, file, StandardCopyOption.ATOMIC_MOVE, StandardCopyOption.REPLACE_EXISTING) }
                .getOrElse { Files.move(temporary, file, StandardCopyOption.REPLACE_EXISTING) }
        }
    }

    fun coverFile(playlistId: String): Path = directory.resolve("covers").resolve("$playlistId.img")

    fun deleteCover(playlistId: String) {
        runCatching { Files.deleteIfExists(coverFile(playlistId)) }
    }

    private fun readPlaylist(properties: Properties, index: Int): UserPlaylist? {
        val prefix = "playlist.$index"
        val id = properties.getProperty("$prefix.id")?.takeIf(String::isNotBlank) ?: return null
        val name = properties.getProperty("$prefix.name")?.takeIf(String::isNotBlank) ?: return null
        val cover = properties.getProperty("$prefix.cover")?.takeIf(String::isNotBlank)?.let(Path::of)
        val trackCount = properties.getProperty("$prefix.track.count")?.toIntOrNull()?.coerceIn(0, 100_000) ?: 0
        val tracks = (0 until trackCount).mapNotNull { trackIndex ->
            readTrack(properties, "$prefix.track.$trackIndex")
        }
        return UserPlaylist(name = name, tracks = tracks, id = id, customCover = cover)
    }

    private fun writeTrack(properties: Properties, prefix: String, track: Track) {
        properties.setProperty("$prefix.path", track.id)
        properties.setProperty("$prefix.title", track.title)
        track.artist?.let { properties.setProperty("$prefix.artist", it) }
        track.album?.let { properties.setProperty("$prefix.album", it) }
        track.albumArtist?.let { properties.setProperty("$prefix.albumArtist", it) }
        properties.setProperty("$prefix.duration", track.durationMs.toString())
        properties.setProperty("$prefix.modified", track.modifiedMs.toString())
        properties.setProperty("$prefix.created", track.createdMs.toString())
        properties.setProperty("$prefix.size", track.fileSizeBytes.toString())
        track.year?.let { properties.setProperty("$prefix.year", it.toString()) }
        track.trackNumber?.let { properties.setProperty("$prefix.trackNumber", it.toString()) }
        track.discNumber?.let { properties.setProperty("$prefix.discNumber", it.toString()) }
        track.replayGainDb?.let { properties.setProperty("$prefix.replayGain", it.toString()) }
    }

    private fun readTrack(properties: Properties, prefix: String): Track? {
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
            year = properties.getProperty("$prefix.year")?.toIntOrNull(),
            trackNumber = properties.getProperty("$prefix.trackNumber")?.toIntOrNull(),
            discNumber = properties.getProperty("$prefix.discNumber")?.toIntOrNull(),
            replayGainDb = properties.getProperty("$prefix.replayGain")?.toDoubleOrNull(),
        )
    }
}
