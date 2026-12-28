package com.melox.player.playback

import java.io.Closeable
import java.nio.file.Path
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlin.math.pow

enum class PlaybackStatus { IDLE, PLAYING, PAUSED, ENDED, ERROR }

data class PlaybackSnapshot(
    val status: PlaybackStatus = PlaybackStatus.IDLE,
    val positionMs: Long = 0L,
    val durationMs: Long = 0L,
    val volume: Int = 80,
    val error: String? = null,
    val smartTransitionId: Long = 0L,
    val transitionInProgress: Boolean = false,
)

interface AudioPlayer : Closeable {
    val state: StateFlow<PlaybackSnapshot>
    fun play(path: Path)
    fun play(path: Path, startPositionMs: Long, gainMultiplier: Float) {
        play(path)
        if (startPositionMs > 0L) seekTo(startPositionMs)
    }
    fun crossfadeTo(path: Path, durationSeconds: Int, gainMultiplier: Float) {
        play(path, 0L, gainMultiplier)
    }
    fun prepareSmartTransition(path: Path, plan: SmartAutoMixPlan) = Unit
    fun smartTransitionTo(
        path: Path,
        plan: SmartAutoMixPlan,
        durationMs: Long,
        gainMultiplier: Float,
        publishSmartTransition: Boolean,
        onHandoff: () -> Unit = {},
    ) {
        onHandoff()
        play(path, plan.incomingStartMs, gainMultiplier)
    }
    fun cancelTransition() = Unit
    fun togglePause()
    fun stop()
    fun seekTo(positionMs: Long)
    fun setVolume(volume: Int)
    fun setPlaybackSpeed(speed: Float) = Unit
    fun setPauseFadeEnabled(enabled: Boolean) = Unit
}

internal fun replayGainMultiplier(decibels: Double?): Float = decibels
    ?.let { 10.0.pow(it / 20.0).toFloat() }
    ?.takeIf { it.isFinite() && it > 0f }
    ?: 1f

class UnavailableAudioPlayer(cause: Throwable) : AudioPlayer {
    private val message = cause.message ?: "播放引擎初始化失败"
    private val mutableState = MutableStateFlow(PlaybackSnapshot(status = PlaybackStatus.ERROR, error = message))
    override val state = mutableState.asStateFlow()

    override fun play(path: Path) {
        mutableState.value = mutableState.value.copy(status = PlaybackStatus.ERROR, error = message)
    }

    override fun togglePause() = Unit
    override fun stop() = Unit
    override fun seekTo(positionMs: Long) = Unit
    override fun setVolume(volume: Int) {
        mutableState.value = mutableState.value.copy(volume = volume.coerceIn(0, 100))
    }

    override fun close() = Unit
}
