package com.example.audio

import org.junit.Assert.assertEquals
import org.junit.Test

class NeuroBoostDspEngineGainTest {

    @Test
    fun boostGainUsesExpectedLinearScale() {
        assertEquals(0.0f, NeuroBoostDspEngine.computeBoostLinearGain(0), 0.0001f)
        assertEquals(1.0f, NeuroBoostDspEngine.computeBoostLinearGain(100), 0.0001f)
        assertEquals(1.5f, NeuroBoostDspEngine.computeBoostLinearGain(150), 0.0001f)
        assertEquals(2.0f, NeuroBoostDspEngine.computeBoostLinearGain(200), 0.0001f)
    }

    @Test
    fun boostGainIsClampedToSupportedRange() {
        assertEquals(0.0f, NeuroBoostDspEngine.computeBoostLinearGain(-20), 0.0001f)
        assertEquals(2.0f, NeuroBoostDspEngine.computeBoostLinearGain(250), 0.0001f)
    }

    @Test
    fun positiveDbConvertsToMillibelsWithoutTenfoldScaling() {
        assertEquals(0, NeuroBoostDspEngine.dbToMillibels(0.0f))
        assertEquals(352, NeuroBoostDspEngine.dbToMillibels(3.52f))
        assertEquals(602, NeuroBoostDspEngine.dbToMillibels(6.02f))
    }
}
