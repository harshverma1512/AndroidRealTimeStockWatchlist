package com.example.androidreal_timestockwatchlist.presentation.watchlist

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.androidreal_timestockwatchlist.presentation.components.FlashingPrice
import com.example.androidreal_timestockwatchlist.presentation.components.Sparkline
import com.example.androidreal_timestockwatchlist.presentation.model.StockUiModel
import com.example.androidreal_timestockwatchlist.ui.theme.Border
import com.example.androidreal_timestockwatchlist.ui.theme.Negative
import com.example.androidreal_timestockwatchlist.ui.theme.Positive
import com.example.androidreal_timestockwatchlist.ui.theme.TextSecondary
import kotlinx.coroutines.flow.StateFlow

/**
 * Stateful row: collects ONLY this symbol's flow. A tick for another stock never reaches this
 * composable, and the parent list does not recompose at all when a price changes.
 */
@Composable
fun StockRow(
    quote: StateFlow<StockUiModel>,
    onClick: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val stock by quote.collectAsStateWithLifecycle()
    StockRowContent(stock, onClick, modifier)
}

@Composable
fun StockRowContent(
    stock: StockUiModel,
    onClick: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val trend = if (stock.isPositive) Positive else Negative
    Surface(
        modifier = modifier
            .fillMaxWidth()
            .testTag("row_${stock.symbol}"),
        shape = RoundedCornerShape(14.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, Border),
        onClick = { onClick(stock.symbol) },
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(Modifier.weight(1f)) {
                Text(stock.symbol, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                Text(
                    stock.name,
                    style = MaterialTheme.typography.bodySmall,
                    color = TextSecondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            Sparkline(
                points = stock.history,
                color = trend,
                modifier = Modifier.width(64.dp).height(28.dp).padding(horizontal = 4.dp),
            )
            Column(horizontalAlignment = Alignment.End, modifier = Modifier.width(132.dp)) {
                FlashingPrice(
                    symbol = stock.symbol,
                    text = stock.priceText,
                    direction = stock.direction,
                    tick = stock.tick,
                    dimmed = stock.isSample,
                )
                Text(
                    text = "${stock.changeText}  ${stock.percentText}",
                    modifier = Modifier.testTag("change_${stock.symbol}").padding(end = 6.dp),
                    style = MaterialTheme.typography.bodySmall,
                    color = trend,
                    fontWeight = FontWeight.Medium,
                )
            }
        }
    }
}
