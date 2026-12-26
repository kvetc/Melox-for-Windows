// SPDX-License-Identifier: Apache-2.0
package com.melox.player.ui.screen.playback

import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.unit.TextUnit
import com.melox.player.model.LyricLine
import com.melox.player.model.LyricWord
import kotlin.math.abs
import kotlin.math.exp

internal fun compactLyricSingleLine(line: LyricLine): LyricLine {
    fun String.hasBreak() = '\n' in this || '\r' in this
    fun LyricWord.hasBreak() = text.hasBreak() || ruby.any { it.text.hasBreak() }
    if (line.text?.hasBreak() != true && line.words.none { it.hasBreak() } &&
        line.romanizations.none { it.text.hasBreak() || it.words.any { word -> word.hasBreak() } }
    ) return line
    fun String.singleLine(preserveOffsets: Boolean = false) =
        replace("\r\n", if (preserveOffsets) "\u200B " else " ").replace('\r', ' ').replace('\n', ' ')
    fun LyricWord.singleLine() = copy(
        text = text.singleLine(preserveOffsets = line.readings.isNotEmpty()),
        ruby = ruby.map { it.copy(text = it.text.singleLine()) },
    )
    return line.copy(
        text = line.text?.singleLine(preserveOffsets = line.readings.isNotEmpty()),
        words = line.words.map { it.singleLine() },
        romanizations = line.romanizations.map { track ->
            track.copy(text = track.text.singleLine(), words = track.words.map { it.singleLine() })
        },
    )
}

internal fun compactLyricScrollTarget(
    viewportWidth: Float,
    textWidth: Float,
    cursorX: Float,
    centered: Boolean,
    endPaddingPx: Float = 0f,
): Float = if (textWidth > viewportWidth) {
    (viewportWidth / 2f - cursorX).coerceIn(viewportWidth - textWidth - endPaddingPx.coerceAtLeast(0f), 0f)
} else if (centered) {
    (viewportWidth - textWidth) / 2f
} else {
    0f
}

internal class CompactLyricScroll {
    private var offset = Float.NaN
    private var positionMs = 0L
    private var viewportWidth = Float.NaN
    private var textWidth = Float.NaN
    var isSettling = false
        private set

    fun update(target: Float, positionMs: Long, viewportWidth: Float, textWidth: Float,
        smooth: Boolean = true, settleAtSubpixel: Boolean = false,
    ): Float {
        val elapsed = positionMs - this.positionMs
        val sameGeometry = abs(this.viewportWidth - viewportWidth) < 0.5f &&
            abs(this.textWidth - textWidth) < 0.5f
        val previousOffset = offset
        offset = if (smooth && offset.isFinite() && sameGeometry && elapsed == 0L) {
            offset
        } else if (smooth && offset.isFinite() && sameGeometry && elapsed in 1..1_000) {
            offset + (target - offset) * (1f - exp(-elapsed / 250f))
        } else {
            target
        }
        if (settleAtSubpixel && (abs(offset - target) < 0.001f || elapsed > 0L && offset == previousOffset)) {
            offset = target
        }
        isSettling = offset != target
        this.positionMs = positionMs
        this.viewportWidth = viewportWidth
        this.textWidth = textWidth
        return offset
    }
}

internal fun compactLyricLineHeight(style: TextStyle): TextUnit =
    if (style.lineHeight == TextUnit.Unspecified) style.fontSize * 1.4f else style.lineHeight
