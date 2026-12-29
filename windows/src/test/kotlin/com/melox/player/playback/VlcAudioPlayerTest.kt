package com.melox.player.playback

import java.nio.file.Files
import java.nio.file.Path
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import org.junit.jupiter.api.Assumptions.assumeTrue

class VlcAudioPlayerTest {
    @Test
    fun compensatesVlcCubicVolumeCurve() {
        val corrected = vlcFadeMultiplier(0.5f)
        assertEquals(0.5f, corrected * corrected * corrected, 0.0001f)
        assertEquals(0.5f, vlcFadeMultiplier(0.125f), 0.0001f)
        assertEquals(0f, vlcFadeMultiplier(0f))
        assertEquals(1f, vlcFadeMultiplier(1f))
    }

    @Test
    fun appliesSeekRequestedImmediatelyAfterPlay() = runBlocking {
        val audio = System.getenv("MELOX_TEST_AUDIO")?.let(Path::of)
        assumeTrue(audio != null && Files.isRegularFile(audio), "Set MELOX_TEST_AUDIO to run the VLC integration test")
        val audioPath = requireNotNull(audio)
        VlcAudioPlayer().use { player ->
            player.setVolume(0)
            player.play(audioPath)
            player.seekTo(1_500L)
            withTimeout(10_000) { player.state.first { it.status == PlaybackStatus.PLAYING } }
            withTimeout(5_000) { player.state.first { it.positionMs >= 1_500L } }
            delay(300L)
            assertEquals(true, player.state.value.positionMs >= 1_500L)

            player.play(audioPath)
            withTimeout(10_000) { player.state.first { it.status == PlaybackStatus.PLAYING } }
            player.seekTo(2_000L)
            withTimeout(5_000) { player.state.first { it.positionMs >= 2_000L } }
            delay(300L)
            assertEquals(true, player.state.value.positionMs >= 2_000L)
        }
    }

    @Test
    fun playsAndControlsRealAudio() = runBlocking {
        val audio = System.getenv("MELOX_TEST_AUDIO")?.let(Path::of)
        assumeTrue(audio != null && Files.isRegularFile(audio), "Set MELOX_TEST_AUDIO to run the VLC integration test")
        val audioPath = requireNotNull(audio)
        VlcAudioPlayer().use { player ->
            player.setVolume(0)
            player.play(audioPath)
            withTimeout(10_000) {
                player.state.first { it.status == PlaybackStatus.PLAYING }
            }
            withTimeout(5_000) {
                player.state.first { it.positionMs > 100L }
            }
            player.togglePause()
            withTimeout(5_000) {
                player.state.first { it.status == PlaybackStatus.PAUSED }
            }
            player.seekTo(250L)
            player.setVolume(0)
            assertEquals(0, player.state.value.volume)
            player.stop()
            withTimeout(5_000) {
                player.state.first { it.status == PlaybackStatus.IDLE }
            }
            repeat(12) {
                player.play(audioPath)
                withTimeout(10_000) {
                    player.state.first { it.status == PlaybackStatus.PLAYING }
                }
                player.stop()
                withTimeout(5_000) {
                    player.state.first { it.status == PlaybackStatus.IDLE }
                }
            }
            player.close()
            player.close()
        }
    }

    @Test
    fun appliesSpeedPauseFadeAndCrossfadeToRealAudio() = runBlocking {
        val audio = System.getenv("MELOX_TEST_AUDIO")?.let(Path::of)
        assumeTrue(audio != null && Files.isRegularFile(audio), "Set MELOX_TEST_AUDIO to run the VLC integration test")
        val audioPath = requireNotNull(audio)
        VlcAudioPlayer().use { player ->
            player.setVolume(0)
            player.setPlaybackSpeed(1.25f)
            player.play(audioPath, 250L, 1f)
            withTimeout(10_000) { player.state.first { it.status == PlaybackStatus.PLAYING } }
            withTimeout(5_000) { player.state.first { it.positionMs >= 250L } }

            player.setPauseFadeEnabled(true)
            player.togglePause()
            withTimeout(5_000) { player.state.first { it.status == PlaybackStatus.PAUSED } }
            player.togglePause()
            withTimeout(5_000) { player.state.first { it.status == PlaybackStatus.PLAYING } }

            player.crossfadeTo(audioPath, 3, 1f)
            withTimeout(5_000) { player.state.first { it.status == PlaybackStatus.PLAYING } }
            delay(3_200L)
            assertEquals(PlaybackStatus.PLAYING, player.state.value.status)
            player.play(audioPath)
            withTimeout(5_000) { player.state.first { it.status == PlaybackStatus.PLAYING } }
            player.togglePause()
            withTimeout(5_000) { player.state.first { it.status == PlaybackStatus.PAUSED } }
            player.togglePause()
            withTimeout(5_000) { player.state.first { it.status == PlaybackStatus.PLAYING } }
            player.crossfadeTo(audioPath, 3, 1f)
            withTimeout(5_000) { player.state.first { it.status == PlaybackStatus.PLAYING } }
            delay(3_200L)
            assertEquals(PlaybackStatus.PLAYING, player.state.value.status)
            player.stop()
            withTimeout(5_000) { player.state.first { it.status == PlaybackStatus.IDLE } }
        }
        Unit
    }

    @Test
    fun rapidPauseAndCrossfadeCallsDoNotBlockTheCaller() = runBlocking {
        val audio = System.getenv("MELOX_TEST_AUDIO")?.let(Path::of)
        assumeTrue(audio != null && Files.isRegularFile(audio), "Set MELOX_TEST_AUDIO to run the VLC integration test")
        val audioPath = requireNotNull(audio)
        VlcAudioPlayer().use { player ->
            player.setVolume(0)
            player.setPauseFadeEnabled(true)
            player.play(audioPath)
            withTimeout(10_000) { player.state.first { it.status == PlaybackStatus.PLAYING } }
            repeat(20) { iteration ->
                player.togglePause()
                player.togglePause()
                if (iteration % 3 == 0) player.crossfadeTo(audioPath, 3, 1f)
            }
            player.play(audioPath)
            withTimeout(10_000) { player.state.first { it.status == PlaybackStatus.PLAYING } }
            player.stop()
            withTimeout(5_000) { player.state.first { it.status == PlaybackStatus.IDLE } }
        }
        Unit
    }

    @Test
    fun keepsPlayingStatusWhileChangingTracks() = runBlocking {
        val audio = System.getenv("MELOX_TEST_AUDIO")?.let(Path::of)
        assumeTrue(audio != null && Files.isRegularFile(audio), "Set MELOX_TEST_AUDIO to run the VLC integration test")
        val audioPath = requireNotNull(audio)
        VlcAudioPlayer().use { player ->
            player.setVolume(0)
            player.play(audioPath)
            withTimeout(10_000) { player.state.first { it.status == PlaybackStatus.PLAYING } }

            player.play(audioPath)
            assertEquals(PlaybackStatus.PLAYING, player.state.value.status)
            delay(500L)
            assertEquals(PlaybackStatus.PLAYING, player.state.value.status)

            player.crossfadeTo(audioPath, 3, 1f)
            assertEquals(PlaybackStatus.PLAYING, player.state.value.status)
            delay(500L)
            assertEquals(PlaybackStatus.PLAYING, player.state.value.status)

            player.stop()
            withTimeout(5_000) { player.state.first { it.status == PlaybackStatus.IDLE } }
        }
        Unit
    }

    @Test
    fun playsSupportedFormatsWithPackagedPlugins() = runBlocking {
        val directory = System.getenv("MELOX_TEST_AUDIO_DIR")?.let(Path::of)
        assumeTrue(directory != null && Files.isDirectory(directory), "Set MELOX_TEST_AUDIO_DIR to run the audio format integration test")
        val files = Files.list(requireNotNull(directory)).use { paths ->
            paths.filter { Files.isRegularFile(it) }.sorted().toList()
        }
        assumeTrue(files.isNotEmpty())
        VlcAudioPlayer().use { player ->
            player.setVolume(0)
            for (audio in files) {
                player.play(audio)
                val status = withTimeout(10_000) {
                    player.state.first { it.status == PlaybackStatus.PLAYING || it.status == PlaybackStatus.ERROR }.status
                }
                assertEquals(PlaybackStatus.PLAYING, status, audio.fileName.toString())
                player.stop()
                withTimeout(5_000) {
                    player.state.first { it.status == PlaybackStatus.IDLE }
                }
            }
        }
    }
}
