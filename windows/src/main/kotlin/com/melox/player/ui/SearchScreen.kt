package com.melox.player.ui

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.compose.ui.zIndex
import com.melox.player.AppController
import com.melox.player.AppUiState
import com.melox.player.model.Track
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.theme.MiuixTheme
import top.yukonga.miuix.kmp.upstream.glass.GlassSearchOverlay
import top.yukonga.miuix.kmp.upstream.glass.GlassSearchOverlayDefaults

@Composable
fun SearchScreen(
    controller: AppController,
    state: AppUiState,
    wide: Boolean,
) {
    val queryState = rememberTextFieldState()
    val listState = rememberLazyListState()
    val topPadding = LocalTopBarOverlayPadding.current + WindowCaptionHeight
    Box(Modifier.fillMaxSize()) {
    GlassSearchOverlay(
            expanded = state.searchActive,
            onDismissRequest = controller::dismissSearch,
            onActiveChange = controller::setSearchTransitionActive,
            scrollMaterialThreshold = 0.dp,
            modifier = Modifier.fillMaxSize().zIndex(5f),
            horizontalInsetsModifier = Modifier.padding(start = LocalWideSafeInset.current),
            label = "搜索",
            scrollOffset = {
                if (listState.firstVisibleItemIndex > 0) Float.MAX_VALUE
                else listState.firstVisibleItemScrollOffset.toFloat()
            },
            topInsets = androidx.compose.foundation.layout.WindowInsets(0, 0, 0, 0),
            searchTopPadding = { topPadding },
            queryState = queryState,
            clearContentDescription = "清空",
            cancelContentDescription = "取消",
        ) { query ->
            LaunchedEffect(query) { listState.scrollToItem(0) }
            val results = remember(state.tracks, query) { searchTracks(state.tracks, query) }
            if (query.isBlank()) {
                Box(Modifier.fillMaxSize())
            } else if (results.isEmpty()) {
                Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    Text(
                        text = "没有找到匹配结果",
                        color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                    )
                }
            } else {
                LazyColumn(
                    state = listState,
                    modifier = Modifier.fillMaxSize()
                        .padding(start = LocalWideSafeInset.current, end = if (wide) 1.dp else 0.dp),
                    contentPadding = PaddingValues(
                        top = GlassSearchOverlayDefaults.BarHeight + 28.dp + topPadding,
                        bottom = 160.dp,
                    ),
                ) {
                    items(results, key = { it.id }) { track ->
                        TrackContextMenuArea(controller, state, track, wide) {
                            TrackRow(
                                track = track,
                                playing = state.currentTrack?.id == track.id,
                                onClick = { controller.play(track, results) },
                                onMoreClick = { controller.openTrackActions(track) },
                            )
                        }
                    }
                }
            }
        }
        if (state.searchActive || state.searchTransitionActive) {
            MiuixPageScrollbar(
                state = listState,
                topPadding = topPadding + GlassSearchOverlayDefaults.BarHeight + 28.dp,
                modifier = Modifier.align(Alignment.CenterEnd).zIndex(6f),
            )
        }
    }
}

private fun searchTracks(tracks: List<Track>, query: String): List<Track> {
    val normalized = query.trim().lowercase()
    if (normalized.isEmpty()) return emptyList()
    return tracks.filter { track ->
        listOfNotNull(track.title, track.artist, track.album, track.path.toString(), track.path.parent?.fileName?.toString())
            .any { normalized in it.lowercase() }
    }
}
