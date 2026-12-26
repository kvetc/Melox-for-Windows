package com.melox.player.playback

import java.nio.file.Path
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import org.junit.jupiter.api.io.TempDir

class PlaybackSessionStoreTest {
    @TempDir
    lateinit var directory: Path

    @Test
    fun playbackSessionSurvivesReloadAndCanBeCleared() {
        val store = PlaybackSessionStore(directory)
        val session = StoredPlaybackSession(
            queuePaths = listOf("C:\\Music\\first.mp3", "C:\\Music\\second.mp3"),
            currentTrackPath = "C:\\Music\\second.mp3",
            positionMs = 12_345L,
            playbackMode = PlaybackMode.RANDOM,
            sourceQueuePaths = listOf("C:\\Music\\first.mp3", "C:\\Music\\second.mp3"),
        )
        store.save(session)
        assertEquals(session, PlaybackSessionStore(directory).load())

        store.save(null)
        assertNull(PlaybackSessionStore(directory).load())
    }

    @Test
    fun replayGainUsesTrackDecibels() {
        assertEquals(1f, replayGainMultiplier(null))
        assertEquals(2f, replayGainMultiplier(20.0 * kotlin.math.log10(2.0)))
        assertEquals(1f, replayGainMultiplier(Double.NaN))
    }
}
