package com.example.androidreal_timestockwatchlist.domain.repository

import com.example.androidreal_timestockwatchlist.domain.model.ConnectionState
import com.example.androidreal_timestockwatchlist.domain.model.DataMode
import com.example.androidreal_timestockwatchlist.domain.model.MarketIndex
import com.example.androidreal_timestockwatchlist.domain.model.StockInfo
import com.example.androidreal_timestockwatchlist.domain.model.StockQuote
import kotlinx.coroutines.flow.StateFlow

interface StockRepository {
    val mode: StateFlow<DataMode>
    val isLiveConfigured: Boolean
    val connectionState: StateFlow<ConnectionState>
    val watchlist: StateFlow<List<StockInfo>>
    val catalog: List<StockInfo>
    val marketIndices: List<MarketIndex>

    /** Per-stock state holder. Collecting one symbol never wakes collectors of other symbols. */
    fun observeQuote(symbol: String): StateFlow<StockQuote>

    fun setMode(mode: DataMode)
    fun addToWatchlist(symbol: String)
    fun removeFromWatchlist(symbol: String)

    /**
     * Keeps the active data source connected and subscribed until the calling coroutine is
     * cancelled, then disconnects. Call it from a lifecycle-scoped coroutine
     * (e.g. `repeatOnLifecycle(STARTED)`).
     */
    suspend fun maintainConnection()
}
