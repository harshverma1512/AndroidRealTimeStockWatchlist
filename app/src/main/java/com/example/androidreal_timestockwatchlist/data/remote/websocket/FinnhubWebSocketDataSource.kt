package com.example.androidreal_timestockwatchlist.data.remote.websocket

import com.example.androidreal_timestockwatchlist.data.network.NetworkMonitor
import com.example.androidreal_timestockwatchlist.data.remote.dto.SubscriptionRequestDto
import com.example.androidreal_timestockwatchlist.domain.model.ConnectionError
import com.example.androidreal_timestockwatchlist.domain.model.ConnectionState
import com.example.androidreal_timestockwatchlist.domain.model.StockPriceUpdate
import com.example.androidreal_timestockwatchlist.domain.repository.StockPriceDataSource
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.channels.BufferOverflow
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.getAndUpdate
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import okhttp3.Request
import okhttp3.Response
import okhttp3.WebSocket
import okhttp3.WebSocketListener
import java.util.concurrent.atomic.AtomicBoolean

/**
 * Finnhub trade stream (wss://ws.finnhub.io).
 *
 * - One connection at most: [connect] is idempotent and guarded by a mutex.
 * - A single supervisor coroutine owns the socket lifecycle and reconnects with exponential
 *   backoff. Cancelling it (via [disconnect]) closes the socket, so nothing leaks.
 * - Auth failures (HTTP 401/403 or a provider error message) are terminal and are never retried.
 * - Offline: waits for the network instead of burning reconnect attempts.
 */
class FinnhubWebSocketDataSource(
    private val webSocketFactory: WebSocket.Factory,
    private val apiKey: String,
    private val scope: CoroutineScope,
    private val networkMonitor: NetworkMonitor,
    private val reconnectPolicy: ReconnectPolicy = ReconnectPolicy(),
    private val parser: FinnhubMessageParser = FinnhubMessageParser(),
    private val json: Json = FinnhubMessageParser.DefaultJson,
    private val endpoint: String = "wss://ws.finnhub.io",
) : StockPriceDataSource {

    private val _connectionState = MutableStateFlow<ConnectionState>(ConnectionState.Disconnected)
    override val connectionState: StateFlow<ConnectionState> = _connectionState.asStateFlow()

    // DROP_OLDEST: a slow collector can never block the OkHttp reader thread.
    private val _priceUpdates = MutableSharedFlow<StockPriceUpdate>(
        extraBufferCapacity = 512,
        onBufferOverflow = BufferOverflow.DROP_OLDEST,
    )
    override val priceUpdates: Flow<StockPriceUpdate> = _priceUpdates.asSharedFlow()

    private val desiredSymbols = MutableStateFlow<Set<String>>(emptySet())
    private val lifecycleLock = Mutex()
    private var connectionJob: Job? = null

    @Volatile
    private var activeSocket: WebSocket? = null

    override suspend fun connect() = lifecycleLock.withLock {
        if (connectionJob?.isActive == true) return@withLock
        if (apiKey.isBlank()) {
            _connectionState.value = ConnectionState.Error(ConnectionError.MissingApiKey)
            return@withLock
        }
        _connectionState.value = ConnectionState.Connecting
        connectionJob = scope.launch { runConnectionLoop() }
        Unit
    }

    override suspend fun disconnect() {
        val job = lifecycleLock.withLock { connectionJob.also { connectionJob = null } }
        job?.cancelAndJoin()
        activeSocket = null
        _connectionState.value = ConnectionState.Disconnected
    }

    override suspend fun subscribe(symbols: List<String>) {
        val requested = symbols.mapNotNull(::normalize)
        val before = desiredSymbols.getAndUpdate { it + requested }
        val added = requested.filterNot { it in before }.distinct()
        activeSocket?.let { socket -> added.forEach { send(socket, "subscribe", it) } }
    }

    override suspend fun unsubscribe(symbols: List<String>) {
        val requested = symbols.mapNotNull(::normalize)
        val before = desiredSymbols.getAndUpdate { it - requested.toSet() }
        val removed = requested.filter { it in before }.distinct()
        activeSocket?.let { socket -> removed.forEach { send(socket, "unsubscribe", it) } }
    }

    private suspend fun runConnectionLoop() {
        var attempt = 0
        while (currentCoroutineContext().isActive) {
            if (!networkMonitor.isOnline.value) {
                _connectionState.value = ConnectionState.Error(ConnectionError.NetworkUnavailable)
                networkMonitor.isOnline.first { it }
                attempt = 0
                _connectionState.value = ConnectionState.Connecting
            }
            val end = runSession()
            if (end.fatal) {
                _connectionState.value = ConnectionState.Error(end.error)
                return
            }
            if (!networkMonitor.isOnline.value) {
                // No point backing off while offline: wait for the network at the top of the loop.
                attempt = 0
                continue
            }
            // A connection that was established resets the backoff.
            attempt = if (end.wasOpened) 1 else attempt + 1
            val wait = reconnectPolicy.delayFor(attempt)
            _connectionState.value = ConnectionState.Reconnecting(attempt, wait, end.error)
            delay(wait)
        }
    }

    private suspend fun runSession(): SessionEnd = coroutineScope {
        val ended = CompletableDeferred<SessionEnd>()
        val opened = AtomicBoolean(false)
        val request = Request.Builder().url("$endpoint?token=$apiKey").build()

        val socket = webSocketFactory.newWebSocket(request, object : WebSocketListener() {
            override fun onOpen(webSocket: WebSocket, response: Response) {
                opened.set(true)
                activeSocket = webSocket
                _connectionState.value = ConnectionState.Connected
                desiredSymbols.value.forEach { send(webSocket, "subscribe", it) }
            }

            override fun onMessage(webSocket: WebSocket, text: String) {
                when (val message = parser.parse(text)) {
                    is ParsedMessage.Trades -> message.updates.forEach { _priceUpdates.tryEmit(it) }
                    is ParsedMessage.ProviderError -> if (message.isAuthError()) {
                        ended.complete(SessionEnd(ConnectionError.InvalidApiKey, fatal = true, opened.get()))
                    }
                    ParsedMessage.Ignored -> Unit
                }
            }

            override fun onClosing(webSocket: WebSocket, code: Int, reason: String) {
                webSocket.close(code, null)
                ended.complete(SessionEnd(ConnectionError.ConnectionLost, fatal = false, opened.get()))
            }

            override fun onClosed(webSocket: WebSocket, code: Int, reason: String) {
                ended.complete(SessionEnd(ConnectionError.ConnectionLost, fatal = false, opened.get()))
            }

            override fun onFailure(webSocket: WebSocket, t: Throwable, response: Response?) {
                ended.complete(classifyFailure(t, response?.code, opened.get()))
            }
        })

        // Network dropped mid-session: end it now instead of waiting for OkHttp's ping timeout.
        val offlineWatcher = launch {
            networkMonitor.isOnline.first { !it }
            ended.complete(SessionEnd(ConnectionError.NetworkUnavailable, fatal = false, opened.get()))
        }
        try {
            ended.await()
        } finally {
            offlineWatcher.cancel()
            activeSocket = null
            if (opened.get()) {
                desiredSymbols.value.forEach { send(socket, "unsubscribe", it) }
            }
            socket.close(NORMAL_CLOSURE, "client closing")
            socket.cancel()
        }
    }

    private fun classifyFailure(t: Throwable, httpCode: Int?, wasOpened: Boolean): SessionEnd = when {
        httpCode == 401 || httpCode == 403 ->
            SessionEnd(ConnectionError.InvalidApiKey, fatal = true, wasOpened)
        httpCode == 429 -> SessionEnd(ConnectionError.RateLimited, fatal = false, wasOpened)
        !networkMonitor.isOnline.value ->
            SessionEnd(ConnectionError.NetworkUnavailable, fatal = false, wasOpened)
        t is java.io.IOException -> SessionEnd(ConnectionError.ConnectionLost, fatal = false, wasOpened)
        else -> SessionEnd(ConnectionError.Unknown, fatal = false, wasOpened)
    }

    private fun send(socket: WebSocket, type: String, symbol: String) {
        socket.send(json.encodeToString(SubscriptionRequestDto(type, symbol)))
    }

    private fun normalize(symbol: String): String? =
        symbol.trim().uppercase().takeIf { it.isNotEmpty() }

    private fun ParsedMessage.ProviderError.isAuthError(): Boolean =
        message.contains("api key", ignoreCase = true) || message.contains("token", ignoreCase = true)

    private data class SessionEnd(val error: ConnectionError, val fatal: Boolean, val wasOpened: Boolean)

    private companion object {
        const val NORMAL_CLOSURE = 1000
    }
}
