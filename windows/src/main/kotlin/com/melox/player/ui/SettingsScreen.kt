package com.melox.player.ui

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.painter.BitmapPainter
import androidx.compose.ui.layout.boundsInWindow
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.res.loadImageBitmap
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.melox.player.AppController
import com.melox.player.AppUiState
import com.melox.player.MainTab
import com.melox.player.SettingsPage
import com.melox.player.backup.BackupManager
import com.melox.player.model.Track
import com.melox.player.settings.AppSettings
import com.melox.player.settings.CloseWindowAction
import com.melox.player.settings.PlaybackBackgroundStyle
import com.melox.player.settings.PlaybackColorStyle
import com.melox.player.settings.RightClickMenuStyle
import com.melox.player.settings.ThemeMode
import com.melox.player.settings.TrackTransitionMode
import com.melox.player.settings.normalizePlaybackSpeed
import java.nio.file.Path
import java.time.LocalDate
import java.util.Locale
import kotlin.math.roundToInt
import top.yukonga.miuix.kmp.basic.BasicComponent
import top.yukonga.miuix.kmp.basic.Button
import top.yukonga.miuix.kmp.basic.ButtonDefaults
import top.yukonga.miuix.kmp.basic.Card
import top.yukonga.miuix.kmp.basic.CardDefaults
import top.yukonga.miuix.kmp.basic.DropdownArrowEndAction
import top.yukonga.miuix.kmp.basic.DropdownEntry
import top.yukonga.miuix.kmp.basic.DropdownItem
import top.yukonga.miuix.kmp.basic.Icon
import top.yukonga.miuix.kmp.basic.InfiniteProgressIndicator
import top.yukonga.miuix.kmp.basic.Slider
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.glass.GlassDialog
import top.yukonga.miuix.kmp.glass.GlassIconButton
import top.yukonga.miuix.kmp.glass.glassPopupAnchor
import top.yukonga.miuix.kmp.glass.glassPopupAnchorContent
import top.yukonga.miuix.kmp.glass.glassPopupAnchorValue
import top.yukonga.miuix.kmp.glass.rememberGlassPopupAnchor
import top.yukonga.miuix.kmp.icon.MiuixIcons
import top.yukonga.miuix.kmp.icon.symbol.ChevronBackward
import top.yukonga.miuix.kmp.icon.symbol.Delete
import top.yukonga.miuix.kmp.icon.symbol.FolderFill
import top.yukonga.miuix.kmp.icon.symbol.More
import top.yukonga.miuix.kmp.icon.symbol.Next
import top.yukonga.miuix.kmp.icon.symbol.Remove2
import top.yukonga.miuix.kmp.icon.symbol.Reset
import top.yukonga.miuix.kmp.icon.symbol.Share
import top.yukonga.miuix.kmp.preference.ArrowPreference
import top.yukonga.miuix.kmp.preference.SwitchPreference
import top.yukonga.miuix.kmp.squircle.squircleBorder
import top.yukonga.miuix.kmp.squircle.squircleClip
import top.yukonga.miuix.kmp.symbol.toImageVector
import top.yukonga.miuix.kmp.theme.MiuixTheme

private const val APP_VERSION = "1.2.0"
internal val LocalSettingsListState = staticCompositionLocalOf<LazyListState?> { null }

private data class SettingsDestination(val page: SettingsPage?, val depth: Int)

@Composable
fun SettingsRootScreen(controller: AppController, state: AppUiState, wide: Boolean) {
    val destination = SettingsDestination(
        page = state.settingsPage,
        depth = state.settingsBackStack.size + if (state.settingsPage != null) 1 else 0,
    )
    MiuixSecondaryPageTransition(
        targetState = destination,
        contentState = state,
        depth = SettingsDestination::depth,
        contentKey = SettingsDestination::depth,
    ) { target, pageState ->
        when (val page = target.page) {
            null -> SettingsHomePage(controller, pageState, wide)
            SettingsPage.APPEARANCE -> AppearanceSettingsPage(controller, pageState, wide)
            SettingsPage.LYRICS -> LyricsSettingsPage(controller, pageState, wide)
            SettingsPage.SHORTCUTS -> ShortcutSettingsPage(controller, pageState, wide)
            SettingsPage.LYRICS_INTERFACE -> LyricsInterfaceSettingsPage(controller, pageState, wide)
            SettingsPage.DESKTOP_LYRICS -> DesktopLyricsSettingsPage(controller, pageState, wide)
            SettingsPage.AUDIO_OUTPUT -> AudioOutputSettingsPage(controller, pageState, wide)
            SettingsPage.PLAYBACK_BEHAVIOR -> PlaybackBehaviorSettingsPage(controller, pageState, wide)
            SettingsPage.SCAN_MUSIC -> ScanMusicSettingsPage(controller, pageState, wide)
            SettingsPage.BACKUP -> BackupSettingsPage(controller, pageState, wide)
            SettingsPage.LABORATORY -> LaboratorySettingsPage(controller, pageState, wide)
            SettingsPage.ABOUT -> AboutSettingsPage(controller, pageState, wide)
            SettingsPage.THIRD_PARTY -> ThirdPartyScreen(controller, pageState, wide)
            SettingsPage.HIDDEN_FOLDERS -> HiddenFoldersPage(controller, pageState, wide)
            SettingsPage.HIDDEN_SONGS -> HiddenSongsPage(controller, pageState, wide)
            SettingsPage.SPONSOR -> SponsorSettingsPage(controller, pageState, wide)
            else -> EmptySettingsPage(controller, pageState, wide, page)
        }
    }
}

@Composable
private fun SettingsHomePage(controller: AppController, state: AppUiState, wide: Boolean) {
    val listState = rememberPersistentLazyListState(controller, "settings")
    PageFrame(
        title = "设置",
        wide = wide,
        showScrollbar = false,
        initialContentScrolled = controller.scrollPosition("settings").let { it.index > 0 || it.offset > 0 },
    ) {
        PageScrollToTop { listState.scrollToItem(0) }
        SyncPageScrollState(listState, wide)
        LazyColumn(
            state = listState,
            modifier = Modifier.fillMaxSize().pageNestedScroll(),
            contentPadding = PaddingValues(top = 12.dp, bottom = 160.dp).withPageTopPadding(),
        ) {
            item { GroupTitle("个性化") }
            item {
                SettingsCard {
                    DefaultHomePreference(controller, state)
                    ArrowPreference("外观", onClick = { controller.openSettingsPage(SettingsPage.APPEARANCE) })
                    ArrowPreference("歌词", onClick = { controller.openSettingsPage(SettingsPage.LYRICS) })
                    ArrowPreference("快捷键", onClick = { controller.openSettingsPage(SettingsPage.SHORTCUTS) })
                }
            }
            item { GroupTitle("音乐库") }
            item {
                SettingsCard {
                    ArrowPreference(
                        title = "扫描音乐",
                        summary = "${state.tracks.size} 首歌曲",
                        onClick = { controller.openSettingsPage(SettingsPage.SCAN_MUSIC) },
                    )
                }
            }
            item { GroupTitle("播放") }
            item {
                SettingsCard {
                    ArrowPreference("音频输出", onClick = { controller.openSettingsPage(SettingsPage.AUDIO_OUTPUT) })
                    ArrowPreference("播放行为", onClick = { controller.openSettingsPage(SettingsPage.PLAYBACK_BEHAVIOR) })
                }
            }
            item { GroupTitle("其他") }
            item {
                SettingsCard {
                    ArrowPreference("备份与恢复", onClick = { controller.openSettingsPage(SettingsPage.BACKUP) })
                    ArrowPreference("实验室", onClick = { controller.openSettingsPage(SettingsPage.LABORATORY) })
                    ArrowPreference("关于应用", onClick = { controller.openSettingsPage(SettingsPage.ABOUT) })
                }
            }
        }
    }
}

@Composable
private fun DefaultHomePreference(controller: AppController, state: AppUiState) {
    val pages = listOf(MainTab.HOME, MainTab.SONGS, MainTab.LIBRARY)
    val selected = runCatching { MainTab.valueOf(state.settings.defaultHome) }.getOrDefault(MainTab.HOME)
        .takeIf(pages::contains) ?: MainTab.HOME
    var expanded by remember { mutableStateOf(false) }
    var anchorBounds by remember { mutableStateOf(Rect.Zero) }
    val anchor = rememberGlassPopupAnchor()
    val actionColor = MiuixTheme.colorScheme.onSurfaceVariantActions
    BasicComponent(
        title = "默认主页",
        endActions = {
            Row(
                modifier = Modifier
                    .onGloballyPositioned { anchorBounds = it.boundsInWindow() }
                    .glassPopupAnchorValue(anchor),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    selected.title,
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
        entries = pages.map { page ->
            GlassMenuEntry(
                text = page.title,
                selected = selected == page,
                onClick = {
                    controller.setDefaultHome(page)
                    expanded = false
                },
            )
        },
        onDismiss = { expanded = false },
        anchor = anchor,
    )
}

@Composable
private fun EmptySettingsPage(controller: AppController, state: AppUiState, wide: Boolean, page: SettingsPage) {
    SettingsPageFrame(controller, state, wide, page) {
        Box(Modifier.fillMaxSize())
    }
}

@Composable
private fun AudioOutputSettingsPage(controller: AppController, state: AppUiState, wide: Boolean) {
    SettingsPageFrame(controller, state, wide, SettingsPage.AUDIO_OUTPUT) {
        LazyColumn(
            state = LocalSettingsListState.current ?: rememberLazyListState(),
            contentPadding = PaddingValues(top = 12.dp, bottom = 160.dp).withPageTopPadding(),
        ) {
            item { GroupTitle("音频输出") }
            item {
                SettingsCard {
                    SettingsSliderPreference(
                        title = "媒体音量",
                        value = state.settings.volume.toFloat(),
                        valueText = "${state.settings.volume}%",
                        valueRange = 0f..100f,
                        onValueChange = { controller.setVolume(it.roundToInt()) },
                    )
                    SwitchPreference(
                        title = "音量平衡",
                        summary = "回放增益，切换歌曲或重新播放后生效",
                        checked = state.settings.replayGainEnabled,
                        onCheckedChange = controller::setReplayGainEnabled,
                    )
                }
            }
            item { GroupTitle("音频衔接", modifier = Modifier.padding(top = 12.dp)) }
            item {
                SettingsCard {
                    AudioTransitionSettingsContent(
                        settings = state.settings,
                        onPlaybackPauseFadeChange = controller::setPlaybackPauseFade,
                        onModeChange = controller::setTrackTransitionMode,
                        onCrossfadeSecondsChange = controller::setCrossfadeSeconds,
                        onSmartRepeatChange = controller::setSmartTransitionOnRepeatOne,
                    )
                }
            }
            item { GroupTitle("音频效果", modifier = Modifier.padding(top = 12.dp)) }
            item {
                SettingsCard {
                    SettingsSliderPreference(
                        title = "播放速度",
                        value = state.settings.playbackSpeed,
                        valueText = String.format(Locale.ROOT, "×%.2f", state.settings.playbackSpeed),
                        valueRange = 0.25f..3f,
                        steps = 54,
                        onValueChange = { controller.setPlaybackSpeed(normalizePlaybackSpeed(it)) },
                        onTitleClick = {
                            if (state.settings.playbackSpeed != 1f) controller.setPlaybackSpeed(1f)
                        },
                    )
                }
            }
        }
    }
}

@Composable
internal fun AudioTransitionSettingsContent(
    settings: AppSettings,
    onPlaybackPauseFadeChange: (Boolean) -> Unit,
    onModeChange: (TrackTransitionMode) -> Unit,
    onCrossfadeSecondsChange: (Int) -> Unit,
    onSmartRepeatChange: (Boolean) -> Unit,
) {
    SwitchPreference(
        title = "播放暂停时淡入淡出",
        checked = settings.playbackPauseFade,
        onCheckedChange = onPlaybackPauseFadeChange,
    )
    TrackTransitionPreference(selected = settings.trackTransitionMode, onSelected = onModeChange)
    AnimatedVisibility(
        visible = settings.trackTransitionMode == TrackTransitionMode.CROSSFADE,
        enter = fadeIn() + expandVertically(),
        exit = fadeOut() + shrinkVertically(),
    ) {
        var seconds by remember(settings.crossfadeSeconds) {
            mutableFloatStateOf(settings.crossfadeSeconds.toFloat())
        }
        SettingsSliderPreference(
            title = "交叉淡化时长",
            value = seconds,
            valueText = "${seconds.roundToInt()} 秒",
            valueRange = 3f..10f,
            steps = 6,
            onValueChange = { seconds = it },
            onValueChangeFinished = { onCrossfadeSecondsChange(seconds.roundToInt()) },
        )
    }
    AnimatedVisibility(
        visible = settings.trackTransitionMode == TrackTransitionMode.SMART,
        enter = fadeIn() + expandVertically(),
        exit = fadeOut() + shrinkVertically(),
    ) {
        SwitchPreference(
            title = "单曲循环使用智能过渡",
            checked = settings.smartTransitionOnRepeatOne,
            onCheckedChange = onSmartRepeatChange,
        )
    }
}

@Composable
private fun TrackTransitionPreference(
    selected: TrackTransitionMode,
    onSelected: (TrackTransitionMode) -> Unit,
) {
    var expanded by remember { mutableStateOf(false) }
    var anchorBounds by remember { mutableStateOf(Rect.Zero) }
    val anchor = rememberGlassPopupAnchor()
    val actionColor = MiuixTheme.colorScheme.onSurfaceVariantActions
    BasicComponent(
        title = "歌曲衔接方式",
        endActions = {
            Row(
                modifier = Modifier
                    .onGloballyPositioned { anchorBounds = it.boundsInWindow() }
                    .glassPopupAnchorValue(anchor),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    selected.title,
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
        entries = TrackTransitionMode.entries.map { mode ->
            GlassMenuEntry(
                text = mode.title,
                summary = if (mode == TrackTransitionMode.SMART) "实验性功能" else null,
                selected = selected == mode,
                onClick = {
                    onSelected(mode)
                    expanded = false
                },
            )
        },
        onDismiss = { expanded = false },
        anchor = anchor,
    )
}

@Composable
internal fun SettingsSliderPreference(
    title: String,
    value: Float,
    valueText: String,
    valueRange: ClosedFloatingPointRange<Float>,
    onValueChange: (Float) -> Unit,
    steps: Int = 0,
    enabled: Boolean = true,
    onValueChangeFinished: (() -> Unit)? = null,
    onTitleClick: (() -> Unit)? = null,
) {
    BasicComponent(
        title = title,
        enabled = enabled,
        endActions = {
            Text(
                valueText,
                modifier = Modifier.padding(end = 8.dp),
                fontSize = MiuixTheme.textStyles.body2.fontSize,
                color = MiuixTheme.colorScheme.onSurfaceVariantActions,
            )
        },
        bottomAction = {
            Slider(
                value = value,
                onValueChange = onValueChange,
                onValueChangeFinished = onValueChangeFinished,
                valueRange = valueRange,
                steps = steps,
                enabled = enabled,
                modifier = Modifier.fillMaxWidth(),
            )
        },
        onClick = onTitleClick,
    )
}

@Composable
private fun PlaybackBehaviorSettingsPage(controller: AppController, state: AppUiState, wide: Boolean) {
    SettingsPageFrame(controller, state, wide, SettingsPage.PLAYBACK_BEHAVIOR) {
        LazyColumn(
            state = LocalSettingsListState.current ?: rememberLazyListState(),
            contentPadding = PaddingValues(top = 12.dp, bottom = 160.dp).withPageTopPadding(),
        ) {
            item { GroupTitle("播放控制") }
            item {
                SettingsCard {
                    SwitchPreference(
                        title = "自动播放",
                        summary = "启动应用时自动继续播放上次的歌曲",
                        checked = state.settings.autoPlayOnStart,
                        onCheckedChange = controller::setAutoPlayOnStart,
                    )
                    SwitchPreference(
                        title = "上一首回到开头",
                        summary = "播放超过5秒，点击上一首回到开头",
                        checked = state.settings.previousTrackRestarts,
                        onCheckedChange = controller::setPreviousTrackRestarts,
                    )
                    SwitchPreference(
                        title = "启动后从头播放",
                        summary = "每次启动时，歌曲进度回到开头",
                        checked = state.settings.startPlaybackFromBeginning,
                        onCheckedChange = controller::setStartPlaybackFromBeginning,
                    )
                }
            }
            item { GroupTitle("后台播放") }
            item {
                SettingsCard {
                    SettingsDropdownPreference(
                        title = "关闭窗口时",
                        entries = CloseWindowAction.entries.map { it to it.title },
                        selected = state.settings.closeWindowAction,
                        onSelected = controller::setCloseWindowAction,
                    )
                }
            }
        }
    }
}

@Composable
private fun AppearanceSettingsPage(controller: AppController, state: AppUiState, wide: Boolean) {
    val systemDark = isSystemInDarkTheme()
    SettingsPageFrame(controller, state, wide, SettingsPage.APPEARANCE) {
        LazyColumn(
            state = LocalSettingsListState.current ?: rememberLazyListState(),
            contentPadding = PaddingValues(top = 16.dp, bottom = 160.dp).withPageTopPadding(),
        ) {
            item {
                Box(Modifier.fillMaxWidth().padding(horizontal = 16.dp).padding(bottom = 12.dp)) {
                    ThemeModeSelector(
                        themeMode = state.settings.themeMode,
                        systemDark = systemDark,
                        wide = wide,
                        onThemeModeChange = controller::setTheme,
                    )
                }
            }
            item {
                Card(Modifier.fillMaxWidth().padding(horizontal = 16.dp).padding(bottom = 12.dp)) {
                    SwitchPreference(
                        title = "跟随系统",
                        checked = state.settings.themeMode == ThemeMode.SYSTEM,
                        onCheckedChange = { follow ->
                            controller.setTheme(
                                if (follow) ThemeMode.SYSTEM else if (systemDark) ThemeMode.DARK else ThemeMode.LIGHT,
                            )
                        },
                    )
                }
            }
            item { GroupTitle("主界面") }
            item {
                Card(Modifier.fillMaxWidth().padding(horizontal = 16.dp).padding(bottom = 12.dp)) {
                    SwitchPreference(
                        title = "模糊",
                        summary = "为应用启用模糊效果",
                        checked = state.settings.blurEnabled,
                        onCheckedChange = controller::setBlurEnabled,
                    )
                    SwitchPreference(
                        title = "沉浸模式",
                        summary = "隐藏状态栏与精简播放界面，可通过播放页长按播放/暂停按钮切换",
                        checked = state.settings.immersiveMode,
                        onCheckedChange = controller::setImmersiveMode,
                    )
                    SettingsSliderPreference(
                        title = "显示缩放",
                        value = state.settings.displayScalePercent.toFloat(),
                        valueText = "${state.settings.displayScalePercent}%",
                        valueRange = 90f..120f,
                        steps = 5,
                        onValueChange = {
                            controller.updateSettings(state.settings.copy(displayScalePercent = it.roundToInt()))
                        },
                    )
                }
            }
            item { GroupTitle("菜单") }
            item {
                Card(Modifier.fillMaxWidth().padding(horizontal = 16.dp).padding(bottom = 12.dp)) {
                    SettingsDropdownPreference(
                        title = "右键菜单样式",
                        entries = RightClickMenuStyle.entries.map { it to it.title },
                        selected = state.settings.rightClickMenuStyle,
                        onSelected = { style ->
                            controller.updateSettings(state.settings.copy(rightClickMenuStyle = style))
                        },
                    )
                }
            }
            item { GroupTitle("播放页面") }
            item {
                Card(Modifier.fillMaxWidth().padding(horizontal = 16.dp)) {
                    SwitchPreference(
                        title = "圆形歌曲封面",
                        checked = state.settings.circularArtwork,
                        onCheckedChange = controller::setCircularArtwork,
                    )
                    SettingsDropdownPreference(
                        title = "播放页背景",
                        entries = PlaybackBackgroundStyle.entries.map { it to it.title },
                        selected = state.settings.playbackBackgroundStyle,
                        onSelected = controller::setPlaybackBackgroundStyle,
                    )
                    if (state.settings.playbackBackgroundStyle == PlaybackBackgroundStyle.DYNAMIC_FLOW) {
                        SettingsDropdownPreference(
                            title = "流光样式",
                            entries = PlaybackColorStyle.entries.map { it to it.title },
                            selected = state.settings.dynamicFlowStyle,
                            onSelected = controller::setDynamicFlowStyle,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun <T> SettingsDropdownPreference(
    title: String,
    entries: List<Pair<T, String>>,
    selected: T,
    onSelected: (T) -> Unit,
) {
    var expanded by remember { mutableStateOf(false) }
    var anchorBounds by remember { mutableStateOf(Rect.Zero) }
    val anchor = rememberGlassPopupAnchor()
    val actionColor = MiuixTheme.colorScheme.onSurfaceVariantActions
    BasicComponent(
        title = title,
        endActions = {
            Row(
                modifier = Modifier
                    .onGloballyPositioned { anchorBounds = it.boundsInWindow() }
                    .glassPopupAnchorValue(anchor),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    entries.firstOrNull { it.first == selected }?.second.orEmpty(),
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
        entries = entries.map { (value, label) ->
            GlassMenuEntry(
                text = label,
                selected = value == selected,
                onClick = {
                    onSelected(value)
                    expanded = false
                },
            )
        },
        onDismiss = { expanded = false },
        anchor = anchor,
    )
}

@Composable
private fun ThemeModeSelector(themeMode: ThemeMode, systemDark: Boolean, wide: Boolean, onThemeModeChange: (ThemeMode) -> Unit) {
    val effectiveMode = when (themeMode) {
        ThemeMode.SYSTEM -> if (systemDark) ThemeMode.DARK else ThemeMode.LIGHT
        else -> themeMode
    }
    Row(Modifier.fillMaxWidth().selectableGroup(), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
        ThemeMode.entries.filter { it != ThemeMode.SYSTEM }.forEach { mode ->
            AppearancePreviewCard(
                label = if (mode == ThemeMode.DARK) "深色模式" else "浅色模式",
                selected = effectiveMode == mode,
                onClick = { onThemeModeChange(mode) },
                modifier = Modifier.weight(1f),
            ) {
                ThemeModeIllustration(mode == ThemeMode.DARK, wide)
            }
        }
    }
}

@Composable
private fun AppearancePreviewCard(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier,
    preview: @Composable () -> Unit,
) {
    Card(
        modifier = modifier.semantics(mergeDescendants = true) {
            role = Role.RadioButton
            this.selected = selected
        },
        cornerRadius = 26.dp,
        insideMargin = PaddingValues(vertical = 6.dp),
        colors = CardDefaults.defaultColors(color = Color.Transparent),
        onClick = onClick,
    ) {
        Box(
            Modifier.fillMaxWidth()
                .squircleBorder(3.dp, if (selected) MiuixTheme.colorScheme.primary else Color.Transparent, 26.dp)
                .padding(6.dp),
        ) { preview() }
        Text(
            label,
            modifier = Modifier.fillMaxWidth().padding(top = 8.dp),
            color = if (selected) MiuixTheme.colorScheme.primary else MiuixTheme.colorScheme.onSurfaceSecondary,
            style = MiuixTheme.textStyles.body2,
            fontWeight = FontWeight.Medium,
            textAlign = TextAlign.Center,
        )
    }
}

@Composable
private fun ThemeModeIllustration(dark: Boolean, wide: Boolean) {
    Canvas(Modifier.fillMaxWidth().aspectRatio(if (wide) 2f else 1f).squircleClip(20.dp)) {
        drawRect(Brush.verticalGradient(listOf(Color(0xFF406EFF), Color(0xFF55B9FA))))
        val illustrationWidth = size.width * if (wide) 0.7f else 1f
        val start = (size.width - illustrationWidth) / 2f
        val unitX = illustrationWidth / 680f
        val unitY = size.height / 680f
        val cornerUnit = minOf(unitX, unitY)
        val panelColor = if (dark) Color.Black.copy(alpha = 0.2f) else Color.White.copy(alpha = 0.2f)
        val lineColor = if (dark) Color.White.copy(alpha = 0.35f) else Color(0xFF285ABC).copy(alpha = 0.6f)
        for (top in listOf(148f, 356f)) {
            drawRoundRect(panelColor, Offset(start + 48f * unitX, top * unitY), Size(584f * unitX, 176f * unitY), CornerRadius(44f * cornerUnit))
            for ((offset, width) in listOf(52f to 460f, 100f to 312f)) {
                drawRoundRect(lineColor, Offset(start + 112f * unitX, (top + offset) * unitY), Size(width * unitX, 24f * unitY), CornerRadius(12f * cornerUnit))
            }
        }
    }
}

@Composable
private fun ScanMusicSettingsPage(controller: AppController, state: AppUiState, wide: Boolean) {
    var pendingFolderRemoval by remember { mutableStateOf<Path?>(null) }
    var showClearConfirm by remember { mutableStateOf(false) }
    SettingsPageFrame(
        controller = controller,
        state = state,
        wide = wide,
        page = SettingsPage.SCAN_MUSIC,
        actions = { ScanLibraryMenuButton { showClearConfirm = true } },
    ) {
        LazyColumn(
                state = LocalSettingsListState.current ?: rememberLazyListState(),
                contentPadding = PaddingValues(top = 12.dp, bottom = 160.dp).withPageTopPadding(),
            ) {
            item {
                Button(
                    onClick = controller::scan,
                    enabled = !state.isScanning,
                    colors = ButtonDefaults.buttonColorsPrimary(),
                    minHeight = 46.dp,
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 6.dp),
                ) {
                    if (state.isScanning) InfiniteProgressIndicator()
                    else Text("开始扫描")
                }
            }
            item { GroupTitle("自定义文件夹") }
            item {
                SettingsCard {
                    ArrowPreference("添加自定义文件夹", onClick = {
                        chooseMusicFolder(state.settings.musicFolder)?.let(controller::addCustomMusicFolder)
                    })
                    (listOf(state.settings.musicFolder) + state.settings.customMusicFolders).forEach { folder ->
                        SettingsFolderRow(
                            folder = folder,
                            onOpen = controller::openFolder,
                            onRemove = { pendingFolderRemoval = folder },
                        )
                    }
                }
            }
            item { GroupTitle("扫描") }
            item {
                SettingsCard {
                    SwitchPreference(title = "每次启动时刷新", checked = state.settings.refreshLibraryOnStart, onCheckedChange = controller::setRefreshLibraryOnStart)
                    SwitchPreference(title = "不扫描 60s 以下音频", checked = state.settings.skipShortAudio, onCheckedChange = controller::setSkipShortAudio)
                }
            }
            item { GroupTitle("隐藏") }
            item {
                SettingsCard {
                    ArrowPreference("被隐藏的文件夹", onClick = { controller.openSettingsPage(SettingsPage.HIDDEN_FOLDERS) })
                    ArrowPreference("被隐藏的歌曲", onClick = { controller.openSettingsPage(SettingsPage.HIDDEN_SONGS) })
                }
            }
            state.scanError?.let { error ->
                item { Text(error, color = MiuixTheme.colorScheme.error, modifier = Modifier.padding(horizontal = 24.dp)) }
            }
        }
    }
    ConfirmSettingsDialog(
        show = pendingFolderRemoval != null,
        title = "移除文件夹",
        summary = "确认从扫描列表移除该文件夹？此操作不会删除磁盘中的文件。",
        onDismiss = { pendingFolderRemoval = null },
        onConfirm = { pendingFolderRemoval?.let(controller::removeMusicFolder) },
    )
    ConfirmSettingsDialog(
        show = showClearConfirm,
        title = "清空音乐库",
        summary = "确认清空当前音乐库吗？此操作不会删除磁盘中的歌曲。",
        onDismiss = { showClearConfirm = false },
        onConfirm = controller::clearMusicLibrary,
    )
}

@Composable
private fun ScanLibraryMenuButton(onClear: () -> Unit) {
    var expanded by remember { mutableStateOf(false) }
    val anchor = rememberGlassPopupAnchor()
    GlassIconButton(
        onClick = { expanded = true },
        modifier = Modifier.glassPopupAnchor(anchor, cornerRadius = 22.dp, floating = true),
    ) {
        Box(Modifier.glassPopupAnchorContent(anchor)) {
            Icon(MiuixIcons.Symbol.More.toImageVector(), "扫描选项", modifier = Modifier.size(26.dp))
        }
    }
    GlassToolbarMenu(
        show = expanded,
        anchor = anchor,
        entries = listOf(DropdownEntry(listOf(DropdownItem("清空音乐库", onClick = onClear)))),
        anchorContent = { Icon(MiuixIcons.Symbol.More.toImageVector(), null) },
        onDismiss = { expanded = false },
    )
}

@Composable
private fun SettingsFolderRow(folder: Path, onOpen: (Path) -> Unit, onRemove: () -> Unit) {
    var expanded by remember(folder) { mutableStateOf(false) }
    var anchorBounds by remember { mutableStateOf(Rect.Zero) }
    val anchor = rememberGlassPopupAnchor()
    BasicComponent(
        title = folder.fileName?.toString() ?: folder.toString(),
        summary = folder.toString(),
        startAction = {
            Icon(MiuixIcons.Symbol.FolderFill.toImageVector(), null, modifier = Modifier.size(28.dp), tint = Color(0xFFFFC107))
        },
        endActions = {
            Row(
                modifier = Modifier.onGloballyPositioned { anchorBounds = it.boundsInWindow() }
                    .glassPopupAnchorValue(anchor),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                DropdownArrowEndAction(MiuixTheme.colorScheme.onSurfaceVariantActions)
            }
        },
        role = Role.DropdownList,
        onClick = { expanded = true },
    )
    GlassDropdownMenu(
        show = expanded,
        anchorBounds = anchorBounds,
        entries = buildList {
            add(GlassMenuEntry(text = "打开文件夹位置", icon = MiuixIcons.Symbol.Share.toImageVector()) {
                expanded = false
                onOpen(folder)
            })
            add(GlassMenuEntry(text = "移除文件夹", icon = MiuixIcons.Symbol.Delete.toImageVector()) {
                expanded = false
                onRemove()
            })
        },
        onDismiss = { expanded = false },
        anchor = anchor,
    )
}

@Composable
private fun HiddenFoldersPage(controller: AppController, state: AppUiState, wide: Boolean) {
    var pendingFolder by remember { mutableStateOf<String?>(null) }
    SettingsPageFrame(controller, state, wide, SettingsPage.HIDDEN_FOLDERS) {
        val folders = state.settings.hiddenFolderPaths.sortedBy { it.lowercase() }
        if (folders.isEmpty()) {
            SettingsEmptyMessage("暂无被隐藏的文件夹")
        } else {
            LazyColumn(
                state = LocalSettingsListState.current ?: rememberLazyListState(),
                contentPadding = PaddingValues(top = 12.dp, bottom = 160.dp).withPageTopPadding(),
            ) {
                items(folders, key = { it }) { folder ->
                    Row(
                        Modifier.fillMaxWidth().padding(horizontal = 24.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Icon(MiuixIcons.Symbol.FolderFill.toImageVector(), null, modifier = Modifier.size(30.dp), tint = Color(0xFFFFC107))
                        Column(Modifier.weight(1f).padding(horizontal = 14.dp)) {
                            Text(Path.of(folder).fileName?.toString() ?: folder, style = MiuixTheme.textStyles.body1)
                            Text(folder, style = MiuixTheme.textStyles.footnote1, color = MiuixTheme.colorScheme.onSurfaceVariantSummary, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                        GlassIconButton(onClick = { pendingFolder = folder }) {
                            Icon(MiuixIcons.Symbol.Remove2.toImageVector(), "取消隐藏")
                        }
                    }
                }
            }
        }
    }
    ConfirmSettingsDialog(
        show = pendingFolder != null,
        title = "取消隐藏",
        summary = "是否取消隐藏文件夹 $pendingFolder 的所有歌曲？",
        onDismiss = { pendingFolder = null },
        onConfirm = { pendingFolder?.let(controller::restoreHiddenFolder) },
    )
}

@Composable
private fun HiddenSongsPage(controller: AppController, state: AppUiState, wide: Boolean) {
    val hiddenTracks = state.allTracks.filter { it.id in state.settings.hiddenTrackPaths }
    var pendingTrack by remember { mutableStateOf<Track?>(null) }
    var restoreAll by remember { mutableStateOf(false) }
    SettingsPageFrame(
        controller = controller,
        state = state,
        wide = wide,
        page = SettingsPage.HIDDEN_SONGS,
        actions = {
            if (hiddenTracks.isNotEmpty()) {
                GlassIconButton(onClick = { restoreAll = true }) {
                    Icon(MiuixIcons.Symbol.Reset.toImageVector(), "全部恢复", modifier = Modifier.size(24.dp))
                }
            }
        },
    ) {
        if (hiddenTracks.isEmpty()) {
            SettingsEmptyMessage("暂无被隐藏的歌曲")
        } else {
            LazyColumn(
                state = LocalSettingsListState.current ?: rememberLazyListState(),
                contentPadding = PaddingValues(top = 12.dp, bottom = 160.dp).withPageTopPadding(),
            ) {
                items(hiddenTracks, key = { it.id }) { track ->
                    TrackRow(track = track, playing = false, onClick = { pendingTrack = track })
                }
            }
        }
    }
    ConfirmSettingsDialog(
        show = pendingTrack != null,
        title = "恢复显示",
        summary = "恢复显示“${pendingTrack?.title.orEmpty()}”吗？",
        onDismiss = { pendingTrack = null },
        onConfirm = { pendingTrack?.let(controller::restoreHiddenTrack) },
    )
    ConfirmSettingsDialog(
        show = restoreAll,
        title = "全部恢复",
        summary = "恢复全部 ${hiddenTracks.size} 首被隐藏的歌曲吗？",
        onDismiss = { restoreAll = false },
        onConfirm = controller::restoreAllHiddenTracks,
    )
}

@Composable
private fun BackupSettingsPage(controller: AppController, state: AppUiState, wide: Boolean) {
    var message by remember { mutableStateOf<String?>(null) }
    var failed by remember { mutableStateOf(false) }
    SettingsPageFrame(controller, state, wide, SettingsPage.BACKUP) {
        Column(Modifier.fillMaxSize().padding(top = LocalPageTopPadding.current + 12.dp)) {
            SettingsCard {
                ArrowPreference(
                    title = "备份",
                    summary = "备份歌单、听歌统计、设置项",
                    onClick = {
                        val path = chooseWithWindowsFileDialog(
                            title = "备份",
                            initialDirectory = state.settings.musicFolder,
                            filterName = "Melox 备份",
                            filterPattern = "*.${BackupManager.EXTENSION}",
                            defaultFileName = "Melox-${LocalDate.now()}.${BackupManager.EXTENSION}",
                            defaultExtension = BackupManager.EXTENSION,
                        )
                        if (path != null) {
                            val result = controller.backup(path)
                            failed = result.isFailure
                            message = result.fold({ "备份已保存" }, { it.message ?: "备份失败" })
                        }
                    },
                )
                ArrowPreference("恢复", onClick = {
                    val path = chooseWithWindowsFileDialog(
                        title = "恢复备份",
                        initialDirectory = state.settings.musicFolder,
                        filterName = "Melox 备份",
                        filterPattern = "*.${BackupManager.EXTENSION}",
                    )
                    if (path != null) {
                        val result = controller.restoreBackup(path)
                        failed = result.isFailure
                        message = result.fold({ "备份已恢复" }, { it.message ?: "恢复失败" })
                    }
                })
            }
            message?.let {
                Text(
                    it,
                    modifier = Modifier.padding(horizontal = 24.dp),
                    color = if (failed) MiuixTheme.colorScheme.error else MiuixTheme.colorScheme.primary,
                    style = MiuixTheme.textStyles.body2,
                )
            }
        }
    }
}

@Composable
private fun LaboratorySettingsPage(controller: AppController, state: AppUiState, wide: Boolean) {
    SettingsPageFrame(controller, state, wide, SettingsPage.LABORATORY) {
        Column(Modifier.padding(top = LocalPageTopPadding.current + 12.dp)) {
            SettingsCard {
                SwitchPreference(
                    title = "使用文件夹作为歌单",
                    summary = "将音乐目录中的文件夹显示为歌单",
                    checked = state.settings.folderPlaylistsEnabled,
                    onCheckedChange = controller::setFolderPlaylistsEnabled,
                )
            }
        }
    }
}

@Composable
private fun AboutSettingsPage(controller: AppController, state: AppUiState, wide: Boolean) {
    val icon = remember {
        BitmapPainter(requireNotNull(ClassLoader.getSystemResourceAsStream("icon.png")).use(::loadImageBitmap))
    }
    SettingsPageFrame(controller, state, wide, SettingsPage.ABOUT) {
        LazyColumn(
            state = LocalSettingsListState.current ?: rememberLazyListState(),
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(top = 72.dp, bottom = 160.dp).withPageTopPadding(),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            item {
                Image(icon, "Melox for Windows", modifier = Modifier.size(96.dp).clip(androidx.compose.foundation.shape.RoundedCornerShape(24.dp)))
                Spacer(Modifier.height(16.dp))
                Text("Melox for Windows", style = MiuixTheme.textStyles.title1, fontWeight = FontWeight.SemiBold)
                Text(APP_VERSION, style = MiuixTheme.textStyles.body2, color = MiuixTheme.colorScheme.onSurfaceVariantSummary)
                Spacer(Modifier.height(64.dp))
            }
            item {
                SettingsCard {
                    ArrowPreference(
                        "项目仓库",
                        onClick = { openOfficialLink("https://github.com/kvetc/Melox-for-Windows") },
                        endActions = { AboutLinkLabel("Github") },
                    )
                    ArrowPreference(
                        "开发者",
                        onClick = { openOfficialLink("https://github.com/kvetc") },
                        endActions = { AboutLinkLabel("Aphasia") },
                    )
                    ArrowPreference(
                        "开源协议",
                        onClick = { openBundledLicense("licenses/GPL-3.0.txt") },
                        endActions = { AboutLinkLabel("GPL-3.0") },
                    )
                    ArrowPreference("开放源代码许可", onClick = { controller.openSettingsPage(SettingsPage.THIRD_PARTY) })
                    ArrowPreference("赞助支持", onClick = { controller.openSettingsPage(SettingsPage.SPONSOR) })
                }
            }
        }
    }
}

@Composable
private fun AboutLinkLabel(text: String) {
    Text(text, style = MiuixTheme.textStyles.body2, color = MiuixTheme.colorScheme.onSurfaceVariantActions)
}

@Composable
private fun SponsorSettingsPage(controller: AppController, state: AppUiState, wide: Boolean) {
    SettingsPageFrame(controller, state, wide, SettingsPage.SPONSOR) {
        Column(Modifier.padding(top = LocalPageTopPadding.current + 12.dp)) {
            SettingsCard {
                Text(
                    "感谢您使用本项目，想要支持的话，前往本项目的仓库点个 Star 就好啦~",
                    modifier = Modifier.padding(20.dp),
                    style = MiuixTheme.textStyles.body1,
                )
            }
        }
    }
}

@Composable
internal fun SettingsPageFrame(
    controller: AppController,
    state: AppUiState,
    wide: Boolean,
    page: SettingsPage,
    actions: @Composable androidx.compose.foundation.layout.RowScope.() -> Unit = {},
    bottomContent: @Composable () -> Unit = {},
    content: @Composable () -> Unit,
) {
    val listState = remember(page) { LazyListState() }
    PageFrame(
        title = page.title,
        wide = wide,
        secondaryPage = true,
        secondaryTitleStart = 72.dp,
        showScrollbar = false,
        showSearchAction = false,
        navigationIcon = {
            GlassIconButton(onClick = controller::closeSettingsPage) {
                Icon(MiuixIcons.Symbol.ChevronBackward.toImageVector(), "返回", modifier = Modifier.size(28.dp))
            }
        },
        actions = actions,
        bottomContent = bottomContent,
    ) {
        SyncPageScrollState(listState, wide)
        CompositionLocalProvider(LocalSettingsListState provides listState) {
            Box(Modifier.fillMaxSize().pageNestedScroll()) {
                content()
            }
        }
    }
}

@Composable
internal fun GroupTitle(text: String, modifier: Modifier = Modifier) {
    Text(
        text = text,
        modifier = modifier.padding(horizontal = 28.dp, vertical = 8.dp),
        style = MiuixTheme.textStyles.subtitle.copy(fontWeight = FontWeight.SemiBold),
        color = MiuixTheme.colorScheme.onBackgroundVariant,
    )
}

@Composable
internal fun SettingsCard(content: @Composable () -> Unit) {
    Card(Modifier.fillMaxWidth().padding(horizontal = 16.dp).padding(bottom = 12.dp)) {
        content()
    }
}

@Composable
private fun SettingsEmptyMessage(text: String) {
    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        Text(text, color = MiuixTheme.colorScheme.onSurfaceVariantSummary)
    }
}

@Composable
internal fun ConfirmSettingsDialog(
    show: Boolean,
    title: String,
    summary: String,
    onDismiss: () -> Unit,
    onConfirm: () -> Unit,
) {
    MeloxDialog(
        show = show,
        backdrop = LocalMeloxBackdrop.current,
        title = title,
        summary = summary,
        onDismissRequest = onDismiss,
    ) {
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Button(onClick = onDismiss, modifier = Modifier.weight(1f)) { Text("取消") }
            Button(
                onClick = {
                    onConfirm()
                    onDismiss()
                },
                colors = ButtonDefaults.buttonColorsPrimary(),
                modifier = Modifier.weight(1f),
            ) { Text("确认") }
        }
    }
}
