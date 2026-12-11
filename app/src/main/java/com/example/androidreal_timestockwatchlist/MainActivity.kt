package com.example.androidreal_timestockwatchlist

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import com.example.androidreal_timestockwatchlist.domain.usecase.MaintainMarketConnectionUseCase
import com.example.androidreal_timestockwatchlist.presentation.navigation.MarketPulseApp
import com.example.androidreal_timestockwatchlist.ui.theme.MarketPulseTheme
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.launch
import javax.inject.Inject

@AndroidEntryPoint
class MainActivity : ComponentActivity() {

    @Inject
    lateinit var maintainMarketConnection: MaintainMarketConnectionUseCase

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        // The connection lives exactly while the activity is STARTED. Leaving the STARTED state
        // cancels this coroutine, which closes the socket; returning starts it again.
        lifecycleScope.launch {
            repeatOnLifecycle(Lifecycle.State.STARTED) { maintainMarketConnection() }
        }

        setContent {
            MarketPulseTheme { MarketPulseApp() }
        }
    }
}
