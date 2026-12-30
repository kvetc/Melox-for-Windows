package com.melox.player.ui

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.SizeTransform
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.MutableTransitionState
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.LinearOutSlowInEasing
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.togetherWith
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.zIndex
import com.melox.player.AppUiState
import com.melox.player.model.Track
import com.melox.player.model.displayArtistName
import com.melox.player.playback.PlaybackMode
import com.melox.player.playback.PlaybackStatus
import com.melox.player.settings.AppSettings
import com.melox.player.settings.PlaybackBackgroundStyle
import com.melox.player.ui.screen.playback.PlaybackBackground
import com.melox.player.ui.screen.playback.rememberPlaybackArtworkResource
import top.yukonga.miuix.kmp.basic.Card
import top.yukonga.miuix.kmp.basic.CardDefaults
import top.yukonga.miuix.kmp.basic.Icon
import top.yukonga.miuix.kmp.basic.IconButton
import top.yukonga.miuix.kmp.basic.Slider
import top.yukonga.miuix.kmp.basic.Surface
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.blur.Backdrop
import top.yukonga.miuix.kmp.blur.LayerBackdrop
import top.yukonga.miuix.kmp.blur.layerBackdrop
import top.yukonga.miuix.kmp.icon.MiuixIcons
import top.yukonga.miuix.kmp.icon.symbol.Audio
import top.yukonga.miuix.kmp.icon.symbol.Close1
import top.yukonga.miuix.kmp.icon.symbol.Playlist
import top.yukonga.miuix.kmp.symbol.toImageVector
import top.yukonga.miuix.kmp.material.GlassShadows
import top.yukonga.miuix.kmp.material.GlassShape
import top.yukonga.miuix.kmp.theme.MiuixTheme
import top.yukonga.miuix.kmp.theme.darkColorScheme
import top.yukonga.miuix.kmp.theme.lightColorScheme
import top.yukonga.miuix.kmp.upstream.glass.GlassNavigationBarDefaults
import top.yukonga.miuix.kmp.upstream.glass.glassPanel
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.launch

@Composable
fun MiniPlayer(
    state: AppUiState,
    onExpand: () -> Unit,
    onTogglePlayback: () -> Unit,
    onOpenQueue: () -> Unit,
    onPrevious: () -> Unit,
    onNext: () -> Unit,
    onCyclePlaybackMode: () -> Unit,
    showSkipButtons: Boolean,
    wideLayout: Boolean = false,
    backdrop: Backdrop? = null,
    modifier: Modifier = Modifier,
) {
    val track = state.currentTrack ?: return
    val cardHeight = if (wideLayout) 60.dp else 52.dp
    val artworkSize = if (wideLayout) 44.dp else 36.dp
    val buttonSize = if (wideLayout) 52.dp else 44.dp
    val cornerRadius = if (wideLayout) 30.dp else 26.dp
    Card(
        modifier = modifier.padding(bottom = 8.dp).height(cardHeight).fillMaxWidth().clickable(
            interactionSource = remember { MutableInteractionSource() },
            indication = null,
            onClick = onExpand,
        ).glassPanel(
            backdrop = backdrop,
            shape = GlassShape(cornerRadius),
            material = GlassNavigationBarDefaults.material(),
            stroke = GlassNavigationBarDefaults.stroke(),
            shadow = GlassShadows.Regular,
            shading = false,
            fallback = Modifier.clip(RoundedCornerShape(cornerRadius)).background(MiuixTheme.colorScheme.surfaceContainer),
        ),
        cornerRadius = cornerRadius,
        insideMargin = PaddingValues(start = 8.dp, top = 4.dp, end = 4.dp, bottom = 4.dp),
        colors = CardDefaults.defaultColors(color = androidx.compose.ui.graphics.Color.Transparent),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Row(
                modifier = Modifier.weight(1f),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                MiniPlayerArtwork(
                    track = track,
                    direction = state.trackChangeDirection,
                    modifier = Modifier.size(artworkSize),
                )
                Spacer(Modifier.width(8.dp))
                Column(Modifier.weight(1f).height(36.dp), verticalArrangement = Arrangement.Center) {
                    Text(
                        text = track.title,
                        style = MiuixTheme.textStyles.body1.copy(lineHeight = 20.sp),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    if (state.settings.showMiniPlayerLyrics) {
                        MiniPlayerLyricText(
                            state = state,
                            artist = displayArtistName(track.artist),
                            style = MiuixTheme.textStyles.footnote1.copy(lineHeight = 16.sp),
                        )
                    } else {
                        Text(
                            text = displayArtistName(track.artist),
                            style = MiuixTheme.textStyles.footnote1.copy(lineHeight = 16.sp),
                            color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
            }
            if (showSkipButtons) {
                IconButton(onClick = onCyclePlaybackMode, modifier = Modifier.size(buttonSize)) {
                    AnimatedContent(
                        targetState = state.playbackMode,
                        transitionSpec = {
                            (
                                fadeIn(tween(180, delayMillis = 130, easing = LinearOutSlowInEasing)) +
                                    scaleIn(tween(180, delayMillis = 130, easing = LinearOutSlowInEasing), initialScale = 0.6f)
                                ).togetherWith(
                                fadeOut(tween(120, delayMillis = 20, easing = LinearEasing)) +
                                    scaleOut(tween(140, easing = LinearOutSlowInEasing), targetScale = 0.5f),
                            ).using(SizeTransform(clip = false))
                        },
                        label = "miniPlaybackModeIcon",
                    ) { mode ->
                        Icon(
                            imageVector = when (mode) {
                                PlaybackMode.ORDER -> RepeatAllIcon
                                PlaybackMode.REPEAT_ONE -> RepeatOneIcon
                                PlaybackMode.RANDOM -> ShuffleIcon
                            },
                            contentDescription = when (mode) {
                                PlaybackMode.ORDER -> "顺序播放"
                                PlaybackMode.REPEAT_ONE -> "单曲循环"
                                PlaybackMode.RANDOM -> "随机播放"
                            },
                            modifier = Modifier.size(23.dp),
                            tint = MiuixTheme.colorScheme.onSurface,
                        )
                    }
                }
                TrackSkipIconButton(direction = -1, onClick = onPrevious, touchSize = buttonSize)
            }
            IconButton(onClick = onTogglePlayback, modifier = Modifier.size(buttonSize)) {
                AnimatedContent(
                    targetState = state.playback.status == PlaybackStatus.PLAYING,
                    transitionSpec = {
                        (
                            fadeIn(tween(180, delayMillis = 130, easing = LinearOutSlowInEasing)) +
                                scaleIn(tween(180, delayMillis = 130, easing = LinearOutSlowInEasing), initialScale = 0.6f)
                            ).togetherWith(
                            fadeOut(tween(120, delayMillis = 20, easing = LinearEasing)) +
                                scaleOut(tween(140, easing = LinearOutSlowInEasing), targetScale = 0.5f),
                        ).using(SizeTransform(clip = false))
                    },
                    label = "miniPlayPauseIcon",
                ) { playing ->
                    Icon(
                        imageVector = if (playing) PauseIcon else PlayIcon,
                        contentDescription = if (playing) "暂停" else "播放",
                        modifier = Modifier.size(22.dp),
                        tint = MiuixTheme.colorScheme.onSurface,
                    )
                }
            }
            if (showSkipButtons) {
                TrackSkipIconButton(direction = 1, onClick = onNext, touchSize = buttonSize)
            }
            IconButton(onClick = onOpenQueue, modifier = Modifier.size(buttonSize)) {
                Icon(
                    imageVector = MiuixIcons.Symbol.Playlist.toImageVector(),
                    contentDescription = "播放列表",
                    modifier = Modifier.size(28.dp).offset(y = (-1).dp),
                    tint = MiuixTheme.colorScheme.onSurface,
                )
            }
        }
    }
}

@Composable
fun PlayerOverlay(
    state: AppUiState,
    playerBackdrop: LayerBackdrop,
    onExitFinished: () -> Unit,
    onClose: () -> Unit,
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
    val visibleState = remember { MutableTransitionState(false) }
    visibleState.targetState = state.playerExpanded && state.currentTrack != null
    LaunchedEffect(visibleState.isIdle, visibleState.targetState) {
        if (!visibleState.targetState && visibleState.isIdle) onExitFinished()
    }
    AnimatedVisibility(
        visibleState = visibleState,
        modifier = Modifier.fillMaxSize().zIndex(20f),
        enter = fadeIn(spring(dampingRatio = Spring.DampingRatioNoBouncy, stiffness = 360f)) +
            slideInVertically(spring(dampingRatio = Spring.DampingRatioNoBouncy, stiffness = 360f)) { it },
        exit = fadeOut(tween(durationMillis = 350, delayMillis = 100, easing = LinearOutSlowInEasing)) +
            slideOutVertically(spring(dampingRatio = Spring.DampingRatioNoBouncy, stiffness = 360f)) { it },
    ) {
        FullPlayer(
            state = state,
            playerBackdrop = playerBackdrop,
            onTogglePlayback = onTogglePlayback,
            onPrevious = onPrevious,
            onNext = onNext,
            onSeek = onSeek,
            onSeekTo = onSeekTo,
            onCyclePlaybackMode = onCyclePlaybackMode,
            onOpenQueue = onOpenQueue,
            onOpenTrackActions = onOpenTrackActions,
            onOpenArtist = onOpenArtist,
            onStartSleepTimer = onStartSleepTimer,
            onCancelSleepTimer = onCancelSleepTimer,
            onSleepTimerSecondsChange = onSleepTimerSecondsChange,
            onAutoExtendSleepTimerChange = onAutoExtendSleepTimerChange,
            onVolumeChange = onVolumeChange,
            onPlaybackSpeedChange = onPlaybackSpeedChange,
            onAudioTransitionSettingsChange = onAudioTransitionSettingsChange,
            onLyricsSettingsChange = onLyricsSettingsChange,
        )
    }
}

@Composable
private fun FullPlayer(
    state: AppUiState,
    playerBackdrop: LayerBackdrop,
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
    val track = state.currentTrack ?: return
    val resource = rememberPlaybackArtworkResource(track, state.settings.playbackBackgroundStyle)
    val appDark = MiuixTheme.colorScheme.background.luminance() < 0.5f
    val backgroundDark = when (state.settings.playbackBackgroundStyle) {
        PlaybackBackgroundStyle.DYNAMIC_FLOW -> state.settings.dynamicFlowStyle.isDark(appDark, resource.artworkDark)
        PlaybackBackgroundStyle.BLURRED_ARTWORK -> true
    }
    MiuixTheme(
        colors = if (backgroundDark) darkColorScheme() else lightColorScheme(),
        textStyles = MiuixTheme.textStyles,
    ) {
        Surface(
            modifier = Modifier.fillMaxSize()
                .layerBackdrop(playerBackdrop)
                .pointerInput(Unit) {
                    awaitEachGesture { awaitFirstDown(requireUnconsumed = false) }
                },
            color = Color.Transparent,
        ) {
            Box(Modifier.fillMaxSize()) {
                PlaybackBackground(
                    track = track,
                    resource = resource,
                    style = state.settings.playbackBackgroundStyle,
                    dark = backgroundDark,
                    playbackStatus = state.playback.status,
                    modifier = Modifier.fillMaxSize(),
                )
                PlayerContent(
                    state = state,
                    onTogglePlayback = onTogglePlayback,
                    onPrevious = onPrevious,
                    onNext = onNext,
                    onSeek = onSeek,
                    onSeekTo = onSeekTo,
                    onCyclePlaybackMode = onCyclePlaybackMode,
                    onOpenQueue = onOpenQueue,
                    onOpenTrackActions = onOpenTrackActions,
                    onOpenArtist = onOpenArtist,
                    onStartSleepTimer = onStartSleepTimer,
                    onCancelSleepTimer = onCancelSleepTimer,
                    onSleepTimerSecondsChange = onSleepTimerSecondsChange,
                    onAutoExtendSleepTimerChange = onAutoExtendSleepTimerChange,
                    onVolumeChange = onVolumeChange,
                    onPlaybackSpeedChange = onPlaybackSpeedChange,
                    onAudioTransitionSettingsChange = onAudioTransitionSettingsChange,
                    onLyricsSettingsChange = onLyricsSettingsChange,
                )
            }
        }
    }
}

private class TrackSkipMotion {
    val triangle = Animatable(0f, visibilityThreshold = 0.01f)
    val bar = Animatable(0f, visibilityThreshold = 0.01f)
    val scale = Animatable(1f, visibilityThreshold = 0.001f)
    val barHeight = Animatable(1f, visibilityThreshold = 0.001f)

    suspend fun play() = coroutineScope {
        launch {
            triangle.animateTo(1f, tween(60, easing = LinearOutSlowInEasing))
            triangle.animateTo(0f, tween(300, easing = LinearOutSlowInEasing))
        }
        launch {
            bar.animateTo(1f, tween(100, delayMillis = if (bar.value == 0f) 60 else 0, easing = LinearEasing))
            bar.animateTo(0f, spring(dampingRatio = 1f, stiffness = 300f, visibilityThreshold = 0.01f))
        }
        launch {
            scale.animateTo(0.82f, tween(100, easing = FastOutSlowInEasing))
            scale.animateTo(1f, spring(dampingRatio = 1f, stiffness = 300f, visibilityThreshold = 0.001f))
        }
        launch {
            barHeight.animateTo(0.84f, tween(160, delayMillis = if (barHeight.value == 1f) 60 else 0, easing = FastOutSlowInEasing))
            barHeight.animateTo(1f, spring(dampingRatio = 1f, stiffness = 300f, visibilityThreshold = 0.001f))
        }
    }
}

@Composable
internal fun TrackSkipIconButton(
    direction: Int,
    onClick: () -> Unit,
    iconSize: androidx.compose.ui.unit.Dp = 20.dp,
    touchSize: androidx.compose.ui.unit.Dp = 44.dp,
) {
    val motion = remember { TrackSkipMotion() }
    val scope = rememberCoroutineScope()
    IconButton(
        onClick = {
            onClick()
            scope.launch { motion.play() }
        },
        modifier = Modifier.size(touchSize),
    ) {
        Box(
            Modifier.size(iconSize).graphicsLayer {
                scaleX = motion.scale.value
                scaleY = motion.scale.value
            },
        ) {
            Icon(
                imageVector = if (direction > 0) NextTrackTriangleIcon else PreviousTrackTriangleIcon,
                contentDescription = if (direction > 0) "下一首" else "上一首",
                tint = MiuixTheme.colorScheme.onSurface,
                modifier = Modifier.fillMaxSize().graphicsLayer {
                    translationX = direction * 2.662f * size.width / 24f * motion.triangle.value
                },
            )
            Icon(
                imageVector = if (direction > 0) NextTrackBarIcon else PreviousTrackBarIcon,
                contentDescription = null,
                tint = MiuixTheme.colorScheme.onSurface,
                modifier = Modifier.fillMaxSize().graphicsLayer {
                    transformOrigin = TransformOrigin(0.5f, (0.75f + 23.3972f) / 48f)
                    scaleY = motion.barHeight.value
                    translationX = direction * 7.372f * size.width / 24f * motion.bar.value
                },
            )
        }
    }
}
