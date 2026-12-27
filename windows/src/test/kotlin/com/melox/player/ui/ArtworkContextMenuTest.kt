package com.melox.player.ui

import java.awt.image.BufferedImage
import java.io.ByteArrayOutputStream
import javax.imageio.ImageIO
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull

class ArtworkContextMenuTest {
    @Test
    fun detectsCommonEmbeddedArtworkFormats() {
        assertEquals("png", artworkFileExtension(byteArrayOf(0x89.toByte(), 0x50, 0x4E, 0x47, 0x0D, 0x0A, 0x1A, 0x0A)))
        assertEquals("gif", artworkFileExtension("GIF89a-data".toByteArray()))
        assertEquals("bmp", artworkFileExtension("BM-data".toByteArray()))
        assertEquals("webp", artworkFileExtension("RIFF1234WEBP-data".toByteArray()))
        assertEquals("jpg", artworkFileExtension(byteArrayOf(0xFF.toByte(), 0xD8.toByte(), 0xFF.toByte())))
    }

    @Test
    fun createsSafeWindowsFileNames() {
        assertEquals("a_b_c_d_e_f_g_h_i_j", safeArtworkFileName("a<b>c:d\"e/f\\g|h?i*j"))
        assertEquals("封面", safeArtworkFileName(" \n "))
    }

    @Test
    fun convertsEncodedArtworkForTheSystemClipboard() {
        val source = BufferedImage(3, 2, BufferedImage.TYPE_INT_ARGB)
        val bytes = ByteArrayOutputStream().also { ImageIO.write(source, "png", it) }.toByteArray()
        val decoded = assertNotNull(artworkToBufferedImage(bytes))
        assertEquals(3, decoded.width)
        assertEquals(2, decoded.height)
    }
}
