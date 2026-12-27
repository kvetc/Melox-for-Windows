package com.melox.player.ui

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.remember
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.SideEffect
import androidx.compose.ui.Alignment
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.melox.player.AppController
import com.melox.player.AppUiState
import com.melox.player.DetailRoute
import com.melox.player.LibraryShortcut
import com.melox.player.MainTab
import com.melox.player.model.Track
import com.melox.player.model.sortedByMusic
import com.melox.player.playback.PlaybackStatus
import com.melox.player.settings.ThemeMode
import kotlinx.coroutines.launch
import top.yukonga.miuix.kmp.anim.folmeSpring
import top.yukonga.miuix.kmp.basic.MiuixScrollBehavior
import top.yukonga.miuix.kmp.basic.Scaffold
import top.yukonga.miuix.kmp.basic.Button
import top.yukonga.miuix.kmp.basic.ButtonDefaults
import top.yukonga.miuix.kmp.basic.Card
import top.yukonga.miuix.kmp.basic.HorizontalDivider
import top.yukonga.miuix.kmp.basic.Icon
import top.yukonga.miuix.kmp.basic.InfiniteProgressIndicator
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.blur.LayerBackdrop
import top.yukonga.miuix.kmp.blur.layerBackdrop
import top.yukonga.miuix.kmp.blur.rememberLayerBackdrop
import top.yukonga.miuix.kmp.glass.GlassTopAppBar
import top.yukonga.miuix.kmp.glass.GlassTopAppBarDefaults
import top.yukonga.miuix.kmp.icon.MiuixIcons
import top.yukonga.miuix.kmp.icon.symbol.AccountsSync
import top.yukonga.miuix.kmp.icon.symbol.Add
import top.yukonga.miuix.kmp.icon.symbol.AddCircle
import top.yukonga.miuix.kmp.icon.symbol.Close1
import top.yukonga.miuix.kmp.icon.symbol.Album2
import top.yukonga.miuix.kmp.icon.symbol.AppSettings
import top.yukonga.miuix.kmp.icon.symbol.FolderFill
import top.yukonga.miuix.kmp.icon.symbol.HomeScreen
import top.yukonga.miuix.kmp.icon.symbol.Music1
import top.yukonga.miuix.kmp.icon.symbol.Search
import top.yukonga.miuix.kmp.icon.symbol.SelectAll
import top.yukonga.miuix.kmp.symbol.toImageVector
import top.yukonga.miuix.kmp.preference.SwitchPreference
import top.yukonga.miuix.kmp.theme.MiuixTheme
import top.yukonga.miuix.kmp.upstream.glass.GlassNavigationBarDefaults
import top.yukonga.miuix.kmp.upstream.glass.rememberGlassSearchBarAlpha

private data class RootPageDestination(
    val tab: MainTab,
    val shortcut: LibraryShortcut?,
    val detail: DetailRoute?,
    val depth: Int,
    val key: String,
)

@Composable
fun PageHost(
    controller: AppController,
    state: AppUiState,
    wide: Boolean,
    onChooseFolder: () -> Unit,
    backdrop: LayerBackdrop? = null,
    modifier: Modifier = Modifier,
) {
    CompositionLocalProvider(
        LocalMeloxBackdrop provides backdrop,
        LocalAppController provides controller,
    ) {
        Box(
            modifier.fillMaxSize().then(
                backdrop?.let { Modifier.layerBackdrop(it) } ?: Modifier,
            ),
        ) {
            val searchAlpha = rememberGlassSearchBarAlpha(state.searchActive)
            Box(Modifier.fillMaxSize().graphicsLayer { alpha = searchAlpha.value }) {
                run {
                    val shortcut = state.selectedShortcut
                    val destination = RootPageDestination(
                        tab = state.selectedTab,
                        shortcut = shortcut,
                        detail = state.detailRoute,
                        depth = when {
                            state.detailRoute != null -> state.detailBackStack.size + 1 + if (shortcut != null) 1 else 0
                            shortcut != null -> 1
                            else -> 0
                        },
                        key = when {
                            state.detailRoute != null -> "detail:${state.detailBackStack.size + 1 + if (shortcut != null) 1 else 0}"
                            shortcut != null -> "shortcut:${shortcut.name}"
                            else -> "tab:${state.selectedTab.name}"
                        },
                    )
                    MiuixSecondaryPageTransition(
                        targetState = destination,
                        contentState = state,
                        depth = RootPageDestination::depth,
                        animate = { initial, target ->
                            shouldAnimateSecondaryPage(
                                initialDepth = initial.depth,
                                targetDepth = target.depth,
                                primaryPageChanged = initial.tab != target.tab,
                                wideShortcutChanged = wide && initial.shortcut != target.shortcut,
                            )
                        },
                        contentKey = RootPageDestination::key,
                    ) { page, pageState ->
                        if (page.detail != null) {
                            LibraryDetailScreen(controller, pageState, wide, page.detail)
                        } else if (page.shortcut != null) {
                            if (page.shortcut == LibraryShortcut.PLAYLISTS) {
                                PlaylistLibraryScreen(controller, pageState, wide)
                            } else {
                                LibraryShortcutScreen(controller, pageState, wide, page.shortcut)
                            }
                        } else when (page.tab) {
                            MainTab.HOME -> OriginalHomeScreen(controller, pageState, wide)
                            MainTab.SONGS -> SongsScreen(controller, pageState, wide)
                            MainTab.LIBRARY -> LibraryScreen(controller, pageState, wide)
                            MainTab.SETTINGS -> SettingsRootScreen(controller, pageState, wide)
                        }
                    }
                }
            }
            SearchScreen(controller = controller, state = state, wide = wide)
        }
    }
}

@Composable
fun PageFrame(
    title: String,
    wide: Boolean,
    subtitle: String = "",
    initialContentScrolled: Boolean = false,
    applySafeInset: Boolean = true,
    showScrollbar: Boolean = true,
    contentNestedScroll: Boolean = false,
    showTitleAtTop: Boolean = true,
    showSearchAction: Boolean = true,
    secondaryPage: Boolean = false,
    secondaryTitleStart: androidx.compose.ui.unit.Dp = 112.dp,
    secondaryActionsEndPadding: androidx.compose.ui.unit.Dp = 112.dp,
    navigationIcon: @Composable () -> Unit = {},
    actions: @Composable RowScope.() -> Unit = {},
    bottomContent: @Composable () -> Unit = {},
    expandedContent: (@Composable () -> Unit)? = null,
    content: @Composable () -> Unit,
) {
    val scrollBehavior = MiuixScrollBehavior()
    val appController = LocalAppController.current
    val startAlignedTitle = secondaryPage && LocalStartAlignedDetailTitle.current
    val hideCenteredTitle = wide && LocalStartAlignedDetailTitle.current
    val scrollToTop = remember { mutableStateOf<(() -> Unit)?>(null) }
    val contentScrolled = remember { mutableStateOf(initialContentScrolled) }
    val scrollableState = remember { mutableStateOf<Any?>(null) }
    val pageTopPadding = remember { mutableStateOf(0.dp) }
    CompositionLocalProvider(
        LocalPageScrollBehavior provides scrollBehavior,
        LocalPageScrollToTop provides scrollToTop,
        LocalPageContentScrolled provides contentScrolled,
        LocalPageScrollableState provides scrollableState,
        LocalPageNestedScrollEnabled provides (wide || contentNestedScroll),
    ) {
        Box(Modifier.fillMaxSize()) {
        Scaffold(
        containerColor = MiuixTheme.colorScheme.surface,
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        topBar = {
            val bottomContentHeight = remember { mutableIntStateOf(0) }
            val topBarHeight = remember { mutableIntStateOf(0) }
            val detailTitleAlpha = animateFloatAsState(
                targetValue = when {
                    expandedContent == null -> 1f
                    scrollBehavior.state.collapsedFraction >= 0.999f -> 1f
                    else -> 0f
                },
                animationSpec = folmeSpring(damping = 1f, response = 0.3f),
                label = "detailTitleAlpha",
            ).value
            Box(modifier = Modifier.onSizeChanged { topBarHeight.intValue = it.height }) {
            GlassTopAppBar(
                title = if (startAlignedTitle) "" else if (showTitleAtTop || contentScrolled.value) title else "",
                isContentScrolled = contentScrolled.value,
                subtitle = subtitle,
                navigationIcon = navigationIcon,
                contentModifier = Modifier.padding(start = LocalWideSafeInset.current, top = WindowCaptionHeight),
                expandable = !wide && expandedContent == null,
                backdrop = LocalMeloxBackdrop.current,
                progressiveBlur = true,
                scrollBehavior = scrollBehavior,
                defaultWindowInsetsPadding = false,
                titleAlpha = { if (hideCenteredTitle) 0f else detailTitleAlpha },
                bottomContent = {
                    Box(Modifier.onSizeChanged { bottomContentHeight.intValue = it.height }) {
                        bottomContent()
                    }
                },
                actions = {
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        if (wide && showSearchAction && appController != null) {
                            top.yukonga.miuix.kmp.glass.GlassIconButton(
                                onClick = appController::openSearch,
                                size = GlassTopAppBarDefaults.ButtonSize,
                            ) {
                                Icon(MiuixIcons.Symbol.Search.toImageVector(), "搜索", modifier = Modifier.size(28.dp))
                            }
                        }
                        actions()
                    }
                },
            )
            if (startAlignedTitle) {
                Row(
                    modifier = Modifier.align(Alignment.TopStart)
                        .padding(start = LocalWideSafeInset.current + secondaryTitleStart, top = WindowCaptionHeight)
                        .height(top.yukonga.miuix.kmp.basic.TopAppBarDefaults.CollapsedHeight)
                        .padding(end = 112.dp)
                        .graphicsLayer { alpha = detailTitleAlpha },
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = title,
                        style = MiuixTheme.textStyles.title4,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
            val lastTapTime = remember { mutableStateOf(0L) }
            val lastTapPosition = remember { mutableStateOf(Offset.Zero) }
            Box(
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .fillMaxWidth()
                    .height(
                        if (expandedContent != null) {
                            WindowCaptionHeight + top.yukonga.miuix.kmp.basic.TopAppBarDefaults.CollapsedHeight
                        } else {
                            with(LocalDensity.current) {
                                (topBarHeight.intValue - bottomContentHeight.intValue).toDp().coerceAtLeast(0.dp)
                            }
                        },
                    )
                    .padding(
                        start = LocalWideSafeInset.current + if (wide) 112.dp else 56.dp,
                        end = if (wide) secondaryActionsEndPadding else 56.dp,
                    )
                    .pointerInput(scrollToTop.value) {
                        detectTapGestures(
                            onTap = { offset ->
                                val now = System.currentTimeMillis()
                                if (now - lastTapTime.value <= 300 && (offset - lastTapPosition.value).getDistance() <= 48f) {
                                    scrollToTop.value?.invoke()
                                }
                                lastTapTime.value = now
                                lastTapPosition.value = offset
                            },
                        )
                    },
            )
            }
        },
    ) { padding ->
        SideEffect { pageTopPadding.value = padding.calculateTopPadding() }
        CompositionLocalProvider(
            LocalPageTopPadding provides padding.calculateTopPadding(),
        ) {
            Box(
                Modifier.fillMaxSize().then(
                    LocalMeloxBackdrop.current?.let { Modifier.layerBackdrop(it) } ?: Modifier,
                ).padding(
                    start = if (applySafeInset) LocalWideSafeInset.current else 0.dp,
                    end = if (wide && applySafeInset) 1.dp else 0.dp,
                ),
            ) {
                content()
            }
        }
    }
        if (showScrollbar) {
            MiuixPageScrollbar(
                state = scrollableState.value,
                topPadding = pageTopPadding.value,
                modifier = Modifier.align(Alignment.CenterEnd),
            )
        }
        }
    }
}

@Composable
private fun HomeScreen(
    controller: AppController,
    state: AppUiState,
    wide: Boolean,
    onChooseFolder: () -> Unit,
) {
    val recent = remember(state.tracks) { state.tracks.sortedByDescending { it.modifiedMs }.take(8) }
    PageFrame(title = "Melox", wide = wide) {
        LazyColumn(
            modifier = Modifier.fillMaxSize().pageNestedScroll(),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 4.dp, bottom = 24.dp).withPageTopPadding(),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            item(key = "welcome") {
                Card(modifier = Modifier.fillMaxWidth(), cornerRadius = 24.dp) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Box(
                            Modifier.size(64.dp).clip(RoundedCornerShape(20.dp))
                                .background(MiuixTheme.colorScheme.primary.copy(alpha = 0.12f)),
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(
                                MiuixIcons.Symbol.Music1.toImageVector(),
                                null,
                                modifier = Modifier.size(36.dp),
                                tint = MiuixTheme.colorScheme.primary,
                            )
                        }
                        Spacer(Modifier.width(16.dp))
                        Column(Modifier.weight(1f)) {
                            Text("本地音乐，自在聆听", style = MiuixTheme.textStyles.title2, fontWeight = FontWeight.SemiBold)
                            Spacer(Modifier.height(4.dp))
                            Text(
                                "${state.tracks.size} 首歌曲 · ${state.tracks.map { it.album }.distinct().size} 张专辑",
                                style = MiuixTheme.textStyles.body2,
                                color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                            )
                        }
                    }
                    Spacer(Modifier.height(18.dp))
                    Button(
                        onClick = if (state.tracks.isEmpty()) onChooseFolder else { { controller.play(state.tracks.first()) } },
                        enabled = !state.isScanning,
                        colors = ButtonDefaults.buttonColorsPrimary(),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Text(if (state.tracks.isEmpty()) "选择音乐目录" else "开始播放")
                    }
                }
            }
            item(key = "recent_title") {
                SectionTitle("最近添加", "${recent.size} 首")
            }
            if (state.isScanning && state.tracks.isEmpty()) {
                item(key = "loading") { LoadingCard() }
            } else if (recent.isEmpty()) {
                item(key = "empty") { EmptyLibraryCard(onChooseFolder) }
            } else {
                items(recent, key = { it.id }) { track ->
                    TrackRow(
                        track = track,
                        playing = state.currentTrack?.id == track.id,
                        onClick = { controller.play(track, state.tracks) },
                    )
                }
            }
        }
    }
}

@Composable
private fun SongsScreen(controller: AppController, state: AppUiState, wide: Boolean) {
    val visibleTracks = remember(state.tracks, state.searchQuery, state.sortConfig) {
        filterTracks(state.tracks, state.searchQuery).sortedByMusic(state.sortConfig)
    }
    val listState = rememberPersistentLazyListState(controller, "songs")
    val scope = rememberCoroutineScope()
    val currentIndex = visibleTracks.indexOfFirst { it.id == state.currentTrack?.id }
    val selection = rememberTrackSelectionState("songs")
    var showPlaylistPicker by remember { mutableStateOf(false) }
    PageFrame(
        title = if (selection.selectionMode) {
            if (selection.selectedIds.isEmpty()) "选择歌曲" else "已选择 ${selection.selectedIds.size} 首"
        } else "歌曲",
        subtitle = "${visibleTracks.size} 首",
        wide = wide,
        initialContentScrolled = controller.scrollPosition("songs").let { it.index > 0 || it.offset > 0 },
        navigationIcon = {
            top.yukonga.miuix.kmp.glass.GlassIconButton(
                onClick = { if (selection.selectionMode) selection.clear() else controller.shufflePlay() },
            ) {
                Icon(
                    imageVector = if (selection.selectionMode) {
                        MiuixIcons.Symbol.Close1.toImageVector()
                    } else ShuffleIcon,
                    contentDescription = if (selection.selectionMode) "退出多选" else "随机播放",
                    modifier = Modifier.size(24.dp),
                )
            }
        },
        actions = {
            if (selection.selectionMode) {
                top.yukonga.miuix.kmp.glass.GlassIconButton(
                    onClick = { selection.toggleAll(visibleTracks.map { it.id }) },
                ) {
                    Icon(MiuixIcons.Symbol.SelectAll.toImageVector(), "全选", modifier = Modifier.size(26.dp))
                }
                top.yukonga.miuix.kmp.glass.GlassIconButton(
                    onClick = { if (selection.selectedIds.isNotEmpty()) showPlaylistPicker = true },
                ) {
                    Icon(MiuixIcons.Symbol.AddCircle.toImageVector(), "添加到歌单", modifier = Modifier.size(26.dp))
                }
            } else {
                MusicSortButton(
                    config = state.sortConfig,
                    onConfigChange = controller::setSortConfig,
                )
            }
        },
    ) {
        PageScrollToTop { listState.scrollToItem(0) }
        SyncPageScrollState(listState, wide)
        val locationBackdrop = rememberLayerBackdrop(backgroundColor = MiuixTheme.colorScheme.surface)
        Box(Modifier.fillMaxSize()) {
            LazyColumn(
                state = listState,
                modifier = Modifier.fillMaxSize().pageNestedScroll().layerBackdrop(locationBackdrop),
                contentPadding = PaddingValues(start = 0.dp, end = 0.dp, top = 12.dp, bottom = 160.dp).withPageTopPadding(),
            ) {
                if (visibleTracks.isEmpty() && !state.isScanning) {
                    item(key = "empty") { InlineEmpty("当前目录没有音乐") }
                }
                items(visibleTracks, key = { it.id }) { track ->
                    TrackContextMenuArea(
                        controller = controller,
                        state = state,
                        track = track,
                        wide = wide,
                        enabled = !selection.selectionMode,
                    ) {
                        TrackRow(
                            track = track,
                            playing = state.currentTrack?.id == track.id && state.playback.status != PlaybackStatus.IDLE,
                            onClick = {
                                if (selection.selectionMode) selection.toggle(track.id)
                                else controller.play(track, visibleTracks)
                            },
                            onMoreClick = if (selection.selectionMode) null else {
                                { controller.openTrackActions(track) }
                            },
                            onLongClick = { selection.start(track.id) },
                            selectionMode = selection.selectionMode,
                            selected = track.id in selection.selectedIds,
                            onCtrlClick = { selection.toggle(track.id) },
                            onShiftClick = { selection.selectRange(visibleTracks.map { it.id }, track.id) },
                        )
                    }
                }
                if (state.isScanning) {
                    item(key = "scanning") { InlineEmpty("正在扫描音乐…") }
                }
            }
            if (currentIndex >= 0) {
                top.yukonga.miuix.kmp.upstream.glass.GlassIconButton(
                    onClick = {
                        scope.launch { listState.animateScrollToItem(currentIndex) }
                    },
                    modifier = Modifier.align(Alignment.BottomEnd)
                        .padding(end = 16.dp, bottom = if (wide) 88.dp else 144.dp),
                    backdrop = locationBackdrop,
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
        }
    }
    SelectionPlaylistPicker(
        show = showPlaylistPicker,
        playlists = state.userPlaylists,
        onDismiss = { showPlaylistPicker = false },
        onSelect = { playlistId ->
            controller.addTracksToPlaylist(playlistId, visibleTracks.filter { it.id in selection.selectedIds })
            selection.clear()
            showPlaylistPicker = false
        },
        onCreate = { name ->
            controller.createPlaylist(name, visibleTracks.filter { it.id in selection.selectedIds })
            selection.clear()
            showPlaylistPicker = false
        },
    )
}

@Composable
private fun LibraryScreen(controller: AppController, state: AppUiState, wide: Boolean) {
    LibraryOverviewScreen(controller, state, wide)
}

@Composable
private fun LibraryShortcutScreen(
    controller: AppController,
    state: AppUiState,
    wide: Boolean,
    shortcut: LibraryShortcut,
) {
    LibraryOverviewScreen(
        controller = controller,
        state = state,
        wide = wide,
        initialSection = shortcut.toLibrarySection(),
    )
}

@Composable
private fun SectionTitle(title: String, trailing: String? = null) {
    Row(Modifier.fillMaxWidth().padding(horizontal = 4.dp), verticalAlignment = Alignment.CenterVertically) {
        Text(title, style = MiuixTheme.textStyles.title2, fontWeight = FontWeight.SemiBold)
        Spacer(Modifier.weight(1f))
        if (trailing != null) Text(trailing, style = MiuixTheme.textStyles.footnote1, color = MiuixTheme.colorScheme.onSurfaceVariantSummary)
    }
}

@Composable
private fun LoadingCard() {
    Card(Modifier.fillMaxWidth().height(150.dp)) {
        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            InfiniteProgressIndicator(color = MiuixTheme.colorScheme.primary)
        }
    }
}

@Composable
private fun EmptyLibraryCard(onChooseFolder: () -> Unit) {
    Card(Modifier.fillMaxWidth()) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Icon(
                MiuixIcons.Symbol.FolderFill.toImageVector(),
                null,
                modifier = Modifier.size(42.dp),
                tint = MiuixTheme.colorScheme.primary,
            )
            Spacer(Modifier.height(12.dp))
            Text("还没有本地音乐", style = MiuixTheme.textStyles.title2)
            Spacer(Modifier.height(6.dp))
            Text(
                "选择一个包含音频文件的目录，Melox 会扫描其中的歌曲。",
                style = MiuixTheme.textStyles.body2,
                color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
            )
            Spacer(Modifier.height(16.dp))
            Button(onClick = onChooseFolder, colors = ButtonDefaults.buttonColorsPrimary()) {
                Icon(MiuixIcons.Symbol.Add.toImageVector(), null)
                Spacer(Modifier.width(6.dp))
                Text("选择音乐目录")
            }
        }
    }
}

@Composable
private fun InlineEmpty(text: String) {
    Box(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 32.dp), contentAlignment = Alignment.Center) {
        Text(text, style = MiuixTheme.textStyles.body2, color = MiuixTheme.colorScheme.onSurfaceVariantSummary)
    }
}

private fun filterTracks(tracks: List<Track>, query: String): List<Track> {
    val normalized = query.trim().lowercase()
    if (normalized.isEmpty()) return tracks
    return tracks.filter { track ->
        listOfNotNull(track.title, track.artist, track.album, track.path.toString(), track.path.parent?.fileName?.toString())
            .any { normalized in it.lowercase() }
    }
}

internal fun openLibraryQuery(controller: AppController, query: String) {
    controller.selectTab(MainTab.SONGS)
    controller.setSearchQuery(if (query == "未知专辑" || query == "未知艺术家") "" else query)
}
