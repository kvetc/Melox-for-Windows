// SPDX-License-Identifier: Apache-2.0
package com.melox.player.ui.screen.playback

import androidx.compose.runtime.mutableStateMapOf
import com.melox.player.model.LyricLine

internal fun compactLyricIndexAtPosition(
    lines: List<LyricLine>, positionMs: Long, displayStarts: LongArray? = null,
): Int {
    var low = 0
    var high = lines.lastIndex
    var index = -1
    while (low <= high) {
        val middle = (low + high).ushr(1)
        if ((displayStarts?.get(middle) ?: lines[middle].startTimeMs) <= positionMs) {
            index = middle
            low = middle + 1
        } else {
            high = middle - 1
        }
    }
    return index
}

internal class MiniLyricFrameDemand(
    private val lines: List<LyricLine>,
    private val displayStarts: LongArray? = null,
) {
    private val rows = mutableStateMapOf<Any, Long>()

    fun update(row: Any, deadline: Long) {
        if (rows[row] != deadline) rows[row] = deadline
    }

    fun remove(row: Any) {
        rows.remove(row)
    }

    fun nextDeadline(playbackPosition: () -> Long): Long {
        val redraw = rows.values.minOrNull() ?: Long.MAX_VALUE
        if (redraw == 0L) return 0L
        val positionMs = playbackPosition()
        if (redraw <= positionMs) return 0L
        val lineIndex = compactLyricIndexAtPosition(lines, positionMs, displayStarts)
        val nextStart = displayStarts?.getOrNull(lineIndex + 1)
            ?: lines.getOrNull(lineIndex + 1)?.startTimeMs
        return minOf(redraw, nextStart ?: Long.MAX_VALUE)
    }
}
