package com.melox.player.ui

import kotlin.test.Test
import kotlin.test.assertEquals

class WindowsFileDialogsTest {
    @Test
    fun fileSystemPathConstantMatchesTheWindowsSdk() {
        assertEquals(0x80058000u, SIGDN_FILESYSPATH.toUInt())
    }
}
