package com.melox.player.ui

import kotlin.math.abs
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class MiniPlayerArtworkTest {
    @Test
    fun flipUsesDirectionChangesFaceAtCenterAndBlurOnlyDuringMotion() {
        val forward = artworkFlipFrame(0.25f, 1)
        assertFalse(forward.showBack)
        assertEquals(45f, forward.rotationY)
        assertTrue(forward.blurFraction > 0f)
        assertTrue(forward.translationFraction < 0f)
        assertEquals(0.04f, abs(forward.translationFraction), 0.0001f)

        val backward = artworkFlipFrame(0.25f, -1)
        assertEquals(-45f, backward.rotationY)
        assertTrue(backward.translationFraction > 0f)
        assertTrue(artworkFlipFrame(0.75f, 1).translationFraction > 0f)

        val center = artworkFlipFrame(0.5f, 1)
        assertTrue(center.showBack)
        assertEquals(90f, abs(center.rotationY))

        assertEquals(0f, artworkFlipFrame(0f, 1).blurFraction)
        assertEquals(0f, artworkFlipFrame(1f, 1).blurFraction)
    }
}
