package com.adastra.app.health

import android.content.Context
import androidx.health.connect.client.HealthConnectClient
import androidx.health.connect.client.permission.HealthPermission
import androidx.health.connect.client.records.StepsRecord
import androidx.health.connect.client.request.AggregateGroupByPeriodRequest
import androidx.health.connect.client.time.TimeRangeFilter
import com.adastra.app.data.Repository
import java.time.LocalDate
import java.time.Period

/**
 * Walking from Health Connect, where Samsung Health (and a Fitbit, through its app) share their
 * step counts. Reads a total per day and lets the repository tick Exercise on days that reached
 * the step goal.
 */
object Walking {
    val PERMISSIONS = setOf(
        HealthPermission.getReadPermission(StepsRecord::class),
        // Without this only the 30 days before access was given can be read.
        HealthPermission.PERMISSION_READ_HEALTH_DATA_HISTORY,
        // So the sync can run every few hours with the app closed.
        HealthPermission.PERMISSION_READ_HEALTH_DATA_IN_BACKGROUND,
    )

    /** Whether steps can also be read while the app is closed. */
    suspend fun background(ctx: Context): Boolean = available(ctx) &&
        HealthConnectClient.getOrCreate(ctx).permissionController.getGrantedPermissions()
            .contains(HealthPermission.PERMISSION_READ_HEALTH_DATA_IN_BACKGROUND)

    fun available(ctx: Context) =
        HealthConnectClient.getSdkStatus(ctx) == HealthConnectClient.SDK_AVAILABLE

    suspend fun connected(ctx: Context): Boolean = available(ctx) &&
        HealthConnectClient.getOrCreate(ctx).permissionController.getGrantedPermissions()
            .contains(HealthPermission.getReadPermission(StepsRecord::class))

    /** Reads steps from the first day in the app (or 90 days back) to today; returns days newly ticked, or null if not connected. */
    suspend fun sync(ctx: Context, repo: Repository): Int? {
        if (!connected(ctx)) return null
        val client = HealthConnectClient.getOrCreate(ctx)
        val d = repo.data.value
        val today = LocalDate.now()
        val first = (listOfNotNull(d.since) + d.days.keys).minOrNull()?.let { runCatching { LocalDate.parse(it) }.getOrNull() }
        var from = first ?: today.minusDays(90)
        val steps = HashMap<LocalDate, Int>()
        // In 90-day windows, to keep each request small.
        while (!from.isAfter(today)) {
            val to = minOf(from.plusDays(90), today.plusDays(1))
            runCatching {
                client.aggregateGroupByPeriod(
                    AggregateGroupByPeriodRequest(
                        metrics = setOf(StepsRecord.COUNT_TOTAL),
                        timeRangeFilter = TimeRangeFilter.between(from.atStartOfDay(), to.atStartOfDay()),
                        timeRangeSlicer = Period.ofDays(1),
                    ),
                ).forEach { g ->
                    val n = g.result[StepsRecord.COUNT_TOTAL] ?: return@forEach
                    if (n > 0) steps[g.startTime.toLocalDate()] = n.toInt()
                }
            }
            from = to
        }
        val habit = d.habits.firstOrNull { !it.archived && (it.id == "exercise" || it.name.contains("exercise", true)) }
            ?: d.habits.firstOrNull { !it.archived && it.name.contains("walk", true) }
        return repo.applySteps(steps, habit?.id, d.settings.walkGoal)
    }
}
