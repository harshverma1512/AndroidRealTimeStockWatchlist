package com.example.androidreal_timestockwatchlist.presentation.watchlist

import androidx.compose.runtime.Immutable
import com.example.androidreal_timestockwatchlist.domain.model.DataMode
import com.example.androidreal_timestockwatchlist.presentation.model.MarketIndexUi
import com.example.androidreal_timestockwatchlist.presentation.model.MarketStatusUi
import com.example.androidreal_timestockwatchlist.presentation.model.StatusKind

/**
 * Screen-level state. It deliberately holds only symbols, not prices: prices change many times
 * per second and live in per-stock flows, so this state changes only when the list itself changes.
 */
@Immutable
data class WatchlistUiState(
    val visibleSymbols: List<String> = emptyList(),
    val totalCount: Int = 0,
    val searchQuery: String = "",
    val isSearchActive: Boolean = false,
    val status: MarketStatusUi = MarketStatusUi(DataMode.DEMO, "DEMO", "Connecting…", StatusKind.Warning, false),
    val overview: MarketIndexUi? = null,
)
