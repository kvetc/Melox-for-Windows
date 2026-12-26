package com.melox.player

import javax.imageio.ImageIO
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull

class WindowIconTest {
    @Test
    fun selectsAnIconThatMatchesTheActualCaptionPixels() {
        assertEquals(16, windowIconSizeForPixels(16))
        assertEquals(24, windowIconSizeForPixels(22))
        assertEquals(32, windowIconSizeForPixels(25))
        assertEquals(48, windowIconSizeForPixels(33))
        assertEquals(256, windowIconSizeForPixels(512))
    }

    @Test
    fun packagesEveryWindowsIconSizeAtItsNativeResolution() {
        for (size in listOf(16, 24, 32, 48, 64, 128, 256)) {
            val stream = ClassLoader.getSystemResourceAsStream("icons/melox-$size.png")
            val image = assertNotNull(stream).use(ImageIO::read)
            assertEquals(size, image.width)
            assertEquals(size, image.height)
        }
    }
}
