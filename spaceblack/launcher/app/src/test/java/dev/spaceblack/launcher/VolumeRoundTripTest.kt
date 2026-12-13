package dev.spaceblack.launcher

import dev.spaceblack.launcher.system.DeviceControls
import org.junit.Assert.assertEquals
import org.junit.Test

class VolumeRoundTripTest {
    @Test fun eachEchoSpeakerStepSurvivesSliderRoundTrip() {
        for (step in 0..15) {
            val percent = DeviceControls.volumePercent(step, 15)
            assertEquals(step, DeviceControls.volumeStep(percent, 15))
        }
    }
}
