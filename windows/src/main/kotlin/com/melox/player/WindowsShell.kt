package com.melox.player

import com.sun.jna.Native
import com.sun.jna.Pointer
import com.sun.jna.WString
import com.sun.jna.platform.win32.WinDef
import com.sun.jna.win32.StdCallLibrary
import java.nio.file.Path

private interface ExplorerShellApi : StdCallLibrary {
    fun ShellExecuteW(
        window: WinDef.HWND?,
        operation: WString,
        file: WString,
        parameters: WString,
        directory: WString?,
        showCommand: Int,
    ): Pointer?
}

internal fun openExplorerSelection(path: Path) {
    val result = Native.load("shell32", ExplorerShellApi::class.java).ShellExecuteW(
        null,
        WString("open"),
        WString("explorer.exe"),
        WString(explorerSelectArgument(path)),
        null,
        1,
    )
    check(Pointer.nativeValue(result) > 32) { "无法打开文件位置" }
}
