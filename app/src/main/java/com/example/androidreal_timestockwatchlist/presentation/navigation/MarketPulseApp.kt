package com.example.androidreal_timestockwatchlist.presentation.navigation

import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.PieChart
import androidx.compose.material.icons.filled.ShowChart
import androidx.compose.material.icons.filled.Star
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.navigation.NavDestination.Companion.hasRoute
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.NavHostController
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.example.androidreal_timestockwatchlist.presentation.info.MarketsScreen
import com.example.androidreal_timestockwatchlist.presentation.info.PortfolioScreen
import com.example.androidreal_timestockwatchlist.presentation.info.ProfileScreen
import com.example.androidreal_timestockwatchlist.presentation.stockdetails.StockDetailScreen
import com.example.androidreal_timestockwatchlist.presentation.watchlist.WatchlistScreen
import com.example.androidreal_timestockwatchlist.ui.theme.Accent
import com.example.androidreal_timestockwatchlist.ui.theme.Surface
import com.example.androidreal_timestockwatchlist.ui.theme.TextSecondary
import kotlin.reflect.KClass

private data class TopLevelDestination(
    val label: String,
    val route: Any,
    val routeClass: KClass<*>,
    val icon: ImageVector,
)

private val topLevelDestinations = listOf(
    TopLevelDestination("Watchlist", WatchlistRoute, WatchlistRoute::class, Icons.Filled.Star),
    TopLevelDestination("Markets", MarketsRoute, MarketsRoute::class, Icons.Filled.ShowChart),
    TopLevelDestination("Portfolio", PortfolioRoute, PortfolioRoute::class, Icons.Filled.PieChart),
    TopLevelDestination("Profile", ProfileRoute, ProfileRoute::class, Icons.Filled.Person),
)

@Composable
fun MarketPulseApp(navController: NavHostController = rememberNavController()) {
    val backStackEntry by navController.currentBackStackEntryAsState()
    val destination = backStackEntry?.destination
    val showBottomBar = topLevelDestinations.any { destination?.hasRoute(it.routeClass) == true }

    Scaffold(
        modifier = Modifier.fillMaxSize(),
        containerColor = com.example.androidreal_timestockwatchlist.ui.theme.Background,
        bottomBar = {
            if (showBottomBar) {
                NavigationBar(containerColor = Surface, modifier = Modifier.testTag("bottom_nav")) {
                    topLevelDestinations.forEach { item ->
                        NavigationBarItem(
                            selected = destination?.hasRoute(item.routeClass) == true,
                            onClick = {
                                navController.navigate(item.route) {
                                    popUpTo(navController.graph.findStartDestination().id) { saveState = true }
                                    launchSingleTop = true
                                    restoreState = true
                                }
                            },
                            icon = { Icon(item.icon, contentDescription = null) },
                            label = { Text(item.label) },
                            colors = NavigationBarItemDefaults.colors(
                                selectedIconColor = Accent,
                                selectedTextColor = Accent,
                                indicatorColor = com.example.androidreal_timestockwatchlist.ui.theme.SurfaceVariant,
                                unselectedIconColor = TextSecondary,
                                unselectedTextColor = TextSecondary,
                            ),
                        )
                    }
                }
            }
        },
    ) { padding ->
        NavHost(
            navController = navController,
            startDestination = WatchlistRoute,
            modifier = Modifier.padding(padding),
        ) {
            composable<WatchlistRoute> {
                WatchlistScreen(
                    onStockClick = { navController.navigate(StockDetailRoute(it)) },
                    onProfileClick = { navController.navigate(ProfileRoute) { launchSingleTop = true } },
                )
            }
            composable<MarketsRoute> { MarketsScreen() }
            composable<PortfolioRoute> { PortfolioScreen() }
            composable<ProfileRoute> { ProfileScreen() }
            composable<StockDetailRoute> { StockDetailScreen(onBack = { navController.popBackStack() }) }
        }
    }
}
