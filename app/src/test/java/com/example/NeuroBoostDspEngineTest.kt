package com.example

import com.example.audio.ClippingProtector
import com.example.audio.DspConfig
import com.example.audio.LimiterStatus
import com.example.audio.NeuroBoostDspEngine
import kotlin.math.abs
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class NeuroBoostDspEngineTest {

    private val protector = ClippingProtector(ceilingDbfs = -0.5f)
    private val engine = NeuroBoostDspEngine(clippingProtector = protector)

    @Test
    fun phase6BoostGainLawMatchesZeroUnityAndDouble() {
        val zero = engine.evaluate(DspConfig(volumePercent = 100, boostPercent = 0))
        assertEquals(0.0f, zero.boostGainLinear, 0.001f)
        assertEquals(0.0f, zero.totalGainLinear, 0.001f)

        val half = engine.evaluate(DspConfig(volumePercent = 100, boostPercent = 50))
        assertEquals(0.5f, half.boostGainLinear, 0.001f)
        assertEquals(-6.02f, half.boostGainDb, 0.05f)

        val unity = engine.evaluate(DspConfig(volumePercent = 100, boostPercent = 100))
        assertEquals(1.0f, unity.boostGainLinear, 0.001f)
        assertEquals(0.0f, unity.boostGainDb, 0.02f)

        val max = engine.evaluate(DspConfig(volumePercent = 100, boostPercent = 200))
        assertEquals(2.0f, max.boostGainLinear, 0.001f)
        assertEquals(6.02f, max.boostGainDb, 0.05f)
    }

    @Test
    fun clippingProtectorClampsOverdrivenFloatSamplesAndRecordsStats() {
        engine.resetLimiterStats()
        val samples = floatArrayOf(-0.9f, -0.7f, 0.0f, 0.7f, 0.9f)
        val config = DspConfig(volumePercent = 100, boostPercent = 200, limiterEnabled = true)

        val report = engine.processFloatBuffer(samples, config)
        val stats = engine.getLimiterStats()

        assertTrue(report.clippedSamplesPrevented > 0)
        assertTrue(report.saturationEvents > 0)
        assertTrue(report.outputPeakLinear <= protector.ceilingLinear + 1e-4f)
        assertEquals(samples.size.toLong(), stats.totalProcessedFrames)
        assertEquals(report.clippedSamplesPrevented.toLong(), stats.totalClippedSamplesPrevented)
        samples.forEach { sample ->
            assertTrue(abs(sample) <= protector.ceilingLinear + 1e-4f)
        }
    }

    @Test
    fun pcm16InPlaceProcessingPreventsOverflowAndUpdatesStats() {
        engine.resetLimiterStats()
        val buffer = shortArrayOf(-26000, -18000, 0, 18000, 26000)
        val config = DspConfig(volumePercent = 100, boostPercent = 200, limiterEnabled = true)

        val report = engine.processPcm16Buffer(buffer, config)
        val stats = engine.getLimiterStats()
        val maxAllowed = (protector.ceilingLinear * Short.MAX_VALUE).toInt() + 2

        assertTrue(report.clippedSamplesPrevented > 0)
        assertEquals(buffer.size.toLong(), stats.totalProcessedFrames)
        assertEquals(report.clippedSamplesPrevented.toLong(), stats.totalClippedSamplesPrevented)
        buffer.forEach { sample ->
            assertTrue(abs(sample.toInt()) <= maxAllowed)
        }

        engine.resetLimiterStats()
        assertEquals(0L, engine.getLimiterStats().totalProcessedFrames)
        assertEquals(0L, engine.getLimiterStats().totalClippedSamplesPrevented)
    }

    @Test
    fun limiterStatusReflectsProtectedLimitingAndBypassed() {
        val safe = engine.evaluate(DspConfig(volumePercent = 80, boostPercent = 100, limiterEnabled = true))
        assertEquals(LimiterStatus.PROTECTED, safe.limiterStatus)

        val hot = engine.evaluate(DspConfig(volumePercent = 100, boostPercent = 200, limiterEnabled = true))
        assertEquals(LimiterStatus.LIMITING, hot.limiterStatus)
        assertTrue(hot.predictedReductionDb > 0f)

        val bypassed = engine.evaluate(DspConfig(volumePercent = 100, boostPercent = 200, limiterEnabled = false))
        assertEquals(LimiterStatus.BYPASSED, bypassed.limiterStatus)
    }

    @Test
    fun volumeZeroProducesZeroTotalLinearGain() {
        val muted = engine.evaluate(DspConfig(volumePercent = 0, boostPercent = 200))
        assertEquals(0.0f, muted.masterGainLinear, 0.0001f)
        assertEquals(0.0f, muted.totalGainLinear, 0.0001f)
        assertEquals(LimiterStatus.PROTECTED, muted.limiterStatus)
    }
}
