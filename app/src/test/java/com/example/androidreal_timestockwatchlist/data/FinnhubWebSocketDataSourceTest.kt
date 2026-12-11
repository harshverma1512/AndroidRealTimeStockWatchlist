package com.example.androidreal_timestockwatchlist.data

import com.example.androidreal_timestockwatchlist.data.remote.websocket.FinnhubWebSocketDataSource
import com.example.androidreal_timestockwatchlist.domain.model.ConnectionError
import com.example.androidreal_timestockwatchlist.domain.model.ConnectionState
import com.example.androidreal_timestockwatchlist.domain.model.StockPriceUpdate
import com.example.androidreal_timestockwatchlist.testutil.FakeNetworkMonitor
import com.example.androidreal_timestockwatchlist.testutil.FakeWebSocketFactory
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
class FinnhubWebSocketDataSourceTest {

    private val factory = FakeWebSocketFactory()
    private val network = FakeNetworkMonitor()

    private fun TestScope.source(apiKey: String = "test-key") =
        FinnhubWebSocketDataSource(factory, apiKey, backgroundScope, network)

    private val tradeJson = """{"data":[{"p":189.5,"s":"AAPL","t":1700000000000,"v":10}],"type":"trade"}"""

    @Test
    fun `connect is idempotent and opens exactly one socket`() = runTest {
        val source = source()
        source.connect(); runCurrent()
        source.connect(); runCurrent()
        assertEquals(1, factory.sockets.size)
        assertEquals(ConnectionState.Connecting, source.connectionState.value)
    }

    @Test
    fun `socket url targets finnhub with the token`() = runTest {
        source().connect(); runCurrent()
        val url = factory.sockets[0].request().url
        assertEquals("ws.finnhub.io", url.host)
        assertEquals("test-key", url.queryParameter("token"))
    }

    @Test
    fun `missing api key reports an error and never opens a socket`() = runTest {
        val source = source(apiKey = "")
        source.connect(); runCurrent()
        assertEquals(ConnectionState.Error(ConnectionError.MissingApiKey), source.connectionState.value)
        assertTrue(factory.sockets.isEmpty())
    }

    @Test
    fun `open marks connected and sends subscriptions for requested symbols`() = runTest {
        val source = source()
        source.subscribe(listOf("aapl", "MSFT"))
        source.connect(); runCurrent()
        factory.open(0)
        assertEquals(ConnectionState.Connected, source.connectionState.value)
        assertEquals(
            setOf("""{"type":"subscribe","symbol":"AAPL"}""", """{"type":"subscribe","symbol":"MSFT"}"""),
            factory.sockets[0].sent.toSet(),
        )
    }

    @Test
    fun `subscribe and unsubscribe while connected send messages`() = runTest {
        val source = source()
        source.connect(); runCurrent(); factory.open(0)
        source.subscribe(listOf("NVDA"))
        source.subscribe(listOf("NVDA")) // duplicate: no second message
        source.unsubscribe(listOf("NVDA"))
        assertEquals(
            listOf("""{"type":"subscribe","symbol":"NVDA"}""", """{"type":"unsubscribe","symbol":"NVDA"}"""),
            factory.sockets[0].sent,
        )
    }

    @Test
    fun `trade messages become price updates and garbage is ignored`() = runTest {
        val source = source()
        val received = mutableListOf<StockPriceUpdate>()
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { source.priceUpdates.collect { received += it } }
        source.connect(); runCurrent(); factory.open(0)

        factory.message(0, "garbage{")
        factory.message(0, """{"type":"ping"}""")
        factory.message(0, tradeJson)
        runCurrent()

        assertEquals(1, received.size)
        assertEquals("AAPL", received[0].symbol)
        assertEquals(189.5, received[0].price, 0.0)
        assertEquals(ConnectionState.Connected, source.connectionState.value)
    }

    @Test
    fun `failure triggers reconnect with exponential backoff`() = runTest {
        val source = source()
        source.connect(); runCurrent()

        factory.fail(0); runCurrent()
        assertEquals(ConnectionState.Reconnecting(1, 1_000, ConnectionError.ConnectionLost), source.connectionState.value)
        assertEquals(1, factory.sockets.size)

        advanceTimeBy(999); runCurrent()
        assertEquals(1, factory.sockets.size)
        advanceTimeBy(1); runCurrent()
        assertEquals(2, factory.sockets.size)

        factory.fail(1); runCurrent()
        assertEquals(ConnectionState.Reconnecting(2, 2_000, ConnectionError.ConnectionLost), source.connectionState.value)
        advanceTimeBy(2_000); runCurrent()
        assertEquals(3, factory.sockets.size)

        factory.fail(2); runCurrent()
        assertEquals(ConnectionState.Reconnecting(3, 4_000, ConnectionError.ConnectionLost), source.connectionState.value)
    }

    @Test
    fun `successful connection resets the backoff and resubscribes after reconnect`() = runTest {
        val source = source()
        source.subscribe(listOf("AAPL"))
        source.connect(); runCurrent()
        factory.fail(0); runCurrent()
        advanceTimeBy(1_000); runCurrent()
        factory.open(1)
        assertEquals(ConnectionState.Connected, source.connectionState.value)
        assertTrue(factory.sockets[1].sent.contains("""{"type":"subscribe","symbol":"AAPL"}"""))

        factory.serverClose(1); runCurrent()
        assertEquals(ConnectionState.Reconnecting(1, 1_000, ConnectionError.ConnectionLost), source.connectionState.value)
    }

    @Test
    fun `http 401 is a terminal invalid key error and is not retried`() = runTest {
        val source = source()
        source.connect(); runCurrent()
        factory.fail(0, httpCode = 401); runCurrent()
        advanceTimeBy(120_000); runCurrent()
        assertEquals(ConnectionState.Error(ConnectionError.InvalidApiKey), source.connectionState.value)
        assertEquals(1, factory.sockets.size)
    }

    @Test
    fun `provider auth error message is terminal`() = runTest {
        val source = source()
        source.connect(); runCurrent(); factory.open(0)
        factory.message(0, """{"msg":"Invalid API key","type":"error"}""")
        runCurrent()
        assertEquals(ConnectionState.Error(ConnectionError.InvalidApiKey), source.connectionState.value)
    }

    @Test
    fun `rate limit is retried`() = runTest {
        val source = source()
        source.connect(); runCurrent()
        factory.fail(0, httpCode = 429); runCurrent()
        assertEquals(ConnectionState.Reconnecting(1, 1_000, ConnectionError.RateLimited), source.connectionState.value)
    }

    @Test
    fun `offline start waits for the network instead of connecting`() = runTest {
        network.online.value = false
        val source = source()
        source.connect(); runCurrent()
        assertEquals(ConnectionState.Error(ConnectionError.NetworkUnavailable), source.connectionState.value)
        assertTrue(factory.sockets.isEmpty())

        network.online.value = true; runCurrent()
        assertEquals(1, factory.sockets.size)
        assertEquals(ConnectionState.Connecting, source.connectionState.value)
    }

    @Test
    fun `losing the network ends the session immediately`() = runTest {
        val source = source()
        source.connect(); runCurrent(); factory.open(0)
        network.online.value = false; runCurrent()
        assertEquals(ConnectionState.Error(ConnectionError.NetworkUnavailable), source.connectionState.value)
        assertTrue(factory.sockets[0].closeCalled)

        network.online.value = true; runCurrent()
        assertEquals(2, factory.sockets.size)
    }

    @Test
    fun `disconnect unsubscribes closes the socket and cancels pending reconnects`() = runTest {
        val source = source()
        source.subscribe(listOf("AAPL"))
        source.connect(); runCurrent(); factory.open(0)
        source.disconnect()

        val socket = factory.sockets[0]
        assertTrue(socket.sent.contains("""{"type":"unsubscribe","symbol":"AAPL"}"""))
        assertTrue(socket.closeCalled)
        assertTrue(socket.cancelCalled)
        assertEquals(ConnectionState.Disconnected, source.connectionState.value)

        advanceTimeBy(60_000); runCurrent()
        assertEquals(1, factory.sockets.size)
    }

    @Test
    fun `disconnect during a reconnect delay stops the loop`() = runTest {
        val source = source()
        source.connect(); runCurrent()
        factory.fail(0); runCurrent()
        source.disconnect()
        advanceTimeBy(60_000); runCurrent()
        assertEquals(1, factory.sockets.size)
        assertEquals(ConnectionState.Disconnected, source.connectionState.value)
    }

    @Test
    fun `can connect again after disconnect`() = runTest {
        val source = source()
        source.connect(); runCurrent()
        source.disconnect()
        source.connect(); runCurrent()
        assertEquals(2, factory.sockets.size)
    }
}
