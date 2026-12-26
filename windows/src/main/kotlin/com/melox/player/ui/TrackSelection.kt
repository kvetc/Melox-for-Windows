package com.melox.player.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import com.melox.player.UserPlaylist
import top.yukonga.miuix.kmp.basic.Icon
import top.yukonga.miuix.kmp.glass.GlassCard
import top.yukonga.miuix.kmp.icon.MiuixIcons
import top.yukonga.miuix.kmp.icon.symbol.Add
import top.yukonga.miuix.kmp.icon.symbol.Close1
import top.yukonga.miuix.kmp.symbol.toImageVector

@Stable
class TrackSelectionState {
    var selectionMode by mutableStateOf(false)
        private set
    var selectedIds by mutableStateOf<Set<String>>(emptySet())
        private set
    private var shiftAnchorId: String? = null

    fun clear() {
        selectionMode = false
        selectedIds = emptySet()
        shiftAnchorId = null
    }

    fun start(id: String) {
        selectionMode = true
        selectedIds = selectedIds + id
        shiftAnchorId = null
    }

    fun toggle(id: String) {
        selectionMode = true
        selectedIds = if (id in selectedIds) selectedIds - id else selectedIds + id
        shiftAnchorId = null
    }

    fun selectRange(orderedIds: List<String>, id: String) {
        selectionMode = true
        val anchorIndex = orderedIds.indexOf(shiftAnchorId)
        val targetIndex = orderedIds.indexOf(id)
        if (anchorIndex >= 0 && targetIndex >= 0) {
            selectedIds = selectedIds + orderedIds.subList(
                minOf(anchorIndex, targetIndex),
                maxOf(anchorIndex, targetIndex) + 1,
            )
            shiftAnchorId = null
        } else {
            selectedIds = selectedIds + id
            shiftAnchorId = id
        }
    }

    fun toggleAll(orderedIds: List<String>) {
        selectedIds = if (selectedIds.containsAll(orderedIds)) emptySet() else orderedIds.toSet()
        shiftAnchorId = null
    }
}

@Composable
fun rememberTrackSelectionState(key: Any): TrackSelectionState = remember(key) { TrackSelectionState() }

@Composable
fun SelectionPlaylistPicker(
    show: Boolean,
    playlists: List<UserPlaylist>,
    onDismiss: () -> Unit,
    onSelect: (String) -> Unit,
    onCreate: (String) -> Unit,
) {
    val scrollState = rememberScrollState()
    var createPlaylistVisible by remember { mutableStateOf(false) }
    OverlayBottomSheet(
        show = show,
        modifier = Modifier.padding(top = WindowCaptionHeight),
        title = "添加到歌单",
        startAction = {
            BottomSheetHeaderButton(onClick = onDismiss, progressiveHeader = true) {
                Icon(MiuixIcons.Symbol.Close1.toImageVector(), "关闭", modifier = Modifier.size(28.dp))
            }
        },
        endAction = {
            BottomSheetHeaderButton(onClick = { createPlaylistVisible = true }, progressiveHeader = true) {
                Icon(MiuixIcons.Symbol.Add.toImageVector(), "新建歌单", modifier = Modifier.size(28.dp))
            }
        },
        onDismissRequest = onDismiss,
        enableWindowDim = true,
        defaultWindowInsetsPadding = false,
        insideMargin = DpSize(12.dp, 0.dp),
        scrollOffset = { scrollState.value.toFloat() },
    ) { headerPadding ->
        Column(
            modifier = Modifier.fillMaxWidth()
                .verticalScroll(scrollState)
                .padding(headerPadding)
                .padding(bottom = 16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            GlassCard(modifier = Modifier.fillMaxWidth()) {
                playlists.forEach { playlist ->
                    PlaylistPickerRow(
                        playlist = playlist,
                        onClick = { onSelect(playlist.id) },
                    )
                }
            }
        }
    }
    PlaylistNameDialog(
        show = createPlaylistVisible,
        title = "新建歌单",
        backdrop = LocalMeloxBackdrop.current,
        onDismiss = { createPlaylistVisible = false },
        onConfirm = { name ->
            onCreate(name)
            createPlaylistVisible = false
        },
    )
}
