package io.github.harshaggarwal18.stackup.ui.progress

import io.github.harshaggarwal18.stackup.ui.start.CoachTip
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import io.github.harshaggarwal18.stackup.AppContainer
import io.github.harshaggarwal18.stackup.core.MassUnit
import io.github.harshaggarwal18.stackup.data.db.entity.Muscle
import io.github.harshaggarwal18.stackup.data.prefs.Settings
import io.github.harshaggarwal18.stackup.data.repo.LoggedExercise
import io.github.harshaggarwal18.stackup.data.repo.PeriodSummary
import io.github.harshaggarwal18.stackup.ui.common.ClickRow
import io.github.harshaggarwal18.stackup.ui.common.ExerciseThumb
import io.github.harshaggarwal18.stackup.ui.common.Fmt
import io.github.harshaggarwal18.stackup.ui.common.Labels
import io.github.harshaggarwal18.stackup.ui.common.SectionLabel
import io.github.harshaggarwal18.stackup.ui.common.StatBlock
import io.github.harshaggarwal18.stackup.ui.common.appViewModel
import io.github.harshaggarwal18.stackup.ui.components.Bubble
import io.github.harshaggarwal18.stackup.ui.components.EmptyState
import io.github.harshaggarwal18.stackup.ui.components.Mascot
import io.github.harshaggarwal18.stackup.ui.components.Muted
import io.github.harshaggarwal18.stackup.ui.components.PrTag
import io.github.harshaggarwal18.stackup.ui.components.ScreenBody
import io.github.harshaggarwal18.stackup.ui.components.Segmented
import io.github.harshaggarwal18.stackup.ui.components.SettingsAction
import io.github.harshaggarwal18.stackup.ui.components.StackCard
import io.github.harshaggarwal18.stackup.ui.components.StackHeader
import io.github.harshaggarwal18.stackup.ui.components.StackIconButton
import io.github.harshaggarwal18.stackup.ui.components.StackIcons
import io.github.harshaggarwal18.stackup.ui.theme.StackUpTheme
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.mapLatest
import kotlinx.coroutines.flow.stateIn
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.time.temporal.TemporalAdjusters
import java.util.Locale

enum class Period(val label: String) { WEEK("Week"), MONTH("Month") }

data class ProgressUi(
    val loaded: Boolean = false,
    val period: Period = Period.WEEK,
    val offset: Int = 0,
    val summary: PeriodSummary? = null,
    val exercises: List<LoggedExercise> = emptyList(),
)

/** Weeks start on Monday; dates are the phone's local calendar days. */
fun periodRange(today: LocalDate, period: Period, offset: Int): Pair<LocalDate, LocalDate> = when (period) {
    Period.WEEK -> {
        val start = today.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY)).plusWeeks(offset.toLong())
        start to start.plusDays(6)
    }
    Period.MONTH -> {
        val start = today.withDayOfMonth(1).plusMonths(offset.toLong())
        start to start.with(TemporalAdjusters.lastDayOfMonth())
    }
}

@OptIn(ExperimentalCoroutinesApi::class)
class ProgressViewModel(private val c: AppContainer) : ViewModel() {
    private val period = MutableStateFlow(Period.WEEK)
    private val offset = MutableStateFlow(0)
    private val summary = combine(period, offset, c.stats.changes()) { p, o, _ -> p to o }.mapLatest { (p, o) ->
        val (from, to) = periodRange(c.stats.today(), p, o)
        Triple(p, o, c.stats.summary(from, to))
    }
    val ui = combine(summary, c.stats.loggedExercises) { (p, o, s), ex -> ProgressUi(true, p, o, s, ex) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), ProgressUi())

    fun setPeriod(p: Period) { period.value = p; offset.value = 0 }
    fun shift(by: Int) { offset.value = (offset.value + by).coerceAtMost(0) }
}

@Composable
fun ProgressScreen(
    settings: Settings,
    onOpenSettings: () -> Unit,
    onOpenExercise: (String) -> Unit,
    onOpenBody: () -> Unit,
    onOpenPhotos: () -> Unit,
    onOpenSteps: () -> Unit,
    onOpenPlates: () -> Unit,
) {
    val vm = appViewModel { ProgressViewModel(it) }
    val ui by vm.ui.collectAsStateWithLifecycle()
    val c = StackUpTheme.colors
    Column(Modifier.fillMaxSize()) {
        StackHeader(
            title = "Progress",
            tint = c.coralL,
            actions = { SettingsAction(onOpenSettings) },
            bubble = { Bubble("Records and trends come from your own logged sets, nothing made up.", it) },
            mascot = Mascot.CoachChartBoard,
        )
        ScreenBody(withMascot = true) {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                CoachTip("progress", "Everything here fills in by itself as you finish workouts. Tap an exercise for its chart and records.", mascot = Mascot.CoachChartBoard)
                Segmented(Period.entries, ui.period, { it.label }, vm::setPeriod, Modifier.fillMaxWidth(), equal = true)
                val s = ui.summary
                if (s != null) {
                    PeriodHeader(s, ui.period, ui.offset, onPrev = { vm.shift(-1) }, onNext = { vm.shift(1) })
                    SummaryCard(s, settings.massUnit, ui.period)
                    if (s.sessions.isEmpty() && ui.exercises.isEmpty()) {
                        EmptyState(Mascot.BuddyFlexingStrong, title = "Nothing to chart yet", body = "Finish a workout and your records, muscle map and summaries show up here.")
                    } else {
                        MuscleCard(s)
                        if (s.prs.isNotEmpty()) PrCard(s, settings)
                        if (s.progress.isNotEmpty()) ProgressCard(s, settings.massUnit, ui.period)
                    }
                }
                Tools(onOpenBody, onOpenPhotos, onOpenSteps, onOpenPlates)
                if (ui.exercises.isNotEmpty()) {
                    SectionLabel("Your exercises")
                    StackCard(Modifier.fillMaxWidth()) {
                        Column {
                            ui.exercises.take(40).forEach { e ->
                                ClickRow({ onOpenExercise(e.exercise.id) }, label = "Open ${e.exercise.name}") {
                                    ExerciseThumb(e.exercise.imageKey, 44.dp)
                                    Column(Modifier.weight(1f).padding(horizontal = 12.dp)) {
                                        Text(e.exercise.name, style = StackUpTheme.type.bodyStrong, color = c.ink)
                                        Muted("${e.sessions} workout${if (e.sessions == 1) "" else "s"} · last ${Fmt.day(java.time.Instant.ofEpochMilli(e.lastAt).atZone(java.time.ZoneId.systemDefault()).toLocalDate().toString())}")
                                    }
                                    androidx.compose.material3.Icon(StackIcons.ChevronRight, null, tint = c.ink2)
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

private val shortDay = DateTimeFormatter.ofPattern("d MMM", Locale.getDefault())

@Composable
private fun PeriodHeader(s: PeriodSummary, period: Period, offset: Int, onPrev: () -> Unit, onNext: () -> Unit) {
    val label = when {
        offset == 0 && period == Period.WEEK -> "This week"
        offset == -1 && period == Period.WEEK -> "Last week"
        period == Period.MONTH -> Fmt.month(s.from)
        else -> "${s.from.format(shortDay)} – ${s.to.format(shortDay)}"
    }
    Row(verticalAlignment = Alignment.CenterVertically) {
        StackIconButton(StackIcons.Back, "Previous ${period.label.lowercase()}", onPrev)
        Text(label, style = StackUpTheme.type.h3, color = StackUpTheme.colors.ink, modifier = Modifier.weight(1f), textAlign = TextAlign.Center)
        if (offset < 0) StackIconButton(StackIcons.ChevronRight, "Next ${period.label.lowercase()}", onNext)
        else Box(Modifier.size(48.dp))
    }
}

@Composable
private fun SummaryCard(s: PeriodSummary, unit: MassUnit, period: Period) {
    val c = StackUpTheme.colors
    StackCard(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Row {
                StatBlock(s.sessions.size.toString(), if (s.sessions.size == 1) "workout" else "workouts", Modifier.weight(1f))
                StatBlock(Fmt.minutes(s.totalMs), "training time", Modifier.weight(1f))
            }
            Row {
                StatBlock(Fmt.volume(s.volumeMgReps, unit), "weighted volume", Modifier.weight(1f))
                StatBlock(s.workingSets.toString(), "working sets", Modifier.weight(1f))
                StatBlock(s.prs.size.toString(), "records", Modifier.weight(0.7f))
            }
            Consistency(s, period)
            Muted("Volume = weight × reps of completed sets, warm-ups left out. Bodyweight, timed and cardio work are not in volume.")
        }
    }
}

@Composable
private fun Consistency(s: PeriodSummary, period: Period) {
    val c = StackUpTheme.colors
    val days = generateSequence(s.from) { it.plusDays(1) }.takeWhile { !it.isAfter(s.to) }.toList()
    val trained = s.days
    val desc = "Trained on ${trained.size} of ${days.size} days"
    Column(Modifier.semantics { contentDescription = desc }) {
        Muted(desc)
        val rows = if (period == Period.WEEK) listOf(days) else days.chunked(7)
        rows.forEach { row ->
            Row(Modifier.fillMaxWidth().padding(top = 6.dp), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                row.forEach { d ->
                    val on = d.toString() in trained
                    Box(
                        Modifier.weight(1f).aspectRatio(1f).clip(CircleShape)
                            .background(if (on) c.teal else c.soft).border(2.dp, if (on) c.ink else c.soft, CircleShape),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(if (period == Period.WEEK) d.dayOfWeek.name.take(1) else d.dayOfMonth.toString(), style = StackUpTheme.type.small, color = if (on) c.onBright else c.ink2)
                    }
                }
                repeat(7 - row.size) { Box(Modifier.weight(1f)) }
            }
        }
    }
}

@Composable
private fun MuscleCard(s: PeriodSummary) {
    val c = StackUpTheme.colors
    StackCard(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text("Sets per muscle", style = StackUpTheme.type.h3, color = c.ink)
            BodyMap(s.muscles.primary, Modifier.fillMaxWidth())
            val worked = s.muscles.primary.entries.sortedByDescending { it.value }
            val max = worked.maxOfOrNull { it.value } ?: 0
            worked.forEach { BarRow(Labels.muscle(it.key), it.value, max) }
            val secondary = s.muscles.secondary.entries.sortedByDescending { it.value }
            if (secondary.isNotEmpty()) {
                Muted("Also helped (secondary, not in the totals): " + secondary.joinToString(", ") { "${Labels.muscle(it.key)} ${it.value}" })
            }
            Muted("Each completed working set counts once for each main muscle of its exercise. Warm-ups, cardio, yoga and mobility are not counted. This shows what you logged, not how hard a muscle worked or whether it has recovered.")
        }
    }
}

@Composable
private fun PrCard(s: PeriodSummary, settings: Settings) {
    val c = StackUpTheme.colors
    StackCard(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("New records", style = StackUpTheme.type.h3, color = c.ink, modifier = Modifier.weight(1f))
                PrTag()
            }
            s.prs.take(12).forEach { pr ->
                Row {
                    Column(Modifier.weight(1f)) {
                        Text(pr.name, style = StackUpTheme.type.bodyStrong, color = c.ink)
                        Muted("${pr.event.kind.title} · ${Fmt.day(pr.event.localDate)}")
                    }
                    Text(RecordFormat.value(pr.event.kind, pr.event.value, settings), style = StackUpTheme.type.bodyStrong, color = c.ink)
                }
            }
            if (s.prs.size > 12) Muted("and ${s.prs.size - 12} more")
        }
    }
}

@Composable
private fun ProgressCard(s: PeriodSummary, unit: MassUnit, period: Period) {
    val c = StackUpTheme.colors
    StackCard(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text("Strength this ${period.label.lowercase()}", style = StackUpTheme.type.h3, color = c.ink)
            Muted("Best estimated 1-rep max (Epley) against the ${period.label.lowercase()} before. An estimate, not a tested max.")
            s.progress.forEach { p ->
                Row {
                    Text(p.name, style = StackUpTheme.type.body, color = c.ink, modifier = Modifier.weight(1f))
                    val now = Fmt.mass(p.nowMg, unit) + " " + unit.symbol
                    val diff = p.beforeMg?.let { b -> val d = p.nowMg - b; if (d == 0L) "same" else (if (d > 0) "+" else "−") + Fmt.mass(kotlin.math.abs(d), unit) } ?: "new"
                    Text("$now  ($diff)", style = StackUpTheme.type.bodyStrong, color = c.ink)
                }
            }
        }
    }
}

@Composable
private fun Tools(onOpenBody: () -> Unit, onOpenPhotos: () -> Unit, onOpenSteps: () -> Unit, onOpenPlates: () -> Unit) {
    val c = StackUpTheme.colors
    SectionLabel("Body and tools")
    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        ToolTile("Body weight & sizes", Mascot.CoachMeasuringTape, c.goldL, onOpenBody, Modifier.weight(1f))
        ToolTile("Progress photos", Mascot.CoachHoldingPhone, c.coralL, onOpenPhotos, Modifier.weight(1f))
    }
    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        ToolTile("Steps", Mascot.CoachWalkingPhone, c.sproutL, onOpenSteps, Modifier.weight(1f))
        ToolTile("Plate calculator", Mascot.BuddyAddingPlate, c.tealL, onOpenPlates, Modifier.weight(1f))
    }
}

@Composable
private fun ToolTile(title: String, mascot: Mascot, tint: androidx.compose.ui.graphics.Color, onClick: () -> Unit, modifier: Modifier) {
    StackCard(modifier, onClick = onClick, onClickLabel = "Open $title", color = tint) {
        Row(Modifier.padding(start = 14.dp, end = 4.dp).fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Text(title, style = StackUpTheme.type.bodyStrong, color = StackUpTheme.colors.ink, modifier = Modifier.weight(1f).padding(vertical = 14.dp))
            io.github.harshaggarwal18.stackup.ui.components.MascotImage(mascot, 72.dp, decorative = true)
        }
    }
}

/** Display text for a record value. */
object RecordFormat {
    fun value(kind: io.github.harshaggarwal18.stackup.domain.analytics.RecordKind, v: Long, s: Settings): String {
        val u = s.massUnit
        return when (kind) {
            io.github.harshaggarwal18.stackup.domain.analytics.RecordKind.HEAVIEST,
            io.github.harshaggarwal18.stackup.domain.analytics.RecordKind.E1RM,
            io.github.harshaggarwal18.stackup.domain.analytics.RecordKind.ADDED_LOAD,
            io.github.harshaggarwal18.stackup.domain.analytics.RecordKind.LEAST_ASSIST -> Fmt.mass(v, u) + " " + u.symbol
            io.github.harshaggarwal18.stackup.domain.analytics.RecordKind.SET_VOLUME,
            io.github.harshaggarwal18.stackup.domain.analytics.RecordKind.SESSION_VOLUME -> Fmt.volume(v, u)
            io.github.harshaggarwal18.stackup.domain.analytics.RecordKind.MOST_REPS,
            io.github.harshaggarwal18.stackup.domain.analytics.RecordKind.SESSION_REPS -> "$v reps"
            io.github.harshaggarwal18.stackup.domain.analytics.RecordKind.LONGEST_TIME -> Fmt.duration(v)
            io.github.harshaggarwal18.stackup.domain.analytics.RecordKind.LONGEST_DISTANCE,
            io.github.harshaggarwal18.stackup.domain.analytics.RecordKind.SESSION_DISTANCE -> Fmt.distanceWithUnit(v, s.distanceUnit)
            io.github.harshaggarwal18.stackup.domain.analytics.RecordKind.FASTEST_PACE -> Fmt.pace(v, s.distanceUnit)
        }
    }
}

