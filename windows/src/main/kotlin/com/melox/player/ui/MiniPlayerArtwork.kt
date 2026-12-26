package com.melox.player.ui

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.BlurEffect
import androidx.compose.ui.graphics.TileMode
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.melox.player.model.Track
import kotlin.math.PI
import kotlin.math.roundToInt
import kotlin.math.sin

internal data class ArtworkFlipFrame(
    val showBack: Boolean,
    val rotationY: Float,
    val blurFraction: Float,
    val translationFraction: Float,
)

internal fun artworkFlipFrame(progress: Float, direction: Int): ArtworkFlipFrame {
    val p = progress.coerceIn(0f, 1f)
    val showBack = p >= 0.5f
    val sign = if (direction < 0) -1f else 1f
    return ArtworkFlipFrame(
        showBack = showBack,
        rotationY = sign * (180f * progress - if (showBack) 180f else 0f),
        blurFraction = if (progress <= 0f || progress >= 1f) 0f else sin(PI * p).toFloat(),
        translationFraction = -sign * sin(2 * PI * p).toFloat() * 0.04f,
    )
}

@Composable
fun MiniPlayerArtwork(
    track: Track,
    direction: Int,
    modifier: Modifier = Modifier,
    contentPadding: Dp = 0.dp,
    circular: Boolean = true,
    resolution: ArtworkResolution = ArtworkResolution.SMALL,
) {
    val state = remember { MiniArtworkFlipState(track, track.id) }
    LaunchedEffect(track, direction) {
        state.transitionTo(track, track.id, direction, 400)
    }
    Box(modifier, contentAlignment = Alignment.Center) {
        Box(Modifier.fillMaxSize().padding(contentPadding).graphicsLayer {
            transformOrigin = TransformOrigin.Center
            rotationY = state.frame.rotationY
            translationX = size.width * state.frame.translationFraction
            cameraDistance = maxOf(size.width, size.height, 1f) * 3f
            clip = false
        }) {
            Box(Modifier.fillMaxSize().graphicsLayer {
                val radius = minOf(size.width, size.height) * 0.08f * state.frame.blurFraction
                renderEffect = if (radius > 0.1f) BlurEffect(radius, radius, TileMode.Clamp) else null
                shape = if (circular) CircleShape else RoundedCornerShape(12.dp)
                clip = true
            }) {
                TrackArtwork(
                    track = state.visibleValue,
                    modifier = Modifier.fillMaxSize(),
                    shape = if (circular) CircleShape else RoundedCornerShape(12.dp),
                    resolution = resolution,
                )
            }
        }
    }
}

internal class MiniArtworkFlipState<T>(initialValue: T, initialKey: Any?) {
    private var front by mutableStateOf(initialValue)
    private var back by mutableStateOf<T?>(null)
    private var frontKey: Any? = initialKey
    private var backKey: Any? = null
    private var direction by mutableStateOf(1)
    val progress = Animatable(1f)
    val isRunning: Boolean get() = back != null
    val frame: ArtworkFlipFrame by derivedStateOf {
        artworkFlipFrame(if (isRunning) progress.value else 0f, direction)
    }
    private val visibleIsBack by derivedStateOf { isRunning && progress.value >= 0.5f }
    val visibleValue: T get() = if (visibleIsBack) back ?: front else front

    suspend fun transitionTo(value: T, key: Any?, requestedDirection: Int, durationMillis: Int) {
        if (isRunning) {
            if (key == backKey || value === back) {
                back = value
                backKey = key
                finish(durationMillis)
                return
            }
            if (progress.value < 0.5f) {
                if (key == frontKey || value === front) {
                    frontKey = key
                    settleToFront(durationMillis)
                    front = value
                    return
                }
                back = value
                backKey = key
                finish(durationMillis)
                return
            }
            finish(durationMillis)
        }
        if (key == frontKey) {
            front = value
            return
        }
        progress.snapTo(0f)
        back = value
        backKey = key
        direction = if (requestedDirection < 0) -1 else 1
        finish(durationMillis)
    }

    private suspend fun settleToFront(durationMillis: Int) {
        progress.animateTo(
            0f,
            tween((durationMillis * progress.value).roundToInt(), easing = FastOutSlowInEasing),
        )
        back = null
        backKey = null
    }

    private suspend fun finish(durationMillis: Int) {
        val start = progress.value
        if (start < 1f) {
            val remaining = (durationMillis * (1f - start)).roundToInt().coerceAtLeast(60)
            progress.animateTo(1.04f, tween(remaining, easing = FastOutSlowInEasing))
            progress.animateTo(1f, spring(dampingRatio = 1f, stiffness = 100f, visibilityThreshold = 0.001f))
        } else {
            progress.animateTo(1f, spring(dampingRatio = 1f, stiffness = 100f, visibilityThreshold = 0.001f))
        }
        front = back ?: return
        frontKey = backKey
        back = null
        backKey = null
    }
}
