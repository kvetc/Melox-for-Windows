package com.melox.player.ui

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.ContentTransform
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.core.Easing
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.unit.IntOffset
import top.yukonga.miuix.kmp.blur.rememberLayerBackdrop
import top.yukonga.miuix.kmp.theme.MiuixTheme
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.sin
import kotlin.math.sqrt

internal fun shouldAnimateSecondaryPage(
    initialDepth: Int,
    targetDepth: Int,
    primaryPageChanged: Boolean,
    wideShortcutChanged: Boolean,
): Boolean = initialDepth != targetDepth && !primaryPageChanged && !wideShortcutChanged

@Composable
fun <T, S> MiuixSecondaryPageTransition(
    targetState: T,
    contentState: S,
    depth: (T) -> Int,
    modifier: Modifier = Modifier,
    animate: (initial: T, target: T) -> Boolean = { initial, target -> depth(initial) != depth(target) },
    contentKey: (T) -> Any? = { it },
    content: @Composable (T, S) -> Unit,
) {
    AnimatedContent(
        targetState = targetState,
        modifier = modifier.fillMaxSize().clipToBounds(),
        transitionSpec = {
            if (animate(initialState, targetState)) {
                miuixPushTransform(
                    forward = depth(targetState) > depth(initialState),
                    targetDepth = depth(targetState),
                )
            } else {
                EnterTransition.None togetherWith ExitTransition.None
            }
        },
        label = "miuixSecondaryPage",
        contentKey = contentKey,
        content = { target ->
            val retainedContentState = remember(contentKey(target)) { mutableStateOf(contentState) }
            if (target == targetState) retainedContentState.value = contentState
            val parentBackdrop = LocalMeloxBackdrop.current
            val layerBackdrop = parentBackdrop?.let {
                rememberLayerBackdrop(backgroundColor = MiuixTheme.colorScheme.surface)
            }
            CompositionLocalProvider(LocalMeloxBackdrop provides layerBackdrop) {
                content(target, retainedContentState.value)
            }
        },
    )
}

internal fun miuixPushTransform(forward: Boolean, targetDepth: Int): ContentTransform {
    val slideSpec = tween<IntOffset>(500, easing = MiuixNavigationEasing)
    val alphaSpec = tween<Float>(500, easing = MiuixNavigationEasing)
    return if (forward) {
        (slideInHorizontally(animationSpec = slideSpec) { it }
            togetherWith slideOutHorizontally(animationSpec = slideSpec) { -it / 4 } + fadeOut(alphaSpec, 0.9f))
            .apply { targetContentZIndex = targetDepth.toFloat() }
    } else {
        (slideInHorizontally(animationSpec = slideSpec) { -it / 4 } + fadeIn(alphaSpec, 0.9f)
            togetherWith slideOutHorizontally(animationSpec = slideSpec) { it })
            .apply { targetContentZIndex = targetDepth.toFloat() }
    }
}

private object MiuixNavigationEasing : Easing {
    private const val RESPONSE = 0.8
    private const val DAMPING = 0.95
    private val omega = Math.PI * 2 / RESPONSE
    private val k = omega * omega
    private val c = DAMPING * 2 * Math.PI * 2 / RESPONSE
    private val w = sqrt(4 * k - c * c) / 2
    private val r = -c / 2
    private val c2 = r / w

    override fun transform(fraction: Float): Float {
        val t = fraction.toDouble()
        return (exp(r * t) * (-cos(w * t) + c2 * sin(w * t)) + 1).toFloat()
    }
}
