package com.melox.player.ui.screen.playback

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.IntSize
import org.jetbrains.skia.Bitmap
import org.jetbrains.skia.Canvas
import org.jetbrains.skia.Matrix33
import kotlin.test.Test
import kotlin.math.abs
import kotlin.random.Random
import kotlin.test.assertContentEquals
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotEquals
import kotlin.test.assertTrue

class DynamicFlowTest {
    @Test
    fun layerMotionIsBoundedAndContinuous() {
        for (layer in 0..2) for (axis in 0..2) {
            val samples = (0L..120_000L step 1_000L).map { dynamicFlowLayerMotion(it, layer, axis) }
            assertTrue(samples.all { it in -1f..1f })
            assertTrue(samples.max() - samples.min() > 0.5f)
            assertTrue(abs(dynamicFlowLayerMotion(59_999L, layer, axis) -
                dynamicFlowLayerMotion(60_001L, layer, axis)) < 0.01f)
        }
    }

    @Test
    fun meshIsDeterministicAndMovesWithoutBoundaryJumps() {
        val mesh = DynamicFlowMesh(456)
        val initial = FloatArray(72)
        val repeated = FloatArray(72)
        val later = FloatArray(72)
        mesh.fillVertices(initial, 100, 80, 0L)
        mesh.fillVertices(repeated, 100, 80, 0L)
        mesh.fillVertices(later, 100, 80, 9_000L)
        assertContentEquals(initial, repeated)
        assertNotEquals(initial[42], later[42])

        for (time in listOf(24_000L, 48_000L, 60_000L, 144_000L)) {
            val before = FloatArray(72)
            val after = FloatArray(72)
            mesh.fillVertices(before, 100, 100, time - 1)
            mesh.fillVertices(after, 100, 100, time + 1)
            assertTrue(before.indices.all { abs(before[it] - after[it]) < 0.02f })
        }
    }

    @Test
    fun pacingTargetsThirtyFramesPerSecond() {
        assertTrue(shouldRenderDynamicFlowFrame(null, 0L))
        assertFalse(shouldRenderDynamicFlowFrame(0L, 16_666_666L))
        assertTrue(shouldRenderDynamicFlowFrame(0L, 33_333_333L))
        assertFalse(shouldRenderDynamicFlowFrame(100_000_000L, 116_666_666L))
        assertTrue(shouldRenderDynamicFlowFrame(100_000_000L, 133_333_333L))
        assertEquals(1_000L, scaledDynamicFlowTimeMs(1_000L, DYNAMIC_FLOW_DEFAULT_SPEED_TENTHS))
    }

    @Test
    fun rasterSizingAndGaussianPassesMatchOriginalRules() {
        assertEquals(20f, dynamicFlowDownsampleFactor(2.625f))
        assertEquals(16f, dynamicFlowDownsampleFactor(2.624f))
        assertEquals(18, dynamicFlowBlurRadius(60f, 2.625f))
        assertEquals(15, dynamicFlowBlurRadius(60f, 2.624f))
        assertContentEquals(intArrayOf(21, 21, 23), dynamicFlowGaussianBoxSizes(18))
        assertTrue(sameDynamicFlowRaster(IntSize(1080, 2400), 2.625f, IntSize(1081, 2401), 2.75f))
    }

    @Test
    fun optimizedBlurMatchesReferenceIncludingEdges() {
        val random = Random(42)
        for ((width, height) in listOf(1 to 1, 2 to 3, 19 to 11)) {
            val source = LongArray(width * height) { index ->
                var pixel = 0L
                for (shift in listOf(0, 16, 32, 48)) {
                    val channel = when (index % 3) {
                        0 -> 0
                        1 -> 65280
                        else -> random.nextInt(65281)
                    }
                    pixel = pixel or (channel.toLong() shl shift)
                }
                pixel
            }
            for (radius in listOf(0, 1, 10, 25)) {
                for (horizontal in listOf(true, false)) {
                    val actual = LongArray(source.size)
                    if (horizontal) blurDynamicFlowHorizontal(source, actual, width, height, radius)
                    else blurDynamicFlowVertical(source, actual, width, height, radius)
                    val window = radius * 2 + 1
                    val expected = LongArray(source.size) { index ->
                        var pixel = 0L
                        for (shift in listOf(0, 16, 32, 48)) {
                            var sum = 0
                            for (offset in -radius..radius) {
                                val x = (index % width + if (horizontal) offset else 0).coerceIn(0, width - 1)
                                val y = (index / width + if (horizontal) 0 else offset).coerceIn(0, height - 1)
                                sum += ((source[y * width + x] ushr shift) and 0xffff).toInt()
                            }
                            val channel = ((sum + window / 2) / window).coerceIn(0, 65535)
                            pixel = pixel or (channel.toLong() shl shift)
                        }
                        pixel
                    }
                    assertContentEquals(expected, actual)
                }
            }
        }
    }

    @Test
    fun shaderFitUsesTranslationAfterScale() {
        val matrix = Matrix33.makeTranslate(7f, 9f).makeConcat(Matrix33.makeScale(2f))
        assertContentEquals(floatArrayOf(2f, 0f, 7f, 0f, 2f, 9f, 0f, 0f, 1f), matrix.mat)
    }

    @Test
    fun framePoolUsesTheNewCoverAfterTrackChange() {
        val firstCover = Bitmap().apply { allocN32Pixels(32, 32); erase(0xffff3050.toInt()) }
        val secondCover = Bitmap().apply { allocN32Pixels(32, 32); erase(0xff5020c0.toInt()) }
        val pool = DynamicFlowFrameBufferPool()
        try {
            val first = pool.render(null, firstCover, 1, 80, 60, 0L, 15, 0, 0, 0xff101010.toInt(), resetHistory = true)
            val second = pool.render(first, secondCover, 2, 80, 60, 1_000L, 15, 0, 0, 0xff101010.toInt(), resetHistory = true)
            assertTrue((0 until first.height).any { y ->
                (0 until first.width).any { x -> first.getColor(x, y) != second.getColor(x, y) }
            })
        } finally {
            pool.close()
            firstCover.close()
            secondCover.close()
        }
    }

    @Test
    fun closingOldPoolKeepsTransitionFramesUsable() {
        val cover = Bitmap().apply { allocN32Pixels(32, 32); erase(0xff4060c0.toInt()) }
        val pool = DynamicFlowFrameBufferPool()
        val state = DynamicFlowBackgroundState()
        val painter = DynamicFlowDitherPainter()
        val output = Bitmap().apply { allocN32Pixels(40, 40) }
        try {
            val frame = pool.render(null, cover, 1, 80, 60, 0L, 15, 0, 0, 0xff101010.toInt())
            state.beginTransition(frame, Color.Black)
            state.updateTransition(0.5f)
            pool.closePreservingFrames(state)
            Canvas(output).use { canvas ->
                assertTrue(state.drawDitheredTo(canvas, 40f, 40f, painter, 0f))
            }
        } finally {
            state.close()
            painter.close()
            output.close()
            cover.close()
        }
    }

    @Test
    fun skiaRendererProducesDistinctFramesAndReleasesBuffers() {
        val cover = Bitmap().apply {
            allocN32Pixels(32, 32)
            val paint = org.jetbrains.skia.Paint()
            Canvas(this).use { canvas ->
                for (y in 0 until 32) for (x in 0 until 32) {
                    paint.color = 0xff000000.toInt() or (x * 8 shl 16) or (y * 8 shl 8) or 0x60
                    canvas.drawPoint(x.toFloat(), y.toFloat(), paint)
                }
            }
            paint.close()
            setImmutable()
        }
        val pool = DynamicFlowFrameBufferPool()
        try {
            val first = pool.render(null, cover, 123, 80, 60, 0L, 15, 0x40101010, 0x20101010, 0xff101010.toInt())
            val second = pool.render(first, cover, 123, 80, 60, 1_000L, 15, 0x40101010, 0x20101010, 0xff101010.toInt())
            assertEquals(62, first.width)
            assertEquals(46, first.height)
            assertTrue(first !== second)
            assertTrue((0 until first.height).any { y ->
                (0 until first.width).any { x -> first.getColor(x, y) != second.getColor(x, y) }
            })
        } finally {
            pool.close()
            cover.close()
        }
    }
}
