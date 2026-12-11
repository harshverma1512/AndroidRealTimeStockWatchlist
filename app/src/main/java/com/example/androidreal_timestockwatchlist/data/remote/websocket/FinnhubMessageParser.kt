package com.example.androidreal_timestockwatchlist.data.remote.websocket

import com.example.androidreal_timestockwatchlist.data.mapper.toDomain
import com.example.androidreal_timestockwatchlist.data.remote.dto.FinnhubMessageDto
import com.example.androidreal_timestockwatchlist.domain.model.StockPriceUpdate
import kotlinx.serialization.json.Json

sealed interface ParsedMessage {
    data class Trades(val updates: List<StockPriceUpdate>) : ParsedMessage
    data class ProviderError(val message: String) : ParsedMessage
    /** Pings, empty payloads, malformed JSON and unknown message types. */
    data object Ignored : ParsedMessage
}

/** Never throws: malformed or unexpected messages become [ParsedMessage.Ignored]. */
class FinnhubMessageParser(private val json: Json = DefaultJson) {

    fun parse(text: String): ParsedMessage {
        if (text.isBlank()) return ParsedMessage.Ignored
        val dto = try {
            json.decodeFromString<FinnhubMessageDto>(text)
        } catch (_: Exception) {
            return ParsedMessage.Ignored
        }
        return when (dto.type) {
            "trade" -> {
                val updates = dto.data.orEmpty().mapNotNull { it.toDomain() }
                if (updates.isEmpty()) ParsedMessage.Ignored else ParsedMessage.Trades(updates)
            }
            "error" -> ParsedMessage.ProviderError(dto.msg.orEmpty())
            else -> ParsedMessage.Ignored
        }
    }

    companion object {
        val DefaultJson = Json {
            ignoreUnknownKeys = true
            isLenient = true
            coerceInputValues = true
            explicitNulls = false
        }
    }
}
