package com.melox.player

import androidx.compose.runtime.mutableStateOf
import com.sun.jna.CallbackReference
import com.sun.jna.Native
import com.sun.jna.Pointer
import com.sun.jna.Structure
import com.sun.jna.platform.win32.User32
import com.sun.jna.platform.win32.WinDef
import com.sun.jna.platform.win32.WinUser
import com.sun.jna.ptr.IntByReference
import com.sun.jna.win32.StdCallLibrary
import com.sun.jna.win32.StdCallLibrary.StdCallCallback
import java.awt.Frame
import java.awt.Window
import java.awt.event.ComponentAdapter
import java.awt.event.ComponentEvent
import java.awt.event.WindowStateListener

private interface DwmApi : StdCallLibrary {
    fun DwmExtendFrameIntoClientArea(window: WinDef.HWND, margins: DwmMargins): Int
    fun DwmSetWindowAttribute(window: WinDef.HWND, attribute: Int, value: Pointer, size: Int): Int
}

private interface User32Api : StdCallLibrary {
    fun GetWindowLongW(window: WinDef.HWND, index: Int): Int
    fun SetWindowLongW(window: WinDef.HWND, index: Int, value: Int): Int
    fun SetWindowLongPtrW(window: WinDef.HWND, index: Int, value: Pointer): Pointer
    fun CallWindowProcW(
        previous: Pointer,
        window: WinDef.HWND,
        message: Int,
        wParam: WinDef.WPARAM,
        lParam: WinDef.LPARAM,
    ): WinDef.LRESULT
    fun DefWindowProcW(
        window: WinDef.HWND,
        message: Int,
        wParam: WinDef.WPARAM,
        lParam: WinDef.LPARAM,
    ): WinDef.LRESULT
    fun GetWindowRect(window: WinDef.HWND, rect: WinDef.RECT): Boolean
    fun GetSystemMetrics(index: Int): Int
    fun GetAsyncKeyState(key: Int): Short
    fun GetCursorPos(point: WinDef.POINT): Boolean
    fun GetClientRect(window: WinDef.HWND, rect: WinDef.RECT): Boolean
    fun IsZoomed(window: WinDef.HWND): Boolean
    fun ClientToScreen(window: WinDef.HWND, point: WinDef.POINT): Boolean
    fun EnumChildWindows(parent: WinDef.HWND, callback: WinUser.WNDENUMPROC, lParam: Pointer): Boolean
    fun SetWindowPos(
        window: WinDef.HWND,
        after: WinDef.HWND?,
        x: Int,
        y: Int,
        width: Int,
        height: Int,
        flags: Int,
    ): Boolean
    fun ShowWindow(window: WinDef.HWND, command: Int): Boolean
    fun LoadCursorW(instance: Pointer?, name: Pointer): Pointer
    fun SetCursor(cursor: Pointer): Pointer
}

private fun interface WindowProc : StdCallCallback {
    fun callback(
        window: WinDef.HWND,
        message: Int,
        wParam: WinDef.WPARAM,
        lParam: WinDef.LPARAM,
    ): WinDef.LRESULT
}

@Structure.FieldOrder("left", "right", "top", "bottom")
class DwmMargins : Structure() {
    @JvmField var left: Int = 0
    @JvmField var right: Int = 0
    @JvmField var top: Int = 0
    @JvmField var bottom: Int = 0
}

@Structure.FieldOrder("ptReserved", "ptMaxSize", "ptMaxPosition", "ptMinTrackSize", "ptMaxTrackSize")
class MinMaxInfo(pointer: Pointer) : Structure(pointer) {
    @JvmField var ptReserved = WinDef.POINT()
    @JvmField var ptMaxSize = WinDef.POINT()
    @JvmField var ptMaxPosition = WinDef.POINT()
    @JvmField var ptMinTrackSize = WinDef.POINT()
    @JvmField var ptMaxTrackSize = WinDef.POINT()

    init {
        read()
    }
}

@Structure.FieldOrder("hwnd", "hwndInsertAfter", "x", "y", "cx", "cy", "flags")
class WindowPos(pointer: Pointer) : Structure(pointer) {
    @JvmField var hwnd: WinDef.HWND? = null
    @JvmField var hwndInsertAfter: WinDef.HWND? = null
    @JvmField var x: Int = 0
    @JvmField var y: Int = 0
    @JvmField var cx: Int = 0
    @JvmField var cy: Int = 0
    @JvmField var flags: Int = 0

    init {
        read()
    }
}

internal class NativeWindowManager(private val window: Window) {
    val maximized = mutableStateOf(false)
    val minimized = mutableStateOf(false)
    val topmost = mutableStateOf(window.isAlwaysOnTop)
    val fullScreen = mutableStateOf(false)
    var captionHeightPx = 60
    var captionButtonsWidthPx = 207
    var captionLeadingButtonWidthPx = 0
    var trayIconMessage = 0
    var onTrayIconClick: (() -> Unit)? = null
    var onTrayIconRightClick: (() -> Unit)? = null
    var onTaskbarCommand: ((Int) -> Boolean)? = null

    private val user32 by lazy { Native.load("user32", User32Api::class.java) }
    private val dwm by lazy { Native.load("dwmapi", DwmApi::class.java) }
    private lateinit var handle: WinDef.HWND
    private var windowProc: WindowProc? = null
    private var previousProc: Pointer? = null
    private var canvasProc: WindowProc? = null
    private var previousCanvasProc: Pointer? = null
    private var canvasHandle: WinDef.HWND? = null
    private var maximizedDragX: Int? = null
    private var maximizedDragY: Int? = null
    private var maximizedDragTimer: javax.swing.Timer? = null
    private var activeResizeHit: Int? = null
    private var normalBounds: WinDef.RECT? = null
    private var normalWindowBounds: WinDef.RECT? = null
    private var maximizedBeforeFullScreen = false
    private var fullScreenResizableBefore = true
    private fun currentWindowRect(): WinDef.RECT = WinDef.RECT().also {
        user32.GetWindowRect(handle, it)
    }

    private fun copyRect(source: WinDef.RECT): WinDef.RECT = WinDef.RECT().apply {
        left = source.left
        top = source.top
        right = source.right
        bottom = source.bottom
    }

    private fun updateNormalWindowBounds() {
        if (!fullScreen.value && !maximized.value && !user32.IsZoomed(handle) && window.isVisible) {
            normalWindowBounds = currentWindowRect()
        }
    }

    private fun applyNormalWindowBounds() {
        if (fullScreen.value || maximized.value || user32.IsZoomed(handle)) return
        normalWindowBounds?.let(::applyNativeBounds)
    }

    private fun minimumNativeSize(): Pair<Int, Int> {
        val transform = window.graphicsConfiguration?.defaultTransform
        val scaleX = transform?.scaleX ?: 1.0
        val scaleY = transform?.scaleY ?: 1.0
        return kotlin.math.ceil(window.minimumSize.width * scaleX).toInt() to
            kotlin.math.ceil(window.minimumSize.height * scaleY).toInt()
    }

    private val boundsListener = object : ComponentAdapter() {
        override fun componentMoved(event: ComponentEvent) = updateNormalWindowBounds()
        override fun componentResized(event: ComponentEvent) = updateNormalWindowBounds()
    }

    private val stateListener = WindowStateListener { event ->
        minimized.value = event.newState and Frame.ICONIFIED != 0
        val newMaximized = event.newState and Frame.MAXIMIZED_BOTH != 0
        if (maximized.value != newMaximized) {
            maximized.value = newMaximized
            updateWindowCorners(newMaximized)
        }
        if (!fullScreen.value) (window as? Frame)?.isResizable = !newMaximized
    }

    fun attach() {
        handle = WinDef.HWND(Native.getWindowPointer(window))
        val style = user32.GetWindowLongW(handle, GWL_STYLE)
        user32.SetWindowLongW(
            handle,
            GWL_STYLE,
            style or WS_CAPTION or WS_THICKFRAME or WS_MINIMIZEBOX or WS_MAXIMIZEBOX or WS_SYSMENU,
        )

        val enabled = IntByReference(2)
        dwm.DwmSetWindowAttribute(handle, DWMWA_NCRENDERING_POLICY, enabled.pointer, 4)
        val transitionsDisabled = IntByReference(0)
        dwm.DwmSetWindowAttribute(handle, DWMWA_TRANSITIONS_FORCEDISABLED, transitionsDisabled.pointer, 4)
        updateWindowCorners(false)
        val margins = DwmMargins().apply { top = 1 }
        dwm.DwmExtendFrameIntoClientArea(handle, margins)
        window.addWindowStateListener(stateListener)
        window.addComponentListener(boundsListener)
        normalWindowBounds = currentWindowRect()

        val proc = WindowProc { hwnd, message, wParam, lParam ->
            handleWindowMessage(hwnd, message, wParam, lParam)
        }
        windowProc = proc
        previousProc = user32.SetWindowLongPtrW(
            handle,
            GWL_WNDPROC,
            CallbackReference.getFunctionPointer(proc),
        )
        user32.SetWindowPos(handle, null, 0, 0, 0, 0, FRAME_CHANGED)
        maximizedDragTimer = javax.swing.Timer(16) {
            checkMaximizedDrag()
            checkResizeCursor()
        }.apply { start() }
    }

    fun minimize() {
        user32.ShowWindow(handle, SW_MINIMIZE)
    }

    fun toggleMaximize() {
        if (fullScreen.value) {
            setFullScreen(false)
            return
        }
        val targetMaximized = !maximized.value
        if (targetMaximized && !user32.IsZoomed(handle)) normalWindowBounds = currentWindowRect()
        maximized.value = targetMaximized
        updateWindowCorners(targetMaximized)
        user32.ShowWindow(handle, if (targetMaximized) SW_MAXIMIZE else SW_RESTORE)
        if (!targetMaximized) {
            javax.swing.SwingUtilities.invokeLater { applyNormalWindowBounds() }
        }
    }

    fun setTopmost(enabled: Boolean) {
        window.isAlwaysOnTop = enabled
        topmost.value = enabled
    }

    fun toggleFullScreen() {
        setFullScreen(!fullScreen.value)
    }

    private fun setFullScreen(enabled: Boolean) {
        if (fullScreen.value == enabled) return
        val frame = window as? Frame
        if (enabled) {
            val wasZoomed = maximized.value || user32.IsZoomed(handle)
            maximizedBeforeFullScreen = wasZoomed
            normalBounds = if (wasZoomed) {
                normalWindowBounds?.let(::copyRect) ?: currentWindowRect()
            } else {
                currentWindowRect().also { normalWindowBounds = copyRect(it) }
            }
            if (wasZoomed) {
                frame?.extendedState = Frame.NORMAL
                user32.ShowWindow(handle, SW_RESTORE)
            }
            fullScreenResizableBefore = frame?.isResizable ?: true
            frame?.isResizable = false
            maximized.value = false
            fullScreen.value = true
            updateWindowCorners(true)
            val style = user32.GetWindowLongW(handle, GWL_STYLE)
            user32.SetWindowLongW(handle, GWL_STYLE, style and (WS_CAPTION or WS_THICKFRAME).inv())
            dwm.DwmExtendFrameIntoClientArea(handle, DwmMargins())
            val monitor = User32.INSTANCE.MonitorFromWindow(handle, MONITOR_DEFAULTTONEAREST)
            val monitorInfo = WinUser.MONITORINFO()
            User32.INSTANCE.GetMonitorInfo(monitor, monitorInfo)
            val bounds = monitorInfo.rcMonitor
            fun placeInMonitor() {
                applyNativeBounds(bounds)
            }
            placeInMonitor()
            if (user32.IsZoomed(handle)) {
                user32.ShowWindow(handle, SW_RESTORE)
                placeInMonitor()
            }
            javax.swing.SwingUtilities.invokeLater {
                if (fullScreen.value) placeInMonitor()
            }
            javax.swing.Timer(180) {
                if (fullScreen.value) placeInMonitor()
            }.apply { isRepeats = false; start() }
        } else {
            fullScreen.value = false
            frame?.isResizable = fullScreenResizableBefore
            val style = user32.GetWindowLongW(handle, GWL_STYLE)
            user32.SetWindowLongW(handle, GWL_STYLE, style or WS_CAPTION or WS_THICKFRAME)
            dwm.DwmExtendFrameIntoClientArea(handle, DwmMargins().apply { top = 1 })
            normalBounds?.let(::applyNativeBounds)
            normalBounds = null
            maximized.value = maximizedBeforeFullScreen
            updateWindowCorners(maximizedBeforeFullScreen)
            if (maximizedBeforeFullScreen) user32.ShowWindow(handle, SW_MAXIMIZE)
            window.validate()
        }
    }

    private fun applyNativeBounds(bounds: WinDef.RECT) {
        val transform = window.graphicsConfiguration?.defaultTransform
        val scaleX = transform?.scaleX ?: 1.0
        val scaleY = transform?.scaleY ?: 1.0
        val width = bounds.right - bounds.left
        val height = bounds.bottom - bounds.top
        window.setBounds(
            (bounds.left / scaleX).toInt(),
            (bounds.top / scaleY).toInt(),
            (width / scaleX).toInt(),
            (height / scaleY).toInt(),
        )
        user32.SetWindowPos(
            handle,
            null,
            bounds.left,
            bounds.top,
            width,
            height,
            SWP_NOZORDER or SWP_NOACTIVATE or SWP_FRAMECHANGED,
        )
        window.validate()
        User32.INSTANCE.SendMessage(
            handle,
            WM_SIZE,
            WinDef.WPARAM(0),
            WinDef.LPARAM((width and 0xFFFF).toLong() or (height.toLong() shl 16)),
        )
    }

    fun show() {
        user32.ShowWindow(handle, SW_RESTORE)
        window.toFront()
    }

    fun hide() {
        user32.ShowWindow(handle, SW_HIDE)
    }

    fun detach() {
        maximizedDragTimer?.stop()
        maximizedDragTimer = null
        val canvas = canvasHandle
        if (canvas != null) {
            previousCanvasProc?.let { user32.SetWindowLongPtrW(canvas, GWL_WNDPROC, it) }
        }
        previousCanvasProc = null
        canvasProc = null
        canvasHandle = null
        previousProc?.let { user32.SetWindowLongPtrW(handle, GWL_WNDPROC, it) }
        previousProc = null
        windowProc = null
        window.removeWindowStateListener(stateListener)
        window.removeComponentListener(boundsListener)
        onTrayIconClick = null
        onTrayIconRightClick = null
        onTaskbarCommand = null
        trayIconMessage = 0
    }

    fun attachCanvas() {
        if (canvasHandle != null) return
        var found: WinDef.HWND? = null
        val callback = WinUser.WNDENUMPROC { hwnd, _ ->
            found = hwnd
            false
        }
        user32.EnumChildWindows(handle, callback, Pointer.createConstant(0))
        val canvas = found ?: return
        canvasHandle = canvas
        val childProc = WindowProc { hwnd, message, wParam, lParam ->
            val resizingDisabled = fullScreen.value || maximized.value || user32.IsZoomed(handle)
            when {
                message == WM_SETCURSOR && resizingDisabled && shouldOverrideResizeCursor(lParam) -> {
                    showArrowCursor()
                    WinDef.LRESULT(1)
                }
                message == WM_NCHITTEST && resizingDisabled -> {
                    WinDef.LRESULT((if (isCaptionPoint(lParam)) HTTRANSPARENT else HTCLIENT).toLong())
                }
                message == WM_NCHITTEST && isCaptionPoint(lParam) -> WinDef.LRESULT(HTTRANSPARENT.toLong())
                message == WM_NCLBUTTONDOWN && resizingDisabled && wParam.toInt() in HTLEFT..HTBOTTOMRIGHT -> {
                    WinDef.LRESULT(0)
                }
                else -> {
                    val previous = previousCanvasProc ?: return@WindowProc WinDef.LRESULT(0)
                    user32.CallWindowProcW(previous, hwnd, message, wParam, lParam)
                }
            }
        }
        canvasProc = childProc
        previousCanvasProc = user32.SetWindowLongPtrW(
            canvas,
            GWL_WNDPROC,
            CallbackReference.getFunctionPointer(childProc),
        )
    }

    private fun handleWindowMessage(
        hwnd: WinDef.HWND,
        message: Int,
        wParam: WinDef.WPARAM,
        lParam: WinDef.LPARAM,
    ): WinDef.LRESULT {
        if (message == WM_COMMAND && onTaskbarCommand?.invoke(wParam.toInt() and 0xFFFF) == true) {
            return WinDef.LRESULT(0)
        }
        if (trayIconMessage != 0 && message == trayIconMessage) {
            when (lParam.toInt() and 0xFFFF) {
                WM_LBUTTONUP -> onTrayIconClick?.invoke()
                WM_RBUTTONUP, WM_CONTEXTMENU -> onTrayIconRightClick?.invoke()
            }
            return WinDef.LRESULT(0)
        }
        if (message == WM_GETMINMAXINFO) {
            user32.DefWindowProcW(hwnd, message, wParam, lParam)
            val limits = MinMaxInfo(Pointer(lParam.toLong()))
            val monitor = User32.INSTANCE.MonitorFromWindow(handle, MONITOR_DEFAULTTONEAREST)
            val monitorInfo = WinUser.MONITORINFO()
            User32.INSTANCE.GetMonitorInfo(monitor, monitorInfo)
            val work = monitorInfo.rcWork
            val monitorRect = monitorInfo.rcMonitor
            val maximum = if (fullScreen.value) monitorRect else work
            limits.ptMaxPosition = WinDef.POINT(maximum.left - monitorRect.left, maximum.top - monitorRect.top)
            limits.ptMaxSize = WinDef.POINT(maximum.right - maximum.left, maximum.bottom - maximum.top)
            limits.ptMaxTrackSize = WinDef.POINT(maximum.right - maximum.left, maximum.bottom - maximum.top)
            val minimumSize = minimumNativeSize()
            limits.ptMinTrackSize = WinDef.POINT(minimumSize.first, minimumSize.second)
            limits.write()
            return WinDef.LRESULT(0)
        }
        if (message == WM_WINDOWPOSCHANGING && lParam.toLong() != 0L) {
            val position = WindowPos(Pointer(lParam.toLong()))
            if ((maximized.value || fullScreen.value) && activeResizeHit != null && position.flags and SWP_NOSIZE == 0) {
                position.flags = position.flags or SWP_NOSIZE
                position.write()
                return WinDef.LRESULT(0)
            }
            if (position.flags and SWP_NOSIZE == 0) {
                val minimumSize = minimumNativeSize()
                val constrainedWidth = position.cx.coerceAtLeast(minimumSize.first)
                val constrainedHeight = position.cy.coerceAtLeast(minimumSize.second)
                if (activeResizeHit in listOf(HTLEFT, HTTOPLEFT, HTBOTTOMLEFT)) {
                    position.x += position.cx - constrainedWidth
                }
                if (activeResizeHit in listOf(HTTOP, HTTOPLEFT, HTTOPRIGHT)) {
                    position.y += position.cy - constrainedHeight
                }
                position.cx = constrainedWidth
                position.cy = constrainedHeight
                position.write()
            }
            return WinDef.LRESULT(0)
        }
        if (message == WM_EXITSIZEMOVE) {
            activeResizeHit = null
        }
        if (message == WM_NCCALCSIZE && wParam.toInt() != 0) {
            if (fullScreen.value || user32.IsZoomed(hwnd)) {
                previousProc?.let { user32.CallWindowProcW(it, hwnd, message, wParam, lParam) }
                val monitor = User32.INSTANCE.MonitorFromWindow(handle, MONITOR_DEFAULTTONEAREST)
                val monitorInfo = WinUser.MONITORINFO()
                User32.INSTANCE.GetMonitorInfo(monitor, monitorInfo)
                val bounds = if (fullScreen.value) monitorInfo.rcMonitor else monitorInfo.rcWork
                val clientRect = Pointer(lParam.toLong())
                clientRect.setInt(0, bounds.left)
                clientRect.setInt(4, bounds.top)
                clientRect.setInt(8, bounds.right)
                clientRect.setInt(12, bounds.bottom)
            }
            return WinDef.LRESULT(0)
        }
        if (message == WM_SYSCOMMAND && wParam.toInt() and 0xFFF0 == SC_SIZE &&
            (fullScreen.value || maximized.value || user32.IsZoomed(hwnd))
        ) {
            return WinDef.LRESULT(0)
        }
        if (message == WM_SETCURSOR &&
            (fullScreen.value || maximized.value || user32.IsZoomed(hwnd)) &&
            shouldOverrideResizeCursor(lParam)
        ) {
            showArrowCursor()
            return WinDef.LRESULT(1)
        }
        if (message == WM_NCLBUTTONDOWN) {
            val hit = wParam.toInt()
            if (fullScreen.value && (hit == HTCAPTION || hit in HTLEFT..HTBOTTOMRIGHT)) return WinDef.LRESULT(0)
            if (hit == HTCAPTION && maximized.value) {
                val (x, y) = screenPoint(lParam)
                maximizedDragX = x
                maximizedDragY = y
                return WinDef.LRESULT(0)
            }
            if (hit in HTLEFT..HTBOTTOMRIGHT && (maximized.value || user32.IsZoomed(hwnd))) {
                return WinDef.LRESULT(0)
            }
            if (hit == HTCAPTION || hit in HTLEFT..HTBOTTOMRIGHT) {
                activeResizeHit = hit.takeIf { it in HTLEFT..HTBOTTOMRIGHT }
                return user32.DefWindowProcW(hwnd, message, wParam, lParam)
            }
        }
        if (message == WM_NCLBUTTONUP) {
            activeResizeHit = null
            maximizedDragX = null
            maximizedDragY = null
        }
        if (message == WM_NCHITTEST) {
            if (canvasHandle == null) attachCanvas()
            if (fullScreen.value || maximized.value || user32.IsZoomed(hwnd)) {
                return WinDef.LRESULT((if (isCaptionPoint(lParam)) HTCAPTION else HTCLIENT).toLong())
            }
            resizeHit(lParam)?.let { return WinDef.LRESULT(it.toLong()) }
            if (isCaptionPoint(lParam)) {
                return WinDef.LRESULT(HTCAPTION.toLong())
            }
        }
        val previous = previousProc ?: return WinDef.LRESULT(0)
        return user32.CallWindowProcW(previous, hwnd, message, wParam, lParam)
    }

    private fun checkMaximizedDrag() {
        val startX = maximizedDragX ?: return
        val startY = maximizedDragY ?: return
        if (user32.GetAsyncKeyState(VK_LBUTTON).toInt() >= 0) {
            maximizedDragX = null
            maximizedDragY = null
            return
        }
        val point = WinDef.POINT()
        user32.GetCursorPos(point)
        if (kotlin.math.abs(point.x - startX) < user32.GetSystemMetrics(SM_CXDRAG) &&
            kotlin.math.abs(point.y - startY) < user32.GetSystemMetrics(SM_CYDRAG)
        ) return
        maximizedDragX = null
        maximizedDragY = null
        restoreMaximizedForDrag(point.x, point.y)
        user32.DefWindowProcW(
            handle,
            WM_NCLBUTTONDOWN,
            WinDef.WPARAM(HTCAPTION.toLong()),
            WinDef.LPARAM((point.x and 0xFFFF).toLong() or (point.y.toLong() shl 16)),
        )
    }

    private fun restoreMaximizedForDrag(x: Int, y: Int) {
        user32.ShowWindow(handle, SW_RESTORE)
        maximized.value = false
        updateWindowCorners(false)
        val restored = WinDef.RECT()
        user32.GetWindowRect(handle, restored)
        user32.SetWindowPos(
            handle,
            null,
            x - (restored.right - restored.left) / 2,
            y - captionHeightPx / 2,
            0,
            0,
            SWP_NOSIZE or SWP_NOZORDER or SWP_NOACTIVATE,
        )
    }

    private fun resizeHit(lParam: WinDef.LPARAM): Int? {
        if (maximized.value) return null
        return resizeBorderHit(lParam)
    }

    private fun resizeBorderHit(lParam: WinDef.LPARAM): Int? {
        val (x, y) = screenPoint(lParam)
        val rect = WinDef.RECT()
        user32.GetWindowRect(handle, rect)
        val borderX = user32.GetSystemMetrics(SM_CXSIZEFRAME) + user32.GetSystemMetrics(SM_CXPADDEDBORDER)
        val borderY = user32.GetSystemMetrics(SM_CYSIZEFRAME) + user32.GetSystemMetrics(SM_CXPADDEDBORDER)
        val left = x < rect.left + borderX
        val right = x >= rect.right - minOf(borderX, 4)
        val top = y < rect.top + borderY
        val bottom = y >= rect.bottom - borderY
        return when {
            left && top -> HTTOPLEFT
            right && top -> HTTOPRIGHT
            left && bottom -> HTBOTTOMLEFT
            right && bottom -> HTBOTTOMRIGHT
            top -> HTTOP
            bottom -> HTBOTTOM
            left -> HTLEFT
            right -> HTRIGHT
            else -> null
        }
    }

    private fun shouldOverrideResizeCursor(lParam: WinDef.LPARAM): Boolean {
        val hit = lParam.toInt() and 0xFFFF
        if (hit in HTLEFT..HTBOTTOMRIGHT) return true
        val point = WinDef.POINT()
        user32.GetCursorPos(point)
        return isResizeBorderPoint(point)
    }

    private fun checkResizeCursor() {
        if (!fullScreen.value && !maximized.value && !user32.IsZoomed(handle)) return
        val point = WinDef.POINT()
        user32.GetCursorPos(point)
        if (isResizeBorderPoint(point)) showArrowCursor()
    }

    private fun isResizeBorderPoint(point: WinDef.POINT): Boolean {
        val x = point.x
        val y = point.y
        val origin = WinDef.POINT()
        val client = WinDef.RECT()
        user32.ClientToScreen(handle, origin)
        user32.GetClientRect(handle, client)
        val borderX = user32.GetSystemMetrics(SM_CXSIZEFRAME) + user32.GetSystemMetrics(SM_CXPADDEDBORDER)
        val borderY = user32.GetSystemMetrics(SM_CYSIZEFRAME) + user32.GetSystemMetrics(SM_CXPADDEDBORDER)
        val insideClient = x >= origin.x && x < origin.x + client.right &&
            y >= origin.y && y < origin.y + client.bottom
        return insideClient && (
            x < origin.x + borderX || x >= origin.x + client.right - borderX ||
                y < origin.y + borderY || y >= origin.y + client.bottom - borderY
            )
    }

    private fun showArrowCursor() {
        val arrow = user32.LoadCursorW(null, Pointer.createConstant(IDC_ARROW))
        user32.SetCursor(arrow)
    }

    private fun screenPoint(lParam: WinDef.LPARAM): Pair<Int, Int> {
        val packed = lParam.toInt()
        return (packed and 0xFFFF).toShort().toInt() to (packed ushr 16).toShort().toInt()
    }

    private fun isCaptionPoint(lParam: WinDef.LPARAM): Boolean {
        val packed = lParam.toInt()
        val x = (packed and 0xFFFF).toShort().toInt()
        val y = (packed ushr 16).toShort().toInt()
        val origin = WinDef.POINT()
        val client = WinDef.RECT()
        user32.ClientToScreen(handle, origin)
        user32.GetClientRect(handle, client)
        return y >= origin.y && y < origin.y + captionHeightPx &&
            x >= origin.x + captionLeadingButtonWidthPx && x < origin.x + client.right - captionButtonsWidthPx
    }


    private fun updateWindowCorners(maximized: Boolean) {
        val cornerPreference = IntByReference(if (maximized) DWMWCP_DONOTROUND else DWMWCP_ROUND)
        dwm.DwmSetWindowAttribute(handle, DWMWA_WINDOW_CORNER_PREFERENCE, cornerPreference.pointer, 4)
    }

    private companion object {
        const val GWL_STYLE = -16
        const val GWL_WNDPROC = -4
        const val WS_CAPTION = 0x00C00000
        const val WS_THICKFRAME = 0x00040000
        const val WS_MINIMIZEBOX = 0x00020000
        const val WS_MAXIMIZEBOX = 0x00010000
        const val WS_SYSMENU = 0x00080000
        const val FRAME_CHANGED = 0x0037
        const val SWP_NOSIZE = 0x0001
        const val SWP_NOZORDER = 0x0004
        const val SWP_NOACTIVATE = 0x0010
        const val SWP_FRAMECHANGED = 0x0020
        const val MONITOR_DEFAULTTONEAREST = 2
        const val DWMWA_NCRENDERING_POLICY = 2
        const val DWMWA_TRANSITIONS_FORCEDISABLED = 3
        const val DWMWA_WINDOW_CORNER_PREFERENCE = 33
        const val DWMWCP_DONOTROUND = 1
        const val DWMWCP_ROUND = 2
        const val SW_HIDE = 0
        const val SW_MAXIMIZE = 3
        const val SW_SHOW = 5
        const val SW_MINIMIZE = 6
        const val SW_RESTORE = 9
        const val WM_GETMINMAXINFO = 0x0024
        const val WM_WINDOWPOSCHANGING = 0x0046
        const val WM_NCCALCSIZE = 0x0083
        const val WM_EXITSIZEMOVE = 0x0232
        const val WM_NCHITTEST = 0x0084
        const val WM_SETCURSOR = 0x0020
        const val IDC_ARROW = 32512
        const val WM_SYSCOMMAND = 0x0112
        const val WM_SIZE = 0x0005
        const val SC_SIZE = 0xF000
        const val WM_NCLBUTTONDOWN = 0x00A1
        const val WM_NCLBUTTONUP = 0x00A2
        const val WM_COMMAND = 0x0111
        const val WM_CONTEXTMENU = 0x007B
        const val WM_LBUTTONUP = 0x0202
        const val WM_RBUTTONUP = 0x0205
        const val VK_LBUTTON = 0x01
        const val SM_CXDRAG = 4
        const val SM_CYDRAG = 5
        const val SM_CXSIZEFRAME = 32
        const val SM_CYSIZEFRAME = 33
        const val SM_CXPADDEDBORDER = 92
        const val HTTRANSPARENT = -1
        const val HTCLIENT = 1
        const val HTCAPTION = 2
        const val HTLEFT = 10
        const val HTRIGHT = 11
        const val HTTOP = 12
        const val HTTOPLEFT = 13
        const val HTTOPRIGHT = 14
        const val HTBOTTOM = 15
        const val HTBOTTOMLEFT = 16
        const val HTBOTTOMRIGHT = 17
    }
}
