package com.melox.player.ui

import com.sun.jna.Function
import com.sun.jna.Memory
import com.sun.jna.Native
import com.sun.jna.Pointer
import com.sun.jna.WString
import com.sun.jna.platform.win32.Guid.GUID
import com.sun.jna.platform.win32.Ole32
import com.sun.jna.platform.win32.WinDef.HWND
import com.sun.jna.platform.win32.WinNT
import com.sun.jna.ptr.PointerByReference
import com.sun.jna.win32.StdCallLibrary
import java.awt.KeyboardFocusManager
import java.nio.file.Files
import java.nio.file.Path

private interface WindowsShellDialogApi : StdCallLibrary {
    fun SHCreateItemFromParsingName(
        path: WString,
        bindContext: Pointer?,
        shellItemId: GUID,
        result: PointerByReference,
    ): WinNT.HRESULT
}

private enum class SystemDialogKind(val classId: String, val interfaceId: String) {
    OPEN("DC1C5A9C-E88A-4DDE-A5A1-60F82A20AEF7", "D57C7288-D4AD-4768-BE02-9D969532D960"),
    SAVE("C0B4E2F3-BA21-4773-8DBA-335EC946EB8B", "84BCCD23-5FDE-4CDB-AEA4-AF64B83D78AB"),
}

private class WindowsSystemFileDialog(
    private val kind: SystemDialogKind,
    private val title: String,
    private val initialDirectory: Path,
    private val filterName: String? = null,
    private val filterPattern: String? = null,
    private val pickFolders: Boolean = false,
    private val defaultFileName: String? = null,
    private val defaultExtension: String? = null,
) {
    private val ole = Ole32.INSTANCE
    private val shell = Native.load("shell32", WindowsShellDialogApi::class.java)
    private var dialog: Pointer? = null
    private var initializeCom = false

    fun show(): Path? {
        val initialization = ole.CoInitializeEx(null, Ole32.COINIT_APARTMENTTHREADED).toInt()
        if (initialization < 0 && initialization != RPC_E_CHANGED_MODE) {
            checkWindowsResult(initialization)
        }
        initializeCom = initialization >= 0
        try {
            dialog = createDialog()
            configureDialog()
            val owner = KeyboardFocusManager.getCurrentKeyboardFocusManager().activeWindow?.let {
                HWND(Native.getWindowPointer(it))
            }
            val result = call(3, owner)
            if (result == ERROR_CANCELLED) return null
            checkWindowsResult(result)
            return selectedPath()
        } finally {
            dialog?.let { release(it) }
            dialog = null
            if (initializeCom) ole.CoUninitialize()
        }
    }

    private fun createDialog(): Pointer {
        val result = PointerByReference()
        val hr = ole.CoCreateInstance(
            GUID(kind.classId),
            null,
            CLSCTX_SERVER,
            GUID(kind.interfaceId),
            result,
        ).toInt()
        checkWindowsResult(hr)
        return requireNotNull(result.value)
    }

    private fun configureDialog() {
        if (filterName != null && filterPattern != null) {
            val name = Memory((filterName.length + 1) * 2L).apply { setWideString(0, filterName) }
            val pattern = Memory((filterPattern.length + 1) * 2L).apply { setWideString(0, filterPattern) }
            val filter = Memory((Native.POINTER_SIZE * 2).toLong())
            filter.setPointer(0, name)
            filter.setPointer(Native.POINTER_SIZE.toLong(), pattern)
            checkWindowsResult(call(4, 1, filter))
            checkWindowsResult(call(5, 1))
        }
        defaultFileName?.let { checkWindowsResult(call(15, WString(it))) }
        checkWindowsResult(call(17, WString(title)))
        defaultExtension?.let { checkWindowsResult(call(22, WString(it))) }

        var options = FOS_FORCEFILESYSTEM or FOS_NOCHANGEDIR
        options = options or when {
            pickFolders -> FOS_PICKFOLDERS or FOS_PATHMUSTEXIST
            kind == SystemDialogKind.SAVE -> FOS_OVERWRITEPROMPT or FOS_PATHMUSTEXIST or FOS_STRICTFILETYPES
            else -> FOS_FILEMUSTEXIST or FOS_PATHMUSTEXIST
        }
        checkWindowsResult(call(9, options))

        val directory = initialDirectory.takeIf(Files::isDirectory)
            ?: Path.of(System.getProperty("user.home"))
        val shellItem = createShellItem(directory)
        try {
            checkWindowsResult(call(11, shellItem))
        } finally {
            release(shellItem)
        }
    }

    private fun createShellItem(path: Path): Pointer {
        val result = PointerByReference()
        val hr = shell.SHCreateItemFromParsingName(
            WString(path.toAbsolutePath().normalize().toString()),
            null,
            GUID(IID_ISHELLITEM),
            result,
        ).toInt()
        checkWindowsResult(hr)
        return requireNotNull(result.value)
    }

    private fun selectedPath(): Path {
        val result = PointerByReference()
        checkWindowsResult(call(20, result))
        val item = requireNotNull(result.value)
        try {
            val pathPointer = PointerByReference()
            checkWindowsResult(call(item, 5, SIGDN_FILESYSPATH, pathPointer))
            return try {
                Path.of(requireNotNull(pathPointer.value).getWideString(0))
            } finally {
                ole.CoTaskMemFree(pathPointer.value)
            }
        } finally {
            release(item)
        }
    }

    private fun release(pointer: Pointer) {
        call(pointer, 2)
    }

    private fun call(index: Int, vararg arguments: Any?): Int = call(requireNotNull(dialog), index, *arguments)

    private fun call(pointer: Pointer, index: Int, vararg arguments: Any?): Int {
        val method = pointer.getPointer(0).getPointer((index * Native.POINTER_SIZE).toLong())
        val function = Function.getFunction(method, Function.ALT_CONVENTION)
        return function.invokeInt(arrayOf(pointer, *arguments))
    }
}

internal fun chooseWithWindowsFileDialog(
    title: String,
    initialDirectory: Path,
    filterName: String? = null,
    filterPattern: String? = null,
    pickFolders: Boolean = false,
    defaultFileName: String? = null,
    defaultExtension: String? = null,
): Path? = WindowsSystemFileDialog(
    kind = if (defaultFileName == null) SystemDialogKind.OPEN else SystemDialogKind.SAVE,
    title = title,
    initialDirectory = initialDirectory,
    filterName = filterName,
    filterPattern = filterPattern,
    pickFolders = pickFolders,
    defaultFileName = defaultFileName,
    defaultExtension = defaultExtension,
).show()

private fun checkWindowsResult(result: Int) {
    if (result < 0) {
        throw IllegalStateException("Windows 文件对话框调用失败：0x${result.toUInt().toString(16).uppercase()}")
    }
}

private const val CLSCTX_SERVER = 0x15
private const val FOS_OVERWRITEPROMPT = 0x0002
private const val FOS_STRICTFILETYPES = 0x0004
private const val FOS_NOCHANGEDIR = 0x0008
private const val FOS_PICKFOLDERS = 0x0020
private const val FOS_FORCEFILESYSTEM = 0x0040
private const val FOS_PATHMUSTEXIST = 0x0800
private const val FOS_FILEMUSTEXIST = 0x1000
internal const val SIGDN_FILESYSPATH = -2147123200
private const val ERROR_CANCELLED = -2147023673
private const val RPC_E_CHANGED_MODE = -2147417850
private const val IID_ISHELLITEM = "43826D1E-E718-42EE-BC55-A1E261C37BFE"
