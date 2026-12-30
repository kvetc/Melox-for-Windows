package com.melox.player.ui

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.melox.player.AppController
import com.melox.player.AppUiState
import com.melox.player.SettingsPage
import com.melox.player.model.LyricsFormatPriority
import com.melox.player.model.LyricsSourcePriority
import com.melox.player.model.LyricsTranslationLanguage
import com.melox.player.settings.DesktopLyricsAlignment
import com.melox.player.settings.DesktopLyricsCardStyle
import com.melox.player.settings.DesktopLyricsSecondaryContent
import com.melox.player.settings.DesktopLyricsSettings
import kotlin.math.roundToInt
import top.yukonga.miuix.kmp.basic.Button
import top.yukonga.miuix.kmp.basic.ButtonDefaults
import top.yukonga.miuix.kmp.basic.Card
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.preference.ArrowPreference
import top.yukonga.miuix.kmp.preference.SwitchPreference
import top.yukonga.miuix.kmp.theme.MiuixTheme

@Composable
private fun LyricsGroupTitle(text: String, modifier: Modifier = Modifier) {
    Text(
        text = text,
        modifier = modifier.padding(horizontal = 28.dp, vertical = 8.dp),
        style = MiuixTheme.textStyles.subtitle.copy(fontWeight = FontWeight.SemiBold),
        color = MiuixTheme.colorScheme.onBackgroundVariant,
    )
}

@Composable
fun LyricsSettingsPage(controller: AppController, state: AppUiState, wide: Boolean) {
    SettingsPageFrame(controller, state, wide, SettingsPage.LYRICS) {
        LazyColumn(
            state = LocalSettingsListState.current ?: androidx.compose.foundation.lazy.rememberLazyListState(),
            contentPadding = PaddingValues(top = 12.dp, bottom = 160.dp).withPageTopPadding(),
        ) {
            item { LyricsGroupTitle("歌词来源") }
            item {
                Card(Modifier.fillMaxWidth().padding(horizontal = 16.dp)) {
                    LyricsSettingDropdown(
                        title = "歌词来源优先级",
                        entries = listOf("内嵌歌词", "外部歌词文件"),
                        selectedIndex = if (state.settings.lyricsSourcePriority == LyricsSourcePriority.EMBEDDED) 0 else 1,
                        onSelected = { index ->
                            controller.setLyricsSourcePriority(
                                if (index == 0) LyricsSourcePriority.EMBEDDED else LyricsSourcePriority.SIDECAR,
                            )
                        },
                    )
                    LyricsSettingDropdown(
                        title = "歌词格式优先级",
                        entries = listOf("LRC", "TTML"),
                        selectedIndex = if (state.settings.lyricsFormatPriority == LyricsFormatPriority.LRC) 0 else 1,
                        onSelected = { index ->
                            controller.setLyricsFormatPriority(
                                if (index == 0) LyricsFormatPriority.LRC else LyricsFormatPriority.TTML,
                            )
                        },
                    )
                }
            }
            item { LyricsGroupTitle("歌词显示", Modifier.padding(top = 12.dp)) }
            item {
                Card(Modifier.fillMaxWidth().padding(horizontal = 16.dp)) {
                    ArrowPreference(
                        title = "歌词界面",
                        onClick = { controller.openSettingsPage(SettingsPage.LYRICS_INTERFACE) },
                    )
                    ArrowPreference(
                        title = "桌面歌词",
                        onClick = { controller.openSettingsPage(SettingsPage.DESKTOP_LYRICS) },
                    )
                    SwitchPreference(
                        title = "播放栏歌词",
                        checked = state.settings.showMiniPlayerLyrics,
                        onCheckedChange = {
                            controller.updateSettings(state.settings.copy(showMiniPlayerLyrics = it))
                        },
                    )
                    SwitchPreference(
                        title = "封面页迷你歌词",
                        summary = "仅窄窗口时显示",
                        checked = state.settings.showArtworkLyrics,
                        onCheckedChange = {
                            controller.updateSettings(state.settings.copy(showArtworkLyrics = it))
                        },
                    )
                    AnimatedVisibility(state.settings.showArtworkLyrics) {
                        SettingsSliderPreference(
                            title = "迷你歌词字号",
                            value = state.settings.artworkLyricTextSizeSp.toFloat(),
                            valueText = "${state.settings.artworkLyricTextSizeSp} sp",
                            valueRange = 12f..24f,
                            steps = 11,
                            onValueChange = {
                                controller.updateSettings(
                                    state.settings.copy(artworkLyricTextSizeSp = it.roundToInt()),
                                )
                            },
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun LyricsInterfaceSettingsPage(controller: AppController, state: AppUiState, wide: Boolean) {
    SettingsPageFrame(controller, state, wide, SettingsPage.LYRICS_INTERFACE) {
        LazyColumn(
            state = LocalSettingsListState.current ?: androidx.compose.foundation.lazy.rememberLazyListState(),
            contentPadding = PaddingValues(top = 12.dp, bottom = 160.dp).withPageTopPadding(),
        ) {
            item { LyricsGroupTitle("歌词界面") }
            item {
                LyricsDisplayPreferences(
                    state = state,
                    onSettingsChange = controller::updateSettings,
                    modifier = Modifier.padding(horizontal = 16.dp),
                    usePageMaterial = true,
                )
            }
            item { LyricsGroupTitle("歌词翻译", Modifier.padding(top = 12.dp)) }
            item {
                Card(Modifier.fillMaxWidth().padding(horizontal = 16.dp)) {
                    SwitchPreference(
                        title = "歌词翻译",
                        checked = state.settings.showLyricsTranslation,
                        onCheckedChange = {
                            controller.updateSettings(state.settings.copy(showLyricsTranslation = it))
                        },
                    )
                    SwitchPreference(
                        title = "显示罗马音",
                        summary = "显示歌词来源的罗马音",
                        checked = state.settings.showLyricsRomanization,
                        onCheckedChange = {
                            controller.updateSettings(state.settings.copy(showLyricsRomanization = it))
                        },
                    )
                    LyricsSettingDropdown(
                        title = "翻译语言",
                        entries = LyricsTranslationLanguage.entries.map(::lyricTranslationLanguageTitle),
                        selectedIndex = LyricsTranslationLanguage.entries.indexOf(state.settings.lyricsTranslationLanguage),
                        enabled = state.settings.showLyricsTranslation,
                        onSelected = { index ->
                            controller.updateSettings(
                                state.settings.copy(
                                    lyricsTranslationLanguage = LyricsTranslationLanguage.entries[index],
                                ),
                            )
                        },
                    )
                }
            }
        }
    }
}


@Composable
private fun DesktopLyricsGroupTitle(visible: Boolean, text: String) {
    AnimatedVisibility(
        visible = visible,
        enter = fadeIn() + expandVertically(),
        exit = fadeOut() + shrinkVertically(),
    ) {
        LyricsGroupTitle(text, Modifier.padding(top = 12.dp))
    }
}

@Composable
fun DesktopLyricsSettingsPage(controller: AppController, state: AppUiState, wide: Boolean) {
    val settings = state.settings.desktopLyrics
    fun update(transform: (com.melox.player.settings.DesktopLyricsSettings) -> com.melox.player.settings.DesktopLyricsSettings) {
        controller.updateSettings(state.settings.copy(desktopLyrics = transform(settings)))
    }
    SettingsPageFrame(controller, state, wide, SettingsPage.DESKTOP_LYRICS) {
        LazyColumn(
            state = LocalSettingsListState.current ?: androidx.compose.foundation.lazy.rememberLazyListState(),
            contentPadding = PaddingValues(top = 12.dp, bottom = 160.dp).withPageTopPadding(),
        ) {
            item {
                Card(Modifier.fillMaxWidth().padding(horizontal = 16.dp)) {
                    SwitchPreference(
                        title = "桌面歌词",
                        checked = settings.enabled,
                        onCheckedChange = { enabled -> update { it.copy(enabled = enabled) } },
                    )
                }
            }
            item { DesktopLyricsGroupTitle(settings.enabled, "歌词样式") }
            item {
                AnimatedVisibility(
                    visible = settings.enabled,
                    enter = fadeIn() + expandVertically(),
                    exit = fadeOut() + shrinkVertically(),
                ) {
                    Card(Modifier.fillMaxWidth().padding(horizontal = 16.dp)) {
                        LyricsSettingDropdown(
                            title = "歌词对齐",
                            entries = DesktopLyricsAlignment.entries.map { it.title },
                            selectedIndex = DesktopLyricsAlignment.entries.indexOf(settings.alignment),
                            onSelected = { index ->
                                val alignment = DesktopLyricsAlignment.entries[index]
                                update { it.copy(alignment = alignment) }
                            },
                        )
                        LyricsSettingDropdown(
                            title = "副歌词内容",
                            entries = DesktopLyricsSecondaryContent.entries.map { it.title },
                            selectedIndex = DesktopLyricsSecondaryContent.entries.indexOf(settings.secondaryContent),
                            onSelected = { index ->
                                val content = DesktopLyricsSecondaryContent.entries[index]
                                update { it.copy(secondaryContent = content) }
                            },
                        )
                        SettingsSliderPreference(
                            title = "主歌词大小",
                            value = settings.mainFontSizeSp.toFloat(),
                            valueText = "${settings.mainFontSizeSp} sp",
                            valueRange = 12f..48f,
                            steps = 35,
                            onValueChange = { value -> update { it.copy(mainFontSizeSp = value.roundToInt()) } },
                        )
                        SettingsSliderPreference(
                            title = "副歌词大小",
                            value = settings.secondaryFontSizeSp.toFloat(),
                            valueText = "${settings.secondaryFontSizeSp} sp",
                            valueRange = 12f..48f,
                            steps = 35,
                            onValueChange = { value -> update { it.copy(secondaryFontSizeSp = value.roundToInt()) } },
                        )
                        SettingsSliderPreference(
                            title = "歌词字重",
                            value = settings.textWeight.toFloat(),
                            valueText = settings.textWeight.toString(),
                            valueRange = 300f..800f,
                            steps = 4,
                            onValueChange = { value -> update { it.copy(textWeight = value.roundToInt()) } },
                        )
                    }
                }
            }
            item { DesktopLyricsGroupTitle(settings.enabled, "卡片样式") }
            item {
                AnimatedVisibility(
                    visible = settings.enabled,
                    enter = fadeIn() + expandVertically(),
                    exit = fadeOut() + shrinkVertically(),
                ) {
                    Card(Modifier.fillMaxWidth().padding(horizontal = 16.dp)) {
                        LyricsSettingDropdown(
                            title = "歌词卡片样式",
                            entries = DesktopLyricsCardStyle.entries.map { it.title },
                            selectedIndex = DesktopLyricsCardStyle.entries.indexOf(settings.cardStyle),
                            onSelected = { index ->
                                val style = DesktopLyricsCardStyle.entries[index]
                                update { it.copy(cardStyle = style) }
                            },
                        )
                        AnimatedVisibility(
                            visible = settings.cardStyle != DesktopLyricsCardStyle.TRANSPARENT,
                            enter = fadeIn() + expandVertically(),
                            exit = fadeOut() + shrinkVertically(),
                        ) {
                            SettingsSliderPreference(
                                title = "背景图不透明度",
                                value = settings.backgroundOpacityPercent.toFloat(),
                                valueText = "${settings.backgroundOpacityPercent}%",
                                valueRange = 0f..100f,
                                steps = 99,
                                onValueChange = { value ->
                                    update { it.copy(backgroundOpacityPercent = value.roundToInt()) }
                                },
                            )
                        }
                        SwitchPreference(
                            title = "顶部信息",
                            checked = settings.topInfo,
                            onCheckedChange = { show -> update { it.copy(topInfo = show) } },
                        )


                    }
                }
            }
            item { DesktopLyricsGroupTitle(settings.enabled, "桌面歌词行为") }
            item {
                AnimatedVisibility(
                    visible = settings.enabled,
                    enter = fadeIn() + expandVertically(),
                    exit = fadeOut() + shrinkVertically(),
                ) {
                    Card(Modifier.fillMaxWidth().padding(horizontal = 16.dp)) {
                        SwitchPreference(
                            title = "全屏应用时隐藏",
                            checked = settings.hideOnFullscreen,
                            onCheckedChange = { hide -> update { it.copy(hideOnFullscreen = hide) } },
                        )
                        SwitchPreference(
                            title = "暂停时隐藏",
                            checked = settings.hideOnPause,
                            onCheckedChange = { hide -> update { it.copy(hideOnPause = hide) } },
                        )
                        SwitchPreference(
                            title = "纯音乐或无歌词时隐藏",
                            checked = settings.hideWhenNoLyrics,
                            onCheckedChange = { hide -> update { it.copy(hideWhenNoLyrics = hide) } },
                        )
                        SwitchPreference(
                            title = "固定桌面歌词位置",
                            checked = settings.lockPosition,
                            onCheckedChange = { lock -> update { it.copy(lockPosition = lock) } },
                        )
                    }
                }
            }
            item {
                AnimatedVisibility(
                    visible = settings.enabled,
                    enter = fadeIn() + expandVertically(),
                    exit = fadeOut() + shrinkVertically(),
                ) {
                    Button(
                        onClick = {
                            controller.updateSettings(
                                state.settings.copy(
                                    desktopLyrics = DesktopLyricsSettings(enabled = settings.enabled),
                                ),
                            )
                        },
                        colors = ButtonDefaults.buttonColors(),
                        minHeight = 46.dp,
                        modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 16.dp),
                    ) {
                        Text("恢复默认")
                    }
                }
            }
        }
    }
}
