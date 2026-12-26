package com.melox.player.model

enum class LyricsTranslationLanguage { AUTO, CHINESE, ENGLISH, ALL }

enum class LyricsSourcePriority { EMBEDDED, SIDECAR }

enum class LyricsFormatPriority(val format: LyricsFormat) {
    LRC(LyricsFormat.LRC),
    TTML(LyricsFormat.TTML),
}

enum class LyricAnimationMode {
    CURRENT_LINE,
    EXTEND_TO_ALL,
    ALWAYS,
    NEVER,
    ;

    fun usesWordAnimation(lineHasTimedWords: Boolean, documentHasTimedWords: Boolean): Boolean =
        when (this) {
            CURRENT_LINE -> lineHasTimedWords
            EXTEND_TO_ALL -> documentHasTimedWords
            ALWAYS -> true
            NEVER -> false
        }
}
