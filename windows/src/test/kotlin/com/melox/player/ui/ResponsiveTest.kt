package com.melox.player.ui

import androidx.compose.ui.unit.dp
import com.melox.player.model.LyricsUiState
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class ResponsiveTest {
    @Test
    fun usesOriginalWideLayoutBreakpoints() {
        assertFalse(isMiuixWideLayout(599.dp, 800.dp))
        assertFalse(isMiuixWideLayout(700.dp, 900.dp))
        assertTrue(isMiuixWideLayout(600.dp, 700.dp))
        assertTrue(isMiuixWideLayout(840.dp, 1_000.dp))
    }

    @Test
    fun playerUsesItsOwnWiderBreakpoints() {
        assertFalse(isPlayerWideLayout(700.dp, 700.dp))
        assertFalse(isPlayerWideLayout(840.dp, 1_100.dp))
        assertTrue(isPlayerWideLayout(780.dp, 700.dp))
        assertTrue(isPlayerWideLayout(1_020.dp, 1_200.dp))
        assertTrue(isMiuixWideLayout(840.dp, 1_100.dp))
    }

    @Test
    fun widePlayerWidthShrinksContinuouslyTowardSixtyPercent() {
        assertEquals(1f, widePlayerContentWidthFraction(1_440.dp))
        assertEquals(0.86f, widePlayerContentWidthFraction(1_920.dp), 0.001f)
        assertEquals(0.6f, widePlayerContentWidthFraction(1_000_000_000.dp), 0.0001f)
        assertTrue(widePlayerContentWidthFraction(1_920.dp) < 1f)
    }

    @Test
    fun artworkLyricsLayoutWaitsForTheNextTrackResult() {
        assertTrue(nextArtworkLyricsVisibility(true, true, LyricsUiState.Loading, "next"))
        assertFalse(nextArtworkLyricsVisibility(false, true, LyricsUiState.Loading, "next"))
        assertFalse(nextArtworkLyricsVisibility(true, true, LyricsUiState.Unavailable, "next"))
        assertFalse(nextArtworkLyricsVisibility(true, false, LyricsUiState.Loading, "next"))
    }

    @Test
    fun gridUsesAvailableLogicalWidth() {
        assertEquals(2, responsiveGridColumnCount(320.dp))
        assertEquals(2, responsiveGridColumnCount(500.dp))
        assertEquals(3, responsiveGridColumnCount(516.dp))
        assertEquals(6, responsiveGridColumnCount(1_200.dp))
    }
}
