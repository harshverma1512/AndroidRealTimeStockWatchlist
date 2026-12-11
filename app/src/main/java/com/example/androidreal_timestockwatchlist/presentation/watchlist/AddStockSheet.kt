package com.example.androidreal_timestockwatchlist.presentation.watchlist

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.androidreal_timestockwatchlist.domain.model.StockInfo
import com.example.androidreal_timestockwatchlist.ui.theme.Accent
import com.example.androidreal_timestockwatchlist.ui.theme.Border
import com.example.androidreal_timestockwatchlist.ui.theme.TextSecondary

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AddStockSheet(
    stocks: List<StockInfo>,
    query: String,
    onQueryChange: (String) -> Unit,
    onAdd: (String) -> Unit,
    onDismiss: () -> Unit,
) {
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        containerColor = MaterialTheme.colorScheme.surface,
    ) {
        Column(Modifier.padding(horizontal = 16.dp).navigationBarsPadding()) {
            Text("Add stock", style = MaterialTheme.typography.titleMedium)
            OutlinedTextField(
                value = query,
                onValueChange = onQueryChange,
                modifier = Modifier.fillMaxWidth().padding(vertical = 12.dp).testTag("add_search_field"),
                placeholder = { Text("Search symbol or company") },
                singleLine = true,
                shape = RoundedCornerShape(12.dp),
            )
            if (stocks.isEmpty()) {
                Text(
                    "No stocks available to add.",
                    color = TextSecondary,
                    modifier = Modifier.padding(vertical = 24.dp),
                )
            }
            LazyColumn(Modifier.heightIn(max = 360.dp)) {
                items(stocks, key = { it.symbol }) { stock ->
                    Row(
                        Modifier
                            .fillMaxWidth()
                            .testTag("add_${stock.symbol}")
                            .clickable { onAdd(stock.symbol) }
                            .padding(vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(Modifier.weight(1f)) {
                            Text(stock.symbol, style = MaterialTheme.typography.titleMedium)
                            Text(stock.name, style = MaterialTheme.typography.bodySmall, color = TextSecondary)
                        }
                        Icon(Icons.Filled.Add, contentDescription = "Add ${stock.symbol}", tint = Accent)
                    }
                    HorizontalDivider(color = Border)
                }
            }
        }
    }
}
