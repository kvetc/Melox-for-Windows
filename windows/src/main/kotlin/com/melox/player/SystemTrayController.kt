package com.melox.player

import com.sun.jna.Function
import com.sun.jna.Native
import com.sun.jna.Pointer
import com.sun.jna.Structure
import com.sun.jna.WString
import com.sun.jna.platform.win32.WinDef
import com.sun.jna.win32.StdCallLibrary
import java.awt.Window
import java.nio.file.Files
import java.nio.file.Path
import java.nio.file.StandardCopyOption

internal class SystemTrayController(
    private val window: Window,
    private val nativeWindow: NativeWindowManager,
    private val onShowWindow: () -> Unit,
    private val onHideWindow: () -> Unit,
    private val onTogglePlayback: () -> Unit,
    private val onPrevious: () -> Unit,
    private val onNext: () -> Unit,
    private val onToggleDesktopLyrics: () -> Unit,
    private val onToggleDesktopLyricsLock: () -> Unit,
    private val onExit: () -> Unit,
) {
    private val shell = Native.load("shell32", ShellTrayLibrary::class.java)
    private val iconLibrary = Native.load("user32", TrayIconImageLibrary::class.java)
    private var windowVisible = true
    private var playing = false
    private var desktopLyricsEnabled = false
    private var desktopLyricsLocked = false
    private var added = false
    private var iconHandle: Pointer? = null
    private var iconFile: Path? = null
    private var data: NotifyIconData? = null
    private val nativeMenu = NativeTrayMenu(
        window,
        onToggleWindow = { if (windowVisible) onHideWindow() else onShowWindow() },
        onTogglePlayback = onTogglePlayback,
        onPrevious = onPrevious,
        onNext = onNext,
        onToggleDesktopLyrics = onToggleDesktopLyrics,
        onToggleDesktopLyricsLock = onToggleDesktopLyricsLock,
        onExit = onExit,
    )

    val isAvailable: Boolean
        get() = added

    fun attach() {
        if (added) return
        runCatching {
            nativeWindow.trayIconMessage = TRAY_MESSAGE
            nativeWindow.onTrayIconClick = { onShowWindow() }
            nativeWindow.onTrayIconRightClick = {
                nativeMenu.show(windowVisible, playing, desktopLyricsEnabled, desktopLyricsLocked)
            }
            val iconData = NotifyIconData()
            iconData.window = WinDef.HWND(Native.getWindowPointer(window))
            iconData.id = TRAY_ICON_ID
            iconData.flags = NIF_MESSAGE or NIF_ICON or NIF_TIP
            iconData.callbackMessage = TRAY_MESSAGE
            iconData.setTip("Melox for Windows")
            val iconPath = Files.createTempFile("melox-tray", ".ico")
            iconFile = iconPath
            ClassLoader.getSystemResourceAsStream("icon.ico")?.use { input ->
                Files.copy(input, iconPath, StandardCopyOption.REPLACE_EXISTING)
            }
            iconHandle = iconLibrary.LoadImageW(
                null,
                WString(iconPath.toString()),
                IMAGE_ICON,
                0,
                0,
                LR_LOADFROMFILE or LR_DEFAULTSIZE,
            )
            iconData.icon = iconHandle
            added = shell.Shell_NotifyIconW(NIM_ADD, iconData)
            if (!added) return@runCatching
            iconData.timeoutOrVersion = NOTIFYICON_VERSION_4
            shell.Shell_NotifyIconW(NIM_SETVERSION, iconData)
            iconData.write()
            data = iconData
        }.onFailure { close() }
    }

    fun setPlaying(playing: Boolean) {
        this.playing = playing
    }

    fun setWindowVisible(visible: Boolean) {
        windowVisible = visible
    }

    fun setDesktopLyricsState(enabled: Boolean, locked: Boolean) {
        desktopLyricsEnabled = enabled
        desktopLyricsLocked = locked
    }

    fun setTrackTitle(title: String?) {
        val current = data ?: return
        current.setTip(title?.let { "Melox - $it" } ?: "Melox for Windows")
        shell.Shell_NotifyIconW(NIM_MODIFY, current)
    }

    fun close() {
        data?.let { runCatching { shell.Shell_NotifyIconW(NIM_DELETE, it) } }
        data = null
        added = false
        nativeWindow.onTrayIconClick = null
        nativeWindow.onTrayIconRightClick = null
        nativeWindow.trayIconMessage = 0
        iconHandle?.let { runCatching { iconLibrary.DestroyIcon(it) } }
        iconHandle = null
        iconFile?.let { runCatching { Files.deleteIfExists(it) } }
        iconFile = null
    }

    private companion object {
        const val TRAY_ICON_ID = 1
        const val TRAY_MESSAGE = 0x8001
        const val NIF_MESSAGE = 0x0001
        const val NIF_ICON = 0x0002
        const val NIF_TIP = 0x0004
        const val NIM_ADD = 0
        const val NIM_MODIFY = 1
        const val NIM_DELETE = 2
        const val NIM_SETVERSION = 4
        const val NOTIFYICON_VERSION_4 = 4
        const val IMAGE_ICON = 1
        const val LR_LOADFROMFILE = 0x0010
        const val LR_DEFAULTSIZE = 0x0040
    }
}

private interface ShellTrayLibrary : StdCallLibrary {
    fun Shell_NotifyIconW(message: Int, data: NotifyIconData): Boolean
}

private interface TrayIconImageLibrary : StdCallLibrary {
    fun LoadImageW(
        instance: Pointer?,
        name: WString,
        type: Int,
        width: Int,
        height: Int,
        flags: Int,
    ): Pointer?
    fun DestroyIcon(icon: Pointer): Boolean
}

@Structure.FieldOrder(
    "size", "window", "id", "flags", "callbackMessage", "icon", "tip", "state", "stateMask",
    "info", "timeoutOrVersion", "infoTitle", "infoFlags", "guid", "balloonIcon",
)
class NotifyIconData : Structure() {
    @JvmField var size = 0
    @JvmField var window: WinDef.HWND? = null
    @JvmField var id = 0
    @JvmField var flags = 0
    @JvmField var callbackMessage = 0
    @JvmField var icon: Pointer? = null
    @JvmField var tip = CharArray(128)
    @JvmField var state = 0
    @JvmField var stateMask = 0
    @JvmField var info = CharArray(256)
    @JvmField var timeoutOrVersion = 0
    @JvmField var infoTitle = CharArray(64)
    @JvmField var infoFlags = 0
    @JvmField var guid = ByteArray(16)
    @JvmField var balloonIcon: Pointer? = null

    init {
        size = size()
        write()
    }

    fun setTip(value: String) {
        tip = CharArray(128)
        val characters = value.toCharArray()
        System.arraycopy(characters, 0, tip, 0, minOf(characters.size, tip.size - 1))
        write()
    }
}

private interface NativeMenuLibrary : StdCallLibrary {
    fun CreatePopupMenu(): Pointer?
    fun AppendMenuW(menu: Pointer, flags: Int, id: Long, text: WString?): Boolean
    fun TrackPopupMenu(
        menu: Pointer,
        flags: Int,
        x: Int,
        y: Int,
        reserved: Int,
        owner: WinDef.HWND,
        rect: Pointer?,
    ): Int
    fun DestroyMenu(menu: Pointer): Boolean
    fun GetCursorPos(point: WinDef.POINT): Boolean
    fun SetForegroundWindow(window: WinDef.HWND): Boolean
    fun PostMessageW(window: WinDef.HWND, message: Int, wParam: WinDef.WPARAM, lParam: WinDef.LPARAM): Boolean
}

private class NativeTrayMenu(
    private val window: Window,
    private val onToggleWindow: () -> Unit,
    private val onTogglePlayback: () -> Unit,
    private val onPrevious: () -> Unit,
    private val onNext: () -> Unit,
    private val onToggleDesktopLyrics: () -> Unit,
    private val onToggleDesktopLyricsLock: () -> Unit,
    private val onExit: () -> Unit,
) {
    private val user32 = Native.load("user32", NativeMenuLibrary::class.java)

    fun show(windowVisible: Boolean, playing: Boolean, desktopLyricsEnabled: Boolean, desktopLyricsLocked: Boolean) {
        val owner = WinDef.HWND(Native.getWindowPointer(window))
        WindowsMenuTheme.enableFor(owner)
        val menu = user32.CreatePopupMenu() ?: return
        try {
            user32.AppendMenuW(menu, MF_STRING, COMMAND_WINDOW, WString(if (windowVisible) "隐藏窗口" else "显示窗口"))
            user32.AppendMenuW(menu, MF_SEPARATOR, 0L, null)
            user32.AppendMenuW(
                menu,
                MF_STRING or if (desktopLyricsEnabled) MF_CHECKED else MF_UNCHECKED,
                COMMAND_DESKTOP_LYRICS,
                WString("桌面歌词"),
            )
            user32.AppendMenuW(
                menu,
                MF_STRING or if (desktopLyricsLocked) MF_CHECKED else MF_UNCHECKED,
                COMMAND_DESKTOP_LYRICS_LOCK,
                WString("固定桌面歌词"),
            )
            user32.AppendMenuW(menu, MF_SEPARATOR, 0L, null)
            user32.AppendMenuW(menu, MF_STRING, COMMAND_PLAY_PAUSE, WString(if (playing) "暂停" else "播放"))
            user32.AppendMenuW(menu, MF_STRING, COMMAND_PREVIOUS, WString("上一曲"))
            user32.AppendMenuW(menu, MF_STRING, COMMAND_NEXT, WString("下一曲"))
            user32.AppendMenuW(menu, MF_SEPARATOR, 0L, null)
            user32.AppendMenuW(menu, MF_STRING, COMMAND_EXIT, WString("退出应用"))
            val point = WinDef.POINT()
            user32.GetCursorPos(point)
            user32.SetForegroundWindow(owner)
            val command = user32.TrackPopupMenu(
                menu,
                TPM_RIGHTBUTTON or TPM_RETURNCMD or TPM_NONOTIFY,
                point.x,
                point.y,
                0,
                owner,
                null,
            )
            user32.PostMessageW(owner, WM_NULL, WinDef.WPARAM(0), WinDef.LPARAM(0))
            when (command) {
                COMMAND_WINDOW.toInt() -> onToggleWindow()
                COMMAND_PLAY_PAUSE.toInt() -> onTogglePlayback()
                COMMAND_PREVIOUS.toInt() -> onPrevious()
                COMMAND_NEXT.toInt() -> onNext()
                COMMAND_DESKTOP_LYRICS.toInt() -> onToggleDesktopLyrics()
                COMMAND_DESKTOP_LYRICS_LOCK.toInt() -> onToggleDesktopLyricsLock()
                COMMAND_EXIT.toInt() -> onExit()
            }
        } finally {
            user32.DestroyMenu(menu)
        }
    }

    private companion object {
        const val COMMAND_WINDOW = 1L
        const val COMMAND_PLAY_PAUSE = 2L
        const val COMMAND_PREVIOUS = 3L
        const val COMMAND_NEXT = 4L
        const val COMMAND_EXIT = 5L
        const val COMMAND_DESKTOP_LYRICS = 6L
        const val COMMAND_DESKTOP_LYRICS_LOCK = 7L
        const val MF_STRING = 0x0000
        const val MF_CHECKED = 0x0008
        const val MF_UNCHECKED = 0x0000
        const val MF_SEPARATOR = 0x0800
        const val TPM_RIGHTBUTTON = 0x0002
        const val TPM_RETURNCMD = 0x0100
        const val TPM_NONOTIFY = 0x0080
        const val WM_NULL = 0
    }
}

private interface MenuThemeKernel32 : StdCallLibrary {
    fun GetModuleHandleW(name: WString): Pointer?
    fun GetProcAddress(module: Pointer, ordinal: Pointer): Pointer?
}

private object WindowsMenuTheme {
    private val kernel = Native.load("kernel32", MenuThemeKernel32::class.java)
    private val themeModule by lazy { kernel.GetModuleHandleW(WString("uxtheme")) }
    private val setPreferredAppMode by lazy { themeFunction(135) }
    private val allowDarkModeForWindow by lazy { themeFunction(133) }
    private val flushMenuThemes by lazy { themeFunction(136) }

    fun enableFor(window: WinDef.HWND) {
        runCatching {
            setPreferredAppMode?.invokeInt(arrayOf(ALLOW_DARK))
            allowDarkModeForWindow?.invokeInt(arrayOf(window, true))
            flushMenuThemes?.invokeVoid(emptyArray())
        }
    }

    private fun themeFunction(ordinal: Int): Function? {
        val address = themeModule?.let { kernel.GetProcAddress(it, Pointer(ordinal.toLong())) } ?: return null
        return Function.getFunction(address, Function.ALT_CONVENTION)
    }

    private const val ALLOW_DARK = 1
}
