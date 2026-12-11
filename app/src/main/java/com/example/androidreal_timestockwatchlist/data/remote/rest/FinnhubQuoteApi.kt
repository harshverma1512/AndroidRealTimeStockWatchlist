package com.example.androidreal_timestockwatchlist.data.remote.rest

import com.example.androidreal_timestockwatchlist.data.mapper.toSnapshot
import com.example.androidreal_timestockwatchlist.data.remote.dto.QuoteResponseDto
import com.example.androidreal_timestockwatchlist.domain.model.QuoteSnapshot
import com.example.androidreal_timestockwatchlist.domain.repository.QuoteSnapshotSource
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import okhttp3.Call
import okhttp3.HttpUrl.Companion.toHttpUrl
import okhttp3.Request
import java.io.IOException

/** Best-effort baseline (previous close, open, day range) via GET /api/v1/quote. */
class FinnhubQuoteApi(
    private val callFactory: Call.Factory,
    private val apiKey: String,
    private val json: Json,
    private val baseUrl: String = "https://finnhub.io/api/v1",
) : QuoteSnapshotSource {

    override suspend fun fetch(symbol: String): QuoteSnapshot? {
        if (apiKey.isBlank()) return null
        return withContext(Dispatchers.IO) {
            val url = baseUrl.toHttpUrl().newBuilder()
                .addPathSegment("quote")
                .addQueryParameter("symbol", symbol)
                .addQueryParameter("token", apiKey)
                .build()
            try {
                callFactory.newCall(Request.Builder().url(url).build()).execute().use { response ->
                    if (!response.isSuccessful) return@use null
                    json.decodeFromString<QuoteResponseDto>(response.body.string()).toSnapshot(symbol)
                }
            } catch (_: IOException) {
                null
            } catch (_: IllegalArgumentException) {
                null // kotlinx.serialization.SerializationException extends IllegalArgumentException
            }
        }
    }
}
