package app.logbook.core

import androidx.compose.runtime.Composable
import androidx.navigation.NavController
import androidx.navigation.NavGraphBuilder
import kotlinx.coroutines.flow.Flow

/**
 * The extension seam. Each tracker (workouts, food, weight, steps, and later habits...) is one
 * TrackerModule. It owns a swipeable page, any sub-screens, a section of the Report page, its days
 * on the streak grid and its share of the CSV export. To add a tracker: implement this in one new
 * package and add it to [app.logbook.modules] in Modules.kt.
 */
interface TrackerModule {
    /** Stable id; sub-screen routes start with it. */
    val route: String
    /** Short name for the page bar, e.g. "Train". */
    val label: String
    /** Page title in the header, e.g. "Training log". */
    val title: String

    /** The tracker's page. */
    @Composable fun Screen(nav: NavController)

    /** Sub-screens reachable from the page (pickers, detail pages). */
    fun NavGraphBuilder.subRoutes(nav: NavController) {}

    /** This tracker's part of the Report page for [period]. [onOpen] jumps to the tracker's page. */
    @Composable fun ReportSection(period: Period, index: String, onOpen: () -> Unit)

    /** Days in [from]..[to] on which this tracker counts as done, for the streak grid. */
    fun activeDays(from: Long, to: Long): Flow<Set<Long>>

    /** This tracker's data, as CSV files for the export. */
    suspend fun export(): List<CsvTable>
}
