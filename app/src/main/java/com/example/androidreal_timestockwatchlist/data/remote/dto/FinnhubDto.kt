package com.example.androidreal_timestockwatchlist.data.remote.dto

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

/** Every field is nullable/defaulted: provider messages are untrusted input. */
@Serializable
data class FinnhubMessageDto(
    val type: String? = null,
    val data: List<TradeDto>? = null,
    val msg: String? = null,
)

@Serializable
data class TradeDto(
    @SerialName("s") val symbol: String? = null,
    @SerialName("p") val price: Double? = null,
    @SerialName("t") val timestamp: Long? = null,
    @SerialName("v") val volume: Double? = null,
)

@Serializable
data class SubscriptionRequestDto(val type: String, val symbol: String)

/** Response of GET /api/v1/quote. Unknown symbols come back as zeros. */
@Serializable
data class QuoteResponseDto(
    @SerialName("c") val current: Double? = null,
    @SerialName("h") val high: Double? = null,
    @SerialName("l") val low: Double? = null,
    @SerialName("o") val open: Double? = null,
    @SerialName("pc") val previousClose: Double? = null,
)
