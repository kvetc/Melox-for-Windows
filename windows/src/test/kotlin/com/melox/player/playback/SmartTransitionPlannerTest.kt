package com.melox.player.playback

import kotlin.math.roundToInt
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

class SmartTransitionPlannerTest {
    @Test
    fun shortIncomingClipCannotReinstateALongBeatPlan() {
        val tail = transitionAnalysis(120.0, 0.8, 148_000).copy(
            dynamics = TrackDynamics(148_000).apply { level.fill(0.9f) },
        )
        val head = transitionAnalysis(122.0, 0.8, 0).copy(
            dynamics = TrackDynamics(0).apply { level.fill(0.8f, 2, 12) },
        )
        assertNull(BeatNetAutoMixAnalyzer.makePlan(BeatNetPairAnalysis(tail, head), 180_000))
    }

    private fun passage(start: Long, tone: Int, voice: IntRange = IntRange.EMPTY): BeatNetTrackAnalysis {
        val dynamics = TrackDynamics(start)
        val spectrum = DoubleArray(1024)
        spectrum[8] = 4.0
        spectrum[tone] = 4.0
        repeat(320) { window ->
            spectrum[180] = if (window in voice) 6.0 else 0.0
            dynamics.accumulate(window * 5, spectrum)
        }
        dynamics.normalize()
        return transitionAnalysis(120.0, 0.8, start).copy(dynamics = dynamics)
    }

    @Test
    fun phraseMatchingUsesPitchAndTimingAndKeepsBassExchangeForDifferentPhrases() {
        val tail = passage(148_000, 41)
        val head = passage(0, 41)
        val different = passage(0, 55)
        val pair = BeatNetPairAnalysis(tail, head)
        val loop = requireNotNull(BeatNetAutoMixAnalyzer.makePlan(pair, 180_000, singleRepeat = true))
        assertEquals(TransitionStyle.MATCHED_LOOP, loop.style)
        val alternate = requireNotNull(BeatNetAutoMixAnalyzer.makePlan(pair.copy(incoming = different), 180_000, true))
        assertEquals(TransitionStyle.BASS_SWAP, alternate.style)
        assertTrue(alternate.beatLocked)
        assertEquals(0f, bassExchange(0.25f), 0f)
        assertEquals(1f, bassExchange(0.75f), 0f)
        assertEquals(0.5f, bassExchange(0.5f), 0.0001f)
    }

    @Test
    fun separatedPhrasesPlaceTheFirstVoiceAfterTheClosingLine() {
        val pair = BeatNetPairAnalysis(passage(148_000, 41, 260..279), passage(0, 41, 40..59))
        val plan = requireNotNull(BeatNetAutoMixAnalyzer.makePlan(pair, 180_000))
        assertEquals(TransitionStyle.VOCAL, plan.style)
        val openingVoice = plan.outgoingStartMs + 4_000 - plan.incomingStartMs
        assertTrue(openingVoice in 176_000L..176_500L)
        assertEquals(0L, plan.incomingStartMs)
    }

    @Test
    fun driftCorrectionIsBoundedAndChecksMoreThanTheFirstBeat() {
        val tail = transitionAnalysis(120.0, 0.8, 148_000)
        val head = transitionAnalysis(120.0, 0.8, 0)
        val pair = BeatNetPairAnalysis(tail, head)
        val drifting = head.copy(beatsMs = LongArray(60) { it * 530L })
        assertEquals(1f, beatAlignment(pair, 164_000, 0, 176_000, 1f), 0f)
        assertTrue(beatAlignment(pair.copy(incoming = drifting), 164_000, 0, 176_000, 1f) < 0.5f)
        assertEquals(1.008f, correctedMixRate(1f, 100f, 0.5f), 0.0001f)
        assertEquals(0.95f, correctedMixRate(0.95f, -100f, 0.5f), 0f)
        assertEquals(1f, correctedMixRate(1f, 100f, 1f), 0f)
        for (style in TransitionStyle.entries) {
            for (handoff in listOf(0.35f, 0.5f, 0.65f)) {
                val curve = (0..100).map { mixEnvelope(it / 100f, handoff, style) }
                assertEquals(0f, curve.first(), 0f)
                assertEquals(1f, curve.last(), 0f)
                assertTrue(curve.zipWithNext().all { (left, right) -> left <= right })
            }
        }
    }

    @Test
    fun quietOutroAllowsAnEarlierReleaseButALateAccentKeepsTheEnding() {
        val tail = TrackDynamics(148_000).apply {
            level.fill(0.8f)
            level.fill(0.12f, 230, 320)
        }
        val head = TrackDynamics(0).apply { level.fill(0.65f) }
        val pair = BeatNetPairAnalysis(
            transitionAnalysis(120.0, 0.7, 148_000).copy(dynamics = tail),
            transitionAnalysis(120.0, 0.7, 0).copy(dynamics = head),
        )
        val outro = requireNotNull(BeatNetAutoMixAnalyzer.makePlan(pair, 180_000))
        assertTrue(outro.outgoingStartMs <= 160_000)
        assertTrue(outro.outgoingStartMs + outro.durationMs in 172_000L..175_000L)
        tail.level[319] = 0.9f
        val accent = requireNotNull(BeatNetAutoMixAnalyzer.makePlan(pair, 180_000))
        assertTrue(accent.outgoingStartMs < 172_000)
        assertEquals(180_000L, accent.outgoingStartMs + accent.durationMs)
    }

    @Test
    fun busyInstrumentalTransitionUsesThePhraseEvenWithStrongBass() {
        fun instrumental(start: Long) = TrackDynamics(start).apply {
            level.fill(0.95f)
            bass.fill(0.6f)
            presence.fill(0.65f)
        }
        val pair = BeatNetPairAnalysis(
            transitionAnalysis(120.0, 0.7, 148_000).copy(dynamics = instrumental(148_000)),
            transitionAnalysis(120.0, 0.7, 0).copy(dynamics = instrumental(0)),
        )
        val plan = requireNotNull(BeatNetAutoMixAnalyzer.makePlan(pair, 180_000))
        assertTrue(plan.outgoingStartMs in pair.outgoing.downbeatsMs)
        assertTrue(plan.outgoingStartMs <= 170_000)
        assertEquals(180_000L, plan.outgoingStartMs + plan.durationMs)
    }

    @Test
    fun differentTemposKeepBeatCuesWithoutStretchingAndBeforeSeparation() {
        val tail = TrackDynamics(148_000).apply { level.fill(0.8f) }
        val head = TrackDynamics(0).apply { level.fill(0.8f) }
        val pair = BeatNetPairAnalysis(
            transitionAnalysis(120.0, 0.7, 148_000).copy(dynamics = tail),
            transitionAnalysis(92.0, 0.6, 320).copy(dynamics = head),
        )
        val base = requireNotNull(BeatNetAutoMixAnalyzer.makePlan(pair, 180_000, includeStems = false))
        assertTrue(base.outgoingStartMs + 320 in pair.outgoing.beatsMs)
        assertEquals(0L, base.incomingStartMs)
        assertEquals(1f, base.incomingStartRate, 0f)
        assertEquals(1f, base.outgoingEndRate, 0f)
        assertEquals(base, BeatNetAutoMixAnalyzer.makePlan(pair, 180_000))

        val missingEdges = pair.copy(outgoing = pair.outgoing.copy(dynamics = TrackDynamics(148_000)))
        val beatsOnly = requireNotNull(BeatNetAutoMixAnalyzer.makePlan(missingEdges, 180_000))
        assertTrue(beatsOnly.outgoingStartMs in pair.outgoing.downbeatsMs)
        assertEquals(0.6, beatsOnly.confidence, 0.0)
    }

    @Test
    fun pendingAnalysisCanFinishDuringPreloadAndLateSeeksKeepTheIntroCue() {
        fun schedule(position: Long, pending: Boolean, repeat: Boolean = false) =
            smartOverlapDurationMs(null, position, 180_000, 1f, pending, repeat)
        assertNull(schedule(178_100, pending = true))
        assertEquals(850L, schedule(179_150, pending = true))
        assertNull(schedule(179_150, pending = false, repeat = true))
        val pair = BeatNetPairAnalysis(
            transitionAnalysis(120.0, 0.7, 148_000).copy(dynamics = TrackDynamics(148_000).apply { level.fill(0.8f, 0, 280) }),
            transitionAnalysis(120.0, 0.7, 0).copy(dynamics = TrackDynamics(0).apply { level.fill(0.8f, 20, 320) }),
        )
        val plan = requireNotNull(BeatNetAutoMixAnalyzer.makePlan(pair, 180_000, includeStems = false))
        assertEquals(1_900L, plan.incomingStartMs)
        assertEquals(0L, plan.remainingOverlapMs(178_100, 1f))
        assertEquals(1_900L, smartOverlapDurationMs(plan, 178_100, 180_000, 1f, true, false))
        assertNull(smartOverlapDurationMs(plan, 179_900, 180_000, 1f, false, false))
    }

    @Test
    fun latePlanAfterPreloadingOrSeekingUsesOnlyTheRemainingAudio() {
        val outgoing = transitionAnalysis(120.0, 0.7, 148_000)
        val incoming = transitionAnalysis(120.0, 0.7, 0)
        val plan = requireNotNull(BeatNetAutoMixAnalyzer.makePlan(BeatNetPairAnalysis(outgoing, incoming), 180_000))
        assertEquals(plan.durationMs, plan.remainingOverlapMs(plan.outgoingStartMs - 5000, 1f))
        assertEquals(3500L, plan.remainingOverlapMs(176_500, 1f))
        assertEquals(1750L, plan.remainingOverlapMs(176_500, 2f))
        assertEquals(0L, plan.remainingOverlapMs(180_000, 1f))
    }

    @Test
    fun continuousAudioWithALateFirstBeatKeepsItsIntroAndGetsAMatchedFade() {
        val samples = FloatArray(32 * 22_050) { index ->
            kotlin.math.sin(index * 2 * Math.PI * 440 / 22_050).toFloat() * 0.4f
        }
        val head = TrackDynamics(0)
        val tail = TrackDynamics(148_000)
        val extractor = BeatNetFeatureExtractor()
        extractor.extract(samples, head)
        extractor.extract(samples, tail)
        val pair = BeatNetPairAnalysis(
            transitionAnalysis(120.0, 0.7, 148_000).copy(dynamics = tail),
            transitionAnalysis(118.0, 0.7, 350).copy(dynamics = head),
        )
        val plan = requireNotNull(BeatNetAutoMixAnalyzer.makePlan(pair, 180_000))
        assertEquals(0L, plan.incomingStartMs)
        assertTrue(plan.durationMs >= 2_000)
        assertTrue(plan.incomingStartRate > 1f)
    }

    @Test
    fun singleRepeatNeedsBothEdgesAndKeepsTheMiddleOfShortSongs() {
        val analysis = transitionAnalysis(120.0, 0.7, 0)
        val dynamics = TrackDynamics(0).apply { level.fill(0.8f, 20, 140) }
        val track = analysis.copy(dynamics = dynamics)
        val partial = BeatNetPairAnalysis(track, analysis)
        assertNull(BeatNetAutoMixAnalyzer.makePlan(partial, 15_000, singleRepeat = true))
        val loop = requireNotNull(BeatNetAutoMixAnalyzer.makePlan(
            BeatNetPairAnalysis(track, track), 15_000, singleRepeat = true,
        ))
        assertTrue(loop.incomingStartMs in 1_900L..2_100L)
        assertTrue(loop.incomingStartMs + loop.durationMs < loop.outgoingStartMs)
        assertEquals(14_150L, loop.outgoingStartMs + loop.durationMs)
    }

    @Test
    fun spectralCuesFavorLateHandoffForStrongEndingsAndLimitBassOverlap() {
        fun spectrum(startMs: Long, bin: Int): TrackDynamics {
            val magnitudes = DoubleArray(1024)
            magnitudes[bin] = 5.0
            return TrackDynamics(startMs).apply {
                repeat(1600) { frame -> accumulate(frame, magnitudes) }
                normalize()
            }
        }
        val outgoing = transitionAnalysis(120.0, 0.7, 148_000)
        val incoming = transitionAnalysis(120.0, 0.7, 0)
        fun mix(tailBin: Int, headBin: Int) = requireNotNull(BeatNetAutoMixAnalyzer.makePlan(
            BeatNetPairAnalysis(
                outgoing.copy(dynamics = spectrum(148_000, tailBin)),
                incoming.copy(dynamics = spectrum(0, headBin)),
            ),
            180_000,
        ))
        assertTrue(mix(90, 500).handoffFraction > 0.5f)
        assertTrue(mix(500, 90).handoffFraction < 0.5f)
        assertTrue(mix(8, 8).durationMs < mix(8, 500).durationMs)
    }

    @Test
    fun smartMixPreservesTheEndingAndShortensConflictingOverlaps() {
        val tail = TrackDynamics(148_000)
        val head = TrackDynamics(0)
        tail.level.fill(0.8f)
        head.level.fill(0.8f)
        val pair = BeatNetPairAnalysis(
            transitionAnalysis(120.0, 0.7, 148_000).copy(dynamics = tail),
            transitionAnalysis(120.0, 0.7, 0).copy(dynamics = head),
        )
        val blend = requireNotNull(BeatNetAutoMixAnalyzer.makePlan(pair, 180_000))
        assertTrue(blend.durationMs >= 8_000)
        assertEquals(180_000L, blend.outgoingStartMs + blend.durationMs)
        tail.bass.fill(0.7f)
        head.bass.fill(0.7f)
        tail.presence.fill(0.7f)
        head.presence.fill(0.7f)
        val dense = requireNotNull(BeatNetAutoMixAnalyzer.makePlan(pair, 180_000))
        assertTrue(dense.durationMs < blend.durationMs)
        assertEquals(180_000L, dense.outgoingStartMs + dense.durationMs)
        assertEquals(0.5f, transitionBlend(dense.handoffFraction, dense.handoffFraction), 0.0001f)
    }

    @Test
    fun smartMixUsesAudibleEdgesEvenWhenBeatDetectionFails() {
        val tail = TrackDynamics(148_000)
        val head = TrackDynamics(0)
        val outgoing = transitionAnalysis(100.0, 0.01, 148_000).copy(dynamics = tail)
        val incoming = transitionAnalysis(145.0, 0.01, 0).copy(dynamics = head)
        val pair = BeatNetPairAnalysis(outgoing, incoming)
        assertNull(BeatNetAutoMixAnalyzer.makePlan(pair, 180_000))
        tail.level.fill(0.5f, 0, 290)
        head.level.fill(0.5f, 20, 320)
        val natural = requireNotNull(BeatNetAutoMixAnalyzer.makePlan(pair, 180_000))
        assertEquals(1_900L, natural.incomingStartMs)
        assertEquals(177_150L, natural.outgoingStartMs + natural.durationMs)
        assertEquals(1f, natural.incomingStartRate, 0f)
        val partial = requireNotNull(BeatNetAutoMixAnalyzer.makePlan(pair.copy(
            outgoing = outgoing.copy(dynamics = null),
        ), 180_000))
        assertEquals(1_900L, partial.incomingStartMs)
        assertEquals(1_500L, partial.durationMs)
    }

    @Test
    fun smartTransitionShortensAndAvoidsSpeedMatchingWithWeakBeatEvidence() {
        val outgoing = transitionAnalysis(120.0, 0.6, 148_000L)
        val incoming = transitionAnalysis(116.0, 0.6, 0L)
        val stable = requireNotNull(BeatNetAutoMixAnalyzer.makePlan(BeatNetPairAnalysis(outgoing, incoming), 180_000L))
        val weaker = requireNotNull(BeatNetAutoMixAnalyzer.makePlan(
            BeatNetPairAnalysis(outgoing, incoming.copy(confidence = 0.16)),
            180_000L,
        ))
        assertTrue(stable.durationMs > weaker.durationMs)
        assertTrue(stable.incomingStartRate > 1f)
        assertEquals(1f, weaker.incomingStartRate, 0f)
        assertEquals(1f, weaker.outgoingEndRate, 0f)
        assertNull(BeatNetAutoMixAnalyzer.makePlan(
            BeatNetPairAnalysis(outgoing, incoming.copy(confidence = 0.05)),
            180_000L,
        ))
    }

    @Test
    fun smartTransitionKeepsBothPlaybackRatesWithinFivePercent() {
        val outgoing = transitionAnalysis(120.0, 0.6, 148_000L)
        val incoming = transitionAnalysis(126.1, 0.6, 0L)
        val plan = requireNotNull(BeatNetAutoMixAnalyzer.makePlan(BeatNetPairAnalysis(outgoing, incoming), 180_000L))
        assertEquals(1f, plan.outgoingEndRate, 0f)
        assertEquals(1f, plan.incomingStartRate, 0f)
    }

    private fun transitionAnalysis(bpm: Double, confidence: Double, startMs: Long): BeatNetTrackAnalysis {
        val beats = LongArray(60) { index -> startMs + (index * 60_000 / bpm).roundToInt() }
        return BeatNetTrackAnalysis(bpm, confidence, beats, beats.filterIndexed { index, _ -> index % 4 == 0 }.toLongArray())
    }
}

class TransitionEqualizerTest {
    @Test
    fun spectralCutsMapToBoundedVlcBandsWithoutPcmProcessing() {
        val stems = TransitionStems(0, 320)
        stems.masks[10][0] = 0.8f
        stems.masks[10][1] = 0.6f
        stems.masks[10][2] = 0.4f
        stems.masks[10][3] = 0.2f

        val amps = transitionEqualizerAmps(stems, 10, vocalCut = 0.5f, bassCut = 0.25f)

        assertEquals(10, amps.size)
        assertEquals(-2.4988f, amps[0], 0.001f)
        assertTrue(amps[1] < amps[0])
        assertTrue(amps[3] < 0f)
        assertTrue(amps[6] < 0f)
        assertTrue(amps.all { it in -20f..0f })
        assertTrue(transitionEqualizerAmps(null, 0, 0f, 0f).all { it == 0f })
    }
}
