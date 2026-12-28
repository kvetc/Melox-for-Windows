package com.melox.player.ui

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.SizeTransform
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.LinearOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.LocalIndication
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.PagerState
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.gestures.scrollBy
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.input.pointer.positionChange
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.layout.layout
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.constrainWidth
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.util.lerp
import com.melox.player.AppUiState
import com.melox.player.model.Track
import com.melox.player.model.displayArtistName
import com.melox.player.playback.PlaybackMode
import com.melox.player.playback.PlaybackStatus
import com.melox.player.settings.AppSettings
import kotlin.math.abs
import kotlin.math.pow
import kotlin.math.roundToInt
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch
import top.yukonga.miuix.kmp.basic.Icon
import top.yukonga.miuix.kmp.basic.IconButton
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.icon.MiuixIcons
import top.yukonga.miuix.kmp.icon.symbol.Audio
import top.yukonga.miuix.kmp.icon.symbol.More
import top.yukonga.miuix.kmp.icon.symbol.Playlist
import top.yukonga.miuix.kmp.icon.symbol.TimeLapse
import top.yukonga.miuix.kmp.icon.symbol.EditSubtitle
import top.yukonga.miuix.kmp.icon.symbol.Translate
import top.yukonga.miuix.kmp.symbol.toImageVector
import top.yukonga.miuix.kmp.theme.MiuixTheme

@Composable
fun PlayerContent(
    state: AppUiState,
    onTogglePlayback: () -> Unit,
    onPrevious: () -> Unit,
    onNext: () -> Unit,
    onSeek: (Float) -> Unit,
    onSeekTo: (Long) -> Unit,
    onCyclePlaybackMode: () -> Unit,
    onOpenQueue: () -> Unit,
    onOpenTrackActions: () -> Unit,
    onOpenArtist: () -> Unit,
    onStartSleepTimer: (Int) -> Unit,
    onCancelSleepTimer: () -> Unit,
    onSleepTimerSecondsChange: (Int) -> Unit,
    onAutoExtendSleepTimerChange: (Boolean) -> Unit,
    onVolumeChange: (Int) -> Unit,
    onPlaybackSpeedChange: (Float) -> Unit,
    onAudioTransitionSettingsChange: (AppSettings) -> Unit,
    onLyricsSettingsChange: (AppSettings) -> Unit,
) {
    var showSleepTimer by remember { mutableStateOf(false) }
    var showLyricsSettings by remember { mutableStateOf(false) }
    var showAudioSettings by remember { mutableStateOf(false) }
    val snackbarHost = LocalSnackbarHostState.current
    val snackbarScope = rememberCoroutineScope()
    LaunchedEffect(state.playerExpanded) {
        if (!state.playerExpanded) {
            showSleepTimer = false
            showLyricsSettings = false
            showAudioSettings = false
        }
    }
    val track = state.currentTrack ?: return
    val artworkPadding by animateDpAsState(
        targetValue = if (state.playback.status == PlaybackStatus.PLAYING) 6.dp else 24.dp,
        animationSpec = spring(dampingRatio = 0.6f, stiffness = 200f),
        label = "playerArtworkPadding",
    )
    BoxWithConstraints(Modifier.fillMaxSize()) {
        if (isPlayerWideLayout(maxWidth, maxHeight)) {
            WidePlayerContent(
                state = state,
                track = track,
                artworkPadding = artworkPadding,
                onTogglePlayback = onTogglePlayback,
                onPrevious = onPrevious,
                onNext = onNext,
                onSeek = onSeek,
                onSeekTo = onSeekTo,
                onCyclePlaybackMode = onCyclePlaybackMode,
                onOpenQueue = onOpenQueue,
                onOpenTrackActions = onOpenTrackActions,
                onOpenAudioSettings = { showAudioSettings = true },
                onOpenArtist = onOpenArtist,
                onOpenSleepTimer = { showSleepTimer = true },
                onOpenLyricsSettings = { showLyricsSettings = true },
                onToggleLyricsTranslation = {
                    onLyricsSettingsChange(
                        state.settings.copy(showLyricsTranslation = !state.settings.showLyricsTranslation),
                    )
                },
                onToggleImmersiveMode = {
                    val enabled = !state.settings.immersiveMode
                    onLyricsSettingsChange(state.settings.copy(immersiveMode = enabled))
                    if (enabled) snackbarScope.launch {
                        snackbarHost?.showSnackbar("沉浸模式")
                    }
                },
            )
        } else {
            NarrowPlayerContent(
                state = state,
                track = track,
                artworkPadding = artworkPadding,
                onTogglePlayback = onTogglePlayback,
                onPrevious = onPrevious,
                onNext = onNext,
                onSeek = onSeek,
                onSeekTo = onSeekTo,
                onCyclePlaybackMode = onCyclePlaybackMode,
                onOpenQueue = onOpenQueue,
                onOpenTrackActions = onOpenTrackActions,
                onOpenAudioSettings = { showAudioSettings = true },
                onOpenArtist = onOpenArtist,
                onOpenSleepTimer = { showSleepTimer = true },
                onOpenLyricsSettings = { showLyricsSettings = true },
                onToggleLyricsTranslation = {
                    onLyricsSettingsChange(
                        state.settings.copy(showLyricsTranslation = !state.settings.showLyricsTranslation),
                    )
                },
                onToggleImmersiveMode = {
                    val enabled = !state.settings.immersiveMode
                    onLyricsSettingsChange(state.settings.copy(immersiveMode = enabled))
                    if (enabled) snackbarScope.launch {
                        snackbarHost?.showSnackbar("沉浸模式")
                    }
                },
            )
        }
        SleepTimerSheet(
            show = showSleepTimer,
            timerSeconds = state.settings.sleepTimerSeconds,
            remainingSeconds = state.sleepTimerRemainingSeconds,
            extending = state.sleepTimerExtending,
            extensionSeconds = state.sleepTimerExtensionSeconds,
            autoExtend = state.settings.autoExtendSleepTimer,
            onDismiss = { showSleepTimer = false },
            onTimerSecondsChange = onSleepTimerSecondsChange,
            onStart = onStartSleepTimer,
            onCancel = onCancelSleepTimer,
            onAutoExtendChange = onAutoExtendSleepTimerChange,
        )
        LyricsSettingsSheet(
            show = showLyricsSettings,
            state = state,
            onSettingsChange = onLyricsSettingsChange,
            onDismiss = { showLyricsSettings = false },
        )
        AudioSettingsSheet(
            show = showAudioSettings,
            volume = state.settings.volume,
            playbackSpeed = state.settings.playbackSpeed,
            onDismiss = { showAudioSettings = false },
            onVolumeChange = onVolumeChange,
            onPlaybackSpeedChange = onPlaybackSpeedChange,
            audioTransitionContent = {
                AudioTransitionSettingsContent(
                    settings = state.settings,
                    onPlaybackPauseFadeChange = {
                        onAudioTransitionSettingsChange(state.settings.copy(playbackPauseFade = it))
                    },
                    onModeChange = {
                        onAudioTransitionSettingsChange(state.settings.copy(trackTransitionMode = it))
                    },
                    onCrossfadeSecondsChange = {
                        onAudioTransitionSettingsChange(state.settings.copy(crossfadeSeconds = it))
                    },
                    onSmartRepeatChange = {
                        onAudioTransitionSettingsChange(state.settings.copy(smartTransitionOnRepeatOne = it))
                    },
                )
            },
        )
    }
}

@Composable
private fun WidePlayerContent(
    state: AppUiState,
    track: Track,
    artworkPadding: Dp,
    onTogglePlayback: () -> Unit,
    onPrevious: () -> Unit,
    onNext: () -> Unit,
    onSeek: (Float) -> Unit,
    onSeekTo: (Long) -> Unit,
    onCyclePlaybackMode: () -> Unit,
    onOpenQueue: () -> Unit,
    onOpenTrackActions: () -> Unit,
    onOpenAudioSettings: () -> Unit,
    onOpenArtist: () -> Unit,
    onOpenSleepTimer: () -> Unit,
    onOpenLyricsSettings: () -> Unit,
    onToggleLyricsTranslation: () -> Unit,
    onToggleImmersiveMode: () -> Unit,
) {
    BoxWithConstraints(Modifier.fillMaxSize()) {
        val paneSpacing = widePlayerPaneSpacing(maxWidth)
        val designWidth = (maxWidth - 48.dp).coerceAtLeast(0.dp)
        val columnsWidth = (designWidth - paneSpacing).coerceAtLeast(0.dp) *
            widePlayerContentWidthFraction(designWidth)
        val proportionalColumns = designWidth > 960.dp
        val playbackFraction = 0.4f
        val playbackWidth = if (proportionalColumns) {
            columnsWidth * playbackFraction
        } else {
            ((designWidth - 96.dp - paneSpacing) / 2f).coerceAtLeast(0.dp)
        }
        val contentWidth = (playbackWidth - 56.dp).coerceAtLeast(0.dp)
        val lyricsWidth = if (proportionalColumns) {
            columnsWidth * (1f - playbackFraction)
        } else {
            maxOf(playbackWidth + 96.dp, designWidth - playbackWidth - paneSpacing).coerceAtLeast(0.dp)
        }
        val preferredArtworkSize = minOf(contentWidth, maxHeight - 160.dp).coerceAtLeast(0.dp)
        Row(
            modifier = Modifier.fillMaxSize().padding(horizontal = 12.dp),
            horizontalArrangement = Arrangement.Center,
            verticalAlignment = Alignment.Top,
        ) {
            Spacer(Modifier.width(24.dp))
            Column(
                modifier = Modifier.width(playbackWidth).fillMaxSize()
                    .padding(top = WindowCaptionHeight + 24.dp, bottom = 32.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                PlayerTextHeader(
                    track,
                    state.trackChangeDirection,
                    onArtistClick = onOpenArtist,
                    modifier = Modifier.width(contentWidth)
                        .playerChromeVisibility(!state.settings.immersiveMode),
                )
                Spacer(Modifier.height(12.dp))
                BoxWithConstraints(Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) {
                    val artworkSize = minOf(preferredArtworkSize, maxHeight - 48.dp).coerceAtLeast(0.dp)
                    ArtworkContextMenuArea(
                        track = track,
                        initialDirectory = state.settings.musicFolder,
                        modifier = Modifier.width(artworkSize + 12.dp).height(artworkSize + 12.dp),
                    ) {
                        MiniPlayerArtwork(
                            track,
                            state.trackChangeDirection,
                            Modifier.fillMaxSize(),
                            contentPadding = artworkPadding,
                            circular = state.settings.circularArtwork,
                            resolution = ArtworkResolution.PLAYER,
                        )
                    }
                }
                Spacer(Modifier.height(12.dp))
                PlayerControls(
                    state = state,
                    track = track,
                    contentWidth = contentWidth,
                    onTogglePlayback = onTogglePlayback,
                    onPrevious = onPrevious,
                    onNext = onNext,
                    onSeek = onSeek,
                    onCyclePlaybackMode = onCyclePlaybackMode,
                    onOpenQueue = onOpenQueue,
                    onOpenTrackActions = onOpenTrackActions,
                    onOpenAudioSettings = onOpenAudioSettings,
                    onOpenSleepTimer = onOpenSleepTimer,
                    onToggleImmersiveMode = onToggleImmersiveMode,
                )
            }
            Spacer(Modifier.width(paneSpacing))
            Box(Modifier.width(lyricsWidth).fillMaxSize()) {
                PlayerLyrics(
                    state = state,
                    contentWidth = (lyricsWidth - 64.dp).coerceAtLeast(0.dp),
                    onSeek = onSeekTo,
                    centerOffsetY = (-49).dp,
                    modifier = Modifier.fillMaxSize(),
                )
                LyricsActionsRow(
                    onOpenLyricsSettings = onOpenLyricsSettings,
                    translationEnabled = state.settings.showLyricsTranslation,
                    onToggleTranslation = onToggleLyricsTranslation,
                    modifier = Modifier.align(Alignment.BottomStart).fillMaxWidth()
                        .padding(start = 32.dp, end = 32.dp, bottom = 32.dp)
                        .playerChromeVisibility(!state.settings.immersiveMode),
                )
            }
        }
    }
}

private fun widePlayerPaneSpacing(width: Dp): Dp {
    val compression = ((1_128.dp - width).value / 528f).coerceIn(0f, 1f)
    return 24.dp - 12.dp * compression
}

internal fun widePlayerContentWidthFraction(width: Dp): Float =
    if (width <= 1_440.dp) 1f else 0.6f + 0.4f * (1_440f / width.value).pow(1.5f)

@Composable
private fun NarrowPlayerContent(
    state: AppUiState,
    track: Track,
    artworkPadding: Dp,
    onTogglePlayback: () -> Unit,
    onPrevious: () -> Unit,
    onNext: () -> Unit,
    onSeek: (Float) -> Unit,
    onSeekTo: (Long) -> Unit,
    onCyclePlaybackMode: () -> Unit,
    onOpenQueue: () -> Unit,
    onOpenTrackActions: () -> Unit,
    onOpenAudioSettings: () -> Unit,
    onOpenArtist: () -> Unit,
    onOpenSleepTimer: () -> Unit,
    onOpenLyricsSettings: () -> Unit,
    onToggleLyricsTranslation: () -> Unit,
    onToggleImmersiveMode: () -> Unit,
) {
    val pagerState = rememberPagerState(pageCount = { 2 })
    val pagerScope = rememberCoroutineScope()
    BoxWithConstraints(Modifier.fillMaxSize()) {
        val width = maxWidth
        val height = maxHeight
        val currentArtworkLyricsVisible = state.settings.showArtworkLyrics &&
            (state.lyrics as? com.melox.player.model.LyricsUiState.Available)?.mediaId == track.id
        var retainedArtworkLyricsVisible by remember { mutableStateOf(currentArtworkLyricsVisible) }
        LaunchedEffect(track.id, state.lyrics, state.settings.showArtworkLyrics) {
            retainedArtworkLyricsVisible = nextArtworkLyricsVisibility(
                current = retainedArtworkLyricsVisible,
                enabled = state.settings.showArtworkLyrics,
                lyrics = state.lyrics,
                trackId = track.id,
            )
        }
        val artworkLyricsVisible = !state.settings.immersiveMode && state.settings.showArtworkLyrics &&
            retainedArtworkLyricsVisible
        val artworkLyricsFootprint = if (artworkLyricsVisible) 64.dp else 0.dp
        val mainArtworkSizeDp = narrowArtworkSize(width, height, artworkLyricsFootprint)
        val mainArtworkTopDp = narrowArtworkTop(
            height = height,
            artworkSize = mainArtworkSizeDp,
            lyricsFootprint = artworkLyricsFootprint,
        )
        val lyricCenterOffsetY = mainArtworkTopDp + mainArtworkSizeDp / 2f - height / 2f
        HorizontalPager(
            state = pagerState,
            userScrollEnabled = false,
            modifier = Modifier.fillMaxSize().playerPagerGestures(pagerState, pagerScope),
        ) { page ->
            if (page == 0) {
                Box(Modifier.fillMaxSize(), contentAlignment = Alignment.BottomCenter) {
                    Column(Modifier.width(playerContentWidth(width)).padding(bottom = 32.dp)) {
                        if (artworkLyricsVisible) {
                            MiniPlayerLyricText(
                                state = state,
                                artist = "",
                                style = MiuixTheme.textStyles.body1.copy(
                                    fontSize = state.settings.artworkLyricTextSizeSp.sp,
                                    lineHeight = (state.settings.artworkLyricTextSizeSp * 1.4f).sp,
                                ),
                                showTranslation = true,
                                showArtistFallback = false,
                                modifier = Modifier.fillMaxWidth().padding(bottom = 12.dp),
                            )
                        }
                        PlayerControls(
                            state = state,
                            track = track,
                            onTogglePlayback = onTogglePlayback,
                            onPrevious = onPrevious,
                            onNext = onNext,
                            onSeek = onSeek,
                            onCyclePlaybackMode = onCyclePlaybackMode,
                            onOpenQueue = onOpenQueue,
                            onOpenTrackActions = onOpenTrackActions,
                            onOpenAudioSettings = onOpenAudioSettings,
                            onOpenSleepTimer = onOpenSleepTimer,
                            onToggleImmersiveMode = onToggleImmersiveMode,
                            modifier = Modifier.fillMaxWidth(),
                        )
                    }
                }
            } else {
                Box(Modifier.fillMaxSize()) {
                    PlayerLyrics(
                        state = state,
                        contentWidth = playerContentWidth(width),
                        onSeek = onSeekTo,
                        centerOffsetY = lyricCenterOffsetY,
                        narrowViewport = true,
                        modifier = Modifier.fillMaxSize(),
                    )
                    LyricsActionsRow(
                        onOpenLyricsSettings = onOpenLyricsSettings,
                        translationEnabled = state.settings.showLyricsTranslation,
                        onToggleTranslation = onToggleLyricsTranslation,
                        modifier = Modifier.align(Alignment.BottomStart).fillMaxWidth()
                            .padding(start = 28.dp, end = 28.dp, bottom = 32.dp)
                            .playerChromeVisibility(!state.settings.immersiveMode),
                    )
                }
            }
        }
        val progress = (pagerState.currentPage + pagerState.currentPageOffsetFraction).coerceIn(0f, 1f)
        Layout(
            content = {
                PlayerTextHeader(
                    track,
                    state.trackChangeDirection,
                    onArtistClick = onOpenArtist,
                    modifier = Modifier.playerPagerGestures(pagerState, pagerScope)
                        .playerChromeVisibility(!state.settings.immersiveMode),
                )
                ArtworkContextMenuArea(
                    track = track,
                    initialDirectory = state.settings.musicFolder,
                    modifier = Modifier.playerPagerGestures(
                        pagerState,
                        pagerScope,
                        onTap = {
                            pagerScope.launch {
                                pagerState.animateScrollToPage(if (pagerState.currentPage == 0) 1 else 0)
                            }
                        },
                    ),
                ) {
                    MiniPlayerArtwork(
                        track,
                        state.trackChangeDirection,
                        modifier = Modifier.fillMaxSize(),
                        contentPadding = artworkPadding * (1f - progress),
                        circular = state.settings.circularArtwork,
                        resolution = ArtworkResolution.PLAYER,
                    )
                }
            },
        ) { measurables, _ ->
            val widthPx = width.roundToPx()
            val heightPx = height.roundToPx()
            val captionTop = WindowCaptionHeight.roundToPx() + 16.dp.roundToPx()
            val mainArtworkSize = narrowArtworkSize(width, height, artworkLyricsFootprint).roundToPx()
            val artworkSize = lerp(mainArtworkSize, 56.dp.roundToPx(), progress).coerceAtLeast(1)
            val artwork = measurables[1].measure(Constraints.fixed(artworkSize, artworkSize))
            val mainHeaderWidth = widthPx - 56.dp.roundToPx()
            val lyricsHeaderWidth = widthPx - 124.dp.roundToPx()
            val headerWidth = lerp(mainHeaderWidth, lyricsHeaderWidth, progress).coerceAtLeast(1)
            val header = measurables[0].measure(Constraints(maxWidth = headerWidth))
            val mainArtworkTop = narrowArtworkTop(
                height = height,
                artworkSize = mainArtworkSizeDp,
                lyricsFootprint = artworkLyricsFootprint,
            ).roundToPx()
            val lyricsArtworkTop = captionTop - 6.dp.roundToPx()
            val artworkX = lerp((widthPx - mainArtworkSize) / 2, 28.dp.roundToPx(), progress)
            val artworkY = lerp(mainArtworkTop, lyricsArtworkTop, progress)
            val headerX = lerp(28.dp.roundToPx(), 96.dp.roundToPx(), progress)
            layout(widthPx, heightPx) {
                header.placeWithLayer(headerX, captionTop)
                artwork.placeWithLayer(artworkX, artworkY)
            }
        }
    }
}

private fun playerContentWidth(width: Dp) = (width - 56.dp).coerceAtLeast(0.dp)

private val narrowControlsFootprint = 16.dp + 183.dp + 32.dp

private fun narrowArtworkTop(
    height: Dp,
    artworkSize: Dp,
    lyricsFootprint: Dp,
): Dp {
    val top = WindowCaptionHeight + 81.dp
    return top + ((height - top - narrowControlsFootprint - lyricsFootprint - 16.dp - artworkSize) / 2f)
        .coerceAtLeast(0.dp) + lyricsFootprint / 2f
}

private fun Modifier.playerPagerGestures(
    pagerState: PagerState,
    pagerScope: CoroutineScope,
    onTap: (() -> Unit)? = null,
): Modifier = pointerInput(pagerState, onTap) {
    awaitEachGesture {
        val down = awaitFirstDown(requireUnconsumed = false)
        var dragDistance = 0f
        var dragging = false
        var cancelled = false
        var released = false
        while (true) {
            val event = awaitPointerEvent()
            val change = event.changes.firstOrNull { it.id == down.id } ?: break
            if (!change.pressed) {
                released = true
                break
            }
            if (change.isConsumed) {
                cancelled = true
                break
            }
            val horizontalDistance = change.position.x - down.position.x
            val verticalDistance = abs(change.position.y - down.position.y)
            if (!dragging) {
                if (verticalDistance > viewConfiguration.touchSlop &&
                    verticalDistance > abs(horizontalDistance)
                ) {
                    cancelled = true
                    break
                }
                dragging = abs(horizontalDistance) > viewConfiguration.touchSlop &&
                    abs(horizontalDistance) >= verticalDistance
            }
            if (dragging) {
                val delta = change.positionChange().x
                dragDistance += delta
                change.consume()
                pagerScope.launch { pagerState.scroll { scrollBy(-delta) } }
            }
        }
        if (dragging) {
            val direction = if (dragDistance < 0f) 1 else -1
            val target = if (cancelled) {
                pagerState.currentPage
            } else {
                (pagerState.currentPage + if (abs(dragDistance) > 48f) direction else 0).coerceIn(0, 1)
            }
            pagerScope.launch { pagerState.animateScrollToPage(target) }
        } else if (released && !cancelled) {
            onTap?.invoke()
        }
    }
}

internal fun nextArtworkLyricsVisibility(
    current: Boolean,
    enabled: Boolean,
    lyrics: com.melox.player.model.LyricsUiState,
    trackId: String,
): Boolean = when {
    !enabled -> false
    lyrics is com.melox.player.model.LyricsUiState.Available && lyrics.mediaId == trackId -> true
    lyrics is com.melox.player.model.LyricsUiState.Unavailable -> false
    else -> current
}

private fun narrowArtworkSize(
    width: Dp,
    height: Dp,
    lyricsFootprint: Dp = 0.dp,
) = minOf(
    width - 50.dp,
    height - WindowCaptionHeight - 16.dp - 65.dp - narrowControlsFootprint - 16.dp - lyricsFootprint,
).coerceAtLeast(0.dp)

@Composable
private fun PlayerTextHeader(
    track: Track,
    direction: Int,
    onArtistClick: () -> Unit = {},
    modifier: Modifier = Modifier,
) {
    Box(modifier.fillMaxWidth().expandLeftForPlayerHeader(12.dp).playerHeaderEdgeMask()) {
        AnimatedContent(
            targetState = track,
            modifier = Modifier.fillMaxWidth().clipToBounds(),
            contentKey = { it.id },
            transitionSpec = {
                (slideInHorizontally(tween(400)) { it * direction }
                    togetherWith slideOutHorizontally(tween(400)) { -it * direction })
                    .using(SizeTransform(clip = false))
            },
            label = "playerHeaderTrack",
        ) { current ->
            Column(
                modifier = Modifier.fillMaxWidth().padding(start = 12.dp),
                horizontalAlignment = Alignment.Start,
                verticalArrangement = Arrangement.spacedBy(1.dp),
            ) {
                Text(
                    text = current.title,
                    modifier = Modifier.unboundedPlayerTitle(),
                    style = MiuixTheme.textStyles.title3.copy(
                        fontSize = (MiuixTheme.textStyles.title3.fontSize.value + 2f).sp,
                        lineHeight = 32.sp,
                    ),
                    fontWeight = FontWeight.Medium,
                    textAlign = TextAlign.Start,
                    maxLines = 1,
                    overflow = TextOverflow.Clip,
                )
                Text(
                    text = displayArtistName(current.artist),
                    modifier = Modifier.clickable(onClick = onArtistClick),
                    style = MiuixTheme.textStyles.body2.copy(fontSize = 14.sp, lineHeight = 20.sp),
                    color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                    textAlign = TextAlign.Start,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}

private fun Modifier.playerHeaderEdgeMask(): Modifier = this
    .graphicsLayer { compositingStrategy = CompositingStrategy.Offscreen }
    .drawWithCache {
        val fadeWidth = 12.dp.toPx()
        val edgeFraction = (fadeWidth / size.width.coerceAtLeast(1f)).coerceIn(0f, 0.18f)
        val edgeMask = Brush.horizontalGradient(
            0f to Color.Transparent,
            edgeFraction to Color.Black,
            1f - edgeFraction to Color.Black,
            1f to Color.Transparent,
        )
        onDrawWithContent {
            drawContent()
            drawRect(edgeMask, blendMode = BlendMode.DstIn)
        }
    }

private fun Modifier.expandLeftForPlayerHeader(extra: Dp): Modifier = layout { measurable, constraints ->
    val extraPx = extra.roundToPx()
    val placeable = measurable.measure(
        constraints.copy(
            minWidth = constraints.minWidth + extraPx,
            maxWidth = constraints.maxWidth + extraPx,
        ),
    )
    layout(constraints.maxWidth, placeable.height) {
        placeable.placeRelative(-extraPx, 0)
    }
}

private fun Modifier.unboundedPlayerTitle(): Modifier = layout { measurable, constraints ->
    val placeable = measurable.measure(
        constraints.copy(minWidth = 0, maxWidth = Constraints.Infinity),
    )
    layout(constraints.constrainWidth(placeable.width), placeable.height) {
        placeable.placeWithLayer(0, 0)
    }
}

@Composable
private fun PlayerControls(
    state: AppUiState,
    track: Track,
    contentWidth: Dp? = null,
    onTogglePlayback: () -> Unit,
    onPrevious: () -> Unit,
    onNext: () -> Unit,
    onSeek: (Float) -> Unit,
    onCyclePlaybackMode: () -> Unit,
    onOpenQueue: () -> Unit,
    onOpenTrackActions: () -> Unit,
    onOpenAudioSettings: () -> Unit,
    onOpenSleepTimer: () -> Unit,
    onToggleImmersiveMode: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val duration = state.playback.durationMs.takeIf { it > 0L } ?: track.durationMs
    val position = state.playback.positionMs.coerceIn(0L, duration.coerceAtLeast(0L))
    Column(modifier = modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
        val primaryContentModifier = contentWidth?.let { Modifier.width(it) } ?: Modifier.fillMaxWidth()
        Column(primaryContentModifier) {
            Box(
                Modifier.fillMaxWidth().height(47.dp)
                    .playerChromeVisibility(!state.settings.immersiveMode),
            ) {
                PlayerProgressTrack(
                    positionMs = position,
                    durationMs = duration,
                    onSeek = onSeek,
                    modifier = Modifier.fillMaxWidth().align(Alignment.TopStart),
                    enabled = !state.settings.immersiveMode,
                    smartTransitionId = state.playback.smartTransitionId,
                )
                Row(Modifier.fillMaxWidth().offset(y = 19.dp)) {
                    Text(formatTime(position), style = MiuixTheme.textStyles.footnote1, color = MiuixTheme.colorScheme.onSurfaceVariantSummary)
                    Spacer(Modifier.weight(1f))
                    Text(formatTime(duration), style = MiuixTheme.textStyles.footnote1, color = MiuixTheme.colorScheme.onSurfaceVariantSummary)
                }
            }
            Row(
                modifier = Modifier.fillMaxWidth().height(72.dp),
                horizontalArrangement = Arrangement.SpaceEvenly,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                TrackSkipIconButton(direction = -1, onClick = onPrevious, iconSize = 26.dp, touchSize = 56.dp)
                AnimatedPlayerPlayPause(
                    playing = state.playback.status == PlaybackStatus.PLAYING,
                    immersiveMode = state.settings.immersiveMode,
                    onClick = onTogglePlayback,
                    onLongClick = onToggleImmersiveMode,
                )
                TrackSkipIconButton(direction = 1, onClick = onNext, iconSize = 26.dp, touchSize = 56.dp)
            }
        }
        Spacer(Modifier.height(20.dp))
        Row(
            modifier = Modifier.fillMaxWidth().playerChromeVisibility(!state.settings.immersiveMode),
            horizontalArrangement = Arrangement.SpaceEvenly,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            IconButton(onClick = onCyclePlaybackMode, modifier = Modifier.width(56.dp).height(44.dp)) {
                AnimatedContent(
                    targetState = state.playbackMode,
                    transitionSpec = { playerIconTransition() },
                    label = "playerPlaybackMode",
                ) { mode ->
                    Icon(
                        imageVector = when (mode) {
                            PlaybackMode.ORDER -> RepeatAllIcon
                            PlaybackMode.REPEAT_ONE -> RepeatOneIcon
                            PlaybackMode.RANDOM -> ShuffleIcon
                        },
                        contentDescription = "播放模式",
                        modifier = Modifier.width(25.dp).height(25.dp),
                        tint = MiuixTheme.colorScheme.onSurface.copy(alpha = 0.6f),
                    )
                }
            }
            PlayerFunctionIcon(MiuixIcons.Symbol.TimeLapse.toImageVector(), "睡眠定时", onOpenSleepTimer)
            PlayerFunctionIcon(MiuixIcons.Symbol.Audio.toImageVector(), "音频输出", onOpenAudioSettings)
            PlayerFunctionIcon(
                MiuixIcons.Symbol.Playlist.toImageVector(),
                "播放队列",
                onOpenQueue,
                iconModifier = Modifier.offset(y = (-1).dp),
            )
            PlayerFunctionIcon(MiuixIcons.Symbol.More.toImageVector(), "歌曲操作", onOpenTrackActions)
        }
        if (state.playback.status == PlaybackStatus.ERROR) {
            Spacer(Modifier.height(8.dp))
            Text(
                text = state.playback.error ?: "播放失败",
                style = MiuixTheme.textStyles.footnote1,
                color = MiuixTheme.colorScheme.error,
            )
        }
    }
}

@Composable
private fun LyricsActionsRow(
    onOpenLyricsSettings: () -> Unit,
    translationEnabled: Boolean,
    onToggleTranslation: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Row(modifier = modifier, verticalAlignment = Alignment.CenterVertically) {
        PlayerFunctionIcon(MiuixIcons.Symbol.EditSubtitle.toImageVector(), "歌词设置", onOpenLyricsSettings)
        Spacer(Modifier.weight(1f))
        PlayerFunctionIcon(
            MiuixIcons.Symbol.Translate.toImageVector(),
            if (translationEnabled) "隐藏歌词翻译" else "显示歌词翻译",
            onClick = onToggleTranslation,
            tintAlpha = if (translationEnabled) 0.6f else 0.3f,
        )
    }
}

@Composable
private fun AnimatedPlayerPlayPause(
    playing: Boolean,
    immersiveMode: Boolean,
    onClick: () -> Unit,
    onLongClick: () -> Unit,
) {
    Box(
        modifier = Modifier.width(72.dp).height(72.dp).clip(CircleShape).combinedClickable(
            interactionSource = remember { MutableInteractionSource() },
            indication = LocalIndication.current,
            onClick = onClick,
            onLongClick = onLongClick,
            onLongClickLabel = if (immersiveMode) "关闭沉浸模式" else "开启沉浸模式",
        ),
        contentAlignment = Alignment.Center,
    ) {
        AnimatedContent(targetState = playing, transitionSpec = { playerIconTransition() }, label = "playerPlayPause") {
            Icon(
                imageVector = if (it) PauseIcon else PlayIcon,
                contentDescription = if (it) "暂停" else "播放",
                modifier = Modifier.width(42.dp).height(42.dp),
            )
        }
    }
}

@Composable
private fun PlayerFunctionIcon(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    description: String,
    onClick: () -> Unit,
    tintAlpha: Float = 0.6f,
    iconModifier: Modifier = Modifier,
) {
    IconButton(onClick = onClick, modifier = Modifier.width(56.dp).height(44.dp)) {
        Icon(
            icon,
            description,
            modifier = Modifier.width(28.dp).height(28.dp).then(iconModifier),
            tint = MiuixTheme.colorScheme.onSurface.copy(alpha = tintAlpha),
        )
    }
}

@Composable
private fun Modifier.playerChromeVisibility(visible: Boolean): Modifier {
    val alpha by animateFloatAsState(
        targetValue = if (visible) 1f else 0f,
        animationSpec = tween(if (visible) 300 else 200, easing = LinearOutSlowInEasing),
        label = "playerChromeAlpha",
    )
    return graphicsLayer { this.alpha = alpha }.then(
        if (visible) {
            Modifier
        } else {
            Modifier.clearAndSetSemantics { }.pointerInput(Unit) {
                awaitPointerEventScope {
                    while (true) {
                        awaitPointerEvent(PointerEventPass.Initial).changes.forEach { it.consume() }
                    }
                }
            }
        },
    )
}

private fun playerIconTransition() = (
    fadeIn(tween(180, delayMillis = 130, easing = LinearOutSlowInEasing)) +
        scaleIn(tween(180, delayMillis = 130, easing = LinearOutSlowInEasing), initialScale = 0.6f)
    ).togetherWith(
    fadeOut(tween(120, delayMillis = 20, easing = LinearEasing)) +
        scaleOut(tween(140, easing = LinearOutSlowInEasing), targetScale = 0.5f),
)
