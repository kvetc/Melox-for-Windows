package com.melox.player

import com.melox.player.model.LyricLine
import com.melox.player.model.LyricsDocument
import com.melox.player.model.LyricsFormat
import com.melox.player.model.LyricsSource
import com.melox.player.model.LyricsUiState
import com.melox.player.model.Track
import com.melox.player.settings.AppSettings
import com.melox.player.settings.DesktopLyricsSettings
import com.sun.jna.platform.win32.User32
import com.sun.jna.platform.win32.WinDef.RECT
import java.nio.file.Files
import java.nio.file.Path
import java.util.concurrent.atomic.AtomicReference
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue
import kotlinx.coroutines.flow.MutableStateFlow
import org.junit.jupiter.api.Assumptions.assumeTrue
import org.junit.jupiter.api.io.TempDir

class DesktopLyricsControllerLifecycleTest {
    private companion object {
        const val TEST_WINDOW_TITLE = "MeloxDesktopLyricsControllerLifecycleTest"
        const val NO_LYRICS_WINDOW_TITLE = "MeloxDesktopLyricsNoLyricsLifecycleTest"
    }

    @TempDir
    lateinit var temporaryDirectory: Path

    @Test
    fun disablingAndReenablingPreservesWindowSize() {
        val executable = Path.of("native/desktop-lyrics/target/release/melox-desktop-lyrics.exe")
        assumeTrue(Files.isRegularFile(executable))
        assumeTrue(System.getProperty("os.name").startsWith("Windows"))
        var settings = AppSettings(
            musicFolder = temporaryDirectory,
            desktopLyrics = DesktopLyricsSettings(
                enabled = true,
                hideOnPause = false,
                x = 120,
                y = 120,
                width = 620,
                height = 300,
            ),
        )
        val state = MutableStateFlow(AppUiState(settings = settings))
        val geometry = AtomicReference(settings.desktopLyrics)
        val controller = DesktopLyricsController(
            state = state,
            onGeometryChanged = { x, y, width, height ->
                val current = state.value.settings
                val desktop = current.desktopLyrics.copy(x = x, y = y, width = width, height = height)
                geometry.set(desktop)
                state.value = state.value.copy(settings = current.copy(desktopLyrics = desktop))
            },
            onDisabled = {
                val current = state.value.settings
                state.value = state.value.copy(
                    settings = current.copy(desktopLyrics = current.desktopLyrics.copy(enabled = false)),
                )
            },
            executable = executable,
            environment = mapOf("MELOX_WINDOW_TITLE" to TEST_WINDOW_TITLE),
        )
        try {
            awaitWindow(true)
            val before = windowSize()
            state.value = state.value.copy(
                settings = state.value.settings.copy(
                    desktopLyrics = state.value.settings.desktopLyrics.copy(enabled = false),
                ),
            )
            awaitWindow(false)
            state.value = state.value.copy(
                settings = state.value.settings.copy(
                    desktopLyrics = geometry.get().copy(enabled = true),
                ),
            )
            awaitWindow(true)
            val after = windowSize()
            assertEquals(before, after, "saved geometry: ${geometry.get()}")
        } finally {
            controller.close()
        }
    }

    @Test
    fun hideWhenNoLyricsKeepsOverlayHiddenUntilLyricsArrive() {
        val executable = Path.of("native/desktop-lyrics/target/release/melox-desktop-lyrics.exe")
        assumeTrue(Files.isRegularFile(executable))
        assumeTrue(System.getProperty("os.name").startsWith("Windows"))
        val track = Track.fallback(temporaryDirectory.resolve("instrumental.flac"))
        val settings = AppSettings(
            musicFolder = temporaryDirectory,
            desktopLyrics = DesktopLyricsSettings(
                enabled = true,
                hideOnPause = false,
                hideWhenNoLyrics = true,
                x = 120,
                y = 120,
                width = 620,
                height = 300,
            ),
        )
        val state = MutableStateFlow(
            AppUiState(settings = settings, currentTrack = track, lyrics = LyricsUiState.Unavailable),
        )
        val controller = DesktopLyricsController(
            state = state,
            onGeometryChanged = { _, _, _, _ -> },
            onDisabled = {},
            executable = executable,
            environment = mapOf("MELOX_WINDOW_TITLE" to NO_LYRICS_WINDOW_TITLE),
        )
        try {
            val createDeadline = System.nanoTime() + 10_000_000_000L
            while (User32.INSTANCE.FindWindow(null, NO_LYRICS_WINDOW_TITLE) == null &&
                System.nanoTime() < createDeadline
            ) {
                Thread.sleep(50)
            }
            assertNoLyricsWindowHiddenFor(3_000)
            val line = LyricLine("main", 0L, 1_000L, "歌词", emptyList(), null)
            val document = LyricsDocument(listOf(line), LyricsFormat.LRC, LyricsSource.EMBEDDED)
            state.value = state.value.copy(lyrics = LyricsUiState.Available(document, track.id))
            awaitWindow(true, NO_LYRICS_WINDOW_TITLE)
            val emptyDoc = LyricsDocument(emptyList(), LyricsFormat.LRC, LyricsSource.EMBEDDED)
            state.value = state.value.copy(lyrics = LyricsUiState.Available(emptyDoc, track.id))
            awaitWindow(false, NO_LYRICS_WINDOW_TITLE)
            assertNoLyricsWindowHiddenFor(2_000)
        } finally {
            controller.close()
        }
    }

    private fun assertNoLyricsWindowHiddenFor(durationMs: Long) {
        val deadline = System.nanoTime() + durationMs * 1_000_000L
        while (System.nanoTime() < deadline) {
            val hwnd = User32.INSTANCE.FindWindow(null, NO_LYRICS_WINDOW_TITLE)
            assertFalse(hwnd != null && User32.INSTANCE.IsWindowVisible(hwnd), "overlay flickered visible")
            Thread.sleep(40)
        }
    }

    private fun awaitWindow(visible: Boolean, title: String = TEST_WINDOW_TITLE) {
        val deadline = System.nanoTime() + 10_000_000_000L
        while (System.nanoTime() < deadline) {
            val hwnd = User32.INSTANCE.FindWindow(null, title)
            val matches = if (visible) {
                hwnd != null && User32.INSTANCE.IsWindowVisible(hwnd)
            } else {
                hwnd == null || !User32.INSTANCE.IsWindowVisible(hwnd)
            }
            if (matches) {
                Thread.sleep(400)
                return
            }
            Thread.sleep(50)
        }
        throw AssertionError("Window visibility did not become $visible")
    }

    private fun windowSize(): Pair<Int, Int> {
        val hwnd = User32.INSTANCE.FindWindow(null, TEST_WINDOW_TITLE)
        assertTrue(hwnd != null)
        val rect = RECT()
        assertTrue(User32.INSTANCE.GetWindowRect(hwnd, rect))
        return (rect.right - rect.left) to (rect.bottom - rect.top)
    }
}
