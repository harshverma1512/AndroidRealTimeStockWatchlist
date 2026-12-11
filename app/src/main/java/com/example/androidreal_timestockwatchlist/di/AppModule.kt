package com.example.androidreal_timestockwatchlist.di

import android.content.Context
import com.example.androidreal_timestockwatchlist.BuildConfig
import com.example.androidreal_timestockwatchlist.data.network.AndroidNetworkMonitor
import com.example.androidreal_timestockwatchlist.data.network.NetworkMonitor
import com.example.androidreal_timestockwatchlist.data.remote.rest.FinnhubQuoteApi
import com.example.androidreal_timestockwatchlist.data.remote.websocket.DemoPriceDataSource
import com.example.androidreal_timestockwatchlist.data.remote.websocket.FinnhubMessageParser
import com.example.androidreal_timestockwatchlist.data.remote.websocket.FinnhubWebSocketDataSource
import com.example.androidreal_timestockwatchlist.data.repository.StockRepositoryImpl
import com.example.androidreal_timestockwatchlist.data.sample.SampleMarketData
import com.example.androidreal_timestockwatchlist.domain.repository.QuoteSnapshotSource
import com.example.androidreal_timestockwatchlist.domain.repository.StockPriceDataSource
import com.example.androidreal_timestockwatchlist.domain.repository.StockRepository
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.serialization.json.Json
import okhttp3.OkHttpClient
import java.util.concurrent.TimeUnit
import javax.inject.Named
import javax.inject.Qualifier
import javax.inject.Singleton

@Qualifier
@Retention(AnnotationRetention.BINARY)
annotation class ApplicationScope

@Module
@InstallIn(SingletonComponent::class)
object AppModule {

    @Provides
    @Singleton
    @ApplicationScope
    fun provideApplicationScope(): CoroutineScope = CoroutineScope(SupervisorJob() + Dispatchers.Default)

    @Provides
    @Singleton
    fun provideJson(): Json = FinnhubMessageParser.DefaultJson

    @Provides
    @Singleton
    fun provideOkHttpClient(): OkHttpClient = OkHttpClient.Builder()
        .connectTimeout(10, TimeUnit.SECONDS)
        .readTimeout(10, TimeUnit.SECONDS)
        // Ping frames detect half-open connections so the reconnect logic can kick in.
        .pingInterval(20, TimeUnit.SECONDS)
        .build()

    @Provides
    @Singleton
    fun provideNetworkMonitor(
        @ApplicationContext context: Context,
        @ApplicationScope scope: CoroutineScope,
    ): NetworkMonitor = AndroidNetworkMonitor(context, scope)

    @Provides
    @Singleton
    @Named("live")
    fun provideLiveSource(
        client: OkHttpClient,
        json: Json,
        networkMonitor: NetworkMonitor,
        @ApplicationScope scope: CoroutineScope,
    ): StockPriceDataSource = FinnhubWebSocketDataSource(
        webSocketFactory = client,
        apiKey = BuildConfig.FINNHUB_API_KEY,
        scope = scope,
        networkMonitor = networkMonitor,
        json = json,
    )

    @Provides
    @Singleton
    @Named("demo")
    fun provideDemoSource(@ApplicationScope scope: CoroutineScope): StockPriceDataSource =
        DemoPriceDataSource(scope = scope, basePriceOf = SampleMarketData::basePriceOf)

    @Provides
    @Singleton
    fun provideQuoteSnapshotSource(client: OkHttpClient, json: Json): QuoteSnapshotSource =
        FinnhubQuoteApi(client, BuildConfig.FINNHUB_API_KEY, json)

    @Provides
    @Singleton
    fun provideStockRepository(
        @Named("live") live: StockPriceDataSource,
        @Named("demo") demo: StockPriceDataSource,
        snapshots: QuoteSnapshotSource,
        @ApplicationScope scope: CoroutineScope,
    ): StockRepository = StockRepositoryImpl(
        liveSource = live,
        demoSource = demo,
        snapshotSource = snapshots,
        isLiveConfigured = BuildConfig.FINNHUB_API_KEY.isNotBlank(),
        scope = scope,
    )
}
