package com.example.androidreal_timestockwatchlist.presentation.stockdetails

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.outlined.StarBorder
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.androidreal_timestockwatchlist.presentation.components.ConnectionStatusBar
import com.example.androidreal_timestockwatchlist.presentation.components.FlashingPrice
import com.example.androidreal_timestockwatchlist.presentation.components.Sparkline
import com.example.androidreal_timestockwatchlist.presentation.model.MarketStatusUi
import com.example.androidreal_timestockwatchlist.presentation.model.StockUiModel
import com.example.androidreal_timestockwatchlist.ui.theme.Accent
import com.example.androidreal_timestockwatchlist.ui.theme.Border
import com.example.androidreal_timestockwatchlist.ui.theme.Negative
import com.example.androidreal_timestockwatchlist.ui.theme.Positive
import com.example.androidreal_timestockwatchlist.ui.theme.TextSecondary

@Composable
fun StockDetailScreen(
    onBack: () -> Unit,
    viewModel: StockDetailViewModel = hiltViewModel(),
) {
    val stock by viewModel.stock.collectAsStateWithLifecycle()
    val inWatchlist by viewModel.isInWatchlist.collectAsStateWithLifecycle()
    val status by viewModel.status.collectAsStateWithLifecycle()
    StockDetailContent(stock, inWatchlist, status, onBack, viewModel::onToggleWatchlist)
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun StockDetailContent(
    stock: StockUiModel,
    isInWatchlist: Boolean,
    status: MarketStatusUi?,
    onBack: () -> Unit,
    onToggleWatchlist: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val trend = if (stock.isPositive) Positive else Negative
    Scaffold(
        modifier = modifier.testTag("stock_detail"),
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            TopAppBar(
                title = { Text(stock.symbol, fontWeight = FontWeight.Bold) },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                    }
                },
                actions = {
                    IconButton(onClick = onToggleWatchlist, modifier = Modifier.testTag("toggle_watchlist")) {
                        Icon(
                            if (isInWatchlist) Icons.Filled.Star else Icons.Outlined.StarBorder,
                            contentDescription = if (isInWatchlist) "Remove from watchlist" else "Add to watchlist",
                            tint = if (isInWatchlist) Accent else TextSecondary,
                        )
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = MaterialTheme.colorScheme.background),
            )
        },
    ) { padding ->
        Column(
            Modifier
                .fillMaxSize()
                .padding(padding)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            status?.let { ConnectionStatusBar(it) }
            Column {
                Text(stock.name, color = TextSecondary, style = MaterialTheme.typography.bodyMedium)
                FlashingPrice(
                    symbol = stock.symbol,
                    text = stock.priceText,
                    direction = stock.direction,
                    tick = stock.tick,
                    textStyle = MaterialTheme.typography.headlineMedium.copy(fontWeight = FontWeight.Bold),
                    dimmed = stock.isSample,
                    modifier = Modifier.padding(start = 0.dp),
                )
                Text(
                    "${stock.changeText}  (${stock.percentText})",
                    color = trend,
                    fontWeight = FontWeight.SemiBold,
                    modifier = Modifier.testTag("detail_change"),
                )
                if (stock.isSample) {
                    Text("Sample price until the first update arrives", style = MaterialTheme.typography.bodySmall, color = TextSecondary)
                }
            }
            Card(
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = BorderStroke(1.dp, Border),
            ) {
                Column(Modifier.padding(16.dp)) {
                    Text("Price movement", style = MaterialTheme.typography.titleMedium)
                    Spacer(Modifier.height(12.dp))
                    Sparkline(
                        points = stock.history,
                        color = trend,
                        filled = true,
                        strokeWidth = 2.dp,
                        modifier = Modifier.fillMaxWidth().height(200.dp).testTag("price_chart"),
                    )
                }
            }
            StatsGrid(stock)
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                Button(
                    onClick = {},
                    modifier = Modifier.weight(1f).height(52.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = Positive, contentColor = Color.White),
                    shape = RoundedCornerShape(12.dp),
                ) { Text("Buy", fontWeight = FontWeight.Bold) }
                Button(
                    onClick = {},
                    modifier = Modifier.weight(1f).height(52.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = Negative, contentColor = Color.White),
                    shape = RoundedCornerShape(12.dp),
                ) { Text("Sell", fontWeight = FontWeight.Bold) }
            }
            Text(
                "Buy and Sell are visual only. No orders are placed.",
                style = MaterialTheme.typography.bodySmall,
                color = TextSecondary,
            )
            Spacer(Modifier.height(16.dp))
        }
    }
}

@Composable
private fun StatsGrid(stock: StockUiModel) {
    Card(
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, Border),
    ) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Row {
                Stat("Open", stock.openText, Modifier.weight(1f))
                Stat("Previous close", stock.previousCloseText, Modifier.weight(1f))
            }
            Row {
                Stat("Day high", stock.highText, Modifier.weight(1f))
                Stat("Day low", stock.lowText, Modifier.weight(1f))
            }
        }
    }
}

@Composable
private fun Stat(label: String, value: String, modifier: Modifier = Modifier) {
    Column(modifier.testTag("stat_$label")) {
        Text(label, style = MaterialTheme.typography.bodySmall, color = TextSecondary)
        Text(value, style = MaterialTheme.typography.titleMedium)
    }
}
