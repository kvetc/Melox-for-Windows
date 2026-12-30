package com.melox.player.ui

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.wrapContentWidth
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.unit.dp
import com.melox.player.AppController
import com.melox.player.AppUiState
import com.melox.player.LibraryShortcut
import com.melox.player.MainTab
import com.melox.player.SettingsPage
import top.yukonga.miuix.kmp.basic.Icon
import top.yukonga.miuix.kmp.basic.Scaffold
import top.yukonga.miuix.kmp.basic.SnackbarHostState
import top.yukonga.miuix.kmp.basic.Surface
import top.yukonga.miuix.kmp.basic.TopAppBarDefaults
import top.yukonga.miuix.kmp.blur.LayerBackdrop
import top.yukonga.miuix.kmp.icon.MiuixIcons
import top.yukonga.miuix.kmp.icon.symbol.AccountsSync
import top.yukonga.miuix.kmp.icon.symbol.Album1
import top.yukonga.miuix.kmp.icon.symbol.Album2
import top.yukonga.miuix.kmp.icon.symbol.AppSettings
import top.yukonga.miuix.kmp.icon.symbol.FolderFill
import top.yukonga.miuix.kmp.icon.symbol.HomeScreen
import top.yukonga.miuix.kmp.icon.symbol.Item
import top.yukonga.miuix.kmp.icon.symbol.Music1
import top.yukonga.miuix.kmp.icon.symbol.Search
import top.yukonga.miuix.kmp.symbol.toImageVector
import top.yukonga.miuix.kmp.material.GlassShadows
import top.yukonga.miuix.kmp.theme.MiuixTheme
import top.yukonga.miuix.kmp.upstream.glass.GlassIconButton
import top.yukonga.miuix.kmp.upstream.glass.GlassNavigationBar
import top.yukonga.miuix.kmp.upstream.glass.GlassNavigationBarDefaults
import top.yukonga.miuix.kmp.upstream.glass.GlassNavigationItem
import top.yukonga.miuix.kmp.upstream.glass.GlassNavigationRail
import top.yukonga.miuix.kmp.upstream.glass.GlassNavigationRailDefaults
import top.yukonga.miuix.kmp.upstream.glass.rememberGlassNavigationRailState
import top.yukonga.miuix.kmp.upstream.glass.rememberGlassSearchBarAlpha

internal val LocalWindowRenderActive = staticCompositionLocalOf { true }

@Composable
fun MeloxApp(
    controller: AppController,
    state: AppUiState,
    backdrop: LayerBackdrop,
    snackbarHostState: SnackbarHostState,
    playerBackdrop: LayerBackdrop?,
    onPlayerExitFinished: () -> Unit,
    renderActive: Boolean,
    onChooseFolder: () -> Unit,
) {
    val primaryItems = MainTab.entries.map { tab ->
        val icon = when (tab) {
            MainTab.HOME -> MiuixIcons.Symbol.HomeScreen.toImageVector()
            MainTab.SONGS -> MiuixIcons.Symbol.Music1.toImageVector()
            MainTab.LIBRARY -> MiuixIcons.Symbol.Album1.toImageVector()
            MainTab.SETTINGS -> MiuixIcons.Symbol.AppSettings.toImageVector()
        }
        GlassNavigationItem(icon = icon, label = tab.title)
    }
    val secondaryItems = LibraryShortcut.entries.map { shortcut ->
        val icon = when (shortcut) {
            LibraryShortcut.PLAYLISTS -> MiuixIcons.Symbol.Item.toImageVector()
            LibraryShortcut.ALBUMS -> MiuixIcons.Symbol.Album2.toImageVector()
            LibraryShortcut.ARTISTS -> MiuixIcons.Symbol.AccountsSync.toImageVector()
            LibraryShortcut.FOLDERS -> MiuixIcons.Symbol.FolderFill.toImageVector()
        }
        GlassNavigationItem(icon = icon, label = shortcut.title)
    }
    var wasScanning by remember { mutableStateOf(false) }
    LaunchedEffect(state.selectedTab, state.selectedShortcut, state.searchActive) {
        clearUnusedArtwork()
    }
    LaunchedEffect(state.isScanning) {
        if (wasScanning && !state.isScanning && state.scanError == null) {
            snackbarHostState.showSnackbar("扫描完成，共${state.tracks.size}首歌曲")
        }
        wasScanning = state.isScanning
    }
    val searchChromeAlpha = rememberGlassSearchBarAlpha(state.searchActive)
    Surface(modifier = Modifier.fillMaxSize(), color = MiuixTheme.colorScheme.surface) {
        val activeBackdrop = backdrop.takeIf { state.settings.blurEnabled }
        CompositionLocalProvider(
            LocalMeloxBackdrop provides activeBackdrop,
            LocalWindowRenderActive provides renderActive,
        ) {
            Scaffold(
                containerColor = MiuixTheme.colorScheme.surface,
                contentWindowInsets = WindowInsets(0, 0, 0, 0),
            ) {
                BoxWithConstraints(Modifier.fillMaxSize()) {
            val wide = isMiuixWideLayout(maxWidth, maxHeight)
            val playerWide = isPlayerWideLayout(maxWidth, maxHeight)
            val railState = rememberGlassNavigationRailState(initialExpanded = true)
            if (wide) {
                Box(Modifier.fillMaxSize()) {
                    Box(Modifier.fillMaxSize()) {
                        CompositionLocalProvider(
                            LocalWideSafeInset provides ((GlassNavigationRailDefaults.Margin + GlassNavigationRailDefaults.ExpandedWidth) * railState.progress),
                            LocalTopBarOverlayPadding provides (TopAppBarDefaults.CollapsedHeight * (1f - railState.progress)),
                            LocalStartAlignedDetailTitle provides (railState.progress < 0.5f),
                        ) {
                            Box(Modifier.fillMaxSize()) {
                            PageHost(
                                controller = controller,
                                state = state,
                                wide = true,
                                onChooseFolder = onChooseFolder,
                                backdrop = activeBackdrop,
                                modifier = Modifier.fillMaxSize(),
                            )
                        }
                        if (state.currentTrack != null) {
                            Box(
                                Modifier.align(Alignment.BottomCenter).fillMaxWidth()
                                    .padding(start = LocalWideSafeInset.current)
                                    .padding(horizontal = 16.dp, vertical = 8.dp),
                                contentAlignment = Alignment.Center,
                            ) {
                                MiniPlayer(
                                    state = state,
                                    onExpand = { controller.setPlayerExpanded(true) },
                                    onTogglePlayback = controller::togglePlayback,
                                    onPrevious = controller::previous,
                                    onNext = controller::next,
                                    onCyclePlaybackMode = controller::cyclePlaybackMode,
                                    showSkipButtons = wide,
                                    wideLayout = playerWide,
                                    onOpenQueue = { controller.setQueueExpanded(true) },
                                    backdrop = activeBackdrop,
                                    modifier = Modifier.widthIn(max = 720.dp).fillMaxWidth(),
                                )
                            }
                        }
                        }
                    }
                    GlassNavigationRail(
                        modifier = Modifier.padding(top = WindowCaptionHeight),
                        items = primaryItems,
                        secondaryItems = secondaryItems,
                        selectedIndex = state.selectedShortcut?.let { primaryItems.size + it.ordinal } ?: state.selectedTab.ordinal,
                        secondaryParentIndex = state.selectedTab.ordinal,
                        onSelect = { index ->
                            if (index < primaryItems.size) controller.selectTab(MainTab.entries[index])
                            else controller.selectShortcut(LibraryShortcut.entries[index - primaryItems.size])
                        },
                        backdrop = activeBackdrop,
                        state = railState,
                        defaultWindowInsetsPadding = false,
                        expandContentDescription = "切换为侧栏",
                        collapseContentDescription = "切换为顶栏",
                    )
                }
            } else {
                Box(Modifier.fillMaxSize()) {
                    Box(Modifier.fillMaxSize()) {
                        PageHost(
                            controller = controller,
                            state = state,
                            wide = false,
                            onChooseFolder = onChooseFolder,
                            backdrop = activeBackdrop,
                            modifier = Modifier.fillMaxSize(),
                        )
                    }
                    Column(
                        modifier = Modifier.align(Alignment.BottomCenter).fillMaxWidth()
                            .graphicsLayer { alpha = searchChromeAlpha.value }
                            .then(
                                if (state.searchActive || state.searchTransitionActive) {
                                    Modifier.clearAndSetSemantics { }.pointerInput(Unit) {
                                        awaitPointerEventScope {
                                            while (true) {
                                                awaitPointerEvent(PointerEventPass.Initial).changes.forEach { it.consume() }
                                            }
                                        }
                                    }
                                } else {
                                    Modifier
                                },
                            )
                            .padding(horizontal = 16.dp).padding(bottom = 24.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        if (state.currentTrack != null) {
                            MiniPlayer(
                                state = state,
                                onExpand = { controller.setPlayerExpanded(true) },
                                onTogglePlayback = controller::togglePlayback,
                                onPrevious = controller::previous,
                                onNext = controller::next,
                                onCyclePlaybackMode = controller::cyclePlaybackMode,
                                showSkipButtons = wide,
                                wideLayout = playerWide,
                                onOpenQueue = { controller.setQueueExpanded(true) },
                                backdrop = activeBackdrop,
                            )
                        }
                        GlassNavigationBar(
                            items = primaryItems,
                            selectedIndex = state.selectedTab.ordinal,
                            onSelect = { controller.selectTab(MainTab.entries[it]) },
                            backdrop = activeBackdrop,
                            defaultWindowInsetsPadding = false,
                            trailingAction = {
                                GlassIconButton(
                                    onClick = controller::openSearch,
                                    backdrop = activeBackdrop,
                                    size = GlassNavigationBarDefaults.Height,
                                    shadow = GlassShadows.Float,
                                ) {
                                    Icon(
                                        imageVector = MiuixIcons.Symbol.Search.toImageVector(),
                                        contentDescription = "搜索",
                                        modifier = Modifier.size(28.dp),
                                        tint = MiuixTheme.colorScheme.onSurface,
                                    )
                                }
                            },
                        )
                    }
                }
            }
            val overlayBackdrop = if (state.playerExpanded) {
                playerBackdrop?.takeIf { state.settings.blurEnabled }
            } else {
                activeBackdrop
            }
            CompositionLocalProvider(LocalMeloxBackdrop provides overlayBackdrop) {
                QueueOverlay(
                    state = state,
                    backdrop = overlayBackdrop,
                    onDismiss = { controller.setQueueExpanded(false) },
                    onPlay = { track, _ -> controller.playQueueItem(track) },
                    onRemove = controller::removeFromQueue,
                    onPlayNext = controller::playNext,
                    onClear = controller::clearQueue,
                )
                TrackActionOverlay(
                    state = state,
                    backdrop = overlayBackdrop,
                    onDismiss = controller::closeTrackActions,
                    onAddToQueue = controller::addToQueue,
                    onAddToPlaylist = controller::addToUserPlaylist,
                    onCreatePlaylist = controller::createUserPlaylist,
                    onOpenAlbum = controller::openTrackAlbum,
                    onOpenArtist = controller::openArtist,
                    onOpenLocation = controller::openFileLocation,
                    onHide = controller::hideTrack,
                    onDelete = controller::deleteTrack,
                )
                PlayerOverlay(
                    state = state,
                    playerBackdrop = playerBackdrop ?: backdrop,
                    onExitFinished = onPlayerExitFinished,
                    onClose = { controller.setPlayerExpanded(false) },
                    onTogglePlayback = controller::togglePlayback,
                    onPrevious = controller::previous,
                    onNext = controller::next,
                    onSeek = controller::seekFraction,
                    onSeekTo = controller::seekTo,
                    onCyclePlaybackMode = controller::cyclePlaybackMode,
                    onOpenQueue = { controller.setQueueExpanded(true) },
                    onOpenTrackActions = { state.currentTrack?.let(controller::openTrackActions) },
                    onOpenArtist = { state.currentTrack?.let(controller::openArtistFromPlayer) },
                    onStartSleepTimer = controller::startSleepTimer,
                    onCancelSleepTimer = controller::cancelSleepTimer,
                    onSleepTimerSecondsChange = controller::setSleepTimerSeconds,
                    onAutoExtendSleepTimerChange = controller::setAutoExtendSleepTimer,
                    onVolumeChange = controller::setVolume,
                    onPlaybackSpeedChange = controller::setPlaybackSpeed,
                    onAudioTransitionSettingsChange = controller::updateAudioTransitionSettings,
                    onLyricsSettingsChange = controller::updateSettings,
                )
                ArtistSelectionOverlay(
                    state = state,
                    onDismiss = controller::closeArtistSelection,
                    onOpenArtist = {
                        controller.closeArtistSelection()
                        controller.setPlayerExpanded(false)
                        controller.openArtist(it)
                    },
                )
            }
                }
            }
        }
    }
}
