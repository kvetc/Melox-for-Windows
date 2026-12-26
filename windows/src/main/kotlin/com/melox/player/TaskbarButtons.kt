package com.melox.player

import com.melox.player.playback.PlaybackStatus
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
import javax.swing.SwingUtilities

private const val THB_ICON = 0x0002
private const val THB_TOOLTIP = 0x0004
private const val THB_FLAGS = 0x0008
private const val THBF_ENABLED = 0
private const val THBF_DISABLED = 1

private interface NativeTaskbarBridge : StdCallLibrary {
    fun melox_taskbar_create(): Pointer?
}

private interface TaskbarIconLibrary : StdCallLibrary {
    fun LoadImageW(instance: Pointer?, name: WString, type: Int, width: Int, height: Int, flags: Int): Pointer?
    fun DestroyIcon(icon: Pointer): Boolean
}

@Structure.FieldOrder("mask", "id", "bitmap", "icon", "tip", "flags")
class ThumbButton : Structure() {
    @JvmField var mask = THB_ICON or THB_TOOLTIP or THB_FLAGS
    @JvmField var id = 0
    @JvmField var bitmap = 0
    @JvmField var icon: Pointer? = null
    @JvmField var tip = CharArray(260)
    @JvmField var flags = THBF_ENABLED

    fun setTip(value: String) {
        tip = CharArray(260)
        val characters = value.toCharArray()
        System.arraycopy(characters, 0, tip, 0, minOf(characters.size, tip.size - 1))
    }

}

internal class TaskbarButtons(
    private val nativeWindow: NativeWindowManager,
    private val onPrevious: () -> Unit,
    private val onPlayPause: () -> Unit,
    private val onNext: () -> Unit,
) {
    private val bridge = run {
        val file = Files.createTempFile("melox-taskbar", ".dll")
        requireNotNull(ClassLoader.getSystemResourceAsStream("melox-smtc.dll")).use { input ->
            Files.copy(input, file, StandardCopyOption.REPLACE_EXISTING)
        }
        file.toFile().deleteOnExit()
        Native.load(file.toAbsolutePath().toString(), NativeTaskbarBridge::class.java)
    }
    private val imageLibrary = Native.load("user32", TaskbarIconLibrary::class.java)
    @Suppress("UNCHECKED_CAST")
    private val buttons = ThumbButton().toArray(3) as Array<ThumbButton>
    private val iconFiles = mutableListOf<Path>()
    private val icons = mutableListOf<Pointer>()
    private var taskbar: Pointer? = null
    private var windowHandle: WinDef.HWND? = null

    @Synchronized
    fun attach(window: Window) {
        if (taskbar != null) return
        runCatching {
            icons += listOf("player-previous", "player-play", "player-next", "player-pause").map(::loadIcon)
            buttons[0].configure(ID_PREVIOUS, "上一曲", icons[0])
            buttons[1].configure(ID_PLAY_PAUSE, "播放", icons[1])
            buttons[2].configure(ID_NEXT, "下一曲", icons[2])
            buttons.forEach(ThumbButton::write)
            taskbar = bridge.melox_taskbar_create() ?: error("无法初始化任务栏")
            windowHandle = WinDef.HWND(Native.getWindowPointer(window))
            check(call(taskbar!!, 15, windowHandle, buttons.size, buttons[0].pointer) >= 0)
            buttons.forEach { button ->
                check(call(taskbar!!, 16, windowHandle, 1, button.pointer) >= 0)
            }
        }.onFailure {
            it.printStackTrace()
            close()
        }
        nativeWindow.onTaskbarCommand = { id ->
            if (id !in ID_PREVIOUS..ID_NEXT) {
                false
            } else {
                SwingUtilities.invokeLater {
                    when (id) {
                        ID_PREVIOUS -> onPrevious()
                        ID_PLAY_PAUSE -> onPlayPause()
                        ID_NEXT -> onNext()
                    }
                }
                true
            }
        }
    }

    @Synchronized
    fun update(state: AppUiState) {
        val currentTaskbar = taskbar ?: return
        val enabled = state.currentTrack != null
        buttons.forEachIndexed { index, button ->
            button.flags = if (enabled) THBF_ENABLED else THBF_DISABLED
            if (index == 1) {
                val playing = state.playback.status == PlaybackStatus.PLAYING
                button.icon = if (playing) icons[3] else icons[1]
                button.setTip(if (playing) "暂停" else "播放")
            }
            button.write()
        }
        runCatching { call(currentTaskbar, 16, buttons.size, buttons[0].pointer) }
    }

    private fun ThumbButton.configure(id: Int, tooltip: String, icon: Pointer) {
        mask = THB_ICON or THB_TOOLTIP or THB_FLAGS
        flags = THBF_ENABLED
        this.id = id
        this.icon = icon
        setTip(tooltip)
    }

    private fun loadIcon(name: String): Pointer {
        val file = Files.createTempFile("melox-$name", ".ico")
        requireNotNull(ClassLoader.getSystemResourceAsStream("icons/$name.ico")).use { input ->
            Files.copy(input, file, StandardCopyOption.REPLACE_EXISTING)
        }
        iconFiles.add(file)
        return imageLibrary.LoadImageW(null, WString(file.toString()), IMAGE_ICON, 0, 0, LR_LOADFROMFILE or LR_DEFAULTSIZE)
            ?: error("无法加载任务栏图标 $name")
    }

    @Synchronized
    fun close() {
        nativeWindow.onTaskbarCommand = null
        taskbar?.let { call(it, 2) }
        taskbar = null
        windowHandle = null
        icons.forEach { runCatching { imageLibrary.DestroyIcon(it) } }
        icons.clear()
        iconFiles.forEach { runCatching { Files.deleteIfExists(it) } }
        iconFiles.clear()
    }

    private companion object {
        const val ID_PREVIOUS = 2001
        const val ID_PLAY_PAUSE = 2002
        const val ID_NEXT = 2003
        const val IMAGE_ICON = 1
        const val LR_LOADFROMFILE = 0x0010
        const val LR_DEFAULTSIZE = 0x0040
    }
}

private fun call(instance: Pointer, index: Int, vararg arguments: Any?): Int {
    val method = instance.getPointer(0).getPointer(index * Native.POINTER_SIZE.toLong())
    return Function.getFunction(method, Function.ALT_CONVENTION).invokeInt(arrayOf(instance, *arguments))
}
