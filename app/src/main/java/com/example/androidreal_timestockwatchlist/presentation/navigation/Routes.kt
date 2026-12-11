package com.example.androidreal_timestockwatchlist.presentation.navigation

import kotlinx.serialization.Serializable

@Serializable data object WatchlistRoute
@Serializable data object MarketsRoute
@Serializable data object PortfolioRoute
@Serializable data object ProfileRoute
@Serializable data class StockDetailRoute(val symbol: String)
