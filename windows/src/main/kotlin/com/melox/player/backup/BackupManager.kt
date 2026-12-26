package com.melox.player.backup

import com.melox.player.UserPlaylist
import com.melox.player.library.readTrackProperties
import com.melox.player.library.writeTrackProperties
import com.melox.player.settings.AppSettings
import com.melox.player.settings.settingsFromProperties
import com.melox.player.settings.toProperties
import java.nio.file.Files
import java.nio.file.Path
import java.nio.file.StandardCopyOption
import java.util.Properties

data class MeloxBackup(
    val settings: AppSettings,
    val playlists: List<UserPlaylist>,
)

object BackupManager {
    const val EXTENSION = "melox-backup"

    fun write(path: Path, settings: AppSettings, playlists: List<UserPlaylist>) {
        val properties = Properties()
        properties.setProperty("format.version", "1")
        settings.toProperties().forEach { key, value ->
            properties.setProperty("settings.$key", value.toString())
        }
        properties.setProperty("playlist.count", playlists.size.toString())
        playlists.forEachIndexed { index, playlist ->
            val prefix = "playlist.$index"
            properties.setProperty("$prefix.id", playlist.id)
            properties.setProperty("$prefix.name", playlist.name)
            playlist.customCover?.let { properties.setProperty("$prefix.cover", it.toString()) }
            properties.setProperty("$prefix.track.count", playlist.tracks.size.toString())
            playlist.tracks.forEachIndexed { trackIndex, track ->
                writeTrackProperties(properties, "$prefix.track.$trackIndex", track)
            }
        }
        path.parent?.let(Files::createDirectories)
        val temporary = path.resolveSibling("${path.fileName}.tmp")
        Files.newOutputStream(temporary).use { properties.store(it, "Melox backup") }
        runCatching { Files.move(temporary, path, StandardCopyOption.ATOMIC_MOVE, StandardCopyOption.REPLACE_EXISTING) }
            .getOrElse { Files.move(temporary, path, StandardCopyOption.REPLACE_EXISTING) }
    }

    fun read(path: Path): MeloxBackup {
        val properties = Properties()
        Files.newInputStream(path).use(properties::load)
        require(properties.getProperty("format.version") == "1") { "不支持的备份文件格式" }
        val settingProperties = Properties()
        properties.forEach { key, value ->
            val name = key.toString()
            if (name.startsWith("settings.")) settingProperties.setProperty(name.removePrefix("settings."), value.toString())
        }
        val settings = settingsFromProperties(settingProperties)
        val count = properties.getProperty("playlist.count")?.toIntOrNull()?.coerceIn(0, 10_000) ?: 0
        val playlists = (0 until count).mapNotNull { index -> readPlaylist(properties, index) }
        return MeloxBackup(settings, playlists)
    }

    private fun readPlaylist(properties: Properties, index: Int): UserPlaylist? {
        val prefix = "playlist.$index"
        val id = properties.getProperty("$prefix.id")?.takeIf(String::isNotBlank) ?: return null
        val name = properties.getProperty("$prefix.name")?.takeIf(String::isNotBlank) ?: return null
        val cover = properties.getProperty("$prefix.cover")?.takeIf(String::isNotBlank)?.let(Path::of)
        val count = properties.getProperty("$prefix.track.count")?.toIntOrNull()?.coerceIn(0, 100_000) ?: 0
        val tracks = (0 until count).mapNotNull { trackIndex ->
            readTrackProperties(properties, "$prefix.track.$trackIndex")
        }
        return UserPlaylist(name = name, tracks = tracks, id = id, customCover = cover)
    }
}
