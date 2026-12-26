package com.melox.player.ui

import androidx.compose.foundation.gestures.detectDragGesturesAfterLongPress
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.unit.dp
import androidx.compose.ui.zIndex
import com.melox.player.AppController
import com.melox.player.AppUiState
import com.melox.player.DetailType
import top.yukonga.miuix.kmp.basic.Icon
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.glass.GlassIconButton
import top.yukonga.miuix.kmp.icon.MiuixIcons
import top.yukonga.miuix.kmp.icon.symbol.ChevronBackward
import top.yukonga.miuix.kmp.symbol.toImageVector
import top.yukonga.miuix.kmp.theme.MiuixTheme

@Composable
fun PlaylistLibraryScreen(
    controller: AppController,
    state: AppUiState,
    wide: Boolean,
) {
    val userPlaylists = remember(state.userPlaylists) {
        state.userPlaylists.map { playlist ->
            PlaylistSummary(
                id = playlist.id,
                name = playlist.name,
                tracks = playlist.tracks,
                customCover = playlist.customCover,
            )
        }
    }
    var draftPlaylists by remember { mutableStateOf(userPlaylists) }
    val folderPlaylists = remember(state.tracks, state.settings.folderPlaylistsEnabled, state.folderSortConfig) {
        if (!state.settings.folderPlaylistsEnabled) emptyList()
        else {
            state.tracks.groupBy { it.path.parent?.fileName?.toString() ?: "音乐目录" }
                .entries.sortedFolderGroups(state.folderSortConfig)
                .map { group -> PlaylistSummary(id = "folder:${group.key}", name = group.key, tracks = group.value) }
        }
    }
    val displayedPlaylists = draftPlaylists + folderPlaylists
    val listState = rememberPersistentLazyListState(controller, "playlists")
    var showCreate by remember { mutableStateOf(false) }
    var draggedId by remember { mutableStateOf<String?>(null) }
    var pointerInRoot by remember { mutableStateOf(Offset.Zero) }
    var pointerContainerOrigin by remember { mutableStateOf(Offset.Zero) }
    var dragGrabOffset by remember { mutableStateOf(Offset.Zero) }
    val centers = remember { mutableMapOf<String, Offset>() }
    val origins = remember { mutableMapOf<String, Offset>() }
    LaunchedEffect(userPlaylists, draggedId) {
        if (draggedId == null) draftPlaylists = userPlaylists
    }

    fun moveDraggedPlaylist(targetId: String) {
        val activeId = draggedId ?: return
        val from = draftPlaylists.indexOfFirst { it.id == activeId }
        val to = draftPlaylists.indexOfFirst { it.id == targetId }
        if (from >= 0 && to >= 0 && from != to) {
            draftPlaylists = draftPlaylists.toMutableList().apply { add(to, removeAt(from)) }
        }
    }

    PageFrame(
        title = "歌单",
        wide = wide,
        initialContentScrolled = controller.scrollPosition("playlists").let { it.index > 0 || it.offset > 0 },
        navigationIcon = {
            if (state.playlistSecondary) {
                GlassIconButton(onClick = controller::closePlaylistSecondary) {
                    Icon(
                        imageVector = MiuixIcons.Symbol.ChevronBackward.toImageVector(),
                        contentDescription = "返回首页",
                        modifier = Modifier.size(28.dp),
                    )
                }
            }
        },
        actions = {
            PlaylistOverviewMenuButton(
                onCreate = { showCreate = true },
                onImport = { choosePlaylistImport(state.settings.musicFolder)?.let(controller::importPlaylist) },
            )
        },
    ) {
        PageScrollToTop { listState.scrollToItem(0) }
        SyncPageScrollState(listState, wide)
        BoxWithConstraints(
            Modifier.fillMaxSize()
                .onGloballyPositioned { pointerContainerOrigin = it.boundsInRoot().topLeft }
                .pointerInput(Unit) {
                awaitPointerEventScope {
                    while (true) {
                        val event = awaitPointerEvent(PointerEventPass.Initial)
                        if (draggedId != null) {
                            event.changes.firstOrNull()?.let {
                                pointerInRoot = pointerContainerOrigin + it.position
                            }
                        }
                    }
                }
            },
        ) {
            val columns = responsiveGridColumnCount(
                availableWidth = maxWidth - 32.dp,
                maximumColumns = if (wide) 6 else 3,
            )
            LazyColumn(
                state = listState,
                modifier = Modifier.fillMaxSize().pageNestedScroll(),
                contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 160.dp).withPageTopPadding(),
            ) {
                if (displayedPlaylists.isEmpty()) {
                    item {
                        Column(
                            modifier = Modifier.fillMaxWidth().padding(vertical = 96.dp),
                            horizontalAlignment = androidx.compose.ui.Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            Text(
                                text = "暂无歌单",
                                modifier = Modifier.padding(bottom = 12.dp),
                                color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                            )
                        }
                    }
                } else {
                    item {
                        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                            displayedPlaylists.chunked(columns).forEach { row ->
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                                ) {
                                    row.forEach { playlist ->
                                        val isFolder = playlist.id.startsWith("folder:")
                                        PlaylistCard(
                                            playlist = playlist,
                                            onClick = {
                                                if (draggedId == null) {
                                                    if (isFolder) controller.openDetail(DetailType.FOLDER, playlist.name)
                                                    else controller.openDetail(DetailType.PLAYLIST, playlist.id)
                                                }
                                            },
                                            modifier = Modifier.weight(1f)
                                                .onGloballyPositioned { coordinates ->
                                                    val bounds = coordinates.boundsInRoot()
                                                    centers[playlist.id] = bounds.center
                                                    origins[playlist.id] = bounds.topLeft
                                                }
                                                .zIndex(if (draggedId == playlist.id) 1f else 0f)
                                                .graphicsLayer {
                                                    if (draggedId == playlist.id) {
                                                        val origin = origins[playlist.id] ?: pointerInRoot
                                                        translationX = pointerInRoot.x - origin.x - dragGrabOffset.x
                                                        translationY = pointerInRoot.y - origin.y - dragGrabOffset.y
                                                    }
                                                }
                                                .then(
                                                    if (isFolder) Modifier
                                                    else Modifier.pointerInput(playlist.id) {
                                                        detectDragGesturesAfterLongPress(
                                                            onDragStart = { start ->
                                                                draggedId = playlist.id
                                                                pointerInRoot = (origins[playlist.id] ?: Offset.Zero) + start
                                                                dragGrabOffset = start
                                                            },
                                                            onDrag = { change, _ ->
                                                                change.consume()
                                                            },
                                                            onDragEnd = {
                                                                val nearest = centers.minByOrNull { (_, center) ->
                                                                    (center - pointerInRoot).getDistance()
                                                                }?.key
                                                                nearest?.let(::moveDraggedPlaylist)
                                                                controller.reorderPlaylists(draftPlaylists.map { it.id })
                                                                draggedId = null
                                                            },
                                                            onDragCancel = {
                                                                draftPlaylists = userPlaylists
                                                                draggedId = null
                                                            },
                                                        )
                                                    },
                                                ),
                                        )
                                    }
                                    repeat(columns - row.size) {
                                        Spacer(Modifier.weight(1f))
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
    PlaylistNameDialog(
        show = showCreate,
        title = "新建歌单",
        backdrop = LocalMeloxBackdrop.current,
        onDismiss = { showCreate = false },
        onConfirm = { name ->
            controller.createPlaylist(name)
            showCreate = false
        },
    )
}
