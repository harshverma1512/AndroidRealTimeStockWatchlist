package com.example.androidreal_timestockwatchlist.presentation

import com.example.androidreal_timestockwatchlist.data.repository.StockRepositoryImpl
import com.example.androidreal_timestockwatchlist.domain.model.DataMode
import com.example.androidreal_timestockwatchlist.domain.model.PriceDirection
import com.example.androidreal_timestockwatchlist.domain.usecase.AddToWatchlistUseCase
import com.example.androidreal_timestockwatchlist.domain.usecase.GetMarketIndicesUseCase
import com.example.androidreal_timestockwatchlist.domain.usecase.ObserveAddableStocksUseCase
import com.example.androidreal_timestockwatchlist.domain.usecase.ObserveMarketStatusUseCase
import com.example.androidreal_timestockwatchlist.domain.usecase.ObserveQuoteUseCase
import com.example.androidreal_timestockwatchlist.domain.usecase.ObserveWatchlistUseCase
import com.example.androidreal_timestockwatchlist.domain.usecase.RemoveFromWatchlistUseCase
import com.example.androidreal_timestockwatchlist.domain.usecase.SearchStocksUseCase
import com.example.androidreal_timestockwatchlist.domain.usecase.SetDataModeUseCase
import com.example.androidreal_timestockwatchlist.presentation.model.StatusKind
import com.example.androidreal_timestockwatchlist.presentation.model.StockUiModel
import com.example.androidreal_timestockwatchlist.presentation.model.UI_THROTTLE_MILLIS
import com.example.androidreal_timestockwatchlist.presentation.watchlist.WatchlistViewModel
import com.example.androidreal_timestockwatchlist.testutil.FakeDataSource
import com.example.androidreal_timestockwatchlist.testutil.FakeSnapshotSource
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class WatchlistViewModelTest {

    private val live = FakeDataSource()
    private val demo = FakeDataSource()

    @Before
    fun setUp() {
        Dispatchers.setMain(UnconfinedTestDispatcher())
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
    }

    private class Env(val repo: StockRepositoryImpl, val vm: WatchlistViewModel)

    private fun TestScope.env(): Env {
        val repo = StockRepositoryImpl(live, demo, FakeSnapshotSource(), true, backgroundScope, DataMode.DEMO)
        val search = SearchStocksUseCase()
        val vm = WatchlistViewModel(
            observeWatchlist = ObserveWatchlistUseCase(repo),
            observeMarketStatus = ObserveMarketStatusUseCase(repo),
            observeAddableStocks = ObserveAddableStocksUseCase(repo, search),
            getMarketIndices = GetMarketIndicesUseCase(repo),
            observeQuote = ObserveQuoteUseCase(repo),
            searchStocks = search,
            addToWatchlist = AddToWatchlistUseCase(repo),
            removeFromWatchlist = RemoveFromWatchlistUseCase(repo),
            setDataMode = SetDataModeUseCase(repo),
        )
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { vm.uiState.collect {} }
        backgroundScope.launch { repo.maintainConnection() }
        runCurrent()
        return Env(repo, vm)
    }

    @Test
    fun `initial state lists the eight default stocks with demo connection status`() = runTest {
        val vm = env().vm
        val state = vm.uiState.value
        assertEquals(listOf("AAPL", "MSFT", "NVDA", "AMZN", "GOOGL", "TSLA", "META", "NFLX"), state.visibleSymbols)
        assertEquals(8, state.totalCount)
        assertEquals("DEMO", state.status.badge)
        assertEquals(StatusKind.Good, state.status.kind)
        assertTrue(state.status.label.contains("DEMO"))
        assertTrue(state.overview != null)
    }

    @Test
    fun `search filters by name and symbol and clears when closed`() = runTest {
        val vm = env().vm
        vm.onSearchToggle()
        vm.onSearchQueryChange("tesla")
        assertEquals(listOf("TSLA"), vm.uiState.value.visibleSymbols)
        vm.onSearchQueryChange("aa")
        assertEquals(listOf("AAPL"), vm.uiState.value.visibleSymbols)
        vm.onSearchQueryChange("zzzz")
        assertTrue(vm.uiState.value.visibleSymbols.isEmpty())

        vm.onSearchToggle()
        assertEquals("", vm.uiState.value.searchQuery)
        assertEquals(8, vm.uiState.value.visibleSymbols.size)
    }

    @Test
    fun `remove and add update the list`() = runTest {
        val vm = env().vm
        vm.onRemove("AAPL")
        assertEquals(7, vm.uiState.value.totalCount)
        assertTrue("AAPL" !in vm.uiState.value.visibleSymbols)

        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { vm.addableStocks.collect {} }
        runCurrent()
        assertTrue(vm.addableStocks.value.any { it.symbol == "AAPL" })
        vm.onAdd("AAPL")
        assertEquals(8, vm.uiState.value.totalCount)
    }

    @Test
    fun `add list is searchable and excludes stocks already watched`() = runTest {
        val vm = env().vm
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { vm.addableStocks.collect {} }
        runCurrent()
        assertTrue(vm.addableStocks.value.none { it.symbol == "AAPL" })
        vm.onAddQueryChange("uber")
        assertEquals(listOf("UBER"), vm.addableStocks.value.map { it.symbol })
    }

    @Test
    fun `per stock ui model follows price updates with direction`() = runTest {
        val env = env()
        val flow = env.vm.quote("AAPL")
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { flow.collect {} }
        runCurrent()
        val base = env.repo.observeQuote("AAPL").value.price

        demo.emit("AAPL", base + 1.0); runCurrent()
        advanceTimeBy(UI_THROTTLE_MILLIS + 1); runCurrent()
        assertEquals(PriceDirection.UP, flow.value.direction)
        assertEquals(String.format("%,.2f", base + 1.0), flow.value.priceText)

        demo.emit("AAPL", base - 1.0); runCurrent()
        advanceTimeBy(UI_THROTTLE_MILLIS + 1); runCurrent()
        assertEquals(PriceDirection.DOWN, flow.value.direction)
        assertEquals(String.format("%,.2f", base - 1.0), flow.value.priceText)
    }

    @Test
    fun `rapid updates are throttled but the final ui state is correct`() = runTest {
        val env = env()
        val flow = env.vm.quote("MSFT")
        val seen = mutableListOf<StockUiModel>()
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { flow.collect { seen += it } }
        runCurrent()

        // 300 ticks within the same virtual millisecond.
        for (i in 1..300) demo.emit("MSFT", 500.0 + i)
        runCurrent()
        advanceTimeBy(UI_THROTTLE_MILLIS * 3); runCurrent()

        assertEquals("800.00", flow.value.priceText)
        assertEquals(PriceDirection.UP, flow.value.direction)
        assertTrue("expected far fewer UI emissions than ticks, got ${seen.size}", seen.size < 20)
    }

    @Test
    fun `same stock returns the same state holder`() = runTest {
        val vm = env().vm
        assertTrue(vm.quote("AAPL") === vm.quote("AAPL"))
    }
}
