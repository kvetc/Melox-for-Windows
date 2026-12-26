package com.melox.player.model

data class PlaybackUiState(
    val positionMs: Long = 0L,
    val positionUpdateElapsedRealtimeMs: Long = 0L,
    val playbackIteration: Long = 0L,
    val positionDiscontinuityRevision: Long = 0L,
    val isPlaying: Boolean = false,
    val playbackSpeed: Float = 1f,
    val positionAdvancingOverride: Boolean? = null,
    val positionSpeedOverride: Float? = null,
) {
    val isPlaybackPositionAdvancing: Boolean
        get() = positionAdvancingOverride ?: isPlaying

    val playbackPositionSpeed: Float
        get() = positionSpeedOverride ?: playbackSpeed
}
