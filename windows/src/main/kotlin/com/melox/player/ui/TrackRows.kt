package com.melox.player.ui

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.LocalIndication
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.input.pointer.PointerButton
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.PointerEventType
import androidx.compose.ui.input.pointer.isCtrlPressed
import androidx.compose.ui.input.pointer.isShiftPressed
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.state.ToggleableState
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.melox.player.model.AudioQuality
import com.melox.player.model.Track
import com.melox.player.model.displayArtistName
import com.melox.player.model.resolveAudioQuality
import top.yukonga.miuix.kmp.basic.Checkbox
import top.yukonga.miuix.kmp.basic.CheckboxDefaults
import top.yukonga.miuix.kmp.basic.Icon
import top.yukonga.miuix.kmp.basic.IconButtonDefaults
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.basic.TopAppBarDefaults
import top.yukonga.miuix.kmp.icon.MiuixIcons
import top.yukonga.miuix.kmp.icon.symbol.More
import top.yukonga.miuix.kmp.icon.symbol.Remove2
import top.yukonga.miuix.kmp.symbol.toImageVector
import top.yukonga.miuix.kmp.theme.MiuixTheme

@OptIn(ExperimentalFoundationApi::class, ExperimentalComposeUiApi::class)
@Composable
fun TrackRow(
    track: Track,
    playing: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    onMoreClick: (() -> Unit)? = null,
    showDuration: Boolean = true,
    highlighted: Boolean = false,
    beforeCurrent: Boolean = false,
    onRemoveClick: (() -> Unit)? = null,
    onPlayNextClick: (() -> Unit)? = null,
    artworkText: String? = null,
    showAlbum: Boolean = true,
    onLongClick: (() -> Unit)? = null,
    selectionMode: Boolean = false,
    selected: Boolean = false,
    onCtrlClick: (() -> Unit)? = null,
    onShiftClick: (() -> Unit)? = null,
) {
    val interactionSource = remember { MutableInteractionSource() }
    Row(
        modifier = modifier
            .fillMaxWidth()
            .then(
                if (highlighted) {
                    val dark = MiuixTheme.colorScheme.background.luminance() < 0.5f
                    Modifier.background(MiuixTheme.colorScheme.onSurface.copy(alpha = if (dark) 0.06f else 0.08f))
                } else Modifier,
            )
            .then(
                if (onMoreClick != null) Modifier.pointerInput(onMoreClick) {
                    awaitPointerEventScope {
                        while (true) {
                            val event = awaitPointerEvent()
                            if (event.type == PointerEventType.Press && event.button == PointerButton.Secondary &&
                                event.changes.none { it.isConsumed }
                            ) {
                                event.changes.forEach { it.consume() }
                                onMoreClick()
                            }
                        }
                    }
                } else Modifier,
            )
            .then(
                if (onCtrlClick != null || onShiftClick != null) {
                    Modifier.pointerInput(onCtrlClick, onShiftClick) {
                        awaitPointerEventScope {
                            while (true) {
                                val event = awaitPointerEvent(PointerEventPass.Initial)
                                if (event.type != PointerEventType.Press) continue
                                val down = event.changes.firstOrNull() ?: continue
                                when {
                                    event.keyboardModifiers.isCtrlPressed && onCtrlClick != null -> {
                                        down.consume()
                                        onCtrlClick()
                                    }
                                    event.keyboardModifiers.isShiftPressed && onShiftClick != null -> {
                                        down.consume()
                                        onShiftClick()
                                    }
                                }
                            }
                        }
                    }
                } else Modifier,
            )
            .combinedClickable(
                interactionSource = interactionSource,
                indication = LocalIndication.current,
                onClick = onClick,
                onLongClick = onLongClick,
            )
            .padding(
                PaddingValues(
                    start = 16.dp,
                    top = 8.dp,
                    end = if (onMoreClick != null) 14.dp else TopAppBarDefaults.ActionIconPadding,
                    bottom = 8.dp,
                ),
            ),
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Row(
            modifier = Modifier.weight(1f),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            if (artworkText == null) {
                TrackArtwork(track = track, modifier = Modifier.size(48.dp), shape = RoundedCornerShape(6.dp))
            } else {
                Box(
                    modifier = Modifier.size(48.dp).clip(RoundedCornerShape(6.dp))
                        .background(MiuixTheme.colorScheme.surfaceVariant),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = artworkText,
                        style = MiuixTheme.textStyles.body2,
                        color = MiuixTheme.colorScheme.onSurface,
                    )
                }
            }
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(2.dp),
            ) {
                Text(
                    text = track.title,
                    style = MiuixTheme.textStyles.headline2,
                    fontWeight = FontWeight.Normal,
                    color = if (playing) MiuixTheme.colorScheme.primary else MiuixTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    track.resolveAudioQuality()?.let { ProjectBadge(it) }
                    Text(
                        text = if (showAlbum) {
                            listOfNotNull(displayArtistName(track.artist), track.album).joinToString(" - ")
                        } else {
                            displayArtistName(track.artist)
                        },
                        modifier = Modifier.weight(1f),
                        style = MiuixTheme.textStyles.footnote1,
                        color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        }
        Row(verticalAlignment = Alignment.CenterVertically) {
            if (showDuration && track.durationMs > 0L) {
                Text(
                    text = formatDuration(track.durationMs),
                    modifier = Modifier.width(IconButtonDefaults.MinWidth),
                    style = MiuixTheme.textStyles.footnote2,
                    color = MiuixTheme.colorScheme.onSurfaceVariantActions,
                    textAlign = TextAlign.End,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            if (onPlayNextClick != null) {
                QueueActionIcon(
                    onPlayNextClick,
                    if (beforeCurrent) QueuePlayNextEndIcon else QueuePlayNextStartIcon,
                    "下一首播放",
                )
            }
            if (onRemoveClick != null) {
                QueueActionIcon(onRemoveClick, MiuixIcons.Symbol.Remove2.toImageVector(), "从队列移除")
            }
            if (selectionMode) {
                Box(
                    modifier = Modifier.size(IconButtonDefaults.MinWidth),
                    contentAlignment = Alignment.Center,
                ) {
                    Checkbox(
                        state = if (selected) ToggleableState.On else ToggleableState.Off,
                        onClick = onClick,
                        colors = CheckboxDefaults.checkboxColors(
                            disabledCheckedForegroundColor = MiuixTheme.colorScheme.onPrimary,
                            disabledUncheckedForegroundColor = MiuixTheme.colorScheme.secondary,
                            disabledCheckedBackgroundColor = MiuixTheme.colorScheme.primary,
                            disabledUncheckedBackgroundColor = MiuixTheme.colorScheme.secondary,
                        ),
                        enabled = true,
                        modifier = Modifier.scale(20f / 26f),
                    )
                }
            } else if (onMoreClick != null) {
                Box(
                    modifier = Modifier.size(IconButtonDefaults.MinWidth).clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null,
                        onClick = onMoreClick,
                    ),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = MiuixIcons.Symbol.More.toImageVector(),
                        contentDescription = "更多操作",
                        modifier = Modifier.size(24.dp),
                        tint = MiuixTheme.colorScheme.onSurfaceVariantActions,
                    )
                }
            }
        }
    }
}

@Composable
private fun QueueActionIcon(onClick: () -> Unit, imageVector: androidx.compose.ui.graphics.vector.ImageVector, description: String) {
    Box(
        modifier = Modifier.size(IconButtonDefaults.MinWidth).clickable(
            interactionSource = remember { MutableInteractionSource() },
            indication = null,
            onClick = onClick,
        ),
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            imageVector = imageVector,
            contentDescription = description,
            modifier = Modifier.size(24.dp),
            tint = MiuixTheme.colorScheme.onSurfaceVariantActions,
        )
    }
}

internal data class AudioQualityBadgeColors(val text: Color, val background: Color)

internal fun audioQualityBadgeColors(quality: AudioQuality, dark: Boolean): AudioQualityBadgeColors = when (quality) {
    AudioQuality.RAW -> if (dark) {
        AudioQualityBadgeColors(Color(0xFFFF858D), Color(0xFF43191D))
    } else {
        AudioQualityBadgeColors(Color(0xFFE24D4D), Color(0xFFFFD6DA))
    }
    AudioQuality.HI_RES -> if (dark) {
        AudioQualityBadgeColors(Color(0xFFE8C34A), Color(0xFF3A3010))
    } else {
        AudioQualityBadgeColors(Color(0xFFB88600), Color(0xFFFFE1A8))
    }
    AudioQuality.SQ -> if (dark) {
        AudioQualityBadgeColors(Color(0xFFC294F4), Color(0xFF30203F))
    } else {
        AudioQualityBadgeColors(Color(0xFF8A5ED3), Color(0xFFE3D6FB))
    }
    AudioQuality.HQ -> if (dark) {
        AudioQualityBadgeColors(Color(0xFF79B8FF), Color(0xFF102A43))
    } else {
        AudioQualityBadgeColors(Color(0xFF3A7DDE), Color(0xFFD2E4FF))
    }
}

@Composable
fun ProjectBadge(quality: AudioQuality) {
    val colors = audioQualityBadgeColors(quality, MiuixTheme.colorScheme.surface.luminance() < 0.5f)
    Box(
        modifier = Modifier.defaultMinSize(minHeight = 14.dp)
            .clip(RoundedCornerShape(3.dp))
            .background(colors.background)
            .padding(horizontal = 4.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = quality.label,
            color = colors.text,
            style = MiuixTheme.textStyles.footnote2,
            fontSize = 9.sp,
            fontFamily = LocalMiSansFontFamily.current,
            fontWeight = FontWeight.SemiBold,
            maxLines = 1,
            softWrap = false,
        )
    }
}

fun formatDuration(durationMs: Long): String {
    val totalSeconds = durationMs.coerceAtLeast(0L) / 1_000L
    val hours = totalSeconds / 3_600L
    val minutes = totalSeconds % 3_600L / 60L
    val seconds = totalSeconds % 60L
    return if (hours > 0L) "%d:%02d:%02d".format(hours, minutes, seconds)
    else "%d:%02d".format(minutes, seconds)
}

fun formatTime(durationMs: Long): String {
    val totalSeconds = (durationMs.coerceAtLeast(0L) + 500L) / 1_000L
    val hours = totalSeconds / 3_600L
    val minutes = totalSeconds % 3_600L / 60L
    val seconds = totalSeconds % 60L
    return if (hours > 0L) "%d:%02d:%02d".format(hours, minutes, seconds)
    else "%d:%02d".format(minutes, seconds)
}
