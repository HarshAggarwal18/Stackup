package io.github.harshaggarwal18.stackup.ui.today

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import io.github.harshaggarwal18.stackup.AppContainer
import io.github.harshaggarwal18.stackup.data.db.entity.MeasurementEntity
import io.github.harshaggarwal18.stackup.data.db.entity.MeasurementKind
import io.github.harshaggarwal18.stackup.data.db.entity.SessionEntity
import io.github.harshaggarwal18.stackup.data.db.entity.SessionSetEntity
import io.github.harshaggarwal18.stackup.data.db.entity.StepDayEntity
import io.github.harshaggarwal18.stackup.data.plan.PlanState
import io.github.harshaggarwal18.stackup.data.db.dao.SessionSummaryRow
import io.github.harshaggarwal18.stackup.data.prefs.Settings
import io.github.harshaggarwal18.stackup.data.repo.RoutineExerciseDraft
import io.github.harshaggarwal18.stackup.data.repo.RoutineSummary
import io.github.harshaggarwal18.stackup.domain.workout.SetMath
import io.github.harshaggarwal18.stackup.ui.body.Measure
import io.github.harshaggarwal18.stackup.ui.body.measureText
import io.github.harshaggarwal18.stackup.ui.common.Fmt
import io.github.harshaggarwal18.stackup.ui.common.Fill
import io.github.harshaggarwal18.stackup.ui.common.Gap
import io.github.harshaggarwal18.stackup.ui.common.SectionLabel
import io.github.harshaggarwal18.stackup.ui.common.appViewModel
import io.github.harshaggarwal18.stackup.ui.components.*
import io.github.harshaggarwal18.stackup.ui.start.StartKind
import io.github.harshaggarwal18.stackup.ui.start.rememberStarter
import io.github.harshaggarwal18.stackup.ui.theme.StackUpTheme
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.launch
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.temporal.TemporalAdjusters

/** The workout Today points at, with each exercise's best working set from last time. */
data class NextUp(val routineId: String, val name: String, val exercises: List<Pair<RoutineExerciseDraft, SessionSetEntity?>>)

data class TodayUi(
    val loaded: Boolean = false,
    val active: SessionEntity? = null,
    val routines: List<RoutineSummary> = emptyList(),
    val week: List<SessionEntity> = emptyList(),
    val last: SessionSummaryRow? = null,
    val plan: PlanState? = null,
    val stepsToday: StepDayEntity? = null,
    val settings: Settings = Settings(setupDone = true),
    val bodyWeight: MeasurementEntity? = null,
    val next: NextUp? = null,
) {
    val trainDays: Set<DayOfWeek> get() = settings.trainDays
    /** null when no training days are set. */
    val trainingToday: Boolean? get() = if (trainDays.isEmpty()) null else LocalDate.now().dayOfWeek in trainDays
}

private data class Extras(val plan: PlanState?, val steps: StepDayEntity?, val settings: Settings, val weight: MeasurementEntity?)

/** Which routine is next: the plan's day, else the one after the last routine trained, else the first. */
internal fun nextRoutineId(plan: PlanState?, routines: List<RoutineSummary>, lastRoutineId: String?): String? {
    plan?.current?.let { return it.routineId }
    val usable = routines.filter { it.exerciseNames.isNotEmpty() }
    if (usable.isEmpty()) return null
    val i = usable.indexOfFirst { it.routine.id == lastRoutineId }
    return if (i < 0) usable.first().routine.id else usable[(i + 1) % usable.size].routine.id
}

/** The set to show as "last time": the heaviest working set, then the one with most reps. */
internal fun bestOf(sets: List<SessionSetEntity>): SessionSetEntity? = sets.filter { SetMath.isWorkingSet(it) }
    .maxWithOrNull(compareBy<SessionSetEntity>({ it.loadMg ?: 0L }, { it.reps ?: 0 }, { it.durationMs ?: 0L }, { it.distanceMm ?: 0L }))

@OptIn(kotlinx.coroutines.ExperimentalCoroutinesApi::class)
class TodayViewModel(private val c: AppContainer) : ViewModel() {
    private val monday = LocalDate.now().with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY))
    private val dao = c.database.sessionDao()
    private val today = LocalDate.now()
    private val weight = c.body.measurements.map { all -> all.firstOrNull { it.kind == MeasurementKind.BODY_WEIGHT && it.customTypeId == null } }
    private val extras = combine(c.plans.state, c.steps.observe(today, today), c.settings.settings, weight) { p, st, s, w -> Extras(p, st.firstOrNull(), s, w) }
    private val base = combine(c.workouts.active, c.routines.routines, dao.observeFinishedBetween(monday.toString(), monday.plusDays(6).toString()), dao.observeFinishedSummaries(1), extras) { a, r, w, l, x ->
        TodayUi(true, a, r, w, l.firstOrNull(), x.plan, x.steps, x.settings, x.weight)
    }
    private val next = base.map { nextRoutineId(it.plan, it.routines, it.last?.session?.routineId) to it.last?.session?.id }
        .distinctUntilChanged()
        .mapLatest { (id, _) ->
            val draft = id?.let { c.routines.load(it) } ?: return@mapLatest null
            NextUp(id, draft.name, draft.exercises.map { e -> e to bestOf(c.workouts.lastTime(e.exerciseId, "")) })
        }
        .onStart { emit(null) }
    val ui = combine(base, next) { b, n -> b.copy(next = n) }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), TodayUi())

    fun skipPlanDay() = viewModelScope.launch { c.plans.skip() }
    fun hideStart() = viewModelScope.launch { c.settings.update { it.copy(startHidden = true) } }
}

/** Train > Today: the week, what's next with last time's numbers, body weight and steps, and Start within thumb reach. */
@Composable
fun TodayPane(
    onOpenWorkout: (String) -> Unit, onOpenSession: (String) -> Unit, onOpenRoutines: () -> Unit,
    onOpenSteps: () -> Unit, onOpenPlan: () -> Unit, onOpenSetup: () -> Unit, onOpenFeatures: () -> Unit,
    onOpenBody: () -> Unit, onNewRoutine: () -> Unit,
) {
    val vm = appViewModel { TodayViewModel(it) }
    val ui by vm.ui.collectAsStateWithLifecycle()
    val starter = rememberStarter(onOpenWorkout)
    val c = StackUpTheme.colors
    val t = StackUpTheme.type
    val plan = ui.plan?.takeIf { it.current != null }
    val fresh = ui.loaded && plan == null && ui.routines.isEmpty() && ui.active == null
    val rest = plan != null && ui.trainingToday == false
    Column(Modifier.fillMaxSize()) {
        Column(Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(horizontal = 16.dp).padding(top = 14.dp, bottom = 16.dp)) {
            val active = ui.active
            if (active != null) {
                StackCard(Modifier.fillMaxWidth(), onClick = { onOpenWorkout(active.id) }, onClickLabel = "Resume workout") {
                    Row(Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Text("Workout in progress", style = t.label, color = c.up)
                            Text(active.name, style = t.h2, color = c.ink, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            Elapsed(active.startedAt)
                        }
                        Icon(StackIcons.ChevronRight, null, tint = c.ink2)
                    }
                }
                Gap(18.dp)
            }
            if (fresh) {
                StartChoices(onStarter = onOpenSetup, onImport = onOpenPlan, onOwn = onNewRoutine, onJustLog = { starter.start(StartKind.Empty) })
                return@Column
            }
            WeekStrip(ui.week, ui.trainDays)
            if (plan != null) PlanLine(plan, rest, onSkip = vm::skipPlanDay, onOpenPlan = onOpenPlan)
            val next = ui.next
            if (next != null && active == null) {
                Row(Modifier.fillMaxWidth().padding(top = 18.dp), verticalAlignment = Alignment.Bottom) {
                    Column(Modifier.weight(1f)) {
                        Text(if (rest) "Next, when you train" else "Next workout", style = t.label, color = c.ink2)
                        Text(next.name, style = t.h2.copy(fontSize = androidx.compose.ui.unit.TextUnit(22f, androidx.compose.ui.unit.TextUnitType.Sp)), color = c.ink, maxLines = 2, overflow = TextOverflow.Ellipsis)
                    }
                    Text("${next.exercises.size} exercise${if (next.exercises.size == 1) "" else "s"}", style = t.label, color = c.ink2)
                }
                StackCard(Modifier.fillMaxWidth().padding(top = 10.dp)) {
                    Column(Modifier.padding(horizontal = 16.dp, vertical = 2.dp)) {
                        if (next.exercises.any { it.second != null }) {
                            Row(Modifier.fillMaxWidth().padding(top = 8.dp)) { Fill(); Text("Last time", style = t.label, color = c.ink2) }
                        }
                        next.exercises.forEachIndexed { i, (e, last) ->
                            if (i > 0) HorizontalDivider(color = c.line, thickness = 1.dp)
                            Row(Modifier.fillMaxWidth().heightIn(min = 44.dp), verticalAlignment = Alignment.CenterVertically) {
                                Text(e.name, style = t.body, color = c.ink, modifier = Modifier.weight(1f), maxLines = 1, overflow = TextOverflow.Ellipsis)
                                Text(
                                    last?.let { Fmt.setSummary(it, e.tracking, ui.settings.massUnit, Fmt.distanceUnitFor(e.tracking, ui.settings.distanceUnit)) } ?: "New",
                                    style = if (last != null) t.numberS else t.label, color = if (last != null) c.info else c.ink3, textAlign = TextAlign.End,
                                )
                            }
                        }
                    }
                }
                StackButton("Start an empty workout instead", { starter.start(StartKind.Empty) }, Modifier.fillMaxWidth().padding(top = 4.dp), kind = ButtonKind.Quiet)
            }
            Row(Modifier.fillMaxWidth().padding(top = 12.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                val w = ui.bodyWeight
                Tile("Body weight", w?.let { measureText(it, Measure(MeasurementKind.BODY_WEIGHT), ui.settings).substringBefore(' ') },
                    w?.let { "${ui.settings.massUnit.symbol}, ${shortDay(it.localDate)}" } ?: "Tap to log", onOpenBody, Modifier.weight(1f))
                val st = ui.stepsToday
                Tile("Steps", st?.let { io.github.harshaggarwal18.stackup.ui.steps.stepsText(it.steps) },
                    if (st == null) "Connect" else if (ui.settings.stepGoal > 0) "of " + io.github.harshaggarwal18.stackup.ui.steps.stepsText(ui.settings.stepGoal.toLong()) else "today",
                    onOpenSteps, Modifier.weight(1f))
            }
            if (ui.loaded && !ui.settings.startHidden) {
                GettingStarted(
                    planReady = plan != null || ui.routines.isNotEmpty(), firstWorkout = ui.last != null, bodyWeight = ui.bodyWeight != null,
                    sawFeatures = "features" in ui.settings.seenTips,
                    onPlan = onOpenSetup, onWorkout = { ui.next?.let { starter.start(StartKind.Routine(it.routineId)) } ?: starter.start(StartKind.Empty) },
                    onBody = onOpenBody, onFeatures = onOpenFeatures, onHide = vm::hideStart,
                )
            }
            ui.last?.let { last ->
                SectionLabel("Last workout")
                StackCard(Modifier.fillMaxWidth(), onClick = { onOpenSession(last.session.id) }, onClickLabel = "Open last workout") {
                    Row(Modifier.padding(horizontal = 16.dp, vertical = 14.dp), verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Text(last.session.name, style = t.h3, color = c.ink, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            Muted(listOfNotNull(Fmt.day(last.session.localDate), last.session.endedAt?.let { Fmt.minutes(it - last.session.startedAt) }, "${last.setCount} sets").joinToString(", "))
                        }
                        Icon(StackIcons.ChevronRight, null, tint = c.ink2)
                    }
                }
            }
            if (ui.routines.isNotEmpty() && ui.next == null && active == null) {
                StackButton("See your routines", onOpenRoutines, Modifier.fillMaxWidth().padding(top = 10.dp))
            }
        }
        // The main action sits in the thumb zone, never scrolled away.
        val active = ui.active
        val next = ui.next
        if (!fresh && ui.loaded) {
            Box(Modifier.fillMaxWidth().background(c.bg).padding(horizontal = 16.dp, vertical = 10.dp)) {
                when {
                    active != null -> StackButton("Resume workout", { onOpenWorkout(active.id) }, Modifier.fillMaxWidth(), kind = ButtonKind.Primary, large = true, icon = StackIcons.Play)
                    next != null -> StackButton(if (rest) "Train anyway: ${next.name}" else "Start ${next.name}", { starter.start(StartKind.Routine(next.routineId)) },
                        Modifier.fillMaxWidth(), kind = ButtonKind.Primary, large = true, icon = StackIcons.Play)
                    else -> StackButton("Start an empty workout", { starter.start(StartKind.Empty) }, Modifier.fillMaxWidth(), kind = ButtonKind.Primary, large = true, icon = StackIcons.Play)
                }
            }
        }
    }
}

private fun shortDay(iso: String): String {
    val d = LocalDate.parse(iso)
    val today = LocalDate.now()
    return when {
        d == today -> "today"
        d == today.minusDays(1) -> "yesterday"
        d.isAfter(today.minusDays(7)) -> d.dayOfWeek.getDisplayName(java.time.format.TextStyle.SHORT, java.util.Locale.getDefault())
        else -> Fmt.day(iso)
    }
}

@Composable
private fun Tile(label: String, value: String?, note: String, onClick: () -> Unit, modifier: Modifier) {
    val c = StackUpTheme.colors
    StackCard(modifier, onClick = onClick, onClickLabel = "Open ${label.lowercase()}") {
        Column(Modifier.padding(horizontal = 14.dp, vertical = 10.dp)) {
            Text(label, style = StackUpTheme.type.label, color = c.ink2)
            Row(verticalAlignment = Alignment.Bottom, horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                if (value != null) Text(value, style = StackUpTheme.type.numberM, color = c.ink)
                Text(note, style = StackUpTheme.type.label, color = if (value == null) c.info else c.ink2, modifier = Modifier.padding(bottom = 2.dp), maxLines = 1)
            }
        }
    }
}

/** Monday to Sunday: white with a tick when trained, lime outline for today, a thin outline for planned days. */
@Composable
fun WeekStrip(week: List<SessionEntity>, planned: Set<DayOfWeek>, modifier: Modifier = Modifier) {
    val c = StackUpTheme.colors
    val t = StackUpTheme.type
    val today = LocalDate.now()
    val monday = today.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY))
    val days = week.map { it.localDate }.toSet()
    val locale = LocalConfiguration.current.locales[0]
    val trained = (0..6).map { monday.plusDays(it.toLong()) }.filter { it.toString() in days }
    Column(modifier) {
        Text(
            if (planned.isNotEmpty()) "This week, ${trained.size} of ${planned.size} workouts" else "This week, ${trained.size} workout${if (trained.size == 1) "" else "s"}",
            style = t.label, color = c.ink2,
        )
        val desc = "Trained: " + trained.joinToString { it.dayOfWeek.getDisplayName(java.time.format.TextStyle.FULL, locale) }.ifEmpty { "none yet" } +
            if (planned.isNotEmpty()) ". Planned: " + planned.sorted().joinToString { it.getDisplayName(java.time.format.TextStyle.FULL, locale) } else ""
        Row(Modifier.fillMaxWidth().padding(top = 8.dp).semantics(mergeDescendants = true) { contentDescription = desc }, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            (0..6).forEach { i ->
                val d = monday.plusDays(i.toLong())
                val done = d.toString() in days
                val isToday = d == today
                val plan = d.dayOfWeek in planned
                Column(Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    val shape = RoundedCornerShape(8.dp)
                    Box(
                        Modifier.fillMaxWidth().height(30.dp).clip(shape)
                            .background(if (done) c.selected else c.surface)
                            .then(
                                when {
                                    done -> Modifier
                                    isToday -> Modifier.border(2.dp, c.action, shape)
                                    plan -> Modifier.border(1.dp, c.outline, shape)
                                    else -> Modifier
                                },
                            ),
                        contentAlignment = Alignment.Center,
                    ) {
                        if (done) Icon(StackIcons.Check, null, tint = c.onSelected, modifier = Modifier.size(18.dp))
                    }
                    Text("MTWTFSS"[i].toString(), style = if (isToday) t.label.copy(fontWeight = androidx.compose.ui.text.font.FontWeight.Bold) else t.label, color = if (isToday) c.ink else c.ink2)
                }
            }
        }
    }
}

@Composable
private fun PlanLine(plan: PlanState, rest: Boolean, onSkip: () -> Unit, onOpenPlan: () -> Unit) {
    val c = StackUpTheme.colors
    val item = plan.current ?: return
    Row(
        Modifier.fillMaxWidth().padding(top = 14.dp).clip(RoundedCornerShape(14.dp)).background(c.surface).clickable(onClickLabel = "Open plan", onClick = onOpenPlan)
            .padding(start = 14.dp, end = 4.dp, top = 6.dp, bottom = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f)) {
            Text(plan.name, style = StackUpTheme.type.bodyStrong, color = c.ink, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Muted(
                "Day ${plan.next + 1} of ${plan.items.size}" + (if (plan.round > 1) ", round ${plan.round}" else "") +
                    when { item.routineId == null -> ", rest day in the plan"; rest -> ". Rest day today, the plan waits"; else -> "" },
            )
        }
        StackButton(if (item.routineId == null) "Done" else "Skip day", onSkip, kind = ButtonKind.Quiet)
    }
}

@Composable
private fun StartChoices(onStarter: () -> Unit, onImport: () -> Unit, onOwn: () -> Unit, onJustLog: () -> Unit) {
    val c = StackUpTheme.colors
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        StackCard(Modifier.fillMaxWidth()) {
            Row(Modifier.padding(16.dp), verticalAlignment = Alignment.Bottom) {
                Column(Modifier.weight(1f)) {
                    Text("Quickest", style = StackUpTheme.type.label, color = c.up)
                    Text("Get a starter plan", style = StackUpTheme.type.h2, color = c.ink)
                    Muted("A few questions, then your routines are ready to start.", Modifier.padding(top = 2.dp))
                    StackButton("Make my plan", onStarter, Modifier.fillMaxWidth().padding(top = 12.dp), kind = ButtonKind.Primary, large = true, icon = StackIcons.ArrowRight)
                }
            }
        }
        ChoiceRow("I have a plan from a trainer or AI", "Bring it in from Excel, CSV or a chat reply", onImport)
        ChoiceRow("Build my own routine", "Pick exercises from the library", onOwn)
        ChoiceRow("Just log a workout now", "Add exercises as you go", onJustLog)
    }
}

@Composable
private fun ChoiceRow(title: String, note: String, onClick: () -> Unit) {
    val c = StackUpTheme.colors
    StackCard(Modifier.fillMaxWidth(), onClick = onClick, onClickLabel = title) {
        Row(Modifier.padding(start = 16.dp, end = 10.dp, top = 12.dp, bottom = 12.dp), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(title, style = StackUpTheme.type.bodyStrong, color = c.ink)
                Muted(note)
            }
            Icon(StackIcons.ChevronRight, null, tint = c.ink2)
        }
    }
}

/** First-week checklist. Real progress only: each tick comes from data, never from tapping the row. */
@Composable
private fun GettingStarted(
    planReady: Boolean, firstWorkout: Boolean, bodyWeight: Boolean, sawFeatures: Boolean,
    onPlan: () -> Unit, onWorkout: () -> Unit, onBody: () -> Unit, onFeatures: () -> Unit, onHide: () -> Unit,
) {
    val c = StackUpTheme.colors
    val items = listOf(
        Triple("Set up your plan", planReady, onPlan),
        Triple("Finish your first workout", firstWorkout, onWorkout),
        Triple("Log your body weight", bodyWeight, onBody),
        Triple("See everything StackUp can do", sawFeatures, onFeatures),
    )
    val done = items.count { it.second }
    if (done == items.size) return
    StackCard(Modifier.fillMaxWidth().padding(top = 14.dp)) {
        Column(Modifier.padding(start = 16.dp, end = 6.dp, top = 10.dp, bottom = 6.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text("Getting started", style = StackUpTheme.type.label, color = c.ink2)
                    Text("$done of ${items.size} done", style = StackUpTheme.type.h3, color = c.ink)
                }
                StackButton("Hide", onHide, kind = ButtonKind.Quiet)
            }
            Canvas(Modifier.fillMaxWidth().padding(end = 10.dp, top = 6.dp, bottom = 4.dp).height(6.dp)) {
                drawRoundRect(c.surface3, cornerRadius = CornerRadius(size.height / 2))
                drawRoundRect(c.action, size = Size(size.width * done / items.size, size.height), cornerRadius = CornerRadius(size.height / 2))
            }
            items.forEach { (label, ok, go) ->
                Row(
                    Modifier.fillMaxWidth().heightIn(min = 48.dp).then(if (ok) Modifier else Modifier.clickable(onClickLabel = label, onClick = go))
                        .semantics(mergeDescendants = true) { stateDescription = if (ok) "Done" else "Not done" },
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Box(Modifier.size(24.dp), contentAlignment = Alignment.Center) {
                        Canvas(Modifier.fillMaxSize()) { if (ok) drawCircle(c.selected) else drawCircle(c.outline, style = Stroke(2.dp.toPx())) }
                        if (ok) Icon(StackIcons.Check, null, Modifier.size(16.dp), tint = c.onSelected)
                    }
                    Text(label, style = if (ok) StackUpTheme.type.body else StackUpTheme.type.bodyStrong, color = if (ok) c.ink2 else c.ink, modifier = Modifier.weight(1f).padding(start = 12.dp))
                    if (!ok) Icon(StackIcons.ChevronRight, null, Modifier.padding(end = 6.dp), tint = c.ink2)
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
