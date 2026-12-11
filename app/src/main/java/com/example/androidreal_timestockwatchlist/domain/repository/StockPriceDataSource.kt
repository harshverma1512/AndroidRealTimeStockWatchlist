package com.example.androidreal_timestockwatchlist.domain.repository

import com.example.androidreal_timestockwatchlist.domain.model.ConnectionState
import com.example.androidreal_timestockwatchlist.domain.model.QuoteSnapshot
import com.example.androidreal_timestockwatchlist.domain.model.StockPriceUpdate
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.StateFlow

/** Source of real-time price updates (Finnhub WebSocket or the simulated demo generator). */
interface StockPriceDataSource {
    val priceUpdates: Flow<StockPriceUpdate>
    val connectionState: StateFlow<ConnectionState>

    suspend fun connect()
    suspend fun disconnect()
    suspend fun subscribe(symbols: List<String>)
    suspend fun unsubscribe(symbols: List<String>)
}

/** One-shot baseline quote (previous close, open, day range) used for live mode. */
interface QuoteSnapshotSource {
    suspend fun fetch(symbol: String): QuoteSnapshot?
}
