package com.melox.player.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.zIndex
import com.melox.player.AppUiState
import com.melox.player.model.Track
import kotlinx.coroutines.launch
import top.yukonga.miuix.kmp.basic.Icon
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.basic.TopAppBarDefaults
import top.yukonga.miuix.kmp.blur.Backdrop
import top.yukonga.miuix.kmp.icon.MiuixIcons
import top.yukonga.miuix.kmp.icon.symbol.Close1
import top.yukonga.miuix.kmp.icon.symbol.Delete
import top.yukonga.miuix.kmp.symbol.toImageVector
import top.yukonga.miuix.kmp.theme.LocalContentColor
import top.yukonga.miuix.kmp.theme.MiuixTheme

@Composable
fun QueueOverlay(
    state: AppUiState,
    backdrop: Backdrop?,
    onDismiss: () -> Unit,
    onPlay: (Track, List<Track>) -> Unit,
    onRemove: (Track) -> Unit,
    onPlayNext: (Track) -> Unit,
    onClear: () -> Unit,
) {
    val listState = rememberLazyListState()
    val scope = rememberCoroutineScope()
    val currentIndex = state.queue.indexOfFirst { it.id == state.currentTrack?.id }
    val currentOffset = with(LocalDensity.current) { -16.dp.roundToPx() }
    LaunchedEffect(state.queueExpanded, currentIndex) {
        if (state.queueExpanded && currentIndex >= 0) {
            listState.scrollToItem(currentIndex, currentOffset)
        }
    }
    OverlayBottomSheet(
        show = state.queueExpanded,
        modifier = Modifier.zIndex(15f).padding(top = WindowCaptionHeight),
        onDismissRequest = onDismiss,
        enableWindowDim = true,
        defaultWindowInsetsPadding = false,
        insideMargin = DpSize(0.dp, 0.dp),
        scrollOffset = {
            when {
                state.queue.isEmpty() -> 0f
                listState.firstVisibleItemIndex > 0 -> Float.MAX_VALUE
                else -> listState.firstVisibleItemScrollOffset.toFloat()
            }
        },
        headerBottomContent = {
            QueueSheetHeader(
                title = "播放队列",
                position = "${if (currentIndex >= 0) currentIndex + 1 else 0} / ${state.queue.size}",
                startAction = {
                    BottomSheetHeaderButton(
                        onClick = onDismiss,
                        modifier = Modifier.padding(start = 12.dp),
                        progressiveHeader = true,
                    ) {
                        Icon(
                            MiuixIcons.Symbol.Close1.toImageVector(),
                            "关闭",
                            modifier = Modifier.size(28.dp),
                            tint = MiuixTheme.colorScheme.onSurface,
                        )
                    }
                },
                endAction = {
                    Row(
                        modifier = Modifier.padding(end = 12.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        BottomSheetHeaderButton(
                            onClick = {
                                if (currentIndex >= 0) {
                                    scope.launch { listState.animateScrollToItem(currentIndex, currentOffset) }
                                }
                            },
                            enabled = currentIndex >= 0,
                            progressiveHeader = true,
                        ) {
                            Icon(
                                LocateIcon,
                                "定位当前曲目",
                                modifier = Modifier.size(28.dp),
                                tint = if (currentIndex >= 0) LocalContentColor.current
                                else MiuixTheme.colorScheme.disabledOnSurface,
                            )
                        }
                        BottomSheetHeaderButton(
                            onClick = onClear,
                            enabled = state.queue.isNotEmpty(),
                            progressiveHeader = true,
                        ) {
                            Icon(
                                MiuixIcons.Symbol.Delete.toImageVector(),
                                "清空队列",
                                modifier = Modifier.size(28.dp),
                                tint = if (state.queue.isNotEmpty()) LocalContentColor.current
                                else MiuixTheme.colorScheme.disabledOnSurface,
                            )
                        }
                    }
                },
            )
        },
    ) { headerPadding ->
        if (state.queue.isEmpty()) {
            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Text("队列为空", color = MiuixTheme.colorScheme.onSurfaceVariantSummary)
            }
        } else {
            LazyColumn(
                state = listState,
                modifier = Modifier.fillMaxSize(),
                contentPadding = headerPadding,
            ) {
                itemsIndexed(state.queue, key = { _, track -> track.id }) { index, track ->
                    val current = state.currentTrack?.id == track.id
                    TrackRow(
                        track = track,
                        playing = current,
                        highlighted = current,
                        beforeCurrent = index < currentIndex,
                        onClick = {
                            onPlay(track, state.queue)
                            onDismiss()
                        },
                        showDuration = false,
                        onRemoveClick = { onRemove(track) },
                        onPlayNextClick = if (current) null else {
                            { onPlayNext(track) }
                        },
                    )
                }
            }
        }
    }
}

@Composable
private fun QueueSheetHeader(
    title: String,
    position: String,
    startAction: @Composable () -> Unit,
    endAction: @Composable () -> Unit,
) {
    Layout(
        modifier = Modifier.fillMaxWidth().padding(top = 6.dp),
        content = {
            Box { startAction() }
            Box { endAction() }
            Text(
                text = title,
                fontSize = MiuixTheme.textStyles.title4.fontSize,
                fontWeight = FontWeight.Normal,
                color = MiuixTheme.colorScheme.onSurface,
                textAlign = TextAlign.Center,
            )
            Text(
                text = position,
                style = MiuixTheme.textStyles.body2,
                color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                textAlign = TextAlign.Center,
            )
        },
    ) { measurables, constraints ->
        val width = constraints.maxWidth
        val start = measurables[0].measure(Constraints(maxWidth = width))
        val end = measurables[1].measure(Constraints(maxWidth = width))
        val reservedWidth = 2 * maxOf(start.width, end.width)
        val textConstraints = Constraints(maxWidth = (width - reservedWidth).coerceAtLeast(0))
        val titleText = measurables[2].measure(textConstraints)
        val positionText = measurables[3].measure(textConstraints)
        val titleRowHeight = maxOf(start.height, end.height, titleText.height)
        val titleTop = (titleRowHeight - titleText.height) / 2
        val positionTop = titleTop + titleText.height
        val height = maxOf(titleRowHeight, positionTop + positionText.height) +
            TopAppBarDefaults.SubtitleBottomPadding.roundToPx()
        layout(width, height) {
            start.placeRelative(0, (titleRowHeight - start.height) / 2)
            end.placeRelative(width - end.width, (titleRowHeight - end.height) / 2)
            titleText.placeRelative((width - titleText.width) / 2, titleTop)
            positionText.placeRelative((width - positionText.width) / 2, positionTop)
        }
    }
}
