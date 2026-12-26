package com.melox.player

import com.melox.player.settings.AppSettings
import com.melox.player.settings.DesktopLyricsSettings
import com.sun.jna.platform.win32.User32
import com.sun.jna.platform.win32.WinDef.RECT
import java.nio.file.Files
import java.nio.file.Path
import java.util.concurrent.atomic.AtomicReference
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue
import kotlinx.coroutines.flow.MutableStateFlow
import org.junit.jupiter.api.Assumptions.assumeTrue
import org.junit.jupiter.api.io.TempDir

class DesktopLyricsControllerLifecycleTest {
    private companion object {
        const val TEST_WINDOW_TITLE = "MeloxDesktopLyricsControllerLifecycleTest"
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

    private fun awaitWindow(visible: Boolean) {
        val deadline = System.nanoTime() + 10_000_000_000L
        while (System.nanoTime() < deadline) {
            val hwnd = User32.INSTANCE.FindWindow(null, TEST_WINDOW_TITLE)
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
