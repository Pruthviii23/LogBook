package app.logbook

import android.graphics.Color as AColor
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.PagerState
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.material3.Scaffold
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import app.logbook.design.*
import app.logbook.feature.report.ReportScreen
import app.logbook.feature.settings.SettingsScreen
import kotlinx.coroutines.launch

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        // Dark status / navigation bar icons on the light paper.
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.light(AColor.TRANSPARENT, AColor.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.light(AColor.TRANSPARENT, AColor.TRANSPARENT),
        )
        setContent { LogbookTheme { AppShell() } }
    }
}

const val REPORT = "report"

/** The swipeable pages, in order: the Report, then one per tracker. */
val pageRoutes: List<String> get() = listOf(REPORT) + modules.map { it.route }
val pageLabels: List<String> get() = listOf("Report") + modules.map { it.label }
val PAGE_COUNT: Int get() = modules.size + 1
/** 1-based page number for the header numerals. */
fun pageNumber(route: String): Int = pageRoutes.indexOf(route) + 1

/** Jump to a page by route, from anywhere (e.g. a Report section opening its tracker). */
val LocalOpenPage = staticCompositionLocalOf<(String) -> Unit> { {} }

@Composable
private fun AppShell() {
    val nav = rememberNavController()
    val pager = rememberPagerState { PAGE_COUNT }
    val scope = rememberCoroutineScope()
    // Read the latest steps whenever the app comes to the front. Nothing runs in the background.
    LifecycleResumeEffect(Unit) {
        Graph.scope.launch { Graph.steps.refresh() }
        onPauseOrDispose { }
    }
    val onHome = nav.currentBackStackEntryAsState().value?.destination?.route.let { it == null || it == "home" }

    fun openPage(i: Int) {
        if (!onHome) {
            nav.popBackStack("home", inclusive = false)
            scope.launch { pager.scrollToPage(i) }
        } else scope.launch { pager.animateScrollToPage(i) }
    }

    CompositionLocalProvider(LocalOpenPage provides { route -> openPage(pageRoutes.indexOf(route).coerceAtLeast(0)) }) {
        Box(Modifier.fillMaxSize().background(Palette.paper).grain()) {
            Scaffold(
                containerColor = Palette.paper,
                bottomBar = { PlateNav(pageLabels, pager.currentPage) { openPage(it) } },
            ) { pad ->
                NavHost(nav, startDestination = "home", modifier = Modifier.padding(pad).consumeWindowInsets(pad).imePadding()) {
                    composable("home") { Pages(pager) { p -> if (p == 0) ReportScreen(nav) else modules[p - 1].Screen(nav) } }
                    composable("settings") { SettingsScreen() }
                    modules.forEach { m -> with(m) { subRoutes(nav) } }
                }
            }
        }
    }
}

@Composable
private fun Pages(pager: PagerState, page: @Composable (Int) -> Unit) {
    val scope = rememberCoroutineScope()
    // Back on any page but the first goes to the Report rather than closing the app.
    BackHandler(enabled = pager.currentPage != 0) { scope.launch { pager.animateScrollToPage(0) } }
    HorizontalPager(pager, Modifier.fillMaxSize(), beyondViewportPageCount = 1, key = { pageRoutes[it] }) { page(it) }
}
