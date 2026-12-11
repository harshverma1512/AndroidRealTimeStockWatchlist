package com.example.androidreal_timestockwatchlist.domain

import com.example.androidreal_timestockwatchlist.domain.model.PriceDirection
import com.example.androidreal_timestockwatchlist.domain.model.QuoteSnapshot
import com.example.androidreal_timestockwatchlist.domain.model.StockQuote
import com.example.androidreal_timestockwatchlist.domain.model.percentChange
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertSame
import org.junit.Test

class StockQuoteTest {
    private fun quote(price: Double = 100.0, previousClose: Double = 100.0, sample: Boolean = false) = StockQuote(
        symbol = "TEST", name = "Test Inc.", price = price, previousClose = previousClose,
        open = previousClose, dayHigh = price, dayLow = price, history = listOf(price.toFloat()), isSample = sample,
    )

    @Test
    fun `price increase sets UP and increments tick`() {
        val next = quote().applyPrice(101.0)
        assertEquals(PriceDirection.UP, next.direction)
        assertEquals(1L, next.tick)
        assertEquals(101.0, next.price, 0.0)
    }

    @Test
    fun `price decrease sets DOWN`() {
        assertEquals(PriceDirection.DOWN, quote().applyPrice(99.0).direction)
    }

    @Test
    fun `unchanged price returns the same instance so nothing animates`() {
        val q = quote()
        assertSame(q, q.applyPrice(100.0))
    }

    @Test
    fun `direction changes are tracked move by move`() {
        val q = quote()
        val up = q.applyPrice(101.0)
        val down = up.applyPrice(100.5)
        val up2 = down.applyPrice(100.7)
        assertEquals(listOf(PriceDirection.UP, PriceDirection.DOWN, PriceDirection.UP), listOf(up, down, up2).map { it.direction })
        assertEquals(3L, up2.tick)
    }

    @Test
    fun `direction comes from the previous price, not from the sign of the percent change`() {
        // Day change is negative (95 vs 100 close) but the latest move is up (94 -> 95).
        val q = quote(price = 94.0, previousClose = 100.0).applyPrice(95.0)
        assertEquals(PriceDirection.UP, q.direction)
        assertEquals(-5.0, q.changePercent, 1e-9)
    }

    @Test
    fun `percent change calculation`() {
        assertEquals(10.0, percentChange(110.0, 100.0), 1e-9)
        assertEquals(-2.5, percentChange(97.5, 100.0), 1e-9)
        assertEquals(0.0, percentChange(50.0, 0.0), 0.0)
        val q = quote(previousClose = 200.0).applyPrice(210.0)
        assertEquals(10.0, q.change, 1e-9)
        assertEquals(5.0, q.changePercent, 1e-9)
    }

    @Test
    fun `invalid prices are rejected`() {
        val q = quote()
        listOf(0.0, -1.0, Double.NaN, Double.POSITIVE_INFINITY).forEach { assertSame(q, q.applyPrice(it)) }
    }

    @Test
    fun `day range tracks extremes`() {
        val q = quote().applyPrice(105.0).applyPrice(98.0).applyPrice(101.0)
        assertEquals(105.0, q.dayHigh, 0.0)
        assertEquals(98.0, q.dayLow, 0.0)
    }

    @Test
    fun `history is capped`() {
        var q = quote()
        repeat(StockQuote.MAX_HISTORY + 25) { q = q.applyPrice(101.0 + it) }
        assertEquals(StockQuote.MAX_HISTORY, q.history.size)
        assertEquals((101.0 + StockQuote.MAX_HISTORY + 24).toFloat(), q.history.last())
    }

    @Test
    fun `first real price replaces sample data instead of mixing with it`() {
        val q = quote(price = 100.0, previousClose = 90.0, sample = true).applyPrice(250.0)
        assertFalse(q.isSample)
        assertEquals(250.0, q.previousClose, 0.0)
        assertEquals(0.0, q.changePercent, 0.0)
        assertEquals(PriceDirection.NONE, q.direction)
    }

    @Test
    fun `snapshot replaces sample baseline and only adjusts baseline of real quotes`() {
        val snapshot = QuoteSnapshot("TEST", current = 200.0, previousClose = 198.0, open = 199.0, high = 201.0, low = 197.0)
        val fromSample = quote(sample = true).applySnapshot(snapshot)
        assertEquals(200.0, fromSample.price, 0.0)
        assertEquals(198.0, fromSample.previousClose, 0.0)
        assertFalse(fromSample.isSample)

        val real = quote(price = 205.0, previousClose = 205.0).applySnapshot(snapshot)
        assertEquals(205.0, real.price, 0.0)
        assertEquals(198.0, real.previousClose, 0.0)
        assertEquals(205.0, real.dayHigh, 0.0)
    }
}
