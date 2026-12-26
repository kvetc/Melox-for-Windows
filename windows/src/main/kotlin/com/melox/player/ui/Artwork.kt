package com.melox.player.ui

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.produceState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.asComposeImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.unit.dp
import com.melox.player.library.ArtworkReader
import com.melox.player.model.Track
import java.io.Closeable
import java.util.concurrent.atomic.AtomicBoolean
import kotlin.math.ceil
import kotlin.math.roundToInt
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.jetbrains.skia.Bitmap
import org.jetbrains.skia.Codec
import org.jetbrains.skia.Data
import org.jetbrains.skia.ImageInfo
import org.jetbrains.skia.SamplingMode
import top.yukonga.miuix.kmp.basic.Icon
import top.yukonga.miuix.kmp.icon.MiuixIcons
import top.yukonga.miuix.kmp.icon.symbol.Music1
import top.yukonga.miuix.kmp.symbol.toImageVector
import top.yukonga.miuix.kmp.theme.MiuixTheme

enum class ArtworkResolution(internal val maxDimension: Int) {
    SMALL(256),
    LARGE(512),
    PLAYER(1024),
}

internal data class ArtworkSourceKey(val path: String, val modifiedMs: Long)
internal data class ArtworkKey(val source: ArtworkSourceKey, val resolution: ArtworkResolution)

internal class ArtworkLease internal constructor(
    private val entry: ArtworkEntry,
    private val onRelease: (ArtworkEntry) -> Unit,
) : Closeable {
    private val released = AtomicBoolean()
    val bitmap: ImageBitmap get() = entry.bitmap
    internal val nativeBitmap: Bitmap get() = entry.nativeBitmap

    override fun close() {
        if (released.compareAndSet(false, true)) onRelease(entry)
    }
}

internal class ArtworkEntry(val nativeBitmap: Bitmap) {
    val bitmap: ImageBitmap = nativeBitmap.asComposeImageBitmap()
    val byteCount = nativeBitmap.computeByteSize().toLong()
    var leases = 0
    var evicted = false

    fun close() {
        if (!nativeBitmap.isClosed) nativeBitmap.close()
    }
}

internal class ArtworkLruCache(private val maxBytes: Long) {
    private val entries = LinkedHashMap<ArtworkKey, ArtworkEntry>(64, 0.75f, true)
    private var cachedBytes = 0L

    @Synchronized
    fun acquire(key: ArtworkKey): ArtworkLease? {
        val entry = entries[key] ?: return null
        entry.leases++
        return ArtworkLease(entry, ::release)
    }

    @Synchronized
    fun put(key: ArtworkKey, nativeBitmap: Bitmap): ArtworkLease {
        val entry = ArtworkEntry(nativeBitmap)
        entry.leases = 1
        entries.remove(key)?.let(::evict)
        entries[key] = entry
        cachedBytes += entry.byteCount
        trimToSize(maxBytes)
        return ArtworkLease(entry, ::release)
    }

    @Synchronized
    fun clearUnused() {
        trimToSize(0L)
    }

    @Synchronized
    internal fun cachedByteCount() = cachedBytes

    private fun release(entry: ArtworkEntry) {
        synchronized(this) {
            check(entry.leases > 0)
            entry.leases--
            if (entry.leases == 0 && entry.evicted) entry.close()
            else if (entry.leases == 0) trimToSize(maxBytes)
        }
    }

    private fun trimToSize(limit: Long) {
        val iterator = entries.entries.iterator()
        while (cachedBytes > limit && iterator.hasNext()) {
            val entry = iterator.next()
            if (entry.value.leases == 0) {
                iterator.remove()
                evict(entry.value)
            }
        }
    }

    private fun evict(entry: ArtworkEntry) {
        cachedBytes -= entry.byteCount
        entry.evicted = true
        if (entry.leases == 0) entry.close()
    }
}

private object ArtworkCache {
    private const val MAX_BYTES = 48L * 1024L * 1024L
    private const val MAX_MISSING = 512
    private val cache = ArtworkLruCache(MAX_BYTES)
    private val missing = object : LinkedHashMap<ArtworkSourceKey, Boolean>(MAX_MISSING, 0.75f, true) {
        override fun removeEldestEntry(eldest: MutableMap.MutableEntry<ArtworkSourceKey, Boolean>) = size > MAX_MISSING
    }
    private val dispatcher = Dispatchers.IO.limitedParallelism(2)

    suspend fun get(track: Track, resolution: ArtworkResolution): ArtworkLease? = withContext(dispatcher) {
        val source = ArtworkSourceKey(track.id, track.modifiedMs)
        val key = ArtworkKey(source, resolution)
        cache.acquire(key)?.let { return@withContext it }
        if (synchronized(missing) { missing.containsKey(source) }) return@withContext null
        val bitmap = ArtworkReader.read(track.path)?.let { decodeArtwork(it, resolution.maxDimension) }
        if (bitmap == null) {
            synchronized(missing) { missing[source] = true }
            return@withContext null
        }
        cache.acquire(key)?.let {
            bitmap.close()
            return@withContext it
        }
        synchronized(missing) { missing.remove(source) }
        cache.put(key, bitmap)
    }

    fun clearUnused() = cache.clearUnused()
}

internal fun clearUnusedArtwork() = ArtworkCache.clearUnused()

internal suspend fun loadTrackArtwork(track: Track, resolution: ArtworkResolution): ArtworkLease? =
    ArtworkCache.get(track, resolution)

internal fun decodeArtwork(bytes: ByteArray, maxDimension: Int): Bitmap? = runCatching {
    require(maxDimension > 0)
    Data.makeFromBytes(bytes).use { data ->
        Codec.makeFromData(data).use { codec ->
            val sourceWidth = codec.width
            val sourceHeight = codec.height
            require(sourceWidth > 0 && sourceHeight > 0)
            val scale = minOf(maxDimension.toFloat() / sourceWidth, maxDimension.toFloat() / sourceHeight, 1f)
            val targetWidth = (sourceWidth * scale).roundToInt().coerceIn(1, maxDimension)
            val targetHeight = (sourceHeight * scale).roundToInt().coerceIn(1, maxDimension)
            var sampleSize = 1
            while (sourceWidth / (sampleSize * 2) >= targetWidth && sourceHeight / (sampleSize * 2) >= targetHeight) {
                sampleSize *= 2
            }
            val sampledWidth = ceil(sourceWidth.toDouble() / sampleSize).toInt().coerceAtLeast(1)
            val sampledHeight = ceil(sourceHeight.toDouble() / sampleSize).toInt().coerceAtLeast(1)
            val decoded = try {
                decodeBitmap(codec, sampledWidth, sampledHeight)
            } catch (error: IllegalArgumentException) {
                if (sampledWidth == sourceWidth && sampledHeight == sourceHeight) throw error
                decodeBitmap(codec, sourceWidth, sourceHeight)
            }
            if (decoded.width == targetWidth && decoded.height == targetHeight) {
                decoded
            } else {
                decoded.use { scaleBitmap(it, targetWidth, targetHeight) }
            }
        }
    }
}.getOrNull()

private fun decodeBitmap(codec: Codec, width: Int, height: Int): Bitmap {
    val bitmap = Bitmap()
    try {
        check(bitmap.allocPixels(ImageInfo.makeN32Premul(width, height)))
        codec.readPixels(bitmap)
        bitmap.setImmutable()
        return bitmap
    } catch (error: Throwable) {
        bitmap.close()
        throw error
    }
}

private fun scaleBitmap(source: Bitmap, width: Int, height: Int): Bitmap {
    val target = Bitmap()
    try {
        check(target.allocPixels(ImageInfo.makeN32Premul(width, height)))
        requireNotNull(source.peekPixels()).use { sourcePixels ->
            requireNotNull(target.peekPixels()).use { targetPixels ->
                check(sourcePixels.scalePixels(targetPixels, SamplingMode.CATMULL_ROM))
            }
        }
        target.setImmutable()
        return target
    } catch (error: Throwable) {
        target.close()
        throw error
    }
}

@Composable
fun TrackArtwork(
    track: Track?,
    modifier: Modifier = Modifier,
    shape: Shape = androidx.compose.foundation.shape.RoundedCornerShape(18.dp),
    resolution: ArtworkResolution = ArtworkResolution.SMALL,
) {
    val artwork = produceState<ArtworkLease?>(initialValue = null, track?.id, track?.modifiedMs, resolution) {
        val lease = track?.let { ArtworkCache.get(it, resolution) }
        value = lease
        awaitDispose {
            lease?.close()
            value = null
        }
    }
    Box(
        modifier = modifier
            .clip(shape)
            .background(MiuixTheme.colorScheme.surfaceVariant),
        contentAlignment = Alignment.Center,
    ) {
        val image = artwork.value?.bitmap
        if (track != null && image != null) {
            Image(
                bitmap = image,
                contentDescription = track.title,
                modifier = Modifier.matchParentSize(),
                contentScale = ContentScale.Crop,
            )
        } else {
            Icon(
                imageVector = MiuixIcons.Symbol.Music1.toImageVector(),
                contentDescription = null,
                modifier = Modifier.size(32.dp),
                tint = MiuixTheme.colorScheme.onSurfaceVariantSummary,
            )
        }
    }
}
