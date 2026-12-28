package com.melox.player.settings

import kotlin.math.roundToInt

enum class TrackTransitionMode(val title: String) {
    DEFAULT("默认"),
    CROSSFADE("交叉淡化"),
    SMART("智能过渡"),
}

val PLAYBACK_SPEED_VALUES: List<Float> = (5..60).map { it * 5 / 100f }

fun normalizePlaybackSpeed(speed: Float): Float =
    if (speed.isFinite()) {
        PLAYBACK_SPEED_VALUES[((speed - 0.25f) / 0.05f).roundToInt().coerceIn(0, PLAYBACK_SPEED_VALUES.lastIndex)]
    } else {
        1f
    }

fun normalizeCrossfadeSeconds(seconds: Int): Int = seconds.coerceIn(3, 10)

fun normalizeLyricFontScale(scale: Float): Float =
    if (scale.isFinite()) scale.coerceIn(1f, 8f / 3f) else 1f

fun normalizeLyricFontWeight(weight: Int): Int = weight.coerceIn(100, 900)

fun automaticLyricSizeSp(windowWidthDp: Float): Int =
    if (windowWidthDp.isFinite()) (28f + windowWidthDp / 90f).roundToInt().coerceIn(24, 64) else 32

fun effectiveLyricSizeSp(settings: AppSettings, windowWidthDp: Float): Int =
    if (settings.autoLyricSize) automaticLyricSizeSp(windowWidthDp)
    else (24f * settings.lyricFontScale).roundToInt().coerceIn(24, 64)

fun normalizeDisplayScalePercent(percent: Int): Int = ((percent + 2) / 5 * 5).coerceIn(90, 120)
