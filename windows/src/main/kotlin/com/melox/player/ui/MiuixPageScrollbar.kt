package com.melox.player.ui

import androidx.compose.foundation.gestures.ScrollableState
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.runtime.Composable
import androidx.compose.runtime.key
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import top.yukonga.miuix.kmp.basic.ScrollBarDefaults
import top.yukonga.miuix.kmp.basic.VerticalScrollBar
import top.yukonga.miuix.kmp.basic.rememberScrollBarAdapter
import top.yukonga.miuix.kmp.interfaces.ExperimentalScrollBarApi

@OptIn(ExperimentalScrollBarApi::class)
@Composable
fun MiuixPageScrollbar(
    state: Any?,
    topPadding: Dp,
    modifier: Modifier = Modifier,
) {
    if (state !is ScrollableState) return
    key(state) {
        VerticalScrollBar(
            adapter = rememberScrollBarAdapter(state),
            modifier = modifier.fillMaxHeight(),
            trackPadding = PaddingValues(top = topPadding, bottom = 16.dp),
            colors = ScrollBarDefaults.scrollBarColors(trackColor = Color.Unspecified),
            endPadding = ScrollBarDefaults.EndPadding + 6.dp,
            isFadeEnabled = false,
            interactive = true,
            topAppBarScrollBehavior = LocalPageScrollBehavior.current,
        )
    }
}
