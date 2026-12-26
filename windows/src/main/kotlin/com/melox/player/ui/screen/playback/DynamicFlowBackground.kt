package com.melox.player.ui.screen.playback

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.skiaCanvas
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.IntSize
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withContext
import org.jetbrains.skia.Bitmap
import org.jetbrains.skia.BlendMode
import org.jetbrains.skia.Canvas
import org.jetbrains.skia.ColorFilter
import org.jetbrains.skia.ColorMatrix
import org.jetbrains.skia.FilterTileMode
import org.jetbrains.skia.Image
import org.jetbrains.skia.Matrix33
import org.jetbrains.skia.Paint
import org.jetbrains.skia.Rect
import org.jetbrains.skia.RuntimeEffect
import org.jetbrains.skia.RuntimeShaderBuilder
import org.jetbrains.skia.SamplingMode
import org.jetbrains.skia.Shader
import org.jetbrains.skia.VertexMode
import com.sun.jna.Pointer
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.floor
import kotlin.math.max
import kotlin.math.min
import kotlin.math.round
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlin.math.sqrt
import androidx.compose.foundation.Canvas as ComposeCanvas

private const val DYNAMIC_FLOW_FRAME_INTERVAL_NANOS = 1_000_000_000L / 30
internal const val DYNAMIC_FLOW_DEFAULT_SPEED_TENTHS = 10
private const val DYNAMIC_FLOW_DEFAULT_BLUR = 60f
private const val DYNAMIC_FLOW_FRAME_BUFFER_COUNT = 3
private const val DYNAMIC_FLOW_MESH_COLUMNS = 5
private const val DYNAMIC_FLOW_MESH_ROWS = 5
private const val DYNAMIC_FLOW_MESH_TEMPLATE_COUNT = 6
private const val DYNAMIC_FLOW_MESH_INTERIOR_OFFSET = 0.20f
private const val DYNAMIC_FLOW_MESH_EDGE_OFFSET = 0.06f
private const val DYNAMIC_FLOW_MESH_CORNER_OFFSET = 0.04f
private const val DYNAMIC_FLOW_MESH_DRIFT = 0.63f
private const val DYNAMIC_FLOW_PREVIOUS_FRAME_ALPHA = 64
private const val DYNAMIC_FLOW_HIGH_PRECISION_CHANNEL_SHIFT = 8
private const val DYNAMIC_FLOW_HIGH_PRECISION_CHANNEL_MASK = 0xffffL
internal const val DYNAMIC_FLOW_ARTWORK_SATURATION = 2.5f
internal const val DYNAMIC_FLOW_BACKGROUND_DARKEN_AMOUNT = 0.25f
private val DynamicFlowFallbackColor = Color(0xFF242424)
private val DynamicFlowLightFallbackColor = Color(0xFFF2F2F2)

internal class DynamicFlowArtwork(source: Bitmap) : AutoCloseable {
    val cover = scaleDynamicFlowArtwork(source)
    val meshSeed = cover.dynamicFlowMeshSeed()
    val accent = dynamicFlowArtworkAccent(cover)
    val artworkDark = playbackArtworkBackgroundIsDark(samplePlaybackArtworkLightCoverage(cover))
    private var closed = false

    internal fun <T> use(block: (Bitmap, Int) -> T): T? = synchronized(this) {
        if (closed) null else block(cover, meshSeed)
    }

    override fun close() {
        synchronized(this) {
            if (closed) return
            closed = true
            cover.close()
        }
    }
}

private fun scaleDynamicFlowArtwork(source: Bitmap, maxDimension: Int = 256): Bitmap {
    val scale = minOf(maxDimension.toFloat() / maxOf(source.width, source.height), 1f)
    val width = (source.width * scale).roundToInt().coerceAtLeast(1)
    val height = (source.height * scale).roundToInt().coerceAtLeast(1)
    val target = Bitmap()
    try {
        check(target.allocN32Pixels(width, height))
        requireNotNull(source.peekPixels()).use { input ->
            requireNotNull(target.peekPixels()).use { output ->
                check(input.scalePixels(output, SamplingMode.CATMULL_ROM))
            }
        }
        target.setImmutable()
        return target
    } catch (error: Throwable) {
        target.close()
        throw error
    }
}

@Stable
internal class DynamicFlowBackgroundState {
    internal val displayedFrame: Bitmap? get() = currentLayer?.frame
    internal val outgoingFrame: Bitmap? get() = previousLayer?.frame
    private var currentLayer: FrameLayer? = null
    private var previousLayer: FrameLayer? = null
    internal var elapsedMillis: Long = 0L
    internal var frameRevision by mutableIntStateOf(0)
        private set
    private var transitionProgress = 1f

    internal fun publishFrame(frame: Bitmap) {
        currentLayer?.close()
        currentLayer = FrameLayer(frame)
        previousLayer?.close()
        previousLayer = null
        transitionProgress = 1f
        frameRevision++
    }

    internal fun beginTransition(frame: Bitmap, fallbackColor: Color) {
        freezeTransition()
        previousLayer = currentLayer ?: FrameLayer(solidDynamicFlowBitmap(fallbackColor), ownsFrame = true)
        currentLayer = FrameLayer(frame)
        transitionProgress = 0f
        frameRevision++
    }

    internal fun updateTransition(progress: Float) {
        val next = progress.coerceIn(0f, 1f)
        if (transitionProgress == next) return
        transitionProgress = next
        frameRevision++
    }

    internal fun finishTransition() {
        previousLayer?.close()
        previousLayer = null
        transitionProgress = 1f
        frameRevision++
    }

    internal fun freezeTransition() {
        val previous = previousLayer ?: return
        val current = currentLayer ?: return
        val snapshot = Bitmap().apply { allocN32Pixels(current.frame.width, current.frame.height) }
        Canvas(snapshot).use { canvas ->
            Image.makeFromBitmap(previous.frame).use { image -> canvas.drawImage(image, 0f, 0f) }
            Image.makeFromBitmap(current.frame).use { image ->
                Paint().apply { alpha = (transitionProgress * 255f).roundToInt() }.use { paint ->
                    canvas.drawImage(image, 0f, 0f, paint)
                }
            }
        }
        current.close()
        previous.close()
        currentLayer = FrameLayer(snapshot, ownsFrame = true)
        previousLayer = null
        transitionProgress = 1f
    }

    internal fun drawTo(canvas: Canvas, width: Float, height: Float) {
        previousLayer?.draw(canvas, width, height, 1f)
        currentLayer?.draw(canvas, width, height, transitionProgress)
    }

    internal fun drawDitheredTo(
        canvas: Canvas,
        width: Float,
        height: Float,
        painter: DynamicFlowDitherPainter,
        lightFraction: Float,
    ): Boolean {
        val current = currentLayer ?: return false
        val previous = if (transitionProgress < 1f) previousLayer else null
        painter.draw(
            canvas = canvas,
            width = width,
            height = height,
            current = current.fit(width, height),
            previous = previous?.fit(width, height),
            progress = transitionProgress,
            lightFraction = lightFraction,
        )
        return true
    }

    internal fun retainFrames() {
        currentLayer?.retainFrame()
        previousLayer?.retainFrame()
    }

    internal fun close() {
        currentLayer?.close()
        previousLayer?.close()
        currentLayer = null
        previousLayer = null
    }

    private class FrameLayer(var frame: Bitmap, private var ownsFrame: Boolean = false) {
        private val paint = Paint()
        private var fittedShader: Shader? = null
        private var fittedWidth = Float.NaN
        private var fittedHeight = Float.NaN

        fun fit(width: Float, height: Float): Shader {
            val existing = fittedShader
            if (existing != null && fittedWidth == width && fittedHeight == height) return existing
            fittedShader?.close()
            val scale = max(width / frame.width, height / frame.height)
            fittedShader = frame.makeShader(
                FilterTileMode.CLAMP,
                FilterTileMode.CLAMP,
                SamplingMode.LINEAR,
                Matrix33.makeTranslate(
                    (width - frame.width * scale) / 2f,
                    (height - frame.height * scale) / 2f,
                ).makeConcat(Matrix33.makeScale(scale)),
            )
            fittedWidth = width
            fittedHeight = height
            return requireNotNull(fittedShader)
        }

        fun draw(canvas: Canvas, width: Float, height: Float, alpha: Float) {
            paint.shader = fit(width, height)
            paint.alpha = (alpha.coerceIn(0f, 1f) * 255f).roundToInt()
            canvas.drawRect(Rect.makeWH(width, height), paint)
            paint.shader = null
        }

        fun retainFrame() {
            if (ownsFrame) return
            val copy = Bitmap().apply { allocN32Pixels(frame.width, frame.height) }
            Image.makeFromBitmap(frame).use { image ->
                Canvas(copy).use { canvas -> canvas.drawImage(image, 0f, 0f) }
            }
            copy.setImmutable()
            fittedShader?.close()
            fittedShader = null
            fittedWidth = Float.NaN
            fittedHeight = Float.NaN
            frame = copy
            ownsFrame = true
        }

        fun close() {
            fittedShader?.close()
            fittedShader = null
            paint.close()
            if (ownsFrame) frame.close()
        }
    }
}

private fun solidDynamicFlowBitmap(color: Color): Bitmap = Bitmap().apply {
    allocN32Pixels(1, 1)
    erase(color.toArgb())
    setImmutable()
}

private fun Color.toArgb(): Int =
    ((alpha * 255f).roundToInt() shl 24) or
        ((red * 255f).roundToInt() shl 16) or
        ((green * 255f).roundToInt() shl 8) or
        (blue * 255f).roundToInt()

@Composable
internal fun DynamicFlowBackground(
    trackId: String,
    artwork: DynamicFlowArtwork?,
    animate: Boolean,
    backgroundColor: Color,
    modifier: Modifier = Modifier,
    artworkLoading: Boolean = false,
    dark: Boolean = true,
) {
    val state = remember { DynamicFlowBackgroundState() }
    val frameBufferPool = remember(trackId) { DynamicFlowFrameBufferPool() }
    val ditherPainter = remember { runCatching { DynamicFlowDitherPainter() }.getOrNull() }
    val fallbackColor = if (dark) DynamicFlowFallbackColor else DynamicFlowLightFallbackColor
    val density = LocalDensity.current.density
    val animationEnabled by rememberUpdatedState(animate)
    val currentDensity by rememberUpdatedState(density)
    var viewportSize by remember { mutableStateOf(IntSize.Zero) }

    DisposableEffect(state) {
        onDispose {
            state.close()
            ditherPainter?.close()
        }
    }
    DisposableEffect(frameBufferPool) {
        onDispose { frameBufferPool.closePreservingFrames(state) }
    }
    LaunchedEffect(trackId, artwork, artworkLoading, backgroundColor, dark) {
        if (artworkLoading) return@LaunchedEffect
        state.freezeTransition()
        val initialSize = snapshotFlow { viewportSize }.first { it.width > 0 && it.height > 0 }
        val initialTime = state.elapsedMillis
        val visible = state.displayedFrame
        val source = DynamicFlowSource(artwork, backgroundColor, dark, frameBufferPool)
        val target = withContext(Dispatchers.Default) {
            ensureActive()
            source.render(initialSize, currentDensity, initialTime, visible, resetHistory = true)
        }
        state.beginTransition(target, fallbackColor)
        Animatable(0f).animateTo(1f, tween(400, easing = FastOutSlowInEasing)) {
            state.updateTransition(value)
        }
        state.finishTransition()
        if (artwork == null) return@LaunchedEffect

        var previousFrameNanos: Long? = null
        while (true) {
            if (!animationEnabled) {
                previousFrameNanos = null
                snapshotFlow { animationEnabled }.first { it }
            }
            val frameNanos = withFrameNanos { it }
            if (!animationEnabled || !shouldRenderDynamicFlowFrame(previousFrameNanos, frameNanos)) continue
            val size = viewportSize
            if (size.width <= 0 || size.height <= 0) continue
            val frameDensity = currentDensity
            val elapsed = advanceDynamicFlowClockMillis(state.elapsedMillis, previousFrameNanos, frameNanos)
            state.elapsedMillis = elapsed
            previousFrameNanos = frameNanos
            val displayed = state.displayedFrame
            val frame = withContext(Dispatchers.Default) {
                source.render(size, frameDensity, elapsed, displayed)
            }
            if (displayed === state.displayedFrame && size == viewportSize) {
                state.publishFrame(frame)
            }
        }
    }

    Box(
        modifier = modifier
            .background(fallbackColor)
            .clipToBounds()
            .onSizeChanged { viewportSize = it },
    ) {
        ComposeCanvas(Modifier.fillMaxSize()) {
            state.frameRevision
            val canvas = drawContext.canvas.skiaCanvas
            val dithered = ditherPainter != null &&
                state.drawDitheredTo(canvas, size.width, size.height, ditherPainter, if (dark) 0f else 1f)
            if (!dithered) {
                state.drawTo(canvas, size.width, size.height)
                drawRect(dynamicFlowScrim(if (dark) 0f else 1f))
            }
        }
    }
}

private fun dynamicFlowScrim(lightFraction: Float): Brush {
    val color = Color(lightFraction, lightFraction, lightFraction)
    return Brush.verticalGradient(
        listOf(color.copy(alpha = 0.18f), color.copy(alpha = 0f), color.copy(alpha = 0.30f)),
    )
}

internal class DynamicFlowDitherPainter : AutoCloseable {
    private val effect = RuntimeEffect.makeForShader(DYNAMIC_FLOW_DITHER_SHADER)
    private val builder = RuntimeShaderBuilder(effect)
    private val paint = Paint()

    fun draw(
        canvas: Canvas,
        width: Float,
        height: Float,
        current: Shader,
        previous: Shader?,
        progress: Float,
        lightFraction: Float,
    ) {
        builder.child("currentFrame", current)
        builder.child("previousFrame", previous ?: current)
        builder.uniform("progress", progress)
        builder.uniform("height", height)
        builder.uniform("lightStyle", lightFraction)
        builder.makeShader().use { shader ->
            paint.shader = shader
            canvas.drawRect(Rect.makeWH(width, height), paint)
            paint.shader = null
        }
    }

    override fun close() {
        paint.close()
        builder.close()
        effect.close()
    }
}

private const val DYNAMIC_FLOW_DITHER_SHADER = """
uniform shader currentFrame;
uniform shader previousFrame;
uniform float progress;
uniform float height;
uniform float lightStyle;

half4 main(float2 coord) {
    float4 current = currentFrame.eval(coord);
    float4 color = current;
    if (progress < 1.0) {
        float4 previous = previousFrame.eval(coord);
        color = previous + (current - previous) * progress;
    }
    float y = clamp(coord.y / height, 0.0, 1.0);
    float scrim = y < 0.5 ? 0.18 * (1.0 - y * 2.0) : 0.30 * (y * 2.0 - 1.0);
    color.rgb *= 1.0 - scrim;
    color.rgb += float3(lightStyle * scrim);
    color.a = scrim + color.a * (1.0 - scrim);
    float noise = fract(52.9829189 * fract(dot(floor(coord), float2(0.06711056, 0.00583715))));
    color.rgb = clamp(color.rgb + (noise - 0.5) / 255.0 * color.a, 0.0, color.a);
    return half4(color);
}
"""

internal fun scaledDynamicFlowTimeMs(elapsedMillis: Long, speedTenths: Int): Long =
    elapsedMillis.coerceAtLeast(0L) * speedTenths.coerceIn(5, 60) / 10L

internal fun advanceDynamicFlowClockMillis(
    elapsedMillis: Long,
    previousFrameNanos: Long?,
    frameNanos: Long,
): Long {
    if (previousFrameNanos == null) return elapsedMillis.coerceAtLeast(0L)
    val deltaMillis = (frameNanos - previousFrameNanos).coerceAtLeast(0L) / 1_000_000L
    return elapsedMillis.coerceAtLeast(0L) + deltaMillis
}

internal fun dynamicFlowDownsampleFactor(density: Float): Float = if (density >= 2.625f) 20f else 16f

internal fun dynamicFlowBlurRadius(blur: Float, density: Float): Int {
    val baseRadius = (((blur.coerceIn(30f, 100f) - 30f) / 70f) * 17f + 8f)
        .roundToInt().coerceIn(8, 25)
    return if (density >= 2.625f) {
        (baseRadius * 24f / dynamicFlowDownsampleFactor(density)).roundToInt().coerceIn(8, 25)
    } else {
        baseRadius
    }
}

private fun dynamicFlowWorkingSize(viewport: IntSize, density: Float): IntSize {
    val downsample = dynamicFlowDownsampleFactor(density)
    return IntSize(
        ((viewport.width * 1.3f) / downsample).roundToInt().coerceAtLeast(1),
        ((viewport.height * 1.3f) / downsample).roundToInt().coerceAtLeast(1),
    )
}

internal fun sameDynamicFlowRaster(first: IntSize, firstDensity: Float, second: IntSize, secondDensity: Float): Boolean {
    if (first == second && firstDensity == secondDensity) return true
    return dynamicFlowBlurRadius(DYNAMIC_FLOW_DEFAULT_BLUR, firstDensity) ==
        dynamicFlowBlurRadius(DYNAMIC_FLOW_DEFAULT_BLUR, secondDensity) &&
        dynamicFlowWorkingSize(first, firstDensity) == dynamicFlowWorkingSize(second, secondDensity)
}

private class DynamicFlowSource(
    private val artwork: DynamicFlowArtwork?,
    private val backgroundColor: Color,
    dark: Boolean,
    private val pool: DynamicFlowFrameBufferPool,
) {
    private val washPrimaryArgb = dynamicFlowPrimaryWashColor(backgroundColor, dark).toArgb()
    private val washSecondaryArgb = dynamicFlowSecondaryWashColor(dark).toArgb()
    private val backgroundArgb = backgroundColor.toArgb()

    fun render(
        size: IntSize,
        density: Float,
        elapsedMillis: Long,
        displayed: Bitmap?,
        resetHistory: Boolean = false,
    ): Bitmap {
        if (artwork == null) return solidDynamicFlowBitmap(backgroundColor)
        val workingSize = dynamicFlowWorkingSize(size, density)
        return artwork.use { cover, meshSeed ->
            pool.render(
                displayedFrame = displayed,
                cover = cover,
                meshSeed = meshSeed,
                width = workingSize.width,
                height = workingSize.height,
                timeMillis = scaledDynamicFlowTimeMs(elapsedMillis, DYNAMIC_FLOW_DEFAULT_SPEED_TENTHS),
                blurRadius = dynamicFlowBlurRadius(DYNAMIC_FLOW_DEFAULT_BLUR, density),
                washPrimaryArgb = washPrimaryArgb,
                washSecondaryArgb = washSecondaryArgb,
                backgroundArgb = backgroundArgb,
                resetHistory = resetHistory,
            )
        } ?: solidDynamicFlowBitmap(backgroundColor)
    }
}

internal class DynamicFlowFrameBufferPool : AutoCloseable {
    private val sourceBuffer = DynamicFlowSourceBuffer()
    private val warpBuffer = DynamicFlowWarpBuffer()
    private val buffers = List(DYNAMIC_FLOW_FRAME_BUFFER_COUNT) { DynamicFlowFrameBuffer(warpBuffer) }
    private var mesh: DynamicFlowMesh? = null
    private var nextBufferIndex = 0
    private var previousCompleteFrame: Bitmap? = null

    @Synchronized
    fun render(
        displayedFrame: Bitmap?,
        cover: Bitmap,
        meshSeed: Int,
        width: Int,
        height: Int,
        timeMillis: Long,
        blurRadius: Int,
        washPrimaryArgb: Int,
        washSecondaryArgb: Int,
        backgroundArgb: Int,
        resetHistory: Boolean = false,
    ): Bitmap {
        if (resetHistory) previousCompleteFrame = null
        var bufferIndex = nextBufferIndex
        for (offset in buffers.indices) {
            val candidateIndex = (nextBufferIndex + offset) % buffers.size
            val candidate = buffers[candidateIndex].outputBitmap
            if (candidate == null || candidate !== displayedFrame && candidate !== previousCompleteFrame) {
                bufferIndex = candidateIndex
                break
            }
        }
        nextBufferIndex = (bufferIndex + 1) % buffers.size
        val previousFrame = previousCompleteFrame?.takeIf { it !== buffers[bufferIndex].outputBitmap }
        val currentMesh = mesh?.takeIf { it.seed == meshSeed } ?: DynamicFlowMesh(meshSeed).also { mesh = it }
        return buffers[bufferIndex].render(
            sourceBuffer = sourceBuffer,
            cover = cover,
            mesh = currentMesh,
            previousFrame = previousFrame,
            width = width,
            height = height,
            timeMillis = timeMillis,
            blurRadius = blurRadius,
            washPrimaryArgb = washPrimaryArgb,
            washSecondaryArgb = washSecondaryArgb,
            backgroundArgb = backgroundArgb,
        ).also { previousCompleteFrame = it }
    }

    @Synchronized
    fun closePreservingFrames(state: DynamicFlowBackgroundState) {
        state.retainFrames()
        close()
    }

    @Synchronized
    override fun close() {
        buffers.forEach(DynamicFlowFrameBuffer::close)
        sourceBuffer.close()
        warpBuffer.close()
        previousCompleteFrame = null
    }
}

private class DynamicFlowSourceBuffer : AutoCloseable {
    var canvas: Canvas? = null
        private set
    private var bitmap: Bitmap? = null

    fun prepare(width: Int, height: Int, backgroundArgb: Int): Bitmap {
        val source = bitmap?.takeIf { it.width == width && it.height == height } ?: Bitmap().apply {
            allocN32Pixels(width, height)
        }.also { created ->
            canvas?.close()
            bitmap = created
            canvas = Canvas(created)
        }
        canvas?.clear(backgroundArgb)
        return source
    }

    override fun close() {
        canvas?.close()
        bitmap?.close()
        canvas = null
        bitmap = null
    }
}

private class DynamicFlowFrameBuffer(private val warpBuffer: DynamicFlowWarpBuffer) : AutoCloseable {
    var outputBitmap: Bitmap? = null
        private set
    private var outputCanvas: Canvas? = null
    private val artworkColorFilter = dynamicFlowSaturationFilter(DYNAMIC_FLOW_ARTWORK_SATURATION)
    private val artworkPaint = Paint().apply { colorFilter = artworkColorFilter }
    private val previousFramePaint = Paint().apply { alpha = DYNAMIC_FLOW_PREVIOUS_FRAME_ALPHA }
    private val blitPaint = Paint()
    private var coverShader: Shader? = null
    private var shaderCover: Bitmap? = null

    fun render(
        sourceBuffer: DynamicFlowSourceBuffer,
        cover: Bitmap,
        mesh: DynamicFlowMesh,
        previousFrame: Bitmap?,
        width: Int,
        height: Int,
        timeMillis: Long,
        blurRadius: Int,
        washPrimaryArgb: Int,
        washSecondaryArgb: Int,
        backgroundArgb: Int,
    ): Bitmap {
        ensureCapacity(width, height)
        val source = sourceBuffer.prepare(width, height, backgroundArgb)
        val sourceCanvas = requireNotNull(sourceBuffer.canvas)
        val output = requireNotNull(outputBitmap)
        if (shaderCover !== cover) {
            coverShader?.close()
            coverShader = cover.makeShader(FilterTileMode.CLAMP, FilterTileMode.CLAMP, SamplingMode.LINEAR)
            shaderCover = cover
        }
        artworkPaint.shader = coverShader

        val diagonal = (max(width, height) * 1.3f).roundToInt().coerceAtLeast(1).toFloat()
        val coverScale = diagonal / max(cover.height, 1)
        val translateX = -(diagonal - width) / 2f
        val translateY = -(diagonal - height) / 2f
        val rotatePivot = diagonal / 2f
        drawDynamicFlowLayer(
            canvas = sourceCanvas,
            cover = cover,
            paint = artworkPaint,
            scale = coverScale,
            rotatePivot = rotatePivot,
            translateX = translateX,
            translateY = translateY,
            viewWidth = width.toFloat(),
            viewHeight = height.toFloat(),
            rotation = timeMillis % 120_000L / 120_000f * -360f,
            offsetXFactor = dynamicFlowLayerMotion(timeMillis, 0, 0) * 0.10f,
            offsetYFactor = dynamicFlowLayerMotion(timeMillis, 0, 1) * 0.10f,
        )
        drawDynamicFlowLayer(
            canvas = sourceCanvas,
            cover = cover,
            paint = artworkPaint,
            scale = coverScale,
            rotatePivot = rotatePivot,
            translateX = translateX,
            translateY = translateY,
            viewWidth = width.toFloat(),
            viewHeight = height.toFloat(),
            rotation = timeMillis % 90_000L / 90_000f * 360f,
            offsetXFactor = -0.95f + dynamicFlowLayerMotion(timeMillis, 1, 0) * 0.28f,
            offsetYFactor = -0.7f + dynamicFlowLayerMotion(timeMillis, 1, 1) * 0.28f,
        )
        drawDynamicFlowLayer(
            canvas = sourceCanvas,
            cover = cover,
            paint = artworkPaint,
            scale = coverScale,
            rotatePivot = rotatePivot,
            translateX = translateX,
            translateY = translateY,
            viewWidth = width.toFloat(),
            viewHeight = height.toFloat(),
            rotation = timeMillis % 70_000L / 70_000f * 360f,
            offsetXFactor = -0.5f + dynamicFlowLayerMotion(timeMillis, 2, 0) * 0.32f,
            offsetYFactor = 0.7f + dynamicFlowLayerMotion(timeMillis, 2, 1) * 0.32f,
            extraRotation = timeMillis % 70_000L / 70_000f * 360f,
        )

        val blurred = warpBuffer.render(source, mesh, timeMillis, blurRadius, washPrimaryArgb, washSecondaryArgb, backgroundArgb)
        val canvas = requireNotNull(outputCanvas)
        blurred.makeShader(FilterTileMode.CLAMP, FilterTileMode.CLAMP, SamplingMode.LINEAR).use { shader ->
            blitPaint.shader = shader
            canvas.save()
            canvas.translate(-(blurred.width - output.width) / 2f, -(blurred.height - output.height) / 2f)
            canvas.drawRect(Rect.makeWH(blurred.width.toFloat(), blurred.height.toFloat()), blitPaint)
            canvas.restore()
            blitPaint.shader = null
        }
        if (previousFrame?.width == output.width && previousFrame.height == output.height) {
            previousFrame.makeShader(FilterTileMode.CLAMP, FilterTileMode.CLAMP, SamplingMode.LINEAR).use { shader ->
                previousFramePaint.shader = shader
                canvas.drawRect(Rect.makeWH(output.width.toFloat(), output.height.toFloat()), previousFramePaint)
                previousFramePaint.shader = null
            }
        }
        output.notifyPixelsChanged()
        return output
    }

    private fun ensureCapacity(width: Int, height: Int) {
        val cropWidth = (width / 1.3f).roundToInt().coerceIn(1, width)
        val cropHeight = (height / 1.3f).roundToInt().coerceIn(1, height)
        if (outputBitmap?.width == cropWidth && outputBitmap?.height == cropHeight) return
        outputCanvas?.close()
        outputBitmap?.close()
        outputBitmap = Bitmap().apply { allocN32Pixels(cropWidth, cropHeight) }
        outputCanvas = Canvas(requireNotNull(outputBitmap))
    }

    override fun close() {
        coverShader?.close()
        artworkPaint.close()
        artworkColorFilter.close()
        previousFramePaint.close()
        blitPaint.close()
        outputCanvas?.close()
        outputBitmap?.close()
        coverShader = null
        outputCanvas = null
        outputBitmap = null
    }
}

private fun dynamicFlowSaturationFilter(saturation: Float): ColorFilter {
    val inverse = 1f - saturation
    val red = 0.213f * inverse
    val green = 0.715f * inverse
    val blue = 0.072f * inverse
    return ColorFilter.makeMatrix(
        ColorMatrix(
            floatArrayOf(
                red + saturation, green, blue, 0f, 0f,
                red, green + saturation, blue, 0f, 0f,
                red, green, blue + saturation, 0f, 0f,
                0f, 0f, 0f, 1f, 0f,
            ),
        ),
    )
}

private fun drawDynamicFlowLayer(
    canvas: Canvas,
    cover: Bitmap,
    paint: Paint,
    scale: Float,
    rotatePivot: Float,
    translateX: Float,
    translateY: Float,
    viewWidth: Float,
    viewHeight: Float,
    rotation: Float,
    offsetXFactor: Float = 0f,
    offsetYFactor: Float = 0f,
    extraRotation: Float? = null,
) {
    canvas.save()
    var matrix = Matrix33.makeRotate(rotation, rotatePivot, rotatePivot).makeConcat(Matrix33.makeScale(scale))
    matrix = Matrix33.makeTranslate(translateX, translateY).makeConcat(matrix)
    matrix = Matrix33.makeTranslate(viewWidth * offsetXFactor, viewHeight * offsetYFactor).makeConcat(matrix)
    if (extraRotation != null) {
        matrix = Matrix33.makeRotate(extraRotation, viewWidth / 2f, viewHeight / 2f).makeConcat(matrix)
    }
    canvas.concat(matrix)
    canvas.drawRect(Rect.makeWH(cover.width.toFloat(), cover.height.toFloat()), paint)
    canvas.restore()
}

internal fun dynamicFlowLayerMotion(timeMillis: Long, layer: Int, axis: Int): Float {
    val seconds = timeMillis.toDouble() / 1000.0
    val phase = layer * 1.73 + axis * 2.31
    val period = 23.0 + layer * 7.0 + axis * 5.0
    return (sin(seconds * 2.0 * PI / period + phase) * 0.65 +
        sin(seconds * 2.0 * PI / (period * 1.61) + phase * 0.73) * 0.35).toFloat()
}

private class DynamicFlowWarpBuffer : AutoCloseable {
    private var bitmap: Bitmap? = null
    private var canvas: Canvas? = null
    private val meshPaint = Paint()
    private val washPaint = Paint()
    private var sourceShader: Shader? = null
    private var shaderSource: Bitmap? = null
    private val vertices = FloatArray((DYNAMIC_FLOW_MESH_COLUMNS + 1) * (DYNAMIC_FLOW_MESH_ROWS + 1) * 2)
    private val textureCoordinates = FloatArray(vertices.size)
    private var pixels = IntArray(0)
    private var highPrecision = LongArray(0)
    private var temporary = LongArray(0)
    private var cachedRadius = -1
    private var boxSizes = IntArray(0)

    fun render(
        source: Bitmap,
        mesh: DynamicFlowMesh,
        timeMillis: Long,
        radius: Int,
        washPrimaryArgb: Int,
        washSecondaryArgb: Int,
        backgroundArgb: Int,
    ): Bitmap {
        val width = source.width
        val height = source.height
        val warped = bitmap?.takeIf { it.width == width && it.height == height } ?: Bitmap().apply {
            allocN32Pixels(width, height)
        }.also { created ->
            canvas?.close()
            bitmap = created
            canvas = Canvas(created)
        }
        if (pixels.size != width * height) {
            pixels = IntArray(width * height)
            highPrecision = LongArray(pixels.size)
            temporary = LongArray(pixels.size)
        }
        if (cachedRadius != radius) {
            boxSizes = dynamicFlowGaussianBoxSizes(radius)
            cachedRadius = radius
        }
        mesh.fillVertices(vertices, width, height, timeMillis)
        for (row in 0..DYNAMIC_FLOW_MESH_ROWS) {
            for (column in 0..DYNAMIC_FLOW_MESH_COLUMNS) {
                val index = (row * (DYNAMIC_FLOW_MESH_COLUMNS + 1) + column) * 2
                textureCoordinates[index] = width * column.toFloat() / DYNAMIC_FLOW_MESH_COLUMNS
                textureCoordinates[index + 1] = height * row.toFloat() / DYNAMIC_FLOW_MESH_ROWS
            }
        }
        if (shaderSource !== source) {
            sourceShader?.close()
            sourceShader = source.makeShader(FilterTileMode.CLAMP, FilterTileMode.CLAMP, SamplingMode.LINEAR)
            shaderSource = source
        }
        meshPaint.shader = sourceShader
        warped.erase(backgroundArgb or 0xff000000.toInt())
        requireNotNull(canvas).drawVertices(
            VertexMode.TRIANGLES,
            vertices,
            null,
            textureCoordinates,
            DYNAMIC_FLOW_MESH_INDICES,
            BlendMode.SRC_OVER,
            meshPaint,
        )
        val bounds = Rect.makeWH(width.toFloat(), height.toFloat())
        washPaint.color = washPrimaryArgb
        requireNotNull(canvas).drawRect(bounds, washPaint)
        washPaint.color = washSecondaryArgb
        requireNotNull(canvas).drawRect(bounds, washPaint)
        blurDynamicFlowBitmap(warped, pixels, highPrecision, temporary, boxSizes)
        warped.notifyPixelsChanged()
        return warped
    }

    override fun close() {
        sourceShader?.close()
        meshPaint.close()
        washPaint.close()
        canvas?.close()
        bitmap?.close()
        sourceShader = null
        canvas = null
        bitmap = null
    }
}

private val DYNAMIC_FLOW_MESH_INDICES = buildList {
    val stride = DYNAMIC_FLOW_MESH_COLUMNS + 1
    for (row in 0 until DYNAMIC_FLOW_MESH_ROWS) {
        for (column in 0 until DYNAMIC_FLOW_MESH_COLUMNS) {
            val topLeft = row * stride + column
            val topRight = topLeft + 1
            val bottomLeft = topLeft + stride
            val bottomRight = bottomLeft + 1
            add(topLeft)
            add(topRight)
            add(bottomLeft)
            add(topRight)
            add(bottomRight)
            add(bottomLeft)
        }
    }
}.map(Int::toShort).toShortArray()

internal class DynamicFlowMesh(val seed: Int) {
    private val templateIndex = ((seed.toLong() and 0x7fffffffL) % DYNAMIC_FLOW_MESH_TEMPLATE_COUNT).toInt()
    private val vertices = Array((DYNAMIC_FLOW_MESH_COLUMNS + 1) * (DYNAMIC_FLOW_MESH_ROWS + 1)) { index ->
        Vertex(
            index % (DYNAMIC_FLOW_MESH_COLUMNS + 1),
            index / (DYNAMIC_FLOW_MESH_COLUMNS + 1),
            seed,
            DYNAMIC_FLOW_MESH_TEMPLATE_SEEDS[templateIndex],
        )
    }

    private class Vertex(val column: Int, val row: Int, seed: Int, templateSeed: Int) {
        val horizontalPhase = dynamicFlowMeshPhase(seed, templateSeed, column, row, axis = 4)
        val verticalPhase = dynamicFlowMeshPhase(seed, templateSeed, column, row, axis = 5)
        val horizontalSpeed = dynamicFlowMeshSpeed(seed, templateSeed, column, row, axis = 6)
        val verticalSpeed = dynamicFlowMeshSpeed(seed, templateSeed, column, row, axis = 7)
        val maxOffset = when {
            (column == 0 || column == DYNAMIC_FLOW_MESH_COLUMNS) && (row == 0 || row == DYNAMIC_FLOW_MESH_ROWS) ->
                DYNAMIC_FLOW_MESH_CORNER_OFFSET
            column == 0 || column == DYNAMIC_FLOW_MESH_COLUMNS || row == 0 || row == DYNAMIC_FLOW_MESH_ROWS ->
                DYNAMIC_FLOW_MESH_EDGE_OFFSET
            else -> DYNAMIC_FLOW_MESH_INTERIOR_OFFSET
        }
    }

    private class ShapeNoise(seed: Int, templateSeed: Int, vertex: Vertex) {
        val localX = dynamicFlowMeshUnitNoise(seed, templateSeed, vertex.column, vertex.row, 0)
        val localY = dynamicFlowMeshUnitNoise(seed, templateSeed, vertex.column, vertex.row, 1)
        val coarseX = dynamicFlowMeshUnitNoise(seed, templateSeed, vertex.column / 2, vertex.row / 2, 2)
        val coarseY = dynamicFlowMeshUnitNoise(seed, templateSeed, vertex.column / 2, vertex.row / 2, 3)
    }

    private val templates = arrayOfNulls<Array<ShapeNoise>>(DYNAMIC_FLOW_MESH_TEMPLATE_COUNT)
    private fun template(index: Int): Array<ShapeNoise> = templates[index] ?: Array(vertices.size) {
        ShapeNoise(seed, DYNAMIC_FLOW_MESH_TEMPLATE_SEEDS[index], vertices[it])
    }.also { templates[index] = it }

    fun fillVertices(output: FloatArray, width: Int, height: Int, timeMillis: Long) {
        require(output.size == vertices.size * 2)
        val phase = timeMillis.toDouble() / 30_000.0 * (PI * 2.0)
        val segment = timeMillis.coerceAtLeast(0L) / 24_000L
        val fraction = (timeMillis.coerceAtLeast(0L) % 24_000L) / 24_000f
        val blend = fraction * fraction * (3f - 2f * fraction)
        val from = template(((templateIndex + segment) % templates.size).toInt())
        val to = template(((templateIndex + segment + 1) % templates.size).toInt())
        fun interpolate(first: Float, second: Float) = first + (second - first) * blend
        for (index in vertices.indices) {
            val vertex = vertices[index]
            val first = from[index]
            val next = to[index]
            val staticHorizontal = interpolate(first.localX, next.localX) * 0.68f +
                interpolate(first.coarseX, next.coarseX) * 0.32f
            val staticVertical = interpolate(first.localY, next.localY) * 0.68f +
                interpolate(first.coarseY, next.coarseY) * 0.32f
            val horizontalDrift = sin(phase * vertex.horizontalSpeed + vertex.horizontalPhase).toFloat()
            val verticalDrift = cos(phase * vertex.verticalSpeed + vertex.verticalPhase).toFloat()
            val x = width * vertex.column.toFloat() / DYNAMIC_FLOW_MESH_COLUMNS
            val y = height * vertex.row.toFloat() / DYNAMIC_FLOW_MESH_ROWS
            output[index * 2] = x + (staticHorizontal * 0.55f + horizontalDrift * DYNAMIC_FLOW_MESH_DRIFT) *
                width * vertex.maxOffset
            output[index * 2 + 1] = y + (staticVertical * 0.55f + verticalDrift * DYNAMIC_FLOW_MESH_DRIFT) *
                height * vertex.maxOffset
        }
    }
}

private val DYNAMIC_FLOW_MESH_TEMPLATE_SEEDS = intArrayOf(
    0x13579BDF,
    0x2468ACE1,
    0x5A17C0DE,
    0x6D2B79F5,
    0x1B873593,
    0x9E3779B9.toInt(),
)

private fun dynamicFlowMeshHash(seed: Int, templateSeed: Int, column: Int, row: Int, axis: Int): Int {
    var value = seed xor templateSeed
    value = value xor (column + 1) * 0x45D9F3B
    value = value xor (row + 1) * 0x119DE1F3
    value = value xor (axis + 1) * 0x27D4EB2D
    value = (value xor (value ushr 16)) * 0x7FEB352D
    value = (value xor (value ushr 15)) * 0x846CA68B.toInt()
    return value xor (value ushr 16)
}

private fun dynamicFlowMeshUnitNoise(seed: Int, templateSeed: Int, column: Int, row: Int, axis: Int): Float {
    val value = dynamicFlowMeshHash(seed, templateSeed, column, row, axis)
    return ((value ushr 8) and 0xffff) / 32_767.5f - 1f
}

private fun dynamicFlowMeshPhase(seed: Int, templateSeed: Int, column: Int, row: Int, axis: Int): Float {
    val value = dynamicFlowMeshHash(seed, templateSeed, column, row, axis)
    return ((value ushr 8) and 0xffff) / 65_535f * (PI * 2f).toFloat()
}

private fun dynamicFlowMeshSpeed(seed: Int, templateSeed: Int, column: Int, row: Int, axis: Int): Float {
    val value = dynamicFlowMeshHash(seed, templateSeed, column, row, axis)
    return 0.42f + ((value ushr 8) and 0xffff) / 65_535f * 0.34f
}

private fun Bitmap.dynamicFlowMeshSeed(): Int {
    val positions = intArrayOf(0, 0, width / 2, height / 2, width - 1, height - 1)
    var hash = 17
    for (index in positions.indices step 2) {
        hash = hash * 31 + getColor(positions[index], positions[index + 1])
    }
    return hash
}

internal fun shouldRenderDynamicFlowFrame(previousFrameNanos: Long?, frameNanos: Long): Boolean =
    previousFrameNanos == null ||
        frameNanos - previousFrameNanos >= DYNAMIC_FLOW_FRAME_INTERVAL_NANOS - 1_000_000L

internal fun blurDynamicFlowBitmap(bitmap: Bitmap, boxSizes: IntArray) {
    val count = bitmap.width * bitmap.height
    blurDynamicFlowBitmap(bitmap, IntArray(count), LongArray(count), LongArray(count), boxSizes)
}

private fun blurDynamicFlowBitmap(
    bitmap: Bitmap,
    pixels: IntArray,
    highPrecisionPixels: LongArray,
    highPrecisionTemporaryPixels: LongArray,
    boxSizes: IntArray,
) {
    val width = bitmap.width
    val height = bitmap.height
    if (boxSizes.isEmpty() || width <= 1 || height <= 1) return
    val pixmap = bitmap.peekPixels() ?: return
    pixmap.use {
        val data = it.buffer
        data.use { buffer ->
            val pointer = Pointer(buffer.writableData())
            pointer.getIntArray(0, pixels.size).copyInto(pixels)
            for (index in pixels.indices) {
                highPrecisionPixels[index] = highPrecisionDynamicFlowPixel(pixels[index])
            }
            for (boxSize in boxSizes) {
                if (boxSize == 1) continue
                val radius = boxSize / 2
                blurDynamicFlowHorizontal(highPrecisionPixels, highPrecisionTemporaryPixels, width, height, radius)
                blurDynamicFlowVertical(highPrecisionTemporaryPixels, highPrecisionPixels, width, height, radius)
            }
            for (index in pixels.indices) pixels[index] = dynamicFlowArgbPixel(highPrecisionPixels[index])
            pointer.write(0, pixels, 0, pixels.size)
        }
    }
    bitmap.notifyPixelsChanged()
}

internal fun dynamicFlowGaussianBoxSizes(radius: Int): IntArray {
    val boundedRadius = radius.coerceIn(1, 25)
    val sourceWidth = boundedRadius * 2 + 1
    val targetVariance = (sourceWidth * sourceWidth - 1) / 12f
    val passCount = 3
    val idealWidth = sqrt((12f * targetVariance / passCount) + 1f)
    var lowerWidth = floor(idealWidth).toInt()
    if (lowerWidth % 2 == 0) lowerWidth -= 1
    val upperWidth = lowerWidth + 2
    val lowerPassCount = round(
        (12f * targetVariance - passCount * lowerWidth * lowerWidth -
            4f * passCount * lowerWidth - 3f * passCount) / (-4f * lowerWidth - 4f),
    ).toInt().coerceIn(0, passCount)
    return IntArray(passCount) { index -> if (index < lowerPassCount) lowerWidth else upperWidth }
}

internal fun blurDynamicFlowHorizontal(
    source: LongArray,
    target: LongArray,
    width: Int,
    height: Int,
    radius: Int,
) {
    val window = radius * 2 + 1
    for (y in 0 until height) {
        val rowStart = y * width
        var alpha = 0
        var red = 0
        var green = 0
        var blue = 0
        for (offset in -radius..radius) {
            val pixel = source[rowStart + offset.coerceIn(0, width - 1)]
            alpha += dynamicFlowHighPrecisionChannel(pixel, 48)
            red += dynamicFlowHighPrecisionChannel(pixel, 32)
            green += dynamicFlowHighPrecisionChannel(pixel, 16)
            blue += dynamicFlowHighPrecisionChannel(pixel, 0)
        }
        for (x in 0 until width) {
            target[rowStart + x] = packDynamicFlowHighPrecisionPixel(
                (alpha + window / 2) / window,
                (red + window / 2) / window,
                (green + window / 2) / window,
                (blue + window / 2) / window,
            )
            val outgoing = source[rowStart + (x - radius).coerceIn(0, width - 1)]
            val incoming = source[rowStart + (x + radius + 1).coerceIn(0, width - 1)]
            alpha += dynamicFlowHighPrecisionChannel(incoming, 48) - dynamicFlowHighPrecisionChannel(outgoing, 48)
            red += dynamicFlowHighPrecisionChannel(incoming, 32) - dynamicFlowHighPrecisionChannel(outgoing, 32)
            green += dynamicFlowHighPrecisionChannel(incoming, 16) - dynamicFlowHighPrecisionChannel(outgoing, 16)
            blue += dynamicFlowHighPrecisionChannel(incoming, 0) - dynamicFlowHighPrecisionChannel(outgoing, 0)
        }
    }
}

internal fun blurDynamicFlowVertical(
    source: LongArray,
    target: LongArray,
    width: Int,
    height: Int,
    radius: Int,
) {
    val window = radius * 2 + 1
    for (x in 0 until width) {
        var alpha = 0
        var red = 0
        var green = 0
        var blue = 0
        for (offset in -radius..radius) {
            val pixel = source[offset.coerceIn(0, height - 1) * width + x]
            alpha += dynamicFlowHighPrecisionChannel(pixel, 48)
            red += dynamicFlowHighPrecisionChannel(pixel, 32)
            green += dynamicFlowHighPrecisionChannel(pixel, 16)
            blue += dynamicFlowHighPrecisionChannel(pixel, 0)
        }
        for (y in 0 until height) {
            target[y * width + x] = packDynamicFlowHighPrecisionPixel(
                (alpha + window / 2) / window,
                (red + window / 2) / window,
                (green + window / 2) / window,
                (blue + window / 2) / window,
            )
            val outgoing = source[(y - radius).coerceIn(0, height - 1) * width + x]
            val incoming = source[(y + radius + 1).coerceIn(0, height - 1) * width + x]
            alpha += dynamicFlowHighPrecisionChannel(incoming, 48) - dynamicFlowHighPrecisionChannel(outgoing, 48)
            red += dynamicFlowHighPrecisionChannel(incoming, 32) - dynamicFlowHighPrecisionChannel(outgoing, 32)
            green += dynamicFlowHighPrecisionChannel(incoming, 16) - dynamicFlowHighPrecisionChannel(outgoing, 16)
            blue += dynamicFlowHighPrecisionChannel(incoming, 0) - dynamicFlowHighPrecisionChannel(outgoing, 0)
        }
    }
}

private fun highPrecisionDynamicFlowPixel(pixel: Int): Long = packDynamicFlowHighPrecisionPixel(
    alpha = (pixel ushr 24 and 0xff) shl DYNAMIC_FLOW_HIGH_PRECISION_CHANNEL_SHIFT,
    red = (pixel ushr 16 and 0xff) shl DYNAMIC_FLOW_HIGH_PRECISION_CHANNEL_SHIFT,
    green = (pixel ushr 8 and 0xff) shl DYNAMIC_FLOW_HIGH_PRECISION_CHANNEL_SHIFT,
    blue = (pixel and 0xff) shl DYNAMIC_FLOW_HIGH_PRECISION_CHANNEL_SHIFT,
)

private fun packDynamicFlowHighPrecisionPixel(alpha: Int, red: Int, green: Int, blue: Int): Long =
    (alpha.toLong() shl 48) or (red.toLong() shl 32) or (green.toLong() shl 16) or blue.toLong()

private fun dynamicFlowHighPrecisionChannel(pixel: Long, shift: Int): Int =
    ((pixel ushr shift) and DYNAMIC_FLOW_HIGH_PRECISION_CHANNEL_MASK).toInt()

private fun dynamicFlowArgbPixel(pixel: Long): Int {
    fun channel(shift: Int): Int = (
        dynamicFlowHighPrecisionChannel(pixel, shift) + (1 shl (DYNAMIC_FLOW_HIGH_PRECISION_CHANNEL_SHIFT - 1))
        ) ushr DYNAMIC_FLOW_HIGH_PRECISION_CHANNEL_SHIFT
    return (channel(48) shl 24) or (channel(32) shl 16) or (channel(16) shl 8) or channel(0)
}

internal fun dynamicFlowArtworkAccent(bitmap: Bitmap?): Color? = representativeDynamicFlowAccent(bitmap)?.toDynamicFlowAccent()

internal fun dynamicFlowBackgroundColor(artwork: DynamicFlowArtwork?, dark: Boolean): Color {
    val accent = artwork?.accent
    if (accent == null) return if (!dark) DynamicFlowLightFallbackColor else if (artwork == null) {
        DynamicFlowFallbackColor
    } else {
        Color(0xFF0B0B0D)
    }
    return if (dark) accent.darken(DYNAMIC_FLOW_BACKGROUND_DARKEN_AMOUNT)
    else accent.lighten(DYNAMIC_FLOW_BACKGROUND_DARKEN_AMOUNT)
}

internal fun dynamicFlowPrimaryWashColor(backgroundColor: Color, dark: Boolean): Color =
    if (dark) blendDynamicFlowColors(backgroundColor, Color.Black, 0.24f).copy(alpha = 0.24f)
    else Color.White.copy(alpha = 0.44f)

internal fun dynamicFlowSecondaryWashColor(dark: Boolean): Color =
    if (dark) Color(0xFF121316).copy(alpha = 0.16f) else Color.White.copy(alpha = 0.16f)

private fun representativeDynamicFlowAccent(bitmap: Bitmap?): Color? {
    if (bitmap == null || bitmap.width <= 0 || bitmap.height <= 0) return null
    val sampleStep = (min(bitmap.width, bitmap.height) / 36).coerceAtLeast(1)
    val buckets = linkedMapOf<Int, LongArray>()
    val fallback = LongArray(4)
    val hsv = FloatArray(3)
    var sampled = 0
    var brightNeutral = 0
    var eligible = 0
    var y = 0
    while (y < bitmap.height) {
        var x = 0
        while (x < bitmap.width) {
            val pixel = bitmap.getColor(x, y)
            if (pixel ushr 24 and 0xff > 24) {
                val red = pixel ushr 16 and 0xff
                val green = pixel ushr 8 and 0xff
                val blue = pixel and 0xff
                rgbToDynamicFlowHsv(red, green, blue, hsv)
                val saturation = hsv[1]
                val value = hsv[2]
                sampled++
                fallback[0]++
                fallback[1] += red.toLong()
                fallback[2] += green.toLong()
                fallback[3] += blue.toLong()
                if (value > 0.78f && saturation < 0.18f) brightNeutral++
                if (value > 0.08f && !(value > 0.94f && saturation < 0.20f)) {
                    eligible++
                    val key = ((red ushr 4) shl 8) or ((green ushr 4) shl 4) or (blue ushr 4)
                    val bucket = buckets.getOrPut(key) { LongArray(4) }
                    bucket[0]++
                    bucket[1] += red.toLong()
                    bucket[2] += green.toLong()
                    bucket[3] += blue.toLong()
                }
            }
            x += sampleStep
        }
        y += sampleStep
    }
    if (fallback[0] == 0L) return null
    if (sampled > 0 && brightNeutral.toFloat() / sampled > 0.56f && eligible.toFloat() / sampled < 0.24f) {
        val count = fallback[0].coerceAtLeast(1L)
        return Color((fallback[1] / count).toInt(), (fallback[2] / count).toInt(), (fallback[3] / count).toInt())
    }
    val best = buckets.values.maxByOrNull { bucket ->
        val count = bucket[0].coerceAtLeast(1L)
        val red = (bucket[1] / count).toInt()
        val green = (bucket[2] / count).toInt()
        val blue = (bucket[3] / count).toInt()
        rgbToDynamicFlowHsv(red, green, blue, hsv)
        val luminance = (0.2126f * red + 0.7152f * green + 0.0722f * blue) / 255f
        val balance = 1f - abs(luminance - 0.50f).coerceIn(0f, 0.50f) * 1.25f
        count.toFloat() * (0.55f + hsv[1] * 1.65f) * (0.75f + balance * 0.55f)
    } ?: fallback
    val count = best[0].coerceAtLeast(1L)
    return Color((best[1] / count).toInt(), (best[2] / count).toInt(), (best[3] / count).toInt())
}

private fun Color.toDynamicFlowAccent(): Color {
    val hsv = rgbToDynamicFlowHsv(
        (red * 255f).toInt().coerceIn(0, 255),
        (green * 255f).toInt().coerceIn(0, 255),
        (blue * 255f).toInt().coerceIn(0, 255),
    )
    if (hsv[1] < 0.12f) return Color(0xFF4D72B8)
    hsv[1] = hsv[1].coerceAtLeast(0.34f)
    hsv[2] = hsv[2].coerceIn(0.46f, 0.88f)
    return Color(dynamicFlowHsvToRgb(hsv[0], hsv[1], hsv[2]))
}

private fun Color.darken(amount: Float): Color = Color(
    red = red * (1f - amount),
    green = green * (1f - amount),
    blue = blue * (1f - amount),
    alpha = 1f,
)

private fun Color.lighten(amount: Float): Color = Color(
    red = red + (1f - red) * amount,
    green = green + (1f - green) * amount,
    blue = blue + (1f - blue) * amount,
    alpha = alpha,
)

private fun blendDynamicFlowColors(first: Color, second: Color, amount: Float): Color {
    val fraction = amount.coerceIn(0f, 1f)
    return Color(
        red = first.red + (second.red - first.red) * fraction,
        green = first.green + (second.green - first.green) * fraction,
        blue = first.blue + (second.blue - first.blue) * fraction,
        alpha = first.alpha + (second.alpha - first.alpha) * fraction,
    )
}

private fun rgbToDynamicFlowHsv(red: Int, green: Int, blue: Int, output: FloatArray = FloatArray(3)): FloatArray {
    val r = red / 255f
    val g = green / 255f
    val b = blue / 255f
    val maximum = maxOf(r, g, b)
    val minimum = minOf(r, g, b)
    val delta = maximum - minimum
    val hue = when {
        delta == 0f -> 0f
        maximum == r -> ((g - b) / delta / 6f).let { if (it < 0f) it + 1f else it }
        maximum == g -> (b - r) / delta / 6f + 1f / 3f
        else -> (r - g) / delta / 6f + 2f / 3f
    }
    output[0] = hue
    output[1] = if (maximum == 0f) 0f else delta / maximum
    output[2] = maximum
    return output
}

private fun dynamicFlowHsvToRgb(hue: Float, saturation: Float, value: Float): Int {
    val h = (hue % 1f).coerceIn(0f, 0.999999f) * 6f
    val sector = floor(h).toInt()
    val fraction = h - sector
    val p = value * (1f - saturation)
    val q = value * (1f - saturation * fraction)
    val t = value * (1f - saturation * (1f - fraction))
    val (red, green, blue) = when (sector) {
        0 -> Triple(value, t, p)
        1 -> Triple(q, value, p)
        2 -> Triple(p, value, t)
        3 -> Triple(p, q, value)
        4 -> Triple(t, p, value)
        else -> Triple(value, p, q)
    }
    return 0xff000000.toInt() or
        ((red * 255f).roundToInt() shl 16) or
        ((green * 255f).roundToInt() shl 8) or
        (blue * 255f).roundToInt()
}
