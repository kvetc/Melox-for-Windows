package com.melox.player.model

import java.nio.file.Path
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class AudioQualityTest {
    private fun track(
        name: String,
        bitrate: Int? = null,
        sampleRate: Int? = null,
        bitDepth: Int? = null,
    ) = Track(
        path = Path.of(name),
        title = "test",
        artist = null,
        album = null,
        durationMs = 0,
        modifiedMs = 0,
        bitrateBitsPerSecond = bitrate,
        sampleRateHz = sampleRate,
        bitDepth = bitDepth,
    )

    @Test
    fun usesActualAudioProperties() {
        assertEquals(AudioQuality.HQ, track("320.mp3", bitrate = 320_000).resolveAudioQuality())
        assertNull(track("256.mp3", bitrate = 256_000).resolveAudioQuality())
        assertNull(track("unknown.mp3").resolveAudioQuality())
        assertEquals(AudioQuality.SQ, track("cd.flac", sampleRate = 44_100, bitDepth = 16).resolveAudioQuality())
        assertEquals(AudioQuality.HI_RES, track("hires.flac", sampleRate = 44_100, bitDepth = 24).resolveAudioQuality())
        assertEquals(AudioQuality.RAW, track("raw.wav", sampleRate = 192_000, bitDepth = 32).resolveAudioQuality())
        assertEquals(AudioQuality.SQ, track("16bit.wav", sampleRate = 192_000, bitDepth = 16).resolveAudioQuality())
    }
}
