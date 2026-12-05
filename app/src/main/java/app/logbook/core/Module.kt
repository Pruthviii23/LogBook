package app.logbook.core

import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.navigation.NavController
import androidx.navigation.NavGraphBuilder

/**
 * The extension seam. Each tracker (workouts, food, steps, and later weight, habits...) is one
 * TrackerModule. It owns a bottom-bar tab, any sub-screens, a card on the Today screen and its
 * share of the CSV export. To add a tracker: implement this in one new package and add it to
 * [modules] in Modules.kt.
 */
interface TrackerModule {
    /** Route of the tab's root screen; also a stable id. */
    val route: String
    val label: String
    val icon: ImageVector

    /** The tab's root screen. */
    @Composable fun Screen(nav: NavController)

    /** Sub-screens reachable from the tab (pickers, detail pages). */
    fun NavGraphBuilder.subRoutes(nav: NavController) {}

    /** Summary card on the Today screen. */
    @Composable fun TodayCard(onOpen: () -> Unit)

    /** This tracker's data, as CSV files for the export. */
    suspend fun export(): List<CsvTable>
}
