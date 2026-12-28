package com.melox.player.playback

import java.nio.file.Files
import java.nio.file.Path
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import org.junit.jupiter.api.Assumptions.assumeTrue

class SmartVlcTransitionTest {
    @Test
    fun executesDualDeckRatesDriftCorrectionAndEqualizerWithoutPcmOutput() = runBlocking {
        val audio = System.getenv("MELOX_TEST_AUDIO")?.let(Path::of)
        assumeTrue(audio != null && Files.isRegularFile(audio), "Set MELOX_TEST_AUDIO to run the VLC integration test")
        VlcAudioPlayer().use { player ->
            player.setVolume(0)
            player.play(requireNotNull(audio))
            withTimeout(10_000) { player.state.first { it.status == PlaybackStatus.PLAYING } }
            val plan = SmartAutoMixPlan(
                outgoingStartMs = player.state.value.positionMs,
                incomingStartMs = 500L,
                durationMs = 3_000L,
                outgoingEndRate = 1.02f,
                incomingStartRate = 0.98f,
                confidence = 0.8,
            ).apply {
                style = TransitionStyle.BASS_SWAP
                beatLocked = true
            }

            player.smartTransitionTo(audio, plan, 3_000L, 1f, publishSmartTransition = true)

            val active = withTimeout(2_000) {
                player.state.first { it.transitionInProgress && it.smartTransitionId != 0L }
            }
            assertEquals(PlaybackStatus.PLAYING, active.status)
            withTimeout(15_000) {
                player.state.first { !it.transitionInProgress && it.smartTransitionId == 0L }
            }
            assertEquals(PlaybackStatus.PLAYING, player.state.value.status)
            assertTrue(player.state.value.positionMs >= 0L)
        }
        Unit
    }
}
