package com.example.androidreal_timestockwatchlist.data

import com.example.androidreal_timestockwatchlist.data.repository.StockRepositoryImpl
import com.example.androidreal_timestockwatchlist.domain.model.ConnectionError
import com.example.androidreal_timestockwatchlist.domain.model.ConnectionState
import com.example.androidreal_timestockwatchlist.domain.model.DataMode
import com.example.androidreal_timestockwatchlist.domain.model.PriceDirection
import com.example.androidreal_timestockwatchlist.domain.model.QuoteSnapshot
import com.example.androidreal_timestockwatchlist.testutil.FakeDataSource
import com.example.androidreal_timestockwatchlist.testutil.FakeSnapshotSource
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class StockRepositoryImplTest {

    private val live = FakeDataSource()
    private val demo = FakeDataSource()

    private val defaultSymbols = setOf("AAPL", "MSFT", "NVDA", "AMZN", "GOOGL", "TSLA", "META", "NFLX")

    private fun TestScope.repository(
        mode: DataMode = DataMode.DEMO,
        liveConfigured: Boolean = true,
        snapshots: Map<String, QuoteSnapshot> = emptyMap(),
    ) = StockRepositoryImpl(live, demo, FakeSnapshotSource(snapshots), liveConfigured, backgroundScope, mode)

    private fun TestScope.start(repo: StockRepositoryImpl): Job =
        backgroundScope.launch { repo.maintainConnection() }.also { runCurrent() }

    @Test
    fun `connects the active source and subscribes the whole watchlist`() = runTest {
        val repo = repository()
        start(repo)
        assertEquals(1, demo.connectCount)
        assertEquals(defaultSymbols, demo.subscribed)
        assertEquals(0, live.connectCount)
        assertEquals(ConnectionState.Connected, repo.connectionState.value)
    }

    @Test
    fun `second maintainConnection call does not open a second connection`() = runTest {
        val repo = repository()
        start(repo)
        start(repo)
        assertEquals(1, demo.connectCount)
    }

    @Test
    fun `price increase and decrease set the direction`() = runTest {
        val repo = repository()
        start(repo)
        val aapl = repo.observeQuote("AAPL")
        val base = aapl.value.price

        demo.emit("AAPL", base + 1); runCurrent()
        assertEquals(PriceDirection.UP, aapl.value.direction)
        demo.emit("AAPL", base - 1); runCurrent()
        assertEquals(PriceDirection.DOWN, aapl.value.direction)
        demo.emit("AAPL", base + 0.5); runCurrent()
        assertEquals(PriceDirection.UP, aapl.value.direction)
        assertEquals(3L, aapl.value.tick)
    }

    @Test
    fun `unchanged price does not bump the tick`() = runTest {
        val repo = repository()
        start(repo)
        val aapl = repo.observeQuote("AAPL")
        demo.emit("AAPL", aapl.value.price); runCurrent()
        assertEquals(0L, aapl.value.tick)
        assertEquals(PriceDirection.NONE, aapl.value.direction)
    }

    @Test
    fun `updates for one symbol leave other symbols untouched`() = runTest {
        val repo = repository()
        start(repo)
        val msftBefore = repo.observeQuote("MSFT").value
        demo.emit("AAPL", 300.0); runCurrent()
        assertEquals(msftBefore, repo.observeQuote("MSFT").value)
    }

    @Test
    fun `rapid updates leave consistent final state`() = runTest {
        val repo = repository()
        start(repo)
        val aapl = repo.observeQuote("AAPL")
        for (i in 1..500) demo.emit("AAPL", 100.0 + i)
        runCurrent()
        assertEquals(600.0, aapl.value.price, 0.0)
        assertEquals(PriceDirection.UP, aapl.value.direction)
        assertEquals(500L, aapl.value.tick)
        assertEquals(600.0, aapl.value.dayHigh, 0.0)
        assertTrue(aapl.value.history.size <= 60)
    }

    @Test
    fun `rapid direction flips end with the direction of the last move`() = runTest {
        val repo = repository()
        start(repo)
        val aapl = repo.observeQuote("AAPL")
        val base = aapl.value.price
        repeat(101) { demo.emit("AAPL", if (it % 2 == 0) base + 1 else base - 1) }
        runCurrent()
        // Last emitted (index 100) is base + 1, previous was base - 1.
        assertEquals(PriceDirection.UP, aapl.value.direction)
    }

    @Test
    fun `live mode shows sample data until the first real price then rebases`() = runTest {
        val repo = repository(DataMode.LIVE)
        start(repo)
        val aapl = repo.observeQuote("AAPL")
        assertTrue(aapl.value.isSample)

        live.emit("AAPL", 250.0); runCurrent()
        assertFalse(aapl.value.isSample)
        assertEquals(0.0, aapl.value.changePercent, 0.0)
        assertEquals(PriceDirection.NONE, aapl.value.direction)

        live.emit("AAPL", 251.0); runCurrent()
        assertEquals(PriceDirection.UP, aapl.value.direction)
        assertEquals(1.0, aapl.value.change, 1e-9)
    }

    @Test
    fun `live snapshot provides previous close`() = runTest {
        val snapshot = QuoteSnapshot("AAPL", current = 200.0, previousClose = 198.0, open = 199.0, high = 201.0, low = 197.0)
        val repo = repository(DataMode.LIVE, snapshots = mapOf("AAPL" to snapshot))
        start(repo)
        val aapl = repo.observeQuote("AAPL").value
        assertFalse(aapl.isSample)
        assertEquals(198.0, aapl.previousClose, 0.0)
        assertEquals(200.0, aapl.price, 0.0)
        assertEquals(100.0 * 2.0 / 198.0, aapl.changePercent, 1e-9)
    }

    @Test
    fun `demo prices never show up in live mode and vice versa`() = runTest {
        val repo = repository(DataMode.DEMO)
        start(repo)
        demo.emit("AAPL", 999.0); runCurrent()
        assertEquals(999.0, repo.observeQuote("AAPL").value.price, 0.0)

        repo.setMode(DataMode.LIVE); runCurrent()
        assertEquals(1, demo.disconnectCount)
        assertEquals(1, live.connectCount)
        assertTrue(repo.observeQuote("AAPL").value.isSample)
        assertTrue(repo.observeQuote("AAPL").value.price != 999.0)

        demo.emit("AAPL", 123.0); runCurrent()
        assertTrue(repo.observeQuote("AAPL").value.price != 123.0)
    }

    @Test
    fun `live failure is surfaced and never silently falls back to demo`() = runTest {
        val repo = repository(DataMode.LIVE)
        start(repo)
        live.state.value = ConnectionState.Error(ConnectionError.InvalidApiKey); runCurrent()
        assertEquals(DataMode.LIVE, repo.mode.value)
        assertEquals(ConnectionState.Error(ConnectionError.InvalidApiKey), repo.connectionState.value)
        assertEquals(0, demo.connectCount)
    }

    @Test
    fun `adding and removing stocks updates subscriptions`() = runTest {
        val repo = repository()
        start(repo)
        repo.removeFromWatchlist("AAPL"); runCurrent()
        assertFalse("AAPL" in demo.subscribed)
        assertEquals(7, repo.watchlist.value.size)

        repo.addToWatchlist("AMD"); runCurrent()
        repo.addToWatchlist("AMD"); runCurrent()
        assertTrue("AMD" in demo.subscribed)
        assertEquals(8, repo.watchlist.value.size)

        repo.addToWatchlist("NOT_IN_CATALOG"); runCurrent()
        assertEquals(8, repo.watchlist.value.size)
    }

    @Test
    fun `cancelling maintainConnection disconnects the source`() = runTest {
        val repo = repository()
        val job = start(repo)
        job.cancel(); runCurrent()
        assertEquals(1, demo.disconnectCount)
        assertEquals(ConnectionState.Disconnected, repo.connectionState.value)
    }

    @Test
    fun `reconnecting after a stop keeps accumulated quotes`() = runTest {
        val repo = repository()
        val job = start(repo)
        demo.emit("AAPL", 321.0); runCurrent()
        job.cancel(); runCurrent()
        start(repo)
        assertEquals(2, demo.connectCount)
        assertEquals(321.0, repo.observeQuote("AAPL").value.price, 0.0)
    }
}
