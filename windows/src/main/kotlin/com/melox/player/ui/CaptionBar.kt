package com.melox.player.ui

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.hoverable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsHoveredAsState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.painter.Painter
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.path
import androidx.compose.ui.layout.boundsInWindow
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.unit.dp
import androidx.compose.ui.zIndex
import top.yukonga.miuix.kmp.basic.Icon
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.blur.Backdrop
import top.yukonga.miuix.kmp.theme.MiuixTheme

internal val WindowCaptionHeight = 40.dp
internal val WindowCaptionIconSize = 22.dp
internal val WindowCaptionButtonsWidth = 186.dp

private val WindowPlayerCollapseIcon = ImageVector.Builder(
    defaultWidth = 24.dp,
    defaultHeight = 24.dp,
    viewportWidth = 24f,
    viewportHeight = 24f,
).path(
    stroke = SolidColor(Color.Black),
    strokeLineWidth = 2f,
    strokeLineCap = StrokeCap.Round,
    strokeLineJoin = StrokeJoin.Round,
) {
    moveTo(22f, 7f)
    lineTo(12f, 17f)
    lineTo(2f, 7f)
}.build()

@Composable
fun WindowControls(
    maximized: Boolean,
    icon: Painter,
    playerExpanded: Boolean,
    topmost: Boolean,
    fullScreen: Boolean,
    backdrop: Backdrop?,
    onMinimize: () -> Unit,
    onToggleMaximize: () -> Unit,
    onToggleTopmost: () -> Unit,
    onToggleFullScreen: () -> Unit,
    onRefreshLibrary: () -> Unit,
    desktopLyricsEnabled: Boolean,
    desktopLyricsLocked: Boolean,
    onToggleDesktopLyrics: () -> Unit,
    onToggleDesktopLyricsLock: () -> Unit,
    onClose: () -> Unit,
    onPlayerClose: () -> Unit,
) {
    val playerProgress by animateFloatAsState(if (playerExpanded) 1f else 0f, tween(180))
    var menuExpanded by remember { mutableStateOf(false) }
    var menuAnchorBounds by remember { mutableStateOf(Rect.Zero) }
    Box(Modifier.fillMaxWidth().height(WindowCaptionHeight).zIndex(1_000f)) {
        Row(
            modifier = Modifier.fillMaxSize().padding(start = 9.dp).graphicsLayer { alpha = 1f - playerProgress },
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Image(painter = icon, contentDescription = null, modifier = Modifier.size(WindowCaptionIconSize))
            Spacer(Modifier.width(8.dp))
            Text("Melox for Windows", style = MiuixTheme.textStyles.body1, color = MiuixTheme.colorScheme.onSurface)
        }
        if (playerProgress > 0.01f) {
            Box(
                modifier = Modifier.align(Alignment.CenterStart).padding(start = 1.dp)
                    .graphicsLayer { alpha = playerProgress },
            ) {
                WindowControlButton(WindowPlayerCollapseIcon, "收起播放页", onPlayerClose)
            }
        }
        Row(
            modifier = Modifier.align(Alignment.CenterEnd).padding(end = 1.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(Modifier.onGloballyPositioned { menuAnchorBounds = it.boundsInWindow() }) {
                WindowControlButton(WindowOptionsIcon, "窗口选项", { menuExpanded = true })
            }
            WindowControlButton(WindowMinimizeIcon, "最小化", onMinimize)
            WindowControlButton(
                if (maximized) WindowRestoreIcon else WindowMaximizeIcon,
                "最大化/还原",
                onToggleMaximize,
            )
            WindowControlButton(WindowCloseIcon, "关闭", onClose, closeButton = true, width = 47.dp)
        }
    }
    GlassDropdownMenu(
        show = menuExpanded,
        anchorBounds = menuAnchorBounds,
        entries = listOf(
            GlassMenuEntry("置于顶层", selected = topmost) {
                onToggleTopmost()
                menuExpanded = false
            },
            GlassMenuEntry("全屏", selected = fullScreen) {
                onToggleFullScreen()
                menuExpanded = false
            },
            GlassMenuEntry("刷新音乐库", dividerBefore = true) {
                onRefreshLibrary()
                menuExpanded = false
            },
            GlassMenuEntry("桌面歌词", selected = desktopLyricsEnabled, dividerBefore = true) {
                onToggleDesktopLyrics()
                menuExpanded = false
            },
            GlassMenuEntry("固定桌面歌词", selected = desktopLyricsLocked) {
                onToggleDesktopLyricsLock()
                menuExpanded = false
            },
        ),
        onDismiss = { menuExpanded = false },
        backdrop = backdrop,
        renderInRootScaffold = false,
        verticalOffset = WindowCaptionHeight,
        anchorFromTop = true,
    )
}

@Composable
private fun WindowControlButton(
    icon: ImageVector,
    description: String,
    onClick: () -> Unit,
    closeButton: Boolean = false,
    width: androidx.compose.ui.unit.Dp = 46.dp,
) {
    val interactionSource = remember { MutableInteractionSource() }
    val hovered by interactionSource.collectIsHoveredAsState()
    val background = when {
        closeButton && hovered -> Color(0xFFC42B1C)
        hovered -> MiuixTheme.colorScheme.onSurface.copy(alpha = 0.08f)
        else -> Color.Transparent
    }
    val contentColor = if (closeButton && hovered) Color.White else MiuixTheme.colorScheme.onSurface
    Box(
        modifier = Modifier.size(width, WindowCaptionHeight)
            .background(background)
            .hoverable(interactionSource)
            .clickable(interactionSource = interactionSource, indication = null, onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Icon(icon, description, modifier = Modifier.size(16.dp), tint = contentColor)
    }
}
