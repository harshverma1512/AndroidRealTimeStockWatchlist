package com.example.androidreal_timestockwatchlist.testutil

import com.example.androidreal_timestockwatchlist.data.network.NetworkMonitor
import com.example.androidreal_timestockwatchlist.domain.model.ConnectionState
import com.example.androidreal_timestockwatchlist.domain.model.QuoteSnapshot
import com.example.androidreal_timestockwatchlist.domain.model.StockPriceUpdate
import com.example.androidreal_timestockwatchlist.domain.repository.QuoteSnapshotSource
import com.example.androidreal_timestockwatchlist.domain.repository.StockPriceDataSource
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import okhttp3.Protocol
import okhttp3.Request
import okhttp3.Response
import okhttp3.WebSocket
import okhttp3.WebSocketListener
import okio.ByteString

class FakeDataSource : StockPriceDataSource {
    val updates = MutableSharedFlow<StockPriceUpdate>(extraBufferCapacity = 8192)
    override val priceUpdates: Flow<StockPriceUpdate> = updates
    val state = MutableStateFlow<ConnectionState>(ConnectionState.Disconnected)
    override val connectionState: StateFlow<ConnectionState> = state

    var connectCount = 0
    var disconnectCount = 0
    val subscribed = linkedSetOf<String>()
    val unsubscribedCalls = mutableListOf<List<String>>()

    override suspend fun connect() {
        connectCount++
        state.value = ConnectionState.Connected
    }

    override suspend fun disconnect() {
        disconnectCount++
        state.value = ConnectionState.Disconnected
    }

    override suspend fun subscribe(symbols: List<String>) {
        subscribed += symbols
    }

    override suspend fun unsubscribe(symbols: List<String>) {
        subscribed -= symbols.toSet()
        unsubscribedCalls += symbols
    }

    fun emit(symbol: String, price: Double) {
        updates.tryEmit(StockPriceUpdate(symbol, price, 0L))
    }
}

class FakeNetworkMonitor(online: Boolean = true) : NetworkMonitor {
    val online = MutableStateFlow(online)
    override val isOnline: StateFlow<Boolean> = this.online
}

class FakeSnapshotSource(private val snapshots: Map<String, QuoteSnapshot> = emptyMap()) : QuoteSnapshotSource {
    override suspend fun fetch(symbol: String): QuoteSnapshot? = snapshots[symbol]
}

class FakeWebSocket(private val request: Request) : WebSocket {
    val sent = mutableListOf<String>()
    var closeCalled = false
    var cancelCalled = false

    override fun request(): Request = request
    override fun queueSize(): Long = 0L
    override fun send(text: String): Boolean = sent.add(text)
    override fun send(bytes: ByteString): Boolean = true
    override fun close(code: Int, reason: String?): Boolean {
        closeCalled = true
        return true
    }
    override fun cancel() {
        cancelCalled = true
    }
}

class FakeWebSocketFactory : WebSocket.Factory {
    val sockets = mutableListOf<FakeWebSocket>()
    val listeners = mutableListOf<WebSocketListener>()

    override fun newWebSocket(request: Request, listener: WebSocketListener): WebSocket {
        val socket = FakeWebSocket(request)
        sockets += socket
        listeners += listener
        return socket
    }

    fun open(index: Int) = listeners[index].onOpen(sockets[index], response(sockets[index], 101))
    fun message(index: Int, text: String) = listeners[index].onMessage(sockets[index], text)
    fun fail(index: Int, httpCode: Int? = null, error: Throwable = java.io.IOException("boom")) {
        val response = httpCode?.let { response(sockets[index], it) }
        listeners[index].onFailure(sockets[index], error, response)
    }
    fun serverClose(index: Int) = listeners[index].onClosing(sockets[index], 1001, "going away")

    private fun response(socket: FakeWebSocket, code: Int): Response =
        Response.Builder()
            .request(socket.request())
            .protocol(Protocol.HTTP_1_1)
            .code(code)
            .message("test")
            .build()
}
