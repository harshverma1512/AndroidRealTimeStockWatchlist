package com.example.androidreal_timestockwatchlist.data.sample

import com.example.androidreal_timestockwatchlist.domain.model.MarketIndex
import com.example.androidreal_timestockwatchlist.domain.model.StockInfo
import com.example.androidreal_timestockwatchlist.domain.model.StockQuote
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToLong
import kotlin.math.sin

/**
 * Bundled SAMPLE data: illustrative numbers only, not real market prices. It is shown before the
 * first real/demo price arrives and is the starting point of the demo simulation.
 */
object SampleMarketData {

    private data class Seed(val symbol: String, val name: String, val price: Double, val previousClose: Double)

    private val seeds = listOf(
        Seed("AAPL", "Apple Inc.", 229.87, 227.52),
        Seed("MSFT", "Microsoft Corp.", 421.15, 423.30),
        Seed("NVDA", "NVIDIA Corp.", 138.62, 135.90),
        Seed("AMZN", "Amazon.com Inc.", 207.35, 205.74),
        Seed("GOOGL", "Alphabet Inc.", 172.48, 173.21),
        Seed("TSLA", "Tesla Inc.", 342.75, 338.10),
        Seed("META", "Meta Platforms Inc.", 598.20, 601.40),
        Seed("NFLX", "Netflix Inc.", 905.60, 892.35),
        Seed("AMD", "Advanced Micro Devices", 126.80, 124.95),
        Seed("INTC", "Intel Corp.", 21.45, 21.80),
        Seed("DIS", "Walt Disney Co.", 112.30, 111.60),
        Seed("JPM", "JPMorgan Chase & Co.", 243.10, 241.70),
        Seed("V", "Visa Inc.", 311.25, 309.90),
        Seed("WMT", "Walmart Inc.", 94.80, 93.95),
        Seed("KO", "Coca-Cola Co.", 62.15, 62.40),
        Seed("PEP", "PepsiCo Inc.", 148.90, 150.25),
        Seed("ORCL", "Oracle Corp.", 176.30, 174.10),
        Seed("CRM", "Salesforce Inc.", 338.40, 335.85),
        Seed("UBER", "Uber Technologies", 74.55, 73.20),
        Seed("PYPL", "PayPal Holdings", 87.90, 88.45),
        Seed("BA", "Boeing Co.", 156.70, 158.20),
        Seed("NKE", "Nike Inc.", 76.45, 77.10),
        Seed("SBUX", "Starbucks Corp.", 94.20, 93.40),
    )

    private val bySymbol = seeds.associateBy { it.symbol }

    val catalog: List<StockInfo> = seeds.map { StockInfo(it.symbol, it.name) }

    val defaultWatchlist: List<StockInfo> = catalog.take(8)

    /** Labelled as sample data in the UI. */
    val indices: List<MarketIndex> = listOf(
        MarketIndex("S&P 500", 5987.42, 36.95, 0.62),
        MarketIndex("NASDAQ Composite", 19654.10, 171.48, 0.88),
        MarketIndex("Dow Jones", 44310.55, -53.17, -0.12),
        MarketIndex("Russell 2000", 2310.77, 7.14, 0.31),
    )

    fun infoFor(symbol: String): StockInfo =
        bySymbol[symbol]?.let { StockInfo(it.symbol, it.name) } ?: StockInfo(symbol, symbol)

    /** Start price for the demo simulation; unknown symbols get a stable pseudo-random price. */
    fun basePriceOf(symbol: String): Double =
        bySymbol[symbol]?.price ?: (50 + abs(symbol.hashCode()) % 250).toDouble()

    fun initialQuote(info: StockInfo): StockQuote {
        val seed = bySymbol[info.symbol]
        val price = seed?.price ?: basePriceOf(info.symbol)
        val previousClose = seed?.previousClose ?: price
        val open = round2(previousClose * 1.002)
        return StockQuote(
            symbol = info.symbol,
            name = info.name,
            price = price,
            previousClose = previousClose,
            open = open,
            dayHigh = round2(max(price, open) * 1.004),
            dayLow = round2(min(price, open) * 0.996),
            history = sampleHistory(info.symbol, previousClose, price),
            isSample = true,
        )
    }

    /** Deterministic wiggly line from the previous close to the current price. */
    private fun sampleHistory(symbol: String, from: Double, to: Double): List<Float> {
        val phase = (abs(symbol.hashCode()) % 7).toDouble()
        return List(POINTS) { i ->
            if (i == POINTS - 1) {
                to.toFloat()
            } else {
                val t = i / (POINTS - 1).toDouble()
                (from + (to - from) * t + sin(i * 0.9 + phase) * to * 0.0015).toFloat()
            }
        }
    }

    private fun round2(value: Double): Double = (value * 100).roundToLong() / 100.0

    private const val POINTS = 30
}
