package com.melox.player

import com.sun.jna.Native
import com.sun.jna.Pointer
import com.sun.jna.WString
import com.sun.jna.platform.win32.WinNT
import com.sun.jna.win32.StdCallLibrary
import java.io.Closeable
import java.nio.file.Files
import java.nio.file.Path
import java.util.UUID
import javax.swing.SwingUtilities
import kotlin.concurrent.thread

private interface SingleInstanceNative : StdCallLibrary {
    fun CreateMutexW(attributes: Pointer?, initialOwner: Boolean, name: WString): WinNT.HANDLE?
    fun CreateEventW(attributes: Pointer?, manualReset: Boolean, initialState: Boolean, name: WString): WinNT.HANDLE?
    fun SetEvent(event: WinNT.HANDLE): Boolean
    fun WaitForSingleObject(handle: WinNT.HANDLE, milliseconds: Int): Int
    fun ReleaseMutex(mutex: WinNT.HANDLE): Boolean
    fun CloseHandle(handle: WinNT.HANDLE): Boolean
}

internal class SingleInstanceManager(
    private val instanceNamespace: String = System.getenv("MELOX_INSTANCE_NAMESPACE")
        ?.takeIf(String::isNotBlank)?.let { "-$it" }.orEmpty(),
    private val requestDirectory: Path = Path.of(
        System.getProperty("java.io.tmpdir"),
        "Melox for Windows",
        "instance-requests${instanceNamespace.replace(Regex("[^A-Za-z0-9_-]"), "_")}",
    ),
) : Closeable {
    private val native = Native.load("kernel32", SingleInstanceNative::class.java)
    private val lock = Any()
    private var mutex: WinNT.HANDLE? = null
    private var event: WinNT.HANDLE? = null
    private var listener: Thread? = null
    @Volatile private var running = true
    private var pendingActivation = false
    private val pendingPaths = mutableListOf<Path>()

    var onActivate: ((List<Path>) -> Unit)? = null
        set(value) {
            val action = synchronized(lock) {
                field = value
                if (value != null && pendingActivation) {
                    pendingActivation = false
                    val paths = pendingPaths.toList()
                    pendingPaths.clear()
                    value to paths
                } else {
                    null
                }
            }
            action?.let { (callback, paths) -> SwingUtilities.invokeLater { callback(paths) } }
        }

    fun acquire(paths: List<Path> = emptyList()): Boolean {
        val createdMutex = requireNotNull(native.CreateMutexW(null, true, WString(MUTEX_NAME + instanceNamespace)))
        if (Native.getLastError() == ERROR_ALREADY_EXISTS) {
            sendOpenRequest(paths)
            native.CreateEventW(null, false, false, WString(EVENT_NAME + instanceNamespace))?.let {
                native.SetEvent(it)
                native.CloseHandle(it)
            }
            native.CloseHandle(createdMutex)
            return false
        }
        mutex = createdMutex
        event = requireNotNull(native.CreateEventW(null, false, false, WString(EVENT_NAME + instanceNamespace)))
        listener = thread(name = "Melox single instance", isDaemon = true) { listen() }
        return true
    }

    private fun sendOpenRequest(paths: List<Path>) {
        if (paths.isEmpty()) return
        runCatching {
            Files.createDirectories(requestDirectory)
            Files.write(
                requestDirectory.resolve("${UUID.randomUUID()}.request"),
                paths.map { it.toAbsolutePath().normalize().toString() },
            )
        }
    }

    private fun listen() {
        val currentEvent = event ?: return
        while (running) {
            if (native.WaitForSingleObject(currentEvent, INFINITE) != WAIT_OBJECT_0) continue
            if (!running) break
            requestActivation()
        }
    }

    private fun consumeOpenRequests(): List<Path> {
        if (!Files.isDirectory(requestDirectory)) return emptyList()
        val requests = runCatching {
            Files.list(requestDirectory).use { files ->
                files.filter { it.fileName.toString().endsWith(".request") }.sorted().toList()
            }
        }.getOrDefault(emptyList())
        return requests.flatMap { request ->
            runCatching {
                val paths = Files.readAllLines(request).mapNotNull { line ->
                    runCatching { Path.of(line) }.getOrNull()
                }
                Files.deleteIfExists(request)
                paths
            }.getOrDefault(emptyList())
        }
    }

    private fun requestActivation() {
        val paths = consumeOpenRequests()
        val action = synchronized(lock) {
            pendingPaths.addAll(paths)
            val callback = onActivate
            if (callback == null) {
                pendingActivation = true
                null
            } else {
                val requestedPaths = pendingPaths.toList()
                pendingPaths.clear()
                pendingActivation = false
                callback to requestedPaths
            }
        }
        action?.let { (callback, requestedPaths) ->
            SwingUtilities.invokeLater { callback(requestedPaths) }
        }
    }

    override fun close() {
        val currentListener: Thread?
        synchronized(lock) {
            if (!running) return
            running = false
            event?.let(native::SetEvent)
            currentListener = listener
        }
        if (currentListener != null && currentListener != Thread.currentThread()) currentListener.join(1_000)
        event?.let(native::CloseHandle)
        mutex?.let {
            native.ReleaseMutex(it)
            native.CloseHandle(it)
        }
        event = null
        mutex = null
        listener = null
    }

    private companion object {
        const val MUTEX_NAME = "Local\\MeloxForWindows.SingleInstance"
        const val EVENT_NAME = "Local\\MeloxForWindows.Activate"
        const val ERROR_ALREADY_EXISTS = 183
        const val WAIT_OBJECT_0 = 0
        const val INFINITE = -1
    }
}
