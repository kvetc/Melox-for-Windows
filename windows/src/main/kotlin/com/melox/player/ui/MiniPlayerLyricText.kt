package com.melox.player.ui

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.tween
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import com.melox.player.AppUiState
import com.melox.player.model.LyricsUiState
import com.melox.player.model.PlaybackUiState
import com.melox.player.model.hasDetailedWordTiming
import com.melox.player.playback.PlaybackStatus
import com.melox.player.ui.screen.playback.CompactLyricCacheScope
import com.melox.player.ui.screen.playback.CompactTimedLyricLine
import com.melox.player.ui.screen.playback.compactLyricIndexAtPosition
import com.melox.player.ui.screen.playback.rememberSmoothLyricTimeProvider
import java.util.Locale
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.theme.MiuixTheme

@Composable
fun MiniPlayerLyricText(
    state: AppUiState,
    artist: String,
    style: TextStyle,
    modifier: Modifier = Modifier,
    showTranslation: Boolean = false,
    showArtistFallback: Boolean = true,
) {
    val trackId = state.currentTrack?.id
    val document = (state.lyrics as? LyricsUiState.Available)
        ?.takeIf { it.mediaId != null && it.mediaId == trackId }
        ?.document
    val lines = remember(document) {
        document?.lines.orEmpty().filter { !it.isBackground && it.displayText.isNotBlank() }
    }
    val playbackSample = remember(state) {
        {
            PlaybackUiState(
                positionMs = state.playback.positionMs,
                positionUpdateElapsedRealtimeMs = state.positionUpdateElapsedRealtimeMs,
                playbackIteration = state.playbackIteration,
                positionDiscontinuityRevision = state.positionDiscontinuityRevision,
                isPlaying = state.playback.status == PlaybackStatus.PLAYING,
                playbackSpeed = state.settings.playbackSpeed,
            )
        }
    }
    val time = if (document != null) {
        rememberSmoothLyricTimeProvider(
            document = document,
            positionMs = { state.playback.positionMs },
            positionUpdateElapsedRealtimeMs = { state.positionUpdateElapsedRealtimeMs },
            playbackIteration = state.playbackIteration,
            playbackSpeed = state.settings.playbackSpeed,
            isPlaying = state.playback.status == PlaybackStatus.PLAYING,
            active = LocalWindowRenderActive.current && (!state.playerExpanded || showTranslation),
            positionDiscontinuityRevision = state.positionDiscontinuityRevision,
            seekRequestKey = 0,
            lineMode = state.settings.lyricAnimationMode,
            advance = state.settings.lyricAdvanceEnabled,
            documentHasTimedWords = document.lines.any { it.words.isNotEmpty() },
            playbackSample = playbackSample,
        )
    } else {
        { 0L }
    }
    val displayStarts = remember(document, state.settings.lyricAdvanceEnabled) {
        document?.lines?.mapIndexedNotNull { index, line ->
            if (line.isBackground || line.displayText.isBlank()) null
            else document.displayStartTimeMs(index, state.settings.lyricAdvanceEnabled)
        }?.toLongArray()
    }
    val index = compactLyricIndexAtPosition(lines, time(), displayStarts)
    CompactLyricCacheScope(null) {
        AnimatedContent(
            targetState = lines.getOrNull(index),
            modifier = modifier.fillMaxWidth(),
            transitionSpec = {
                slideInVertically(tween(500)) { it } togetherWith
                    slideOutVertically(tween(500)) { -it }
            },
            label = "miniLyricHandoff",
        ) { line ->
            if (line == null && showArtistFallback) {
                Text(
                    text = artist,
                    modifier = Modifier.fillMaxWidth(),
                    style = style,
                    color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            } else if (line != null) {
                val translation = if (showTranslation && state.settings.showLyricsTranslation) {
                    line.translationFor(state.settings.lyricsTranslationLanguage, Locale.getDefault().toLanguageTag())
                } else {
                    null
                }
                Column(Modifier.fillMaxWidth()) {
                    CompactTimedLyricLine(
                        line = line,
                        style = style,
                        color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                        currentTimeProvider = time,
                        animationMode = state.settings.lyricAnimationMode,
                        documentHasTimedWords = document?.lines?.any { it.words.isNotEmpty() } == true,
                        hasDetailedWordTiming = document?.hasDetailedWordTiming(line, state.settings.lyricAnimationMode) == true,
                        modifier = Modifier.fillMaxWidth(),
                        resetKey = state.playbackIteration to state.positionDiscontinuityRevision,
                    )
                    if (!translation.isNullOrBlank()) {
                        Text(
                            text = translation,
                            modifier = Modifier.fillMaxWidth(),
                            style = MiuixTheme.textStyles.footnote1,
                            color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                            textAlign = TextAlign.Start,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
            }
        }
    }
}
