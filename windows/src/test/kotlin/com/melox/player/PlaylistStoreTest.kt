package com.melox.player

import com.melox.player.model.Track
import com.melox.player.playlist.PlaylistFileFormat
import com.melox.player.playlist.PlaylistFileManager
import com.melox.player.playlist.PlaylistStore
import java.nio.file.Files
import java.nio.file.Path
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue
import org.junit.jupiter.api.io.TempDir

class PlaylistStoreTest {
    @TempDir
    lateinit var temporaryDirectory: Path

    @Test
    fun persistsPlaylistOrderNamesCoversAndTracks() {
        val store = PlaylistStore(temporaryDirectory)
        val track = Track.fallback(temporaryDirectory.resolve("song.mp3")).copy(artist = "Artist", durationMs = 123_000)
        val cover = temporaryDirectory.resolve("cover.img")
        val playlist = UserPlaylist(name = "Name", tracks = listOf(track), id = "playlist-id", customCover = cover)
        store.save(listOf(playlist))

        val restored = store.load().single()
        assertEquals("playlist-id", restored.id)
        assertEquals("Name", restored.name)
        assertEquals(cover, restored.customCover)
        assertEquals(listOf(track.id), restored.tracks.map { it.id })
        assertEquals("Artist", restored.tracks.single().artist)
        assertEquals(123_000, restored.tracks.single().durationMs)
    }

    @Test
    fun importsRelativePathsAndExportsPlaylistFormats() {
        val track = Track.fallback(temporaryDirectory.resolve("song.mp3")).copy(artist = "Artist", album = "Album", durationMs = 123_000)
        val input = temporaryDirectory.resolve("input.m3u")
        Files.writeString(input, "#EXTM3U\n#EXTINF:123,Artist - song\nsong.mp3\n")

        val imported = PlaylistFileManager.read(input, listOf(track))
        assertEquals("input", imported.name)
        assertEquals(listOf(track), imported.tracks)
        assertEquals(1, imported.referenceCount)

        val output = temporaryDirectory.resolve("output.m3u8")
        PlaylistFileManager.write(output, PlaylistFileFormat.M3U8, imported.tracks)
        val exported = Files.readString(output)
        assertTrue(exported.startsWith("#EXTM3U"))
        assertTrue(exported.contains("#EXTINF:123,Artist - song"))
        assertTrue(exported.contains(track.id))

        val details = temporaryDirectory.resolve("output.songs.txt")
        PlaylistFileManager.write(details, PlaylistFileFormat.TXT_DETAILS, imported.tracks)
        assertTrue(Files.readString(details).contains("song - Artist - Album"))
    }
}
