package com.example.androidreal_timestockwatchlist.data.remote.websocket

import com.example.androidreal_timestockwatchlist.domain.model.ConnectionState
import com.example.androidreal_timestockwatchlist.domain.model.StockPriceUpdate
import com.example.androidreal_timestockwatchlist.domain.repository.StockPriceDataSource
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.channels.BufferOverflow
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import java.util.Random
import kotlin.math.roundToLong

/**
 * Simulated price feed. The price sequence per symbol depends only on [seed], the symbol and
 * the number of ticks, so it is fully deterministic. Everything it produces is DEMO data and is
 * labelled as such in the UI.
 */
class DemoPriceDataSource(
    private val scope: CoroutineScope,
    private val basePriceOf: (String) -> Double,
    private val tickIntervalMillis: Long = 400L,
    private val seed: Long = 42L,
    private val clock: () -> Long = System::currentTimeMillis,
) : StockPriceDataSource {

    private val _connectionState = MutableStateFlow<ConnectionState>(ConnectionState.Disconnected)
    override val connectionState: StateFlow<ConnectionState> = _connectionState.asStateFlow()

    private val _priceUpdates = MutableSharedFlow<StockPriceUpdate>(
        extraBufferCapacity = 512,
        onBufferOverflow = BufferOverflow.DROP_OLDEST,
    )
    override val priceUpdates: Flow<StockPriceUpdate> = _priceUpdates.asSharedFlow()

    private val symbols = MutableStateFlow<Set<String>>(emptySet())
    private val prices = HashMap<String, Double>()
    private val randoms = HashMap<String, Random>()
    private val lock = Mutex()
    private var job: Job? = null

    override suspend fun connect() = lock.withLock {
        if (job?.isActive == true) return@withLock
        _connectionState.value = ConnectionState.Connecting
        job = scope.launch {
            _connectionState.value = ConnectionState.Connected
            while (isActive) {
                delay(tickIntervalMillis)
                emitTick()
            }
        }
        Unit
    }

    override suspend fun disconnect() {
        val running = lock.withLock { job.also { job = null } }
        running?.cancelAndJoin()
        _connectionState.value = ConnectionState.Disconnected
    }

    override suspend fun subscribe(symbols: List<String>) {
        val normalized = symbols.map { it.trim().uppercase() }.filter { it.isNotEmpty() }
        this.symbols.update { it + normalized }
    }

    override suspend fun unsubscribe(symbols: List<String>) {
        val normalized = symbols.map { it.trim().uppercase() }.toSet()
        this.symbols.update { it - normalized }
    }

    private fun emitTick() {
        val now = clock()
        // Sorted so the emission order, and therefore the whole run, is deterministic.
        for (symbol in symbols.value.sorted()) {
            val random = randoms.getOrPut(symbol) { Random(seed xor symbol.hashCode().toLong()) }
            val current = prices.getOrPut(symbol) { basePriceOf(symbol) }
            // ~20% of ticks leave a symbol unchanged so "no movement" is exercised too.
            val next = if (random.nextDouble() < 0.2) {
                current
            } else {
                val step = random.nextGaussian() * 0.0012 * current
                ((current + step) * 100).roundToLong().coerceAtLeast(100L) / 100.0
            }
            prices[symbol] = next
            _priceUpdates.tryEmit(StockPriceUpdate(symbol, next, now))
        }
    }
}
