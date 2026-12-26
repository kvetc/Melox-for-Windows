package com.melox.player.settings

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class PlaybackSettingsTest {
    @Test
    fun normalizesSpeedAndCrossfadeValues() {
        assertEquals(0.25f, normalizePlaybackSpeed(-1f))
        assertEquals(1f, normalizePlaybackSpeed(Float.NaN))
        assertEquals(1.55f, normalizePlaybackSpeed(1.56f))
        assertEquals(3f, normalizePlaybackSpeed(8f))
        assertEquals(3, normalizeCrossfadeSeconds(1))
        assertEquals(4, normalizeCrossfadeSeconds(4))
        assertEquals(10, normalizeCrossfadeSeconds(30))
    }

    @Test
    fun calculatesAutomaticLyricSizeAndDisplayScale() {
        assertEquals(32, automaticLyricSizeSp(360f))
        assertEquals(36, automaticLyricSizeSp(720f))
        assertEquals(40, automaticLyricSizeSp(1080f))
        assertEquals(44, automaticLyricSizeSp(1440f))
        assertEquals(24, automaticLyricSizeSp(-1_000f))
        assertEquals(64, automaticLyricSizeSp(4_000f))

        val settings = AppSettings(musicFolder = java.nio.file.Path.of("music"))
        assertEquals(36, effectiveLyricSizeSp(settings, 720f))
        assertEquals(48, effectiveLyricSizeSp(settings.copy(autoLyricSize = false, lyricFontScale = 2f), 720f))
        assertEquals(90, normalizeDisplayScalePercent(80))
        assertEquals(95, normalizeDisplayScalePercent(95))
        assertEquals(120, normalizeDisplayScalePercent(125))
    }

    @Test
    fun normalizesLyricSizeTo24Through64() {
        assertEquals(1f, normalizeLyricFontScale(0.5f))
        assertEquals(8f / 3f, normalizeLyricFontScale(4f))
        assertEquals(1f, normalizeLyricFontScale(Float.NaN))
    }

    @Test
    fun playbackAppearanceDefaultsAndRoundTrip() {
        val defaults = settingsFromProperties(java.util.Properties())
        assertFalse(defaults.circularArtwork)
        assertEquals(PlaybackBackgroundStyle.DYNAMIC_FLOW, defaults.playbackBackgroundStyle)
        assertEquals(PlaybackColorStyle.THEME, defaults.dynamicFlowStyle)

        val settings = defaults.copy(
            circularArtwork = true,
            playbackBackgroundStyle = PlaybackBackgroundStyle.BLURRED_ARTWORK,
            dynamicFlowStyle = PlaybackColorStyle.ADAPTIVE,
        )
        val restored = settingsFromProperties(settings.toProperties())
        assertTrue(restored.circularArtwork)
        assertEquals(settings.playbackBackgroundStyle, restored.playbackBackgroundStyle)
        assertEquals(settings.dynamicFlowStyle, restored.dynamicFlowStyle)
    }

    @Test
    fun flowThemeAndAdaptiveRules() {
        assertTrue(PlaybackColorStyle.THEME.isDark(appDark = true))
        assertFalse(PlaybackColorStyle.THEME.isDark(appDark = false))
        assertTrue(PlaybackColorStyle.DARK.isDark(appDark = false))
        assertFalse(PlaybackColorStyle.LIGHT.isDark(appDark = true))
        assertTrue(PlaybackColorStyle.ADAPTIVE.isDark(appDark = false, artworkDark = true))
        assertFalse(PlaybackColorStyle.ADAPTIVE.isDark(appDark = true, artworkDark = false))
        assertTrue(PlaybackColorStyle.ADAPTIVE.isDark(appDark = true, artworkDark = null))
    }
}
