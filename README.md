# Android Real-Time Stock Watchlist

An Android app that shows a watchlist of stocks with live price updates. Prices stream over a Finnhub WebSocket, or from a built-in demo feed when no API key is configured.

## Features

- Live price updates with flashing price changes and sparkline charts
- Add and remove stocks from the watchlist
- Stock detail screen
- Connection status display, network monitoring and automatic reconnect
- Demo mode that works without an API key

## Tech stack

- Kotlin, Jetpack Compose (Material 3), Navigation Compose
- Hilt for dependency injection
- OkHttp WebSocket and REST client for Finnhub
- kotlinx.serialization, Coroutines and Flow
- Tests: JUnit, MockK, Turbine, coroutines-test, Compose UI tests

Min SDK 26, target SDK 37.

## Architecture

Clean-architecture layout under `app/src/main/java/com/example/androidreal_timestockwatchlist`:

| Package | Contents |
|---|---|
| `data` | Finnhub WebSocket and REST sources, demo price source, reconnect policy, mappers, repository implementation |
| `domain` | Models, repository and data source interfaces, use cases |
| `presentation` | Compose screens, ViewModels, UI models, navigation |
| `di` | Hilt module |
| `ui/theme` | Colors, theme, typography |

## Getting started

1. Clone the repository and open it in Android Studio.
2. Copy `local.properties.example` into a new `local.properties` file (git-ignored) and fill in the values:
   ```properties
   sdk.dir=/path/to/Android/Sdk
   FINNHUB_API_KEY=your_finnhub_api_key_here
   ```
   Get a free key at [finnhub.io/register](https://finnhub.io/register). Leave the key empty to run in demo mode only.
3. Sync Gradle and run the `app` configuration on a device or emulator.

## Tests

```bash
./gradlew testDebugUnitTest          # unit tests
./gradlew connectedDebugAndroidTest  # UI tests (device or emulator required)
```
