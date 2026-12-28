package com.melox.player.playback

import com.sun.jna.NativeLibrary
import java.io.File
import java.nio.ByteBuffer
import java.nio.file.Files
import java.nio.file.Path
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicBoolean
import kotlin.coroutines.coroutineContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import org.jaudiotagger.audio.AudioFileIO
import uk.co.caprica.vlcj.factory.MediaPlayerFactory
import uk.co.caprica.vlcj.player.base.MediaPlayer
import uk.co.caprica.vlcj.player.base.MediaPlayerEventAdapter

class VlcBeatNetAudioDecoder : BeatNetAudioDecoder, AutoCloseable {
    private val factory: MediaPlayerFactory
    private val player: MediaPlayer

    init {
        val vlcHome = locateVlc().toAbsolutePath().toString()
        val libraryPath = System.getProperty("jna.library.path").orEmpty()
        System.setProperty("jna.library.path", listOf(vlcHome, libraryPath).filter(String::isNotBlank).joinToString(File.pathSeparator))
        NativeLibrary.addSearchPath("libvlc", vlcHome)
        factory = MediaPlayerFactory("--no-video", "--quiet")
        player = factory.mediaPlayers().newMediaPlayer()
    }

    override suspend fun decode(source: Path, startMs: Long, durationMs: Long): FloatArray = withContext(Dispatchers.IO) {
        val format = sourceFormat(source)
        val output = Files.createTempFile("melox-beatnet-", ".pcm")
        val finished = CountDownLatch(1)
        val failed = AtomicBoolean(false)
        val listener = object : MediaPlayerEventAdapter() {
            override fun finished(mediaPlayer: MediaPlayer) {
                finished.countDown()
            }

            override fun error(mediaPlayer: MediaPlayer) {
                failed.set(true)
                finished.countDown()
            }
        }
        player.events().addMediaPlayerEventListener(listener)
        try {
            val target = output.toAbsolutePath().normalize().toString().replace('\\', '/')
            val startSeconds = startMs.coerceAtLeast(0L) / 1_000.0
            val stopSeconds = (startMs.coerceAtLeast(0L) + durationMs) / 1_000.0
            val options = arrayOf(
                ":start-time=$startSeconds",
                ":stop-time=$stopSeconds",
                ":no-sout-video",
                ":sout=#transcode{acodec=s16l,samplerate=${format.sampleRate},channels=${format.channels}}:" +
                    "std{access=file,mux=raw,dst='$target'}",
            )
            if (!player.media().play(source.toAbsolutePath().normalize().toString(), *options)) {
                error("VLC could not open the BeatNet analysis window")
            }
            val deadline = System.nanoTime() + TimeUnit.SECONDS.toNanos(45)
            while (!finished.await(100, TimeUnit.MILLISECONDS)) {
                coroutineContext.ensureActive()
                if (System.nanoTime() >= deadline) error("VLC BeatNet analysis timed out")
            }
            check(!failed.get()) { "VLC could not decode the BeatNet analysis window" }
            val bytes = withContext(Dispatchers.IO) {
                while (Files.exists(output) && !Files.isReadable(output)) Thread.onSpinWait()
                Files.readAllBytes(output)
            }
            check(bytes.size >= format.channels * 2) { "VLC returned an empty BeatNet analysis window" }
            val pcm = BeatNetPcmBuffer(durationMs)
            pcm.append(
                buffer = ByteBuffer.wrap(bytes),
                offset = 0,
                size = bytes.size,
                presentationTimeUs = 0L,
                channels = format.channels,
                encoding = ANALYSIS_PCM_16BIT,
                sampleRate = format.sampleRate,
                requestedStartUs = 0L,
                requestedEndUs = durationMs * 1_000L,
            )
            pcm.finish()
            check(pcm.sampleCount > 0) { "VLC returned no samples for BeatNet analysis" }
            pcm.samples
        } finally {
            player.events().removeMediaPlayerEventListener(listener)
            runCatching { player.controls().stop() }
            runCatching { player.media().reset() }
            runCatching { Files.deleteIfExists(output) }
        }
    }

    override fun close() {
        runCatching { player.controls().stop() }
        runCatching { player.release() }
        runCatching { factory.release() }
    }

    private data class SourceFormat(val sampleRate: Int, val channels: Int)

    private fun sourceFormat(source: Path): SourceFormat = runCatching {
        val header = AudioFileIO.read(source.toFile()).audioHeader
        val channelsText = header.channels.orEmpty()
        val channels = Regex("\\d+").find(channelsText)?.value?.toIntOrNull()
            ?: if (channelsText.contains("mono", ignoreCase = true)) 1 else 2
        SourceFormat(
            sampleRate = header.sampleRateAsNumber.takeIf { it > 0 } ?: 44_100,
            channels = channels.coerceIn(1, 8),
        )
    }.getOrDefault(SourceFormat(44_100, 2))
}

private fun locateVlc(): Path {
    val candidates = buildList<Path> {
        System.getProperty("melox.vlc.home")?.let { add(Path.of(it)) }
        System.getenv("MELOX_VLC_HOME")?.let { add(Path.of(it)) }
        System.getProperty("compose.application.resources.dir")?.let { add(Path.of(it, "vlc")) }
        runCatching {
            val location = Path.of(VlcBeatNetAudioDecoder::class.java.protectionDomain.codeSource.location.toURI())
            val container = if (Files.isDirectory(location)) location else location.parent
            container?.resolve("vlc")?.let(::add)
            container?.parent?.resolve("vlc")?.let(::add)
        }
        add(Path.of("build/compose/binaries/main/app/vlc"))
        add(Path.of("build/vendor/vlc-3.0.21"))
        add(Path.of("D:/Tools/vlc-3.0.21"))
    }
    return candidates.firstOrNull { Files.isRegularFile(it.resolve("libvlc.dll")) }
        ?: error("未找到随应用安装的 VLC 播放引擎")
}
