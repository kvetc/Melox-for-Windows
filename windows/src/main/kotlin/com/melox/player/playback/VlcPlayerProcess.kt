package com.melox.player.playback

import java.io.BufferedWriter
import java.io.OutputStreamWriter
import java.nio.file.Path
import java.util.Base64
import java.util.concurrent.TimeUnit
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch

internal const val PLAYER_PROCESS_ARGUMENT = "--melox-player-process"

internal class VlcPlayerProcess(
    private val onSnapshot: (PlaybackSnapshot) -> Unit,
) {
    private val lock = Any()
    private var process: Process? = null
    private var writer: BufferedWriter? = null
    @Volatile var playing = false
        private set
    @Volatile var positionMs = 0L
        private set
    @Volatile var durationMs = 0L
        private set
    @Volatile var requestedVolume = 80
        private set

    fun play(path: Path, startPositionMs: Long = 0L) {
        start()
        positionMs = startPositionMs.coerceAtLeast(0L)
        send("PLAY ${Base64.getEncoder().encodeToString(path.toAbsolutePath().normalize().toString().toByteArray())} ${startPositionMs.coerceAtLeast(0L)}")
    }

    fun setVolume(volume: Int) {
        requestedVolume = volume.coerceIn(0, 200)
        send("VOLUME ${volume.coerceIn(0, 200)}")
    }

    fun setRate(rate: Float) {
        send("RATE $rate")
    }

    fun seek(positionMs: Long) {
        send("SEEK ${positionMs.coerceAtLeast(0L)}")
    }

    fun setTransitionEqualizer(amps: FloatArray) {
        send("EQ ${amps.joinToString(",")}")
    }

    fun clearTransitionEqualizer() {
        send("EQ_CLEAR")
    }

    fun togglePause() {
        send("PAUSE")
    }

    fun stop() {
        playing = false
        send("STOP")
    }

    fun close() {
        val current = synchronized(lock) { process ?: return }
        runCatching { send("CLOSE") }
        runCatching { writer?.close() }
        if (!current.waitFor(2, TimeUnit.SECONDS)) current.destroyForcibly()
        synchronized(lock) {
            process = null
            writer = null
        }
    }

    private fun start() {
        synchronized(lock) {
            if (process?.isAlive == true) return
            val command = ProcessHandle.current().info().command().orElseThrow()
            val executable = Path.of(command).fileName.toString().lowercase()
            val arguments = if (executable == "java.exe" || executable == "java") {
                listOf(command, "-cp", System.getProperty("java.class.path"), "com.melox.player.MainKt", PLAYER_PROCESS_ARGUMENT)
            } else {
                listOf(command, PLAYER_PROCESS_ARGUMENT)
            }
            val builder = ProcessBuilder(arguments).redirectError(ProcessBuilder.Redirect.DISCARD)
            builder.environment()["JAVA_TOOL_OPTIONS"] = "-Xms16m -Xmx96m -XX:+UseSerialGC -XX:TieredStopAtLevel=1"
            val started = builder.start()
            process = started
            writer = started.outputStream.bufferedWriter()
            val input = started.inputStream.bufferedReader()
            Thread {
                try {
                    input.forEachLine(::handleLine)
                } catch (_: Exception) {
                }
                playing = false
            }.apply {
                isDaemon = true
                name = "melox-player-process-events"
                start()
            }
        }
    }

    private fun send(command: String) {
        synchronized(lock) {
            try {
                start()
                val output = writer ?: return
                output.write(command)
                output.newLine()
                output.flush()
            } catch (_: Exception) {
                playing = false
                process = null
                writer = null
            }
        }
    }

    private fun handleLine(line: String) {
        val parts = line.split(' ', limit = 2)
        val value = parts.getOrNull(1)
        playing = when (parts[0]) {
            "PLAYING" -> true
            "PAUSED", "STOPPED", "ENDED", "ERROR" -> false
            else -> playing
        }
        when (parts[0]) {
            "TIME" -> positionMs = value?.toLongOrNull() ?: 0L
            "LENGTH" -> durationMs = value?.toLongOrNull() ?: 0L
            "STOPPED" -> positionMs = 0L
        }
        val snapshot = when (parts[0]) {
            "PLAYING" -> PlaybackSnapshot(status = PlaybackStatus.PLAYING)
            "PAUSED" -> PlaybackSnapshot(status = PlaybackStatus.PAUSED)
            "STOPPED" -> PlaybackSnapshot(status = PlaybackStatus.IDLE, positionMs = 0L)
            "ENDED" -> PlaybackSnapshot(status = PlaybackStatus.ENDED)
            "ERROR" -> PlaybackSnapshot(status = PlaybackStatus.ERROR, error = "辅助播放通道播放失败")
            "TIME" -> PlaybackSnapshot(positionMs = value?.toLongOrNull() ?: 0L)
            "LENGTH" -> PlaybackSnapshot(durationMs = value?.toLongOrNull() ?: 0L)
            else -> return
        }
        onSnapshot(snapshot)
    }
}

fun runVlcPlayerProcess() {
    val player = VlcAudioPlayer()
    val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    scope.launch {
        player.state.collect { snapshot ->
            when (snapshot.status) {
                PlaybackStatus.PLAYING -> println("PLAYING")
                PlaybackStatus.PAUSED -> println("PAUSED")
                PlaybackStatus.ENDED -> println("ENDED")
                PlaybackStatus.IDLE -> println("STOPPED")
                PlaybackStatus.ERROR -> println("ERROR")
            }
            println("TIME ${snapshot.positionMs}")
            println("LENGTH ${snapshot.durationMs}")
            System.out.flush()
        }
    }
    try {
        while (true) {
            val line = readLine() ?: break
            val parts = line.split(' ', limit = 3)
            val value = parts.getOrNull(1).orEmpty()
            when (parts[0]) {
                "PLAY" -> runCatching {
                    val decoded = String(Base64.getDecoder().decode(value))
                    val startPositionMs = parts.getOrNull(2)?.toLongOrNull() ?: 0L
                    player.play(Path.of(decoded), startPositionMs, 1f)
                }.onFailure { println("ERROR") }
                "RATE" -> value.toFloatOrNull()?.let(player::setPlaybackSpeed)
                "VOLUME" -> value.toIntOrNull()?.let(player::setVolume)
                "SEEK" -> value.toLongOrNull()?.let(player::seekTo)
                "EQ" -> player.setTransitionEqualizer(
                    value.split(',').mapNotNull(String::toFloatOrNull).toFloatArray(),
                )
                "EQ_CLEAR" -> player.clearTransitionEqualizer()
                "PAUSE" -> player.togglePause()
                "STOP" -> player.stop()
                "CLOSE" -> break
            }
        }
    } finally {
        scope.cancel()
        player.close()
    }
}
