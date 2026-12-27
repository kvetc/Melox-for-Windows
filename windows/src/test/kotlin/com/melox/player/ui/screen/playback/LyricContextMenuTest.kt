package com.melox.player.ui.screen.playback

import kotlin.test.Test
import kotlin.test.assertEquals

class LyricContextMenuTest {
    @Test
    fun copiesOnlyTheOriginalWhenNoAuxiliaryTextExists() {
        assertEquals(
            listOf(LyricCopyAction("复制歌词", "original")),
            lyricCopyActions("original", translation = null, romanization = null),
        )
    }

    @Test
    fun placesRomanizationBelowTheTranslation() {
        assertEquals(
            listOf(
                LyricCopyAction("复制原文", "original"),
                LyricCopyAction("复制翻译", "translation"),
                LyricCopyAction("复制罗马音", "romanization"),
                LyricCopyAction("复制原文和翻译", "original\ntranslation"),
            ),
            lyricCopyActions("original", "translation", "romanization"),
        )
    }

    @Test
    fun addsRomanizationAfterTheSingleCopyAction() {
        assertEquals(
            listOf(
                LyricCopyAction("复制歌词", "original"),
                LyricCopyAction("复制罗马音", "romanization"),
            ),
            lyricCopyActions("original", translation = " ", romanization = "romanization"),
        )
    }
}
