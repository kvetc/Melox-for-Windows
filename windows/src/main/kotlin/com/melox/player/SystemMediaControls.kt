package com.melox.player

import com.melox.player.model.displayArtistName
import com.melox.player.playback.PlaybackStatus
import com.sun.jna.Native
import com.sun.jna.Pointer
import com.sun.jna.WString
import com.sun.jna.win32.StdCallLibrary
import com.sun.jna.win32.StdCallLibrary.StdCallCallback
import java.nio.file.Files
import java.nio.file.StandardCopyOption
import javax.swing.SwingUtilities

private interface NativeSmtcLibrary : StdCallLibrary {
    fun melox_smtc_new(): Pointer?
    fun melox_smtc_subscribe(host: Pointer, onButton: StdCallCallback, onPosition: StdCallCallback): Int
    fun melox_smtc_update_display(host: Pointer, title: WString, artist: WString, album: WString, path: WString): Int
    fun melox_smtc_set_enabled(host: Pointer, enabled: Boolean): Int
    fun melox_smtc_update_state(host: Pointer, status: Int): Int
    fun melox_smtc_update_timeline(host: Pointer, positionMs: Long, durationMs: Long): Int
    fun melox_smtc_close(host: Pointer)
}

internal class SystemMediaControls(
    private val onPlay: () -> Unit,
    private val onPause: () -> Unit,
    private val onPrevious: () -> Unit,
    private val onNext: () -> Unit,
    private val onSeek: (Long) -> Unit,
) {
    private val native = run {
        val libraryFile = Files.createTempFile("melox-smtc", ".dll")
        requireNotNull(ClassLoader.getSystemResourceAsStream("melox-smtc.dll")).use { input ->
            Files.copy(input, libraryFile, StandardCopyOption.REPLACE_EXISTING)
        }
        libraryFile.toFile().deleteOnExit()
        Native.load(libraryFile.toAbsolutePath().toString(), NativeSmtcLibrary::class.java)
    }
    private var host: Pointer? = null
    private var buttonCallback: StdCallCallback? = null
    private var positionCallback: StdCallCallback? = null
    private var trackId: String? = null
    private var status: PlaybackStatus? = null
    private var timelineUpdatedNs = 0L

    @Synchronized
    fun attach() {
        if (host != null) return
        val currentHost = native.melox_smtc_new() ?: error("无法初始化 Windows 媒体控制")
        host = currentHost
        val button = object : StdCallCallback {
            fun callback(button: Int) {
                runCatching {
                    SwingUtilities.invokeLater {
                        when (button) {
                            BUTTON_PLAY -> onPlay()
                            BUTTON_PAUSE -> onPause()
                            BUTTON_PREVIOUS -> onPrevious()
                            BUTTON_NEXT -> onNext()
                        }
                    }
                }.onFailure { it.printStackTrace() }
            }
        }
        val position = object : StdCallCallback {
            fun callback(positionMs: Long) {
                runCatching { SwingUtilities.invokeLater { onSeek(positionMs) } }
                    .onFailure { it.printStackTrace() }
            }
        }
        buttonCallback = button
        positionCallback = position
        val result = native.melox_smtc_subscribe(currentHost, button, position)
        if (result < 0) error("SMTC event subscription failed: 0x${result.toUInt().toString(16)}")
    }

    @Synchronized
    fun update(state: AppUiState) {
        val currentHost = host ?: return
        val track = state.currentTrack
        val now = System.nanoTime()
        val trackChanged = track?.id != trackId
        val statusChanged = state.playback.status != status
        runCatching {
            if (trackChanged) {
                if (track != null) {
                    checkNative(native.melox_smtc_update_display(
                        currentHost,
                        WString(track.title),
                        WString(displayArtistName(track.artist)),
                        WString(track.album.orEmpty()),
                        WString(track.path.toAbsolutePath().normalize().toString()),
                    ))
                }
                trackId = track?.id
                timelineUpdatedNs = 0L
            }
            if (trackChanged || statusChanged) {
                val playbackStatus = when {
                    track == null -> MEDIA_STATUS_CLOSED
                    state.playback.status == PlaybackStatus.PLAYING -> MEDIA_STATUS_PLAYING
                    state.playback.status == PlaybackStatus.PAUSED -> MEDIA_STATUS_PAUSED
                    else -> MEDIA_STATUS_STOPPED
                }
                checkNative(native.melox_smtc_update_state(currentHost, playbackStatus))
                status = state.playback.status
            }
            val duration = state.playback.durationMs.takeIf { it > 0L } ?: track?.durationMs ?: 0L
            val position = state.playback.positionMs.coerceIn(0L, duration.coerceAtLeast(0L))
            if (track != null && duration > 0L &&
                (trackChanged || statusChanged || now - timelineUpdatedNs >= 1_000_000_000L)
            ) {
                checkNative(native.melox_smtc_update_timeline(currentHost, position, duration))
                timelineUpdatedNs = now
            }
        }.onFailure { it.printStackTrace() }
    }

    @Synchronized
    fun close() {
        host?.let { currentHost ->
            runCatching { native.melox_smtc_update_state(currentHost, MEDIA_STATUS_CLOSED) }
            native.melox_smtc_close(currentHost)
        }
        host = null
        buttonCallback = null
        positionCallback = null
    }

    private fun checkNative(result: Int) {
        if (result < 0) error("Windows media call failed: 0x${result.toUInt().toString(16)}")
    }

    private companion object {
        const val MEDIA_STATUS_CLOSED = 0
        const val MEDIA_STATUS_STOPPED = 3
        const val MEDIA_STATUS_PLAYING = 4
        const val MEDIA_STATUS_PAUSED = 5
        const val BUTTON_PLAY = 0
        const val BUTTON_PAUSE = 1
        const val BUTTON_NEXT = 6
        const val BUTTON_PREVIOUS = 7
    }
}
