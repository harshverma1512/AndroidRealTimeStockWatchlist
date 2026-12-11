package com.example.androidreal_timestockwatchlist.data

import com.example.androidreal_timestockwatchlist.data.remote.websocket.DemoPriceDataSource
import com.example.androidreal_timestockwatchlist.domain.model.ConnectionState
import com.example.androidreal_timestockwatchlist.domain.model.StockPriceUpdate
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class DemoPriceDataSourceTest {

    private fun TestScope.newSource(seed: Long = 7L) =
        DemoPriceDataSource(backgroundScope, basePriceOf = { 100.0 }, tickIntervalMillis = 100L, seed = seed, clock = { 0L })

    private suspend fun TestScope.collectTicks(source: DemoPriceDataSource, ticks: Int): List<StockPriceUpdate> {
        val received = mutableListOf<StockPriceUpdate>()
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { source.priceUpdates.collect { received += it } }
        source.subscribe(listOf("AAA", "BBB"))
        source.connect(); runCurrent()
        advanceTimeBy(100L * ticks); runCurrent()
        source.disconnect()
        return received
    }

    @Test
    fun `same seed produces the same sequence`() = runTest {
        val first = collectTicks(newSource(), 50)
        val second = collectTicks(newSource(), 50)
        assertTrue(first.isNotEmpty())
        assertEquals(first, second)
    }

    @Test
    fun `different seeds produce different sequences`() = runTest {
        assertTrue(collectTicks(newSource(1), 50) != collectTicks(newSource(2), 50))
    }

    @Test
    fun `emits only for subscribed symbols and keeps prices positive`() = runTest {
        val updates = collectTicks(newSource(), 100)
        assertEquals(setOf("AAA", "BBB"), updates.map { it.symbol }.toSet())
        assertTrue(updates.all { it.price > 0.0 })
    }

    @Test
    fun `connection state follows lifecycle`() = runTest {
        val source = newSource()
        assertEquals(ConnectionState.Disconnected, source.connectionState.value)
        source.connect(); runCurrent()
        assertEquals(ConnectionState.Connected, source.connectionState.value)
        source.disconnect()
        assertEquals(ConnectionState.Disconnected, source.connectionState.value)
    }
}

