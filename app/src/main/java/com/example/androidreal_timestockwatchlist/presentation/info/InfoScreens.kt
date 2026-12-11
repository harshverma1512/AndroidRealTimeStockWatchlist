package com.example.androidreal_timestockwatchlist.presentation.info

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import com.example.androidreal_timestockwatchlist.domain.model.DataMode
import com.example.androidreal_timestockwatchlist.domain.usecase.GetMarketIndicesUseCase
import com.example.androidreal_timestockwatchlist.domain.usecase.ObserveMarketStatusUseCase
import com.example.androidreal_timestockwatchlist.presentation.components.ConnectionStatusBar
import com.example.androidreal_timestockwatchlist.presentation.components.MarketOverviewCard
import com.example.androidreal_timestockwatchlist.presentation.model.MarketIndexUi
import com.example.androidreal_timestockwatchlist.presentation.model.MarketStatusUi
import com.example.androidreal_timestockwatchlist.presentation.model.toUi
import com.example.androidreal_timestockwatchlist.ui.theme.Border
import com.example.androidreal_timestockwatchlist.ui.theme.Negative
import com.example.androidreal_timestockwatchlist.ui.theme.Positive
import com.example.androidreal_timestockwatchlist.ui.theme.TextSecondary
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import javax.inject.Inject

@HiltViewModel
class MarketsViewModel @Inject constructor(getMarketIndices: GetMarketIndicesUseCase) : ViewModel() {
    val indices: List<MarketIndexUi> = getMarketIndices().map { it.toUi() }
}

@HiltViewModel
class ProfileViewModel @Inject constructor(observeMarketStatus: ObserveMarketStatusUseCase) : ViewModel() {
    val status: StateFlow<MarketStatusUi?> = observeMarketStatus()
        .map { it.toUi() }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)
}

@Composable
fun MarketsScreen(viewModel: MarketsViewModel = hiltViewModel()) {
    LazyColumn(
        Modifier.fillMaxSize().testTag("markets_screen"),
        contentPadding = androidx.compose.foundation.layout.PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item { ScreenTitle("Markets") }
        item {
            Text(
                "Index values below are bundled sample data, not live quotes.",
                color = TextSecondary,
                style = MaterialTheme.typography.bodySmall,
            )
        }
        items(viewModel.indices, key = { it.name }) { MarketOverviewCard(it) }
    }
}

private data class SampleHolding(val symbol: String, val shares: Int, val value: String, val pnl: String, val positive: Boolean)

private val sampleHoldings = listOf(
    SampleHolding("AAPL", 25, "$5,746.75", "+$58.75", true),
    SampleHolding("MSFT", 10, "$4,211.50", "-$21.50", false),
    SampleHolding("NVDA", 40, "$5,544.80", "+$108.80", true),
)

@Composable
fun PortfolioScreen() {
    LazyColumn(
        Modifier.fillMaxSize().testTag("portfolio_screen"),
        contentPadding = androidx.compose.foundation.layout.PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item { ScreenTitle("Portfolio") }
        item {
            InfoCard {
                Text("Total value (sample)", color = TextSecondary, style = MaterialTheme.typography.bodySmall)
                Text("$15,503.05", style = MaterialTheme.typography.headlineMedium)
                Text("+$146.05 today", color = Positive, fontWeight = FontWeight.SemiBold)
            }
        }
        item {
            Text(
                "Sample holdings for illustration only. No trading or real account is connected.",
                color = TextSecondary,
                style = MaterialTheme.typography.bodySmall,
            )
        }
        items(sampleHoldings, key = { it.symbol }) { h ->
            InfoCard {
                Row(verticalAlignment = androidx.compose.ui.Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text(h.symbol, style = MaterialTheme.typography.titleMedium)
                        Text("${h.shares} shares", color = TextSecondary, style = MaterialTheme.typography.bodySmall)
                    }
                    Column(horizontalAlignment = androidx.compose.ui.Alignment.End) {
                        Text(h.value, style = MaterialTheme.typography.titleMedium)
                        Text(h.pnl, color = if (h.positive) Positive else Negative, style = MaterialTheme.typography.bodySmall)
                    }
                }
            }
        }
    }
}

@Composable
fun ProfileScreen(viewModel: ProfileViewModel = hiltViewModel()) {
    val status by viewModel.status.collectAsStateWithLifecycle()
    LazyColumn(
        Modifier.fillMaxSize().testTag("profile_screen"),
        contentPadding = androidx.compose.foundation.layout.PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item { ScreenTitle("Profile") }
        item {
            InfoCard {
                Text("Guest trader", style = MaterialTheme.typography.titleMedium)
                Text("Not signed in. Accounts are out of scope for this app.", color = TextSecondary, style = MaterialTheme.typography.bodySmall)
            }
        }
        status?.let { s ->
            item { ConnectionStatusBar(s) }
            item {
                InfoCard {
                    Text("Data source", style = MaterialTheme.typography.titleMedium)
                    Text(
                        if (s.mode == DataMode.DEMO) "DEMO: simulated prices, not real market data."
                        else "LIVE: Finnhub trade stream.",
                        color = TextSecondary,
                        style = MaterialTheme.typography.bodySmall,
                    )
                    Text(
                        if (s.isLiveConfigured) "Finnhub API key: configured" else "Finnhub API key: not configured (set FINNHUB_API_KEY in local.properties)",
                        color = TextSecondary,
                        style = MaterialTheme.typography.bodySmall,
                    )
                    Text("Switch LIVE/DEMO from the Watchlist screen.", color = TextSecondary, style = MaterialTheme.typography.bodySmall)
                }
            }
        }
    }
}

@Composable
private fun ScreenTitle(text: String) {
    Text(text, style = MaterialTheme.typography.titleLarge, modifier = Modifier.padding(top = 8.dp))
}

@Composable
private fun InfoCard(content: @Composable () -> Unit) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, Border),
    ) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) { content() }
    }
}
