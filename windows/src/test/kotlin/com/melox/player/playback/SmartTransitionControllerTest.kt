package com.melox.player.playback

import com.melox.player.AppController
import com.melox.player.library.LibraryStore
import com.melox.player.library.MusicScanner
import com.melox.player.settings.AppSettings
import com.melox.player.settings.SettingsStore
import com.melox.player.settings.TrackTransitionMode
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.nio.file.Files
import java.nio.file.Path
import kotlin.math.sin
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import org.junit.jupiter.api.Assumptions.assumeTrue
import org.junit.jupiter.api.io.TempDir

class SmartTransitionControllerTest {
    @TempDir
    lateinit var temporaryDirectory: Path

    @Test
    fun analyzesAndAutomaticallyStartsARealSmartTransition() = runBlocking {
        assumeTrue(!System.getenv("MELOX_TEST_AUDIO").isNullOrBlank(), "Set MELOX_TEST_AUDIO to run the VLC integration test")
        val first = writeBeatAudio(temporaryDirectory.resolve("first.wav"))
        val second = writeBeatAudio(temporaryDirectory.resolve("second.wav"))
        val scanner = MusicScanner()
        val tracks = listOf(requireNotNull(scanner.read(first)), requireNotNull(scanner.read(second)))
        val settingsStore = SettingsStore(temporaryDirectory)
        settingsStore.save(
            AppSettings(
                musicFolder = temporaryDirectory,
                volume = 0,
                refreshLibraryOnStart = false,
                replayGainEnabled = false,
                playbackPauseFade = false,
                trackTransitionMode = TrackTransitionMode.SMART,
            ),
        )
        LibraryStore(temporaryDirectory).save(tracks)
        val player = VlcAudioPlayer()
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.Unconfined)
        val controller = AppController(scanner, player, settingsStore, scope)
        try {
            controller.play(tracks[0], tracks)
            val active = withTimeout(25_000) {
                controller.state.first {
                    it.currentTrack?.id == tracks[0].id && it.playback.transitionInProgress &&
                        it.playback.smartTransitionId != 0L
                }
            }
            assertEquals(tracks[0].id, active.currentTrack?.id)
            val handedOff = withTimeout(10_000) {
                controller.state.first { it.currentTrack?.id == tracks[1].id && it.playback.transitionInProgress }
            }
            assertEquals(tracks[1].id, handedOff.currentTrack?.id)
            withTimeout(15_000) {
                controller.state.first { !it.playback.transitionInProgress && it.playback.smartTransitionId == 0L }
            }
            assertEquals(PlaybackStatus.PLAYING, controller.state.value.playback.status)
        } finally {
            controller.close()
            scope.cancel()
        }
        Unit
    }

    private fun writeBeatAudio(path: Path): Path {
        val sampleRate = 22_050
        val frames = sampleRate * 8
        val data = ByteBuffer.allocate(frames * 2).order(ByteOrder.LITTLE_ENDIAN)
        repeat(frames) { index ->
            val time = index.toDouble() / sampleRate
            val pulse = if (time % 0.5 < 0.12) 1.0 else 0.3
            val sample = (12_000 * pulse * sin(2 * Math.PI * 220 * time)).toInt()
            data.putShort(sample.toShort())
        }
        val dataBytes = data.array()
        val wav = ByteBuffer.allocate(44 + dataBytes.size).order(ByteOrder.LITTLE_ENDIAN)
        wav.put("RIFF".toByteArray()).putInt(36 + dataBytes.size).put("WAVE".toByteArray())
        wav.put("fmt ".toByteArray()).putInt(16).putShort(1).putShort(1)
        wav.putInt(sampleRate).putInt(sampleRate * 2).putShort(2).putShort(16)
        wav.put("data".toByteArray()).putInt(dataBytes.size).put(dataBytes)
        Files.write(path, wav.array())
        return path
    }
}
