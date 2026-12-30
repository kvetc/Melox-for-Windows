package com.melox.player

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.wrapContentWidth
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalGraphicsContext
import androidx.compose.ui.graphics.painter.BitmapPainter
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.type
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.loadImageBitmap
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Window
import androidx.compose.ui.window.WindowPosition
import androidx.compose.ui.window.application
import androidx.compose.ui.window.rememberWindowState
import com.melox.player.library.MusicScanner
import com.melox.player.library.MusicScanner.Companion.isSupportedAudio
import com.melox.player.playback.AudioPlayer
import com.melox.player.playback.UnavailableAudioPlayer
import com.melox.player.playback.VlcAudioPlayer
import com.melox.player.playback.PLAYER_PROCESS_ARGUMENT
import com.melox.player.playback.PlaybackStatus
import com.melox.player.playback.runVlcPlayerProcess
import com.melox.player.settings.CloseWindowAction
import com.melox.player.settings.SettingsStore
import com.melox.player.settings.ShortcutAction
import com.melox.player.settings.KeyCombo
import com.melox.player.settings.shortcutCombo
import com.melox.player.settings.ThemeMode
import com.melox.player.ui.OverlayDismissRegistry
import com.melox.player.ui.ShortcutRecording
import com.melox.player.ui.GlassWarmup
import com.melox.player.ui.LocalMiSansFontFamily
import com.melox.player.ui.LocalSnackbarHostState
import com.melox.player.ui.LocalTextInputFocused
import com.melox.player.ui.MeloxApp
import com.melox.player.ui.isPlayerWideLayout
import com.melox.player.ui.rememberMiSansFontFamily
import com.melox.player.ui.rememberMiSansTextStyles
import com.melox.player.ui.WindowCaptionButtonsWidth
import com.melox.player.ui.WindowCaptionHeight
import com.melox.player.ui.WindowCaptionIconSize
import com.melox.player.ui.WindowControls
import com.melox.player.ui.chooseMusicFolder
import com.melox.player.ui.isMiuixWideLayout
import java.awt.Dimension
import java.nio.file.Path
import javax.imageio.ImageIO
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import top.yukonga.miuix.kmp.basic.Scaffold
import top.yukonga.miuix.kmp.basic.SnackbarHost
import top.yukonga.miuix.kmp.basic.SnackbarHostState
import top.yukonga.miuix.kmp.blur.rememberLayerBackdrop
import top.yukonga.miuix.kmp.theme.MiuixTheme
import top.yukonga.miuix.kmp.theme.darkColorScheme
import top.yukonga.miuix.kmp.theme.lightColorScheme
import top.yukonga.miuix.kmp.utils.MiuixPopupUtils.Companion.MiuixPopupHost

fun main(args: Array<String>) {
    if (PLAYER_PROCESS_ARGUMENT in args) {
        runVlcPlayerProcess()
        return
    }
    val initialAudioFiles = audioFileArguments(args)
    val singleInstance = SingleInstanceManager()
    if (!singleInstance.acquire(initialAudioFiles)) return
    val audioPlayer = runCatching { VlcAudioPlayer() as AudioPlayer }.getOrElse { UnavailableAudioPlayer(it) }
    val controller = AppController(MusicScanner(), audioPlayer, SettingsStore())
    val desktopLyrics = DesktopLyricsController(
        controller.state,
        controller::updateDesktopLyricsGeometry,
        { controller.setDesktopLyricsEnabled(false) },
    )
    val mediaControls = SystemMediaControls(
        onPlay = controller::resumePlayback,
        onPause = controller::pausePlayback,
        onPrevious = controller::previous,
        onNext = controller::next,
        onSeek = controller::seekTo,
    )
    application {
    val state by controller.state.collectAsState()
    val windowState = rememberWindowState(
        width = 1_100.dp,
        height = 760.dp,
        position = WindowPosition.Aligned(Alignment.Center),
    )
    val closeRequested = remember { mutableStateOf(false) }
    val windowCloseRequested = remember { mutableStateOf(false) }
    val windowVisible = remember { mutableStateOf(true) }
    val textInputFocused = remember { mutableStateOf(false) }
    val icon = remember {
        val bitmap = requireNotNull(ClassLoader.getSystemResourceAsStream("icon.png")).use(::loadImageBitmap)
        BitmapPainter(bitmap)
    }
    val snackbarHostState = remember { SnackbarHostState() }
    val shortcutScope = androidx.compose.runtime.rememberCoroutineScope()
    Window(
        onCloseRequest = { windowCloseRequested.value = true },
        onPreviewKeyEvent = { event ->
            when {
                event.type != KeyEventType.KeyDown -> false
                ShortcutRecording.listener != null -> {
                    KeyCombo.fromEvent(event)?.let { ShortcutRecording.listener?.invoke(it) }
                    true
                }
                else -> {
                    val action = ShortcutAction.entries.firstOrNull {
                        state.settings.shortcutCombo(it)?.matches(event) == true
                    }
                    val inputSafe = action == ShortcutAction.BACK || action == ShortcutAction.SEARCH
                    when {
                        action == null -> false
                        textInputFocused.value && !inputSafe -> false
                        action == ShortcutAction.PLAY_PAUSE &&
                            (state.searchActive || state.searchTransitionActive) -> false
                        else -> {
                            when (action) {
                                ShortcutAction.PLAY_PAUSE -> controller.togglePlayback()
                                ShortcutAction.PREVIOUS -> controller.previous()
                                ShortcutAction.NEXT -> controller.next()
                                ShortcutAction.SEEK_FORWARD -> controller.seekBy(5_000L)
                                ShortcutAction.SEEK_BACKWARD -> controller.seekBy(-5_000L)
                                ShortcutAction.VOLUME_UP -> controller.setVolume(state.settings.volume + 5)
                                ShortcutAction.VOLUME_DOWN -> controller.setVolume(state.settings.volume - 5)
                                ShortcutAction.SEARCH -> if (!state.searchActive) controller.openSearch()
                                ShortcutAction.REFRESH_LIBRARY -> if (!state.isScanning) controller.scan()
                                ShortcutAction.BACK -> shortcutScope.launch {
                                    if (OverlayDismissRegistry.dismissModal()) return@launch
                                    val snackbar = snackbarHostState.newestSnackbarData()
                                    if (snackbar != null) {
                                        snackbar.dismiss()
                                        return@launch
                                    }
                                    if (OverlayDismissRegistry.dismissSheet()) return@launch
                                    val latest = controller.state.value
                                    when {
                                        latest.playerExpanded -> controller.setPlayerExpanded(false)
                                        latest.searchActive -> controller.dismissSearch()
                                        latest.settingsPage != null -> controller.closeSettingsPage()
                                        latest.detailRoute != null -> controller.closeDetail()
                                        latest.playlistSecondary -> controller.closePlaylistSecondary()
                                        latest.selectedShortcut != null -> controller.selectTab(com.melox.player.MainTab.HOME)
                                        else -> {
                                            val defaultTab = runCatching {
                                                com.melox.player.MainTab.valueOf(latest.settings.defaultHome)
                                            }.getOrDefault(com.melox.player.MainTab.HOME)
                                            if (latest.selectedTab != defaultTab) controller.selectTab(defaultTab)
                                        }
                                    }
                                }
                            }
                            true
                        }
                    }
                }
            }
        },
        title = "Melox for Windows",
        icon = icon,
        state = windowState,
        undecorated = true,
        transparent = false,
    ) {
        val nativeWindow = remember(window) { NativeWindowManager(window) }
        val tray = remember(controller) {
            SystemTrayController(
                window = window,
                nativeWindow = nativeWindow,
                onShowWindow = {
                    nativeWindow.show()
                    windowVisible.value = true
                },
                onHideWindow = {
                    nativeWindow.hide()
                    windowVisible.value = false
                },
                onTogglePlayback = controller::togglePlayback,
                onPrevious = controller::previous,
                onNext = controller::next,
                onToggleDesktopLyrics = {
                    val desktop = controller.state.value.settings.desktopLyrics
                    controller.setDesktopLyricsEnabled(!desktop.enabled)
                },
                onToggleDesktopLyricsLock = {
                    val settings = controller.state.value.settings
                    val desktop = settings.desktopLyrics
                    controller.updateSettings(
                        settings.copy(desktopLyrics = desktop.copy(lockPosition = !desktop.lockPosition)),
                    )
                },
                onExit = { closeRequested.value = true },
            )
        }
        val taskbarButtons = remember(controller) {
            TaskbarButtons(
                nativeWindow = nativeWindow,
                onPrevious = controller::previous,
                onPlayPause = controller::togglePlayback,
                onNext = controller::next,
            )
        }
        LaunchedEffect(nativeWindow) {
            window.minimumSize = Dimension(360, 600)
            window.iconImages = WINDOW_ICON_SIZES.map(::loadAwtIcon)
            nativeWindow.attach()
            nativeWindow.attachCanvas()
            singleInstance.onActivate = { paths ->
                controller.openFiles(paths)
                nativeWindow.show()
                windowVisible.value = true
            }
            controller.openFiles(initialAudioFiles)
            runCatching { mediaControls.attach() }.onFailure { it.printStackTrace() }
            tray.attach()
            delay(2_000)
            taskbarButtons.attach(window)
        }
        LaunchedEffect(state) {
            mediaControls.update(state)
            tray.setPlaying(state.playback.status == PlaybackStatus.PLAYING)
            tray.setDesktopLyricsState(
                state.settings.desktopLyrics.enabled,
                state.settings.desktopLyrics.lockPosition,
            )
            tray.setTrackTitle(state.currentTrack?.title)
            taskbarButtons.update(state)
        }
        LaunchedEffect(windowVisible.value) {
            tray.setWindowVisible(windowVisible.value)
        }
        LaunchedEffect(windowCloseRequested.value) {
            if (!windowCloseRequested.value) return@LaunchedEffect
            windowCloseRequested.value = false
            when (state.settings.closeWindowAction) {
                CloseWindowAction.MINIMIZE_TO_TRAY,
                CloseWindowAction.MINIMIZE_TO_TRAY_AND_PAUSE,
                -> if (tray.isAvailable) {
                    if (state.settings.closeWindowAction == CloseWindowAction.MINIMIZE_TO_TRAY_AND_PAUSE) {
                        controller.pausePlayback()
                    }
                    nativeWindow.hide()
                    windowVisible.value = false
                } else {
                    closeRequested.value = true
                }
                CloseWindowAction.CLOSE_APP -> closeRequested.value = true
            }
        }
        LaunchedEffect(closeRequested.value) {
            if (closeRequested.value) {
                nativeWindow.hide()
                delay(250)
                mediaControls.close()
                tray.close()
                taskbarButtons.close()
                desktopLyrics.close()
                controller.close()
                singleInstance.close()
                exitApplication()
            }
        }
        DisposableEffect(nativeWindow) {
            onDispose {
                mediaControls.close()
                tray.close()
                taskbarButtons.close()
                singleInstance.close()
                nativeWindow.detach()
            }
        }
        val systemDark = isSystemInDarkTheme()
        val dark = when (state.settings.themeMode) {
            ThemeMode.SYSTEM -> systemDark
            ThemeMode.LIGHT -> false
            ThemeMode.DARK -> true
        }
        val fontFamily = rememberMiSansFontFamily()
        val textStyles = rememberMiSansTextStyles(fontFamily)
        val baseDensity = LocalDensity.current
        val displayDensity = remember(baseDensity, state.settings.displayScalePercent) {
            Density(
                density = baseDensity.density * state.settings.displayScalePercent / 100f,
                fontScale = baseDensity.fontScale,
            )
        }
        CompositionLocalProvider(
            LocalDensity provides displayDensity,
            LocalSnackbarHostState provides snackbarHostState,
            LocalMiSansFontFamily provides fontFamily,
            LocalTextInputFocused provides textInputFocused,
        ) {
        MiuixTheme(
            colors = if (dark) darkColorScheme() else lightColorScheme(),
            textStyles = textStyles,
        ) {
        Box(Modifier.fillMaxSize()) {
            val density = LocalDensity.current
            val captionIconPixels = with(density) { WindowCaptionIconSize.roundToPx() }
            val captionIconSize = windowIconSizeForPixels(captionIconPixels)
            val captionIcon = remember(captionIconSize) {
                val bitmap = requireNotNull(ClassLoader.getSystemResourceAsStream("icons/melox-$captionIconSize.png")).use(::loadImageBitmap)
                BitmapPainter(bitmap)
            }
            nativeWindow.captionHeightPx = with(density) { WindowCaptionHeight.roundToPx() }
            nativeWindow.captionButtonsWidthPx = with(density) { WindowCaptionButtonsWidth.roundToPx() }
            nativeWindow.captionLeadingButtonWidthPx = if (state.playerExpanded && state.currentTrack != null) {
                with(density) { 46.dp.roundToPx() }
            } else {
                0
            }
            val backdrop = rememberLayerBackdrop(backgroundColor = MiuixTheme.colorScheme.surface)
            var playerBackdropRetained by remember { mutableStateOf(false) }
            var playerBackdropGeneration by remember { mutableIntStateOf(0) }
            LaunchedEffect(state.playerExpanded) {
                if (state.playerExpanded) playerBackdropRetained = true
            }
            val playerBackdropActive = state.playerExpanded || playerBackdropRetained
            val graphicsContext = LocalGraphicsContext.current
            val playerBackdrop = if (playerBackdropActive) {
                val graphicsLayer = remember(graphicsContext, playerBackdropGeneration) {
                    graphicsContext.createGraphicsLayer()
                }
                DisposableEffect(graphicsLayer) {
                    onDispose { graphicsContext.releaseGraphicsLayer(graphicsLayer) }
                }
                rememberLayerBackdrop(graphicsLayer, backgroundColor = MiuixTheme.colorScheme.surface)
            } else {
                null
            }
            if (state.settings.blurEnabled) GlassWarmup()
            Scaffold(
                containerColor = MiuixTheme.colorScheme.surface,
                contentWindowInsets = WindowInsets(0, 0, 0, 0),
                popupHost = {
                    MiuixPopupHost()
                    BoxWithConstraints(Modifier.fillMaxSize()) {
                        val wide = isMiuixWideLayout(maxWidth, maxHeight)
                        val playerWide = isPlayerWideLayout(maxWidth, maxHeight)
                        SnackbarHost(
                            state = snackbarHostState,
                            modifier = Modifier.align(Alignment.BottomCenter).wrapContentWidth().widthIn(max = 520.dp)
                                .padding(
                                    bottom = if (state.playerExpanded) {
                                        0.dp
                                    } else {
                                        (if (wide) 68.dp else 84.dp) + if (playerWide) 8.dp else 0.dp
                                    },
                                ),
                        )
                    }
                    WindowControls(
                        maximized = nativeWindow.maximized.value || nativeWindow.fullScreen.value,
                        icon = captionIcon,
                        playerExpanded = state.playerExpanded && state.currentTrack != null,
                        topmost = nativeWindow.topmost.value,
                        fullScreen = nativeWindow.fullScreen.value,
                        backdrop = (if (state.playerExpanded) playerBackdrop else backdrop).takeIf { state.settings.blurEnabled },
                        onMinimize = nativeWindow::minimize,
                        onToggleMaximize = nativeWindow::toggleMaximize,
                        onToggleTopmost = { nativeWindow.setTopmost(!nativeWindow.topmost.value) },
                        onToggleFullScreen = nativeWindow::toggleFullScreen,
                        onRefreshLibrary = { if (!state.isScanning) controller.scan() },
                        desktopLyricsEnabled = state.settings.desktopLyrics.enabled,
                        desktopLyricsLocked = state.settings.desktopLyrics.lockPosition,
                        onToggleDesktopLyrics = {
                            controller.setDesktopLyricsEnabled(!state.settings.desktopLyrics.enabled)
                        },
                        onToggleDesktopLyricsLock = {
                            val settings = controller.state.value.settings
                            val desktop = settings.desktopLyrics
                            controller.updateSettings(
                                settings.copy(desktopLyrics = desktop.copy(lockPosition = !desktop.lockPosition)),
                            )
                        },
                        onClose = { windowCloseRequested.value = true },
                        onPlayerClose = { controller.setPlayerExpanded(false) },
                    )
                },
            ) {
                MeloxApp(
                    controller = controller,
                    state = state,
                    backdrop = backdrop,
                    snackbarHostState = snackbarHostState,
                    playerBackdrop = playerBackdrop,
                    onPlayerExitFinished = {
                        if (playerBackdropRetained) {
                            playerBackdropRetained = false
                            playerBackdropGeneration++
                        }
                    },
                    renderActive = windowVisible.value && !nativeWindow.minimized.value,
                    onChooseFolder = {
                        chooseMusicFolder(state.settings.musicFolder)?.let(controller::scan)
                    },
                )
            }
        }
        }
        }
    }
}
}

internal fun audioFileArguments(args: Array<String>): List<Path> = args
    .filterNot { it == PLAYER_PROCESS_ARGUMENT }
    .mapNotNull { argument -> runCatching { Path.of(argument).toAbsolutePath().normalize() }.getOrNull() }
    .filter { with(MusicScanner) { it.isSupportedAudio() } }
    .distinct()

private val WINDOW_ICON_SIZES = listOf(16, 24, 32, 48, 64, 128, 256)

internal fun windowIconSizeForPixels(targetPixels: Int): Int =
    WINDOW_ICON_SIZES.firstOrNull { it >= targetPixels } ?: WINDOW_ICON_SIZES.last()

private fun loadAwtIcon(size: Int) = requireNotNull(
    ClassLoader.getSystemResourceAsStream("icons/melox-$size.png"),
).use(ImageIO::read)
