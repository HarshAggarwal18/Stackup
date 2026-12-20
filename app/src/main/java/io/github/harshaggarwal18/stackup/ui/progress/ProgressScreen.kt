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

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.text.style.TextOverflow
import kotlinx.coroutines.flow.onStart
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Fill
import io.github.harshaggarwal18.stackup.domain.analytics.OverloadRow
import io.github.harshaggarwal18.stackup.domain.analytics.Verdict
import io.github.harshaggarwal18.stackup.domain.analytics.WeekCell
import io.github.harshaggarwal18.stackup.ui.components.TabHeader
import io.github.harshaggarwal18.stackup.ui.components.SelectChip
import io.github.harshaggarwal18.stackup.ui.components.Tag
import io.github.harshaggarwal18.stackup.ui.components.TagTone
import io.github.harshaggarwal18.stackup.ui.components.MascotImage

enum class Period(val label: String) { WEEK("Week"), MONTH("Month"), EIGHT_WEEKS("8 weeks") }

data class ProgressUi(
    val loaded: Boolean = false,
    val period: Period = Period.WEEK,
    val offset: Int = 0,
    val summary: PeriodSummary? = null,
    val exercises: List<LoggedExercise> = emptyList(),
    val grid: List<OverloadRow>? = null,
    val chartId: String? = null,
    val chart: List<ChartPoint> = emptyList(),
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
    Period.EIGHT_WEEKS -> {
        val end = today.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY)).plusWeeks(8L * offset).plusDays(6)
        end.minusDays(55) to end
    }
}

private data class Picked(val id: String?, val points: List<ChartPoint>)

@OptIn(ExperimentalCoroutinesApi::class)
class ProgressViewModel(private val c: AppContainer) : ViewModel() {
    private val period = MutableStateFlow(Period.WEEK)
    private val offset = MutableStateFlow(0)
    private val chosen = MutableStateFlow<String?>(null)
    private val summary = combine(period, offset, c.stats.changes()) { p, o, _ -> p to o }.mapLatest { (p, o) ->
        val (from, to) = periodRange(c.stats.today(), p, o)
        Triple(p, o, c.stats.summary(from, to))
    }
    private val grid = c.stats.changes().mapLatest { c.stats.overload() }.onStart { emit(emptyList()) }
    private val picked = combine(chosen, grid, c.stats.loggedExercises, c.stats.changes()) { id, g, ex, _ -> Triple(id ?: g.firstOrNull()?.exerciseId, ex, Unit) }
        .mapLatest { (id, ex, _) ->
            val e = ex.firstOrNull { it.exercise.id == id }?.exercise ?: return@mapLatest Picked(id, emptyList())
            val pts = c.stats.exerciseStats(e).sessions.takeLast(16).mapNotNull { p -> p.bestE1rmMg?.let { ChartPoint(Fmt.day(p.localDate), it.toDouble()) } }
            val best = pts.maxOfOrNull { it.value }
            Picked(id, pts.map { if (it.value == best) it.copy(highlight = true) else it })
        }
    val ui = combine(summary, c.stats.loggedExercises, grid, picked) { (p, o, s), ex, g, pk -> ProgressUi(true, p, o, s, ex, g, pk.id, pk.points) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), ProgressUi())

    fun setPeriod(p: Period) { period.value = p; offset.value = 0 }
    fun shift(by: Int) { offset.value = (offset.value + by).coerceAtMost(0) }
    fun chart(id: String) { chosen.value = id }
}

/** Stats: the answer first ("are you getting stronger?"), then the week-by-week grid, the 1RM chart, records, muscles and totals. */
@Composable
fun ProgressScreen(
    settings: Settings,
    onOpenSettings: () -> Unit,
    onOpenExercise: (String) -> Unit,
    onOpenPlates: () -> Unit,
) {
    val vm = appViewModel { ProgressViewModel(it) }
    val ui by vm.ui.collectAsStateWithLifecycle()
    val c = StackUpTheme.colors
    Column(Modifier.fillMaxSize().background(c.bg)) {
        TabHeader("Stats", settings.userName, onOpenSettings)
        Column(Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(horizontal = 16.dp).padding(top = 4.dp, bottom = 24.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Segmented(Period.entries, ui.period, { it.label }, vm::setPeriod, Modifier.fillMaxWidth(), equal = true)
            val s = ui.summary
            val grid = ui.grid
            if (ui.loaded && s != null && s.sessions.isEmpty() && ui.exercises.isEmpty()) {
                EmptyState(Mascot.CoachChartBoard, title = "Nothing to chart yet", body = "Finish a workout and your answer, records, muscle map and totals show up here. Nothing is made up.")
            } else {
                if (grid != null) Answer(grid)
                if (!grid.isNullOrEmpty()) Grid(grid, settings, onOpenExercise)
                if (!grid.isNullOrEmpty()) E1rmCard(grid, ui.chartId, ui.chart, settings, vm::chart)
                if (s != null) {
                    PeriodHeader(s, ui.period, ui.offset, onPrev = { vm.shift(-1) }, onNext = { vm.shift(1) })
                    if (s.prs.isNotEmpty()) PrCard(s, settings)
                    MuscleCard(s)
                    Totals(s, settings.massUnit, ui.period)
                }
                if (ui.exercises.isNotEmpty()) {
                    SectionLabel("Your exercises")
                    StackCard(Modifier.fillMaxWidth()) {
                        Column {
                            ui.exercises.take(40).forEach { e ->
                                ClickRow({ onOpenExercise(e.exercise.id) }, Modifier.padding(horizontal = 12.dp), label = "Open ${e.exercise.name}") {
                                    ExerciseThumb(e.exercise.imageKey, 48.dp)
                                    Column(Modifier.weight(1f).padding(horizontal = 12.dp)) {
                                        Text(e.exercise.name, style = StackUpTheme.type.bodyStrong, color = c.ink)
                                        Muted("${e.sessions} workout${if (e.sessions == 1) "" else "s"}, last ${Fmt.day(java.time.Instant.ofEpochMilli(e.lastAt).atZone(java.time.ZoneId.systemDefault()).toLocalDate().toString())}")
                                    }
                                    androidx.compose.material3.Icon(StackIcons.ChevronRight, null, tint = c.ink2)
                                }
                            }
                        }
                    }
                }
            }
            StackCard(Modifier.fillMaxWidth(), onClick = onOpenPlates, onClickLabel = "Open plate calculator") {
                Row(Modifier.padding(horizontal = 16.dp, vertical = 14.dp), verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text("Plate calculator", style = StackUpTheme.type.bodyStrong, color = c.ink)
                        Muted("Which plates go on each side for a target weight")
                    }
                    androidx.compose.material3.Icon(StackIcons.ChevronRight, null, tint = c.ink2)
                }
            }
        }
    }
}

@Composable
private fun Answer(grid: List<OverloadRow>) {
    val c = StackUpTheme.colors
    val up = grid.count { it.isUp }
    val total = grid.size
    val fresh = grid.count { it.verdict is io.github.harshaggarwal18.stackup.domain.analytics.Verdict.New }
    val answer = when {
        total == 0 -> "Log weighted lifts for a couple of weeks and the answer shows here."
        fresh == total -> "Too early to tell. Train these lifts again next week and the answer shows here."
        up == 0 -> "Not yet. None of your ${total - fresh} lifts with two weeks of data is up over these 8 weeks."
        up * 2 >= total -> "Yes. $up of your $total lifts ${if (up == 1) "is" else "are"} up."
        else -> "$up of your $total lifts ${if (up == 1) "is" else "are"} up."
    }
    StackCard(Modifier.fillMaxWidth()) {
        Row(Modifier.padding(start = 16.dp, end = 4.dp), verticalAlignment = Alignment.Bottom) {
            Column(Modifier.weight(1f).padding(vertical = 16.dp)) {
                Text("Are you getting stronger?", style = StackUpTheme.type.label, color = c.ink2)
                Text(answer, style = StackUpTheme.type.h2, color = c.ink, modifier = Modifier.padding(top = 4.dp))
                if (total > 0) Muted("Best estimated 1-rep max each week, last 8 weeks.", Modifier.padding(top = 6.dp))
            }
            MascotImage(Mascot.CoachChartBoard, 112.dp, decorative = true)
        }
    }
}

private val weekLabel = DateTimeFormatter.ofPattern("d MMM", Locale.getDefault())

/** Lifts by 8 weeks. Every cell has a shape as well as a colour: up triangle, level bar, down triangle, empty when not trained. */
@Composable
private fun Grid(rows: List<OverloadRow>, settings: Settings, onOpenExercise: (String) -> Unit) {
    val c = StackUpTheme.colors
    val weeks = io.github.harshaggarwal18.stackup.domain.analytics.Overload.weeks(LocalDate.now())
    StackCard(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(16.dp)) {
            Text("Week by week", style = StackUpTheme.type.h3, color = c.ink)
            Muted("Each week against the last week you did that lift.", Modifier.padding(bottom = 8.dp))
            rows.forEach { r ->
                val counts = r.cells.groupingBy { it }.eachCount()
                val desc = "${r.name}: up ${counts[WeekCell.UP] ?: 0} weeks, level ${counts[WeekCell.SAME] ?: 0}, down ${counts[WeekCell.DOWN] ?: 0}. Overall ${verdictText(r.verdict, settings)}."
                Row(
                    Modifier.fillMaxWidth().heightIn(min = 48.dp).clickable(onClickLabel = "Open ${r.name}") { onOpenExercise(r.exerciseId) }
                        .semantics(mergeDescendants = true) { contentDescription = desc },
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(r.name, style = StackUpTheme.type.small, color = c.ink, maxLines = 2, overflow = TextOverflow.Ellipsis, modifier = Modifier.width(92.dp))
                    Row(Modifier.weight(1f), horizontalArrangement = Arrangement.spacedBy(3.dp)) {
                        r.cells.forEach { cell -> Cell(cell, Modifier.weight(1f)) }
                    }
                    Box(Modifier.width(70.dp), contentAlignment = Alignment.CenterEnd) { VerdictTag(r.verdict, settings) }
                }
            }
            Row(Modifier.fillMaxWidth().padding(top = 4.dp)) {
                Spacer(Modifier.width(92.dp))
                Text(weeks.first().format(weekLabel), style = StackUpTheme.type.label, color = c.ink3, modifier = Modifier.weight(1f))
                Text("This week", style = StackUpTheme.type.label, color = c.ink3)
                Spacer(Modifier.width(70.dp))
            }
            Row(Modifier.padding(top = 10.dp), horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
                listOf(WeekCell.UP to "More", WeekCell.SAME to "Same", WeekCell.DOWN to "Less", WeekCell.NONE to "Not trained").forEach { (cell, label) ->
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                        Cell(cell, Modifier.size(14.dp))
                        Text(label, style = StackUpTheme.type.label, color = c.ink2)
                    }
                }
            }
        }
    }
}

@Composable
private fun Cell(cell: WeekCell, modifier: Modifier) {
    val c = StackUpTheme.colors
    val bg = when (cell) { WeekCell.UP -> c.up; WeekCell.SAME -> c.ink2; WeekCell.DOWN -> c.less; WeekCell.NONE -> c.surface3 }
    Canvas(modifier.aspectRatio(1f).clip(RoundedCornerShape(4.dp))) {
        drawRect(bg)
        val mark = if (c.isDark) c.bg else c.surface
        val w = size.width; val h = size.height
        when (cell) {
            WeekCell.UP -> drawPath(Path().apply { moveTo(w * .5f, h * .28f); lineTo(w * .74f, h * .68f); lineTo(w * .26f, h * .68f); close() }, mark, style = Fill)
            WeekCell.DOWN -> drawPath(Path().apply { moveTo(w * .26f, h * .32f); lineTo(w * .74f, h * .32f); lineTo(w * .5f, h * .72f); close() }, mark, style = Fill)
            WeekCell.SAME -> drawRect(mark, Offset(w * .26f, h * .44f), Size(w * .48f, h * .12f))
            WeekCell.NONE -> Unit
        }
    }
}

private fun verdictText(v: Verdict, s: Settings): String = when (v) {
    is Verdict.Up -> "+" + Fmt.mass(v.deltaMg, s.massUnit) + " " + s.massUnit.symbol
    is Verdict.Down -> "−" + Fmt.mass(v.deltaMg, s.massUnit) + " " + s.massUnit.symbol
    Verdict.Record -> "Record"
    Verdict.Steady -> "Steady"
    Verdict.New -> "New"
}

@Composable
private fun VerdictTag(v: Verdict, s: Settings) {
    val tone = when (v) { is Verdict.Up, Verdict.Record -> TagTone.Up; is Verdict.Down -> TagTone.Down; else -> TagTone.Neutral }
    Tag(verdictText(v, s), tone = tone, icon = if (v == Verdict.Record) StackIcons.Trophy else null)
}

@Composable
private fun E1rmCard(rows: List<OverloadRow>, chosen: String?, points: List<ChartPoint>, settings: Settings, onPick: (String) -> Unit) {
    val c = StackUpTheme.colors
    StackCard(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(vertical = 16.dp)) {
            Text("Estimated 1-rep max", style = StackUpTheme.type.h3, color = c.ink, modifier = Modifier.padding(horizontal = 16.dp))
            Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(horizontal = 16.dp, vertical = 10.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                rows.forEach { r -> SelectChip(r.name, r.exerciseId == chosen, { onPick(r.exerciseId) }) }
            }
            val name = rows.firstOrNull { it.exerciseId == chosen }?.name ?: ""
            LineChart(points, { Fmt.mass(it.toLong(), settings.massUnit) + " " + settings.massUnit.symbol }, "Estimated 1-rep max for $name", Modifier.padding(horizontal = 16.dp))
            Muted("Epley: weight × (1 + reps ÷ 30), from working sets of 1 to 12 reps. A single rep counts as itself. It is an estimate, not a tested max. Filled dot: best.", Modifier.padding(horizontal = 16.dp, vertical = 4.dp))
        }
    }
}

private val shortDay = DateTimeFormatter.ofPattern("d MMM", Locale.getDefault())

@Composable
private fun PeriodHeader(s: PeriodSummary, period: Period, offset: Int, onPrev: () -> Unit, onNext: () -> Unit) {
    val label = when {
        offset == 0 && period == Period.WEEK -> "This week"
        offset == -1 && period == Period.WEEK -> "Last week"
        offset == 0 && period == Period.EIGHT_WEEKS -> "Last 8 weeks"
        period == Period.MONTH -> Fmt.month(s.from)
        else -> "${s.from.format(shortDay)} to ${s.to.format(shortDay)}"
    }
    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(top = 6.dp)) {
        StackIconButton(StackIcons.Back, "Previous period", onPrev)
        Text(label, style = StackUpTheme.type.h3, color = StackUpTheme.colors.ink, modifier = Modifier.weight(1f), textAlign = TextAlign.Center)
        if (offset < 0) StackIconButton(StackIcons.ChevronRight, "Next period", onNext)
        else Box(Modifier.size(48.dp))
    }
}

@Composable
private fun Totals(s: PeriodSummary, unit: MassUnit, period: Period) {
    val c = StackUpTheme.colors
    StackCard(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Text("Totals", style = StackUpTheme.type.h3, color = c.ink)
            Row {
                Total(s.sessions.size.toString(), if (s.sessions.size == 1) "workout" else "workouts", Modifier.weight(1f))
                Total(Fmt.minutes(s.totalMs), "training", Modifier.weight(1f))
            }
            Row {
                Total(Fmt.volume(s.volumeMgReps, unit), "volume", Modifier.weight(1f))
                Total(s.workingSets.toString(), "working sets", Modifier.weight(1f))
            }
            Consistency(s, period)
            Muted("Volume = weight × reps of completed sets, warm-ups left out. Bodyweight, timed and cardio work are not in volume.")
        }
    }
}

@Composable
private fun Total(value: String, label: String, modifier: Modifier) {
    Column(modifier) {
        Text(value, style = StackUpTheme.type.numberL, color = StackUpTheme.colors.ink, maxLines = 1)
        Text(label, style = StackUpTheme.type.label, color = StackUpTheme.colors.ink2)
    }
}

@Composable
private fun Consistency(s: PeriodSummary, period: Period) {
    val c = StackUpTheme.colors
    val days = generateSequence(s.from) { it.plusDays(1) }.takeWhile { !it.isAfter(s.to) }.toList()
    val trained = s.days
    val desc = "Trained on ${trained.size} of ${days.size} days"
    Column(Modifier.semantics(mergeDescendants = true) { contentDescription = desc }) {
        Muted(desc)
        val rows = if (period == Period.WEEK) listOf(days) else days.chunked(7)
        rows.forEach { row ->
            Row(Modifier.fillMaxWidth().padding(top = 5.dp), horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                row.forEach { d ->
                    val on = d.toString() in trained
                    Box(
                        Modifier.weight(1f).height(if (period == Period.WEEK) 30.dp else 22.dp).clip(RoundedCornerShape(6.dp)).background(if (on) c.selected else c.surface2),
                        contentAlignment = Alignment.Center,
                    ) {
                        if (period == Period.WEEK) Text(d.dayOfWeek.name.take(1), style = StackUpTheme.type.label, color = if (on) c.onSelected else c.ink2)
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
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text("Sets by muscle", style = StackUpTheme.type.h3, color = c.ink)
            val worked = s.muscles.primary.entries.sortedByDescending { it.value }
            if (worked.isEmpty()) Muted("No working sets for muscles in this period.")
            val max = worked.maxOfOrNull { it.value } ?: 0
            worked.forEach { BarRow(Labels.muscle(it.key), it.value, max) }
            val secondary = s.muscles.secondary.entries.sortedByDescending { it.value }
            if (secondary.isNotEmpty()) {
                Text("Also worked (not added to the totals)", style = StackUpTheme.type.label, color = c.ink2, modifier = Modifier.padding(top = 8.dp))
                secondary.take(6).forEach { BarRow(Labels.muscle(it.key), it.value, max, color = c.info.copy(alpha = 0.4f)) }
            }
            if (worked.isNotEmpty()) BodyMap(s.muscles.primary, Modifier.fillMaxWidth().padding(top = 8.dp))
            Muted("Each completed working set counts once for each main muscle of its exercise. Warm-ups, cardio, yoga and mobility are not counted. It shows what you logged, not how hard a muscle worked or whether it has recovered.")
        }
    }
}

@Composable
private fun PrCard(s: PeriodSummary, settings: Settings) {
    val c = StackUpTheme.colors
    StackCard(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("Records", style = StackUpTheme.type.h3, color = c.ink, modifier = Modifier.weight(1f))
                PrTag()
            }
            s.prs.take(12).forEach { pr ->
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text(pr.name, style = StackUpTheme.type.bodyStrong, color = c.ink)
                        Muted("${pr.event.kind.title}, ${Fmt.day(pr.event.localDate)}")
                    }
                    Text(RecordFormat.value(pr.event.kind, pr.event.value, settings), style = StackUpTheme.type.numberS, color = c.up)
                }
            }
            if (s.prs.size > 12) Muted("and ${s.prs.size - 12} more")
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

