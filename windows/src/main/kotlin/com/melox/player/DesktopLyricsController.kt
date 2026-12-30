package com.melox.player

import com.melox.player.library.ArtworkReader
import com.melox.player.model.LyricAnimationMode
import com.melox.player.model.Track
import com.melox.player.model.LyricsUiState
import com.melox.player.playback.PlaybackStatus
import com.melox.player.settings.AppSettings
import com.melox.player.settings.DesktopLyricsSettings
import java.io.Closeable
import java.nio.file.Files
import java.nio.file.Path
import java.nio.file.StandardCopyOption
import java.util.Base64
import java.util.Locale
import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.asCoroutineDispatcher
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

private data class DesktopLyricsFrame(
    val settings: AppSettings,
    val track: com.melox.player.model.Track?,
    val positionMs: Long,
    val durationMs: Long,
    val playing: Boolean,
    val positionRevision: Long,
    val positionTimestampMs: Long,
    val lyrics: LyricsUiState,
)

class DesktopLyricsController(
    private val state: StateFlow<AppUiState>,
    private val onGeometryChanged: (Int, Int, Int, Int) -> Unit,
    private val onDisabled: () -> Unit,
    private val executable: Path? = findDesktopLyricsExecutable(),
    private val environment: Map<String, String> = emptyMap(),
) : Closeable {
    private val executor = Executors.newSingleThreadExecutor { runnable ->
        Thread(runnable, "desktop-lyrics").apply { isDaemon = true }
    }
    private val scope = CoroutineScope(SupervisorJob() + executor.asCoroutineDispatcher())
    private var process: Process? = null
    private var reader: Thread? = null
    private var periodicJob: Job? = null
    private var artworkKey: Pair<String, Long>? = null
    private var artworkBytes: ByteArray? = null
    private var artworkSent = false
    @Volatile
    private var closed = false

    init {
        scope.launch {
            state.map { it.toDesktopLyricsFrame() }.distinctUntilChanged().collect { frame ->
                if (frame.settings.desktopLyrics.enabled) {
                    sendState(frame)
                    startPositionUpdates()
                } else {
                    stopPositionUpdates()
                    stopProcess()
                }
            }
        }
    }

    private fun AppUiState.toDesktopLyricsFrame() = DesktopLyricsFrame(
        settings = settings,
        track = currentTrack,
        positionMs = playback.positionMs,
        durationMs = playback.durationMs.takeIf { it > 0L } ?: currentTrack?.durationMs ?: 0L,
        playing = playback.status == PlaybackStatus.PLAYING,
        positionRevision = positionDiscontinuityRevision,
        positionTimestampMs = positionUpdateElapsedRealtimeMs,
        lyrics = lyrics,
    )

    private fun startPositionUpdates() {
        if (periodicJob?.isActive == true) return
        periodicJob = scope.launch {
            while (isActive) {
                delay(1_000L)
                if (state.value.settings.desktopLyrics.enabled) sendState(state.value.toDesktopLyricsFrame())
            }
        }
    }

    private fun stopPositionUpdates() {
        periodicJob?.cancel()
        periodicJob = null
    }

    private fun sendState(frame: DesktopLyricsFrame) {
        if (closed) return
        val current = process
        if (current == null || !current.isAlive) {
            val path = executable ?: return
            if (!Files.isRegularFile(path)) return
            process = runCatching {
                val builder = ProcessBuilder(path.toAbsolutePath().normalize().toString())
                    .directory(path.parent.toFile())
                    .redirectErrorStream(false)
                builder.environment().putAll(environment)
                prepareMiSansFont()?.let { font -> builder.environment()["MELOX_FONT_PATH"] = font.toString() }
                builder.start()
            }.onFailure { it.printStackTrace() }.getOrNull() ?: return
            artworkSent = false
            startGeometryReader(requireNotNull(process))
        }
        val artwork = artworkFor(frame.track)
        val payload = frame.toJson(if (artworkSent) null else artwork)
        runCatching {
            val output = process?.outputStream ?: return
            output.write(payload.toByteArray(Charsets.UTF_8))
            output.flush()
            artworkSent = true
        }.onFailure {
            process?.destroy()
            process = null
        }
    }

    private fun prepareMiSansFont(): Path? = runCatching {
        val bytes = requireNotNull(ClassLoader.getSystemResourceAsStream(MI_SANS_RESOURCE)).use { it.readBytes() }
        val target = Path.of(System.getProperty("java.io.tmpdir"), "Melox for Windows", "fonts", "MiSansVF.ttf")
        if (!Files.isRegularFile(target) || Files.size(target) != bytes.size.toLong()) {
            Files.createDirectories(target.parent)
            val temporary = target.resolveSibling("MiSansVF-${ProcessHandle.current().pid()}.tmp")
            Files.write(temporary, bytes)
            runCatching {
                Files.move(temporary, target, StandardCopyOption.ATOMIC_MOVE, StandardCopyOption.REPLACE_EXISTING)
            }.getOrElse {
                Files.move(temporary, target, StandardCopyOption.REPLACE_EXISTING)
            }
        }
        target
    }.getOrNull()

    private fun artworkFor(track: Track?): ByteArray? {
        if (track == null) return null
        val key = track.id to track.modifiedMs
        if (artworkKey != key) {
            artworkKey = key
            artworkSent = false
            artworkBytes = ArtworkReader.read(track.path)?.takeIf { it.size <= 16 * 1024 * 1024 }
        }
        return artworkBytes
    }

    private fun startGeometryReader(child: Process) {
        reader = Thread({
            child.inputStream.bufferedReader(Charsets.UTF_8).useLines { lines ->
                lines.forEach { line ->
                    if (line.contains("\"type\":\"disabled\"")) {
                        onDisabled()
                        return@forEach
                    }
                    val values = GEOMETRY_FIELDS.associateWith { field ->
                        Regex("\\\"$field\\\"\\s*:\\s*(-?\\d+)").find(line)?.groupValues?.get(1)?.toIntOrNull()
                    }
                    if (line.contains("\"type\":\"geometry\"") && values.values.all { it != null } &&
                        values.getValue("w")!! > 0 && values.getValue("h")!! > 0
                    ) {
                        onGeometryChanged(
                            values.getValue("x")!!,
                            values.getValue("y")!!,
                            values.getValue("w")!!.coerceIn(300, 1_600),
                            values.getValue("h")!!.coerceIn(80, 900),
                        )
                    }
                }
            }
        }, "desktop-lyrics-geometry").apply {
            isDaemon = true
            start()
        }
    }

    private fun stopProcess() {
        stopPositionUpdates()
        val child = process ?: return
        process = null
        runCatching {
            child.outputStream.write("{\"type\":\"shutdown\"}\n".toByteArray(Charsets.UTF_8))
            child.outputStream.flush()
        }
        scope.launch {
            if (!child.waitFor(2, TimeUnit.SECONDS)) child.destroy()
            if (!child.waitFor(500, TimeUnit.MILLISECONDS)) child.destroyForcibly()
            child.inputStream.close()
            child.errorStream.close()
            child.outputStream.close()
        }
    }

    override fun close() {
        closed = true
        stopProcess()
        scope.launch {
            delay(100)
            scope.cancel()
            executor.shutdown()
        }
    }

    private companion object {
        val GEOMETRY_FIELDS = listOf("x", "y", "w", "h")
        const val MI_SANS_RESOURCE =
            "composeResources/com.melox.player.meloxwindows.generated.resources/font/MiSansVF.ttf"
    }
}

private fun DesktopLyricsFrame.toJson(artwork: ByteArray?): String {
    val desktop = settings.desktopLyrics
    return buildString {
        append("{\"type\":\"state\",\"settings\":")
        appendDesktopSettings(desktop)
        val current = track
        append(",\"track\":")
        if (current == null) {
            append("null")
        } else {
            append("{\"id\":").appendJsonString(current.id)
            append(",\"title\":")
            appendJsonString(current.title)
            append(",\"artist\":")
            appendJsonString(current.artist.orEmpty())
            append(",\"album\":")
            appendJsonString(current.album.orEmpty())
            append(",\"duration_ms\":").append(durationMs.coerceAtLeast(0L))
            append(",\"position_ms\":").append(currentPositionMs(this@toJson))
            append(",\"playback_rate\":").append(settings.playbackSpeed)
            append(",\"playing\":").append(playing)
            append(",\"thumbnail\":")
            artwork?.let { appendJsonString(Base64.getEncoder().encodeToString(it)) } ?: append("null")
            append(",\"lines\":[")
            val document = (lyrics as? LyricsUiState.Available)
                ?.takeIf { it.mediaId == null || it.mediaId == current.id }
                ?.document
            val lines = document?.lines.orEmpty().filterNot { it.isBackground || it.displayText.isBlank() }
            lines.forEachIndexed { index, line ->
                if (index > 0) append(',')
                append("{\"start_ms\":").append(line.startTimeMs)
                append(",\"end_ms\":").append(line.endTimeMs)
                append(",\"text\":").appendJsonString(line.displayText)
                append(",\"words\":[")
                val words = if (settings.lyricAnimationMode == LyricAnimationMode.NEVER) emptyList() else line.words
                words.forEachIndexed { wordIndex, word ->
                    if (wordIndex > 0) append(',')
                    append("{\"start_ms\":").append(word.startTimeMs)
                    append(",\"end_ms\":").append(word.endTimeMs)
                    append(",\"text\":").appendJsonString(word.text + if (word.hasTrailingSpace) " " else "")
                    append('}')
                }
                append("]")
                append(",\"translation\":")
                line.translationFor(settings.lyricsTranslationLanguage, Locale.getDefault().toLanguageTag())
                    ?.let(::appendJsonString) ?: append("null")
                append('}')
            }
            append("]}")
        }
        append("}\n")
    }
}

private fun currentPositionMs(frame: DesktopLyricsFrame): Long {
    val elapsed = if (frame.playing) {
        (System.nanoTime() / 1_000_000L - frame.positionTimestampMs).coerceAtLeast(0L)
    } else {
        0L
    }
    val position = (frame.positionMs + elapsed * frame.settings.playbackSpeed).toLong().coerceAtLeast(0L)
    return if (frame.durationMs > 0L) position.coerceAtMost(frame.durationMs) else position
}

private fun StringBuilder.appendDesktopSettings(settings: DesktopLyricsSettings) {
    append("{\"enabled\":").append(settings.enabled)
    append(",\"alignment\":").appendJsonString(settings.alignment.wireValue)
    append(",\"secondary_content\":").appendJsonString(settings.secondaryContent.wireValue)
    append(",\"main_font_size\":").append(settings.mainFontSizeSp)
    append(",\"secondary_font_size\":").append(settings.secondaryFontSizeSp)
    append(",\"text_weight\":").append(settings.textWeight)
    append(",\"hide_on_fullscreen\":").append(settings.hideOnFullscreen)
    append(",\"hide_on_pause\":").append(settings.hideOnPause)
    append(",\"hide_when_no_lyrics\":").append(settings.hideWhenNoLyrics)
    append(",\"lock_position\":").append(settings.lockPosition)
    append(",\"card_style\":").appendJsonString(settings.cardStyle.wireValue)
    append(",\"background_opacity\":").append(settings.backgroundOpacityPercent / 100f)
    append(",\"top_info\":").append(settings.topInfo)

    append(",\"x\":").append(settings.x)
    append(",\"y\":").append(settings.y)
    append(",\"w\":").append(settings.width)
    append(",\"h\":").append(settings.height)
    append('}')
}

private fun StringBuilder.appendJsonString(value: String) {
    append('"')
    value.forEach { character ->
        when (character) {
            '"' -> append("\\\"")
            '\\' -> append("\\\\")
            '\b' -> append("\\b")
            '\u000C' -> append("\\f")
            '\n' -> append("\\n")
            '\r' -> append("\\r")
            '\t' -> append("\\t")
            else -> if (character < ' ') append("\\u%04x".format(character.code)) else append(character)
        }
    }
    append('"')
}

internal fun findDesktopLyricsExecutable(): Path? {
    val candidates = buildList {
        System.getProperty("compose.application.resources.dir")?.let { add(Path.of(it, "desktop-lyrics.exe")) }
        Path.of(System.getProperty("java.home")).parent?.resolve("desktop-lyrics.exe")?.let(::add)
        add(Path.of(System.getProperty("user.dir"), "build/app-resources/windows/desktop-lyrics.exe"))
        add(Path.of(System.getProperty("user.dir"), "windows/build/app-resources/windows/desktop-lyrics.exe"))
    }
    return candidates.firstOrNull(Files::isRegularFile)
        ?: candidates.firstOrNull()
}
