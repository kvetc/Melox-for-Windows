package com.melox.player.playback

import java.nio.file.Files
import java.nio.file.Path
import kotlin.math.abs
import kotlin.test.Test
import kotlin.test.assertTrue
import kotlinx.coroutines.runBlocking
import org.junit.jupiter.api.Assumptions.assumeTrue

class VlcBeatNetAudioDecoderTest {
    @Test
    fun decodesAnOfflineWindowWithoutPlayingIt() = runBlocking {
        val audio = System.getenv("MELOX_TEST_AUDIO")?.let(Path::of)
        assumeTrue(audio != null && Files.isRegularFile(audio), "Set MELOX_TEST_AUDIO to run the VLC integration test")
        VlcBeatNetAudioDecoder().use { decoder ->
            val started = System.nanoTime()
            val samples = decoder.decode(requireNotNull(audio), 0L, BeatNetAutoMixAnalyzer.WINDOW_DURATION_MS)
            val elapsedMs = (System.nanoTime() - started) / 1_000_000L
            assertTrue(samples.size == BeatNetPcmBuffer.SAMPLE_RATE * 32)
            assertTrue(samples.any { abs(it) > 0.0001f })
            assertTrue(samples.all { it.isFinite() })
            println("BeatNet offline decode: ${elapsedMs}ms")
        }
        Unit
    }
}
