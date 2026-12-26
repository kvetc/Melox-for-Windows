package com.melox.player.data.repository

import com.melox.player.data.lyrics.LyricsParser
import com.melox.player.model.LyricsDocument
import com.melox.player.model.LyricsFormat
import com.melox.player.model.LyricsFormatPriority
import com.melox.player.model.LyricsSource
import com.melox.player.model.LyricsSourcePriority
import com.melox.player.model.Track
import java.io.ByteArrayOutputStream
import java.io.IOException
import java.io.InputStream
import java.nio.ByteBuffer
import java.nio.charset.CharacterCodingException
import java.nio.charset.CodingErrorAction
import java.nio.charset.StandardCharsets
import java.nio.file.Files
import java.nio.file.Path
import java.util.Locale
import java.util.concurrent.ConcurrentHashMap
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.jaudiotagger.audio.AudioFileIO
import org.jaudiotagger.tag.FieldKey

data class LyricsRequest(
    val mediaId: String,
    val contentUri: String,
    val fileName: String?,
    val folderPath: String?,
    val durationMs: Long,
    val refreshRevision: Long = 0L,
    val sourcePriority: LyricsSourcePriority = LyricsSourcePriority.EMBEDDED,
    val formatPriority: LyricsFormatPriority = LyricsFormatPriority.LRC,
) {
    companion object {
        fun from(track: Track, settingsSource: LyricsSourcePriority, settingsFormat: LyricsFormatPriority): LyricsRequest =
            LyricsRequest(
                mediaId = track.id,
                contentUri = track.path.toAbsolutePath().normalize().toString(),
                fileName = track.path.fileName?.toString(),
                folderPath = track.path.parent?.toAbsolutePath()?.normalize()?.toString(),
                durationMs = track.durationMs,
                sourcePriority = settingsSource,
                formatPriority = settingsFormat,
            )
    }
}

class LyricsRepository {
    private val inFlight = ConcurrentHashMap<LyricsRequest, CompletableDeferred<LyricsDocument?>>()

    suspend fun loadForPlayback(request: LyricsRequest, refresh: Boolean = false): LyricsDocument? =
        withContext(Dispatchers.IO) {
            if (refresh) readDocument(request) else load(request)
        }

    suspend fun load(request: LyricsRequest): LyricsDocument? {
        val result = CompletableDeferred<LyricsDocument?>()
        inFlight.putIfAbsent(request, result)?.let { return it.await() }
        try {
            return readDocument(request).also { result.complete(it) }
        } catch (failure: Throwable) {
            result.completeExceptionally(failure)
            throw failure
        } finally {
            inFlight.remove(request, result)
        }
    }

    private fun readDocument(request: LyricsRequest): LyricsDocument? {
        var readFailure: Exception? = null
        lyricsSourceOrder(request.sourcePriority).forEach { source ->
            try {
                val document = when (source) {
                    LyricsSource.EMBEDDED -> readEmbedded(request)
                    LyricsSource.SIDECAR -> readSidecar(request)
                }
                if (document != null) {
                    val namedCantonese = request.fileName?.let {
                        it.contains("粤语") || it.contains("粵語") || it.contains("Cantonese", ignoreCase = true)
                    } == true
                    return if (namedCantonese && document.language == null) document.copy(language = "yue") else document
                }
            } catch (cancellation: CancellationException) {
                throw cancellation
            } catch (exception: Exception) {
                readFailure = exception
            }
        }
        readFailure?.let { throw LyricsReadException(it) }
        return null
    }

    private fun readEmbedded(request: LyricsRequest): LyricsDocument? {
        val tag = AudioFileIO.read(Path.of(request.contentUri).toFile()).tag ?: return null
        val properties = buildMap<String, Array<String>> {
            for (key in LYRICS_KEYS) {
                val values: Array<String> = if (key == "LYRICS") {
                    runCatching { tag.getAll(FieldKey.LYRICS).map { it.toString() }.toTypedArray() }.getOrNull()
                        ?: emptyArray()
                } else {
                    runCatching { tag.getFirst(key) }.getOrNull()?.let { arrayOf(it.toString()) } ?: emptyArray()
                }
                if (values.isNotEmpty()) put(key, values)
            }
        }
        return parseEmbeddedLyrics(
            candidates = embeddedLyricsCandidates(properties),
            durationMs = request.durationMs,
            translations = embeddedLyricsCandidates(properties, translation = true),
            formatPriority = request.formatPriority,
        )
    }

    private fun readSidecar(request: LyricsRequest): LyricsDocument? {
        val folder = request.folderPath?.let(Path::of) ?: return null
        val candidates = exactLyricsSidecarCandidates(request.fileName, request.formatPriority)
        return readFirstSidecar(candidates, request.durationMs, request.formatPriority) { name ->
            val file = folder.resolve(name).normalize()
            if (file.parent == folder && Files.isRegularFile(file)) readBounded(file) else null
        }
    }

    private fun readBounded(path: Path): String? = Files.newInputStream(path).use(::readBounded)

    private fun readBounded(input: InputStream): String? {
        val output = ByteArrayOutputStream()
        val buffer = ByteArray(DEFAULT_BUFFER_SIZE)
        var total = 0
        while (true) {
            val read = input.read(buffer)
            if (read < 0) break
            total += read
            if (total > MAX_SIDECAR_BYTES) return null
            output.write(buffer, 0, read)
        }
        return decodeText(output.toByteArray()).takeIf(String::isNotBlank)
    }

    private fun decodeText(bytes: ByteArray): String {
        if (bytes.startsWith(byteArrayOf(0xEF.toByte(), 0xBB.toByte(), 0xBF.toByte()))) {
            return String(bytes, 3, bytes.size - 3, StandardCharsets.UTF_8)
        }
        if (bytes.startsWith(byteArrayOf(0xFF.toByte(), 0xFE.toByte()))) {
            return String(bytes, 2, bytes.size - 2, StandardCharsets.UTF_16LE)
        }
        if (bytes.startsWith(byteArrayOf(0xFE.toByte(), 0xFF.toByte()))) {
            return String(bytes, 2, bytes.size - 2, StandardCharsets.UTF_16BE)
        }
        return try {
            StandardCharsets.UTF_8.newDecoder()
                .onMalformedInput(CodingErrorAction.REPORT)
                .onUnmappableCharacter(CodingErrorAction.REPORT)
                .decode(ByteBuffer.wrap(bytes))
                .toString()
        } catch (_: CharacterCodingException) {
            String(bytes, charset("GB18030"))
        }
    }

    private fun ByteArray.startsWith(prefix: ByteArray): Boolean =
        size >= prefix.size && prefix.indices.all { this[it] == prefix[it] }

    private companion object {
        private const val MAX_SIDECAR_BYTES = 2L * 1024L * 1024L
    }
}

internal class LyricsReadException(cause: Exception) : IOException("Unable to read lyrics", cause)

private const val MAX_EMBEDDED_CHARS = 2 * 1024 * 1024
private val LYRICS_KEYS = setOf(
    "LYRICS", "SYNCEDLYRICS", "UNSYNCEDLYRICS", "USLT", "SYLT", "LYRIC",
    "LYRICSENG", "ITXT", "ITEXT", "LYRICIST", "TTML", "©LYR",
)

private fun String.normalizedLyricsKey(): String = uppercase(Locale.ROOT)
    .substringAfterLast(':')
    .replace(" ", "")
    .replace("_", "")

internal fun embeddedLyricsCandidates(
    properties: Map<String, Array<String>>,
    translation: Boolean = false,
): List<String> =
    properties.entries.asSequence()
        .filter { (key, _) ->
            val normalized = key.normalizedLyricsKey()
            (normalized in LYRICS_KEYS || normalized.contains("LYRIC")) &&
                normalized.contains("TRANSLAT") == translation
        }
        .sortedWith(compareBy<Map.Entry<String, Array<String>>> { (key, _) ->
            val normalized = key.normalizedLyricsKey()
            when {
                normalized.contains("TTML") -> 0
                normalized in LYRICS_KEYS -> 1
                else -> 2
            }
        }.thenBy { (key, _) -> key.normalizedLyricsKey() })
        .flatMap { (_, values) -> values.asSequence() }
        .map(String::trim)
        .filter(String::isNotBlank)
        .filterNot { it.contains('\uFFFD') }
        .map { it.take(MAX_EMBEDDED_CHARS) }
        .distinct()
        .toList()

internal fun parseEmbeddedLyrics(
    candidates: List<String>,
    durationMs: Long,
    translations: List<String> = emptyList(),
    formatPriority: LyricsFormatPriority = LyricsFormatPriority.LRC,
): LyricsDocument? =
    preferredLyricsDocument(formatPriority, candidates.asSequence().mapNotNull { text ->
        LyricsParser.parse(text, LyricsSource.EMBEDDED, durationMs = durationMs)
    })?.withLrcTranslation(translations.asSequence(), durationMs)

private fun preferredLyricsDocument(
    priority: LyricsFormatPriority,
    documents: Sequence<LyricsDocument>,
): LyricsDocument? {
    var fallback: LyricsDocument? = null
    for (document in documents) {
        if (document.format == priority.format) return document
        if (fallback == null) fallback = document
    }
    return fallback
}

internal fun exactLyricsSidecarCandidates(
    audioFileName: String?,
    formatPriority: LyricsFormatPriority = LyricsFormatPriority.LRC,
): List<Pair<String, LyricsFormat>> {
    val fileName = audioFileName ?: return emptyList()
    if (fileName.any { it == '/' || it == '\\' }) return emptyList()
    val stem = fileName.substringBeforeLast('.', fileName).takeIf(String::isNotBlank) ?: return emptyList()
    return when (formatPriority) {
        LyricsFormatPriority.LRC -> listOf("$stem.lrc" to LyricsFormat.LRC, "$stem.ttml" to LyricsFormat.TTML)
        LyricsFormatPriority.TTML -> listOf("$stem.ttml" to LyricsFormat.TTML, "$stem.lrc" to LyricsFormat.LRC)
    }
}

internal fun lyricsSourceOrder(priority: LyricsSourcePriority): List<LyricsSource> = when (priority) {
    LyricsSourcePriority.EMBEDDED -> listOf(LyricsSource.EMBEDDED, LyricsSource.SIDECAR)
    LyricsSourcePriority.SIDECAR -> listOf(LyricsSource.SIDECAR, LyricsSource.EMBEDDED)
}

private fun translationSidecarCandidates(fileName: String): List<String> {
    val stem = fileName.substringBeforeLast('.')
    return listOf("${stem}_trans.lrc", "$stem.trans.lrc", "$stem.zh.lrc")
}

internal fun readFirstSidecar(
    candidates: List<Pair<String, LyricsFormat>>,
    durationMs: Long,
    formatPriority: LyricsFormatPriority = if (candidates.firstOrNull()?.second == LyricsFormat.TTML)
        LyricsFormatPriority.TTML else LyricsFormatPriority.LRC,
    read: (String) -> String?,
): LyricsDocument? {
    var readFailure: Exception? = null
    var selectedName: String? = null
    val document = preferredLyricsDocument(formatPriority, candidates.asSequence().mapNotNull { (name, _) ->
        try {
            read(name)?.let { text ->
                LyricsParser.parse(text, LyricsSource.SIDECAR, durationMs = durationMs)
                    ?.also { if (selectedName == null || it.format == formatPriority.format) selectedName = name }
            }
        } catch (cancellation: CancellationException) {
            throw cancellation
        } catch (exception: Exception) {
            readFailure = exception
            null
        }
    })
    if (document == null) {
        readFailure?.let { throw it }
        return null
    }
    val translations = if (document.format == LyricsFormat.LRC) {
        translationSidecarCandidates(requireNotNull(selectedName)).asSequence().mapNotNull { translationName ->
            try {
                read(translationName)
            } catch (cancellation: CancellationException) {
                throw cancellation
            } catch (_: Exception) {
                null
            }
        }
    } else emptySequence()
    return document.withLrcTranslation(translations, durationMs)
}

private fun LyricsDocument.withLrcTranslation(texts: Sequence<String>, durationMs: Long): LyricsDocument {
    if (format != LyricsFormat.LRC || lines.none { it.displayText.isNotBlank() && it.translation.isNullOrBlank() }) {
        return this
    }
    for (text in texts) {
        val translation = LyricsParser.parse(text, source, LyricsFormat.LRC, durationMs)
            ?.takeIf { it.format == LyricsFormat.LRC } ?: continue
        val byTime = translation.lines.associate { it.startTimeMs to it.displayText.trim() }
        val translatedLines = lines.map { line ->
            val value = byTime[line.startTimeMs]?.takeIf { it.isNotBlank() && it != line.displayText.trim() }
            if (line.displayText.isNotBlank() && line.translation.isNullOrBlank() && value != null) {
                line.copy(translation = value)
            } else {
                line
            }
        }
        if (translatedLines != lines) return copy(lines = translatedLines)
    }
    return this
}
