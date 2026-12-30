package com.melox.player.ui

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import top.yukonga.miuix.kmp.basic.BasicComponent
import top.yukonga.miuix.kmp.basic.HorizontalDivider
import top.yukonga.miuix.kmp.basic.IconButton
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.theme.MiuixTheme
import top.yukonga.miuix.kmp.layout.BottomSheetDefaults
import top.yukonga.miuix.kmp.glass.GlassBottomSheet
import top.yukonga.miuix.kmp.glass.GlassBottomSheetDefaults
import top.yukonga.miuix.kmp.glass.GlassIconButton

@Composable
fun OverlayBottomSheet(
    show: Boolean,
    modifier: Modifier = Modifier,
    title: String? = null,
    startAction: @Composable (() -> Unit)? = null,
    endAction: @Composable (() -> Unit)? = null,
    enableWindowDim: Boolean = true,
    cornerRadius: Dp = BottomSheetDefaults.cornerRadius,
    sheetMaxWidth: Dp = BottomSheetDefaults.maxWidth,
    onDismissRequest: (() -> Unit)? = null,
    onDismissFinished: (() -> Unit)? = null,
    outsideMargin: DpSize = BottomSheetDefaults.outsideMargin,
    insideMargin: DpSize = GlassBottomSheetDefaults.InsideMargin,
    defaultWindowInsetsPadding: Boolean = true,
    dragHandleColor: Color = BottomSheetDefaults.dragHandleColor(),
    allowDismiss: Boolean = true,
    enableNestedScroll: Boolean = true,
    dimColor: Color = GlassBottomSheetDefaults.ScrimColor,
    headerBottomContent: @Composable () -> Unit = {},
    scrollOffset: (() -> Float)? = null,
    content: @Composable (PaddingValues) -> Unit,
) {
    val registryKey = remember { Any() }
    val latestDismiss by rememberUpdatedState(onDismissRequest)
    DisposableEffect(show, allowDismiss, onDismissRequest) {
        if (show && allowDismiss && onDismissRequest != null) {
            OverlayDismissRegistry.register(registryKey, modal = false) { latestDismiss?.invoke() }
        }
        onDispose { OverlayDismissRegistry.unregister(registryKey) }
    }
    val dividerAlpha by animateFloatAsState(
        targetValue = if (scrollOffset?.invoke()?.let { it > 0.5f } == true) 1f else 0f,
        label = "sheetHeaderDivider",
    )
    val customHeaderContent: @Composable () -> Unit = {
        Column(Modifier.fillMaxWidth()) {
            if (title == null) {
                headerBottomContent()
            } else {
                Box(Modifier.fillMaxWidth().padding(top = 6.dp, bottom = 12.dp)) {
                    Box(Modifier.align(Alignment.CenterStart)) { startAction?.invoke() }
                    Text(
                        text = title,
                        modifier = Modifier.align(Alignment.Center),
                        fontSize = MiuixTheme.textStyles.title4.fontSize,
                        fontWeight = FontWeight.Normal,
                        textAlign = TextAlign.Center,
                        color = MiuixTheme.colorScheme.onSurface,
                    )
                    Box(Modifier.align(Alignment.CenterEnd)) { endAction?.invoke() }
                }
                headerBottomContent()
            }
            HorizontalDivider(Modifier.fillMaxWidth().graphicsLayer { alpha = dividerAlpha })
        }
    }
    val sheetContainerColor = if (MiuixTheme.colorScheme.background.luminance() < 0.5f) {
        MiuixTheme.colorScheme.background
    } else {
        Color(0xFFF3F3F3)
    }
    GlassBottomSheet(
        show = show,
        backdrop = LocalMeloxBackdrop.current,
        modifier = modifier,
        title = null,
        startAction = startAction.takeIf { title == null },
        endAction = endAction.takeIf { title == null },
        headerBottomContent = customHeaderContent,
        enableWindowDim = enableWindowDim,
        cornerRadius = cornerRadius,
        sheetMaxWidth = sheetMaxWidth,
        onDismissRequest = onDismissRequest ?: {},
        onDismissFinished = onDismissFinished ?: {},
        outsideMargin = outsideMargin,
        insideMargin = insideMargin,
        defaultWindowInsetsPadding = defaultWindowInsetsPadding,
        dragHandleColor = dragHandleColor,
        allowDismiss = allowDismiss,
        enableNestedScroll = enableNestedScroll,
        renderInRootScaffold = true,
        progressiveBlur = false,
        containerColor = sheetContainerColor,
        dimColor = dimColor,
        scrollOffset = scrollOffset,
        content = content,
    )
}

@Composable
fun BottomSheetMenuItem(
    title: String,
    modifier: Modifier = Modifier,
    startAction: @Composable (() -> Unit)? = null,
    endActions: @Composable (RowScope.() -> Unit)? = null,
    onClick: () -> Unit,
) {
    BasicComponent(
        modifier = modifier,
        startAction = startAction,
        endActions = endActions,
        onClick = onClick,
    ) {
        Text(
            text = title,
            fontSize = MiuixTheme.textStyles.headline1.fontSize,
            fontWeight = FontWeight.Normal,
            color = MiuixTheme.colorScheme.onSurface,
        )
    }
}

@Composable
fun BottomSheetHeaderButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    progressiveHeader: Boolean = false,
    content: @Composable () -> Unit,
) {
    if (enabled && progressiveHeader) {
        GlassIconButton(
            onClick = onClick,
            modifier = modifier,
            backdrop = LocalOverlayButtonBackdrop.current ?: LocalMeloxBackdrop.current,
            inheritTopBarMaterial = false,
            content = content,
        )
    } else {
        IconButton(
            onClick = onClick,
            modifier = modifier,
            enabled = enabled,
            minWidth = GlassBottomSheetDefaults.ButtonSize,
            minHeight = GlassBottomSheetDefaults.ButtonSize,
            content = content,
        )
    }
}
