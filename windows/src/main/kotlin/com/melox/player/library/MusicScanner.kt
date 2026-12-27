package com.melox.player.library

import com.melox.player.model.Track
import java.nio.file.Files
import java.nio.file.Path
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.jaudiotagger.audio.AudioFileIO
import org.jaudiotagger.tag.FieldKey
import org.jaudiotagger.tag.Tag

class MusicScanner {
    suspend fun scan(root: Path, skipShortAudio: Boolean = false): List<Track> = withContext(Dispatchers.IO) {
        if (!Files.isDirectory(root)) return@withContext emptyList()
        val files = Files.walk(root).use { paths ->
            paths.filter { Files.isRegularFile(it) && it.isSupportedAudio() }.toList()
        }
        files.map { path -> readTrack(path) }
            .filterNot { skipShortAudio && it.durationMs in 1 until 60_000L }
            .sortedWith(compareBy({ it.artist.orEmpty().lowercase() }, { it.album.orEmpty().lowercase() }, { it.title.lowercase() }))
    }

    suspend fun read(path: Path): Track? = withContext(Dispatchers.IO) {
        path.takeIf { Files.isRegularFile(it) && it.isSupportedAudio() }?.let(::readTrack)
    }

    private fun readTrack(path: Path): Track {
        val fallback = Track.fallback(path).copy(
            modifiedMs = runCatching { Files.getLastModifiedTime(path).toMillis() }.getOrDefault(0L),
            createdMs = runCatching { Files.getAttribute(path, "basic:creationTime") as java.nio.file.attribute.FileTime }.getOrNull()?.toMillis() ?: 0L,
            fileSizeBytes = runCatching { Files.size(path) }.getOrDefault(0L),
        )
        return runCatching {
            val audio = AudioFileIO.read(path.toFile())
            val tag = audio.tag
            val title = tag?.getFirst(FieldKey.TITLE)?.cleanMetadata().orEmpty()
            Track(
                path = path,
                title = title.ifEmpty { fallback.title },
                artist = tag?.getFirst(FieldKey.ARTIST)?.cleanMetadata(),
                album = tag?.getFirst(FieldKey.ALBUM)?.cleanMetadata(),
                durationMs = audio.audioHeader.trackLength.toLong() * 1_000L,
                modifiedMs = fallback.modifiedMs,
                createdMs = fallback.createdMs,
                albumArtist = tag?.getFirst(FieldKey.ALBUM_ARTIST)?.cleanMetadata(),
                fileSizeBytes = fallback.fileSizeBytes,
                bitrateBitsPerSecond = audio.audioHeader.bitRateAsNumber.takeIf { it > 0L && it <= Int.MAX_VALUE / 1_000 }?.toInt()?.times(1_000),
                sampleRateHz = audio.audioHeader.sampleRateAsNumber.takeIf { it > 0 },
                bitDepth = audio.audioHeader.bitsPerSample.takeIf { it > 0 },
                year = tag?.getFirst(FieldKey.YEAR)?.take(4)?.toIntOrNull(),
                trackNumber = tag?.getFirst(FieldKey.TRACK).metadataNumber(),
                discNumber = tag?.getFirst(FieldKey.DISC_NO).metadataNumber(),
                replayGainDb = tag.replayGainDb(),
            )
        }.getOrDefault(fallback)
    }

    companion object {
        private val extensions = setOf("mp3", "flac", "wav", "wave", "ogg", "oga", "opus", "m4a", "aac", "wma", "aif", "aiff", "ape")

        fun Path.isSupportedAudio(): Boolean =
            extensionOrNull()?.lowercase() in extensions

        private fun Path.extensionOrNull(): String? = fileName.toString().substringAfterLast('.', "").ifEmpty { null }

        private fun String.cleanMetadata(): String? = trim().ifEmpty { null }

        private fun Tag?.replayGainDb(): Double? = this?.let { tag ->
            sequenceOf("REPLAYGAIN_TRACK_GAIN", "REPLAYGAIN_ALBUM_GAIN").mapNotNull { key ->
                runCatching { tag.getFirst(key) }.getOrNull()
                    ?.trim()
                    ?.replace(Regex("\\s*dB$", RegexOption.IGNORE_CASE), "")
                    ?.toDoubleOrNull()
                    ?.takeIf { it.isFinite() }
            }.firstOrNull()
        }

        private fun String?.metadataNumber(): Int? = this
            ?.trim()
            ?.takeWhile { it.isDigit() }
            ?.toIntOrNull()
            ?.takeIf { it > 0 }
    }
}

object ArtworkReader {
    fun read(path: Path): ByteArray? = runCatching {
        AudioFileIO.read(path.toFile()).tag?.firstArtwork?.binaryData
    }.getOrNull()
}
