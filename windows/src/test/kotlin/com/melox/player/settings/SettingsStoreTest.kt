package com.melox.player.settings

import com.melox.player.model.LyricAnimationMode
import com.melox.player.model.LyricsFormatPriority
import com.melox.player.model.LyricsSourcePriority
import com.melox.player.model.LyricsTranslationLanguage
import java.nio.file.Path
import kotlin.io.path.createDirectory
import kotlin.test.Test
import kotlin.test.assertEquals
import org.junit.jupiter.api.io.TempDir

class SettingsStoreTest {
    @TempDir
    lateinit var temporaryDirectory: Path

    @Test
    fun settingsSurviveReload() {
        val store = SettingsStore(temporaryDirectory)
        val folder = temporaryDirectory.resolve("Music").createDirectory()
        store.save(
            AppSettings(
                musicFolder = folder,
                volume = 37,
                themeMode = ThemeMode.DARK,
                blurEnabled = false,
                immersiveMode = true,
                musicSortField = "ARTIST",
                musicSortDescending = true,
                albumSortField = "YEAR",
                albumSortDescending = true,
                artistSortField = "ALBUM_COUNT",
                artistSortDescending = true,
                folderSortField = "SONG_COUNT",
                folderSortDescending = true,
                customMusicFolders = listOf(folder.resolve("Extra")),
                defaultHome = "LIBRARY",
                refreshLibraryOnStart = false,
                skipShortAudio = true,
                replayGainEnabled = false,
                playbackPauseFade = false,
                trackTransitionMode = TrackTransitionMode.CROSSFADE,
                crossfadeSeconds = 7,
                smartTransitionOnRepeatOne = false,
                playbackSpeed = 1.55f,
                autoPlayOnStart = true,
                previousTrackRestarts = true,
                startPlaybackFromBeginning = true,
                displayScalePercent = 115,
                rightClickMenuStyle = RightClickMenuStyle.PREFER_CONTEXT,
                closeWindowAction = CloseWindowAction.MINIMIZE_TO_TRAY_AND_PAUSE,
                sleepTimerSeconds = 3_723,
                autoExtendSleepTimer = true,
                lyricFontScale = 1.5f,
                autoLyricSize = false,
                lyricFontWeight = 600,
                lyricAnimationMode = LyricAnimationMode.ALWAYS,
                lyricBlurEnabled = true,
                lyricLongNoteGlowEnabled = false,
                lyricAdvanceEnabled = true,
                showLyricsTranslation = false,
                showLyricsRomanization = false,
                lyricsTranslationLanguage = LyricsTranslationLanguage.ENGLISH,
                showMiniPlayerLyrics = false,
                showArtworkLyrics = true,
                artworkLyricTextSizeSp = 20,
                lyricsSourcePriority = LyricsSourcePriority.SIDECAR,
                lyricsFormatPriority = LyricsFormatPriority.TTML,
                desktopLyrics = DesktopLyricsSettings(
                    enabled = true,
                    alignment = DesktopLyricsAlignment.CENTER,
                    secondaryContent = DesktopLyricsSecondaryContent.NEXT,
                    mainFontSizeSp = 40,
                    secondaryFontSizeSp = 24,
                    textWeight = 600,
                    hideOnFullscreen = false,
                    hideOnPause = false,
                    hideWhenNoLyrics = true,
                    lockPosition = true,
                    cardStyle = DesktopLyricsCardStyle.LIGHT,
                    backgroundOpacityPercent = 65,
                    topInfo = false,

                    x = 120,
                    y = 240,
                    width = 780,
                    height = 320,
                ),
                hiddenTrackPaths = setOf("C:\\Music\\hidden.mp3"),
                hiddenFolderPaths = setOf("C:\\Music\\Hidden"),
                keyboardShortcuts = mapOf(
                    ShortcutAction.PLAY_PAUSE to KeyCombo(67, ctrl = true),
                    ShortcutAction.VOLUME_UP to KeyCombo(122, shift = true),
                    ShortcutAction.NEXT to null,
                ),
            ),
        )
        val restored = SettingsStore(temporaryDirectory).load()
        assertEquals(folder, restored.musicFolder)
        assertEquals(37, restored.volume)
        assertEquals(ThemeMode.DARK, restored.themeMode)
        assertEquals(false, restored.blurEnabled)
        assertEquals(true, restored.immersiveMode)
        assertEquals("ARTIST", restored.musicSortField)
        assertEquals(true, restored.musicSortDescending)
        assertEquals("YEAR", restored.albumSortField)
        assertEquals(true, restored.albumSortDescending)
        assertEquals("ALBUM_COUNT", restored.artistSortField)
        assertEquals(true, restored.artistSortDescending)
        assertEquals("SONG_COUNT", restored.folderSortField)
        assertEquals(true, restored.folderSortDescending)
        assertEquals(listOf(folder.resolve("Extra")), restored.customMusicFolders)
        assertEquals("LIBRARY", restored.defaultHome)
        assertEquals(false, restored.refreshLibraryOnStart)
        assertEquals(true, restored.skipShortAudio)
        assertEquals(false, restored.replayGainEnabled)
        assertEquals(false, restored.playbackPauseFade)
        assertEquals(TrackTransitionMode.CROSSFADE, restored.trackTransitionMode)
        assertEquals(7, restored.crossfadeSeconds)
        assertEquals(false, restored.smartTransitionOnRepeatOne)
        assertEquals(1.55f, restored.playbackSpeed)
        assertEquals(true, restored.autoPlayOnStart)
        assertEquals(true, restored.previousTrackRestarts)
        assertEquals(true, restored.startPlaybackFromBeginning)
        assertEquals(115, restored.displayScalePercent)
        assertEquals(RightClickMenuStyle.PREFER_CONTEXT, restored.rightClickMenuStyle)
        assertEquals(CloseWindowAction.MINIMIZE_TO_TRAY_AND_PAUSE, restored.closeWindowAction)
        assertEquals(3_723, restored.sleepTimerSeconds)
        assertEquals(true, restored.autoExtendSleepTimer)
        assertEquals(1.5f, restored.lyricFontScale)
        assertEquals(false, restored.autoLyricSize)
        assertEquals(600, restored.lyricFontWeight)
        assertEquals(LyricAnimationMode.ALWAYS, restored.lyricAnimationMode)
        assertEquals(true, restored.lyricBlurEnabled)
        assertEquals(false, restored.lyricLongNoteGlowEnabled)
        assertEquals(true, restored.lyricAdvanceEnabled)
        assertEquals(false, restored.showLyricsTranslation)
        assertEquals(false, restored.showLyricsRomanization)
        assertEquals(LyricsTranslationLanguage.ENGLISH, restored.lyricsTranslationLanguage)
        assertEquals(false, restored.showMiniPlayerLyrics)
        assertEquals(true, restored.showArtworkLyrics)
        assertEquals(20, restored.artworkLyricTextSizeSp)
        assertEquals(LyricsSourcePriority.SIDECAR, restored.lyricsSourcePriority)
        assertEquals(LyricsFormatPriority.TTML, restored.lyricsFormatPriority)
        assertEquals(
            DesktopLyricsSettings(
                enabled = true,
                alignment = DesktopLyricsAlignment.CENTER,
                secondaryContent = DesktopLyricsSecondaryContent.NEXT,
                mainFontSizeSp = 40,
                secondaryFontSizeSp = 24,
                textWeight = 600,
                hideOnFullscreen = false,
                hideOnPause = false,
                hideWhenNoLyrics = true,
                lockPosition = true,
                cardStyle = DesktopLyricsCardStyle.LIGHT,
                backgroundOpacityPercent = 65,
                topInfo = false,

                x = 120,
                y = 240,
                width = 780,
                height = 320,
            ),
            restored.desktopLyrics,
        )
        assertEquals(setOf("C:\\Music\\hidden.mp3"), restored.hiddenTrackPaths)
        assertEquals(setOf("C:\\Music\\Hidden"), restored.hiddenFolderPaths)
        assertEquals(mapOf(
            ShortcutAction.PLAY_PAUSE to KeyCombo(67, ctrl = true),
            ShortcutAction.VOLUME_UP to KeyCombo(122, shift = true),
            ShortcutAction.NEXT to null,
        ), restored.keyboardShortcuts)
        assertEquals(null, restored.shortcutCombo(ShortcutAction.NEXT))
        assertEquals(ShortcutAction.SEARCH.defaultCombo, restored.shortcutCombo(ShortcutAction.SEARCH))
    }

    @Test
    fun keyboardShortcutDefaultsAndSerializationAreStable() {
        assertEquals(10, ShortcutAction.entries.size)
        val defaults = ShortcutAction.entries.associateWith { it.defaultCombo.label() }
        assertEquals("空格", defaults[ShortcutAction.PLAY_PAUSE])
        assertEquals("Ctrl + 向左箭头", defaults[ShortcutAction.PREVIOUS])
        assertEquals("Ctrl + 向右箭头", defaults[ShortcutAction.NEXT])
        assertEquals("向右箭头", defaults[ShortcutAction.SEEK_FORWARD])
        assertEquals("向左箭头", defaults[ShortcutAction.SEEK_BACKWARD])
        assertEquals("Ctrl + 向上箭头", defaults[ShortcutAction.VOLUME_UP])
        assertEquals("Ctrl + 向下箭头", defaults[ShortcutAction.VOLUME_DOWN])
        assertEquals("Esc", defaults[ShortcutAction.BACK])
        assertEquals("Ctrl + F", defaults[ShortcutAction.SEARCH])
        assertEquals("F5", defaults[ShortcutAction.REFRESH_LIBRARY])

        val combo = KeyCombo(123, ctrl = true, shift = true)
        assertEquals(combo, KeyCombo.parse(combo.serialize()))
        assertEquals(null, KeyCombo.parse("invalid"))
        assertEquals(emptyMap(), settingsFromProperties(java.util.Properties()).keyboardShortcuts)
    }

    @Test
    fun repairsMinimumSizeLeftByPreviousGeometryBugOnlyOnce() {
        val properties = java.util.Properties().apply {
            setProperty("lyrics.desktop.w", "340")
            setProperty("lyrics.desktop.h", "150")
            setProperty("lyrics.desktop.x", "120")
            setProperty("lyrics.desktop.y", "240")
        }
        val repaired = settingsFromProperties(properties).desktopLyrics
        assertEquals(600, repaired.width)
        assertEquals(92, repaired.height)
        assertEquals(-1, repaired.x)
        assertEquals(-1, repaired.y)

        properties.setProperty("lyrics.desktop.geometry.version", "1")
        val retained = settingsFromProperties(properties).desktopLyrics
        assertEquals(340, retained.width)
        assertEquals(150, retained.height)
        assertEquals(120, retained.x)
        assertEquals(240, retained.y)
    }

    @Test
    fun lyricDefaultsUseWeight600AndEnableBlur() {
        val settings = settingsFromProperties(java.util.Properties())
        assertEquals(600, settings.lyricFontWeight)
        assertEquals(true, settings.lyricBlurEnabled)
    }

    @Test
    fun automaticMenuStyleFollowsWindowWidth() {
        assertEquals(RightClickMenuStyle.AUTO, settingsFromProperties(java.util.Properties()).rightClickMenuStyle)
        assertEquals(false, shouldUseRightClickMenu(RightClickMenuStyle.AUTO, wide = false))
        assertEquals(true, shouldUseRightClickMenu(RightClickMenuStyle.AUTO, wide = true))
        assertEquals(false, shouldUseRightClickMenu(RightClickMenuStyle.PREFER_SHEET, wide = true))
        assertEquals(true, shouldUseRightClickMenu(RightClickMenuStyle.PREFER_CONTEXT, wide = false))
    }
}
