package com.example

import com.example.model.QualityLevel
import com.example.network.QualitySampler
import org.junit.Assert.assertEquals
import org.junit.Test

class QualitySamplerTest {

    private val sampler = QualitySampler()

    @Test
    fun excellent_requires_good_speed() {
        assertEquals(
            QualityLevel.EXCELLENT,
            sampler.calculateQuality(ping = 20.0, jitter = 3.0, download = 120.0, packetLoss = 0.0)
        )
    }

    @Test
    fun quality_caps_at_good_when_speed_unknown() {
        // No honest speed available -> never claim EXCELLENT
        assertEquals(
            QualityLevel.GOOD,
            sampler.calculateQuality(ping = 20.0, jitter = 3.0, download = 0.0, packetLoss = 0.0)
        )
    }

    @Test
    fun fair_when_latency_high() {
        assertEquals(
            QualityLevel.FAIR,
            sampler.calculateQuality(ping = 120.0, jitter = 30.0, download = 20.0, packetLoss = 0.0)
        )
    }

    @Test
    fun poor_on_high_packet_loss() {
        assertEquals(
            QualityLevel.POOR,
            sampler.calculateQuality(ping = 20.0, jitter = 3.0, download = 120.0, packetLoss = 60.0)
        )
    }

    @Test
    fun poor_when_download_slow() {
        assertEquals(
            QualityLevel.POOR,
            sampler.calculateQuality(ping = 20.0, jitter = 3.0, download = 0.8, packetLoss = 0.0)
        )
    }

    @Test
    fun good_when_speed_medium() {
        assertEquals(
            QualityLevel.GOOD,
            sampler.calculateQuality(ping = 60.0, jitter = 10.0, download = 18.0, packetLoss = 0.0)
        )
    }
}
