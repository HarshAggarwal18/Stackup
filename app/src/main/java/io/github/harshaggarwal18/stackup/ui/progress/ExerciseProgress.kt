package io.github.harshaggarwal18.stackup.ui.progress

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import io.github.harshaggarwal18.stackup.core.DistanceUnit
import io.github.harshaggarwal18.stackup.data.db.entity.Tracking
import io.github.harshaggarwal18.stackup.data.prefs.Settings
import io.github.harshaggarwal18.stackup.domain.analytics.ExerciseStats
import io.github.harshaggarwal18.stackup.domain.analytics.RecordKind
import io.github.harshaggarwal18.stackup.domain.analytics.SessionPoint
import io.github.harshaggarwal18.stackup.ui.common.Fmt
import io.github.harshaggarwal18.stackup.ui.common.SectionLabel
import io.github.harshaggarwal18.stackup.ui.components.Muted
import io.github.harshaggarwal18.stackup.ui.components.Segmented
import io.github.harshaggarwal18.stackup.ui.components.StackCard
import io.github.harshaggarwal18.stackup.ui.theme.StackUpTheme
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Locale

/** A chartable number per workout, and the record kind that marks its PR dots. */
private data class Metric(val name: String, val kind: RecordKind?, val value: (SessionPoint) -> Long?, val format: (Double, Settings) -> String)

private fun mass(v: Double, s: Settings) = Fmt.mass(v.toLong(), s.massUnit) + " " + s.massUnit.symbol

private fun metricsFor(t: Tracking): List<Metric> = when (t) {
    Tracking.WEIGHT_REPS -> listOf(
        Metric("Est. 1RM", RecordKind.E1RM, { it.bestE1rmMg }, ::mass),
        Metric("Top weight", RecordKind.HEAVIEST, { it.topLoadMg }, ::mass),
        Metric("Volume", RecordKind.SESSION_VOLUME, { it.volumeMgReps.takeIf { v -> v > 0 } }, { v, s -> Fmt.volume(v.toLong(), s.massUnit) }),
    )
    Tracking.BODYWEIGHT_REPS, Tracking.ASSISTED_REPS, Tracking.REPS_ONLY -> listOf(
        Metric("Best set", RecordKind.MOST_REPS, { it.bestReps?.toLong() }, { v, _ -> "${v.toLong()} reps" }),
        Metric("Total reps", RecordKind.SESSION_REPS, { it.totalReps.toLong().takeIf { r -> r > 0 } }, { v, _ -> "${v.toLong()} reps" }),
    )
    Tracking.DURATION -> listOf(Metric("Longest", RecordKind.LONGEST_TIME, { it.longestMs }, { v, _ -> Fmt.duration(v.toLong()) }))
    Tracking.DISTANCE_DURATION -> listOf(
        Metric("Distance", RecordKind.SESSION_DISTANCE, { it.distanceMm.takeIf { d -> d > 0 } }, { v, s -> Fmt.distanceWithUnit(v.toLong(), s.distanceUnit) }),
        Metric("Pace", RecordKind.FASTEST_PACE, { it.bestPaceMsPerKm }, { v, s -> Fmt.pace(v.toLong(), s.distanceUnit) }),
        Metric("Time", null, { it.durationMs.takeIf { d -> d > 0 } }, { v, _ -> Fmt.duration(v.toLong()) }),
    )
    Tracking.DISTANCE -> listOf(Metric("Best", RecordKind.LONGEST_DISTANCE, { it.longestDistanceMm }, { v, _ -> Fmt.distanceWithUnit(v.toLong(), DistanceUnit.M) }))
}

private val chartDay = DateTimeFormatter.ofPattern("d MMM", Locale.getDefault())

@Composable
fun ExerciseProgress(stats: ExerciseStats, tracking: Tracking, settings: Settings) {
    val c = StackUpTheme.colors
    if (stats.sessions.isEmpty()) return
    SectionLabel("Records")
    StackCard(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            stats.records.forEach { r ->
                Row {
                    Column(Modifier.weight(1f)) {
                        Text(r.kind.title, style = StackUpTheme.type.body, color = c.ink)
                        Muted(Fmt.day(r.localDate))
                    }
                    Text(RecordFormat.value(r.kind, r.value, settings), style = StackUpTheme.type.bodyStrong, color = c.ink)
                }
            }
            if (tracking == Tracking.WEIGHT_REPS) Muted("Est. 1RM uses the Epley formula, weight × (1 + reps ÷ 30), on sets of 2–12 reps; a single uses the weight lifted. It is an estimate, not a tested max. Records skip warm-ups and count from your second workout on.")
            else Muted("Records skip warm-ups and count from your second workout on.")
        }
    }
    val metrics = metricsFor(tracking)
    var pick by rememberSaveable(tracking) { mutableStateOf(0) }
    val m = metrics[pick.coerceIn(0, metrics.lastIndex)]
    SectionLabel("Trend")
    StackCard(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            if (metrics.size > 1) Segmented(metrics.indices.toList(), pick, { metrics[it].name }, { pick = it }, Modifier.fillMaxWidth(), equal = true)
            val prSessions = stats.prs.filter { it.kind == m.kind }.map { it.sessionId }.toSet()
            val pts = stats.sessions.takeLast(40).mapNotNull { p ->
                m.value(p)?.let { ChartPoint(LocalDate.parse(p.localDate).format(chartDay), it.toDouble(), p.sessionId in prSessions) }
            }
            LineChart(pts, { m.format(it, settings) }, "${m.name} per workout")
            if (prSessions.isNotEmpty()) Muted("Gold dots are records.")
            val last = stats.sessions.lastOrNull()
            val prev = stats.sessions.dropLast(1).lastOrNull()
            if (last != null && prev != null) {
                val a = m.value(last); val b = m.value(prev)
                if (a != null && b != null) {
                    val diff = a - b
                    val txt = if (diff == 0L) "Same as the workout before." else {
                        val sign = if (diff > 0) "+" else "−"
                        "Last workout: $sign${m.format(kotlin.math.abs(diff).toDouble(), settings)} against the one before."
                    }
                    Muted(txt)
                }
            }
        }
    }
}
