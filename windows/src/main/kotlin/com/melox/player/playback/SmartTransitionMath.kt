package com.melox.player.playback

import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.log10
import kotlin.math.sin

internal fun SmartAutoMixPlan.remainingOverlapMs(positionMs: Long, speed: Float): Long {
    val elapsed = (positionMs - outgoingStartMs).coerceAtLeast(0)
    val remaining = durationMs - elapsed * 2.0 / (1.0 + outgoingEndRate)
    return (remaining / speed).toLong().coerceAtLeast(0L)
}

internal fun mixEnvelope(progress: Float, handoff: Float, style: TransitionStyle): Float {
    val blend = transitionBlend(progress, handoff)
    return when (style) {
        TransitionStyle.VOCAL -> transitionBlend(blend, 0.5f)
        TransitionStyle.RELEASE -> (blend + progress) * 0.5f
        else -> blend
    }
}

internal fun bassExchange(blend: Float): Float =
    transitionBlend(((blend - 0.3f) / 0.4f).coerceIn(0f, 1f), 0.5f)

internal fun correctedMixRate(rate: Float, driftMs: Float, progress: Float): Float {
    if (abs(driftMs) < 20f || abs(driftMs) > 180f) return rate
    val correction = (driftMs / 4_000f).coerceIn(-0.008f, 0.008f)
    return (rate + correction * 4 * progress * (1 - progress)).coerceIn(0.95f, 1.05f)
}

internal fun smartOverlapDurationMs(
    plan: SmartAutoMixPlan?,
    positionMs: Long,
    durationMs: Long,
    speed: Float,
    analysisPending: Boolean,
    singleRepeat: Boolean,
): Long? {
    val available = ((durationMs - positionMs) / speed).toLong()
    if (available < 250L) return null
    if (plan == null) {
        if (singleRepeat || analysisPending && available > 900L) return null
        return minOf(2_000L, durationMs / 3, available)
    }
    val overlap = plan.remainingOverlapMs(positionMs, speed)
    if (overlap >= 250L) return overlap
    if (singleRepeat) return null
    return minOf((plan.durationMs / speed).toLong(), available)
}

internal fun transitionProgress(
    positionDelta: Long,
    durationMs: Long,
    baseSpeed: Float,
    startRate: Float,
    endRate: Float,
): Float {
    val consumed = (positionDelta / (durationMs * baseSpeed)).coerceAtLeast(0f)
    if (startRate == endRate) return (consumed / startRate).coerceAtMost(1f)
    if (consumed >= (startRate + endRate) / 2f) return 1f
    var low = 0f
    var high = 1f
    repeat(12) {
        val midpoint = (low + high) / 2f
        val integrated = startRate * midpoint +
            (endRate - startRate) * midpoint * midpoint * midpoint * (1f - midpoint / 2f)
        if (integrated < consumed) low = midpoint else high = midpoint
    }
    return (low + high) / 2f
}

internal fun transitionGains(progress: Float, handoff: Float, style: TransitionStyle): Pair<Float, Float> {
    val blend = mixEnvelope(progress, handoff, style)
    val angle = blend * PI / 2
    return if (style == TransitionStyle.MATCHED_LOOP) {
        1f - blend to blend
    } else {
        cos(angle).toFloat() to sin(angle).toFloat()
    }
}

internal fun transitionEqualizerAmps(
    stems: TransitionStems?,
    windowIndex: Int,
    vocalCut: Float,
    bassCut: Float,
): FloatArray {
    val mask = stems?.masks?.getOrNull(windowIndex)
    val vocal0 = (mask?.get(0) ?: 0f) * vocalCut
    val vocal1 = (mask?.get(1) ?: 0f) * vocalCut
    val vocal2 = (mask?.get(2) ?: 0f) * vocalCut
    val vocal3 = (mask?.get(3) ?: 0f) * vocalCut
    val cuts = floatArrayOf(
        bassCut,
        maxOf(bassCut, vocal0),
        vocal0,
        vocal1,
        vocal1,
        vocal2,
        vocal3,
        vocal3,
        vocal3,
        vocal3,
    )
    return FloatArray(cuts.size) { index ->
        val remaining = 1.0 - cuts[index].coerceIn(0f, 1f)
        (20.0 * log10(remaining.coerceAtLeast(0.01))).toFloat().coerceIn(-20f, 0f)
    }
}
