package com.melox.player.playback

enum class PlaybackMode {
    ORDER,
    REPEAT_ONE,
    RANDOM,
}

fun nextPlaybackMode(mode: PlaybackMode): PlaybackMode = when (mode) {
    PlaybackMode.ORDER -> PlaybackMode.REPEAT_ONE
    PlaybackMode.REPEAT_ONE -> PlaybackMode.RANDOM
    PlaybackMode.RANDOM -> PlaybackMode.ORDER
}
