package io.github.harshaggarwal18.stackup.ui.today

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import io.github.harshaggarwal18.stackup.AppContainer
import io.github.harshaggarwal18.stackup.data.db.dao.SessionSummaryRow
import io.github.harshaggarwal18.stackup.data.db.entity.RoutineTint
import io.github.harshaggarwal18.stackup.data.db.entity.SessionEntity
import io.github.harshaggarwal18.stackup.data.repo.RoutineSummary
import io.github.harshaggarwal18.stackup.ui.common.Fmt
import io.github.harshaggarwal18.stackup.ui.common.SectionLabel
import io.github.harshaggarwal18.stackup.ui.common.appViewModel
import io.github.harshaggarwal18.stackup.ui.components.Bubble
import io.github.harshaggarwal18.stackup.ui.components.ButtonKind
import io.github.harshaggarwal18.stackup.ui.components.Mascot
import io.github.harshaggarwal18.stackup.ui.components.Muted
import io.github.harshaggarwal18.stackup.ui.components.ScreenBody
import io.github.harshaggarwal18.stackup.ui.components.SettingsAction
import io.github.harshaggarwal18.stackup.ui.components.StackButton
import io.github.harshaggarwal18.stackup.ui.components.StackCard
import io.github.harshaggarwal18.stackup.ui.components.StackHeader
import io.github.harshaggarwal18.stackup.ui.components.StackIcons
import io.github.harshaggarwal18.stackup.ui.components.tintStrong
import io.github.harshaggarwal18.stackup.ui.start.StartKind
import io.github.harshaggarwal18.stackup.ui.start.rememberStarter
import io.github.harshaggarwal18.stackup.ui.theme.StackUpTheme
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.temporal.TemporalAdjusters

data class TodayUi(
    val loaded: Boolean = false,
    val active: SessionEntity? = null,
    val routines: List<RoutineSummary> = emptyList(),
    val week: List<SessionEntity> = emptyList(),
    val last: SessionSummaryRow? = null,
    val plan: io.github.harshaggarwal18.stackup.data.plan.PlanState? = null,
    val stepsToday: io.github.harshaggarwal18.stackup.data.db.entity.StepDayEntity? = null,
)

class TodayViewModel(private val c: AppContainer) : ViewModel() {
    private val monday = LocalDate.now().with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY))
    private val dao = c.database.sessionDao()
    private val today = LocalDate.now()
    private val extras = combine(c.plans.state, c.steps.observe(today, today)) { p, st -> p to st.firstOrNull() }
    val ui = combine(c.workouts.active, c.routines.routines, dao.observeFinishedBetween(monday.toString(), monday.plusDays(6).toString()), dao.observeFinishedSummaries(1), extras) { a, r, w, l, (p, st) ->
        TodayUi(true, a, r, w, l.firstOrNull(), p, st)
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), TodayUi())

    fun skipPlanDay() = viewModelScope.launch { c.plans.skip() }
}

@Composable
fun TodayScreen(onOpenSettings: () -> Unit, onOpenWorkout: (String) -> Unit, onOpenSession: (String) -> Unit, onOpenRoutines: () -> Unit, onOpenSteps: () -> Unit = {}, onOpenPlan: () -> Unit = {}) {
    val vm = appViewModel { TodayViewModel(it) }
    val ui by vm.ui.collectAsStateWithLifecycle()
    val starter = rememberStarter(onOpenWorkout)
    val c = StackUpTheme.colors
    val tints = ui.routines.associate { it.routine.id to it.routine.tint }
    val bubble = when {
        ui.active != null -> "Your workout is still going. Pick up where you left off."
        ui.week.isNotEmpty() -> "${ui.week.size} plate${if (ui.week.size == 1) "" else "s"} on this week's stack."
        else -> "Each workout adds a plate to your week's stack."
    }
    Column(Modifier.fillMaxSize()) {
        StackHeader(
            title = "Today", tint = if (c.isDark) c.tealL else c.teal,
            actions = { SettingsAction(onOpenSettings) },
            bubble = { Bubble(bubble, it) },
            mascot = if (ui.active != null) Mascot.CoachPointingYouCanDoIt else if (ui.week.isNotEmpty()) Mascot.CoachProudHandsOnHips else Mascot.CoachHappyWelcome,
        )
        ScreenBody(withMascot = true) {
            val active = ui.active
            if (active != null) {
                StackCard(Modifier.fillMaxWidth(), hero = true, color = c.tealL, onClick = { onOpenWorkout(active.id) }, onClickLabel = "Continue workout") {
                    Column(Modifier.padding(16.dp)) {
                        Text("IN PROGRESS", style = StackUpTheme.type.label, color = c.ink2)
                        Text(active.name, style = StackUpTheme.type.h2, color = c.ink, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        Elapsed(active.startedAt)
                        StackButton("Continue workout", { onOpenWorkout(active.id) }, Modifier.fillMaxWidth().padding(top = 10.dp), kind = ButtonKind.Primary, large = true, icon = StackIcons.Play)
                    }
                }
            } else {
                ui.plan?.let { plan -> PlanCard(plan, onStart = { id -> starter.start(StartKind.Routine(id)) }, onSkip = vm::skipPlanDay, onOpenPlan = onOpenPlan) }
                StackButton("Start empty workout", { starter.start(StartKind.Empty) }, Modifier.fillMaxWidth(), kind = if (ui.plan == null) ButtonKind.Primary else ButtonKind.Default, large = ui.plan == null, icon = StackIcons.Play)
            }
            WeekCard(ui.week, tints)
            StackCard(Modifier.fillMaxWidth().padding(top = 10.dp), onClick = onOpenSteps, onClickLabel = "Open steps") {
                Row(Modifier.padding(horizontal = 14.dp, vertical = 12.dp), verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        val st = ui.stepsToday
                        Text(if (st != null) io.github.harshaggarwal18.stackup.ui.steps.stepsText(st.steps) + " steps today" else "Steps", style = StackUpTheme.type.bodyStrong, color = c.ink)
                        Muted(if (st != null) "From Health Connect, updated " + Fmt.clock(st.fetchedAt, java.time.ZoneId.systemDefault().id) else "See daily steps from Samsung Health or other apps via Health Connect")
                    }
                    androidx.compose.material3.Icon(StackIcons.ChevronRight, null, tint = c.ink2)
                }
            }
            if (ui.routines.isNotEmpty()) {
                SectionLabel("Start a routine")
                ui.routines.take(3).forEach { r ->
                    StackCard(Modifier.fillMaxWidth().padding(bottom = 10.dp)) {
                        Row(Modifier.padding(start = 14.dp, end = 8.dp, top = 8.dp, bottom = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                            Canvas(Modifier.size(12.dp)) { drawCircle(c.tintStrong(r.routine.tint)) }
                            Column(Modifier.weight(1f).padding(horizontal = 10.dp)) {
                                Text(r.routine.name, style = StackUpTheme.type.bodyStrong, color = c.ink, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                Muted("${r.exerciseNames.size} exercises")
                            }
                            StackButton("Start", { starter.start(StartKind.Routine(r.routine.id)) }, kind = ButtonKind.Soft, enabled = ui.active == null && r.exerciseNames.isNotEmpty())
                        }
                    }
                }
                if (ui.routines.size > 3) StackButton("All routines", onOpenRoutines, Modifier.fillMaxWidth(), kind = ButtonKind.Quiet)
            } else if (ui.loaded) {
                StackButton("Make a routine", onOpenRoutines, Modifier.fillMaxWidth().padding(top = 12.dp), icon = StackIcons.Routines)
            }
            ui.last?.let { last ->
                SectionLabel("Last workout")
                StackCard(Modifier.fillMaxWidth(), onClick = { onOpenSession(last.session.id) }, onClickLabel = "Open last workout") {
                    Column(Modifier.padding(14.dp)) {
                        Text(last.session.name, style = StackUpTheme.type.h3, color = c.ink)
                        Muted(listOfNotNull(Fmt.day(last.session.localDate), last.session.endedAt?.let { Fmt.minutes(it - last.session.startedAt) }, "${last.setCount} sets").joinToString(" · "))
                    }
                }
            }
        }
    }
}

@Composable
private fun PlanCard(plan: io.github.harshaggarwal18.stackup.data.plan.PlanState, onStart: (String) -> Unit, onSkip: () -> Unit, onOpenPlan: () -> Unit) {
    val c = StackUpTheme.colors
    val item = plan.current ?: return
    StackCard(Modifier.fillMaxWidth().padding(bottom = 10.dp), hero = true, color = c.goldL, onClick = onOpenPlan, onClickLabel = "Open plan") {
        Column(Modifier.padding(16.dp)) {
            Text("NEXT IN ${plan.name.uppercase()}", style = StackUpTheme.type.label, color = c.onBright, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(item.title, style = StackUpTheme.type.h2, color = c.onBright, maxLines = 2, overflow = TextOverflow.Ellipsis)
            Text("Day ${plan.next + 1} of ${plan.items.size}" + if (plan.round > 1) " · round ${plan.round}" else "", style = StackUpTheme.type.small, color = c.onBright)
            Row(Modifier.padding(top = 10.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                if (item.routineId != null) {
                    StackButton("Start", { onStart(item.routineId) }, Modifier.weight(1f), kind = ButtonKind.Primary, icon = StackIcons.Play)
                    StackButton("Skip day", onSkip, kind = ButtonKind.Default)
                } else {
                    StackButton("Rest day done", onSkip, Modifier.weight(1f), kind = ButtonKind.Primary)
                }
            }
        }
    }
}

@Composable
private fun Elapsed(startedAt: Long) {
    var now by remember { mutableLongStateOf(System.currentTimeMillis()) }
    LaunchedEffect(startedAt) { while (true) { now = System.currentTimeMillis(); delay(1000) } }
    Muted("Started ${Fmt.duration((now - startedAt).coerceAtLeast(0))} ago")
}

/** This week's sessions drawn as a stack of plates, one per workout, in the routine's colour. */
@Composable
private fun WeekCard(week: List<SessionEntity>, tints: Map<String, RoutineTint>) {
    val c = StackUpTheme.colors
    val minutes = week.sumOf { s -> s.endedAt?.let { it - s.startedAt } ?: 0L }
    StackCard(Modifier.fillMaxWidth().padding(top = 14.dp)) {
        Row(Modifier.padding(14.dp), verticalAlignment = Alignment.Bottom) {
            val colors = week.sortedBy { it.startedAt }.map { s -> s.routineId?.let { tints[it] }?.let { c.tintStrong(it) } ?: c.teal }
            Canvas(
                Modifier.width(96.dp).size(96.dp, 104.dp).semantics { contentDescription = "${week.size} workouts this week" },
            ) {
                val barW = 10.dp.toPx(); val plateH = 11.dp.toPx(); val gap = 2.dp.toPx(); val stroke = 2.dp.toPx()
                drawRoundRect(c.line, Offset(size.width / 2 - barW / 2, 0f), Size(barW, size.height), CornerRadius(barW / 2))
                colors.take(8).forEachIndexed { i, col ->
                    val w = size.width * (0.95f - i * 0.04f)
                    val top = size.height - (i + 1) * (plateH + gap)
                    drawRoundRect(col, Offset((size.width - w) / 2, top), Size(w, plateH), CornerRadius(plateH / 2))
                    drawRoundRect(c.ink, Offset((size.width - w) / 2, top), Size(w, plateH), CornerRadius(plateH / 2), style = Stroke(stroke))
                }
                if (colors.isEmpty()) drawRoundRect(c.line, Offset(0f, size.height - plateH), Size(size.width, plateH), CornerRadius(plateH / 2), style = Stroke(stroke))
            }
            Column(Modifier.weight(1f).padding(start = 14.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text("THIS WEEK", style = StackUpTheme.type.label, color = c.ink2)
                Text(if (week.isEmpty()) "No plates yet" else "${week.size} workout${if (week.size == 1) "" else "s"}", style = StackUpTheme.type.h2, color = c.ink)
                if (minutes >= 60_000) Muted(Fmt.minutes(minutes) + " training")
                Row(Modifier.padding(top = 6.dp), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    val monday = LocalDate.now().with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY))
                    val days = week.map { it.localDate }.toSet()
                    (0..6).forEach { d ->
                        val day = monday.plusDays(d.toLong())
                        val on = day.toString() in days
                        Box(Modifier.size(22.dp), contentAlignment = Alignment.Center) {
                            Canvas(Modifier.fillMaxSize()) { if (on) drawCircle(c.teal) else drawCircle(c.line, style = Stroke(2.dp.toPx())) }
                            Text("MTWTFSS"[d].toString(), style = StackUpTheme.type.label, color = if (on) c.onBright else c.ink2)
                        }
                    }
                }
            }
        }
    }
}
