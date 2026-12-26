package com.melox.player.ui.screen.playback

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Canvas
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asComposeImageBitmap
import androidx.compose.ui.graphics.Paint
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.drawscope.CanvasDrawScope
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.drawText
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.LayoutDirection
import kotlin.math.ceil
import kotlin.math.roundToInt
import org.jetbrains.skia.Bitmap

internal data class LyricRasterSlice(val offset: IntOffset, val size: IntSize)

internal class LyricTextRaster(
    val image: ImageBitmap,
    private val nativeBitmap: Bitmap,
    val padding: Int,
    private val bakedColor: Color,
) : AutoCloseable {
    private var closed = false
    private var tintColor = bakedColor
    private var filter: ColorFilter? = null

    fun tint(color: Color): ColorFilter? {
        if (color == bakedColor) return null
        if (color != tintColor) {
            filter = ColorFilter.tint(color)
            tintColor = color
        }
        return filter
    }

    override fun close() {
        if (closed) return
        closed = true
        nativeBitmap.close()
    }

    val byteCount: Long get() = image.width.toLong() * image.height * 4L

    fun draw(scope: DrawScope, position: Offset, left: Float, right: Float, alpha: Float = 1f) {
        draw(scope, position, Rect(left, -padding.toFloat(), right, image.height - padding.toFloat()), alpha)
    }

    fun draw(scope: DrawScope, position: Offset, bounds: Rect, alpha: Float = 1f) {
        slice(bounds)?.let { draw(scope, position, it, alpha) }
    }

    fun slice(bounds: Rect): LyricRasterSlice? {
        val start = (bounds.left + padding).roundToInt().coerceIn(0, image.width)
        val end = (bounds.right + padding).roundToInt().coerceIn(start, image.width)
        val top = (bounds.top + padding).roundToInt().coerceIn(0, image.height)
        val bottom = (bounds.bottom + padding).roundToInt().coerceIn(top, image.height)
        if (end <= start || bottom <= top) return null
        return LyricRasterSlice(IntOffset(start, top), IntSize(end - start, bottom - top))
    }

    fun draw(scope: DrawScope, position: Offset, slice: LyricRasterSlice, alpha: Float, color: Color = bakedColor) {
        with(scope) {
            translate(position.x + slice.offset.x - padding, position.y + slice.offset.y - padding) {
                drawImage(
                    image = image,
                    srcOffset = slice.offset,
                    srcSize = slice.size,
                    dstSize = slice.size,
                    colorFilter = tint(color),
                    alpha = alpha,
                    filterQuality = FilterQuality.Low,
                )
            }
        }
    }
}

internal fun prepareLyricTextRaster(
    layout: TextLayoutResult,
    color: Color,
    density: Density,
    layoutDirection: LayoutDirection,
    maxBytes: Long,
): LyricTextRaster? {
    val lineHeight = (0 until layout.lineCount).maxOfOrNull {
        layout.getLineBottom(it) - layout.getLineTop(it)
    } ?: layout.size.height.toFloat()
    val overhang = (0 until layout.lineCount).maxOfOrNull {
        maxOf(-layout.getLineLeft(it), layout.getLineRight(it) - layout.size.width, 0f)
    } ?: 0f
    val padding = ceil(lineHeight * 0.12f + 2f + overhang).toInt()
    val width = layout.size.width + padding * 2
    val height = layout.size.height + padding * 2
    if (width <= 0 || height <= 0 || width > 4096 || height > 4096 ||
        width.toLong() * height * 4L > maxBytes
    ) return null
    val nativeBitmap = Bitmap()
    try {
        check(nativeBitmap.allocN32Pixels(width, height))
        val image = nativeBitmap.asComposeImageBitmap()
        CanvasDrawScope().draw(density, layoutDirection, Canvas(image), Size(width.toFloat(), height.toFloat())) {
            drawText(layout, color = color, topLeft = Offset(padding.toFloat(), padding.toFloat()), shadow = Shadow.None)
        }
        nativeBitmap.setImmutable()
        return LyricTextRaster(image, nativeBitmap, padding, color)
    } catch (error: Throwable) {
        nativeBitmap.close()
        throw error
    }
}

internal fun DrawScope.drawLyricRasterOrText(
    layout: TextLayoutResult,
    raster: LyricTextRaster?,
    color: Color,
    position: Offset,
    bounds: Rect,
    alpha: Float = 1f,
    slice: LyricRasterSlice? = raster?.slice(bounds),
) {
    if (raster != null) {
        if (slice != null) raster.draw(this, position, slice, alpha, color)
    } else {
        clipRect(position.x + bounds.left, position.y + bounds.top,
            position.x + bounds.right, position.y + bounds.bottom) {
            drawLyricForeground(layout, color.copy(alpha = color.alpha * alpha), position)
        }
    }
}

internal class LyricGlyphGlow(
    val image: ImageBitmap,
    private val offset: Offset,
    private val tint: ColorFilter,
    private val radiusPx: Float,
    private val sourceOffset: IntOffset,
    private val sourceSize: IntSize,
) {
    val byteCount: Long get() = sourceSize.width.toLong() * sourceSize.height * 4L
    val bounds = Rect(offset, Size(sourceSize.width.toFloat(), sourceSize.height.toFloat()))

    fun translated(delta: Offset): LyricGlyphGlow =
        LyricGlyphGlow(image, offset + delta, tint, radiusPx, sourceOffset, sourceSize)

    @Suppress("DEPRECATION", "DEPRECATION_ERROR")
    fun draw(scope: DrawScope, position: Offset, alpha: Float, overrideTint: ColorFilter? = null) {
        if (radiusPx <= 0f || alpha <= 0f) return
        val paint = Paint().apply {
            this.alpha = alpha
            colorFilter = overrideTint ?: tint
            asFrameworkPaint().imageFilter = org.jetbrains.skia.ImageFilter.makeBlur(
                radiusPx,
                radiusPx,
                org.jetbrains.skia.FilterTileMode.CLAMP,
            )
        }
        scope.drawIntoCanvas { canvas ->
            canvas.save()
            canvas.translate(position.x + offset.x, position.y + offset.y)
            canvas.drawImageRect(
                image = image,
                srcOffset = sourceOffset,
                srcSize = sourceSize,
                dstOffset = IntOffset.Zero,
                dstSize = sourceSize,
                paint = paint,
            )
            canvas.restore()
        }
    }
}

internal fun prepareLyricGlyphGlow(
    raster: LyricTextRaster,
    left: Float,
    right: Float,
    radiusPx: Float,
    color: Color,
    maxBytes: Long,
): LyricGlyphGlow? {
    return prepareLyricGlyphGlow(raster,
        Rect(left, -raster.padding.toFloat(), right, raster.image.height - raster.padding.toFloat()),
        radiusPx, color, maxBytes)
}

internal fun prepareLyricGlyphGlow(
    raster: LyricTextRaster,
    bounds: Rect,
    radiusPx: Float,
    color: Color,
    maxBytes: Long,
): LyricGlyphGlow? {
    if (radiusPx <= 0f) return null
    val start = (bounds.left + raster.padding).roundToInt().coerceIn(0, raster.image.width)
    val end = (bounds.right + raster.padding).roundToInt().coerceIn(start, raster.image.width)
    val top = (bounds.top + raster.padding).roundToInt().coerceIn(0, raster.image.height)
    val bottom = (bounds.bottom + raster.padding).roundToInt().coerceIn(top, raster.image.height)
    val blurOutset = ceil(radiusPx * 3f).toInt()
    if (end <= start || bottom <= top || (end - start + blurOutset * 2L) *
        (bottom - top + blurOutset * 2L) * 4L > maxBytes
    ) return null
    val sourceSize = IntSize(end - start, bottom - top)
    return LyricGlyphGlow(
        image = raster.image,
        offset = Offset((start - raster.padding).toFloat(), (top - raster.padding).toFloat()),
        tint = ColorFilter.tint(color),
        radiusPx = radiusPx,
        sourceOffset = IntOffset(start, top),
        sourceSize = sourceSize,
    )
}
