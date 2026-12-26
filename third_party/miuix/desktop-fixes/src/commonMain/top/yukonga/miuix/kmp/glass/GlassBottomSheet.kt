// Copyright 2026, compose-miuix-ui contributors
// SPDX-License-Identifier: Apache-2.0

package top.yukonga.miuix.kmp.glass

import com.melox.player.ui.LocalOverlayButtonBackdrop
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.tween
import androidx.compose.animation.core.updateTransition
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.computedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.layout.layout
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.DpSize
import top.yukonga.miuix.kmp.blur.Backdrop
import top.yukonga.miuix.kmp.layout.BottomSheetDefaults
import top.yukonga.miuix.kmp.layout.BottomSheetOverlayLayout
import top.yukonga.miuix.kmp.layout.BottomSheetSurfaceScope
import top.yukonga.miuix.kmp.layout.SheetMotion
import top.yukonga.miuix.kmp.material.EdgeStroke
import top.yukonga.miuix.kmp.material.GlassDefaults
import top.yukonga.miuix.kmp.material.GlassMaterial
import top.yukonga.miuix.kmp.material.GlassShadows
import top.yukonga.miuix.kmp.material.GlassShape
import top.yukonga.miuix.kmp.material.isRuntimeShaderSupported
import top.yukonga.miuix.kmp.theme.MiuixTheme

/**
 * A Scaffold-hosted glass bottom sheet with an animated scrim, drag dismissal and predictive Back.
 *
 * The [backdrop] must include the page and bars but exclude the sheet host and its scrim.
 * A `null` backdrop or unavailable runtime shaders use [containerColor]. The glass extends to the
 * screen edge and fills upward overscroll. Apply navigation-bar padding inside scrollable content
 * when that spacing should scroll with the content.
 *
 * When [progressiveBlur] is `false` (default), the header sits above the sheet body and the
 * provided [PaddingValues] is `0.dp`. When [progressiveBlur] is `true`, the header overlays the
 * sheet body with a gradient mask during scroll; apply the provided [PaddingValues] to the body or
 * scrollable container so initial content clears the header.
 *
 * It opens, closes and settles with [SheetMotion.Glass], the HyperOS launcher's sheet motion.
 *
 * @param onDismissRequest Called on an allowed outside tap, drag dismissal or back gesture.
 * @param show Whether the sheet is shown.
 * @param backdrop Page backdrop; `null` uses an opaque fill.
 * @param modifier Modifier applied to the sheet panel.
 * @param enableWindowDim Whether to draw and sample the animated [dimColor].
 * @param defaultWindowInsetsPadding Whether to apply the host's default window insets, including IME padding.
 * @param allowDismiss Whether outside taps, drags and back gestures may dismiss the sheet.
 * @param enableNestedScroll Whether child scrolling can transfer motion to the sheet.
 * @param renderInRootScaffold Whether the outermost Scaffold hosts the sheet.
 * @param progressiveBlur Overlay the header with a gradient mask while scrolling; requires applying the provided [PaddingValues] to [content].
 * @param title Optional title; header shows if any of [title], [startAction], or [endAction] is non-null.
 * @param startAction Optional leading header action.
 * @param endAction Optional trailing header action.
 * @param headerBottomContent Content pinned below the title inside the header.
 * @param cornerRadius Top-corner radius; bottom corners remain square.
 * @param sheetMaxWidth Maximum panel width.
 * @param outsideMargin Panel external margins.
 * @param insideMargin Panel content padding.
 * @param dragHandleColor Handle color before its press opacity is applied.
 * @param material Blur input and ordered color layers.
 * @param stroke Optional bloom stroke, omitted on the overscroll extension.
 * @param containerColor Opaque fallback fill.
 * @param dimColor Scrim color before the host applies animation progress.
 * @param onDismissFinished Called after the hide animation completes.
 * @param scrollOffset External scroll offset in pixels (e.g. active pager page); `null` tracks nested scroll.
 * @param content Sheet content receiving top header padding as [PaddingValues] when [progressiveBlur] is `true` (`0.dp` when `false`).
 */
@Composable
fun GlassBottomSheet(
    onDismissRequest: () -> Unit,
    show: Boolean,
    backdrop: Backdrop?,
    modifier: Modifier = Modifier,
    enableWindowDim: Boolean = true,
    defaultWindowInsetsPadding: Boolean = true,
    allowDismiss: Boolean = true,
    enableNestedScroll: Boolean = true,
    renderInRootScaffold: Boolean = true,
    progressiveBlur: Boolean = false,
    title: String? = null,
    startAction: @Composable (() -> Unit)? = null,
    endAction: @Composable (() -> Unit)? = null,
    headerBottomContent: @Composable () -> Unit = {},
    cornerRadius: Dp = BottomSheetDefaults.cornerRadius,
    sheetMaxWidth: Dp = BottomSheetDefaults.maxWidth,
    outsideMargin: DpSize = BottomSheetDefaults.outsideMargin,
    insideMargin: DpSize = GlassBottomSheetDefaults.InsideMargin,
    dragHandleColor: Color = BottomSheetDefaults.dragHandleColor(),
    material: GlassMaterial = GlassBottomSheetDefaults.material(),
    stroke: EdgeStroke? = GlassBottomSheetDefaults.stroke(),
    containerColor: Color = if (backdrop != null && isRuntimeShaderSupported()) {
        MiuixTheme.colorScheme.background
    } else {
        GlassBottomSheetDefaults.containerColor()
    },
    dimColor: Color = GlassBottomSheetDefaults.ScrimColor,
    onDismissFinished: (() -> Unit)? = null,
    scrollOffset: (() -> Float)? = null,
    content: @Composable (PaddingValues) -> Unit,
) {
    val sheetContent: @Composable (PaddingValues) -> Unit = { padding ->
        CompositionLocalProvider(LocalOverlayButtonBackdrop provides backdrop) {
            content(padding)
        }
    }
    val wrappedStartAction: (@Composable () -> Unit)? = startAction?.let { action ->
        {
            CompositionLocalProvider(LocalOverlayButtonBackdrop provides backdrop) {
                action()
            }
        }
    }
    val wrappedEndAction: (@Composable () -> Unit)? = endAction?.let { action ->
        {
            CompositionLocalProvider(LocalOverlayButtonBackdrop provides backdrop) {
                action()
            }
        }
    }
    val wrappedHeaderBottomContent: @Composable () -> Unit = {
        CompositionLocalProvider(LocalOverlayButtonBackdrop provides backdrop) {
            headerBottomContent()
        }
    }
    if (!progressiveBlur) {
        BottomSheetOverlayLayout(
            show = show,
            modifier = modifier,
            title = title,
            startAction = wrappedStartAction,
            endAction = wrappedEndAction,
            headerBottomContent = wrappedHeaderBottomContent,
            backgroundColor = containerColor,
            enableWindowDim = enableWindowDim,
            cornerRadius = cornerRadius,
            sheetMaxWidth = sheetMaxWidth,
            onDismissRequest = onDismissRequest,
            onDismissFinished = onDismissFinished,
            outsideMargin = outsideMargin,
            insideMargin = insideMargin,
            defaultWindowInsetsPadding = defaultWindowInsetsPadding,
            dragHandleColor = dragHandleColor,
            allowDismiss = allowDismiss,
            enableNestedScroll = enableNestedScroll,
            renderInRootScaffold = renderInRootScaffold,
            dimColor = dimColor,
            motion = SheetMotion.Glass,
            overlayHeader = false,
            surface = glassBottomSheetSurface(backdrop, material, stroke, containerColor),
            content = sheetContent,
        )
        return
    }

    val density = LocalDensity.current
    val overhangPx = with(density) { GlassBottomSheetDefaults.ProgressiveBlurOverhang.roundToPx().coerceAtLeast(0) }
    var headerSession by remember { mutableIntStateOf(0) }
    var isContentScrolled by remember(headerSession) { mutableStateOf(false) }
    val headerTransition = key(headerSession) {
        updateTransition(isContentScrolled, label = "glassBottomSheetHeaderFloat")
    }
    val maskProgress = headerTransition.animateFloat(
        transitionSpec = { tween(durationMillis = 100, easing = LinearEasing) },
        label = "glassBottomSheetHeaderMask",
    ) { if (it) 1f else 0f }
    val panelSurface: @Composable BottomSheetSurfaceScope.() -> Modifier =
        glassBottomSheetPanelSurface(backdrop, material, containerColor)
    val foregroundSurface: @Composable BottomSheetSurfaceScope.() -> Modifier =
        glassBottomSheetForegroundSurface(stroke)
    val headerBackground: @Composable (scrollOffset: () -> Float, headerHeightPx: () -> Int) -> Unit =
        remember(maskProgress, overhangPx, containerColor) {
            { scrollOffset, headerHeightPx ->
                LaunchedEffect(scrollOffset, headerSession) {
                    snapshotFlow { scrollOffset() > 0.5f }
                        .collect { isContentScrolled = it }
                }
                val bandActive by remember(maskProgress) {
                    computedStateOf { maskProgress.value > 0.001f }
                }
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .layout { measurable, constraints ->
                            val heightPx = (headerHeightPx() + overhangPx).coerceIn(0, constraints.maxHeight)
                            val placeable = measurable.measure(constraints.copy(minHeight = heightPx, maxHeight = heightPx))
                            layout(placeable.width, heightPx) {
                                placeable.placeRelative(0, 0)
                            }
                        }
                        .graphicsLayer {
                            alpha = maskProgress.value
                        }
                        .drawWithCache {
                            val headerFraction = (headerHeightPx().toFloat() / size.height.coerceAtLeast(1f)).coerceIn(0f, 0.9f)
                            val fadeBrush = Brush.verticalGradient(
                                0f to containerColor,
                                (headerFraction * 0.75f) to containerColor,
                                headerFraction to containerColor.copy(alpha = 0.85f),
                                1f to Color.Transparent,
                            )
                            onDrawBehind {
                                if (bandActive) drawRect(fadeBrush)
                            }
                        },
                )
            }
        }

    BottomSheetOverlayLayout(
        show = show,
        modifier = modifier,
        title = title,
        startAction = wrappedStartAction,
        endAction = wrappedEndAction,
        headerBottomContent = wrappedHeaderBottomContent,
        enableWindowDim = enableWindowDim,
        cornerRadius = cornerRadius,
        sheetMaxWidth = sheetMaxWidth,
        onDismissRequest = onDismissRequest,
        onDismissFinished = {
            headerSession++
            onDismissFinished?.invoke()
        },
        outsideMargin = outsideMargin,
        insideMargin = insideMargin,
        defaultWindowInsetsPadding = defaultWindowInsetsPadding,
        dragHandleColor = dragHandleColor,
        allowDismiss = allowDismiss,
        enableNestedScroll = enableNestedScroll,
        renderInRootScaffold = renderInRootScaffold,
        dimColor = dimColor,
        motion = SheetMotion.Glass,
        overlayHeader = true,
        surface = panelSurface,
        foregroundSurface = foregroundSurface,
        headerBackground = headerBackground,
        scrollOffset = scrollOffset,
        content = sheetContent,
    )
}
