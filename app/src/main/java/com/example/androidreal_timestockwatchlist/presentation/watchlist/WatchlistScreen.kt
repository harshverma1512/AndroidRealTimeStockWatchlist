package com.example.androidreal_timestockwatchlist.presentation.watchlist

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.outlined.AccountCircle
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SwipeToDismissBox
import androidx.compose.material3.SwipeToDismissBoxValue
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.rememberSwipeToDismissBoxState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.androidreal_timestockwatchlist.domain.model.DataMode
import com.example.androidreal_timestockwatchlist.domain.model.StockInfo
import com.example.androidreal_timestockwatchlist.presentation.components.ConnectionIndicator
import com.example.androidreal_timestockwatchlist.presentation.components.MarketOverviewCard
import com.example.androidreal_timestockwatchlist.presentation.model.StockUiModel
import com.example.androidreal_timestockwatchlist.ui.theme.Negative
import com.example.androidreal_timestockwatchlist.ui.theme.TextSecondary
import kotlinx.coroutines.flow.StateFlow

@Composable
fun WatchlistScreen(
    onStockClick: (String) -> Unit,
    onProfileClick: () -> Unit,
    viewModel: WatchlistViewModel = hiltViewModel(),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val addable by viewModel.addableStocks.collectAsStateWithLifecycle()
    val addQuery by viewModel.addSheetQuery.collectAsStateWithLifecycle()

    WatchlistContent(
        state = state,
        quoteFor = viewModel::quote,
        addableStocks = addable,
        addQuery = addQuery,
        onStockClick = onStockClick,
        onProfileClick = onProfileClick,
        onSearchToggle = viewModel::onSearchToggle,
        onSearchQueryChange = viewModel::onSearchQueryChange,
        onAddQueryChange = viewModel::onAddQueryChange,
        onAdd = viewModel::onAdd,
        onRemove = viewModel::onRemove,
        onModeSelected = viewModel::onModeSelected,
    )
}

/** Stateless content: easy to preview and to test with fake per-stock flows. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun WatchlistContent(
    state: WatchlistUiState,
    quoteFor: (String) -> StateFlow<StockUiModel>,
    addableStocks: List<StockInfo>,
    addQuery: String,
    onStockClick: (String) -> Unit,
    onProfileClick: () -> Unit,
    onSearchToggle: () -> Unit,
    onSearchQueryChange: (String) -> Unit,
    onAddQueryChange: (String) -> Unit,
    onAdd: (String) -> Unit,
    onRemove: (String) -> Unit,
    onModeSelected: (DataMode) -> Unit,
    modifier: Modifier = Modifier,
) {
    var showAddSheet by remember { mutableStateOf(false) }

    Scaffold(
        modifier = modifier,
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            TopAppBar(
                title = { Text("MarketPulse", style = MaterialTheme.typography.titleLarge) },
                actions = {
                    ConnectionIndicator(state.status)
                    IconButton(onClick = onSearchToggle, modifier = Modifier.testTag("search_button")) {
                        Icon(
                            if (state.isSearchActive) Icons.Filled.Close else Icons.Filled.Search,
                            contentDescription = "Search watchlist",
                        )
                    }
                    IconButton(onClick = onProfileClick) {
                        Icon(Icons.Outlined.AccountCircle, contentDescription = "Profile and settings")
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = MaterialTheme.colorScheme.background),
            )
        },
    ) { padding ->
        LazyColumn(
            modifier = Modifier.fillMaxSize().padding(padding).testTag("watchlist"),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            state.overview?.let { overview ->
                item(key = "overview") { MarketOverviewCard(overview) }
            }
            item(key = "header") {
                WatchlistHeader(state.totalCount, onAddClick = { showAddSheet = true })
            }
            if (state.isSearchActive) {
                item(key = "search") {
                    OutlinedTextField(
                        value = state.searchQuery,
                        onValueChange = onSearchQueryChange,
                        modifier = Modifier.fillMaxWidth().testTag("search_field"),
                        placeholder = { Text("Search by name or symbol") },
                        singleLine = true,
                        shape = RoundedCornerShape(12.dp),
                        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                    )
                }
            }
            if (state.visibleSymbols.isEmpty()) {
                item(key = "empty") { EmptyState(isSearching = state.searchQuery.isNotBlank()) }
            }
            // Stable key = symbol: rows keep their identity (and animation state) across list changes.
            items(state.visibleSymbols, key = { it }) { symbol ->
                SwipeToRemove(onRemove = { onRemove(symbol) }, modifier = Modifier.animateItem()) {
                    StockRow(quote = quoteFor(symbol), onClick = onStockClick)
                }
            }
        }
    }

    if (showAddSheet) {
        AddStockSheet(
            stocks = addableStocks,
            query = addQuery,
            onQueryChange = onAddQueryChange,
            onAdd = onAdd,
            onDismiss = {
                showAddSheet = false
                onAddQueryChange("")
            },
        )
    }
}

@Composable
private fun WatchlistHeader(count: Int, onAddClick: () -> Unit) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text("Watchlist ($count)", style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f))
        TextButton(onClick = onAddClick, modifier = Modifier.testTag("add_stock_button")) {
            Icon(Icons.Filled.Add, contentDescription = null)
            Text("Add stock")
        }
    }
}

@Composable
private fun EmptyState(isSearching: Boolean) {
    Box(Modifier.fillMaxWidth().padding(32.dp), contentAlignment = Alignment.Center) {
        Text(
            if (isSearching) "No stocks match your search." else "Your watchlist is empty. Tap “Add stock”.",
            color = TextSecondary,
            style = MaterialTheme.typography.bodyMedium,
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun SwipeToRemove(
    onRemove: () -> Unit,
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit,
) {
    val dismissState = rememberSwipeToDismissBoxState(
        confirmValueChange = { value ->
            if (value == SwipeToDismissBoxValue.EndToStart) {
                onRemove()
                true
            } else {
                false
            }
        },
    )
    SwipeToDismissBox(
        state = dismissState,
        modifier = modifier,
        enableDismissFromStartToEnd = false,
        backgroundContent = {
            Box(
                Modifier
                    .fillMaxSize()
                    .background(Negative.copy(alpha = 0.85f), RoundedCornerShape(14.dp)),
                contentAlignment = Alignment.CenterEnd,
            ) {
                Icon(
                    Icons.Filled.Delete,
                    contentDescription = "Remove from watchlist",
                    tint = Color.White,
                    modifier = Modifier.padding(end = 20.dp),
                )
            }
        },
        content = { content() },
    )
}
