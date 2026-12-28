package com.melox.player.playback

import java.nio.file.Files
import java.nio.file.Path
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertSame
import kotlin.test.assertTrue
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import org.junit.jupiter.api.Assumptions.assumeTrue
import uk.co.caprica.vlcj.player.base.MediaPlayer

class SmartVlcTransitionTest {
    @Test
    fun executesDualDeckRatesDriftCorrectionAndEqualizerWithoutPcmOutput() = runBlocking {
        val audio = System.getenv("MELOX_TEST_AUDIO")?.let(Path::of)
        assumeTrue(audio != null && Files.isRegularFile(audio), "Set MELOX_TEST_AUDIO to run the VLC integration test")
        val helperField = VlcAudioPlayer::class.java.getDeclaredField("helper").apply { isAccessible = true }
        val helperCurrentField = VlcAudioPlayer::class.java.getDeclaredField("helperCurrent").apply { isAccessible = true }
        val playerField = VlcAudioPlayer::class.java.getDeclaredField("player").apply { isAccessible = true }
        VlcAudioPlayer().use { player ->
            player.setVolume(2)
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

            player.smartTransitionTo(audio, plan, 3_000L, 0.5f, publishSmartTransition = true)

            val active = withTimeout(2_000) {
                player.state.first { it.transitionInProgress && it.smartTransitionId != 0L }
            }
            assertEquals(PlaybackStatus.PLAYING, active.status)
            withTimeout(15_000) {
                player.state.first { !it.transitionInProgress && it.smartTransitionId == 0L }
            }
            assertEquals(PlaybackStatus.PLAYING, player.state.value.status)
            assertTrue(helperCurrentField.getBoolean(player))
            val smartDeck = assertNotNull(helperField.get(player) as? VlcPlayerProcess)
            assertEquals(1, smartDeck.requestedVolume)
            assertTrue(smartDeck.playing)

            player.play(audio)
            delay(400L)
            val firstManualDeck = assertNotNull(helperField.get(player) as? VlcPlayerProcess)
            assertSame(smartDeck, firstManualDeck)
            assertEquals(2, firstManualDeck.requestedVolume)
            assertTrue(firstManualDeck.playing)

            player.play(audio)
            delay(400L)
            val secondManualDeck = assertNotNull(helperField.get(player) as? VlcPlayerProcess)
            assertSame(smartDeck, secondManualDeck)
            assertEquals(2, secondManualDeck.requestedVolume)
            assertTrue(secondManualDeck.playing)

            player.smartTransitionTo(audio, plan, 3_000L, 1f, publishSmartTransition = true)
            withTimeout(15_000) {
                player.state.first { it.transitionInProgress && it.smartTransitionId != 0L }
            }
            withTimeout(15_000) {
                player.state.first { !it.transitionInProgress && it.smartTransitionId == 0L }
            }
            assertTrue(!helperCurrentField.getBoolean(player))
            val nativeDeck = playerField.get(player) as MediaPlayer
            assertEquals(2, nativeDeck.audio().volume())
            assertEquals(VLC_FLAT_EQUALIZER_PREAMP_DB, nativeDeck.audio().equalizer().preamp())
            assertTrue(nativeDeck.audio().equalizer().amps().all { it == 0f })
            assertTrue(nativeDeck.status().isPlaying)

            player.play(audio)
            delay(400L)
            assertSame(nativeDeck, playerField.get(player))
            assertEquals(2, nativeDeck.audio().volume())
            assertTrue(nativeDeck.status().isPlaying)
        }
        Unit
    }
}
