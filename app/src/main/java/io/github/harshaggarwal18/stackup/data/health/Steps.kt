package io.github.harshaggarwal18.stackup.data.health

import android.content.Context
import android.content.Intent
import androidx.health.connect.client.HealthConnectClient
import androidx.health.connect.client.permission.HealthPermission
import androidx.health.connect.client.records.StepsRecord
import androidx.health.connect.client.request.AggregateGroupByPeriodRequest
import androidx.health.connect.client.time.TimeRangeFilter
import io.github.harshaggarwal18.stackup.core.TimeSource
import io.github.harshaggarwal18.stackup.data.db.StackUpDatabase
import io.github.harshaggarwal18.stackup.data.db.entity.StepDayEntity
import kotlinx.coroutines.flow.Flow
import java.time.LocalDate
import java.time.Period

enum class StepsAvailability { AVAILABLE, NOT_INSTALLED, UPDATE_REQUIRED, NOT_SUPPORTED }

/** Where daily step totals come from. Production uses Health Connect; tests use a fake. */
interface StepsSource {
    fun availability(): StepsAvailability
    suspend fun hasPermission(): Boolean
    /** Total steps per local day, from Health Connect's own de-duplicated aggregate. Null = no data that day. */
    suspend fun dailySteps(from: LocalDate, toInclusive: LocalDate): Map<LocalDate, Long?>
}

class HealthConnectSteps(private val context: Context) : StepsSource {
    private fun client() = HealthConnectClient.getOrCreate(context)

    override fun availability(): StepsAvailability = when (HealthConnectClient.getSdkStatus(context, PROVIDER)) {
        HealthConnectClient.SDK_AVAILABLE -> StepsAvailability.AVAILABLE
        HealthConnectClient.SDK_UNAVAILABLE_PROVIDER_UPDATE_REQUIRED -> StepsAvailability.UPDATE_REQUIRED
        else -> if (android.os.Build.VERSION.SDK_INT >= 34) StepsAvailability.NOT_SUPPORTED else StepsAvailability.NOT_INSTALLED
    }

    override suspend fun hasPermission(): Boolean = READ_STEPS in client().permissionController.getGrantedPermissions()

    override suspend fun dailySteps(from: LocalDate, toInclusive: LocalDate): Map<LocalDate, Long?> {
        // Local date-times, so each bucket is a whole calendar day in the phone's time zone (DST-safe).
        val res = client().aggregateGroupByPeriod(
            AggregateGroupByPeriodRequest(
                metrics = setOf(StepsRecord.COUNT_TOTAL),
                timeRangeFilter = TimeRangeFilter.between(from.atStartOfDay(), toInclusive.plusDays(1).atStartOfDay()),
                timeRangeSlicer = Period.ofDays(1),
            ),
        )
        val byDay = res.associate { it.startTime.toLocalDate() to it.result[StepsRecord.COUNT_TOTAL] }
        return generateSequence(from) { it.plusDays(1) }.takeWhile { !it.isAfter(toInclusive) }.associateWith { byDay[it] }
    }

    companion object {
        const val PROVIDER = "com.google.android.apps.healthdata"
        val READ_STEPS: String = HealthPermission.getReadPermission(StepsRecord::class)
        val PERMISSIONS = setOf(READ_STEPS)

        /** Opens Health Connect (settings on Android 14+, the app before that). */
        fun settingsIntent(): Intent = Intent(HealthConnectClient.ACTION_HEALTH_CONNECT_SETTINGS)
        fun storeIntent(context: Context): Intent = Intent(Intent.ACTION_VIEW).apply {
            data = android.net.Uri.parse("market://details?id=$PROVIDER&url=healthconnect%3A%2F%2Fonboarding")
            setPackage("com.android.vending")
            putExtra("overlay", true)
            putExtra("callerId", context.packageName)
        }
    }
}

sealed interface StepsState {
    data object Unsupported : StepsState
    data object NotInstalled : StepsState
    data object UpdateRequired : StepsState
    data object NeedsPermission : StepsState
    data object Ready : StepsState
}

/** Reads step totals on demand (screen open, resume, refresh button) and keeps a small cache for offline display. */
class StepsRepository(private val source: StepsSource, private val db: StackUpDatabase, private val time: TimeSource) {
    private val dao = db.bodyDao()

    suspend fun state(): StepsState = when (source.availability()) {
        StepsAvailability.NOT_SUPPORTED -> StepsState.Unsupported
        StepsAvailability.NOT_INSTALLED -> StepsState.NotInstalled
        StepsAvailability.UPDATE_REQUIRED -> StepsState.UpdateRequired
        StepsAvailability.AVAILABLE -> if (runCatching { source.hasPermission() }.getOrDefault(false)) StepsState.Ready else StepsState.NeedsPermission
    }

    fun observe(from: LocalDate, to: LocalDate): Flow<List<StepDayEntity>> = dao.observeSteps(from.toString(), to.toString())
    val lastFetch: Flow<Long?> = dao.observeLastFetch()

    sealed interface Refresh {
        data class Done(val days: Int) : Refresh
        data class Failed(val reason: String) : Refresh
        data class Blocked(val state: StepsState) : Refresh
    }

    /**
     * Fetches the last [days] days (Health Connect normally allows 30 days before the permission was first given).
     * Days with no data are not cached, so "no data" never turns into a false zero.
     */
    suspend fun refresh(days: Int = 30): Refresh {
        val st = state()
        if (st != StepsState.Ready) return Refresh.Blocked(st)
        val today = java.time.Instant.ofEpochMilli(time.nowMillis()).atZone(time.zone()).toLocalDate()
        val from = today.minusDays((days - 1).toLong())
        return try {
            val totals = source.dailySteps(from, today)
            val now = time.nowMillis()
            dao.upsertSteps(totals.mapNotNull { (d, v) -> v?.let { StepDayEntity(d.toString(), it, now, complete = d != today) } })
            Refresh.Done(totals.count { it.value != null })
        } catch (e: SecurityException) {
            Refresh.Blocked(StepsState.NeedsPermission)
        } catch (e: Exception) {
            Refresh.Failed(e.message ?: "Health Connect did not answer.")
        }
    }

    fun today(): LocalDate = java.time.Instant.ofEpochMilli(time.nowMillis()).atZone(time.zone()).toLocalDate()
}
