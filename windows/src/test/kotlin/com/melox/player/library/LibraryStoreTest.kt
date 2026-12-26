package com.melox.player.library

import com.melox.player.model.Track
import java.nio.file.Path
import kotlin.test.Test
import kotlin.test.assertEquals
import org.junit.jupiter.api.io.TempDir

class LibraryStoreTest {
    @TempDir
    lateinit var temporaryDirectory: Path

    @Test
    fun cachedTracksSurviveReload() {
        val track = Track.fallback(temporaryDirectory.resolve("track.flac")).copy(
            artist = "Artist",
            durationMs = 180_000,
            bitrateBitsPerSecond = 900_000,
            sampleRateHz = 96_000,
            bitDepth = 24,
            trackNumber = 3,
        )
        val store = LibraryStore(temporaryDirectory)
        store.save(listOf(track))
        assertEquals(listOf(track), LibraryStore(temporaryDirectory).load())
    }
}
