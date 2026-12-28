package com.melox.player.ui

import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.PointerButton
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.PointerEventType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.boundsInWindow
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInWindow
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.delay
import top.yukonga.miuix.kmp.basic.HorizontalDivider
import top.yukonga.miuix.kmp.glass.GlassDropdownPopup
import top.yukonga.miuix.kmp.glass.GlassPopupDefaults
import top.yukonga.miuix.kmp.glass.GlassPopupItem
import top.yukonga.miuix.kmp.glass.GlassPopupSizing
import top.yukonga.miuix.kmp.glass.GlassSecondaryPopup
import top.yukonga.miuix.kmp.utils.MiuixPopupUtils.Companion.PopupLayout

internal class GlassContextMenuTarget(
    val onOpen: (Offset) -> Unit,
    val onClose: () -> Unit,
    val layer: Int = 0,
) {
    var bounds: Rect = Rect.Zero
}

internal class GlassContextMenuRegistry {
    private val targets = mutableListOf<GlassContextMenuTarget>()
    private var active: GlassContextMenuTarget? = null

    fun register(target: GlassContextMenuTarget) {
        if (target !in targets) targets += target
    }

    fun unregister(target: GlassContextMenuTarget) {
        targets -= target
        if (active === target) active = null
    }

    fun open(target: GlassContextMenuTarget, localOffset: Offset) {
        active?.takeIf { it !== target }?.let(::close)
        active = target
        target.onOpen(localOffset)
    }

    fun close(target: GlassContextMenuTarget) {
        if (active === target) active = null
        target.onClose()
    }

    fun openAt(windowPoint: Offset): Boolean {
        val minimumLayer = active?.layer ?: 0
        active?.let(::close)
        val target = targets.lastOrNull { it.layer >= minimumLayer && it.bounds.contains(windowPoint) } ?: return false
        open(target, windowPoint - target.bounds.topLeft)
        return true
    }
}

private val contextMenuRegistry = GlassContextMenuRegistry()
private val ContextMenuWidth = 240.dp
internal const val GLASS_CONTEXT_MENU_LAYER_PLAYER = 1

@OptIn(ExperimentalComposeUiApi::class)
@Composable
fun GlassContextMenuArea(
    entries: List<GlassMenuEntry>,
    modifier: Modifier = Modifier,
    layer: Int = 0,
    content: @Composable () -> Unit,
) {
    var expanded by remember { mutableStateOf(false) }
    var anchorOffset by remember { mutableStateOf(Offset.Zero) }
    var origin by remember { mutableStateOf(Offset.Zero) }
    var submenuEntry by remember { mutableStateOf<GlassMenuEntry?>(null) }
    var submenuOpen by remember { mutableStateOf(false) }
    var submenuAnchor by remember { mutableStateOf(Rect.Zero) }
    val submenuSink by animateFloatAsState(
        targetValue = if (submenuOpen) 1f else 0f,
        animationSpec = tween(durationMillis = 200),
        label = "contextMenuSubmenuSink",
    )
    val target = remember(layer) {
        GlassContextMenuTarget(
            onOpen = { localOffset ->
                anchorOffset = origin + localOffset
                submenuEntry = null
                submenuOpen = false
                expanded = true
            },
            onClose = {
                submenuEntry = null
                submenuOpen = false
                expanded = false
            },
            layer = layer,
        )
    }
    DisposableEffect(target) {
        contextMenuRegistry.register(target)
        onDispose { contextMenuRegistry.unregister(target) }
    }
    val mounted = remember { mutableStateOf(false) }
    LaunchedEffect(expanded) {
        if (expanded) {
            mounted.value = true
        } else {
            delay(300)
            mounted.value = false
        }
    }
    Box(
        modifier.onGloballyPositioned {
            origin = it.positionInWindow()
            target.bounds = it.boundsInWindow()
        }.pointerInput(target) {
            awaitPointerEventScope {
                while (true) {
                    val event = awaitPointerEvent(PointerEventPass.Initial)
                    if (event.type != PointerEventType.Press || event.button != PointerButton.Secondary) continue
                    val change = event.changes.firstOrNull() ?: continue
                    contextMenuRegistry.open(target, change.position)
                    event.changes.forEach { it.consume() }
                }
            }
        },
    ) {
        content()
        if (!mounted.value) return@Box
        val backdrop = LocalOverlayButtonBackdrop.current ?: LocalMeloxBackdrop.current
        PopupLayout(
            visible = mounted,
            enableWindowDim = false,
            enableBackHandler = false,
            enterTransition = EnterTransition.None,
            exitTransition = ExitTransition.None,
            renderInRootScaffold = true,
        ) {
            var popupOrigin by remember { mutableStateOf(Offset.Zero) }
            Box(
                Modifier.fillMaxSize().onGloballyPositioned { popupOrigin = it.positionInWindow() }.then(
                    if (expanded) {
                        Modifier.pointerInput(expanded) {
                            awaitPointerEventScope {
                                while (true) {
                                    val event = awaitPointerEvent(PointerEventPass.Initial)
                                    if (event.type != PointerEventType.Press || event.button != PointerButton.Secondary) continue
                                    val change = event.changes.firstOrNull() ?: continue
                                    contextMenuRegistry.openAt(popupOrigin + change.position)
                                    event.changes.forEach { it.consume() }
                                }
                            }
                        }
                    } else {
                        Modifier
                    },
                ),
            ) {
                CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
                    val submenuMask = GlassPopupDefaults.maskColor()
                    GlassDropdownPopup(
                        show = expanded,
                        onDismissRequest = { contextMenuRegistry.close(target) },
                        anchorBounds = Rect(anchorOffset, 1f),
                        backdrop = backdrop,
                        sizing = GlassPopupSizing(minWidth = ContextMenuWidth, maxWidth = ContextMenuWidth, maxHeight = 450.dp),
                        modifier = Modifier.graphicsLayer {
                            scaleX = 1f - submenuSink * 0.025f
                            scaleY = scaleX
                        },
                    ) {
                        Column(Modifier.drawWithCache {
                            val mask = submenuMask.copy(alpha = submenuMask.alpha * submenuSink)
                            val verticalMargin = 8.dp.toPx()
                            onDrawWithContent {
                                drawContent()
                                if (submenuSink > 0f) {
                                    drawRoundRect(
                                        color = mask,
                                        topLeft = Offset(0f, -verticalMargin),
                                        size = Size(size.width, size.height + verticalMargin * 2),
                                        cornerRadius = CornerRadius(24.dp.toPx()),
                                    )
                                }
                            }
                        }) {
                        CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
                            entries.forEach { entry ->
                                if (entry.dividerBefore) {
                                    HorizontalDivider(modifier = Modifier.padding(horizontal = 20.dp, vertical = 8.dp))
                                }
                                val hasChildren = entry.children.isNotEmpty()
                                var rowAnchor by remember(entry) { mutableStateOf(Rect.Zero) }
                                GlassPopupItem(
                                    text = entry.text,
                                    icon = entry.icon,
                                    selected = entry.selected,
                                    showArrow = hasChildren,
                                    modifier = if (hasChildren) {
                                        Modifier.onGloballyPositioned { rowAnchor = it.boundsInWindow() }
                                    } else {
                                        Modifier
                                    },
                                    onClick = {
                                        if (hasChildren) {
                                            submenuAnchor = rowAnchor
                                            submenuEntry = entry
                                            submenuOpen = true
                                        } else {
                                            entry.onClick()
                                            contextMenuRegistry.close(target)
                                        }
                                    },
                                )
                            }
                        }
                        }
                    }
                    val currentSubmenu = submenuEntry
                    if (currentSubmenu != null) {
                        GlassSecondaryPopup(
                            show = submenuOpen,
                            onDismissRequest = { submenuOpen = false },
                            anchorBounds = submenuAnchor,
                            backdrop = backdrop,
                            sizing = GlassPopupSizing(minWidth = ContextMenuWidth, maxWidth = ContextMenuWidth, maxHeight = 450.dp),
                            onDismissFinished = { submenuEntry = null },
                        ) {
                            CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
                                GlassPopupItem(
                                    text = currentSubmenu.text,
                                    icon = currentSubmenu.icon,
                                    showArrow = true,
                                    onClick = { submenuOpen = false },
                                )
                                HorizontalDivider(modifier = Modifier.padding(horizontal = 20.dp, vertical = 8.dp))
                                currentSubmenu.children.forEach { child ->
                                    GlassPopupItem(
                                        text = child.text,
                                        icon = child.icon,
                                        selected = child.selected,
                                        onClick = {
                                            child.onClick()
                                            contextMenuRegistry.close(target)
                                        },
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
