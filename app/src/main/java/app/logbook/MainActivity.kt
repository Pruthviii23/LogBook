package app.logbook

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Today
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.navigation.NavController
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import app.logbook.core.longDayLabel
import app.logbook.core.today
import app.logbook.design.*
import app.logbook.feature.settings.SettingsScreen
import kotlinx.coroutines.launch

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent { LogbookTheme { AppShell() } }
    }
}

private data class Tab(val route: String, val label: String, val icon: ImageVector)

@Composable
private fun AppShell() {
    val nav = rememberNavController()
    // Read the latest steps whenever the app comes to the front. Nothing runs in the background.
    LifecycleResumeEffect(Unit) {
        Graph.scope.launch { Graph.steps.refresh() }
        onPauseOrDispose { }
    }
    val tabs = listOf(Tab("today", "Today", Icons.Filled.Today)) + modules.map { Tab(it.route, it.label, it.icon) }
    val current = nav.currentBackStackEntryAsState().value?.destination?.route

    Scaffold(
        containerColor = Palette.bg,
        bottomBar = {
            NavigationBar(containerColor = Palette.surface, tonalElevation = 0.dp) {
                tabs.forEach { tab ->
                    val selected = current == tab.route || current?.startsWith(tab.route + "/") == true
                    NavigationBarItem(
                        selected = selected,
                        onClick = { nav.goToTab(tab.route) },
                        icon = { Icon(tab.icon, null) },
                        label = { Text(tab.label) },
                        colors = NavigationBarItemDefaults.colors(
                            selectedIconColor = Palette.text, selectedTextColor = Palette.text,
                            indicatorColor = Palette.raised, unselectedIconColor = Palette.text3, unselectedTextColor = Palette.text3,
                        ),
                    )
                }
            }
        },
    ) { pad ->
        NavHost(nav, startDestination = "today", modifier = Modifier.padding(pad).consumeWindowInsets(pad).background(Palette.bg)) {
            composable("today") { TodayScreen(nav) }
            composable("settings") { SettingsScreen() }
            modules.forEach { m ->
                composable(m.route) { m.Screen(nav) }
                with(m) { subRoutes(nav) }
            }
        }
    }
}


private fun NavController.goToTab(route: String) = navigate(route) {
    popUpTo(graph.findStartDestination().id) { saveState = true }
    launchSingleTop = true
    restoreState = true
}

@Composable
private fun TodayScreen(nav: NavController) {
    LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(horizontal = Space.lg, vertical = Space.sm),
        verticalArrangement = Arrangement.spacedBy(Space.md)) {
        item {
            Header("Today", longDayLabel(today())) {
                IconButton({ nav.navigate("settings") }) { Icon(Icons.Outlined.Settings, "Settings", tint = Palette.text2) }
            }
        }
        modules.forEach { m -> item(key = m.route) { m.TodayCard { nav.goToTab(m.route) } } }
        item { Spacer(Modifier.height(Space.xl)) }
    }
}
