package com.melox.player.model

enum class AudioQuality(val label: String) {
    RAW("RAW"),
    HI_RES("Hi-Res"),
    SQ("SQ"),
    HQ("HQ"),
}

fun Track.resolveAudioQuality(): AudioQuality? {
    val extension = path.fileName.toString().substringAfterLast('.', "").lowercase()
    val isLossless = extension in losslessExtensions
    return when {
        isLossless && bitDepth?.let { it >= 32 } == true && sampleRateHz?.let { it >= 192_000 } == true -> AudioQuality.RAW
        isLossless && bitDepth?.let { it >= 24 } == true && sampleRateHz?.let { it >= 44_100 } == true -> AudioQuality.HI_RES
        isLossless -> AudioQuality.SQ
        bitrateBitsPerSecond?.let { it >= 320_000 } == true -> AudioQuality.HQ
        else -> null
    }
}

private val losslessExtensions = setOf("aif", "aiff", "ape", "flac", "wav", "wave")
