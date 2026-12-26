package com.melox.player.ui

import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.grid.LazyGridState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.snapshotFlow
import com.melox.player.AppController
import kotlinx.coroutines.launch

internal val LocalPageScrollableState = staticCompositionLocalOf<MutableState<Any?>?> { null }

@Composable
fun rememberPersistentLazyListState(
    controller: AppController,
    key: String,
): LazyListState {
    val saved = remember(key) { controller.scrollPosition(key) }
    val state = remember(key) {
        LazyListState(
            firstVisibleItemIndex = saved.index,
            firstVisibleItemScrollOffset = saved.offset,
        )
    }
    LaunchedEffect(state, key) {
        snapshotFlow { state.firstVisibleItemIndex to state.firstVisibleItemScrollOffset }
            .collect { (index, offset) -> controller.saveScrollPosition(key, index, offset) }
    }
    DisposableEffect(state, key) {
        onDispose { controller.saveScrollPosition(key, state.firstVisibleItemIndex, state.firstVisibleItemScrollOffset) }
    }
    return state
}

@Composable
fun rememberPersistentLazyGridState(
    controller: AppController,
    key: String,
): LazyGridState {
    val saved = remember(key) { controller.scrollPosition(key) }
    val state = remember(key) {
        LazyGridState(
            firstVisibleItemIndex = saved.index,
            firstVisibleItemScrollOffset = saved.offset,
        )
    }
    LaunchedEffect(state, key) {
        snapshotFlow { state.firstVisibleItemIndex to state.firstVisibleItemScrollOffset }
            .collect { (index, offset) -> controller.saveScrollPosition(key, index, offset) }
    }
    DisposableEffect(state, key) {
        onDispose { controller.saveScrollPosition(key, state.firstVisibleItemIndex, state.firstVisibleItemScrollOffset) }
    }
    return state
}

private data class PageScrollSnapshot(
    val index: Int,
    val offset: Int,
    val totalOffset: Int?,
    val limit: Float,
)

@Composable
fun SyncPageScrollState(
    state: Any,
    wide: Boolean,
    collapseHeader: Boolean = false,
    active: Boolean = true,
) {
    val behavior = LocalPageScrollBehavior.current
    val contentScrolled = LocalPageContentScrolled.current
    val itemSizes = remember(state) { mutableMapOf<Int, Int>() }
    val scrollableHolder = LocalPageScrollableState.current
    DisposableEffect(state, scrollableHolder, active) {
        if (active) scrollableHolder?.value = state
        onDispose {
            if (scrollableHolder?.value === state) scrollableHolder.value = null
        }
    }
    LaunchedEffect(state, behavior, contentScrolled, wide, collapseHeader, active) {
        if (!active) return@LaunchedEffect
        snapshotFlow {
            when (state) {
                is LazyListState -> state.layoutInfo.visibleItemsInfo.forEach { itemSizes[it.index] = it.size }
                is LazyGridState -> state.layoutInfo.visibleItemsInfo.forEach { itemSizes[it.index] = it.size.height }
            }
            val (index, offset) = when (state) {
                is LazyListState -> state.firstVisibleItemIndex to state.firstVisibleItemScrollOffset
                is LazyGridState -> state.firstVisibleItemIndex to state.firstVisibleItemScrollOffset
                else -> 0 to 0
            }
            val hasAllPreviousSizes = (0 until index).all { itemSizes.containsKey(it) }
            val totalOffset = when {
                index == 0 -> offset
                hasAllPreviousSizes -> (0 until index).sumOf { itemSizes.getValue(it) } + offset
                else -> null
            }
            PageScrollSnapshot(index, offset, totalOffset, behavior?.state?.heightOffsetLimit ?: 0f)
        }.collect { snapshot ->
            val scrolled = snapshot.index > 0 || snapshot.offset > 0
            contentScrolled?.value = scrolled
            behavior?.state?.let { topBarState ->
                if (collapseHeader) {
                    topBarState.heightOffset = when {
                        snapshot.limit >= 0f -> 0f
                        snapshot.totalOffset == null -> snapshot.limit
                        else -> maxOf(snapshot.limit, -snapshot.totalOffset.toFloat())
                    }
                } else if (!wide) {
                    topBarState.heightOffset = if (scrolled) snapshot.limit else 0f
                }
            }
        }
    }
}

@Composable
fun PageScrollToTop(active: Boolean = true, onScrollToTop: suspend () -> Unit) {
    val scope = rememberCoroutineScope()
    val holder = LocalPageScrollToTop.current
    if (active) holder?.value = { scope.launch { onScrollToTop() } }
}
