package com.example.androidreal_timestockwatchlist.domain.usecase

import com.example.androidreal_timestockwatchlist.domain.model.DataMode
import com.example.androidreal_timestockwatchlist.domain.model.MarketIndex
import com.example.androidreal_timestockwatchlist.domain.model.MarketStatus
import com.example.androidreal_timestockwatchlist.domain.model.StockInfo
import com.example.androidreal_timestockwatchlist.domain.model.StockQuote
import com.example.androidreal_timestockwatchlist.domain.repository.StockRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import javax.inject.Inject

class ObserveWatchlistUseCase @Inject constructor(private val repository: StockRepository) {
    operator fun invoke(): StateFlow<List<StockInfo>> = repository.watchlist
}

class ObserveQuoteUseCase @Inject constructor(private val repository: StockRepository) {
    operator fun invoke(symbol: String): StateFlow<StockQuote> = repository.observeQuote(symbol)
}

class ObserveMarketStatusUseCase @Inject constructor(private val repository: StockRepository) {
    operator fun invoke(): Flow<MarketStatus> =
        combine(repository.mode, repository.connectionState) { mode, connection ->
            MarketStatus(mode, connection, repository.isLiveConfigured)
        }
}

class GetMarketIndicesUseCase @Inject constructor(private val repository: StockRepository) {
    operator fun invoke(): List<MarketIndex> = repository.marketIndices
}

/** Stocks that can still be added to the watchlist, optionally filtered by [SearchStocksUseCase]. */
class ObserveAddableStocksUseCase @Inject constructor(
    private val repository: StockRepository,
    private val search: SearchStocksUseCase,
) {
    operator fun invoke(query: Flow<String>): Flow<List<StockInfo>> =
        combine(repository.watchlist, query) { watchlist, q ->
            val owned = watchlist.mapTo(HashSet()) { it.symbol }
            search(q, repository.catalog.filterNot { it.symbol in owned })
        }
}

class SearchStocksUseCase @Inject constructor() {
    operator fun invoke(query: String, candidates: List<StockInfo>): List<StockInfo> {
        val q = query.trim()
        if (q.isEmpty()) return candidates
        return candidates.filter {
            it.symbol.contains(q, ignoreCase = true) || it.name.contains(q, ignoreCase = true)
        }
    }
}

class AddToWatchlistUseCase @Inject constructor(private val repository: StockRepository) {
    operator fun invoke(symbol: String) = repository.addToWatchlist(symbol)
}

class RemoveFromWatchlistUseCase @Inject constructor(private val repository: StockRepository) {
    operator fun invoke(symbol: String) = repository.removeFromWatchlist(symbol)
}

class SetDataModeUseCase @Inject constructor(private val repository: StockRepository) {
    operator fun invoke(mode: DataMode) = repository.setMode(mode)
}

class MaintainMarketConnectionUseCase @Inject constructor(private val repository: StockRepository) {
    suspend operator fun invoke() = repository.maintainConnection()
}
