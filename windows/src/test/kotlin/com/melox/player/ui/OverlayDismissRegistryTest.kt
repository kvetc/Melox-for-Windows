package com.melox.player.ui

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class OverlayDismissRegistryTest {
    @Test
    fun dialogTextIsRetainedWhileClosing() {
        val retainer = DialogTextRetainer()
        retainer.update(show = true, nextTitle = "删除歌曲", nextSummary = "确定删除这首歌吗？")
        retainer.update(show = false, nextTitle = "隐藏歌曲", nextSummary = "确定隐藏“”吗？")
        assertEquals("删除歌曲", retainer.title)
        assertEquals("确定删除这首歌吗？", retainer.summary)
        retainer.update(show = true, nextTitle = "隐藏文件夹", nextSummary = "是否要隐藏文件夹 测试 的所有歌曲？")
        retainer.update(show = false, nextTitle = "隐藏文件夹", nextSummary = "是否要隐藏文件夹  的所有歌曲？")
        assertEquals("是否要隐藏文件夹 测试 的所有歌曲？", retainer.summary)
    }

    @Test
    fun modalAndSheetDismissOrderIsLifoWithinEachPriority() {
        val calls = mutableListOf<String>()
        val keys = listOf(Any(), Any(), Any(), Any())
        try {
            OverlayDismissRegistry.register(keys[0], modal = true) { calls += "modal-1" }
            OverlayDismissRegistry.register(keys[1], modal = false) { calls += "sheet-1" }
            OverlayDismissRegistry.register(keys[2], modal = true) { calls += "modal-2" }
            OverlayDismissRegistry.register(keys[3], modal = false) { calls += "sheet-2" }

            assertTrue(OverlayDismissRegistry.dismissModal())
            assertEquals(listOf("modal-2"), calls)
            assertTrue(OverlayDismissRegistry.dismissSheet())
            assertEquals(listOf("modal-2", "sheet-2"), calls)
            assertTrue(OverlayDismissRegistry.dismissModal())
            assertTrue(OverlayDismissRegistry.dismissSheet())
            assertEquals(listOf("modal-2", "sheet-2", "modal-1", "sheet-1"), calls)
            assertEquals(false, OverlayDismissRegistry.dismissModal())
            assertEquals(false, OverlayDismissRegistry.dismissSheet())
        } finally {
            keys.forEach(OverlayDismissRegistry::unregister)
        }
    }
}
