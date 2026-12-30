package com.melox.player.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGesturesAfterLongPress
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.BlurEffect
import androidx.compose.ui.graphics.TileMode
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.zIndex
import com.melox.player.AppController
import com.melox.player.AppUiState
import com.melox.player.DetailRoute
import com.melox.player.DetailType
import com.melox.player.MusicSortConfig
import com.melox.player.MusicSortField
import com.melox.player.PlaylistSortField
import com.melox.player.model.AlbumDiscSection
import com.melox.player.model.Track
import com.melox.player.model.buildAlbumDiscSections
import com.melox.player.model.buildArtistGroups
import com.melox.player.model.displayArtistName
import com.melox.player.model.hasArtist
import com.melox.player.model.sortedByMusic
import top.yukonga.miuix.kmp.basic.Button
import top.yukonga.miuix.kmp.basic.ButtonDefaults
import top.yukonga.miuix.kmp.basic.Icon
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.blur.layerBackdrop
import top.yukonga.miuix.kmp.blur.rememberLayerBackdrop
import top.yukonga.miuix.kmp.glass.GlassDialog
import top.yukonga.miuix.kmp.glass.GlassIconButton
import top.yukonga.miuix.kmp.glass.GlassSegmentedTabRow
import top.yukonga.miuix.kmp.glass.GlassTopAppBarDefaults
import top.yukonga.miuix.kmp.icon.MiuixIcons
import top.yukonga.miuix.kmp.icon.symbol.AddCircle
import top.yukonga.miuix.kmp.icon.symbol.ChevronBackward
import top.yukonga.miuix.kmp.icon.symbol.Close1
import top.yukonga.miuix.kmp.icon.symbol.Delete
import top.yukonga.miuix.kmp.icon.symbol.Next
import top.yukonga.miuix.kmp.icon.symbol.SelectAll
import top.yukonga.miuix.kmp.symbol.toImageVector
import top.yukonga.miuix.kmp.theme.MiuixTheme
import top.yukonga.miuix.kmp.upstream.glass.GlassNavigationBarDefaults
import kotlinx.coroutines.launch

private enum class DetailTab { SONGS, RELATED }

@Composable
fun LibraryDetailScreen(
    controller: AppController,
    state: AppUiState,
    wide: Boolean,
    routeOverride: DetailRoute? = null,
) {
    val route = routeOverride ?: state.detailRoute ?: return
    val tracks = remember(state.tracks, route, state.userPlaylists) {
        detailTracks(route, state)
    }
    val playlist = state.userPlaylists.firstOrNull { it.id == route.key }
    val orderedTracks = remember(tracks, state.sortConfig, state.playlistSortConfig, route) {
        if (route.type == DetailType.PLAYLIST) {
            val config = state.playlistSortConfig
            if (config.field == PlaylistSortField.CUSTOM) {
                if (config.descending) tracks.asReversed() else tracks
            } else {
                tracks.sortedByMusic(
                    MusicSortConfig(
                        field = when (config.field) {
                            PlaylistSortField.TITLE -> MusicSortField.TITLE
                            PlaylistSortField.DATE_ADDED -> MusicSortField.DATE_ADDED
                            PlaylistSortField.DATE_MODIFIED -> MusicSortField.DATE_MODIFIED
                            PlaylistSortField.FILE_NAME -> MusicSortField.FILE_NAME
                            PlaylistSortField.FILE_SIZE -> MusicSortField.FILE_SIZE
                            PlaylistSortField.DURATION -> MusicSortField.DURATION
                            PlaylistSortField.CUSTOM -> MusicSortField.TITLE
                        },
                        descending = config.descending,
                    ),
                )
            }
        } else {
            tracks.sortedByMusic(state.sortConfig)
        }
    }
    val customOrder = route.type == DetailType.PLAYLIST && state.playlistSortConfig.field == PlaylistSortField.CUSTOM
    var draftTracks by remember(route, tracks, state.playlistSortConfig) { mutableStateOf(orderedTracks) }
    var draggingTrackId by remember(route) { mutableStateOf<String?>(null) }
    LaunchedEffect(orderedTracks, draggingTrackId) {
        if (draggingTrackId == null) draftTracks = orderedTracks
    }
    val displayedTracks = if (customOrder) draftTracks else orderedTracks
    var trackPointerInRoot by remember(route) { mutableStateOf(Offset.Zero) }
    var trackPointerContainerOrigin by remember(route) { mutableStateOf(Offset.Zero) }
    var trackGrabOffsetY by remember(route) { mutableStateOf(0f) }
    val trackCenters = remember(route) { mutableMapOf<String, Offset>() }
    val trackOrigins = remember(route) { mutableMapOf<String, Offset>() }
    val albumSections = remember(tracks) { buildAlbumDiscSections(tracks) }
    val albumOrderedTracks = remember(albumSections) { albumSections.flatMap { it.tracks } }
    val albumHasTrackNumbers = remember(tracks) { tracks.any { (it.trackNumber ?: 0) > 0 } }
    val artists = remember(tracks) { buildArtistGroups(tracks) }
    val artistLibrary = remember(state.tracks) { buildArtistGroups(state.tracks) }
    val albums = remember(tracks) { tracks.groupBy { it.album ?: "未知专辑" }.entries.toList() }
    var tab by remember(route) { mutableStateOf(DetailTab.entries[controller.detailTab(route)]) }
    val stateKey = "detail_${route.type.name}_${route.key}_${tab.name}"
    val listState = rememberPersistentLazyListState(controller, stateKey)
    val scope = rememberCoroutineScope()
    val currentListIndex = when {
        tab != DetailTab.SONGS || state.currentTrack == null -> -1
        route.type == DetailType.ALBUM -> albumTrackListIndex(albumSections, state.currentTrack.id)
        else -> displayedTracks.indexOfFirst { it.id == state.currentTrack.id }
    }
    val initialContentScrolled = controller.scrollPosition(stateKey).let { it.index > 0 || it.offset > 0 }
    val musicList = route.type == DetailType.FOLDER || route.type == DetailType.PLAYLIST
    val selection = rememberTrackSelectionState(route)
    val selectionAllowed = tab == DetailTab.SONGS
    val selectionMode = selection.selectionMode
    val selectedTrackIds = selection.selectedIds
    LaunchedEffect(tab) { selection.clear() }
    var showRename by remember(route) { mutableStateOf(false) }
    var showDelete by remember(route) { mutableStateOf(false) }
    var showRemoveSelected by remember(route) { mutableStateOf(false) }
    var showPlaylistPicker by remember(route) { mutableStateOf(false) }
    var headerHeight by remember(route) { mutableStateOf(112.dp) }
    val pageTitle = if (selectionMode) {
        if (selectedTrackIds.isEmpty()) "选择歌曲" else "已选择 ${selectedTrackIds.size} 首"
    } else {
        playlist?.name ?: route.key
    }
    fun toggleTrackSelection(trackId: String) {
        selection.toggle(trackId)
    }

    fun selectTrackRange(trackId: String) {
        selection.selectRange(displayedTracks.map { it.id }, trackId)
    }

    fun moveDraggedTrack(targetId: String) {
        val activeId = draggingTrackId ?: return
        val from = draftTracks.indexOfFirst { it.id == activeId }
        val to = draftTracks.indexOfFirst { it.id == targetId }
        if (from >= 0 && to >= 0 && from != to) {
            draftTracks = draftTracks.toMutableList().apply { add(to, removeAt(from)) }
        }
    }

    PageFrame(
        title = pageTitle,
        subtitle = if (selectionMode) "${tracks.size} 首" else "",
        wide = wide,
        initialContentScrolled = initialContentScrolled,
        showTitleAtTop = musicList,
        showSearchAction = musicList,
        secondaryPage = true,
        secondaryTitleStart = if (musicList && !selectionMode) 128.dp else 72.dp,
        secondaryActionsEndPadding = if (musicList) 184.dp else 112.dp,
        navigationIcon = {
            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                GlassIconButton(
                    onClick = {
                        if (selectionMode) {
                            selection.clear()
                        } else {
                            controller.closeDetail()
                        }
                    },
                ) {
                    Icon(
                        imageVector = if (selectionMode) {
                            MiuixIcons.Symbol.Close1.toImageVector()
                        } else {
                            MiuixIcons.Symbol.ChevronBackward.toImageVector()
                        },
                        contentDescription = if (selectionMode) "退出多选" else "返回",
                        modifier = Modifier.size(28.dp),
                    )
                }
                if (musicList && !selectionMode) {
                    GlassIconButton(
                        onClick = {
                            val shuffled = displayedTracks.shuffled()
                            shuffled.firstOrNull()?.let { controller.play(it, shuffled) }
                        },
                    ) {
                        Icon(ShuffleIcon, "随机播放", modifier = Modifier.size(24.dp))
                    }
                }
            }
        },
        actions = {
            if (selectionMode) {
                GlassIconButton(
                    onClick = {
                        selection.toggleAll(displayedTracks.map { it.id })
                    },
                ) {
                    Icon(MiuixIcons.Symbol.SelectAll.toImageVector(), "全选", modifier = Modifier.size(26.dp))
                }
                if (route.type == DetailType.PLAYLIST) {
                    GlassIconButton(
                        onClick = { if (selectedTrackIds.isNotEmpty()) showRemoveSelected = true },
                    ) {
                        Icon(MiuixIcons.Symbol.Delete.toImageVector(), "从歌单移除", modifier = Modifier.size(26.dp))
                    }
                } else {
                    GlassIconButton(
                        onClick = { if (selectedTrackIds.isNotEmpty()) showPlaylistPicker = true },
                    ) {
                        Icon(MiuixIcons.Symbol.AddCircle.toImageVector(), "添加到歌单", modifier = Modifier.size(26.dp))
                    }
                }
            } else if (route.type == DetailType.PLAYLIST && playlist != null) {
                PlaylistSortButton(
                    config = state.playlistSortConfig,
                    onConfigChange = controller::setPlaylistSortConfig,
                )
                PlaylistDetailMenuButton(
                    onRename = { showRename = true },
                    onCustomCover = {
                        choosePlaylistCover(state.settings.musicFolder)?.let { controller.setPlaylistCover(playlist.id, it) }
                    },
                    onDelete = { showDelete = true },
                    onRestoreDefaultCover = if (playlist.customCover != null) {
                        { controller.resetPlaylistCover(playlist.id) }
                    } else null,
                    onExport = { format ->
                        choosePlaylistExport(playlist.name, format, state.settings.musicFolder)?.let {
                            controller.exportPlaylist(playlist.id, it, format)
                        }
                    },
                )
            } else if (musicList) {
                MusicSortButton(
                    config = state.sortConfig,
                    onConfigChange = controller::setSortConfig,
                )
            }
        },
        expandedContent = if (route.type == DetailType.ALBUM || route.type == DetailType.ARTIST) {
            { DetailHeader(route, tracks) }
        } else null,
    ) {
        PageScrollToTop { listState.scrollToItem(0) }
        SyncPageScrollState(
            state = listState,
            wide = wide,
            collapseHeader = route.type == DetailType.ALBUM || route.type == DetailType.ARTIST,
        )
        Box(
            Modifier.fillMaxSize()
                .onGloballyPositioned { trackPointerContainerOrigin = it.boundsInRoot().topLeft }
                .pointerInput(route) {
                awaitPointerEventScope {
                    while (true) {
                        val event = awaitPointerEvent(PointerEventPass.Initial)
                        if (draggingTrackId != null) {
                            event.changes.firstOrNull()?.let {
                                trackPointerInRoot = trackPointerContainerOrigin + it.position
                            }
                        }
                    }
                }
            },
        ) {
        val topBarState = LocalPageScrollBehavior.current?.state
        val density = LocalDensity.current
        val headerOffset = with(density) { (topBarState?.heightOffset ?: 0f).toDp() }
        val detailBackdrop = if (LocalMeloxBackdrop.current != null) {
            rememberLayerBackdrop(backgroundColor = MiuixTheme.colorScheme.surface)
        } else {
            null
        }
        LazyColumn(
            state = listState,
            modifier = Modifier.fillMaxSize().pageNestedScroll(enabled = musicList)
                .then(detailBackdrop?.let { Modifier.layerBackdrop(it) } ?: Modifier),
            contentPadding = PaddingValues(top = if (musicList) 12.dp else headerHeight + 72.dp, bottom = 160.dp).withPageTopPadding(),
        ) {
            when {
                tab == DetailTab.SONGS && route.type == DetailType.ALBUM -> {
                    albumSections.forEach { section ->
                        section.discNumber?.let { discNumber ->
                            item(key = "disc:$discNumber") {
                                AlbumDiscHeader(discNumber, section.tracks)
                            }
                        }
                        itemsIndexed(section.tracks, key = { _, track -> track.id }) { _, track ->
                            TrackContextMenuArea(controller, state, track, wide, enabled = !selectionMode) {
                                TrackRow(
                                    track = track,
                                    playing = state.currentTrack?.id == track.id,
                                    onClick = {
                                        if (selectionMode) toggleTrackSelection(track.id)
                                        else controller.play(track, albumOrderedTracks)
                                    },
                                    onMoreClick = if (selectionMode) null else {
                                        { controller.openTrackActions(track) }
                                    },
                                    artworkText = if (albumHasTrackNumbers) {
                                        track.trackNumber?.takeIf { it > 0 }?.toString() ?: "-"
                                    } else null,
                                    showAlbum = false,
                                    onLongClick = { selection.start(track.id) },
                                    selectionMode = selectionMode,
                                    selected = track.id in selectedTrackIds,
                                    onCtrlClick = { toggleTrackSelection(track.id) },
                                    onShiftClick = { selectTrackRange(track.id) },
                                )
                            }
                        }
                    }
                }
                tab == DetailTab.SONGS -> {
                    items(displayedTracks, key = { it.id }) { track ->
                        TrackContextMenuArea(controller, state, track, wide, enabled = !selectionMode) {
                        TrackRow(
                            track = track,
                            playing = state.currentTrack?.id == track.id,
                            onClick = {
                                if (selectionMode) toggleTrackSelection(track.id)
                                else controller.play(track, displayedTracks)
                            },
                            onMoreClick = if (selectionMode) null else {
                                { controller.openTrackActions(track) }
                            },
                            modifier = if (customOrder) {
                                Modifier
                                    .onGloballyPositioned { coordinates ->
                                        val bounds = coordinates.boundsInRoot()
                                        trackCenters[track.id] = bounds.center
                                        trackOrigins[track.id] = bounds.topLeft
                                    }
                                    .zIndex(if (draggingTrackId == track.id) 1f else 0f)
                                    .graphicsLayer {
                                        if (draggingTrackId == track.id) {
                                            translationY = trackPointerInRoot.y -
                                                (trackOrigins[track.id]?.y ?: trackPointerInRoot.y) - trackGrabOffsetY
                                        }
                                    }
                                    .pointerInput(track.id) {
                                        detectDragGesturesAfterLongPress(
                                            onDragStart = { start ->
                                                draggingTrackId = track.id
                                                trackPointerInRoot = (trackOrigins[track.id] ?: Offset.Zero) + start
                                                trackGrabOffsetY = start.y
                                                selection.start(track.id)
                                            },
                                            onDrag = { change, _ ->
                                                change.consume()
                                                val nearest = trackCenters.minByOrNull { (_, center) ->
                                                    (center - trackPointerInRoot).getDistance()
                                                }?.key
                                                nearest?.let(::moveDraggedTrack)
                                            },
                                            onDragEnd = {
                                                val orderedIds = draftTracks.map { it.id }
                                                controller.reorderPlaylistTracks(
                                                    requireNotNull(playlist).id,
                                                    if (state.playlistSortConfig.descending) orderedIds.asReversed() else orderedIds,
                                                )
                                                draggingTrackId = null
                                            },
                                            onDragCancel = {
                                                draftTracks = orderedTracks
                                                draggingTrackId = null
                                            },
                                        )
                                    }
                            } else Modifier,
                            onLongClick = if (selectionAllowed && !customOrder) {
                                {
                                    selection.start(track.id)
                                }
                            } else null,
                            selectionMode = selectionMode,
                            selected = track.id in selectedTrackIds,
                            onCtrlClick = if (selectionAllowed) {
                                { toggleTrackSelection(track.id) }
                            } else null,
                            onShiftClick = if (selectionAllowed) {
                                { selectTrackRange(track.id) }
                            } else null,
                        )
                        }
                    }
                }
                route.type == DetailType.ALBUM -> {
                    items(artists, key = { it.key }) { artist ->
                        DetailArtistRow(
                            name = artist.name,
                            tracks = artistLibrary.firstOrNull { it.key == artist.key }?.tracks.orEmpty().ifEmpty { artist.tracks },
                            onClick = { controller.openDetail(DetailType.ARTIST, artist.name) },
                        )
                    }
                }
                else -> {
                    item(key = "albums") {
                        DetailAlbumGrid(
                            albums = albums,
                            wide = wide,
                            onOpen = { controller.openDetail(DetailType.ALBUM, it) },
                        )
                    }
                }
            }
        }
        if (currentListIndex >= 0) {
            top.yukonga.miuix.kmp.upstream.glass.GlassIconButton(
                onClick = { scope.launch { listState.animateScrollToItem(currentListIndex) } },
                modifier = Modifier.align(Alignment.BottomEnd)
                    .padding(end = 16.dp, bottom = if (wide) 88.dp else 144.dp),
                backdrop = detailBackdrop,
                inheritTopBarMaterial = false,
                material = GlassNavigationBarDefaults.material(),
                stroke = GlassNavigationBarDefaults.stroke(),
                fill = MiuixTheme.colorScheme.surfaceContainer,
                size = ButtonDefaults.MinHeight,
                shadow = null,
            ) {
                Icon(
                    imageVector = LocateIcon,
                    contentDescription = "滚动到正在播放的歌曲",
                    modifier = Modifier.size(24.dp),
                    tint = MiuixTheme.colorScheme.onSurface,
                )
            }
        }
        if (route.type == DetailType.ALBUM || route.type == DetailType.ARTIST) {
            Box(
                modifier = Modifier.align(Alignment.TopCenter)
                    .padding(top = LocalPageTopPadding.current)
                    .graphicsLayer {
                        val fraction = topBarState?.collapsedFraction?.coerceIn(0f, 1f) ?: 0f
                        translationY = topBarState?.heightOffset ?: 0f
                        alpha = 1f - fraction
                        val radius = GlassTopAppBarDefaults.TitleBlurRadius.toPx() * fraction
                        renderEffect = if (radius > 0.1f && fraction < 1f) {
                            BlurEffect(radius, radius, TileMode.Decal)
                        } else null
                    },
            ) {
                Box(Modifier.onSizeChanged { size ->
                    headerHeight = with(density) { size.height.toDp() }
                    if (topBarState != null) {
                        val limit = -size.height.toFloat()
                        if (topBarState.heightOffsetLimit != limit) {
                            val fraction = topBarState.collapsedFraction.coerceIn(0f, 1f)
                            topBarState.heightOffsetLimit = limit
                            topBarState.heightOffset = limit * fraction
                        }
                    }
                }) {
                    DetailHeader(route, tracks)
                }
            }
            val collapsedFraction = topBarState?.collapsedFraction?.coerceIn(0f, 1f) ?: 0f
            val pinnedTabsTop = WindowCaptionHeight +
                top.yukonga.miuix.kmp.basic.TopAppBarDefaults.CollapsedHeight + 6.dp
            val followingTabsTop = LocalPageTopPadding.current + headerHeight + headerOffset + 12.dp
            val expandedRemainder = LocalPageTopPadding.current + 12.dp - pinnedTabsTop
            DetailTabs(
                route = route,
                selected = tab,
                backdrop = detailBackdrop,
                onSelect = {
                    tab = it
                    controller.setDetailTab(route, it.ordinal)
                },
                modifier = Modifier.align(Alignment.TopCenter)
                    .padding(
                        top = (followingTabsTop - expandedRemainder * collapsedFraction)
                            .coerceAtLeast(pinnedTabsTop),
                    ),
            )
        }
        }
    }
    if (playlist != null) {
        PlaylistNameDialog(
            show = showRename,
            title = "重命名",
            initialName = playlist.name,
            confirmText = "确定",
            backdrop = LocalMeloxBackdrop.current,
            onDismiss = { showRename = false },
            onConfirm = { name ->
                controller.renamePlaylist(playlist.id, name)
                showRename = false
            },
        )
        MeloxDialog(
            show = showDelete,
            backdrop = LocalMeloxBackdrop.current,
            title = "删除歌单",
            summary = "确定删除“${playlist.name}”吗？",
            onDismissRequest = { showDelete = false },
        ) {
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                Button(onClick = { showDelete = false }, modifier = Modifier.weight(1f)) {
                    Text("取消")
                }
                Button(
                    onClick = {
                        controller.deletePlaylist(playlist.id)
                        showDelete = false
                    },
                    colors = ButtonDefaults.buttonColorsPrimary(),
                    modifier = Modifier.weight(1f),
                ) {
                    Text("删除")
                }
            }
        }
        MeloxDialog(
            show = showRemoveSelected,
            backdrop = LocalMeloxBackdrop.current,
            title = "从歌单移除",
            summary = "确定从歌单移除 ${selectedTrackIds.size} 首歌曲吗？",
            onDismissRequest = { showRemoveSelected = false },
        ) {
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                Button(onClick = { showRemoveSelected = false }, modifier = Modifier.weight(1f)) {
                    Text("取消")
                }
                Button(
                    onClick = {
                        controller.removeTracksFromPlaylist(playlist.id, selectedTrackIds)
                        selection.clear()
                        showRemoveSelected = false
                    },
                    colors = ButtonDefaults.buttonColorsPrimary(),
                    modifier = Modifier.weight(1f),
                ) {
                    Text("移除")
                }
            }
        }
    }
    SelectionPlaylistPicker(
        show = showPlaylistPicker,
        playlists = state.userPlaylists,
        onDismiss = { showPlaylistPicker = false },
        onSelect = { playlistId ->
            controller.addTracksToPlaylist(playlistId, displayedTracks.filter { it.id in selectedTrackIds })
            selection.clear()
            showPlaylistPicker = false
        },
        onCreate = { name ->
            controller.createPlaylist(name, displayedTracks.filter { it.id in selectedTrackIds })
            selection.clear()
            showPlaylistPicker = false
        },
    )
}

@Composable
private fun AlbumDiscHeader(discNumber: Int, tracks: List<Track>) {
    Row(
        modifier = Modifier.fillMaxWidth().padding(start = 28.dp, top = 6.dp, end = 28.dp, bottom = 8.dp),
        horizontalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        Text(
            text = "DISC $discNumber",
            style = MiuixTheme.textStyles.footnote1,
            fontWeight = FontWeight.Medium,
        )
        Text(
            text = "( ${tracks.size} / ${formatDuration(tracks.sumOf { it.durationMs })} )",
            style = MiuixTheme.textStyles.footnote1,
            color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
        )
    }
}

@Composable
private fun DetailHeader(route: DetailRoute, tracks: List<Track>) {
    val cover = tracks.firstOrNull()
    val albums = tracks.map { it.album ?: "未知专辑" }.distinct()
    Row(
        modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp),
        horizontalArrangement = Arrangement.spacedBy(16.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        TrackArtwork(
            track = cover,
            modifier = Modifier.size(96.dp),
            shape = if (route.type == DetailType.ARTIST) CircleShape else RoundedCornerShape(18.dp),
            resolution = ArtworkResolution.LARGE,
        )
        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(
                text = route.key,
                style = MiuixTheme.textStyles.title2,
                fontWeight = FontWeight.Medium,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
            if (route.type == DetailType.ALBUM) {
                Text(
                    text = displayArtistName(cover?.albumArtist ?: cover?.artist),
                    style = MiuixTheme.textStyles.body1,
                    color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                )
            }
            Text("${tracks.size} 首歌曲", style = MiuixTheme.textStyles.body2, color = MiuixTheme.colorScheme.onSurfaceVariantSummary)
            if (route.type == DetailType.ALBUM) {
                Text(
                    text = formatDuration(tracks.sumOf { it.durationMs }),
                    style = MiuixTheme.textStyles.body2,
                    color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                )
            } else {
                Text(
                    text = "${albums.size} 张专辑",
                    style = MiuixTheme.textStyles.body2,
                    color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                )
            }
        }
    }
}

@Composable
private fun DetailTabs(
    route: DetailRoute,
    selected: DetailTab,
    onSelect: (DetailTab) -> Unit,
    modifier: Modifier = Modifier,
    backdrop: top.yukonga.miuix.kmp.blur.Backdrop? = null,
) {
    val effectsEnabled = LocalMeloxBackdrop.current != null
    val resolvedBackdrop = backdrop ?: LocalMeloxBackdrop.current ?: rememberLayerBackdrop()
    val scrolled = LocalPageContentScrolled.current?.value ?: false
    val surfaceAlpha = LocalPageScrollBehavior.current?.state?.collapsedFraction?.coerceIn(0f, 1f)
        ?: if (scrolled) 1f else 0f
    val relatedTitle = if (route.type == DetailType.ALBUM) "参与艺术家" else "专辑"
    val tabs = listOf("歌曲", relatedTitle)
    val selectedIndex = if (selected == DetailTab.SONGS) 0 else 1
    val rowModifier = modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 6.dp)
    GlassSegmentedTabRow(
        tabs = tabs,
        selectedIndex = selectedIndex,
        onSelect = { onSelect(DetailTab.entries[it]) },
        backdrop = resolvedBackdrop,
        modifier = rowModifier,
        surfaceAlpha = if (effectsEnabled) surfaceAlpha else 0f,
    )
}

@Composable
private fun DetailArtistRow(
    name: String,
    tracks: List<Track>,
    onClick: () -> Unit,
) {
    Row(
        modifier = Modifier.fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(start = 16.dp, top = 8.dp, end = 28.dp, bottom = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        TrackArtwork(track = tracks.first(), modifier = Modifier.size(48.dp), shape = CircleShape)
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(
                text = name,
                style = MiuixTheme.textStyles.headline2,
                fontWeight = FontWeight.Normal,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = "${tracks.map { it.album ?: "未知专辑" }.distinct().size} 张专辑 - ${tracks.size} 首",
                style = MiuixTheme.textStyles.footnote1,
                color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        Icon(
            imageVector = MiuixIcons.Symbol.Next.toImageVector(),
            contentDescription = null,
            tint = MiuixTheme.colorScheme.onSurfaceVariantActions,
        )
    }
}

@Composable
private fun DetailAlbumGrid(
    albums: List<Map.Entry<String, List<Track>>>,
    wide: Boolean,
    onOpen: (String) -> Unit,
) {
    val columns = if (wide) 4 else 2
    Column(
        modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        albums.chunked(columns).forEach { row ->
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                row.forEach { album ->
                    AlbumCard(
                        name = album.key,
                        cover = album.value.first(),
                        trackCount = album.value.size,
                        onClick = { onOpen(album.key) },
                        modifier = Modifier.weight(1f),
                    )
                }
                repeat(columns - row.size) {
                    Spacer(Modifier.weight(1f))
                }
            }
        }
    }
}

private fun albumTrackListIndex(sections: List<AlbumDiscSection>, trackId: String): Int {
    var index = 0
    sections.forEach { section ->
        if (section.discNumber != null) index++
        val trackIndex = section.tracks.indexOfFirst { it.id == trackId }
        if (trackIndex >= 0) return index + trackIndex
        index += section.tracks.size
    }
    return -1
}

private fun detailTracks(route: DetailRoute, state: AppUiState): List<Track> = when (route.type) {
    DetailType.ALBUM -> state.tracks.filter { (it.album ?: "未知专辑") == route.key }
    DetailType.ARTIST -> state.tracks.filter { it.hasArtist(route.key) }
    DetailType.FOLDER -> state.tracks.filter { (it.path.parent?.fileName?.toString() ?: "音乐目录") == route.key }
    DetailType.PLAYLIST -> state.userPlaylists.firstOrNull { it.id == route.key }?.tracks.orEmpty()
}
