package io.github.harshaggarwal18.stackup.nav

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.navigation.NavDestination.Companion.hasRoute
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.NavHostController
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import io.github.harshaggarwal18.stackup.data.prefs.Settings
import io.github.harshaggarwal18.stackup.ui.components.StackNavBar
import io.github.harshaggarwal18.stackup.ui.components.TopTab
import io.github.harshaggarwal18.stackup.ui.history.HistoryScreen
import io.github.harshaggarwal18.stackup.ui.progress.ProgressScreen
import io.github.harshaggarwal18.stackup.ui.routines.RoutinesScreen
import io.github.harshaggarwal18.stackup.ui.settings.SettingsScreen
import io.github.harshaggarwal18.stackup.ui.theme.StackUpTheme
import io.github.harshaggarwal18.stackup.ui.today.TodayScreen

private fun TopTab.route(): Any = when (this) {
    TopTab.Today -> TodayRoute
    TopTab.Routines -> RoutinesRoute
    TopTab.History -> HistoryRoute
    TopTab.Progress -> ProgressRoute
}

@Composable
fun StackUpRoot(settings: Settings, onSettingsChange: ((Settings) -> Settings) -> Unit, nav: NavHostController = rememberNavController()) {
    val entry by nav.currentBackStackEntryAsState()
    val dest = entry?.destination
    val tab = TopTab.entries.firstOrNull { t -> dest?.hasRoute(t.route()::class) == true }
    val openSettings = { nav.navigate(SettingsRoute) { launchSingleTop = true } }
    Column(Modifier.fillMaxSize().background(StackUpTheme.colors.bg)) {
        Box(Modifier.weight(1f).fillMaxWidth()) {
            NavHost(nav, startDestination = TodayRoute) {
                composable<TodayRoute> { TodayScreen(onOpenSettings = openSettings) }
                composable<RoutinesRoute> { RoutinesScreen(onOpenSettings = openSettings) }
                composable<HistoryRoute> { HistoryScreen(onOpenSettings = openSettings) }
                composable<ProgressRoute> { ProgressScreen(onOpenSettings = openSettings) }
                composable<SettingsRoute> { SettingsScreen(settings, onSettingsChange, onBack = { nav.popBackStack() }) }
            }
        }
        if (tab != null) {
            StackNavBar(
                selected = tab,
                onSelect = { t ->
                    nav.navigate(t.route()) {
                        popUpTo(nav.graph.findStartDestination().id) { saveState = true }
                        launchSingleTop = true
                        restoreState = true
                    }
                },
                onStart = null, // wired to the workout flow in phase B
            )
        }
    }
}
