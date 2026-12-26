package com.melox.player.library

import java.io.ByteArrayInputStream
import java.nio.file.Files
import java.nio.file.Path
import javax.sound.sampled.AudioFormat
import javax.sound.sampled.AudioInputStream
import javax.sound.sampled.AudioSystem
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue
import kotlinx.coroutines.runBlocking
import org.junit.jupiter.api.Assumptions.assumeTrue
import org.junit.jupiter.api.io.TempDir

class MusicScannerTest {
    @TempDir
    lateinit var temporaryDirectory: Path

    @Test
    fun scansNestedAudioAndIgnoresOtherFiles() = runBlocking {
        val nested = Files.createDirectories(temporaryDirectory.resolve("Album"))
        Files.write(nested.resolve("First.mp3"), byteArrayOf(0, 1, 2))
        Files.write(nested.resolve("Second.FLAC"), byteArrayOf(0, 1, 2))
        Files.write(nested.resolve("cover.jpg"), byteArrayOf(0, 1, 2))
        val tracks = MusicScanner().scan(temporaryDirectory)
        assertEquals(2, tracks.size)
        assertTrue(tracks.all { it.title.isNotBlank() })
        assertTrue(tracks.none { it.path.fileName.toString() == "cover.jpg" })
    }

    @Test
    fun skipsAudioShorterThanSixtySecondsWhenEnabled() = runBlocking {
        fun writeWav(name: String, seconds: Int) {
            val format = AudioFormat(8_000f, 16, 1, true, false)
            val samples = 8_000 * seconds
            val audio = AudioInputStream(ByteArrayInputStream(ByteArray(samples * 2)), format, samples.toLong())
            AudioSystem.write(audio, javax.sound.sampled.AudioFileFormat.Type.WAVE, temporaryDirectory.resolve(name).toFile())
        }
        writeWav("short.wav", 1)
        writeWav("long.wav", 61)

        val tracks = MusicScanner().scan(temporaryDirectory, skipShortAudio = true)
        assertEquals(listOf("long"), tracks.map { it.path.fileName.toString().substringBeforeLast('.') })
    }

    @Test
    fun readsActualAudioProperties() = runBlocking {
        val audio = System.getenv("MELOX_TEST_AUDIO")?.let(Path::of)
        assumeTrue(audio != null && Files.isRegularFile(audio), "Set MELOX_TEST_AUDIO to run the metadata integration test")
        val audioPath = requireNotNull(audio)
        val track = MusicScanner().scan(audioPath.parent).firstOrNull { it.path == audioPath }
        assertTrue(track != null)
        assertTrue(track.fileSizeBytes > 0L)
        assertTrue(track.sampleRateHz?.let { it > 0 } == true)
        assertTrue(
            track.bitrateBitsPerSecond?.let { it >= 1_000 } == true,
            "bitrate=${track.bitrateBitsPerSecond}, sampleRate=${track.sampleRateHz}, bitDepth=${track.bitDepth}",
        )
    }
}
