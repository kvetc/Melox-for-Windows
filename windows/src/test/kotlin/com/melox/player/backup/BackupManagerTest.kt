package com.melox.player.backup

import com.melox.player.UserPlaylist
import com.melox.player.model.Track
import com.melox.player.settings.AppSettings
import com.melox.player.settings.ThemeMode
import java.nio.file.Path
import kotlin.test.Test
import kotlin.test.assertEquals
import org.junit.jupiter.api.io.TempDir

class BackupManagerTest {
    @TempDir
    lateinit var temporaryDirectory: Path

    @Test
    fun backupRoundTripRestoresSettingsAndPlaylists() {
        val track = Track.fallback(temporaryDirectory.resolve("歌曲.mp3")).copy(
            artist = "Artist",
            durationMs = 123_000,
            bitrateBitsPerSecond = 320_000,
            sampleRateHz = 44_100,
        )
        val settings = AppSettings(
            musicFolder = temporaryDirectory,
            customMusicFolders = listOf(temporaryDirectory.resolve("Extra")),
            volume = 42,
            themeMode = ThemeMode.DARK,
            defaultHome = "SONGS",
            refreshLibraryOnStart = false,
            skipShortAudio = true,
            hiddenTrackPaths = setOf(track.id),
            hiddenFolderPaths = setOf("C:\\Music\\Hidden"),
        )
        val playlist = UserPlaylist("测试歌单", listOf(track), id = "playlist-id")
        val path = temporaryDirectory.resolve("backup.${BackupManager.EXTENSION}")

        BackupManager.write(path, settings, listOf(playlist))
        val restored = BackupManager.read(path)

        assertEquals(settings, restored.settings)
        assertEquals(1, restored.playlists.size)
        assertEquals(playlist.id, restored.playlists.single().id)
        assertEquals(playlist.name, restored.playlists.single().name)
        assertEquals(listOf(track), restored.playlists.single().tracks)
    }
}
