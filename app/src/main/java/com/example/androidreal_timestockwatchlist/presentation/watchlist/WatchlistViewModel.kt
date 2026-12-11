package com.example.androidreal_timestockwatchlist.presentation.watchlist

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.androidreal_timestockwatchlist.domain.model.DataMode
import com.example.androidreal_timestockwatchlist.domain.model.StockInfo
import com.example.androidreal_timestockwatchlist.domain.usecase.AddToWatchlistUseCase
import com.example.androidreal_timestockwatchlist.domain.usecase.GetMarketIndicesUseCase
import com.example.androidreal_timestockwatchlist.domain.usecase.ObserveAddableStocksUseCase
import com.example.androidreal_timestockwatchlist.domain.usecase.ObserveMarketStatusUseCase
import com.example.androidreal_timestockwatchlist.domain.usecase.ObserveQuoteUseCase
import com.example.androidreal_timestockwatchlist.domain.usecase.ObserveWatchlistUseCase
import com.example.androidreal_timestockwatchlist.domain.usecase.RemoveFromWatchlistUseCase
import com.example.androidreal_timestockwatchlist.domain.usecase.SearchStocksUseCase
import com.example.androidreal_timestockwatchlist.domain.usecase.SetDataModeUseCase
import com.example.androidreal_timestockwatchlist.presentation.model.StockUiModel
import com.example.androidreal_timestockwatchlist.presentation.model.toUi
import com.example.androidreal_timestockwatchlist.presentation.model.toUiModelState
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import javax.inject.Inject

@HiltViewModel
class WatchlistViewModel @Inject constructor(
    observeWatchlist: ObserveWatchlistUseCase,
    observeMarketStatus: ObserveMarketStatusUseCase,
    observeAddableStocks: ObserveAddableStocksUseCase,
    getMarketIndices: GetMarketIndicesUseCase,
    private val observeQuote: ObserveQuoteUseCase,
    private val searchStocks: SearchStocksUseCase,
    private val addToWatchlist: AddToWatchlistUseCase,
    private val removeFromWatchlist: RemoveFromWatchlistUseCase,
    private val setDataMode: SetDataModeUseCase,
) : ViewModel() {

    private val searchQuery = MutableStateFlow("")
    private val isSearchActive = MutableStateFlow(false)
    private val addQuery = MutableStateFlow("")
    private val overview = getMarketIndices().firstOrNull()?.toUi()

    val uiState: StateFlow<WatchlistUiState> = combine(
        observeWatchlist(),
        searchQuery,
        isSearchActive,
        observeMarketStatus(),
    ) { watchlist, query, searchActive, status ->
        WatchlistUiState(
            visibleSymbols = searchStocks(query, watchlist).map(StockInfo::symbol),
            totalCount = watchlist.size,
            searchQuery = query,
            isSearchActive = searchActive,
            status = status.toUi(),
            overview = overview,
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS), WatchlistUiState(overview = overview))

    val addableStocks: StateFlow<List<StockInfo>> = observeAddableStocks(addQuery)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS), emptyList())

    val addSheetQuery: StateFlow<String> = addQuery

    // One state holder per stock, created on first use. Only main-thread (composition) callers.
    private val quoteStates = HashMap<String, StateFlow<StockUiModel>>()

    /** Per-stock UI flow. Each row collects only its own symbol. */
    fun quote(symbol: String): StateFlow<StockUiModel> =
        quoteStates.getOrPut(symbol) { observeQuote(symbol).toUiModelState(viewModelScope) }

    fun onSearchToggle() {
        isSearchActive.update { !it }
        if (!isSearchActive.value) searchQuery.value = ""
    }

    fun onSearchQueryChange(query: String) {
        searchQuery.value = query
    }

    fun onAddQueryChange(query: String) {
        addQuery.value = query
    }

    fun onAdd(symbol: String) = addToWatchlist(symbol)

    fun onRemove(symbol: String) = removeFromWatchlist(symbol)

    fun onModeSelected(mode: DataMode) = setDataMode(mode)

    private companion object {
        const val STOP_TIMEOUT_MILLIS = 5_000L
    }
}
