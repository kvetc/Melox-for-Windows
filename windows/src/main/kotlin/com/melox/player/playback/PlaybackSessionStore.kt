package com.melox.player.playback

import java.nio.file.Files
import java.nio.file.Path
import java.nio.file.StandardCopyOption
import java.util.Properties

data class StoredPlaybackSession(
    val queuePaths: List<String>,
    val currentTrackPath: String,
    val positionMs: Long,
    val playbackMode: PlaybackMode = PlaybackMode.ORDER,
    val sourceQueuePaths: List<String> = emptyList(),
)

class PlaybackSessionStore(directory: Path) {
    private val file = directory.resolve("playback-session.properties")

    fun load(): StoredPlaybackSession? = runCatching {
        if (!Files.isRegularFile(file)) return null
        val properties = Properties()
        Files.newInputStream(file).use(properties::load)
        val current = properties.getProperty("current.path")?.takeIf(String::isNotBlank) ?: return null
        val count = properties.getProperty("queue.count")?.toIntOrNull()?.coerceIn(0, 100_000) ?: 0
        StoredPlaybackSession(
            queuePaths = (0 until count).mapNotNull { index -> properties.getProperty("queue.$index")?.takeIf(String::isNotBlank) },
            currentTrackPath = current,
            positionMs = properties.getProperty("position")?.toLongOrNull()?.coerceAtLeast(0L) ?: 0L,
            playbackMode = runCatching { PlaybackMode.valueOf(properties.getProperty("mode").orEmpty()) }
                .getOrDefault(PlaybackMode.ORDER),
            sourceQueuePaths = (0 until (properties.getProperty("source.count")?.toIntOrNull()?.coerceIn(0, 100_000) ?: 0))
                .mapNotNull { index -> properties.getProperty("source.$index")?.takeIf(String::isNotBlank) },
        )
    }.getOrNull()

    fun save(session: StoredPlaybackSession?) {
        runCatching {
            if (session == null) {
                Files.deleteIfExists(file)
                return
            }
            file.parent?.let(Files::createDirectories)
            val properties = Properties()
            properties.setProperty("current.path", session.currentTrackPath)
            properties.setProperty("position", session.positionMs.coerceAtLeast(0L).toString())
            properties.setProperty("mode", session.playbackMode.name)
            properties.setProperty("queue.count", session.queuePaths.size.toString())
            session.queuePaths.forEachIndexed { index, path -> properties.setProperty("queue.$index", path) }
            properties.setProperty("source.count", session.sourceQueuePaths.size.toString())
            session.sourceQueuePaths.forEachIndexed { index, path -> properties.setProperty("source.$index", path) }
            val temporary = file.resolveSibling("${file.fileName}.tmp")
            Files.newOutputStream(temporary).use { properties.store(it, "Melox playback session") }
            runCatching { Files.move(temporary, file, StandardCopyOption.ATOMIC_MOVE, StandardCopyOption.REPLACE_EXISTING) }
                .getOrElse { Files.move(temporary, file, StandardCopyOption.REPLACE_EXISTING) }
        }
    }
}
