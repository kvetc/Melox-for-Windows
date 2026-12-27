package com.melox.player

import com.sun.jna.Native
import com.sun.jna.platform.win32.User32
import com.sun.jna.platform.win32.WinDef
import com.sun.jna.platform.win32.WinUser
import com.sun.jna.win32.StdCallLibrary
import java.awt.Frame
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue
import org.junit.jupiter.api.Assumptions.assumeTrue

private interface NativeWindowState : StdCallLibrary {
    fun IsZoomed(window: WinDef.HWND): Boolean
}

class WindowsNativeFrameTest {
    private val nativeWindowState = Native.load("user32", NativeWindowState::class.java)

    @Test
    fun maximizeAndFullScreenKeepTheirBounds() {
        assumeTrue(System.getProperty("os.name").startsWith("Windows"))
        val frame = Frame("NativeWindowManagerTest")
        frame.minimumSize = java.awt.Dimension(360, 600)
        frame.setSize(640, 700)
        frame.setLocation(200, 160)
        frame.isVisible = true
        val manager = NativeWindowManager(frame)
        manager.attach()
        try {
            manager.toggleMaximize()
            Thread.sleep(350)
            assertTrue(nativeWindowState.IsZoomed(WinDef.HWND(Native.getWindowPointer(frame))))
            val maximized = nativeBounds(frame)
            User32.INSTANCE.PostMessage(
                WinDef.HWND(Native.getWindowPointer(frame)),
                WM_SYSCOMMAND,
                WinDef.WPARAM(SC_SIZE.toLong()),
                WinDef.LPARAM(0),
            )
            Thread.sleep(200)
            assertEquals(maximized.values(), nativeBounds(frame).values())
            assertTrue(nativeHitTest(frame, maximized.left + 1, maximized.top + 1) !in HTLEFT..HTBOTTOMRIGHT)

            manager.toggleMaximize()
            Thread.sleep(250)
            val restored = nativeBounds(frame)
            manager.toggleFullScreen()
            Thread.sleep(350)
            assertTrue(manager.fullScreen.value)
            val monitor = User32.INSTANCE.MonitorFromWindow(
                WinDef.HWND(Native.getWindowPointer(frame)),
                MONITOR_DEFAULTTONEAREST,
            )
            val info = WinUser.MONITORINFO()
            User32.INSTANCE.GetMonitorInfo(monitor, info)
            assertEquals(info.rcMonitor.values(), nativeBounds(frame).values())
            assertTrue(nativeHitTest(frame, info.rcMonitor.left + 1, info.rcMonitor.top + 1) !in HTLEFT..HTBOTTOMRIGHT)

            manager.toggleFullScreen()
            Thread.sleep(350)
            assertEquals(restored.values(), nativeBounds(frame).values())
        } finally {
            manager.detach()
            frame.dispose()
        }
    }

    private fun WinDef.RECT.values() = listOf(left, top, right, bottom)

    private fun nativeHitTest(frame: Frame, x: Int, y: Int): Int = User32.INSTANCE.SendMessage(
        WinDef.HWND(Native.getWindowPointer(frame)),
        WM_NCHITTEST,
        WinDef.WPARAM(0),
        WinDef.LPARAM((x and 0xFFFF).toLong() or (y.toLong() shl 16)),
    ).toInt()

    private fun nativeBounds(frame: Frame): WinDef.RECT {
        val rect = WinDef.RECT()
        User32.INSTANCE.GetWindowRect(WinDef.HWND(Native.getWindowPointer(frame)), rect)
        return rect
    }

    private companion object {
        const val WM_SYSCOMMAND = 0x0112
        const val SC_SIZE = 0xF000
        const val WM_NCHITTEST = 0x0084
        const val HTLEFT = 10
        const val HTBOTTOMRIGHT = 17
        const val MONITOR_DEFAULTTONEAREST = 2
    }
}
