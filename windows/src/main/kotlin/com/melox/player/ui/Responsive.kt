package com.melox.player.ui

import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

fun isMiuixWideLayout(windowWidth: Dp, windowHeight: Dp): Boolean {
    if (windowWidth <= 0.dp) return false
    val heightToWidthRatio = windowHeight.value / windowWidth.value
    return windowWidth >= 840.dp || (windowWidth >= 600.dp && heightToWidthRatio < 1.2f)
}

fun isPlayerWideLayout(windowWidth: Dp, windowHeight: Dp): Boolean {
    if (windowWidth <= 0.dp) return false
    val heightToWidthRatio = windowHeight.value / windowWidth.value
    return windowWidth >= 1_020.dp || (windowWidth >= 780.dp && heightToWidthRatio < 1.2f)
}

fun responsiveGridColumnCount(
    availableWidth: Dp,
    minimumCellWidth: Dp = 160.dp,
    minimumColumns: Int = 2,
    maximumColumns: Int = 6,
): Int {
    val spacing = 12.dp
    val contentWidth = availableWidth.coerceAtLeast(0.dp)
    val measuredColumns = ((contentWidth + spacing) / (minimumCellWidth + spacing)).toInt()
    return measuredColumns.coerceIn(minimumColumns, maximumColumns)
}
