package com.example.audio

/**
 * Independent DSP engine contract decoupled from Android UI and Compose state.
 * Ready to sit in front of real-time AudioTrack / AudioRecord / AudioEffect sessions.
 */
interface DspEngine {
    fun evaluate(config: DspConfig): DspMetrics

    fun processFloatBuffer(
        samples: FloatArray,
        config: DspConfig,
        sampleCount: Int = samples.size,
    ): LimiterReport

    fun processPcm16Buffer(
        samples: ShortArray,
        config: DspConfig,
        sampleCount: Int = samples.size,
    ): LimiterReport

    fun getLimiterStats(): LimiterStats

    fun resetLimiterStats()
}

/**
 * Default NEUROBOOST pure-Kotlin DSP implementation.
 *
 * Exact Phase 6 gain law:
 * - Volume (0..100%): linear amplitude 0.00x .. 1.00x
 * - Boost (0..200%): linear voltage multiplier boostPercent / 100f
 *   - 0%   -> 0.00x (muted boost stage)
 *   - 50%  -> 0.50x (-6.02 dB)
 *   - 100% -> 1.00x (0.00 dB, unity gain)
 *   - 150% -> 1.50x (+3.52 dB)
 *   - 200% -> 2.00x (+6.02 dB, 2x gain)
 *
 * Both float and 16-bit PCM processing paths run in-place without allocating temporary arrays.
 */
class NeuroBoostDspEngine(
    private val clippingProtector: ClippingProtector = ClippingProtector(),
) : DspEngine {

    override fun evaluate(config: DspConfig): DspMetrics {
        val clampedVolume = config.volumePercent.coerceIn(
            DspConfig.MIN_VOLUME_PERCENT,
            DspConfig.MAX_VOLUME_PERCENT,
        )
        val clampedBoost = config.boostPercent.coerceIn(
            DspConfig.MIN_BOOST_PERCENT,
            DspConfig.MAX_BOOST_PERCENT,
        )

        val masterLinear = clampedVolume / 100f
        val boostLinear = computeBoostLinearGain(clampedBoost)
        val boostDb = ClippingProtector.linearToDb(boostLinear)
        val totalLinear = masterLinear * boostLinear
        val totalDb = ClippingProtector.linearToDb(totalLinear)

        val (limiterStatus, predictedReductionDb) = clippingProtector.evaluateNominalHeadroom(
            effectiveLinearGain = totalLinear,
            limiterEnabled = config.limiterEnabled,
        )

        val headroomDb = if (boostLinear <= 1e-6f) {
            clippingProtector.ceilingDbfs
        } else {
            clippingProtector.ceilingDbfs - boostDb
        }

        return DspMetrics(
            masterGainLinear = masterLinear,
            boostGainLinear = boostLinear,
            boostGainDb = boostDb,
            totalGainLinear = totalLinear,
            totalGainDb = totalDb,
            ceilingDbfs = clippingProtector.ceilingDbfs,
            headroomDb = headroomDb,
            predictedReductionDb = predictedReductionDb,
            limiterStatus = limiterStatus,
        )
    }

    override fun processFloatBuffer(
        samples: FloatArray,
        config: DspConfig,
        sampleCount: Int,
    ): LimiterReport {
        val metrics = evaluate(config)
        return clippingProtector.processFloatWithGain(
            buffer = samples,
            linearGain = metrics.totalGainLinear,
            sampleCount = sampleCount,
            enabled = config.limiterEnabled,
        )
    }

    override fun processPcm16Buffer(
        samples: ShortArray,
        config: DspConfig,
        sampleCount: Int,
    ): LimiterReport {
        val metrics = evaluate(config)
        return clippingProtector.processPcm16WithGain(
            buffer = samples,
            linearGain = metrics.totalGainLinear,
            sampleCount = sampleCount,
            enabled = config.limiterEnabled,
        )
    }

    override fun getLimiterStats(): LimiterStats = clippingProtector.getStats()

    override fun resetLimiterStats() {
        clippingProtector.resetState()
    }

    companion object {
        /**
         * Phase 6 exact linear boost gain law:
         * 0% -> 0.0f, 100% -> 1.0f (unity), 200% -> 2.0f (2x).
         */
        fun computeBoostLinearGain(boostPercent: Int): Float =
            boostPercent.coerceIn(
                DspConfig.MIN_BOOST_PERCENT,
                DspConfig.MAX_BOOST_PERCENT,
            ) / 100f

        /**
         * Converts positive DSP boost gain (dB above unity) to Android LoudnessEnhancer millibels.
         * Values <= 0 dB return 0 mB because LoudnessEnhancer only boosts above unity.
         */
        fun dbToMillibels(db: Float): Int = if (db <= 0f) 0 else (db * 100f).toInt()
    }
}
