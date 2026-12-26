package com.melox.player.ui

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class PageTransitionsTest {
    @Test
    fun animatesOnlySecondaryDepthChanges() {
        assertTrue(shouldAnimateSecondaryPage(0, 1, primaryPageChanged = false, wideShortcutChanged = false))
        assertTrue(shouldAnimateSecondaryPage(2, 1, primaryPageChanged = false, wideShortcutChanged = false))
        assertFalse(shouldAnimateSecondaryPage(1, 1, primaryPageChanged = false, wideShortcutChanged = false))
    }

    @Test
    fun keepsDeeperPageAboveDuringConsecutivePops() {
        assertEquals(1f, miuixPushTransform(forward = false, targetDepth = 1).targetContentZIndex)
        assertEquals(0f, miuixPushTransform(forward = false, targetDepth = 0).targetContentZIndex)
        assertEquals(2f, miuixPushTransform(forward = true, targetDepth = 2).targetContentZIndex)
    }

    @Test
    fun skipsPrimaryAndWideShortcutNavigation() {
        assertFalse(shouldAnimateSecondaryPage(1, 0, primaryPageChanged = true, wideShortcutChanged = false))
        assertFalse(shouldAnimateSecondaryPage(2, 1, primaryPageChanged = false, wideShortcutChanged = true))
    }
}
