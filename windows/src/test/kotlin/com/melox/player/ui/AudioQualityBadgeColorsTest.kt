package com.melox.player.ui

import androidx.compose.ui.graphics.Color
import com.melox.player.model.AudioQuality
import kotlin.test.Test
import kotlin.test.assertEquals

class AudioQualityBadgeColorsTest {
    @Test
    fun darkColorsMatchOriginalProject() {
        val expected = mapOf(
            AudioQuality.RAW to AudioQualityBadgeColors(Color(0xFFFF858D), Color(0xFF43191D)),
            AudioQuality.HI_RES to AudioQualityBadgeColors(Color(0xFFE8C34A), Color(0xFF3A3010)),
            AudioQuality.SQ to AudioQualityBadgeColors(Color(0xFFC294F4), Color(0xFF30203F)),
            AudioQuality.HQ to AudioQualityBadgeColors(Color(0xFF79B8FF), Color(0xFF102A43)),
        )

        expected.forEach { (quality, colors) ->
            val actual = audioQualityBadgeColors(quality, dark = true)
            assertEquals(colors, actual, quality.label)
            assertEquals(1f, actual.text.alpha)
            assertEquals(1f, actual.background.alpha)
        }
    }

    @Test
    fun lightColorsMatchOriginalProject() {
        val expected = mapOf(
            AudioQuality.RAW to AudioQualityBadgeColors(Color(0xFFE24D4D), Color(0xFFFFD6DA)),
            AudioQuality.HI_RES to AudioQualityBadgeColors(Color(0xFFB88600), Color(0xFFFFE1A8)),
            AudioQuality.SQ to AudioQualityBadgeColors(Color(0xFF8A5ED3), Color(0xFFE3D6FB)),
            AudioQuality.HQ to AudioQualityBadgeColors(Color(0xFF3A7DDE), Color(0xFFD2E4FF)),
        )

        expected.forEach { (quality, colors) ->
            val actual = audioQualityBadgeColors(quality, dark = false)
            assertEquals(colors, actual, quality.label)
            assertEquals(1f, actual.text.alpha)
            assertEquals(1f, actual.background.alpha)
        }
    }
}
