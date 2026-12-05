package app.logbook.feature.steps

import android.content.Context
import android.content.Intent
import android.util.Log
import androidx.health.connect.client.HealthConnectClient
import androidx.health.connect.client.permission.HealthPermission
import androidx.health.connect.client.records.StepsRecord
import androidx.health.connect.client.request.AggregateGroupByPeriodRequest
import androidx.health.connect.client.time.TimeRangeFilter
import app.logbook.core.LogbookDb
import app.logbook.core.StepDay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import java.time.LocalDate
import java.time.Period

enum class StepsAccess { Checking, Unavailable, NeedsPermission, Granted }

/**
 * Reads daily step totals from Health Connect, which counts steps with the phone's own low-power
 * step sensor on Android 14+. The app never runs in the background: it reads when you open it and
 * keeps a copy of each day's total, so your history outlives Health Connect's 30-day read window.
 */
class StepsRepo(private val context: Context, private val db: LogbookDb) {
    val permission = HealthPermission.getReadPermission(StepsRecord::class)
    private val _access = MutableStateFlow(StepsAccess.Checking)
    val access: StateFlow<StepsAccess> = _access
    private val _lastError = MutableStateFlow<String?>(null)
    val lastError: StateFlow<String?> = _lastError

    private val client by lazy { HealthConnectClient.getOrCreate(context) }

    suspend fun refresh() {
        if (HealthConnectClient.getSdkStatus(context) != HealthConnectClient.SDK_AVAILABLE) {
            _access.value = StepsAccess.Unavailable; return
        }
        val granted = runCatching { client.permissionController.getGrantedPermissions() }.getOrDefault(emptySet())
        if (permission !in granted) { _access.value = StepsAccess.NeedsPermission; return }
        _access.value = StepsAccess.Granted
        runCatching { sync(days = 30) }
            .onSuccess { _lastError.value = null }
            .onFailure { Log.w("Steps", "read failed", it); _lastError.value = "Couldn't read steps from Health Connect just now." }
    }

    private suspend fun sync(days: Long) {
        val to = LocalDate.now()
        val from = to.minusDays(days - 1)
        val groups = client.aggregateGroupByPeriod(
            AggregateGroupByPeriodRequest(
                metrics = setOf(StepsRecord.COUNT_TOTAL),
                timeRangeFilter = TimeRangeFilter.between(from.atStartOfDay(), to.plusDays(1).atStartOfDay()),
                timeRangeSlicer = Period.ofDays(1),
            )
        )
        val existing = db.steps().rangeNow(from.toEpochDay(), to.toEpochDay()).associateBy { it.day }
        val rows = groups.mapNotNull { g ->
            val day = g.startTime.toLocalDate().toEpochDay()
            // No record at all means "no data", not zero steps: skip it so averages stay honest.
            val count = g.result[StepsRecord.COUNT_TOTAL] ?: return@mapNotNull null
            // Never let an empty Health Connect day overwrite steps imported from your sheet.
            if (count == 0L && existing[day]?.source == "import") null
            else StepDay(day, count, "health_connect")
        }
        db.steps().upsert(rows)
    }

    /** Opens this app's page in Health Connect, for when the permission dialog won't show again. */
    fun manageIntent(): Intent =
        Intent("android.health.connect.action.MANAGE_HEALTH_PERMISSIONS")
            .putExtra(Intent.EXTRA_PACKAGE_NAME, context.packageName)
}
