package com.example.androidreal_timestockwatchlist.domain.model

enum class DataMode { LIVE, DEMO }

enum class ConnectionError {
    MissingApiKey,
    InvalidApiKey,
    NetworkUnavailable,
    RateLimited,
    ConnectionLost,
    Unknown,
}

sealed interface ConnectionState {
    data object Disconnected : ConnectionState
    data object Connecting : ConnectionState
    data object Connected : ConnectionState

    /** Waiting [delayMillis] before reconnect attempt number [attempt]. */
    data class Reconnecting(
        val attempt: Int,
        val delayMillis: Long,
        val cause: ConnectionError?,
    ) : ConnectionState

    /** Terminal or user-actionable error (no automatic retry is running). */
    data class Error(val error: ConnectionError) : ConnectionState
}

data class MarketStatus(
    val mode: DataMode,
    val connection: ConnectionState,
    val isLiveConfigured: Boolean,
)

data class MarketIndex(
    val name: String,
    val value: Double,
    val change: Double,
    val changePercent: Double,
)
