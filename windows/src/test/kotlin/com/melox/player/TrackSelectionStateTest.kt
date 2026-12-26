package com.melox.player

import com.melox.player.ui.TrackSelectionState
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class TrackSelectionStateTest {
    @Test
    fun togglesIndividualTracksAndSelectsShiftRange() {
        val selection = TrackSelectionState()
        val ids = listOf("a", "b", "c", "d")
        selection.start("b")
        selection.toggle("c")
        assertEquals(setOf("b", "c"), selection.selectedIds)

        selection.selectRange(ids, "d")
        assertEquals(setOf("b", "c", "d"), selection.selectedIds)
        selection.selectRange(ids, "a")
        assertEquals(ids.toSet(), selection.selectedIds)

        selection.toggleAll(ids)
        assertTrue(selection.selectedIds.isEmpty())
        selection.clear()
        assertTrue(!selection.selectionMode)
    }

    @Test
    fun shiftClicksAlternateBetweenNewAnchorAndRangeEnd() {
        val selection = TrackSelectionState()
        val ids = listOf("a", "b", "c", "d", "e", "f")

        selection.selectRange(ids, "b")
        assertEquals(setOf("b"), selection.selectedIds)
        selection.selectRange(ids, "d")
        assertEquals(setOf("b", "c", "d"), selection.selectedIds)
        selection.selectRange(ids, "f")
        assertEquals(setOf("b", "c", "d", "f"), selection.selectedIds)
        selection.selectRange(ids, "e")
        assertEquals(setOf("b", "c", "d", "e", "f"), selection.selectedIds)

        selection.toggle("c")
        selection.selectRange(ids, "b")
        assertEquals(setOf("b", "d", "e", "f"), selection.selectedIds)
    }
}
