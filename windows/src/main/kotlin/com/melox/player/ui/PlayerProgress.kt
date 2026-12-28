package com.melox.player.ui

import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.unit.dp
import top.yukonga.miuix.kmp.theme.MiuixTheme

@Composable
fun PlayerProgressTrack(
    positionMs: Long,
    durationMs: Long,
    onSeek: (Float) -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    smartTransitionId: Long = 0L,
) {
    var dragging by remember { mutableStateOf(false) }
    var dragProgress by remember { mutableFloatStateOf(0f) }
    val progress = if (dragging) {
        dragProgress
    } else if (durationMs > 0L) {
        (positionMs.toFloat() / durationMs).coerceIn(0f, 1f)
    } else {
        0f
    }
    val trackHeight by animateDpAsState(
        targetValue = if (dragging) 12.dp else 6.dp,
        animationSpec = spring(dampingRatio = 0.85f, stiffness = 550f),
        label = "playerProgressHeight",
    )
    val glowAlpha by animateFloatAsState(
        targetValue = if (enabled && !dragging && smartTransitionId != 0L) 1f else 0f,
        animationSpec = tween(250),
        label = "smartTransitionGlow",
    )
    val contentColor = MiuixTheme.colorScheme.onSurface
    Box(
        modifier = modifier.fillMaxWidth().height(24.dp)
            .pointerInput(enabled) {
                if (!enabled) return@pointerInput
                awaitEachGesture {
                    val down = awaitFirstDown()
                    if (durationMs <= 0L) return@awaitEachGesture
                    dragging = true
                    dragProgress = (down.position.x / size.width.coerceAtLeast(1)).coerceIn(0f, 1f)
                    down.consume()
                    try {
                        var active = true
                        while (active) {
                            val event = awaitPointerEvent()
                            event.changes.forEach { change ->
                                if (change.pressed) {
                                    dragProgress = (change.position.x / size.width.coerceAtLeast(1)).coerceIn(0f, 1f)
                                    change.consume()
                                } else {
                                    active = false
                                }
                            }
                        }
                        onSeek(dragProgress)
                    } finally {
                        dragging = false
                    }
                }
            },
        contentAlignment = Alignment.Center,
    ) {
        Canvas(Modifier.fillMaxWidth().height(trackHeight)) {
            val cornerRadius = CornerRadius(size.height / 2f)
            if (glowAlpha > 0f) {
                repeat(3) { index ->
                    val outset = (index + 1) * 3.dp.toPx()
                    drawRoundRect(
                        color = contentColor.copy(alpha = (0.16f - index * 0.04f) * glowAlpha),
                        topLeft = Offset(-outset, -outset),
                        size = Size(size.width + outset * 2, size.height + outset * 2),
                        cornerRadius = CornerRadius(size.height / 2f + outset),
                    )
                }
            }
            drawRoundRect(
                color = contentColor.copy(alpha = 0.12f),
                size = size,
                cornerRadius = cornerRadius,
            )
            if (progress > 0f) {
                drawRoundRect(
                    color = contentColor.copy(alpha = 0.6f),
                    size = Size(size.width * progress, size.height),
                    cornerRadius = cornerRadius,
                )
            }
        }
    }
}
