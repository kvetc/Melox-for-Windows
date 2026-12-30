package com.melox.player.settings

import com.melox.player.model.LyricAnimationMode
import com.melox.player.model.LyricsFormatPriority
import com.melox.player.model.LyricsSourcePriority
import com.melox.player.model.LyricsTranslationLanguage
import java.nio.file.Files
import java.nio.file.Path
import java.nio.file.StandardCopyOption
import java.util.Properties

private const val KEY_MUSIC_FOLDER = "music.folder"
private const val KEY_VOLUME = "playback.volume"
private const val KEY_THEME = "appearance.theme"
private const val KEY_CIRCULAR_ARTWORK = "player.circular.artwork"
private const val KEY_PLAYBACK_BACKGROUND = "player.background"
private const val KEY_DYNAMIC_FLOW_STYLE = "player.flow.style"
private const val KEY_BLUR_ENABLED = "appearance.blur"
private const val KEY_IMMERSIVE_MODE = "player.immersive"
private const val KEY_DISPLAY_SCALE = "appearance.display.scale"
private const val KEY_MUSIC_SORT_FIELD = "sort.music.field"
private const val KEY_MUSIC_SORT_DESCENDING = "sort.music.descending"
private const val KEY_ALBUM_SORT_FIELD = "sort.album.field"
private const val KEY_ALBUM_SORT_DESCENDING = "sort.album.descending"
private const val KEY_ARTIST_SORT_FIELD = "sort.artist.field"
private const val KEY_ARTIST_SORT_DESCENDING = "sort.artist.descending"
private const val KEY_FOLDER_SORT_FIELD = "sort.folder.field"
private const val KEY_FOLDER_SORT_DESCENDING = "sort.folder.descending"
private const val KEY_PLAYLIST_SORT_FIELD = "sort.playlist.field"
private const val KEY_PLAYLIST_SORT_DESCENDING = "sort.playlist.descending"
private const val KEY_FOLDER_PLAYLISTS = "playlist.folders.enabled"
private const val KEY_REFRESH_ON_START = "scan.refresh.on.start"
private const val KEY_SKIP_SHORT_AUDIO = "scan.skip.short.audio"
private const val KEY_DEFAULT_HOME = "home.default"
private const val KEY_REPLAY_GAIN = "audio.replay.gain"
private const val KEY_PAUSE_FADE = "audio.pause.fade"
private const val KEY_TRANSITION_MODE = "audio.transition.mode"
private const val KEY_CROSSFADE_SECONDS = "audio.crossfade.seconds"
private const val KEY_SMART_REPEAT_ONE = "audio.smart.repeat.one"
private const val KEY_PLAYBACK_SPEED = "playback.speed"
private const val KEY_AUTO_PLAY = "playback.auto.play"
private const val KEY_PREVIOUS_RESTARTS = "playback.previous.restarts"
private const val KEY_START_FROM_BEGINNING = "playback.start.from.beginning"
private const val KEY_CLOSE_WINDOW_ACTION = "window.close.action"
private const val KEY_SLEEP_TIMER_SECONDS = "playback.sleep.timer.seconds"
private const val KEY_AUTO_EXTEND_SLEEP_TIMER = "playback.sleep.timer.auto.extend"
private const val KEY_LYRIC_FONT_SCALE = "lyrics.font.scale"
private const val KEY_AUTO_LYRIC_SIZE = "lyrics.font.auto.size"
private const val KEY_LYRIC_FONT_WEIGHT = "lyrics.font.weight"
private const val KEY_LYRIC_ANIMATION_MODE = "lyrics.animation.mode"
private const val KEY_LYRIC_BLUR = "lyrics.blur"
private const val KEY_LYRIC_LONG_NOTE_GLOW = "lyrics.long.note.glow"
private const val KEY_LYRIC_ADVANCE = "lyrics.advance"
private const val KEY_SHOW_LYRICS_TRANSLATION = "lyrics.translation.show"
private const val KEY_SHOW_LYRICS_ROMANIZATION = "lyrics.romanization.show"
private const val KEY_LYRICS_TRANSLATION_LANGUAGE = "lyrics.translation.language"
private const val KEY_SHOW_MINI_PLAYER_LYRICS = "lyrics.mini.show"
private const val KEY_SHOW_ARTWORK_LYRICS = "lyrics.artwork.show"
private const val KEY_ARTWORK_LYRIC_TEXT_SIZE = "lyrics.artwork.size"
private const val KEY_LYRICS_SOURCE_PRIORITY = "lyrics.source.priority"
private const val KEY_LYRICS_FORMAT_PRIORITY = "lyrics.format.priority"
private const val KEY_DESKTOP_LYRICS_ENABLED = "lyrics.desktop.enabled"
private const val KEY_DESKTOP_LYRICS_ALIGNMENT = "lyrics.desktop.alignment"
private const val KEY_DESKTOP_LYRICS_TRANSLATION = "lyrics.desktop.translation"
private const val KEY_DESKTOP_LYRICS_NEXT = "lyrics.desktop.next"
private const val KEY_DESKTOP_LYRICS_SECONDARY_CONTENT = "lyrics.desktop.secondary.content"
private const val KEY_DESKTOP_LYRICS_MAIN_FONT_SIZE = "lyrics.desktop.main.font.size"
private const val KEY_DESKTOP_LYRICS_SECONDARY_FONT_SIZE = "lyrics.desktop.secondary.font.size"
private const val KEY_DESKTOP_LYRICS_TEXT_WEIGHT = "lyrics.desktop.text.weight"
private const val KEY_DESKTOP_LYRICS_HIDE_FULLSCREEN = "lyrics.desktop.hide.fullscreen"
private const val KEY_DESKTOP_LYRICS_HIDE_PAUSE = "lyrics.desktop.hide.pause"
private const val KEY_DESKTOP_LYRICS_HIDE_NO_LYRICS = "lyrics.desktop.hide.no.lyrics"
private const val KEY_DESKTOP_LYRICS_LOCK = "lyrics.desktop.lock"
private const val KEY_DESKTOP_LYRICS_CARD_STYLE = "lyrics.desktop.card.style"
private const val KEY_DESKTOP_LYRICS_LEGACY_CARD_BACKGROUND = "lyrics.desktop.card.background"
private const val KEY_DESKTOP_LYRICS_BACKGROUND_OPACITY = "lyrics.desktop.background.opacity"
private const val KEY_DESKTOP_LYRICS_TOP_INFO = "lyrics.desktop.top.info"
private const val KEY_DESKTOP_LYRICS_X = "lyrics.desktop.x"
private const val KEY_DESKTOP_LYRICS_Y = "lyrics.desktop.y"
private const val KEY_DESKTOP_LYRICS_W = "lyrics.desktop.w"
private const val KEY_DESKTOP_LYRICS_H = "lyrics.desktop.h"
private const val KEY_DESKTOP_LYRICS_GEOMETRY_VERSION = "lyrics.desktop.geometry.version"
private const val KEY_RIGHT_CLICK_MENU_STYLE = "menu.right.click.style"

enum class DesktopLyricsAlignment(val title: String, val wireValue: String) {
    LEFT("靠左", "left"),
    CENTER("居中", "center"),
    RIGHT("靠右", "right"),
}

enum class DesktopLyricsCardStyle(val title: String, val wireValue: String) {
    TRANSPARENT("透明", "transparent"),
    DARK("深色", "dark"),
    LIGHT("浅色", "light"),
}

enum class DesktopLyricsSecondaryContent(val title: String, val wireValue: String) {
    NONE("无", "none"),
    AUTO("自动", "auto"),
    TRANSLATION("歌词翻译", "translation"),
    NEXT("下一句歌词", "next"),
}

data class DesktopLyricsSettings(
    val enabled: Boolean = false,
    val alignment: DesktopLyricsAlignment = DesktopLyricsAlignment.CENTER,
    val secondaryContent: DesktopLyricsSecondaryContent = DesktopLyricsSecondaryContent.AUTO,
    val mainFontSizeSp: Int = 28,
    val secondaryFontSizeSp: Int = 20,
    val textWeight: Int = 500,
    val hideOnFullscreen: Boolean = true,
    val hideOnPause: Boolean = true,
    val hideWhenNoLyrics: Boolean = false,
    val lockPosition: Boolean = false,
    val cardStyle: DesktopLyricsCardStyle = DesktopLyricsCardStyle.TRANSPARENT,
    val backgroundOpacityPercent: Int = 100,
    val topInfo: Boolean = false,
    val x: Int = -1,
    val y: Int = -1,
    val width: Int = 600,
    val height: Int = 92,
)

enum class ThemeMode { SYSTEM, LIGHT, DARK }

enum class RightClickMenuStyle(val title: String) {
    AUTO("自动"),
    PREFER_SHEET("优先使用底部抽屉"),
    PREFER_CONTEXT("优先使用右键菜单"),
}

internal fun shouldUseRightClickMenu(style: RightClickMenuStyle, wide: Boolean): Boolean = when (style) {
    RightClickMenuStyle.AUTO -> wide
    RightClickMenuStyle.PREFER_SHEET -> false
    RightClickMenuStyle.PREFER_CONTEXT -> true
}

enum class CloseWindowAction(val title: String) {
    MINIMIZE_TO_TRAY("最小化到托盘"),
    MINIMIZE_TO_TRAY_AND_PAUSE("最小化到托盘并暂停播放"),
    CLOSE_APP("关闭应用"),
}

enum class PlaybackBackgroundStyle(val title: String) {
    BLURRED_ARTWORK("模糊封面"),
    DYNAMIC_FLOW("动态流光"),
}

enum class PlaybackColorStyle(val title: String) {
    THEME("跟随深浅色主题"),
    LIGHT("浅色流光"),
    DARK("深色流光"),
    ADAPTIVE("自适应"),
    ;

    fun isDark(appDark: Boolean, artworkDark: Boolean? = null): Boolean = when (this) {
        THEME -> appDark
        LIGHT -> false
        DARK -> true
        ADAPTIVE -> artworkDark ?: appDark
    }
}

data class AppSettings(
    val musicFolder: Path,
    val customMusicFolders: List<Path> = emptyList(),
    val volume: Int = 80,
    val themeMode: ThemeMode = ThemeMode.SYSTEM,
    val circularArtwork: Boolean = false,
    val playbackBackgroundStyle: PlaybackBackgroundStyle = PlaybackBackgroundStyle.DYNAMIC_FLOW,
    val dynamicFlowStyle: PlaybackColorStyle = PlaybackColorStyle.THEME,
    val blurEnabled: Boolean = true,
    val immersiveMode: Boolean = false,
    val displayScalePercent: Int = 100,
    val rightClickMenuStyle: RightClickMenuStyle = RightClickMenuStyle.AUTO,
    val defaultHome: String = "HOME",
    val refreshLibraryOnStart: Boolean = true,
    val skipShortAudio: Boolean = false,
    val replayGainEnabled: Boolean = true,
    val playbackPauseFade: Boolean = true,
    val trackTransitionMode: TrackTransitionMode = TrackTransitionMode.DEFAULT,
    val crossfadeSeconds: Int = 4,
    val smartTransitionOnRepeatOne: Boolean = true,
    val playbackSpeed: Float = 1f,
    val autoPlayOnStart: Boolean = false,
    val previousTrackRestarts: Boolean = false,
    val startPlaybackFromBeginning: Boolean = false,
    val closeWindowAction: CloseWindowAction = CloseWindowAction.MINIMIZE_TO_TRAY,
    val sleepTimerSeconds: Int = 600,
    val autoExtendSleepTimer: Boolean = false,
    val lyricFontScale: Float = 1f,
    val autoLyricSize: Boolean = true,
    val lyricFontWeight: Int = 600,
    val lyricAnimationMode: LyricAnimationMode = LyricAnimationMode.CURRENT_LINE,
    val lyricBlurEnabled: Boolean = true,
    val lyricLongNoteGlowEnabled: Boolean = true,
    val lyricAdvanceEnabled: Boolean = false,
    val showLyricsTranslation: Boolean = true,
    val showLyricsRomanization: Boolean = true,
    val lyricsTranslationLanguage: LyricsTranslationLanguage = LyricsTranslationLanguage.AUTO,
    val showMiniPlayerLyrics: Boolean = true,
    val showArtworkLyrics: Boolean = false,
    val artworkLyricTextSizeSp: Int = 16,
    val lyricsSourcePriority: LyricsSourcePriority = LyricsSourcePriority.EMBEDDED,
    val lyricsFormatPriority: LyricsFormatPriority = LyricsFormatPriority.LRC,
    val desktopLyrics: DesktopLyricsSettings = DesktopLyricsSettings(),
    val hiddenTrackPaths: Set<String> = emptySet(),
    val hiddenFolderPaths: Set<String> = emptySet(),
    val musicSortField: String = "TITLE",
    val musicSortDescending: Boolean = false,
    val albumSortField: String = "ALBUM",
    val albumSortDescending: Boolean = false,
    val artistSortField: String = "NAME",
    val artistSortDescending: Boolean = false,
    val folderSortField: String = "NAME",
    val folderSortDescending: Boolean = false,
    val playlistSortField: String = "CUSTOM",
    val playlistSortDescending: Boolean = false,
    val folderPlaylistsEnabled: Boolean = false,
    val keyboardShortcuts: Map<ShortcutAction, KeyCombo?> = emptyMap(),
)

class SettingsStore(
    val directory: Path = defaultDirectory(),
) {
    private val file = directory.resolve("settings.properties")

    fun load(): AppSettings {
        val properties = Properties()
        runCatching {
            if (Files.isRegularFile(file)) Files.newInputStream(file).use(properties::load)
        }
        return settingsFromProperties(properties)
    }

    fun save(settings: AppSettings) {
        runCatching {
            Files.createDirectories(directory)
            val temporary = directory.resolve("settings.properties.tmp")
            Files.newOutputStream(temporary).use { settings.toProperties().store(it, "Melox") }
            runCatching { Files.move(temporary, file, StandardCopyOption.ATOMIC_MOVE, StandardCopyOption.REPLACE_EXISTING) }
                .getOrElse { Files.move(temporary, file, StandardCopyOption.REPLACE_EXISTING) }
        }
    }

    companion object {
        private fun defaultDirectory(): Path {
            val localAppData = System.getenv("LOCALAPPDATA")?.takeIf(String::isNotBlank)
            return if (localAppData != null) Path.of(localAppData, "Melox")
            else Path.of(System.getProperty("user.home"), ".melox")
        }
    }
}

internal fun settingsFromProperties(properties: Properties): AppSettings {
    val defaultFolder = Path.of(System.getProperty("user.home"), "Music")
    val folder = properties.getProperty(KEY_MUSIC_FOLDER)?.takeIf(String::isNotBlank)?.let(Path::of) ?: defaultFolder
    val savedDesktopWidth = properties.getProperty(KEY_DESKTOP_LYRICS_W)?.toIntOrNull() ?: 600
    val savedDesktopHeight = properties.getProperty(KEY_DESKTOP_LYRICS_H)?.toIntOrNull() ?: 92
    val repairDesktopGeometry = properties.getProperty(KEY_DESKTOP_LYRICS_GEOMETRY_VERSION)?.toIntOrNull() != 1 &&
        savedDesktopWidth <= 340 && savedDesktopHeight <= 150
    return AppSettings(
        musicFolder = folder,
        customMusicFolders = properties.readPaths("scan.custom").map(Path::of),
        volume = properties.getProperty(KEY_VOLUME)?.toIntOrNull()?.coerceIn(0, 100) ?: 80,
        themeMode = runCatching { ThemeMode.valueOf(properties.getProperty(KEY_THEME).orEmpty()) }.getOrDefault(ThemeMode.SYSTEM),
        circularArtwork = properties.getProperty(KEY_CIRCULAR_ARTWORK, "false").toBoolean(),
        playbackBackgroundStyle = runCatching {
            PlaybackBackgroundStyle.valueOf(properties.getProperty(KEY_PLAYBACK_BACKGROUND).orEmpty())
        }.getOrDefault(PlaybackBackgroundStyle.DYNAMIC_FLOW),
        dynamicFlowStyle = runCatching {
            PlaybackColorStyle.valueOf(properties.getProperty(KEY_DYNAMIC_FLOW_STYLE).orEmpty())
        }.getOrDefault(PlaybackColorStyle.THEME),
        blurEnabled = properties.getProperty(KEY_BLUR_ENABLED, "true").toBoolean(),
        immersiveMode = properties.getProperty(KEY_IMMERSIVE_MODE, "false").toBoolean(),
        displayScalePercent = normalizeDisplayScalePercent(properties.getProperty(KEY_DISPLAY_SCALE)?.toIntOrNull() ?: 100),
        rightClickMenuStyle = runCatching {
            RightClickMenuStyle.valueOf(properties.getProperty(KEY_RIGHT_CLICK_MENU_STYLE).orEmpty())
        }.getOrDefault(RightClickMenuStyle.AUTO),
        defaultHome = properties.getProperty(KEY_DEFAULT_HOME, "HOME"),
        refreshLibraryOnStart = properties.getProperty(KEY_REFRESH_ON_START, "true").toBoolean(),
        skipShortAudio = properties.getProperty(KEY_SKIP_SHORT_AUDIO, "false").toBoolean(),
        replayGainEnabled = properties.getProperty(KEY_REPLAY_GAIN, "true").toBoolean(),
        playbackPauseFade = properties.getProperty(KEY_PAUSE_FADE, "true").toBoolean(),
        trackTransitionMode = runCatching {
            TrackTransitionMode.valueOf(properties.getProperty(KEY_TRANSITION_MODE).orEmpty())
        }.getOrDefault(TrackTransitionMode.DEFAULT),
        crossfadeSeconds = normalizeCrossfadeSeconds(properties.getProperty(KEY_CROSSFADE_SECONDS)?.toIntOrNull() ?: 4),
        smartTransitionOnRepeatOne = properties.getProperty(KEY_SMART_REPEAT_ONE, "true").toBoolean(),
        playbackSpeed = normalizePlaybackSpeed(properties.getProperty(KEY_PLAYBACK_SPEED)?.toFloatOrNull() ?: 1f),
        autoPlayOnStart = properties.getProperty(KEY_AUTO_PLAY, "false").toBoolean(),
        previousTrackRestarts = properties.getProperty(KEY_PREVIOUS_RESTARTS, "false").toBoolean(),
        startPlaybackFromBeginning = properties.getProperty(KEY_START_FROM_BEGINNING, "false").toBoolean(),
        closeWindowAction = runCatching {
            CloseWindowAction.valueOf(properties.getProperty(KEY_CLOSE_WINDOW_ACTION).orEmpty())
        }.getOrDefault(CloseWindowAction.MINIMIZE_TO_TRAY),
        sleepTimerSeconds = properties.getProperty(KEY_SLEEP_TIMER_SECONDS)?.toIntOrNull()?.coerceIn(0, 86_399) ?: 600,
        autoExtendSleepTimer = properties.getProperty(KEY_AUTO_EXTEND_SLEEP_TIMER, "false").toBoolean(),
        lyricFontScale = normalizeLyricFontScale(properties.getProperty(KEY_LYRIC_FONT_SCALE)?.toFloatOrNull() ?: 1f),
        autoLyricSize = properties.getProperty(KEY_AUTO_LYRIC_SIZE, "true").toBoolean(),
        lyricFontWeight = normalizeLyricFontWeight(properties.getProperty(KEY_LYRIC_FONT_WEIGHT)?.toIntOrNull() ?: 600),
        lyricAnimationMode = runCatching {
            LyricAnimationMode.valueOf(properties.getProperty(KEY_LYRIC_ANIMATION_MODE).orEmpty())
        }.getOrDefault(LyricAnimationMode.CURRENT_LINE),
        lyricBlurEnabled = properties.getProperty(KEY_LYRIC_BLUR, "true").toBoolean(),
        lyricLongNoteGlowEnabled = properties.getProperty(KEY_LYRIC_LONG_NOTE_GLOW, "true").toBoolean(),
        lyricAdvanceEnabled = properties.getProperty(KEY_LYRIC_ADVANCE, "false").toBoolean(),
        showLyricsTranslation = properties.getProperty(KEY_SHOW_LYRICS_TRANSLATION, "true").toBoolean(),
        showLyricsRomanization = properties.getProperty(KEY_SHOW_LYRICS_ROMANIZATION, "true").toBoolean(),
        lyricsTranslationLanguage = runCatching {
            LyricsTranslationLanguage.valueOf(properties.getProperty(KEY_LYRICS_TRANSLATION_LANGUAGE).orEmpty())
        }.getOrDefault(LyricsTranslationLanguage.AUTO),
        showMiniPlayerLyrics = properties.getProperty(KEY_SHOW_MINI_PLAYER_LYRICS, "true").toBoolean(),
        showArtworkLyrics = properties.getProperty(KEY_SHOW_ARTWORK_LYRICS, "false").toBoolean(),
        artworkLyricTextSizeSp = properties.getProperty(KEY_ARTWORK_LYRIC_TEXT_SIZE)?.toIntOrNull()?.coerceIn(12, 24) ?: 16,
        lyricsSourcePriority = runCatching {
            LyricsSourcePriority.valueOf(properties.getProperty(KEY_LYRICS_SOURCE_PRIORITY).orEmpty())
        }.getOrDefault(LyricsSourcePriority.EMBEDDED),
        lyricsFormatPriority = runCatching {
            LyricsFormatPriority.valueOf(properties.getProperty(KEY_LYRICS_FORMAT_PRIORITY).orEmpty())
        }.getOrDefault(LyricsFormatPriority.LRC),
        desktopLyrics = DesktopLyricsSettings(
            enabled = properties.getProperty(KEY_DESKTOP_LYRICS_ENABLED, "false").toBoolean(),
            alignment = DesktopLyricsAlignment.entries.firstOrNull {
                it.wireValue == properties.getProperty(KEY_DESKTOP_LYRICS_ALIGNMENT, "center")
            } ?: DesktopLyricsAlignment.LEFT,
            secondaryContent = DesktopLyricsSecondaryContent.entries.firstOrNull {
                it.wireValue == properties.getProperty(KEY_DESKTOP_LYRICS_SECONDARY_CONTENT)
            } ?: when {
                properties.getProperty(KEY_DESKTOP_LYRICS_NEXT, "false").toBoolean() &&
                    properties.getProperty(KEY_DESKTOP_LYRICS_TRANSLATION, "true").toBoolean() ->
                    DesktopLyricsSecondaryContent.AUTO
                properties.getProperty(KEY_DESKTOP_LYRICS_NEXT, "false").toBoolean() ->
                    DesktopLyricsSecondaryContent.NEXT
                properties.getProperty(KEY_DESKTOP_LYRICS_TRANSLATION, "true").toBoolean() ->
                    DesktopLyricsSecondaryContent.TRANSLATION
                else -> DesktopLyricsSecondaryContent.NONE
            },
            mainFontSizeSp = properties.getProperty(KEY_DESKTOP_LYRICS_MAIN_FONT_SIZE)?.toIntOrNull()?.coerceIn(12, 48) ?: 28,
            secondaryFontSizeSp = properties.getProperty(KEY_DESKTOP_LYRICS_SECONDARY_FONT_SIZE)?.toIntOrNull()?.coerceIn(12, 48) ?: 20,
            textWeight = properties.getProperty(KEY_DESKTOP_LYRICS_TEXT_WEIGHT)?.toIntOrNull()?.coerceIn(300, 800) ?: 500,
            hideOnFullscreen = properties.getProperty(KEY_DESKTOP_LYRICS_HIDE_FULLSCREEN, "true").toBoolean(),
            hideOnPause = properties.getProperty(KEY_DESKTOP_LYRICS_HIDE_PAUSE, "true").toBoolean(),
            hideWhenNoLyrics = properties.getProperty(KEY_DESKTOP_LYRICS_HIDE_NO_LYRICS, "false").toBoolean(),
            lockPosition = properties.getProperty(KEY_DESKTOP_LYRICS_LOCK, "false").toBoolean(),
            cardStyle = DesktopLyricsCardStyle.entries.firstOrNull {
                it.wireValue == properties.getProperty(KEY_DESKTOP_LYRICS_CARD_STYLE)
            } ?: if (properties.getProperty(KEY_DESKTOP_LYRICS_LEGACY_CARD_BACKGROUND) == null) {
                DesktopLyricsCardStyle.TRANSPARENT
            } else if (properties.getProperty(KEY_DESKTOP_LYRICS_LEGACY_CARD_BACKGROUND).toBoolean()) {
                DesktopLyricsCardStyle.DARK
            } else {
                DesktopLyricsCardStyle.TRANSPARENT
            },
            backgroundOpacityPercent = properties.getProperty(KEY_DESKTOP_LYRICS_BACKGROUND_OPACITY)?.toIntOrNull()?.coerceIn(0, 100) ?: 100,
            topInfo = properties.getProperty(KEY_DESKTOP_LYRICS_TOP_INFO, "false").toBoolean(),

            x = if (repairDesktopGeometry) -1 else properties.getProperty(KEY_DESKTOP_LYRICS_X)?.toIntOrNull() ?: -1,
            y = if (repairDesktopGeometry) -1 else properties.getProperty(KEY_DESKTOP_LYRICS_Y)?.toIntOrNull() ?: -1,
            width = if (repairDesktopGeometry) 600 else savedDesktopWidth.coerceIn(300, 1_600),
            height = if (repairDesktopGeometry) 92 else savedDesktopHeight.coerceIn(80, 900),
        ),
        hiddenTrackPaths = properties.readPaths("hidden.track").toSet(),
        hiddenFolderPaths = properties.readPaths("hidden.folder").toSet(),
        musicSortField = properties.getProperty(KEY_MUSIC_SORT_FIELD, "TITLE"),
        musicSortDescending = properties.getProperty(KEY_MUSIC_SORT_DESCENDING, "false").toBoolean(),
        albumSortField = properties.getProperty(KEY_ALBUM_SORT_FIELD, "ALBUM"),
        albumSortDescending = properties.getProperty(KEY_ALBUM_SORT_DESCENDING, "false").toBoolean(),
        artistSortField = properties.getProperty(KEY_ARTIST_SORT_FIELD, "NAME"),
        artistSortDescending = properties.getProperty(KEY_ARTIST_SORT_DESCENDING, "false").toBoolean(),
        folderSortField = properties.getProperty(KEY_FOLDER_SORT_FIELD, "NAME"),
        folderSortDescending = properties.getProperty(KEY_FOLDER_SORT_DESCENDING, "false").toBoolean(),
        playlistSortField = properties.getProperty(KEY_PLAYLIST_SORT_FIELD, "CUSTOM"),
        playlistSortDescending = properties.getProperty(KEY_PLAYLIST_SORT_DESCENDING, "false").toBoolean(),
        folderPlaylistsEnabled = properties.getProperty(KEY_FOLDER_PLAYLISTS, "false").toBoolean(),
        keyboardShortcuts = buildMap {
            ShortcutAction.entries.forEach { action ->
                val raw = properties.getProperty("shortcut.${action.id}")
                if (raw == "cleared") {
                    put(action, null)
                } else {
                    KeyCombo.parse(raw)?.let { put(action, it) }
                }
            }
        },
    )
}

internal fun AppSettings.toProperties(): Properties = Properties().apply {
    setProperty(KEY_MUSIC_FOLDER, musicFolder.toAbsolutePath().normalize().toString())
    writePaths("scan.custom", customMusicFolders.map { it.toAbsolutePath().normalize().toString() })
    setProperty(KEY_VOLUME, volume.coerceIn(0, 100).toString())
    setProperty(KEY_THEME, themeMode.name)
    setProperty(KEY_CIRCULAR_ARTWORK, circularArtwork.toString())
    setProperty(KEY_PLAYBACK_BACKGROUND, playbackBackgroundStyle.name)
    setProperty(KEY_DYNAMIC_FLOW_STYLE, dynamicFlowStyle.name)
    setProperty(KEY_BLUR_ENABLED, blurEnabled.toString())
    setProperty(KEY_IMMERSIVE_MODE, immersiveMode.toString())
    setProperty(KEY_DISPLAY_SCALE, normalizeDisplayScalePercent(displayScalePercent).toString())
    setProperty(KEY_RIGHT_CLICK_MENU_STYLE, rightClickMenuStyle.name)
    setProperty(KEY_DEFAULT_HOME, defaultHome)
    setProperty(KEY_REFRESH_ON_START, refreshLibraryOnStart.toString())
    setProperty(KEY_SKIP_SHORT_AUDIO, skipShortAudio.toString())
    setProperty(KEY_REPLAY_GAIN, replayGainEnabled.toString())
    setProperty(KEY_PAUSE_FADE, playbackPauseFade.toString())
    setProperty(KEY_TRANSITION_MODE, trackTransitionMode.name)
    setProperty(KEY_CROSSFADE_SECONDS, normalizeCrossfadeSeconds(crossfadeSeconds).toString())
    setProperty(KEY_SMART_REPEAT_ONE, smartTransitionOnRepeatOne.toString())
    setProperty(KEY_PLAYBACK_SPEED, normalizePlaybackSpeed(playbackSpeed).toString())
    setProperty(KEY_AUTO_PLAY, autoPlayOnStart.toString())
    setProperty(KEY_PREVIOUS_RESTARTS, previousTrackRestarts.toString())
    setProperty(KEY_START_FROM_BEGINNING, startPlaybackFromBeginning.toString())
    setProperty(KEY_CLOSE_WINDOW_ACTION, closeWindowAction.name)
    setProperty(KEY_SLEEP_TIMER_SECONDS, sleepTimerSeconds.coerceIn(0, 86_399).toString())
    setProperty(KEY_AUTO_EXTEND_SLEEP_TIMER, autoExtendSleepTimer.toString())
    setProperty(KEY_LYRIC_FONT_SCALE, normalizeLyricFontScale(lyricFontScale).toString())
    setProperty(KEY_AUTO_LYRIC_SIZE, autoLyricSize.toString())
    setProperty(KEY_LYRIC_FONT_WEIGHT, normalizeLyricFontWeight(lyricFontWeight).toString())
    setProperty(KEY_LYRIC_ANIMATION_MODE, lyricAnimationMode.name)
    setProperty(KEY_LYRIC_BLUR, lyricBlurEnabled.toString())
    setProperty(KEY_LYRIC_LONG_NOTE_GLOW, lyricLongNoteGlowEnabled.toString())
    setProperty(KEY_LYRIC_ADVANCE, lyricAdvanceEnabled.toString())
    setProperty(KEY_SHOW_LYRICS_TRANSLATION, showLyricsTranslation.toString())
    setProperty(KEY_SHOW_LYRICS_ROMANIZATION, showLyricsRomanization.toString())
    setProperty(KEY_LYRICS_TRANSLATION_LANGUAGE, lyricsTranslationLanguage.name)
    setProperty(KEY_SHOW_MINI_PLAYER_LYRICS, showMiniPlayerLyrics.toString())
    setProperty(KEY_SHOW_ARTWORK_LYRICS, showArtworkLyrics.toString())
    setProperty(KEY_ARTWORK_LYRIC_TEXT_SIZE, artworkLyricTextSizeSp.coerceIn(12, 24).toString())
    setProperty(KEY_LYRICS_SOURCE_PRIORITY, lyricsSourcePriority.name)
    setProperty(KEY_LYRICS_FORMAT_PRIORITY, lyricsFormatPriority.name)
    setProperty(KEY_DESKTOP_LYRICS_ENABLED, desktopLyrics.enabled.toString())
    setProperty(KEY_DESKTOP_LYRICS_ALIGNMENT, desktopLyrics.alignment.wireValue)
    setProperty(KEY_DESKTOP_LYRICS_SECONDARY_CONTENT, desktopLyrics.secondaryContent.wireValue)
    setProperty(KEY_DESKTOP_LYRICS_MAIN_FONT_SIZE, desktopLyrics.mainFontSizeSp.coerceIn(12, 48).toString())
    setProperty(KEY_DESKTOP_LYRICS_SECONDARY_FONT_SIZE, desktopLyrics.secondaryFontSizeSp.coerceIn(12, 48).toString())
    setProperty(KEY_DESKTOP_LYRICS_TEXT_WEIGHT, desktopLyrics.textWeight.coerceIn(300, 800).toString())
    setProperty(KEY_DESKTOP_LYRICS_HIDE_FULLSCREEN, desktopLyrics.hideOnFullscreen.toString())
    setProperty(KEY_DESKTOP_LYRICS_HIDE_PAUSE, desktopLyrics.hideOnPause.toString())
    setProperty(KEY_DESKTOP_LYRICS_HIDE_NO_LYRICS, desktopLyrics.hideWhenNoLyrics.toString())
    setProperty(KEY_DESKTOP_LYRICS_LOCK, desktopLyrics.lockPosition.toString())
    setProperty(KEY_DESKTOP_LYRICS_CARD_STYLE, desktopLyrics.cardStyle.wireValue)
    setProperty(KEY_DESKTOP_LYRICS_BACKGROUND_OPACITY, desktopLyrics.backgroundOpacityPercent.coerceIn(0, 100).toString())
    setProperty(KEY_DESKTOP_LYRICS_TOP_INFO, desktopLyrics.topInfo.toString())

    setProperty(KEY_DESKTOP_LYRICS_X, desktopLyrics.x.toString())
    setProperty(KEY_DESKTOP_LYRICS_Y, desktopLyrics.y.toString())
    setProperty(KEY_DESKTOP_LYRICS_W, desktopLyrics.width.toString())
    setProperty(KEY_DESKTOP_LYRICS_H, desktopLyrics.height.toString())
    setProperty(KEY_DESKTOP_LYRICS_GEOMETRY_VERSION, "1")
    writePaths("hidden.track", hiddenTrackPaths.sorted())
    writePaths("hidden.folder", hiddenFolderPaths.sorted())
    setProperty(KEY_MUSIC_SORT_FIELD, musicSortField)
    setProperty(KEY_MUSIC_SORT_DESCENDING, musicSortDescending.toString())
    setProperty(KEY_ALBUM_SORT_FIELD, albumSortField)
    setProperty(KEY_ALBUM_SORT_DESCENDING, albumSortDescending.toString())
    setProperty(KEY_ARTIST_SORT_FIELD, artistSortField)
    setProperty(KEY_ARTIST_SORT_DESCENDING, artistSortDescending.toString())
    setProperty(KEY_FOLDER_SORT_FIELD, folderSortField)
    setProperty(KEY_FOLDER_SORT_DESCENDING, folderSortDescending.toString())
    setProperty(KEY_PLAYLIST_SORT_FIELD, playlistSortField)
    setProperty(KEY_PLAYLIST_SORT_DESCENDING, playlistSortDescending.toString())
    setProperty(KEY_FOLDER_PLAYLISTS, folderPlaylistsEnabled.toString())
    keyboardShortcuts.forEach { (action, combo) ->
        setProperty("shortcut.${action.id}", combo?.serialize() ?: "cleared")
    }
}

private fun Properties.readPaths(prefix: String): List<String> {
    val count = getProperty("$prefix.count")?.toIntOrNull()?.coerceIn(0, 100_000) ?: 0
    return (0 until count).mapNotNull { index -> getProperty("$prefix.$index")?.takeIf(String::isNotBlank) }
}

private fun Properties.writePaths(prefix: String, values: List<String>) {
    setProperty("$prefix.count", values.size.toString())
    values.forEachIndexed { index, value -> setProperty("$prefix.$index", value) }
}
