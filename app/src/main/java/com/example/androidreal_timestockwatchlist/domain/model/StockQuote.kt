package com.example.androidreal_timestockwatchlist.domain.model

import kotlin.math.max
import kotlin.math.min

/** Direction of the most recent price move for one stock. */
enum class PriceDirection { UP, DOWN, NONE }

/** Static identity of a tradable stock. */
data class StockInfo(val symbol: String, val name: String)

/** A normalized trade event, independent of the provider that produced it. */
data class StockPriceUpdate(
    val symbol: String,
    val price: Double,
    val timestampMillis: Long,
    val volume: Double = 0.0,
)

/** Provider snapshot (previous close, open, high, low) used as the baseline for live trades. */
data class QuoteSnapshot(
    val symbol: String,
    val current: Double,
    val previousClose: Double,
    val open: Double,
    val high: Double,
    val low: Double,
)

fun percentChange(price: Double, base: Double): Double =
    if (base == 0.0) 0.0 else (price - base) / base * 100.0

/**
 * Immutable state of one stock.
 *
 * [direction] is derived by comparing each new price with the previous price of this same
 * stock, never from the percentage change. [tick] increases whenever the price changes so the
 * UI can detect "a new move happened" even if the direction is the same as last time.
 * [isSample] is true while the values are bundled sample data and no real/demo price was received.
 */
data class StockQuote(
    val symbol: String,
    val name: String,
    val price: Double,
    val previousClose: Double,
    val open: Double,
    val dayHigh: Double,
    val dayLow: Double,
    val direction: PriceDirection = PriceDirection.NONE,
    val tick: Long = 0L,
    val history: List<Float> = emptyList(),
    val isSample: Boolean = false,
) {
    val change: Double get() = price - previousClose
    val changePercent: Double get() = percentChange(price, previousClose)

    /**
     * Applies a new trade price. Invalid prices and unchanged prices return `this`, so
     * an unchanged price neither emits a new state nor triggers an animation.
     */
    fun applyPrice(newPrice: Double): StockQuote {
        if (!newPrice.isFinite() || newPrice <= 0.0) return this
        if (isSample) {
            // First real price: sample numbers must not be mixed with real ones, so rebase.
            return copy(
                price = newPrice,
                previousClose = newPrice,
                open = newPrice,
                dayHigh = newPrice,
                dayLow = newPrice,
                direction = PriceDirection.NONE,
                tick = tick + 1,
                history = listOf(newPrice.toFloat()),
                isSample = false,
            )
        }
        if (newPrice == price) return this
        return copy(
            price = newPrice,
            direction = if (newPrice > price) PriceDirection.UP else PriceDirection.DOWN,
            tick = tick + 1,
            dayHigh = max(dayHigh, newPrice),
            dayLow = min(dayLow, newPrice),
            history = (history + newPrice.toFloat()).takeLast(MAX_HISTORY),
        )
    }

    /** Applies a provider snapshot as the baseline (previous close, open, day range). */
    fun applySnapshot(snapshot: QuoteSnapshot): StockQuote =
        if (isSample) {
            copy(
                price = snapshot.current,
                previousClose = snapshot.previousClose,
                open = snapshot.open,
                dayHigh = snapshot.high,
                dayLow = snapshot.low,
                direction = PriceDirection.NONE,
                tick = tick + 1,
                history = listOf(snapshot.current.toFloat()),
                isSample = false,
            )
        } else {
            copy(
                previousClose = snapshot.previousClose,
                open = snapshot.open,
                dayHigh = max(snapshot.high, price),
                dayLow = min(snapshot.low, price),
            )
        }

    companion object {
        const val MAX_HISTORY = 60
    }
}
