package com.example.androidreal_timestockwatchlist.data

import com.example.androidreal_timestockwatchlist.data.remote.websocket.ReconnectPolicy
import org.junit.Assert.assertEquals
import org.junit.Test

class ReconnectPolicyTest {
    @Test
    fun `delay doubles per attempt`() {
        val policy = ReconnectPolicy(baseDelayMillis = 1_000, maxDelayMillis = 30_000)
        assertEquals(listOf(1_000L, 2_000L, 4_000L, 8_000L, 16_000L), (1..5).map(policy::delayFor))
    }

    @Test
    fun `delay is capped`() {
        val policy = ReconnectPolicy(baseDelayMillis = 1_000, maxDelayMillis = 30_000)
        assertEquals(30_000L, policy.delayFor(6))
        assertEquals(30_000L, policy.delayFor(1_000))
    }

    @Test
    fun `non positive attempts fall back to the base delay`() {
        assertEquals(1_000L, ReconnectPolicy().delayFor(0))
    }
}
