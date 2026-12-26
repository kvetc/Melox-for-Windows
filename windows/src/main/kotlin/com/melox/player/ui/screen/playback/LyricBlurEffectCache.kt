package com.melox.player.ui.screen.playback

import androidx.compose.ui.graphics.BlurEffect

internal class LyricBlurEffectCache {
    private val entries = object : LinkedHashMap<Float, BlurEffect>(64, 0.75f, true) {
        override fun removeEldestEntry(eldest: MutableMap.MutableEntry<Float, BlurEffect>): Boolean = size > 64
    }

    fun get(radius: Float): BlurEffect? = entries[radius]

    fun put(radius: Float, effect: BlurEffect) {
        entries[radius] = effect
    }
}
