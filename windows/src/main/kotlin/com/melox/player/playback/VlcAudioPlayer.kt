package com.melox.player.playback

import com.sun.jna.NativeLibrary
import java.io.File
import java.nio.file.Files
import java.nio.file.Path
import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit
import kotlin.math.abs
import kotlin.math.roundToInt
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import uk.co.caprica.vlcj.factory.MediaPlayerFactory
import uk.co.caprica.vlcj.player.base.MediaPlayer
import uk.co.caprica.vlcj.player.base.MediaPlayerEventAdapter
import uk.co.caprica.vlcj.player.base.Equalizer

internal const val VLC_FLAT_EQUALIZER_PREAMP_DB = 12f

class VlcAudioPlayer : AudioPlayer {
    private val mutableState = MutableStateFlow(PlaybackSnapshot())
    override val state: StateFlow<PlaybackSnapshot> = mutableState.asStateFlow()

    private val factory: MediaPlayerFactory
    private var player: MediaPlayer
    private var smartStandby: MediaPlayer? = null
    private var helper: VlcPlayerProcess? = null
    private var helperCurrent = false
    private var nativeEventsEnabled = true
    private var helperEventsEnabled = false
    private var transitionTargetHelper: Boolean? = null
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val volumeExecutor = Executors.newSingleThreadExecutor { runnable ->
        Thread(runnable, "melox-native-volume").apply { isDaemon = true }
    }
    private val seekExecutor = Executors.newSingleThreadExecutor { runnable ->
        Thread(runnable, "melox-native-seek").apply { isDaemon = true }
    }
    private val volumeLock = Any()
    private data class NativeVolumeRequest(val target: MediaPlayer, val volume: Int)
    private var pendingNativeVolume: NativeVolumeRequest? = null
    private var nativeVolumeDrainRunning = false
    private var volumeFadeJob: Job? = null
    private var transitionJob: Job? = null
    private var smartTransitionSequence = 0L
    private var activeSmartTransition = false
    private var activeSmartHandedOff = false
    private var activeSmartOutgoingGain = 1f
    private var smartPreparationJob: Job? = null
    private var preparedSmartPath: Path? = null
    private var preparedSmartDeck: MediaPlayer? = null
    private var preparedSmartStartMs = 0L
    private val transitionEqualizers = mutableMapOf<MediaPlayer, Equalizer>()
    @Volatile private var pendingSeekMs: Long? = null
    @Volatile private var mediaGeneration = 0L
    private var mediaVolume = 80
    private var playbackSpeed = 1f
    private var gainMultiplier = 1f
    private var fadeMultiplier = 1f
    private var pauseFadeEnabled = false
    private var pausePending = false
    private var startingWhilePlaying = false
    private var nativePreparing = false
    private var closed = false

    init {
        val vlcHome = locateVlc().toAbsolutePath().toString()
        val libraryPath = System.getProperty("jna.library.path").orEmpty()
        System.setProperty("jna.library.path", listOf(vlcHome, libraryPath).filter(String::isNotBlank).joinToString(File.pathSeparator))
        NativeLibrary.addSearchPath("libvlc", vlcHome)
        factory = MediaPlayerFactory(
            "--no-video",
            "--quiet",
        )
        player = newMediaPlayer()
    }

    private fun newMediaPlayer(): MediaPlayer {
        val created = factory.mediaPlayers().newMediaPlayer()
        created.audio().setEqualizer(
            Equalizer(10).apply { setPreamp(VLC_FLAT_EQUALIZER_PREAMP_DB) },
        )
        transitionEqualizers[created] = created.audio().equalizer()
        created.events().addMediaPlayerEventListener(object : MediaPlayerEventAdapter() {
            override fun playing(mediaPlayer: MediaPlayer) {
                if (created !== player || closed || !nativeEventsEnabled) return
                startingWhilePlaying = false
                nativePreparing = false
                if (transitionTargetHelper == false) applyVolume(created, 0f) else applyVolume(created, fadeMultiplier)
                pendingSeekMs?.let { position ->
                    mutableState.value = mutableState.value.copy(positionMs = position)
                    queueNativeSeek(position)
                }
                mutableState.value = mutableState.value.copy(status = PlaybackStatus.PLAYING, error = null)
            }

            override fun paused(mediaPlayer: MediaPlayer) {
                if (created !== player || closed || !nativeEventsEnabled || startingWhilePlaying) return
                mutableState.value = mutableState.value.copy(status = PlaybackStatus.PAUSED)
            }

            override fun stopped(mediaPlayer: MediaPlayer) {
                if (created !== player || closed || !nativeEventsEnabled || startingWhilePlaying) return
                mutableState.value = mutableState.value.copy(status = PlaybackStatus.IDLE, positionMs = 0L)
            }

            override fun finished(mediaPlayer: MediaPlayer) {
                if (created !== player || closed || !nativeEventsEnabled || startingWhilePlaying || transitionTargetHelper != null || activeSmartTransition) return
                mutableState.value = mutableState.value.copy(status = PlaybackStatus.ENDED)
            }

            override fun timeChanged(mediaPlayer: MediaPlayer, newTime: Long) {
                if (created !== player || closed || !nativeEventsEnabled || startingWhilePlaying || pendingSeekMs != null) return
                mutableState.value = mutableState.value.copy(positionMs = newTime.coerceAtLeast(0L))
            }

            override fun lengthChanged(mediaPlayer: MediaPlayer, newLength: Long) {
                if (created !== player || closed || !nativeEventsEnabled || startingWhilePlaying) return
                mutableState.value = mutableState.value.copy(durationMs = newLength.coerceAtLeast(0L))
            }

            override fun error(mediaPlayer: MediaPlayer) {
                if (created !== player || closed || !nativeEventsEnabled) return
                startingWhilePlaying = false
                nativePreparing = false
                mutableState.value = mutableState.value.copy(status = PlaybackStatus.ERROR, error = "无法播放此音频文件")
            }
        })
        return created
    }

    override fun play(path: Path) = play(path, 0L, 1f)

    @Synchronized
    override fun play(path: Path, startPositionMs: Long, gainMultiplier: Float) {
        if (closed) return
        cancelSmartPreparation()
        mediaGeneration++
        val continuePlaying = mutableState.value.status == PlaybackStatus.PLAYING
        startingWhilePlaying = continuePlaying
        nativePreparing = true
        volumeFadeJob?.cancel()
        cancelCrossfade()
        if (helperCurrent && helper != null) {
            val remote = helper!!
            this.gainMultiplier = gainMultiplier.takeIf { it.isFinite() && it > 0f } ?: 1f
            fadeMultiplier = 1f
            pausePending = false
            pendingSeekMs = null
            nativePreparing = false
            startingWhilePlaying = false
            nativeEventsEnabled = false
            helperEventsEnabled = true
            remote.setRate(playbackSpeed)
            remote.setVolume(scaledVolume(mediaVolume, this.gainMultiplier, 1f))
            remote.play(path, startPositionMs)
            mutableState.value = mutableState.value.copy(
                status = if (continuePlaying) PlaybackStatus.PLAYING else PlaybackStatus.IDLE,
                positionMs = startPositionMs.coerceAtLeast(0L),
                durationMs = 0L,
                error = null,
                smartTransitionId = 0L,
                transitionInProgress = false,
            )
            return
        }
        helper?.close()
        helper = null
        helperCurrent = false
        helperEventsEnabled = false
        nativeEventsEnabled = true
        pendingSeekMs = startPositionMs.takeIf { it > 0L }
        this.gainMultiplier = gainMultiplier.takeIf { it.isFinite() && it > 0f } ?: 1f
        fadeMultiplier = 1f
        pausePending = false
        player.controls().setRate(playbackSpeed)
        applyVolume(player, 1f)
        mutableState.value = mutableState.value.copy(
            status = if (continuePlaying) PlaybackStatus.PLAYING else PlaybackStatus.IDLE,
            positionMs = startPositionMs.coerceAtLeast(0L),
            durationMs = 0L,
            error = null,
            smartTransitionId = 0L,
            transitionInProgress = false,
        )
        if (!player.media().play(path.toAbsolutePath().normalize().toString())) {
            pendingSeekMs = null
            startingWhilePlaying = false
            nativePreparing = false
            mutableState.value = mutableState.value.copy(status = PlaybackStatus.ERROR, error = "无法打开此音频文件")
        }
    }

    @Synchronized
    override fun crossfadeTo(path: Path, durationSeconds: Int, gainMultiplier: Float) {
        if (closed) return
        mediaGeneration++
        if (mutableState.value.status != PlaybackStatus.PLAYING) {
            play(path, 0L, gainMultiplier)
            return
        }
        volumeFadeJob?.cancel()
        startingWhilePlaying = true
        cancelCrossfade()
        val outgoingGain = this.gainMultiplier
        val targetHelper = !helperCurrent
        val remote = helperPlayer()
        transitionTargetHelper = targetHelper
        pendingSeekMs = null
        this.gainMultiplier = gainMultiplier.takeIf { it.isFinite() && it > 0f } ?: 1f
        fadeMultiplier = 1f
        pausePending = false
        nativePreparing = !targetHelper
        if (targetHelper) {
            remote.setRate(playbackSpeed)
            remote.setVolume(0)
            remote.play(path)
            helperEventsEnabled = true
        } else {
            player.controls().setRate(playbackSpeed)
            setNativeVolume(0)
            nativeEventsEnabled = true
            helperEventsEnabled = false
            if (!player.media().play(path.toAbsolutePath().normalize().toString())) {
                transitionTargetHelper = null
                startingWhilePlaying = false
                nativePreparing = false
                mutableState.value = mutableState.value.copy(status = PlaybackStatus.ERROR, error = "无法打开此音频文件")
                return
            }
            player.controls().setRate(playbackSpeed)
        }
        mutableState.value = mutableState.value.copy(
            status = PlaybackStatus.PLAYING,
            positionMs = 0L,
            durationMs = 0L,
            error = null,
            smartTransitionId = 0L,
            transitionInProgress = false,
        )
        transitionJob = scope.launch {
            val preparationStarted = System.nanoTime()
            while (!(if (targetHelper) remote.playing else player.status().isPlaying) &&
                System.nanoTime() - preparationStarted < 5_000_000_000L
            ) {
                if (closed) return@launch
                delay(20)
            }
            if (!(if (targetHelper) remote.playing else player.status().isPlaying)) {
                play(path, 0L, gainMultiplier)
                return@launch
            }
            val durationMs = durationSeconds.coerceIn(3, 10) * 1_000L
            val started = System.nanoTime()
            while (true) {
                val progress = ((System.nanoTime() - started) / 1_000_000f / durationMs).coerceIn(0f, 1f)
                if (targetHelper) {
                    setNativeVolume(scaledVolume(mediaVolume, outgoingGain, 1f - progress))
                    remote.setVolume(scaledVolume(mediaVolume, this@VlcAudioPlayer.gainMultiplier, progress))
                } else {
                    remote.setVolume(scaledVolume(mediaVolume, outgoingGain, 1f - progress))
                    setNativeVolume(scaledVolume(mediaVolume, this@VlcAudioPlayer.gainMultiplier, progress))
                }
                if (progress >= 1f) break
                delay(50)
            }
            synchronized(this@VlcAudioPlayer) {
                if (targetHelper) {
                    helperCurrent = true
                    nativeEventsEnabled = false
                    player.controls().stop()
                    player.media().reset()
                    helperEventsEnabled = true
                } else {
                    helperCurrent = false
                    remote.close()
                    helper = null
                    helperEventsEnabled = false
                    nativeEventsEnabled = true
                }
                transitionTargetHelper = null
            }
        }
    }

    override fun prepareSmartTransition(path: Path, plan: SmartAutoMixPlan) = Unit

    private fun cancelSmartPreparation() {
        smartPreparationJob?.cancel()
        smartPreparationJob = null
        preparedSmartDeck?.let { deck ->
            runCatching { deck.controls().stop() }
            runCatching { deck.media().reset() }
        }
        preparedSmartPath = null
        preparedSmartDeck = null
        preparedSmartStartMs = 0L
    }

    @Synchronized
    override fun smartTransitionTo(
        path: Path,
        plan: SmartAutoMixPlan,
        durationMs: Long,
        gainMultiplier: Float,
        publishSmartTransition: Boolean,
        onHandoff: () -> Unit,
    ) {
        if (closed) return
        mediaGeneration++
        if (mutableState.value.status != PlaybackStatus.PLAYING) {
            onHandoff()
            play(path, plan.incomingStartMs, gainMultiplier)
            return
        }
        if (activeSmartTransition) cancelCrossfade()
        volumeFadeJob?.cancel()
        transitionJob?.cancel()
        val outgoingGain = this.gainMultiplier
        val outgoingDuration = mutableState.value.durationMs
        val targetHelper = !helperCurrent
        val remote = helperPlayer()
        val baseSpeed = playbackSpeed
        this.gainMultiplier = gainMultiplier.takeIf { it.isFinite() && it > 0f } ?: 1f
        activeSmartOutgoingGain = outgoingGain
        activeSmartTransition = true
        activeSmartHandedOff = false
        transitionTargetHelper = targetHelper
        fadeMultiplier = 1f
        pausePending = false
        pendingSeekMs = null
        startingWhilePlaying = false
        nativePreparing = !targetHelper
        val incomingRate = baseSpeed * plan.incomingStartRate
        if (targetHelper) {
            nativeEventsEnabled = true
            helperEventsEnabled = false
            setNativeVolume(scaledVolume(mediaVolume, outgoingGain, 1f))
            remote.setRate(incomingRate)
            remote.setVolume(0)
            remote.play(path, plan.incomingStartMs)
        } else {
            nativeEventsEnabled = false
            helperEventsEnabled = true
            remote.setVolume(scaledVolume(mediaVolume, outgoingGain, 1f))
            player.controls().setRate(incomingRate)
            setNativeVolume(0)
            if (!player.media().play(path.toAbsolutePath().normalize().toString())) {
                activeSmartTransition = false
                transitionTargetHelper = null
                this.gainMultiplier = outgoingGain
                onHandoff()
                play(path, plan.incomingStartMs, gainMultiplier)
                return
            }
        }
        val transitionId = if (publishSmartTransition) ++smartTransitionSequence else 0L
        mutableState.value = mutableState.value.copy(
            status = PlaybackStatus.PLAYING,
            error = null,
            smartTransitionId = transitionId,
            transitionInProgress = true,
        )
        transitionJob = scope.launch {
            val preparationStarted = System.nanoTime()
            while (!(if (targetHelper) remote.playing else player.status().isPlaying) &&
                System.nanoTime() - preparationStarted < 5_000_000_000L
            ) {
                if (closed) return@launch
                delay(20)
            }
            if (!(if (targetHelper) remote.playing else player.status().isPlaying)) {
                onHandoff()
                play(path, plan.incomingStartMs, gainMultiplier)
                return@launch
            }
            if (!targetHelper && plan.incomingStartMs > 0L) player.controls().setTime(plan.incomingStartMs)
            nativePreparing = false
            delay(50L)
            val outgoingStart = if (targetHelper) player.status().time() else remote.positionMs
            val incomingStart = if (targetHelper) remote.positionMs else player.status().time()
            val mixDuration = durationMs.coerceAtLeast(250L)
            val started = System.nanoTime()
            var progress = 0f
            var outgoingRate = baseSpeed
            var incomingDeckRate = incomingRate
            var lastOutgoingEqualizer: FloatArray? = null
            var lastIncomingEqualizer: FloatArray? = null
            var handedOff = false
            fun handoff(positionMs: Long) {
                if (handedOff) return
                handedOff = true
                activeSmartHandedOff = true
                if (targetHelper) {
                    nativeEventsEnabled = false
                    helperEventsEnabled = true
                } else {
                    nativeEventsEnabled = true
                    helperEventsEnabled = false
                }
                val incomingDuration = if (targetHelper) remote.durationMs else player.status().length()
                mutableState.update {
                    it.copy(
                        positionMs = positionMs.coerceAtLeast(0L),
                        durationMs = incomingDuration.coerceAtLeast(0L),
                    )
                }
                onHandoff()
            }
            while (true) {
                if (closed) return@launch
                val outgoingPosition = if (targetHelper) player.status().time() else remote.positionMs
                val incomingPosition = if (targetHelper) remote.positionMs else player.status().time()
                val outgoingProgress = transitionProgress(
                    outgoingPosition - outgoingStart,
                    mixDuration,
                    baseSpeed,
                    1f,
                    plan.outgoingEndRate,
                )
                val incomingProgress = transitionProgress(
                    incomingPosition - incomingStart,
                    mixDuration,
                    baseSpeed,
                    plan.incomingStartRate,
                    1f,
                )
                progress = maxOf(progress, minOf(outgoingProgress, incomingProgress))
                val wallProgress = (System.nanoTime() - started) / 1_000_000f / (mixDuration * baseSpeed)
                if (wallProgress >= 1.5f) progress = 1f
                val smoothed = transitionBlend(progress, 0.5f)
                val blend = mixEnvelope(progress, plan.handoffFraction, plan.style)
                val (outgoingFade, incomingFade) = transitionGains(progress, plan.handoffFraction, plan.style)
                if (targetHelper) {
                    setNativeVolume(scaledVolume(mediaVolume, outgoingGain, outgoingFade))
                    remote.setVolume(scaledVolume(mediaVolume, this@VlcAudioPlayer.gainMultiplier, incomingFade))
                } else {
                    remote.setVolume(scaledVolume(mediaVolume, outgoingGain, outgoingFade))
                    setNativeVolume(scaledVolume(mediaVolume, this@VlcAudioPlayer.gainMultiplier, incomingFade))
                }
                val nextOutgoingRate = baseSpeed * (1f + (plan.outgoingEndRate - 1f) * smoothed)
                val rate = plan.incomingStartRate + (1f - plan.incomingStartRate) * smoothed
                val nextIncomingRate = baseSpeed * if (plan.beatLocked) {
                    correctedMixRate(rate, (outgoingProgress - incomingProgress) * mixDuration, progress)
                } else {
                    rate
                }
                if (abs(nextOutgoingRate - outgoingRate) >= 0.001f) {
                    outgoingRate = nextOutgoingRate
                    if (targetHelper) player.controls().setRate(outgoingRate) else remote.setRate(outgoingRate)
                }
                if (abs(nextIncomingRate - incomingDeckRate) >= 0.001f) {
                    incomingDeckRate = nextIncomingRate
                    if (targetHelper) remote.setRate(incomingDeckRate) else player.controls().setRate(incomingDeckRate)
                }
                val tail = plan.outgoingStems
                val head = plan.incomingStems
                val swap = plan.style == TransitionStyle.BASS_SWAP
                if (swap || tail != null && head != null) {
                    val left = tail?.index(outgoingPosition) ?: 0
                    val right = head?.index(incomingPosition) ?: 0
                    val overlapGain = 4f * blend * (1f - blend)
                    val vocalCut = minOf(tail?.vocal?.get(left) ?: 0f, head?.vocal?.get(right) ?: 0f) * overlapGain * 0.48f
                    val bassCut = if (swap) {
                        0.68f
                    } else {
                        minOf(tail?.bass?.get(left) ?: 0f, head?.bass?.get(right) ?: 0f) * overlapGain * 0.36f
                    }
                    val bassBlend = if (swap) bassExchange(blend) else blend
                    val outgoingAmps = transitionEqualizerAmps(tail, left, vocalCut * blend, bassCut * bassBlend)
                    val incomingAmps = transitionEqualizerAmps(
                        head,
                        right,
                        vocalCut * (1f - blend),
                        bassCut * (1f - bassBlend),
                    )
                    val previousOutgoing = lastOutgoingEqualizer
                    val previousIncoming = lastIncomingEqualizer
                    val outgoingChanged = previousOutgoing == null || outgoingAmps.indices.any { index ->
                        abs(outgoingAmps[index] - previousOutgoing[index]) >= 0.5f
                    }
                    val incomingChanged = previousIncoming == null || incomingAmps.indices.any { index ->
                        abs(incomingAmps[index] - previousIncoming[index]) >= 0.5f
                    }
                    if (targetHelper) {
                        if (outgoingChanged) setTransitionEqualizer(outgoingAmps)
                        if (incomingChanged) remote.setTransitionEqualizer(incomingAmps)
                    } else {
                        if (outgoingChanged) remote.setTransitionEqualizer(outgoingAmps)
                        if (incomingChanged) setTransitionEqualizer(incomingAmps)
                    }
                    if (outgoingChanged) lastOutgoingEqualizer = outgoingAmps
                    if (incomingChanged) lastIncomingEqualizer = incomingAmps
                }
                val reachedEnd = progress >= 1f ||
                    outgoingDuration > 0L && outgoingPosition >= outgoingDuration - 50L
                if (!handedOff && (progress >= plan.handoffFraction || reachedEnd) &&
                    incomingPosition > incomingStart
                ) {
                    handoff(incomingPosition)
                }
                if (reachedEnd) {
                    handoff(incomingPosition)
                    break
                }
                delay(50)
            }
            synchronized(this@VlcAudioPlayer) {
                if (targetHelper) {
                    helperCurrent = true
                    nativeEventsEnabled = false
                    player.controls().stop()
                    player.media().reset()
                    helperEventsEnabled = true
                    remote.setRate(baseSpeed)
                } else {
                    helperCurrent = false
                    remote.close()
                    helper = null
                    helperEventsEnabled = false
                    nativeEventsEnabled = true
                    player.controls().setRate(baseSpeed)
                }
                transitionTargetHelper = null
                clearTransitionEqualizers()
                fadeMultiplier = 1f
                val restoredVolume = scaledVolume(mediaVolume, this@VlcAudioPlayer.gainMultiplier, 1f)
                if (helperCurrent) helper?.setVolume(restoredVolume) else setNativeVolume(restoredVolume)
                activeSmartTransition = false
                activeSmartHandedOff = false
                activeSmartOutgoingGain = 1f
                mutableState.update {
                    it.copy(smartTransitionId = 0L, transitionInProgress = false)
                }
            }
        }
    }

    @Synchronized
    override fun cancelTransition() {
        cancelSmartPreparation()
        if (activeSmartTransition || transitionTargetHelper != null) cancelCrossfade()
    }

    private fun helperPlayer(): VlcPlayerProcess = helper ?: VlcPlayerProcess { snapshot ->
        if (closed || !helperEventsEnabled) return@VlcPlayerProcess
        if (snapshot.status == PlaybackStatus.ENDED && transitionTargetHelper != null) return@VlcPlayerProcess
        if (snapshot.status == PlaybackStatus.PLAYING) {
            startingWhilePlaying = false
            if (transitionTargetHelper == true) nativeEventsEnabled = false
        }
        mutableState.update { current ->
            current.copy(
                status = snapshot.status.takeUnless { it == PlaybackStatus.IDLE } ?: current.status,
                positionMs = snapshot.positionMs.takeIf { it > 0L } ?: current.positionMs,
                durationMs = snapshot.durationMs.takeIf { it > 0L } ?: current.durationMs,
                error = snapshot.error ?: current.error,
            )
        }
    }.also { helper = it }

    private fun usingHelper(): Boolean = transitionTargetHelper ?: helperCurrent

    private fun pauseCurrent() {
        if (usingHelper()) helper?.togglePause() else player.controls().pause()
    }

    private fun resumeCurrent() {
        if (usingHelper()) helper?.togglePause() else player.controls().play()
    }

    @Synchronized
    override fun togglePause() {
        if (closed) return
        when (mutableState.value.status) {
            PlaybackStatus.PLAYING -> {
                if (activeSmartTransition) {
                    player.controls().pause()
                    helper?.togglePause()
                    mutableState.update { it.copy(status = PlaybackStatus.PAUSED) }
                    return
                }
                startingWhilePlaying = false
                volumeFadeJob?.cancel()
                if (pausePending) {
                    pausePending = false
                    if (pauseFadeEnabled) startVolumeRamp(1f) else applyVolume(player, 1f)
                } else if (pauseFadeEnabled) {
                    pausePending = true
                    volumeFadeJob = scope.launch {
                        rampVolume(player, 0f, 250L)
                        synchronized(this@VlcAudioPlayer) {
                            if (!pausePending || closed) return@synchronized
                            pauseCurrent()
                            pausePending = false
                        }
                    }
                } else {
                    pauseCurrent()
                }
            }
            PlaybackStatus.PAUSED -> {
                if (activeSmartTransition) {
                    player.controls().play()
                    helper?.togglePause()
                    mutableState.update { it.copy(status = PlaybackStatus.PLAYING) }
                    return
                }
                volumeFadeJob?.cancel()
                pausePending = false
                if (pauseFadeEnabled) {
                    applyVolume(player, 0f)
                    fadeMultiplier = 0f
                }
                resumeCurrent()
                if (pauseFadeEnabled) startVolumeRamp(1f)
            }
            else -> Unit
        }
    }

    private fun startVolumeRamp(target: Float) {
        volumeFadeJob = scope.launch {
            rampVolume(player, target, 250L)
        }
    }

    private suspend fun rampVolume(targetPlayer: MediaPlayer, target: Float, durationMs: Long) {
        val start = fadeMultiplier
        val started = System.nanoTime()
        while (true) {
            val progress = ((System.nanoTime() - started) / 1_000_000f / durationMs).coerceIn(0f, 1f)
            fadeMultiplier = start + (target - start) * progress
            applyVolume(targetPlayer, fadeMultiplier)
            if (progress >= 1f) break
            delay(16)
        }
    }

    @Synchronized
    override fun stop() {
        if (closed) return
        cancelSmartPreparation()
        mediaGeneration++
        volumeFadeJob?.cancel()
        cancelCrossfade()
        helper?.close()
        helper = null
        helperCurrent = false
        helperEventsEnabled = false
        nativeEventsEnabled = true
        pendingSeekMs = null
        pausePending = false
        startingWhilePlaying = false
        nativePreparing = false
        fadeMultiplier = 1f
        try {
            player.controls().stop()
        } finally {
            player.media().reset()
            mutableState.value = mutableState.value.copy(status = PlaybackStatus.IDLE, positionMs = 0L)
        }
    }

    @Synchronized
    override fun seekTo(positionMs: Long) {
        if (closed) return
        cancelSmartPreparation()
        if (activeSmartTransition || transitionTargetHelper != null) cancelCrossfade()
        val target = positionMs.coerceAtLeast(0L)
        if (usingHelper()) {
            pendingSeekMs = null
            helper?.seek(target)
        } else {
            pendingSeekMs = target
            if (!nativePreparing) queueNativeSeek(target)
        }
        mutableState.value = mutableState.value.copy(positionMs = target)
    }

    private fun queueNativeSeek(positionMs: Long) {
        pendingSeekMs = positionMs
        val generation = mediaGeneration
        runCatching {
            seekExecutor.execute {
                if (closed || generation != mediaGeneration) return@execute
                val applied = runCatching { player.controls().setTime(positionMs) }.isSuccess
                if (generation == mediaGeneration && pendingSeekMs == positionMs) {
                    pendingSeekMs = null
                    if (applied) mutableState.value = mutableState.value.copy(positionMs = positionMs)
                }
            }
        }
    }

    @Synchronized
    override fun setVolume(volume: Int) {
        if (closed) return
        mediaVolume = volume.coerceIn(0, 100)
        if (!activeSmartTransition) applyVolume(player, fadeMultiplier)
        mutableState.value = mutableState.value.copy(volume = mediaVolume)
    }

    @Synchronized
    override fun setPlaybackSpeed(speed: Float) {
        if (closed || !speed.isFinite() || speed <= 0f) return
        playbackSpeed = speed
        player.controls().setRate(speed)
        helper?.setRate(speed)
    }

    @Synchronized
    override fun setPauseFadeEnabled(enabled: Boolean) {
        if (closed) return
        pauseFadeEnabled = enabled
        if (!enabled) {
            volumeFadeJob?.cancel()
            pausePending = false
            fadeMultiplier = 1f
            applyVolume(player, 1f)
        }
    }

    @Synchronized
    internal fun setTransitionEqualizer(amps: FloatArray) {
        setDeckTransitionEqualizer(player, amps)
    }

    @Synchronized
    internal fun clearTransitionEqualizer() {
        transitionEqualizers[player]?.resetTransitionBands()
    }

    private fun setDeckTransitionEqualizer(target: MediaPlayer, amps: FloatArray) {
        if (closed || amps.isEmpty()) return
        val current = transitionEqualizers[target]
        if (current == null || current.bandCount() != amps.size) {
            val created = Equalizer(amps.size).apply { setPreamp(VLC_FLAT_EQUALIZER_PREAMP_DB) }
            target.audio().setEqualizer(created)
            transitionEqualizers[target] = created
            created.setAmps(amps)
        } else {
            current.setAmps(amps)
        }
    }

    private fun clearTransitionEqualizers() {
        transitionEqualizers.values.forEach { it.resetTransitionBands() }
        helper?.setTransitionEqualizer(FloatArray(10))
    }

    private fun applyVolume(target: MediaPlayer, fade: Float) {
        val volume = scaledVolume(mediaVolume, gainMultiplier, fade)
        if (usingHelper()) helper?.setVolume(volume) else setNativeVolume(volume)
    }

    private fun setNativeVolume(volume: Int, target: MediaPlayer = player) {
        synchronized(volumeLock) {
            pendingNativeVolume = NativeVolumeRequest(target, volume)
            if (nativeVolumeDrainRunning) return
            nativeVolumeDrainRunning = true
        }
        runCatching {
            volumeExecutor.execute {
                while (true) {
                    val next = synchronized(volumeLock) {
                        val value = pendingNativeVolume
                        pendingNativeVolume = null
                        if (value == null) {
                            nativeVolumeDrainRunning = false
                            return@execute
                        }
                        value
                    }
                    runCatching { next.target.audio().setVolume(next.volume) }
                }
            }
        }.onFailure {
            synchronized(volumeLock) { nativeVolumeDrainRunning = false }
        }
    }

    private fun scaledVolume(volume: Int, gain: Float, fade: Float): Int =
        (volume * gain * vlcFadeMultiplier(fade)).roundToInt().coerceIn(0, 200)

    private fun cancelCrossfade() {
        val smartTransition = activeSmartTransition
        transitionJob?.cancel()
        transitionJob = null
        if (smartTransition) {
            val targetHelper = transitionTargetHelper
            val keepOutgoing = !activeSmartHandedOff
            when (targetHelper) {
                true -> {
                    if (keepOutgoing) {
                        helper?.close()
                        helper = null
                        helperCurrent = false
                        nativeEventsEnabled = true
                        helperEventsEnabled = false
                    } else {
                        helperCurrent = true
                        nativeEventsEnabled = false
                        player.controls().stop()
                        player.media().reset()
                        helperEventsEnabled = true
                    }
                }
                false -> {
                    if (keepOutgoing) {
                        player.controls().stop()
                        player.media().reset()
                        helperCurrent = true
                        nativeEventsEnabled = false
                        helperEventsEnabled = true
                    } else {
                        helper?.close()
                        helper = null
                        helperCurrent = false
                        nativeEventsEnabled = true
                        helperEventsEnabled = false
                    }
                }
                null -> Unit
            }
            if (keepOutgoing) gainMultiplier = activeSmartOutgoingGain
            transitionTargetHelper = null
            player.controls().setRate(playbackSpeed)
            helper?.setRate(playbackSpeed)
            fadeMultiplier = 1f
            clearTransitionEqualizers()
            val restoredVolume = scaledVolume(mediaVolume, gainMultiplier, 1f)
            if (helperCurrent) helper?.setVolume(restoredVolume) else setNativeVolume(restoredVolume)
            activeSmartTransition = false
            activeSmartHandedOff = false
            activeSmartOutgoingGain = 1f
            pendingSeekMs = null
            nativePreparing = false
            startingWhilePlaying = false
            mutableState.update {
                it.copy(smartTransitionId = 0L, transitionInProgress = false)
            }
            return
        }
        when (transitionTargetHelper) {
            true -> {
                helperCurrent = true
                nativeEventsEnabled = false
                player.controls().stop()
                player.media().reset()
                helperEventsEnabled = true
            }
            false -> {
                helperCurrent = false
                helper?.close()
                helper = null
                helperEventsEnabled = false
                nativeEventsEnabled = true
            }
            null -> Unit
        }
        transitionTargetHelper = null
    }

    private fun release(target: MediaPlayer) {
        runCatching { target.controls().stop() }
        runCatching { target.media().reset() }
        runCatching { target.release() }
    }

    @Synchronized
    override fun close() {
        if (closed) return
        closed = true
        cancelSmartPreparation()
        volumeFadeJob?.cancel()
        transitionJob?.cancel()
        scope.cancel()
        volumeExecutor.shutdown()
        seekExecutor.shutdown()
        runCatching { volumeExecutor.awaitTermination(1, TimeUnit.SECONDS) }
        runCatching { seekExecutor.awaitTermination(1, TimeUnit.SECONDS) }
        helper?.close()
        smartStandby?.takeIf { it !== player }?.let(::release)
        smartStandby = null
        release(player)
        factory.release()
    }

    companion object {
        private fun locateVlc(): Path {
            val candidates = buildList<Path> {
                System.getProperty("melox.vlc.home")?.let { add(Path.of(it)) }
                System.getenv("MELOX_VLC_HOME")?.let { add(Path.of(it)) }
                System.getProperty("compose.application.resources.dir")?.let { add(Path.of(it, "vlc")) }
                runCatching {
                    val location = Path.of(VlcAudioPlayer::class.java.protectionDomain.codeSource.location.toURI())
                    val container = if (Files.isDirectory(location)) location else location.parent
                    container?.resolve("vlc")?.let(::add)
                    container?.parent?.resolve("vlc")?.let(::add)
                }
                add(Path.of("vlc"))
                add(Path.of("D:/Tools/vlc-3.0.21"))
            }
            return candidates.firstOrNull { Files.isRegularFile(it.resolve("libvlc.dll")) }
                ?: error("未找到随应用安装的 VLC 播放引擎")
        }
    }
}

internal fun vlcFadeMultiplier(fade: Float): Float =
    Math.cbrt(fade.coerceIn(0f, 1f).toDouble()).toFloat()

private fun Equalizer.resetTransitionBands() {
    reset()
    setPreamp(VLC_FLAT_EQUALIZER_PREAMP_DB)
}
