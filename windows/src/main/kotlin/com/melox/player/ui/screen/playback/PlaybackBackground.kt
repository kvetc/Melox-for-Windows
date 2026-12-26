package com.melox.player.ui.screen.playback

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.asComposeImageBitmap
import androidx.compose.ui.graphics.colorspace.ColorSpaces
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.painter.BitmapPainter
import androidx.compose.ui.layout.ContentScale
import com.melox.player.model.Track
import com.melox.player.playback.PlaybackStatus
import com.melox.player.settings.PlaybackBackgroundStyle
import com.melox.player.ui.ArtworkResolution
import com.melox.player.ui.LocalWindowRenderActive
import com.melox.player.ui.loadTrackArtwork
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import org.jetbrains.skia.Bitmap
import org.jetbrains.skia.BlendMode
import org.jetbrains.skia.Canvas
import org.jetbrains.skia.ColorFilter
import org.jetbrains.skia.ColorMatrix
import org.jetbrains.skia.Image
import org.jetbrains.skia.Paint
import org.jetbrains.skia.Rect
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.random.Random

internal data class PlaybackArtworkResource(
    val trackId: String,
    val flowArtwork: DynamicFlowArtwork?,
    val blurredArtwork: Bitmap?,
    val artworkDark: Boolean?,
    val isLoading: Boolean,
)

@Composable
internal fun rememberPlaybackArtworkResource(
    track: Track,
    backgroundStyle: PlaybackBackgroundStyle,
): PlaybackArtworkResource {
    val resource by produceState(
        initialValue = PlaybackArtworkResource(track.id, null, null, null, isLoading = true),
        track.id,
        track.modifiedMs,
        backgroundStyle,
    ) {
        value = value.copy(isLoading = true)
        val lease = loadTrackArtwork(track, ArtworkResolution.SMALL)
        val loaded = withContext(Dispatchers.Default) {
            val source = lease?.nativeBitmap
            val flow = if (backgroundStyle == PlaybackBackgroundStyle.DYNAMIC_FLOW && source != null) {
                DynamicFlowArtwork(source)
            } else {
                null
            }
            val blurred = if (backgroundStyle == PlaybackBackgroundStyle.BLURRED_ARTWORK && source != null) {
                createBlurredArtwork(source)
            } else {
                null
            }
            ensureActive()
            Triple(flow, blurred, flow?.artworkDark)
        }
        value = PlaybackArtworkResource(track.id, loaded.first, loaded.second, loaded.third, isLoading = false)
        awaitDispose { lease?.close() }
    }
    return resource.copy(isLoading = resource.isLoading || resource.trackId != track.id)
}

@Composable
internal fun PlaybackBackground(
    track: Track,
    resource: PlaybackArtworkResource,
    style: PlaybackBackgroundStyle,
    dark: Boolean,
    playbackStatus: PlaybackStatus,
    modifier: Modifier = Modifier,
) {
    when (style) {
        PlaybackBackgroundStyle.BLURRED_ARTWORK -> BlurredArtworkBackground(
            track = track,
            resource = resource,
            animate = playbackStatus == PlaybackStatus.PLAYING && LocalWindowRenderActive.current,
            modifier = modifier,
        )
        PlaybackBackgroundStyle.DYNAMIC_FLOW -> DynamicFlowBackground(
            trackId = track.id,
            artwork = resource.flowArtwork,
            artworkLoading = resource.isLoading,
            backgroundColor = dynamicFlowBackgroundColor(resource.flowArtwork, dark),
            dark = dark,
            animate = playbackStatus == PlaybackStatus.PLAYING && LocalWindowRenderActive.current,
            modifier = modifier,
        )
    }
}

private data class BlurredArtworkLayer(val key: String, val bitmap: Bitmap)

@Composable
private fun BlurredArtworkBackground(
    track: Track,
    resource: PlaybackArtworkResource,
    animate: Boolean,
    modifier: Modifier = Modifier,
) {
    var current by remember { mutableStateOf<BlurredArtworkLayer?>(null) }
    var outgoing by remember { mutableStateOf<BlurredArtworkLayer?>(null) }
    val progress = remember { Animatable(1f) }
    LaunchedEffect(track.id, resource.isLoading, resource.blurredArtwork) {
        if (resource.isLoading) return@LaunchedEffect
        val target = resource.blurredArtwork?.let { BlurredArtworkLayer(track.id, it) }
        if (target?.bitmap === current?.bitmap) return@LaunchedEffect
        outgoing = current
        current = target
        progress.snapTo(0f)
        progress.animateTo(1f, tween(400, easing = FastOutSlowInEasing))
        outgoing = null
    }
    Box(modifier.background(Color(0xFF242424)).clipToBounds()) {
        val animationKey = current?.key ?: outgoing?.key
        val phase = remember(animationKey) { Animatable(0f) }
        var segment by remember(animationKey) { mutableIntStateOf(0) }
        LaunchedEffect(animate, animationKey) {
            if (!animate || animationKey == null) return@LaunchedEffect
            while (true) {
                val remaining = (12_000f * (1f - phase.value)).roundToInt().coerceAtLeast(1)
                phase.animateTo(1f, tween(remaining, easing = LinearEasing))
                segment++
                phase.snapTo(0f)
            }
        }
        val start = remember(animationKey, segment) { createKenBurnsFrame(animationKey.orEmpty(), segment) }
        val end = remember(animationKey, segment) { createKenBurnsFrame(animationKey.orEmpty(), segment + 1) }
        val frame = {
            val value = (cos((phase.value.coerceIn(0f, 1f) + 1f) * PI) / 2.0 + 0.5).toFloat()
            KenBurnsFrame(
                scale = start.scale + (end.scale - start.scale) * value,
                horizontalBias = start.horizontalBias + (end.horizontalBias - start.horizontalBias) * value,
                verticalBias = start.verticalBias + (end.verticalBias - start.verticalBias) * value,
            )
        }
        outgoing?.let { MovingBlurredArtwork(it.bitmap, frame, 1f) }
        current?.let { MovingBlurredArtwork(it.bitmap, frame, progress.value) }
    }
}

private data class KenBurnsFrame(val scale: Float, val horizontalBias: Float, val verticalBias: Float)

@Composable
private fun MovingBlurredArtwork(bitmap: Bitmap, frame: () -> KenBurnsFrame, alpha: Float) {
    val painter = remember(bitmap) { BitmapPainter(bitmap.asComposeImageBitmap(), filterQuality = FilterQuality.Low) }
    Image(
        painter = painter,
        contentDescription = null,
        contentScale = ContentScale.Crop,
        modifier = Modifier.fillMaxSize().graphicsLayer {
            val current = frame()
            scaleX = current.scale
            scaleY = current.scale
            translationX = current.horizontalBias * size.width * (current.scale - 1f) * 0.5f
            translationY = current.verticalBias * size.height * (current.scale - 1f) * 0.5f
            this.alpha = alpha.coerceIn(0f, 1f)
        },
    )
}

private fun createKenBurnsFrame(key: String, segment: Int): KenBurnsFrame {
    val random = Random(key.hashCode().toLong() xor segment.toLong() * -7046029254386353131L)
    return KenBurnsFrame(
        scale = 1.08f + random.nextFloat() * 0.12f,
        horizontalBias = random.nextFloat() * 2f - 1f,
        verticalBias = random.nextFloat() * 2f - 1f,
    )
}

private const val BLURRED_ARTWORK_SIZE = 128
private const val BLURRED_ARTWORK_RADIUS = 25
private const val BLURRED_ARTWORK_SATURATION = 1.5f
private const val BLURRED_ARTWORK_OVERLAY = 0x4D000000

internal fun createBlurredArtwork(source: Bitmap): Bitmap {
    val sampled = Bitmap().apply { allocN32Pixels(BLURRED_ARTWORK_SIZE, BLURRED_ARTWORK_SIZE) }
    val saturation = BLURRED_ARTWORK_SATURATION
    val inverse = 1f - saturation
    val red = 0.213f * inverse
    val green = 0.715f * inverse
    val blue = 0.072f * inverse
    val artworkPaint = Paint().apply {
        colorFilter = ColorFilter.makeMatrix(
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
    val sourceEdge = minOf(source.width, source.height)
    val sourceLeft = (source.width - sourceEdge) / 2f
    val sourceTop = (source.height - sourceEdge) / 2f
    Image.makeFromBitmap(source).use { image ->
        Canvas(sampled).use { canvas ->
            canvas.drawImageRect(
                image,
                Rect.makeXYWH(sourceLeft, sourceTop, sourceEdge.toFloat(), sourceEdge.toFloat()),
                Rect.makeWH(BLURRED_ARTWORK_SIZE.toFloat(), BLURRED_ARTWORK_SIZE.toFloat()),
                artworkPaint,
            )
            Paint().apply { color = BLURRED_ARTWORK_OVERLAY; blendMode = BlendMode.OVERLAY }.use { paint ->
                canvas.drawRect(Rect.makeWH(sampled.width.toFloat(), sampled.height.toFloat()), paint)
            }
            Paint().apply { color = BLURRED_ARTWORK_OVERLAY }.use { paint ->
                canvas.drawRect(Rect.makeWH(sampled.width.toFloat(), sampled.height.toFloat()), paint)
            }
        }
    }
    artworkPaint.close()
    blurDynamicFlowBitmap(sampled, dynamicFlowGaussianBoxSizes(BLURRED_ARTWORK_RADIUS))
    sampled.setImmutable()
    return sampled
}

internal fun playbackArtworkBackgroundIsDark(lightCoverage: Float?): Boolean? = lightCoverage?.let { it < 0.5f }

internal fun samplePlaybackArtworkLightCoverage(source: Bitmap): Float? {
    val step = (minOf(source.width, source.height) / 32).coerceAtLeast(1)
    val edgeWidth = step * 3
    var light = 0
    var opaque = 0
    var lightEdge = 0
    var opaqueEdge = 0
    var y = step / 2
    while (y < source.height) {
        var x = step / 2
        while (x < source.width) {
            val color = Color(source.getColor(x, y))
            if (color.alpha >= 0.5f) {
                opaque++
                val isLight = color.convert(ColorSpaces.Oklab).red >= 0.65f
                if (isLight) light++
                if (x < edgeWidth || x >= source.width - edgeWidth || y < edgeWidth || y >= source.height - edgeWidth) {
                    opaqueEdge++
                    if (isLight) lightEdge++
                }
            }
            x += step
        }
        y += step
    }
    if (opaque == 0) return null
    val artworkCoverage = light.toFloat() / opaque
    val edgeCoverage = if (opaqueEdge > 0) lightEdge.toFloat() / opaqueEdge else null
    return if (edgeCoverage == null) artworkCoverage else artworkCoverage * 0.6f + edgeCoverage * 0.4f
}
