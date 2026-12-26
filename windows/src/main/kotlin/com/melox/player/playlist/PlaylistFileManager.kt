package com.melox.player.playlist

import com.melox.player.model.Track
import java.net.URI
import java.nio.ByteBuffer
import java.nio.charset.CharacterCodingException
import java.nio.charset.StandardCharsets
import java.nio.file.Files
import java.nio.file.Path
import kotlin.io.path.nameWithoutExtension

private const val MAX_PLAYLIST_BYTES = 16 * 1024 * 1024

enum class PlaylistFileFormat(val extension: String) {
    M3U8("m3u8"),
    M3U("m3u"),
    TXT("txt"),
    TXT_DETAILS("songs.txt"),
}

data class ImportedPlaylist(
    val name: String,
    val tracks: List<Track>,
    val referenceCount: Int,
)

object PlaylistFileManager {
    fun read(path: Path, library: List<Track>): ImportedPlaylist {
        val fileName = path.fileName.toString()
        require(!fileName.endsWith(".songs.txt", ignoreCase = true)) { "歌曲信息文件不包含歌单路径" }
        val format = PlaylistFileFormat.entries.firstOrNull {
            fileName.substringAfterLast('.', "").equals(it.extension, ignoreCase = true)
        } ?: throw IllegalArgumentException("不支持的歌单格式")
        require(Files.size(path) <= MAX_PLAYLIST_BYTES) { "歌单文件过大" }
        val bytes = Files.readAllBytes(path)
        val text = decodePlaylistText(bytes, format)
        require('\u0000' !in text) { "歌单文本无效" }

        val byPath = library.groupBy { normalizePath(it.id) }
        val byName = library.groupBy { it.path.fileName.toString().lowercase() }
        val matched = linkedMapOf<String, Track>()
        var referenceCount = 0
        text.removePrefix("\uFEFF").lineSequence().forEach { line ->
            val reference = line.trim()
            require(!reference.startsWith("#EXT-X-", ignoreCase = true)) { "不支持流媒体歌单" }
            if (reference.isEmpty() || reference.startsWith('#')) return@forEach
            require(++referenceCount <= 100_000 && line.length <= 32_768) { "歌单条目过多或过长" }
            resolveTrack(reference, path.parent, byPath, byName)?.let { track ->
                matched.putIfAbsent(track.id, track)
            }
        }
        return ImportedPlaylist(
            name = path.nameWithoutExtension.trim().take(100),
            tracks = matched.values.toList(),
            referenceCount = referenceCount,
        )
    }

    fun write(path: Path, format: PlaylistFileFormat, tracks: List<Track>) {
        Files.createDirectories(path.toAbsolutePath().normalize().parent)
        Files.newBufferedWriter(path, StandardCharsets.UTF_8).use { writer ->
            if (format == PlaylistFileFormat.TXT_DETAILS) {
                tracks.forEachIndexed { index, track ->
                    if (index > 0) writer.newLine()
                    writer.write(
                        listOfNotNull(track.title, track.artist, track.album)
                            .map { it.replace('\r', ' ').replace('\n', ' ').trim() }
                            .filter(String::isNotEmpty)
                            .joinToString(" - "),
                    )
                }
                return@use
            }
            if (format != PlaylistFileFormat.TXT) writer.appendLine("#EXTM3U")
            tracks.forEach { track ->
                if (format != PlaylistFileFormat.TXT) {
                    val duration = if (track.durationMs > 0) track.durationMs / 1_000 else -1
                    val label = listOfNotNull(track.artist, track.title)
                        .joinToString(" - ")
                        .replace('\r', ' ')
                        .replace('\n', ' ')
                    writer.appendLine("#EXTINF:$duration,$label")
                }
                writer.appendLine(track.id)
            }
        }
    }

    private fun decodePlaylistText(bytes: ByteArray, format: PlaylistFileFormat): String {
        if (format == PlaylistFileFormat.TXT && bytes.size >= 2) {
            val bom = ByteBuffer.wrap(bytes).short.toInt() and 0xffff
            if (bom == 0xfeff || bom == 0xfffe) return String(bytes, Charsets.UTF_16)
        }
        return try {
            StandardCharsets.UTF_8.newDecoder().decode(ByteBuffer.wrap(bytes)).toString()
        } catch (failure: CharacterCodingException) {
            if (format == PlaylistFileFormat.M3U8) throw failure
            String(bytes, charset("GB18030"))
        }
    }

    private fun resolveTrack(
        reference: String,
        directory: Path?,
        byPath: Map<String, List<Track>>,
        byName: Map<String, List<Track>>,
    ): Track? {
        if (reference.contains("://") && !reference.startsWith("file:", ignoreCase = true)) return null
        val rawPath = if (reference.startsWith("file:", ignoreCase = true)) {
            runCatching { Path.of(URI(reference)) }.getOrNull() ?: return null
        } else {
            Path.of(reference)
        }
        val candidate = if (rawPath.isAbsolute) rawPath else directory?.resolve(rawPath) ?: rawPath
        val normalized = normalizePath(candidate.toString())
        byPath[normalized]?.singleOrNull()?.let { return it }
        val fileName = candidate.fileName?.toString()?.lowercase() ?: return null
        return byName[fileName]?.singleOrNull()
    }

    private fun normalizePath(path: String): String = runCatching {
        Path.of(path).toAbsolutePath().normalize().toString().lowercase()
    }.getOrDefault(path.replace('\\', '/').lowercase())
}
