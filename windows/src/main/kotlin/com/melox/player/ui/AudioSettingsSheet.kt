package com.melox.player.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.melox.player.settings.normalizePlaybackSpeed
import java.util.Locale
import kotlin.math.roundToInt
import top.yukonga.miuix.kmp.basic.Icon
import top.yukonga.miuix.kmp.glass.GlassCard
import top.yukonga.miuix.kmp.icon.MiuixIcons
import top.yukonga.miuix.kmp.icon.symbol.Close1
import top.yukonga.miuix.kmp.symbol.toImageVector

@Composable
fun AudioSettingsSheet(
    show: Boolean,
    volume: Int,
    playbackSpeed: Float,
    onDismiss: () -> Unit,
    onVolumeChange: (Int) -> Unit,
    onPlaybackSpeedChange: (Float) -> Unit,
    audioTransitionContent: @Composable () -> Unit,
) {
    val scrollState = rememberScrollState()
    OverlayBottomSheet(
        show = show,
        title = "音频效果",
        startAction = {
            BottomSheetHeaderButton(onClick = onDismiss, progressiveHeader = true) {
                Icon(MiuixIcons.Symbol.Close1.toImageVector(), "关闭", modifier = Modifier.size(28.dp))
            }
        },
        onDismissRequest = onDismiss,
        defaultWindowInsetsPadding = false,
        scrollOffset = { scrollState.value.toFloat() },
    ) { headerPadding ->
        Column(
            modifier = Modifier.fillMaxWidth()
                .verticalScroll(scrollState)
                .padding(headerPadding)
                .padding(bottom = 16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            GlassCard(modifier = Modifier.fillMaxWidth()) {
                SettingsSliderPreference(
                    title = "媒体音量",
                    value = volume.toFloat(),
                    valueText = "$volume%",
                    valueRange = 0f..100f,
                    onValueChange = { onVolumeChange(it.roundToInt()) },
                )
            }
            GlassCard(modifier = Modifier.fillMaxWidth()) {
                SettingsSliderPreference(
                    title = "播放速度",
                    value = playbackSpeed,
                    valueText = String.format(Locale.ROOT, "×%.2f", playbackSpeed),
                    valueRange = 0.25f..3f,
                    steps = 54,
                    onValueChange = { onPlaybackSpeedChange(normalizePlaybackSpeed(it)) },
                    onTitleClick = { if (playbackSpeed != 1f) onPlaybackSpeedChange(1f) },
                )
            }
            GlassCard(modifier = Modifier.fillMaxWidth()) {
                audioTransitionContent()
            }
        }
    }
}
