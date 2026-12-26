package com.melox.player.ui

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.calculateEndPadding
import androidx.compose.foundation.layout.calculateStartPadding
import com.melox.player.AppController
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.layout.layout
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.offset
import androidx.compose.ui.unit.dp
import top.yukonga.miuix.kmp.basic.ScrollBehavior
import top.yukonga.miuix.kmp.basic.SnackbarHostState
import top.yukonga.miuix.kmp.blur.Backdrop
import top.yukonga.miuix.kmp.blur.LayerBackdrop
import top.yukonga.miuix.kmp.blur.ProgressiveBlur
import top.yukonga.miuix.kmp.blur.layerBackdrop
import top.yukonga.miuix.kmp.blur.progressiveTextureBlur
import top.yukonga.miuix.kmp.blur.rememberLayerBackdrop
import top.yukonga.miuix.kmp.glass.GlassTopAppBarDefaults

val LocalMeloxBackdrop = staticCompositionLocalOf<LayerBackdrop?> { null }
val LocalOverlayButtonBackdrop = staticCompositionLocalOf<Backdrop?> { null }
val LocalTextInputFocused = staticCompositionLocalOf<MutableState<Boolean>?> { null }
val LocalAppController = staticCompositionLocalOf<AppController?> { null }
val LocalPageScrollBehavior = staticCompositionLocalOf<ScrollBehavior?> { null }
val LocalPageTopPadding = staticCompositionLocalOf<Dp> { 0.dp }
val LocalWideSafeInset = staticCompositionLocalOf<Dp> { 0.dp }
val LocalTopBarOverlayPadding = staticCompositionLocalOf<Dp> { 0.dp }
val LocalPageScrollToTop = staticCompositionLocalOf<androidx.compose.runtime.MutableState<(() -> Unit)?>?> { null }
val LocalPageContentScrolled = staticCompositionLocalOf<androidx.compose.runtime.MutableState<Boolean>?> { null }
val LocalStartAlignedDetailTitle = staticCompositionLocalOf { false }
val LocalPageNestedScrollEnabled = staticCompositionLocalOf { true }
val LocalSnackbarHostState = staticCompositionLocalOf<SnackbarHostState?> { null }

@Composable
fun GlassWarmup() {
    val backdrop = rememberLayerBackdrop()
    Box(
        Modifier
            .size(1.dp)
            .alpha(0.01f)
            .layerBackdrop(backdrop)
            .progressiveTextureBlur(
                backdrop = backdrop,
                shape = RectangleShape,
                gradient = ProgressiveBlur.Top,
                blurRadius = GlassTopAppBarDefaults.ProgressiveBlurRadius.value,
            ),
    )
}

@Composable
fun PaddingValues.withPageTopPadding(): PaddingValues {
    val direction = LocalLayoutDirection.current
    return PaddingValues(
        start = calculateLeftPadding(direction),
        top = calculateTopPadding() + LocalPageTopPadding.current,
        end = calculateRightPadding(direction),
        bottom = calculateBottomPadding(),
    )
}

@Composable
fun Modifier.expandHorizontalScrollViewport(padding: PaddingValues): Modifier {
    val direction = LocalLayoutDirection.current
    return layout { measurable, constraints ->
        val startPx = padding.calculateStartPadding(direction).roundToPx()
        val extraWidth = startPx + padding.calculateEndPadding(direction).roundToPx()
        val placeable = measurable.measure(constraints.offset(horizontal = extraWidth))
        layout(placeable.width - extraWidth, placeable.height) {
            placeable.placeRelative(-startPx, 0)
        }
    }
}

@Composable
fun Modifier.pageNestedScroll(enabled: Boolean = true): Modifier {
    if (!enabled || !LocalPageNestedScrollEnabled.current) return this
    val behavior = LocalPageScrollBehavior.current
    return behavior?.let { nestedScroll(it.nestedScrollConnection) } ?: this
}
