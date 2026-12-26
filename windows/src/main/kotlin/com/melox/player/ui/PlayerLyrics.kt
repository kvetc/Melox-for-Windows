package com.melox.player.ui

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import com.melox.player.AppUiState
import com.melox.player.model.LyricsUiState
import com.melox.player.playback.PlaybackStatus
import com.melox.player.settings.effectiveLyricSizeSp
import com.melox.player.ui.screen.playback.LocalLongNoteGlowEnabled
import com.melox.player.ui.screen.playback.LyricsView
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.text.font.FontWeight
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.theme.MiuixTheme
import kotlin.math.abs

@Composable
fun PlayerLyrics(
    state: AppUiState,
    contentWidth: Dp,
    onSeek: (Long) -> Unit,
    centerOffsetY: Dp = 0.dp,
    narrowViewport: Boolean = false,
    modifier: Modifier = Modifier,
) {
    val trackId = state.currentTrack?.id ?: return
    val lyricFontScale = effectiveLyricSizeSp(
        state.settings,
        LocalWindowInfo.current.containerDpSize.width.value,
    ) / 24f
    val document = (state.lyrics as? LyricsUiState.Available)
        ?.takeIf { it.mediaId == trackId }
        ?.document
    if (document == null) {
        if (state.lyrics is LyricsUiState.Unavailable) {
            Box(modifier.fillMaxSize(), contentAlignment = androidx.compose.ui.Alignment.Center) {
                Text(
                    text = "暂无歌词",
                    modifier = Modifier.width(contentWidth).offset(y = centerOffsetY),
                    style = MiuixTheme.textStyles.title3.copy(
                        fontSize = (24f * lyricFontScale).sp,
                        lineHeight = (28f * lyricFontScale).sp,
                    ),
                    fontWeight = FontWeight(state.settings.lyricFontWeight),
                    color = MiuixTheme.colorScheme.onSurface.copy(alpha = 0.72f),
                )
            }
        }
        return
    }
    var seekRequestKey by remember(document) { mutableIntStateOf(0) }
    var seekPositionMs by remember(document) { mutableLongStateOf(0L) }
    LaunchedEffect(seekRequestKey, state.playback.positionMs, state.positionDiscontinuityRevision) {
        if (seekRequestKey != 0 && abs(state.playback.positionMs - seekPositionMs) <= 500L) {
            seekRequestKey = 0
        }
    }
    CompositionLocalProvider(LocalLongNoteGlowEnabled provides state.settings.lyricLongNoteGlowEnabled) {
        LyricsView(
            document = document,
            positionMs = { state.playback.positionMs },
            positionUpdateElapsedRealtimeMs = { state.positionUpdateElapsedRealtimeMs },
            playbackIteration = state.playbackIteration,
            playbackSpeed = state.settings.playbackSpeed,
            previewPositionMs = { null },
            isPlaying = state.playback.status == PlaybackStatus.PLAYING,
            onSeek = { position ->
                seekPositionMs = position
                seekRequestKey++
                onSeek(position)
            },
            contentWidth = contentWidth,
            lyricFontScale = lyricFontScale,
            lyricFontWeight = state.settings.lyricFontWeight,
            lyricAnimationMode = state.settings.lyricAnimationMode,
            lyricBlurEnabled = state.settings.lyricBlurEnabled,
            lyricAdvanceEnabled = state.settings.lyricAdvanceEnabled,
            centerLyrics = false,
            centerOffsetY = centerOffsetY,
            showLyricsTranslation = state.settings.showLyricsTranslation,
            showBottomFade = true,
            resumeFollowRequestKey = 0,
            seekRequestKey = seekRequestKey,
            seekPositionMs = seekPositionMs,
            emphasisColor = top.yukonga.miuix.kmp.theme.MiuixTheme.colorScheme.onSurface,
            modifier = modifier.fillMaxSize().then(
                if (narrowViewport) Modifier.narrowLyricViewportMask() else Modifier,
            ),
            applyEdgeFade = !narrowViewport,
            playerActive = state.playerExpanded && LocalWindowRenderActive.current,
            positionDiscontinuityRevision = state.positionDiscontinuityRevision,
            showLyricsRomanization = state.settings.showLyricsRomanization,
            lyricsTranslationLanguage = state.settings.lyricsTranslationLanguage,
        )
    }
}

private fun Modifier.narrowLyricViewportMask(): Modifier = graphicsLayer {
    compositingStrategy = CompositingStrategy.Offscreen
}.drawWithCache {
    val top = (WindowCaptionHeight + 81.dp).toPx().coerceIn(0f, size.height)
    val fadeEnd = (top + 100.dp.toPx()).coerceAtMost(size.height)
    val mask = Brush.verticalGradient(
        0f to Color.Transparent,
        (top / size.height.coerceAtLeast(1f)) to Color.Transparent,
        (fadeEnd / size.height.coerceAtLeast(1f)) to Color.Black,
        1f to Color.Black,
    )
    onDrawWithContent {
        drawContent()
        drawRect(mask, blendMode = BlendMode.DstIn)
    }
}
