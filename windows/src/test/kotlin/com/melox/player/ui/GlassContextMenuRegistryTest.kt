package com.melox.player.ui

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class GlassContextMenuRegistryTest {
    @Test
    fun rightClickingAnotherMenuAreaClosesThePreviousMenuAndOpensTheNewOne() {
        val registry = GlassContextMenuRegistry()
        var firstOpened = 0
        var firstClosed = 0
        var secondOpened = 0
        var secondOffset = Offset.Zero
        val first = GlassContextMenuTarget(
            onOpen = { firstOpened++ },
            onClose = { firstClosed++ },
        ).apply { bounds = Rect(0f, 0f, 100f, 100f) }
        val second = GlassContextMenuTarget(
            onOpen = { localOffset ->
                secondOpened++
                secondOffset = localOffset
            },
            onClose = {},
        ).apply { bounds = Rect(100f, 0f, 200f, 100f) }
        registry.register(first)
        registry.register(second)

        registry.open(first, Offset(10f, 20f))
        assertTrue(registry.openAt(Offset(150f, 20f)))

        assertEquals(1, firstOpened)
        assertEquals(1, firstClosed)
        assertEquals(1, secondOpened)
        assertEquals(Offset(50f, 20f), secondOffset)
    }

    @Test
    fun rightClickingOutsideEveryMenuAreaClosesTheActiveMenu() {
        val registry = GlassContextMenuRegistry()
        var closed = 0
        val target = GlassContextMenuTarget(onOpen = {}, onClose = { closed++ })
            .apply { bounds = Rect(0f, 0f, 100f, 100f) }
        registry.register(target)
        registry.open(target, Offset.Zero)

        assertFalse(registry.openAt(Offset(300f, 300f)))
        assertEquals(1, closed)
        assertFalse(registry.openAt(Offset(300f, 300f)))
        assertEquals(1, closed)
    }

    @Test
    fun playerMenuDoesNotFallThroughToAnUnderlyingPageTarget() {
        val registry = GlassContextMenuRegistry()
        var underlyingOpened = 0
        var lyricClosed = 0
        val underlyingTrack = GlassContextMenuTarget(
            onOpen = { underlyingOpened++ },
            onClose = {},
        ).apply { bounds = Rect(0f, 0f, 300f, 300f) }
        val lyric = GlassContextMenuTarget(
            onOpen = {},
            onClose = { lyricClosed++ },
            layer = GLASS_CONTEXT_MENU_LAYER_PLAYER,
        ).apply { bounds = Rect(0f, 0f, 100f, 100f) }
        registry.register(underlyingTrack)
        registry.register(lyric)
        registry.open(lyric, Offset.Zero)

        assertFalse(registry.openAt(Offset(150f, 150f)))

        assertEquals(0, underlyingOpened)
        assertEquals(1, lyricClosed)
    }
}
