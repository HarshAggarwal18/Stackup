package io.github.harshaggarwal18.stackup.ui.setup

import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.health.connect.client.PermissionController
import io.github.harshaggarwal18.stackup.core.DistanceUnit
import io.github.harshaggarwal18.stackup.core.LengthUnit
import io.github.harshaggarwal18.stackup.core.MassUnit
import io.github.harshaggarwal18.stackup.core.NumberText
import io.github.harshaggarwal18.stackup.data.db.entity.MeasurementKind
import io.github.harshaggarwal18.stackup.data.health.HealthConnectSteps
import io.github.harshaggarwal18.stackup.data.health.StepsState
import io.github.harshaggarwal18.stackup.data.prefs.Settings
import io.github.harshaggarwal18.stackup.data.repo.BodyRepository
import io.github.harshaggarwal18.stackup.data.start.StarterRepository
import io.github.harshaggarwal18.stackup.domain.start.Experience
import io.github.harshaggarwal18.stackup.domain.start.TrainGoal
import io.github.harshaggarwal18.stackup.domain.start.TrainPlace
import io.github.harshaggarwal18.stackup.ui.common.SectionLabel
import io.github.harshaggarwal18.stackup.ui.common.StackField
import io.github.harshaggarwal18.stackup.ui.common.appContainer
import io.github.harshaggarwal18.stackup.ui.components.ButtonKind
import io.github.harshaggarwal18.stackup.ui.components.Mascot
import io.github.harshaggarwal18.stackup.ui.components.MascotImage
import io.github.harshaggarwal18.stackup.ui.components.SelectChip
import io.github.harshaggarwal18.stackup.ui.components.StackButton
import io.github.harshaggarwal18.stackup.ui.components.StackCard
import io.github.harshaggarwal18.stackup.ui.components.StackIconButton
import io.github.harshaggarwal18.stackup.ui.components.StackIcons
import io.github.harshaggarwal18.stackup.ui.theme.StackUpTheme
import kotlinx.coroutines.launch
import java.time.DayOfWeek
import java.time.LocalDate
import java.util.Locale

/** Where setup hands over when it ends. */
sealed interface SetupExit {
    data object Today : SetupExit
    data class StartRoutine(val routineId: String) : SetupExit
    data object ImportPlan : SetupExit
    data object Features : SetupExit
    data object NewRoutine : SetupExit
}

private enum class Step { You, Training, Kit, Ready }

/** Where the person is heading after setup; every path still goes through the body-and-kit step. */
private enum class Path { Starter, Import, Own }

/**
 * First run in four steps (you, training, body and kit, plan ready). Every answer is optional and fills a part of
 * the app, so the first screen is never empty. [starterOnly] (from Routines) asks only the training step.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SetupScreen(settings: Settings, starterOnly: Boolean, onExit: (SetupExit) -> Unit) {
    val container = appContainer()
    val scope = rememberCoroutineScope()
    val c = StackUpTheme.colors
    val steps = if (starterOnly) listOf(Step.Training, Step.Ready) else Step.entries
    var index by rememberSaveable { mutableStateOf(0) }
    val step = steps[index]
    var name by rememberSaveable { mutableStateOf(settings.userName) }
    var unit by rememberSaveable { mutableStateOf(if (settings.setupDone) settings.massUnit else defaultMassUnit()) }
    var length by rememberSaveable { mutableStateOf(if (settings.setupDone) settings.lengthUnit else if (defaultMassUnit() == MassUnit.LB) LengthUnit.IN else LengthUnit.CM) }
    var place by rememberSaveable { mutableStateOf<TrainPlace?>(null) }
    var goal by rememberSaveable { mutableStateOf(settings.trainGoal) }
    var experience by rememberSaveable { mutableStateOf(settings.experience) }
    var days by rememberSaveable { mutableStateOf(settings.trainDays.ifEmpty { setOf(DayOfWeek.MONDAY, DayOfWeek.WEDNESDAY, DayOfWeek.FRIDAY) }.map { it.name }.toSet()) }
    val dayset = days.map { DayOfWeek.valueOf(it) }.toSet()
    var weight by rememberSaveable { mutableStateOf("") }
    var stepGoal by rememberSaveable { mutableStateOf(settings.stepGoal) }
    var barKg by rememberSaveable { mutableStateOf(settings.barKg) }
    var barLb by rememberSaveable { mutableStateOf(settings.barLb) }
    var rest by rememberSaveable { mutableStateOf(settings.defaultRestS) }
    var created by remember { mutableStateOf<StarterRepository.Created?>(null) }
    var busy by remember { mutableStateOf(false) }
    var stepsState by remember { mutableStateOf<StepsState?>(null) }
    var path by rememberSaveable { mutableStateOf(Path.Starter) }
    /** Index of the last step the person confirmed with Continue; Skip keeps only confirmed answers. */
    var passed by rememberSaveable { mutableStateOf(-1) }
    val askSteps = rememberLauncherForActivityResult(PermissionController.createRequestPermissionResultContract()) { granted ->
        stepsState = if (HealthConnectSteps.READ_STEPS in granted) StepsState.Ready else StepsState.NeedsPermission
    }
    LaunchedEffect(step) { if (step == Step.Kit && stepsState == null) stepsState = runCatching { container.steps.state() }.getOrNull() }
    val weightValue = NumberText.parseDecimal(weight)
    val weightOk = weight.isBlank() || weightValue != null

    /** Saves "setup done" first, then leaves, so leaving cannot cancel the save. */
    fun finish(exit: SetupExit) = scope.launch {
        if (!starterOnly) container.settings.update { s -> s.copy(setupDone = true, userName = name.trim().take(40)) }
        kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.Main.immediate) { onExit(exit) }
    }
    /**
     * Saves the answers: name and units always (first run), the training step's once it was confirmed,
     * the body-and-kit step's once it was confirmed. A from-Routines run touches only the training answers.
     */
    suspend fun saveAnswers(training: Boolean, kit: Boolean) {
        if (!starterOnly && kit && weightValue != null) {
            container.body.addMeasurement(MeasurementKind.BODY_WEIGHT, null, BodyRepository.Value.Mass(weightValue, unit), LocalDate.now(), null)
        }
        container.settings.update { s ->
            var n = if (starterOnly) s else s.copy(
                setupDone = true, userName = name.trim().take(40), massUnit = unit, lengthUnit = length,
                distanceUnit = if (unit == MassUnit.LB) DistanceUnit.MI else DistanceUnit.KM,
            )
            if (training) n = n.copy(trainDays = dayset, trainGoal = goal ?: s.trainGoal, experience = experience ?: s.experience, startHidden = false, setupDone = true)
            if (kit && !starterOnly) n = n.copy(stepGoal = stepGoal, barKg = barKg, barLb = barLb, defaultRestS = rest)
            n
        }
    }
    fun skip() = scope.launch {
        if (!starterOnly) saveAnswers(training = passed >= steps.indexOf(Step.Training), kit = false)
        kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.Main.immediate) { onExit(SetupExit.Today) }
    }
    fun next() { passed = maxOf(passed, index); if (index < steps.lastIndex) index++ }
    fun build() {
        busy = true
        scope.launch {
            passed = maxOf(passed, index)
            val p = place
            created = if (path == Path.Starter && p != null) container.starters.create(p, dayset.size, goal ?: TrainGoal.MUSCLE, experience ?: Experience.SOME) else null
            saveAnswers(training = true, kit = true)
            busy = false
            if (path == Path.Import) kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.Main.immediate) { onExit(SetupExit.ImportPlan) }
            else index = steps.indexOf(Step.Ready)
        }
    }
    BackHandler(enabled = step != Step.Ready) { if (index > 0) index-- else if (starterOnly) onExit(SetupExit.Today) else skip() }
    BackHandler(enabled = step == Step.Ready) { onExit(SetupExit.Today) }

    Column(Modifier.fillMaxSize().background(c.bg).statusBarsPadding().navigationBarsPadding()) {
        Row(Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.size(48.dp)) {
                if (index > 0 && step != Step.Ready) StackIconButton(StackIcons.Back, "Back", { index-- })
                else if (starterOnly && step != Step.Ready) StackIconButton(StackIcons.Close, "Close", { onExit(SetupExit.Today) })
            }
            Bars(index, steps.size, Modifier.weight(1f))
            Box(Modifier.width(72.dp), contentAlignment = Alignment.CenterEnd) {
                if (!starterOnly && step != Step.Ready) StackButton("Skip", { skip() }, kind = ButtonKind.Quiet)
            }
        }
        Column(
            Modifier.weight(1f).fillMaxWidth().verticalScroll(rememberScrollState()).padding(horizontal = 20.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            when (step) {
                Step.You -> {
                    Hero(Mascot.CoachWavingHello, "Hi, I'm Coach", "Four short steps and your first workout is ready. Skip anything you like.", settings.showMascots)
                    SectionLabel("What should I call you?")
                    StackField(name, { name = it.take(40) }, Modifier.fillMaxWidth(), hint = "Your name (optional)", label = "What should I call you?")
                    SectionLabel("Weights in")
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        SelectChip("Kilograms (kg)", unit == MassUnit.KG, { unit = MassUnit.KG }, Modifier.weight(1f))
                        SelectChip("Pounds (lb)", unit == MassUnit.LB, { unit = MassUnit.LB }, Modifier.weight(1f))
                    }
                    SectionLabel("Body sizes in")
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        SelectChip("Centimetres (cm)", length == LengthUnit.CM, { length = LengthUnit.CM }, Modifier.weight(1f))
                        SelectChip("Inches (in)", length == LengthUnit.IN, { length = LengthUnit.IN }, Modifier.weight(1f))
                    }
                    StackButton("Continue", { next() }, Modifier.fillMaxWidth().padding(top = 4.dp), kind = ButtonKind.Primary, large = true, icon = StackIcons.ArrowRight)
                    Text("Everything stays on this phone. No account, no ads.", style = StackUpTheme.type.small, color = c.ink2, textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth())
                }
                Step.Training -> {
                    Hero(Mascot.CoachThinking, "How do you train?", "This picks your starter routines. You can change everything later.", settings.showMascots, small = true)
                    SectionLabel("Where")
                    TrainPlace.entries.forEach { p -> ChoiceRow(p.title, p.note, p == place) { place = p } }
                    if (place == TrainPlace.GYM || place == TrainPlace.DUMBBELLS) {
                        SectionLabel("Main goal")
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            TrainGoal.entries.forEach { g -> SelectChip(g.title, g == goal, { goal = if (goal == g) null else g }) }
                        }
                        Text((goal ?: TrainGoal.MUSCLE).note + if (goal == null) " (used if you don't choose)" else "", style = StackUpTheme.type.small, color = c.ink2)
                    }
                    SectionLabel("Experience")
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Experience.entries.forEach { e -> SelectChip(e.title, e == experience, { experience = if (experience == e) null else e }) }
                    }
                    Text((experience ?: Experience.SOME).note + if (experience == null) " (used if you don't choose)" else "", style = StackUpTheme.type.small, color = c.ink2)
                    SectionLabel("Training days")
                    WeekdayChips(dayset, { days = it.map { d -> d.name }.toSet() })
                    Text(
                        daysText(dayset) + ". People who decide when they'll train follow through more often; a missed day simply waits.",
                        style = StackUpTheme.type.small, color = c.ink2,
                    )
                    StackButton(
                        if (starterOnly) "Make my routines" else "Continue", { path = Path.Starter; if (starterOnly) build() else next() },
                        Modifier.fillMaxWidth(), kind = ButtonKind.Primary, large = true, enabled = place != null && dayset.isNotEmpty() && !busy, icon = StackIcons.ArrowRight,
                    )
                    if (place == null) Text("Choose where you train to continue.", style = StackUpTheme.type.small, color = c.ink2, textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth())
                    StackButton(
                        "I already have a plan (trainer or AI)",
                        { if (starterOnly) finish(SetupExit.ImportPlan) else { path = Path.Import; next() } },
                        Modifier.fillMaxWidth(), kind = ButtonKind.Quiet,
                    )
                    if (!starterOnly) StackButton("I'll build my own routines", { path = Path.Own; next() }, Modifier.fillMaxWidth(), kind = ButtonKind.Quiet)
                }
                Step.Kit -> {
                    Hero(Mascot.BuddyAddingPlate, "Body and kit", "All optional. It fills your Body page, steps and the plate calculator.", settings.showMascots, small = true)
                    SectionLabel("Body weight today (${unit.symbol})")
                    StackField(
                        weight, { weight = it.take(6) }, Modifier.fillMaxWidth(), hint = "e.g. 72.5", label = "Body weight today (${unit.symbol})",
                        keyboard = KeyboardType.Decimal, error = !weightOk,
                    )
                    SectionLabel("Daily step goal")
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        listOf(0, 6000, 8000, 10000).forEach { g -> SelectChip(if (g == 0) "None" else "%,d".format(g), stepGoal == g, { stepGoal = g }) }
                    }
                    StepsRow(stepsState) { askSteps.launch(HealthConnectSteps.PERMISSIONS) }
                    if (place == TrainPlace.GYM || place == null) {
                        SectionLabel("Your barbell")
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            val kg = unit == MassUnit.KG
                            val bars = if (kg) listOf(20_000L, 15_000L, 10_000L, 0L) else listOf(45_000L, 35_000L, 25_000L, 0L)
                            bars.forEach { b ->
                                val on = (if (kg) barKg else barLb) == b
                                SelectChip(if (b == 0L) "No bar" else "${b / 1000} ${unit.symbol}", on, { if (kg) barKg = b else barLb = b })
                            }
                        }
                    }
                    SectionLabel("Rest between sets")
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        listOf(60, 90, 120, 180).forEach { r -> SelectChip("%d:%02d".format(r / 60, r % 60), rest == r, { rest = r }) }
                    }
                    StackButton(
                        when (path) { Path.Starter -> "Make my plan"; Path.Import -> "Continue to import"; Path.Own -> "Continue" },
                        { build() }, Modifier.fillMaxWidth().padding(top = 4.dp),
                        kind = ButtonKind.Primary, large = true, enabled = weightOk && !busy, icon = StackIcons.ArrowRight,
                    )
                    if (!weightOk) Text("Body weight: type a number like 72.5, or leave it empty.", style = StackUpTheme.type.small, color = c.less)
                    if (busy && path == Path.Starter) Text("Making your routines…", style = StackUpTheme.type.body, color = c.ink2, modifier = Modifier.fillMaxWidth(), textAlign = TextAlign.Center)
                }
                Step.Ready -> {
                    val made = created
                    val who = name.trim().ifEmpty { settings.userName }
                    Hero(
                        Mascot.CoachCelebratingArmsUp,
                        if (made == null) "You're set" else if (who.isEmpty()) "Your plan is ready" else "Your plan is ready, $who",
                        if (made == null) "Next, build your first routine. Or start an empty workout from Train and add exercises as you go." else "",
                        settings.showMascots,
                    )
                    if (made != null) {
                        StackCard(Modifier.fillMaxWidth()) {
                            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                Text(made.planName, style = StackUpTheme.type.label, color = c.ink2)
                                made.routines.forEachIndexed { i, (_, n) ->
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        Box(Modifier.size(28.dp).background(if (i == 0) c.selected else c.surface3, CircleShape), contentAlignment = Alignment.Center) {
                                            Text("${i + 1}", style = StackUpTheme.type.bodyStrong, color = if (i == 0) c.onSelected else c.ink)
                                        }
                                        Text(n, style = StackUpTheme.type.bodyStrong, color = c.ink, modifier = Modifier.padding(start = 10.dp))
                                    }
                                }
                                Text(
                                    "They run in this order on your training days (${daysText(dayset).substringBefore(":")}). Weights are yours to choose: start light, StackUp shows them next time.",
                                    style = StackUpTheme.type.small, color = c.ink2,
                                )
                            }
                        }
                        StackButton("Start ${made.routines.first().second} now", { onExit(SetupExit.StartRoutine(made.routines.first().first)) }, Modifier.fillMaxWidth(), kind = ButtonKind.Primary, large = true, icon = StackIcons.Play)
                        StackButton(if (starterOnly) "Done" else "Later, show me around", { onExit(SetupExit.Today) }, Modifier.fillMaxWidth(), kind = ButtonKind.Default)
                        if (!starterOnly) StackButton("See everything StackUp can do", { onExit(SetupExit.Features) }, Modifier.fillMaxWidth(), kind = ButtonKind.Quiet)
                    } else {
                        StackButton("Build my first routine", { onExit(SetupExit.NewRoutine) }, Modifier.fillMaxWidth(), kind = ButtonKind.Primary, large = true, icon = StackIcons.Plus)
                        StackButton("Go to Train", { onExit(SetupExit.Today) }, Modifier.fillMaxWidth(), kind = ButtonKind.Default)
                    }
                }
            }
        }
    }
}

private fun defaultMassUnit(): MassUnit = if (Locale.getDefault().country in setOf("US", "LR", "MM")) MassUnit.LB else MassUnit.KG

/** Steps from Health Connect (where Samsung Health shares them): one button, or why it isn't offered. */
@Composable
private fun StepsRow(state: StepsState?, onAllow: () -> Unit) {
    val c = StackUpTheme.colors
    SectionLabel("Steps from Samsung Health")
    when (state) {
        StepsState.Ready -> Text("Connected. Steps show on your Body page.", style = StackUpTheme.type.body, color = c.up)
        StepsState.NeedsPermission -> StackButton("Allow reading steps", onAllow, Modifier.fillMaxWidth(), kind = ButtonKind.Default, icon = StackIcons.Steps)
        null -> Text("Checking Health Connect…", style = StackUpTheme.type.small, color = c.ink2)
        else -> Text("Health Connect isn't ready on this phone. You can set it up later from Body, Steps.", style = StackUpTheme.type.small, color = c.ink2)
    }
}

@Composable
private fun Hero(mascot: Mascot, title: String, body: String, showMascot: Boolean, small: Boolean = false) {
    val c = StackUpTheme.colors
    Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(8.dp)) {
        if (showMascot) MascotImage(mascot, if (small) 112.dp else 180.dp, decorative = true)
        Text(title, style = StackUpTheme.type.screenTitle, color = c.ink, textAlign = TextAlign.Center, modifier = Modifier.semantics { heading() })
        if (body.isNotEmpty()) Text(body, style = StackUpTheme.type.body, color = c.ink2, textAlign = TextAlign.Center)
    }
}

/** A full-width single choice: white fill when chosen (a choice you made), plain surface otherwise. */
@Composable
private fun ChoiceRow(title: String, note: String, selected: Boolean, onClick: () -> Unit) {
    val c = StackUpTheme.colors
    Row(
        Modifier.fillMaxWidth().heightIn(min = 60.dp).clip(io.github.harshaggarwal18.stackup.ui.theme.Dimens.cardShape)
            .background(if (selected) c.selected else c.surface)
            .clickable(role = Role.RadioButton, onClickLabel = "Choose $title", onClick = onClick)
            .semantics { this.selected = selected }
            .padding(horizontal = 16.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f)) {
            Text(title, style = StackUpTheme.type.bodyStrong, color = if (selected) c.onSelected else c.ink)
            Text(note, style = StackUpTheme.type.small, color = if (selected) c.onSelected.copy(alpha = 0.7f) else c.ink2)
        }
        if (selected) Icon(StackIcons.Check, null, tint = c.onSelected)
    }
}

@Composable
private fun Bars(index: Int, count: Int, modifier: Modifier) {
    val c = StackUpTheme.colors
    Row(modifier.padding(horizontal = 8.dp).semantics { contentDescription = "Step ${index + 1} of $count" }, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        repeat(count) { i ->
            Canvas(Modifier.weight(1f).size(height = 4.dp, width = 10.dp)) {
                drawRoundRect(if (i <= index) c.action else c.surface3, cornerRadius = androidx.compose.ui.geometry.CornerRadius(size.height / 2))
            }
        }
    }
}
