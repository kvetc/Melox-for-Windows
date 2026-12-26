package com.melox.player.ui

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.layout.boundsInWindow
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.melox.player.AppUiState
import com.melox.player.model.LyricAnimationMode
import com.melox.player.model.LyricsTranslationLanguage
import com.melox.player.settings.AppSettings
import com.melox.player.settings.effectiveLyricSizeSp
import kotlin.math.roundToInt
import top.yukonga.miuix.kmp.basic.BasicComponent
import top.yukonga.miuix.kmp.basic.DropdownArrowEndAction
import top.yukonga.miuix.kmp.basic.Icon
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.glass.GlassCard
import top.yukonga.miuix.kmp.glass.glassPopupAnchorValue
import top.yukonga.miuix.kmp.glass.rememberGlassPopupAnchor
import top.yukonga.miuix.kmp.icon.MiuixIcons
import top.yukonga.miuix.kmp.icon.symbol.Close1
import top.yukonga.miuix.kmp.preference.SwitchPreference
import top.yukonga.miuix.kmp.symbol.toImageVector
import top.yukonga.miuix.kmp.theme.MiuixTheme

internal fun lyricAnimationModeTitle(mode: LyricAnimationMode): String = when (mode) {
    LyricAnimationMode.CURRENT_LINE -> "仅当前行"
    LyricAnimationMode.EXTEND_TO_ALL -> "扩展至全部"
    LyricAnimationMode.ALWAYS -> "始终"
    LyricAnimationMode.NEVER -> "从不"
}

internal fun lyricTranslationLanguageTitle(language: LyricsTranslationLanguage): String = when (language) {
    LyricsTranslationLanguage.AUTO -> "跟随系统"
    LyricsTranslationLanguage.CHINESE -> "中文"
    LyricsTranslationLanguage.ENGLISH -> "英文"
    LyricsTranslationLanguage.ALL -> "全部"
}

@Composable
internal fun LyricsSettingDropdown(
    title: String,
    entries: List<String>,
    selectedIndex: Int,
    onSelected: (Int) -> Unit,
    enabled: Boolean = true,
) {
    var expanded by remember { mutableStateOf(false) }
    var anchorBounds by remember { mutableStateOf(Rect.Zero) }
    val anchor = rememberGlassPopupAnchor()
    val actionColor = MiuixTheme.colorScheme.onSurfaceVariantActions
    BasicComponent(
        title = title,
        enabled = enabled,
        endActions = {
            Row(
                modifier = Modifier.onGloballyPositioned { anchorBounds = it.boundsInWindow() }
                    .glassPopupAnchorValue(anchor),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    entries.getOrElse(selectedIndex) { "" },
                    modifier = Modifier.padding(end = 8.dp).weight(1f, fill = false),
                    color = actionColor,
                    style = MiuixTheme.textStyles.body2,
                    textAlign = TextAlign.End,
                )
                DropdownArrowEndAction(actionColor)
            }
        },
        role = Role.DropdownList,
        onClick = { expanded = true },
    )
    GlassDropdownMenu(
        show = expanded,
        anchorBounds = anchorBounds,
        entries = entries.mapIndexed { index, entry ->
            GlassMenuEntry(
                text = entry,
                selected = index == selectedIndex,
                onClick = {
                    onSelected(index)
                    expanded = false
                },
            )
        },
        onDismiss = { expanded = false },
        anchor = anchor,
    )
}

@Composable
private fun LyricsPreferenceCard(
    usePageMaterial: Boolean,
    content: @Composable ColumnScope.() -> Unit,
) {
    if (usePageMaterial) {
        top.yukonga.miuix.kmp.basic.Card(Modifier.fillMaxWidth(), content = content)
    } else {
        GlassCard(Modifier.fillMaxWidth(), content = content)
    }
}

@Composable
internal fun LyricsDisplayPreferences(
    state: AppUiState,
    onSettingsChange: (AppSettings) -> Unit,
    includeArtworkSize: Boolean = false,
    modifier: Modifier = Modifier,
    usePageMaterial: Boolean = false,
) {
    val settings = state.settings
    val lyricSizeSp = effectiveLyricSizeSp(settings, LocalWindowInfo.current.containerDpSize.width.value)
    Column(modifier = modifier, verticalArrangement = Arrangement.spacedBy(12.dp)) {
        LyricsPreferenceCard(usePageMaterial) {
            SwitchPreference(
                title = "自动调整歌词大小",
                checked = settings.autoLyricSize,
                onCheckedChange = { onSettingsChange(settings.copy(autoLyricSize = it)) },
            )
            AnimatedVisibility(visible = !settings.autoLyricSize) {
                SettingsSliderPreference(
                    title = "歌词大小",
                    value = lyricSizeSp.toFloat(),
                    valueText = "$lyricSizeSp sp",
                    valueRange = 24f..64f,
                    steps = 39,
                    onValueChange = { onSettingsChange(settings.copy(lyricFontScale = it / 24f)) },
                )
            }
            SettingsSliderPreference(
                title = "歌词字重",
                value = settings.lyricFontWeight.toFloat(),
                valueText = settings.lyricFontWeight.toString(),
                valueRange = 100f..900f,
                steps = 7,
                onValueChange = { onSettingsChange(settings.copy(lyricFontWeight = it.roundToInt())) },
            )
            SwitchPreference(
                title = "歌词模糊",
                summary = "模糊非当前歌词",
                checked = settings.lyricBlurEnabled,
                onCheckedChange = { onSettingsChange(settings.copy(lyricBlurEnabled = it)) },
            )
            SwitchPreference(
                title = "长音辉光",
                summary = "长音时显示辉光、放大和抬升效果",
                checked = settings.lyricLongNoteGlowEnabled,
                onCheckedChange = { onSettingsChange(settings.copy(lyricLongNoteGlowEnabled = it)) },
            )
            if (includeArtworkSize) {
                SettingsSliderPreference(
                    title = "迷你歌词字号",
                    value = settings.artworkLyricTextSizeSp.toFloat(),
                    valueText = "${settings.artworkLyricTextSizeSp} sp",
                    valueRange = 12f..24f,
                    steps = 11,
                    onValueChange = { onSettingsChange(settings.copy(artworkLyricTextSizeSp = it.roundToInt())) },
                )
            }
        }
        LyricsPreferenceCard(usePageMaterial) {
            LyricsSettingDropdown(
                title = "逐字歌词动画",
                entries = LyricAnimationMode.entries.map(::lyricAnimationModeTitle),
                selectedIndex = LyricAnimationMode.entries.indexOf(settings.lyricAnimationMode),
                onSelected = { index ->
                    onSettingsChange(settings.copy(lyricAnimationMode = LyricAnimationMode.entries[index]))
                },
            )
            AnimatedVisibility(settings.lyricAnimationMode != LyricAnimationMode.NEVER) {
                SwitchPreference(
                    title = "提前换行",
                    summary = "逐字歌词最多提前2秒切换至下一行，逐字动画保持原时序（多主唱歌词不受影响）",
                    checked = settings.lyricAdvanceEnabled,
                    onCheckedChange = { onSettingsChange(settings.copy(lyricAdvanceEnabled = it)) },
                )
            }
        }
    }
}

@Composable
fun LyricsSettingsSheet(
    show: Boolean,
    state: AppUiState,
    onSettingsChange: (AppSettings) -> Unit,
    onDismiss: () -> Unit,
) {
    val scrollState = rememberScrollState()
    OverlayBottomSheet(
        show = show,
        title = "歌词设置",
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
        ) {
            LyricsDisplayPreferences(state, onSettingsChange)
        }
    }
}
