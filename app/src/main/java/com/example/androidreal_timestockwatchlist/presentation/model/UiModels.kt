package com.example.androidreal_timestockwatchlist.presentation.model

import androidx.compose.runtime.Immutable
import com.example.androidreal_timestockwatchlist.domain.model.ConnectionError
import com.example.androidreal_timestockwatchlist.domain.model.ConnectionState
import com.example.androidreal_timestockwatchlist.domain.model.DataMode
import com.example.androidreal_timestockwatchlist.domain.model.MarketIndex
import com.example.androidreal_timestockwatchlist.domain.model.MarketStatus
import com.example.androidreal_timestockwatchlist.domain.model.PriceDirection
import com.example.androidreal_timestockwatchlist.domain.model.StockQuote
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.transform
import kotlinx.coroutines.flow.stateIn
import java.util.Locale

/**
 * Display model of one stock. All text is formatted outside composition.
 * @Immutable holds: every property is a val of an immutable type, and [history] is a list
 * that is only ever replaced by a new instance, never mutated.
 */
@Immutable
data class StockUiModel(
    val symbol: String,
    val name: String,
    val priceText: String,
    val changeText: String,
    val percentText: String,
    val isPositive: Boolean,
    val direction: PriceDirection,
    val tick: Long,
    val openText: String,
    val previousCloseText: String,
    val highText: String,
    val lowText: String,
    val history: List<Float>,
    val isSample: Boolean,
)

@Immutable
data class MarketIndexUi(
    val name: String,
    val valueText: String,
    val changeText: String,
    val percentText: String,
    val isPositive: Boolean,
)

enum class StatusKind { Good, Warning, Error, Neutral }

@Immutable
data class MarketStatusUi(
    val mode: DataMode,
    val badge: String,
    val label: String,
    val kind: StatusKind,
    val isLiveConfigured: Boolean,
)

private fun price(value: Double) = String.format(Locale.US, "%,.2f", value)
private fun signed(value: Double) = String.format(Locale.US, "%+,.2f", value)
private fun percent(value: Double) = String.format(Locale.US, "%+.2f%%", value)

fun StockQuote.toUiModel(): StockUiModel = StockUiModel(
    symbol = symbol,
    name = name,
    priceText = price(price),
    changeText = signed(change),
    percentText = percent(changePercent),
    isPositive = change >= 0.0,
    direction = direction,
    tick = tick,
    openText = price(open),
    previousCloseText = price(previousClose),
    highText = price(dayHigh),
    lowText = price(dayLow),
    history = history,
    isSample = isSample,
)

fun MarketIndex.toUi(): MarketIndexUi = MarketIndexUi(
    name = name,
    valueText = price(value),
    changeText = signed(change),
    percentText = percent(changePercent),
    isPositive = change >= 0.0,
)

fun MarketStatus.toUi(): MarketStatusUi {
    val simulated = mode == DataMode.DEMO
    val (label, kind) = when (val c = connection) {
        ConnectionState.Connected ->
            (if (simulated) "Connected · Simulated DEMO prices" else "Connected · Live market data") to StatusKind.Good
        ConnectionState.Connecting -> "Connecting…" to StatusKind.Warning
        ConnectionState.Disconnected -> "Disconnected" to StatusKind.Neutral
        is ConnectionState.Reconnecting -> {
            val seconds = (c.delayMillis + 999) / 1000
            val cause = c.cause?.let { " · ${it.describe()}" }.orEmpty()
            "Reconnecting in ${seconds}s (attempt ${c.attempt})$cause" to StatusKind.Warning
        }
        is ConnectionState.Error -> "Connection error · ${c.error.describe()}" to StatusKind.Error
    }
    return MarketStatusUi(
        mode = mode,
        badge = if (simulated) "DEMO" else "LIVE",
        label = label,
        kind = kind,
        isLiveConfigured = isLiveConfigured,
    )
}

private fun ConnectionError.describe(): String = when (this) {
    ConnectionError.MissingApiKey -> "No API key configured. Add FINNHUB_API_KEY or switch to DEMO"
    ConnectionError.InvalidApiKey -> "Invalid API key"
    ConnectionError.NetworkUnavailable -> "No internet connection"
    ConnectionError.RateLimited -> "Rate limited by provider"
    ConnectionError.ConnectionLost -> "Connection lost"
    ConnectionError.Unknown -> "Unexpected error"
}

const val UI_THROTTLE_MILLIS = 100L

/**
 * Maps a per-stock quote flow to a UI-model [StateFlow], emitting at most one model per
 * [throttleMillis]. A StateFlow collector that sleeps after each element naturally sees only the
 * latest value on its next read, so bursts collapse and the final value is never dropped. This keeps rapid ticks from queuing up animations or recompositions.
 */
fun StateFlow<StockQuote>.toUiModelState(
    scope: CoroutineScope,
    throttleMillis: Long = UI_THROTTLE_MILLIS,
): StateFlow<StockUiModel> = map { it.toUiModel() }
    .transform { model ->
        emit(model) // publish immediately, then sleep: the next read picks up only the latest value
        delay(throttleMillis)
    }
    .stateIn(scope, SharingStarted.WhileSubscribed(5_000), value.toUiModel())
