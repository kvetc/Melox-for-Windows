package com.melox.player

import com.sun.jna.Native
import com.sun.jna.Pointer
import com.sun.jna.Structure
import com.sun.jna.platform.win32.User32
import com.sun.jna.platform.win32.WinDef
import com.sun.jna.platform.win32.WinUser
import com.sun.jna.win32.StdCallLibrary
import java.awt.Frame
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue
import org.junit.jupiter.api.Assumptions.assumeTrue

private interface NativeWindowState : StdCallLibrary {
    fun IsZoomed(window: WinDef.HWND): Boolean
    fun SetCursorPos(x: Int, y: Int): Boolean
    fun GetCursorPos(point: WinDef.POINT): Boolean
    fun GetCursorInfo(info: CursorInfo): Boolean
    fun LoadCursorW(instance: Pointer?, name: Pointer): Pointer
    fun GetClientRect(window: WinDef.HWND, rect: WinDef.RECT): Boolean
    fun ClientToScreen(window: WinDef.HWND, point: WinDef.POINT): Boolean
    fun GetWindow(window: WinDef.HWND, command: Int): WinDef.HWND?
}

@Structure.FieldOrder("cbSize", "flags", "hCursor", "ptScreenPos")
class CursorInfo : Structure() {
    @JvmField var cbSize: Int = 0
    @JvmField var flags: Int = 0
    @JvmField var hCursor: Pointer? = null
    @JvmField var ptScreenPos: WinDef.POINT = WinDef.POINT()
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

    @Test
    fun maximizeAndFullScreenDoNotShowResizeCursors() {
        assumeTrue(System.getProperty("os.name").startsWith("Windows"))
        val frame = Frame("NativeWindowCursorTest")
        frame.minimumSize = java.awt.Dimension(360, 600)
        frame.setSize(640, 700)
        frame.setLocation(200, 160)
        val canvas = java.awt.Canvas()
        frame.add(canvas)
        frame.isVisible = true
        val manager = NativeWindowManager(frame)
        manager.attach()
        manager.attachCanvas()
        manager.captionLeadingButtonWidthPx = 50
        val hwnd = WinDef.HWND(Native.getWindowPointer(frame))
        val originalCursor = WinDef.POINT().also { nativeWindowState.GetCursorPos(it) }
        val resizeCursors = listOf(IDC_SIZEWE, IDC_SIZENS, IDC_SIZENWSE, IDC_SIZENESW).map {
            nativeWindowState.LoadCursorW(null, Pointer.createConstant(it.toLong()))
        }
        try {
            frame.toFront()
            Thread.sleep(250)
            manager.toggleMaximize()
            Thread.sleep(450)
            assertTrue(nativeWindowState.IsZoomed(hwnd))
            assertFalse(frame.isResizable)
            assertCanvasMatchesClient(frame)
            assertNoResizeCursor(frame, resizeCursors, "maximized")

            manager.toggleFullScreen()
            Thread.sleep(500)
            assertTrue(manager.fullScreen.value)
            assertFalse(nativeWindowState.IsZoomed(hwnd), "Full screen should clear native zoomed state")
            assertCanvasMatchesClient(frame)
            assertNoResizeCursor(frame, resizeCursors, "maximized to full screen")

            manager.toggleFullScreen()
            Thread.sleep(400)
            manager.toggleMaximize()
            Thread.sleep(400)
            assertFalse(nativeWindowState.IsZoomed(hwnd))
            assertTrue(frame.isResizable)
            manager.toggleFullScreen()
            Thread.sleep(500)
            assertTrue(manager.fullScreen.value)
            assertFalse(nativeWindowState.IsZoomed(hwnd))
            assertNoResizeCursor(frame, resizeCursors, "normal to full screen")
            assertCanvasMatchesClient(frame)
            assertFalse(frame.isResizable)
        } finally {
            if (manager.fullScreen.value) manager.toggleFullScreen()
            nativeWindowState.SetCursorPos(originalCursor.x, originalCursor.y)
            manager.detach()
            frame.dispose()
        }
    }

    @Test
    fun fullScreenFromMaximizedRestoresOriginalWindowBounds() {
        assumeTrue(System.getProperty("os.name").startsWith("Windows"))
        for (directWindowButton in listOf(false, true)) {
            val frame = Frame("NormalBoundsTest")
            frame.minimumSize = java.awt.Dimension(360, 600)
            frame.setSize(640, 700)
            frame.setLocation(200, 160)
            frame.isVisible = true
            val manager = NativeWindowManager(frame)
            manager.attach()
            try {
                val original = nativeBounds(frame)
                manager.toggleMaximize()
                Thread.sleep(400)
                manager.toggleFullScreen()
                Thread.sleep(450)
                assertTrue(manager.fullScreen.value)
                if (directWindowButton) manager.toggleMaximize() else manager.toggleFullScreen()
                Thread.sleep(450)
                assertTrue(nativeWindowState.IsZoomed(WinDef.HWND(Native.getWindowPointer(frame))))
                manager.toggleMaximize()
                Thread.sleep(600)
                assertEquals(original.values(), nativeBounds(frame).values())
                assertFalse(nativeWindowState.IsZoomed(WinDef.HWND(Native.getWindowPointer(frame))))
            } finally {
                manager.detach()
                frame.dispose()
            }
        }
    }

    private fun assertCanvasMatchesClient(frame: Frame) {
        val hwnd = WinDef.HWND(Native.getWindowPointer(frame))
        val origin = WinDef.POINT().also { nativeWindowState.ClientToScreen(hwnd, it) }
        val client = WinDef.RECT().also { nativeWindowState.GetClientRect(hwnd, it) }
        val canvasRect = WinDef.RECT()
        val child = requireNotNull(nativeWindowState.GetWindow(hwnd, GW_CHILD))
        User32.INSTANCE.GetWindowRect(child, canvasRect)

        assertTrue(kotlin.math.abs(origin.x - canvasRect.left) <= 2)
        assertTrue(kotlin.math.abs(origin.y - canvasRect.top) <= 2)
        assertTrue(
            kotlin.math.abs(client.right - (canvasRect.right - canvasRect.left)) <= 4,
            "Canvas width ${canvasRect.right - canvasRect.left}, expected client width $client.right; canvas=$canvasRect, client=$client, origin=$origin",
        )
        assertTrue(
            kotlin.math.abs(client.bottom - (canvasRect.bottom - canvasRect.top)) <= 4,
            "Canvas height ${canvasRect.bottom - canvasRect.top}, expected client height $client.bottom",
        )
    }

    private fun assertNoResizeCursor(frame: Frame, resizeCursors: List<Pointer>, label: String) {
        val hwnd = WinDef.HWND(Native.getWindowPointer(frame))
        val origin = WinDef.POINT().also { nativeWindowState.ClientToScreen(hwnd, it) }
        val client = WinDef.RECT().also { nativeWindowState.GetClientRect(hwnd, it) }
        val left = origin.x
        val top = origin.y
        val right = left + client.right
        val bottom = top + client.bottom
        val middleY = (top + bottom) / 2
        val points = listOf(
            left + 1 to middleY,
            right - 2 to middleY,
            left + 1 to top + 1,
            right - 2 to top + 1,
            left + 12 to top + 1,
            right - 12 to top + 1,
            left + (right - left) / 2 to top + 1,
            left + (right - left) / 2 to bottom - 2,
            left + 1 to bottom - 2,
            right - 2 to bottom - 2,
        )
        for ((x, y) in points) {
            nativeWindowState.SetCursorPos(x, y)
            Thread.sleep(120)
            val info = CursorInfo()
            info.cbSize = info.size()
            assertTrue(nativeWindowState.GetCursorInfo(info), "GetCursorInfo failed")
            assertTrue(
                info.hCursor !in resizeCursors,
                "$label shows resize cursor at $x,$y (handle=${info.hCursor})",
            )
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
        const val IDC_SIZENWSE = 32642
        const val IDC_SIZENESW = 32643
        const val IDC_SIZEWE = 32644
        const val IDC_SIZENS = 32645
        const val GW_CHILD = 5
    }
}
