package com.example.androidreal_timestockwatchlist.data.mapper

import com.example.androidreal_timestockwatchlist.data.remote.dto.QuoteResponseDto
import com.example.androidreal_timestockwatchlist.data.remote.dto.TradeDto
import com.example.androidreal_timestockwatchlist.domain.model.QuoteSnapshot
import com.example.androidreal_timestockwatchlist.domain.model.StockPriceUpdate

/** Returns null for trades with a missing symbol or a missing/non-positive/non-finite price. */
fun TradeDto.toDomain(): StockPriceUpdate? {
    val symbol = symbol?.trim()?.uppercase()?.takeIf { it.isNotEmpty() } ?: return null
    val price = price?.takeIf { it.isFinite() && it > 0.0 } ?: return null
    return StockPriceUpdate(
        symbol = symbol,
        price = price,
        timestampMillis = timestamp ?: 0L,
        volume = volume?.takeIf { it.isFinite() && it >= 0.0 } ?: 0.0,
    )
}

/** Returns null when the provider has no data for the symbol (zeros). Open/high/low fall back. */
fun QuoteResponseDto.toSnapshot(symbol: String): QuoteSnapshot? {
    val current = current?.takeIf { it.isFinite() && it > 0.0 } ?: return null
    val previousClose = previousClose?.takeIf { it.isFinite() && it > 0.0 } ?: return null
    return QuoteSnapshot(
        symbol = symbol,
        current = current,
        previousClose = previousClose,
        open = open?.takeIf { it > 0.0 } ?: previousClose,
        high = high?.takeIf { it > 0.0 } ?: current,
        low = low?.takeIf { it > 0.0 } ?: current,
    )
}
