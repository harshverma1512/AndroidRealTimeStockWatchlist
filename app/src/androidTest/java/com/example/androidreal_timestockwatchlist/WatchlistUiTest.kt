package com.example.androidreal_timestockwatchlist

import androidx.compose.runtime.Composable
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollToNode
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import androidx.navigation.toRoute
import androidx.navigation.NavController
import com.example.androidreal_timestockwatchlist.domain.model.ConnectionError
import com.example.androidreal_timestockwatchlist.domain.model.ConnectionState
import com.example.androidreal_timestockwatchlist.domain.model.DataMode
import com.example.androidreal_timestockwatchlist.domain.model.MarketStatus
import com.example.androidreal_timestockwatchlist.domain.model.PriceDirection
import com.example.androidreal_timestockwatchlist.presentation.model.MarketIndexUi
import com.example.androidreal_timestockwatchlist.presentation.model.MarketStatusUi
import com.example.androidreal_timestockwatchlist.presentation.model.StockUiModel
import com.example.androidreal_timestockwatchlist.presentation.model.toUi
import com.example.androidreal_timestockwatchlist.presentation.navigation.StockDetailRoute
import com.example.androidreal_timestockwatchlist.presentation.navigation.WatchlistRoute
import com.example.androidreal_timestockwatchlist.presentation.stockdetails.StockDetailContent
import com.example.androidreal_timestockwatchlist.presentation.watchlist.WatchlistContent
import com.example.androidreal_timestockwatchlist.presentation.watchlist.WatchlistUiState
import com.example.androidreal_timestockwatchlist.ui.theme.MarketPulseTheme
import kotlinx.coroutines.flow.MutableStateFlow
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test

class WatchlistUiTest {

    @get:Rule
    val composeRule = createComposeRule()

    private val symbols = listOf("AAPL", "MSFT", "NVDA", "AMZN", "GOOGL", "TSLA", "META", "NFLX")

    private val flows = symbols.associateWith { MutableStateFlow(model(it, 100.0)) }

    private fun model(
        symbol: String,
        price: Double,
        direction: PriceDirection = PriceDirection.NONE,
        tick: Long = 0,
    ) = StockUiModel(
        symbol = symbol, name = "$symbol Corp.", priceText = String.format("%.2f", price),
        changeText = "+1.00", percentText = "+1.00%", isPositive = true, direction = direction, tick = tick,
        openText = "99.00", previousCloseText = "99.00", highText = "101.00", lowText = "98.00",
        history = listOf(98f, 99f, 100f, price.toFloat()), isSample = false,
    )

    private fun demoStatus(state: ConnectionState = ConnectionState.Connected): MarketStatusUi =
        MarketStatus(DataMode.DEMO, state, isLiveConfigured = false).toUi()

    private val overview = MarketIndexUi("S&P 500", "5,987.42", "+36.95", "+0.62%", true)

    @Composable
    private fun Watchlist(
        status: MarketStatusUi = demoStatus(),
        onStockClick: (String) -> Unit = {},
        onModeSelected: (DataMode) -> Unit = {},
    ) = MarketPulseTheme {
        WatchlistContent(
            state = WatchlistUiState(
                visibleSymbols = symbols, totalCount = symbols.size, status = status, overview = overview,
            ),
            quoteFor = { flows.getValue(it) },
            addableStocks = emptyList(), addQuery = "",
            onStockClick = onStockClick, onProfileClick = {}, onSearchToggle = {}, onSearchQueryChange = {},
            onAddQueryChange = {}, onAdd = {}, onRemove = {}, onModeSelected = onModeSelected,
        )
    }

    private fun scrollTo(symbol: String) {
        composeRule.onNodeWithTag("watchlist").performScrollToNode(hasTestTag("row_$symbol"))
    }

    @Test
    fun watchlistDisplaysAllConfiguredStocks() {
        composeRule.setContent { Watchlist() }
        symbols.forEach {
            scrollTo(it)
            composeRule.onNodeWithTag("row_$it").assertIsDisplayed()
        }
    }

    @Test
    fun priceIncreaseShowsUpIndicator() {
        composeRule.setContent { Watchlist() }
        flows.getValue("AAPL").value = model("AAPL", 101.0, PriceDirection.UP, tick = 1)
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("arrow_up_AAPL", useUnmergedTree = true).assertExists()
        composeRule.onNodeWithTag("arrow_down_AAPL", useUnmergedTree = true).assertDoesNotExist()
        composeRule.onNodeWithTag("price_AAPL", useUnmergedTree = true).assertExists()
    }

    @Test
    fun priceDecreaseShowsDownIndicator() {
        composeRule.setContent { Watchlist() }
        flows.getValue("MSFT").value = model("MSFT", 99.0, PriceDirection.DOWN, tick = 1)
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("arrow_down_MSFT", useUnmergedTree = true).assertExists()
        composeRule.onNodeWithTag("arrow_up_MSFT", useUnmergedTree = true).assertDoesNotExist()
    }

    @Test
    fun directionChangesAreReflected() {
        composeRule.setContent { Watchlist() }
        val aapl = flows.getValue("AAPL")
        aapl.value = model("AAPL", 101.0, PriceDirection.UP, 1); composeRule.waitForIdle()
        composeRule.onNodeWithTag("arrow_up_AAPL", useUnmergedTree = true).assertExists()
        aapl.value = model("AAPL", 100.5, PriceDirection.DOWN, 2); composeRule.waitForIdle()
        composeRule.onNodeWithTag("arrow_down_AAPL", useUnmergedTree = true).assertExists()
        composeRule.onNodeWithTag("arrow_up_AAPL", useUnmergedTree = true).assertDoesNotExist()
    }

    @Test
    fun rapidUpdatesEndInCorrectState() {
        composeRule.setContent { Watchlist() }
        val nvda = flows.getValue("NVDA")
        scrollTo("NVDA")
        for (i in 1..200) {
            val direction = if (i % 2 == 0) PriceDirection.DOWN else PriceDirection.UP
            nvda.value = model("NVDA", 100.0 + i, direction, tick = i.toLong())
        }
        // Last update (i = 200) is a DOWN move to 300.00.
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("price_NVDA", useUnmergedTree = true).assertExists()
        composeRule.onNodeWithText("300.00", useUnmergedTree = true).assertExists()
        composeRule.onNodeWithTag("arrow_down_NVDA", useUnmergedTree = true).assertExists()
        composeRule.onNodeWithTag("arrow_up_NVDA", useUnmergedTree = true).assertDoesNotExist()
    }

    @Test
    fun updatesToOneStockDoNotChangeAnother() {
        composeRule.setContent { Watchlist() }
        flows.getValue("AAPL").value = model("AAPL", 150.0, PriceDirection.UP, 1)
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("arrow_up_MSFT", useUnmergedTree = true).assertDoesNotExist()
        composeRule.onNodeWithTag("arrow_down_MSFT", useUnmergedTree = true).assertDoesNotExist()
    }

    @Test
    fun connectionStatusIsDisplayed() {
        composeRule.setContent { Watchlist(status = demoStatus(ConnectionState.Connected)) }
        composeRule.onNodeWithTag("connection_indicator").assertIsDisplayed()
        composeRule.onNodeWithText("DEMO").assertIsDisplayed()
        composeRule.onNodeWithText("Connected · Simulated DEMO prices").assertIsDisplayed()
    }

    @Test
    fun reconnectingAndErrorStatesAreDisplayed() {
        composeRule.setContent {
            Watchlist(
                status = MarketStatus(
                    DataMode.LIVE,
                    ConnectionState.Reconnecting(2, 2_000, ConnectionError.ConnectionLost),
                    true,
                ).toUi(),
            )
        }
        composeRule.onNodeWithText("Reconnecting in 2s (attempt 2) · Connection lost").assertIsDisplayed()
        composeRule.onNodeWithText("LIVE").assertIsDisplayed()
    }

    @Test
    fun invalidApiKeyErrorIsDisplayed() {
        composeRule.setContent {
            Watchlist(status = MarketStatus(DataMode.LIVE, ConnectionState.Error(ConnectionError.InvalidApiKey), true).toUi())
        }
        composeRule.onNodeWithText("Connection error · Invalid API key").assertIsDisplayed()
    }

    @Test
    fun modeSwitchReportsUserSelection() {
        var selected: DataMode? = null
        composeRule.setContent { Watchlist(onModeSelected = { selected = it }) }
        composeRule.onNodeWithTag("mode_LIVE").performClick()
        assertEquals(DataMode.LIVE, selected)
    }

    @Test
    fun tappingAStockOpensItsDetailScreen() {
        lateinit var navController: NavController
        composeRule.setContent {
            val nav = rememberNavController().also { navController = it }
            NavHost(nav, startDestination = WatchlistRoute) {
                composable<WatchlistRoute> {
                    Watchlist(onStockClick = { nav.navigate(StockDetailRoute(it)) })
                }
                composable<StockDetailRoute> { entry ->
                    val symbol = entry.toRoute<StockDetailRoute>().symbol
                    MarketPulseTheme {
                        StockDetailContent(
                            stock = flows.getValue(symbol).value,
                            isInWatchlist = true,
                            status = demoStatus(),
                            onBack = { nav.popBackStack() },
                            onToggleWatchlist = {},
                        )
                    }
                }
            }
        }
        composeRule.onNodeWithTag("row_TSLA").let { scrollTo("TSLA"); it.performClick() }
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("stock_detail").assertIsDisplayed()
        composeRule.onNodeWithText("TSLA").assertIsDisplayed()
        composeRule.onNodeWithTag("price_chart").assertIsDisplayed()
        assertEquals(true, navController.currentBackStackEntry?.destination?.route?.contains("StockDetailRoute"))
    }
}
