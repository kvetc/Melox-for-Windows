package com.melox.player.playback

import java.nio.file.Files
import java.nio.file.Path
import kotlin.test.Test
import kotlin.test.assertNotNull
import kotlin.test.assertTrue
import kotlinx.coroutines.runBlocking
import org.junit.jupiter.api.Assumptions.assumeTrue

class BeatNetAutoMixAnalyzerTest {
    @Test
    fun analyzesRealAudioWithTheNativeModel() = runBlocking {
        val audio = System.getenv("MELOX_TEST_AUDIO")?.let(Path::of)
        assumeTrue(audio != null && Files.isRegularFile(audio), "Set MELOX_TEST_AUDIO to run the BeatNet integration test")
        VlcBeatNetAudioDecoder().use { decoder ->
            BeatNetAutoMixAnalyzer(decoder).use { analyzer ->
                val started = System.nanoTime()
                val pair = analyzer.analyzePair(
                    "outgoing",
                    requireNotNull(audio),
                    40_000L,
                    "incoming",
                    audio,
                )
                val elapsedMs = (System.nanoTime() - started) / 1_000_000L
                assertNotNull(pair.outgoing.dynamics)
                assertNotNull(pair.incoming.dynamics)
                assertTrue(pair.outgoing.bpm > 0.0)
                assertTrue(pair.incoming.bpm > 0.0)
                assertTrue(pair.outgoing.beatsMs.isNotEmpty())
                assertTrue(pair.incoming.beatsMs.isNotEmpty())
                println(
                    "BeatNet native analysis: ${elapsedMs}ms, " +
                        "BPM=${pair.outgoing.bpm}/${pair.incoming.bpm}, " +
                        "confidence=${pair.outgoing.confidence}/${pair.incoming.confidence}",
                )
            }
        }
        Unit
    }
}
