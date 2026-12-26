package com.melox.player.ui

import com.melox.player.library.ArtworkReader
import com.melox.player.library.MusicScanner
import java.awt.image.BufferedImage
import java.io.ByteArrayOutputStream
import java.nio.file.Files
import java.nio.file.Path
import javax.imageio.ImageIO
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue
import kotlinx.coroutines.runBlocking
import org.jetbrains.skia.Bitmap
import org.junit.jupiter.api.Assumptions.assumeTrue

class ArtworkTest {
    @Test
    fun downscalesJpegAndPngBeforeCaching() {
        for (format in listOf("jpg", "png")) {
            val source = BufferedImage(1600, 1200, BufferedImage.TYPE_INT_RGB)
            val output = ByteArrayOutputStream()
            assertTrue(ImageIO.write(source, format, output))
            val bitmap = requireNotNull(decodeArtwork(output.toByteArray(), 256)) { format }
            assertEquals(256, bitmap.width, format)
            assertEquals(192, bitmap.height, format)
            assertEquals(256 * 192 * 4, bitmap.computeByteSize(), format)
            bitmap.close()
            assertTrue(bitmap.isClosed, format)
        }
    }

    @Test
    fun cacheHonorsLeasesAndClosesEvictedBitmaps() {
        val cache = ArtworkLruCache(maxBytes = 1024)
        val firstBitmap = Bitmap().also { it.allocN32Pixels(16, 16) }
        val secondBitmap = Bitmap().also { it.allocN32Pixels(16, 16) }
        val firstKey = ArtworkKey(ArtworkSourceKey("first", 0), ArtworkResolution.SMALL)
        val secondKey = ArtworkKey(ArtworkSourceKey("second", 0), ArtworkResolution.SMALL)
        val first = cache.put(firstKey, firstBitmap)
        val second = cache.put(secondKey, secondBitmap)

        assertFalse(firstBitmap.isClosed)
        first.close()
        assertTrue(firstBitmap.isClosed)
        assertEquals(1024, cache.cachedByteCount())

        cache.clearUnused()
        assertFalse(secondBitmap.isClosed)
        second.close()
        cache.clearUnused()
        assertTrue(secondBitmap.isClosed)
        assertEquals(0, cache.cachedByteCount())
    }

    @Test
    fun realLibraryDecodingStaysWithinCacheBudget() = runBlocking {
        val root = System.getenv("MELOX_TEST_MUSIC")?.let(Path::of)
        assumeTrue(root != null && Files.isDirectory(root), "Set MELOX_TEST_MUSIC to run the real artwork integration test")
        val tracks = MusicScanner().scan(requireNotNull(root))
        assumeTrue(tracks.isNotEmpty())
        val cache = ArtworkLruCache(maxBytes = 48L * 1024L * 1024L)
        var decodedCount = 0
        tracks.forEachIndexed { index, track ->
            val resolutions = buildList {
                add(ArtworkResolution.SMALL)
                if (index % 4 == 0) add(ArtworkResolution.LARGE)
                if (index % 16 == 0) add(ArtworkResolution.PLAYER)
            }
            for (resolution in resolutions) {
                val bitmap = ArtworkReader.read(track.path)?.let { decodeArtwork(it, resolution.maxDimension) } ?: continue
                val key = ArtworkKey(ArtworkSourceKey(track.id, track.modifiedMs), resolution)
                cache.put(key, bitmap).close()
                assertTrue(cache.cachedByteCount() <= 48L * 1024L * 1024L)
                decodedCount++
            }
        }
        assertTrue(decodedCount > 0)
        cache.clearUnused()
        assertEquals(0, cache.cachedByteCount())
    }
}
