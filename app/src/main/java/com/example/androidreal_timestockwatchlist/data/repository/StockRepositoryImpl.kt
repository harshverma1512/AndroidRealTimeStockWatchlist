package com.example.androidreal_timestockwatchlist.data.repository

import com.example.androidreal_timestockwatchlist.data.sample.SampleMarketData
import com.example.androidreal_timestockwatchlist.domain.model.ConnectionState
import com.example.androidreal_timestockwatchlist.domain.model.DataMode
import com.example.androidreal_timestockwatchlist.domain.model.MarketIndex
import com.example.androidreal_timestockwatchlist.domain.model.StockInfo
import com.example.androidreal_timestockwatchlist.domain.model.StockPriceUpdate
import com.example.androidreal_timestockwatchlist.domain.model.StockQuote
import com.example.androidreal_timestockwatchlist.domain.repository.QuoteSnapshotSource
import com.example.androidreal_timestockwatchlist.domain.repository.StockPriceDataSource
import com.example.androidreal_timestockwatchlist.domain.repository.StockRepository
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.util.concurrent.ConcurrentHashMap

/**
 * Owns one [MutableStateFlow] per stock. A trade for AAPL only touches AAPL's flow, so UI rows
 * collecting other symbols are not woken up.
 */
@OptIn(ExperimentalCoroutinesApi::class)
class StockRepositoryImpl(
    private val liveSource: StockPriceDataSource,
    private val demoSource: StockPriceDataSource,
    private val snapshotSource: QuoteSnapshotSource,
    override val isLiveConfigured: Boolean,
    scope: CoroutineScope,
    initialMode: DataMode = if (isLiveConfigured) DataMode.LIVE else DataMode.DEMO,
) : StockRepository {

    private val _mode = MutableStateFlow(initialMode)
    override val mode: StateFlow<DataMode> = _mode.asStateFlow()

    override val connectionState: StateFlow<ConnectionState> = _mode
        .flatMapLatest { sourceFor(it).connectionState }
        .stateIn(scope, SharingStarted.Eagerly, ConnectionState.Disconnected)

    private val _watchlist = MutableStateFlow(SampleMarketData.defaultWatchlist)
    override val watchlist: StateFlow<List<StockInfo>> = _watchlist.asStateFlow()

    override val catalog: List<StockInfo> = SampleMarketData.catalog
    override val marketIndices: List<MarketIndex> = SampleMarketData.indices

    private val quoteStates = ConcurrentHashMap<String, MutableStateFlow<StockQuote>>()
    private val connectionLock = Mutex()

    // Mode whose data the quote states currently hold; null until the first connection.
    private var quotesMode: DataMode? = null

    init {
        _watchlist.value.forEach { stateFor(it.symbol) }
    }

    override fun observeQuote(symbol: String): StateFlow<StockQuote> = stateFor(symbol)

    override fun setMode(mode: DataMode) {
        _mode.value = mode
    }

    override fun addToWatchlist(symbol: String) {
        val info = catalog.firstOrNull { it.symbol == symbol } ?: return
        stateFor(symbol)
        _watchlist.update { current -> if (current.any { it.symbol == symbol }) current else current + info }
    }

    override fun removeFromWatchlist(symbol: String) {
        _watchlist.update { current -> current.filterNot { it.symbol == symbol } }
    }

    override suspend fun maintainConnection() {
        // Only one connection loop at a time, even if called twice.
        connectionLock.withLock {
            _mode.collectLatest { mode -> runMode(mode) }
        }
    }

    private suspend fun runMode(mode: DataMode): Unit = coroutineScope {
        val source = sourceFor(mode)
        if (quotesMode != mode) {
            resetQuotes(mode)
            quotesMode = mode
        }
        // UNDISPATCHED: the collector must be registered before the first update can arrive.
        launch(start = CoroutineStart.UNDISPATCHED) {
            source.priceUpdates.collect(::applyUpdate)
        }
        try {
            source.connect()
            var subscribed = emptySet<String>()
            watchlist.collect { list ->
                val now = list.mapTo(HashSet()) { it.symbol }
                val added = (now - subscribed).toList()
                val removed = (subscribed - now).toList()
                subscribed = now
                if (removed.isNotEmpty()) source.unsubscribe(removed)
                if (added.isNotEmpty()) {
                    source.subscribe(added)
                    if (mode == DataMode.LIVE) added.forEach { launch { applyBaseline(it) } }
                }
            }
        } finally {
            withContext(NonCancellable) { source.disconnect() }
        }
    }

    private suspend fun applyBaseline(symbol: String) {
        val snapshot = snapshotSource.fetch(symbol) ?: return
        quoteStates[symbol]?.update { it.applySnapshot(snapshot) }
    }

    private fun applyUpdate(update: StockPriceUpdate) {
        quoteStates[update.symbol]?.update { it.applyPrice(update.price) }
    }

    private fun resetQuotes(mode: DataMode) {
        quoteStates.forEach { (symbol, state) ->
            val sample = SampleMarketData.initialQuote(SampleMarketData.infoFor(symbol))
            // Demo prices start from the sample numbers; live ones are replaced by the first real price.
            state.value = if (mode == DataMode.DEMO) sample.copy(isSample = false) else sample
        }
    }

    private fun sourceFor(mode: DataMode): StockPriceDataSource =
        if (mode == DataMode.LIVE) liveSource else demoSource

    private fun stateFor(symbol: String): MutableStateFlow<StockQuote> =
        quoteStates.getOrPut(symbol) {
            val sample = SampleMarketData.initialQuote(SampleMarketData.infoFor(symbol))
            MutableStateFlow(if (quotesMode == DataMode.DEMO) sample.copy(isSample = false) else sample)
        }
}
