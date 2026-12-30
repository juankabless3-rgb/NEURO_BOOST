package com.example.audio

import kotlin.math.abs
import kotlin.math.exp
import kotlin.math.log10
import kotlin.math.max
import kotlin.math.pow
import kotlin.math.tanh

/**
 * Independent real-time soft-knee limiter, clipping detector, and automatic peak controller.
 *
 * Processing stages:
 * 1. Automatic peak envelope follower (fast attack, smooth release) computing a safe gain multiplier.
 * 2. Soft-knee hyperbolic-tangent saturation above [kneeFraction] * ceiling to avoid harsh harmonics.
 * 3. Hard ceiling clamp at [ceilingDbfs] guaranteeing output never exceeds safe digital headroom.
 *
 * All buffer operations execute strictly in-place with zero heap allocations.
 */
class ClippingProtector(
    val ceilingDbfs: Float = DspConfig.DEFAULT_CEILING_DBFS,
    private val kneeFraction: Float = 0.72f,
    private val sampleRateHz: Int = DEFAULT_SAMPLE_RATE_HZ,
    attackMs: Float = 1.5f,
    releaseMs: Float = 65.0f,
) {
    val ceilingLinear: Float = dbToLinear(ceilingDbfs).coerceIn(0.1f, 1.0f)
    private val kneeStart: Float = (ceilingLinear * kneeFraction).coerceIn(0.05f, ceilingLinear)
    private val kneeRange: Float = (ceilingLinear - kneeStart).coerceAtLeast(1e-4f)

    private val attackCoeff: Float = computeTimeCoeff(attackMs, sampleRateHz)
    private val releaseCoeff: Float = computeTimeCoeff(releaseMs, sampleRateHz)

    @Volatile
    private var envelopeGain: Float = 1.0f

    @Volatile
    private var totalProcessedFrames: Long = 0L

    @Volatile
    private var totalClippedPrevented: Long = 0L

    @Volatile
    private var totalSaturationEvents: Long = 0L

    @Volatile
    private var peakReductionDb: Float = 0f

    @Volatile
    private var lastInputPeak: Float = 0f

    @Volatile
    private var lastOutputPeak: Float = 0f

    /**
     * Applies automatic peak control + soft-knee limiting + hard ceiling clamping
     * to a single normalized floating-point sample.
     */
    fun processSample(sample: Float, enabled: Boolean = true): Float {
        if (!enabled) return sample

        val magnitude = abs(sample)
        val targetGain = if (magnitude > ceilingLinear && magnitude > 1e-6f) {
            (ceilingLinear / magnitude).coerceIn(0.0f, 1.0f)
        } else {
            1.0f
        }

        val coeff = if (targetGain < envelopeGain) attackCoeff else releaseCoeff
        envelopeGain = coeff * envelopeGain + (1f - coeff) * targetGain

        val scaled = sample * envelopeGain
        val scaledMag = abs(scaled)
        if (scaledMag <= kneeStart) return scaled

        val sign = if (scaled >= 0f) 1f else -1f
        val overshoot = (scaledMag - kneeStart) / kneeRange
        val compressed = kneeStart + kneeRange * tanh(overshoot.toDouble()).toFloat()
        return sign * compressed.coerceAtMost(ceilingLinear)
    }

    /**
     * Applies linear gain and automatic peak/soft-knee limiting in-place to a float PCM buffer.
     * Zero allocations; updates accumulated [LimiterStats].
     */
    fun processFloatWithGain(
        buffer: FloatArray,
        linearGain: Float,
        sampleCount: Int = buffer.size,
        enabled: Boolean = true,
    ): LimiterReport {
        val count = sampleCount.coerceIn(0, buffer.size)
        var inputPeak = 0f
        var outputPeak = 0f
        var prevented = 0
        var saturations = 0
        var maxReductionDb = 0f

        for (i in 0 until count) {
            val raw = buffer[i] * linearGain
            val absRaw = abs(raw)
            if (absRaw > inputPeak) inputPeak = absRaw

            val processed = processSample(raw, enabled = enabled)
            val absOut = abs(processed)
            if (absOut > outputPeak) outputPeak = absOut

            if (enabled) {
                if (absRaw > ceilingLinear) {
                    prevented++
                }
                if (absRaw > kneeStart) {
                    saturations++
                    if (absOut > 1e-6f) {
                        val reductionDb = linearToDb(absRaw / absOut).coerceAtLeast(0f)
                        if (reductionDb > maxReductionDb) maxReductionDb = reductionDb
                    }
                }
            }
            buffer[i] = processed
        }

        recordBlockTelemetry(count, inputPeak, outputPeak, prevented, saturations, maxReductionDb)
        return LimiterReport(
            inputPeakLinear = inputPeak,
            outputPeakLinear = outputPeak,
            clippedSamplesPrevented = prevented,
            saturationEvents = saturations,
            maxGainReductionDb = maxReductionDb,
            currentEnvelopeGain = envelopeGain,
        )
    }

    /**
     * Applies linear gain and automatic peak/soft-knee limiting in-place to a 16-bit PCM buffer.
     * Zero allocations; updates accumulated [LimiterStats].
     */
    fun processPcm16WithGain(
        buffer: ShortArray,
        linearGain: Float,
        sampleCount: Int = buffer.size,
        enabled: Boolean = true,
    ): LimiterReport {
        val count = sampleCount.coerceIn(0, buffer.size)
        var inputPeak = 0f
        var outputPeak = 0f
        var prevented = 0
        var saturations = 0
        var maxReductionDb = 0f
        val fullScale = Short.MAX_VALUE.toFloat()

        for (i in 0 until count) {
            val normalizedIn = (buffer[i] / fullScale) * linearGain
            val absRaw = abs(normalizedIn)
            if (absRaw > inputPeak) inputPeak = absRaw

            val normalizedOut = processSample(normalizedIn, enabled = enabled)
            val absOut = abs(normalizedOut)
            if (absOut > outputPeak) outputPeak = absOut

            if (enabled) {
                if (absRaw > ceilingLinear) {
                    prevented++
                }
                if (absRaw > kneeStart) {
                    saturations++
                    if (absOut > 1e-6f) {
                        val reductionDb = linearToDb(absRaw / absOut).coerceAtLeast(0f)
                        if (reductionDb > maxReductionDb) maxReductionDb = reductionDb
                    }
                }
            }

            buffer[i] = (normalizedOut * fullScale)
                .coerceIn(Short.MIN_VALUE.toFloat(), Short.MAX_VALUE.toFloat())
                .toInt()
                .toShort()
        }

        recordBlockTelemetry(count, inputPeak, outputPeak, prevented, saturations, maxReductionDb)
        return LimiterReport(
            inputPeakLinear = inputPeak,
            outputPeakLinear = outputPeak,
            clippedSamplesPrevented = prevented,
            saturationEvents = saturations,
            maxGainReductionDb = maxReductionDb,
            currentEnvelopeGain = envelopeGain,
        )
    }

    /**
     * Processes a floating-point PCM buffer in-place with zero allocations.
     */
    fun processFloatBuffer(
        buffer: FloatArray,
        sampleCount: Int = buffer.size,
        enabled: Boolean = true,
    ): LimiterReport = processFloatWithGain(
        buffer = buffer,
        linearGain = 1.0f,
        sampleCount = sampleCount,
        enabled = enabled,
    )

    /**
     * Processes a 16-bit signed PCM buffer in-place with zero allocations.
     */
    fun processPcm16Buffer(
        buffer: ShortArray,
        sampleCount: Int = buffer.size,
        enabled: Boolean = true,
    ): LimiterReport = processPcm16WithGain(
        buffer = buffer,
        linearGain = 1.0f,
        sampleCount = sampleCount,
        enabled = enabled,
    )

    /**
     * Returns accumulated telemetry strictly from real processed PCM blocks.
     */
    fun getStats(): LimiterStats = LimiterStats(
        totalProcessedFrames = totalProcessedFrames,
        totalClippedSamplesPrevented = totalClippedPrevented,
        totalSaturationEvents = totalSaturationEvents,
        peakReductionDb = peakReductionDb,
        lastInputPeakLinear = lastInputPeak,
        lastOutputPeakLinear = lastOutputPeak,
    )

    fun resetState() {
        envelopeGain = 1.0f
        totalProcessedFrames = 0L
        totalClippedPrevented = 0L
        totalSaturationEvents = 0L
        peakReductionDb = 0f
        lastInputPeak = 0f
        lastOutputPeak = 0f
    }

    /**
     * Evaluates deterministic headroom and predicted reduction for a configured linear gain
     * against a nominal reference program peak (default -6.0 dBFS).
     * Pure deterministic math — does NOT measure or simulate live audio.
     */
    fun evaluateNominalHeadroom(
        effectiveLinearGain: Float,
        limiterEnabled: Boolean,
        nominalPeakDbfs: Float = -6.0f,
    ): Pair<LimiterStatus, Float> {
        if (!limiterEnabled) {
            return LimiterStatus.BYPASSED to 0f
        }
        val nominalPeakLinear = dbToLinear(nominalPeakDbfs)
        val projectedPeak = nominalPeakLinear * max(effectiveLinearGain, 0f)
        if (projectedPeak <= kneeStart) {
            return LimiterStatus.PROTECTED to 0f
        }
        val overshoot = (projectedPeak - kneeStart) / kneeRange
        val compressed = (kneeStart + kneeRange * tanh(overshoot.toDouble()).toFloat())
            .coerceAtMost(ceilingLinear)
        val reductionDb = linearToDb(projectedPeak / compressed.coerceAtLeast(1e-6f))
            .coerceAtLeast(0f)
        val status = if (projectedPeak > ceilingLinear) {
            LimiterStatus.LIMITING
        } else {
            LimiterStatus.PROTECTED
        }
        return status to reductionDb
    }

    private fun recordBlockTelemetry(
        count: Int,
        inputPeak: Float,
        outputPeak: Float,
        prevented: Int,
        saturations: Int,
        maxReductionDb: Float,
    ) {
        totalProcessedFrames += count.toLong()
        totalClippedPrevented += prevented.toLong()
        totalSaturationEvents += saturations.toLong()
        lastInputPeak = inputPeak
        lastOutputPeak = outputPeak
        if (maxReductionDb > peakReductionDb) {
            peakReductionDb = maxReductionDb
        }
    }

    companion object {
        const val DEFAULT_SAMPLE_RATE_HZ = 48_000

        fun dbToLinear(db: Float): Float = 10.0.pow((db / 20.0)).toFloat()

        fun linearToDb(linear: Float): Float {
            if (linear <= 1e-6f) return -96.0f
            return (20.0 * log10(linear.toDouble())).toFloat()
        }

        private fun computeTimeCoeff(timeMs: Float, sampleRateHz: Int): Float {
            if (timeMs <= 0f || sampleRateHz <= 0) return 0f
            val samples = (timeMs / 1000.0) * sampleRateHz
            return exp(-1.0 / samples).toFloat().coerceIn(0f, 0.9999f)
        }
    }
}
