package com.example.androidreal_timestockwatchlist.presentation.stockdetails

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.navigation.toRoute
import com.example.androidreal_timestockwatchlist.domain.usecase.AddToWatchlistUseCase
import com.example.androidreal_timestockwatchlist.domain.usecase.ObserveMarketStatusUseCase
import com.example.androidreal_timestockwatchlist.domain.usecase.ObserveQuoteUseCase
import com.example.androidreal_timestockwatchlist.domain.usecase.ObserveWatchlistUseCase
import com.example.androidreal_timestockwatchlist.domain.usecase.RemoveFromWatchlistUseCase
import com.example.androidreal_timestockwatchlist.presentation.model.MarketStatusUi
import com.example.androidreal_timestockwatchlist.presentation.model.StockUiModel
import com.example.androidreal_timestockwatchlist.presentation.model.toUi
import com.example.androidreal_timestockwatchlist.presentation.model.toUiModelState
import com.example.androidreal_timestockwatchlist.presentation.navigation.StockDetailRoute
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import javax.inject.Inject

@HiltViewModel
class StockDetailViewModel @Inject constructor(
    savedStateHandle: SavedStateHandle,
    observeQuote: ObserveQuoteUseCase,
    observeWatchlist: ObserveWatchlistUseCase,
    observeMarketStatus: ObserveMarketStatusUseCase,
    private val addToWatchlist: AddToWatchlistUseCase,
    private val removeFromWatchlist: RemoveFromWatchlistUseCase,
) : ViewModel() {

    private val symbol: String = savedStateHandle.toRoute<StockDetailRoute>().symbol

    val stock: StateFlow<StockUiModel> = observeQuote(symbol).toUiModelState(viewModelScope)

    val isInWatchlist: StateFlow<Boolean> = observeWatchlist()
        .map { list -> list.any { it.symbol == symbol } }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), true)

    val status: StateFlow<MarketStatusUi?> = observeMarketStatus()
        .map { it.toUi() }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    fun onToggleWatchlist() {
        if (isInWatchlist.value) removeFromWatchlist(symbol) else addToWatchlist(symbol)
    }
}
