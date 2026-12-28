package com.melox.player.ui

import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import top.yukonga.miuix.kmp.basic.DropdownEntry
import top.yukonga.miuix.kmp.blur.Backdrop
import top.yukonga.miuix.kmp.basic.HorizontalDivider
import top.yukonga.miuix.kmp.glass.GlassDropdownPopup
import top.yukonga.miuix.kmp.glass.GlassIconDropdownMenu
import top.yukonga.miuix.kmp.glass.GlassPopupAnchor
import top.yukonga.miuix.kmp.glass.GlassPopupItem
import kotlinx.coroutines.delay
import top.yukonga.miuix.kmp.utils.MiuixPopupUtils.Companion.PopupLayout

data class GlassMenuEntry(
    val text: String,
    val summary: String? = null,
    val selected: Boolean = false,
    val dividerBefore: Boolean = false,
    val icon: ImageVector? = null,
    val children: List<GlassMenuEntry> = emptyList(),
    val onClick: () -> Unit = {},
)

@Composable
fun GlassDropdownMenu(
    show: Boolean,
    anchorBounds: Rect,
    entries: List<GlassMenuEntry>,
    onDismiss: () -> Unit,
    anchor: GlassPopupAnchor? = null,
    backdrop: Backdrop? = null,
    renderInRootScaffold: Boolean = true,
    verticalOffset: Dp = 0.dp,
    anchorFromTop: Boolean = false,
    anchorHeight: Dp = 148.dp,
) {
    val mounted = remember { mutableStateOf(false) }
    LaunchedEffect(show) {
        if (show) {
            mounted.value = true
        } else {
            delay(300)
            mounted.value = false
        }
    }
    val popupBackdrop = backdrop ?: LocalOverlayButtonBackdrop.current ?: LocalMeloxBackdrop.current
    val verticalOffsetPx = with(LocalDensity.current) { verticalOffset.toPx() }
    if (!mounted.value) return
    PopupLayout(
        visible = mounted,
        enableWindowDim = false,
        enableBackHandler = false,
        enterTransition = EnterTransition.None,
        exitTransition = ExitTransition.None,
        renderInRootScaffold = renderInRootScaffold,
    ) {
        Box(modifier = Modifier.fillMaxSize()) {
            val anchorY = if (anchorFromTop) anchorBounds.top else anchorBounds.center.y
            GlassDropdownPopup(
                show = show,
                onDismissRequest = onDismiss,
                anchorBounds = anchorBounds.copy(
                    top = anchorY + verticalOffsetPx,
                    bottom = anchorY + verticalOffsetPx + with(LocalDensity.current) { anchorHeight.toPx() },
                ),
                anchor = anchor,
                backdrop = popupBackdrop,
            ) {
                entries.forEach { entry ->
                    if (entry.dividerBefore) {
                        HorizontalDivider(modifier = Modifier.padding(horizontal = 20.dp, vertical = 8.dp))
                    }
                    GlassPopupItem(
                        text = entry.text,
                        summary = entry.summary,
                        icon = entry.icon,
                        selected = entry.selected,
                        onClick = entry.onClick,
                    )
                }
            }
        }
    }
}

@Composable
fun GlassToolbarMenu(
    show: Boolean,
    anchor: GlassPopupAnchor,
    entries: List<DropdownEntry>,
    anchorContent: @Composable () -> Unit,
    onDismiss: () -> Unit,
) {
    val mounted = remember { mutableStateOf(false) }
    LaunchedEffect(show) {
        if (show) {
            mounted.value = true
        } else {
            delay(300)
            mounted.value = false
        }
    }
    val popupBackdrop = LocalMeloxBackdrop.current
    if (!mounted.value) return
    PopupLayout(
        visible = mounted,
        enableWindowDim = false,
        enableBackHandler = false,
        enterTransition = EnterTransition.None,
        exitTransition = ExitTransition.None,
        renderInRootScaffold = true,
    ) {
        Box(modifier = Modifier.fillMaxSize()) {
            GlassIconDropdownMenu(
                show = show,
                onDismissRequest = onDismiss,
                anchor = anchor,
                anchorContent = anchorContent,
                entries = entries,
                backdrop = popupBackdrop,
                collapseOnSelection = true,
            )
        }
    }
}
