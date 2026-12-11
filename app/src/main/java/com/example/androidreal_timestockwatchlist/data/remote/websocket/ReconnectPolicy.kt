package com.example.androidreal_timestockwatchlist.data.remote.websocket

/** Exponential backoff: base, 2*base, 4*base ... capped at [maxDelayMillis]. */
class ReconnectPolicy(
    private val baseDelayMillis: Long = 1_000L,
    private val maxDelayMillis: Long = 30_000L,
) {
    /** [attempt] is 1-based. */
    fun delayFor(attempt: Int): Long {
        val exponent = (attempt - 1).coerceIn(0, 20)
        return (baseDelayMillis shl exponent).coerceAtMost(maxDelayMillis)
    }
}
