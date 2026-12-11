package com.example.androidreal_timestockwatchlist.presentation

import com.example.androidreal_timestockwatchlist.domain.model.ConnectionError
import com.example.androidreal_timestockwatchlist.domain.model.ConnectionState
import com.example.androidreal_timestockwatchlist.domain.model.DataMode
import com.example.androidreal_timestockwatchlist.domain.model.MarketStatus
import com.example.androidreal_timestockwatchlist.domain.model.StockQuote
import com.example.androidreal_timestockwatchlist.presentation.model.StatusKind
import com.example.androidreal_timestockwatchlist.presentation.model.toUi
import com.example.androidreal_timestockwatchlist.presentation.model.toUiModel
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class UiModelsTest {

    @Test
    fun `quote is formatted for display`() {
        val ui = StockQuote("AAPL", "Apple", 1234.5, 1200.0, 1210.0, 1240.0, 1195.0).toUiModel()
        assertEquals("1,234.50", ui.priceText)
        assertEquals("+34.50", ui.changeText)
        assertEquals("+2.88%", ui.percentText)
        assertTrue(ui.isPositive)
        assertEquals("1,200.00", ui.previousCloseText)
    }

    @Test
    fun `negative quote is formatted with a minus sign`() {
        val ui = StockQuote("X", "X", 98.77, 100.0, 100.0, 100.0, 98.0).toUiModel()
        assertEquals("-1.23", ui.changeText)
        assertEquals("-1.23%", ui.percentText)
        assertFalse(ui.isPositive)
    }

    private fun status(mode: DataMode, state: ConnectionState) = MarketStatus(mode, state, true).toUi()

    @Test
    fun `connected live and demo are labelled differently`() {
        val live = status(DataMode.LIVE, ConnectionState.Connected)
        val demo = status(DataMode.DEMO, ConnectionState.Connected)
        assertEquals("LIVE", live.badge)
        assertEquals("DEMO", demo.badge)
        assertTrue(demo.label.contains("Simulated"))
        assertFalse(live.label.contains("Simulated"))
        assertEquals(StatusKind.Good, live.kind)
    }

    @Test
    fun `every connection state has a distinct readable label`() {
        val labels = listOf(
            ConnectionState.Connecting,
            ConnectionState.Connected,
            ConnectionState.Disconnected,
            ConnectionState.Reconnecting(2, 4_000, ConnectionError.NetworkUnavailable),
            ConnectionState.Error(ConnectionError.InvalidApiKey),
        ).map { status(DataMode.LIVE, it).label }
        assertEquals(labels.size, labels.toSet().size)
        assertEquals("Reconnecting in 4s (attempt 2) · No internet connection", labels[3])
        assertEquals("Connection error · Invalid API key", labels[4])
    }

    @Test
    fun `error states use the error colour kind`() {
        assertEquals(StatusKind.Error, status(DataMode.LIVE, ConnectionState.Error(ConnectionError.MissingApiKey)).kind)
        assertEquals(StatusKind.Warning, status(DataMode.LIVE, ConnectionState.Connecting).kind)
        assertEquals(StatusKind.Neutral, status(DataMode.LIVE, ConnectionState.Disconnected).kind)
    }
}
