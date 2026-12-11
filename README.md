# Android Real-Time Stock Watchlist

A Jetpack Compose watchlist screen that shows live streaming prices for 8 stocks by default. Stocks can be added or removed, and a detail screen is available per stock. Prices come from the [Finnhub](https://finnhub.io) trade WebSocket (`wss://ws.finnhub.io`). A built-in **Demo** mode simulates a feed, so the app runs without an API key and outside market hours.

## Run the app

1. Open the project in Android Studio and let Gradle sync (min SDK 26, target SDK 37).
2. Optional, for live data: get a free key at [finnhub.io/register](https://finnhub.io/register). Copy `local.properties.example` to `local.properties` (git-ignored) and set:
   ```properties
   sdk.dir=/path/to/Android/Sdk
   FINNHUB_API_KEY=your_finnhub_api_key_here
   ```
3. Run the `app` configuration on a device or emulator.

With no key the app starts in Demo mode. With a key it starts in Live mode, and the mode can be switched in the app.

Tests:
```bash
./gradlew testDebugUnitTest          # unit tests
./gradlew connectedDebugAndroidTest  # Compose UI tests (device/emulator)
```

## Architecture

Clean Architecture with MVVM in the presentation layer. Dependencies point inward: `presentation -> domain <- data`.

| Layer | Responsibility |
|---|---|
| `domain` | Models (`StockQuote`, `ConnectionState`, ...), `StockRepository` and `StockPriceDataSource` interfaces, use cases. Plain Kotlin, no Android types. |
| `data` | `FinnhubWebSocketDataSource` (OkHttp), `DemoPriceDataSource`, message parser, `ReconnectPolicy`, REST baseline snapshot, `StockRepositoryImpl`, network monitor. |
| `presentation` | `WatchlistViewModel`, Compose screens and components, UI models and mappers, navigation. |
| `di` | Hilt module that wires the layers. |

Live and demo sources implement the same `StockPriceDataSource` interface, so the repository and UI do not know which one is active.

### Data flow

```
WebSocket / Demo feed -> StockPriceDataSource.priceUpdates (SharedFlow, DROP_OLDEST buffer)
  -> StockRepositoryImpl: one MutableStateFlow<StockQuote> per symbol
  -> ViewModel: one StateFlow<StockUiModel> per symbol
  -> StockRow collects only its own symbol
```

### Performance choices

- **One state holder per stock.** A trade for AAPL updates only AAPL's `StateFlow`. Rows for other symbols are not woken up.
- **The list does not recompose on price ticks.** `WatchlistUiState` holds only the list of visible symbols. Each `StockRow` collects its own flow with `collectAsStateWithLifecycle`, so a tick recomposes one row.
- **Stable keys.** `LazyColumn` uses `key = symbol`, so rows keep their identity when the list changes.
- **Immutable UI models.** `StockUiModel` is `@Immutable` and holds pre-formatted strings, so no formatting happens during composition.
- **Bursts collapse.** `StateFlow` conflation means rapid ticks never queue up. A row always renders the latest value.
- **Backpressure.** Source buffers use `DROP_OLDEST`, so a slow consumer cannot grow memory.
- **Fixed-size slots.** The direction arrow has a fixed slot, so the price text does not shift when the arrow appears.

### Reliability

- A single supervisor coroutine owns the socket. Reconnects use exponential backoff (1s doubling to 30s), and the app waits for the network when offline.
- `connect()` is idempotent and mutex-guarded, so there is at most one connection.
- Connection state (connecting, connected, error) is exposed as a `StateFlow` and shown in the UI.
- Subscriptions follow the watchlist: adding or removing a stock subscribes or unsubscribes only that symbol.

## Trade-offs

- **Finnhub free tier** sends trades only while US markets are open, so live prices barely move outside those hours. Demo mode (a seeded random walk, deterministic and unit-tested) exists for that reason. Demo data is a simulation and is labelled as such.
- **Sample data first.** Before the first live price arrives, rows show bundled sample numbers, dimmed and flagged as sample, instead of a blank list. The cost is that these numbers are not real quotes.
- **In-memory watchlist.** The watchlist and price history are not persisted. Adding Room or DataStore was left out to keep the scope on streaming and rendering.
- **Per-symbol flows** use more objects than one big state, but a tick affects only one row.
- **Direction indicator.** Price direction is shown with a green or red arrow and green or red change text. The green/red background flash was removed in a later iteration, and `FlashingPrice` still receives a `tick` parameter that can drive it again.
- **Bundled catalog.** The add-stock list uses a fixed catalog of 23 symbols rather than a live symbol search API.
