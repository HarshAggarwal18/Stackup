package io.github.harshaggarwal18.stackup.ui.setup

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import io.github.harshaggarwal18.stackup.core.DistanceUnit
import io.github.harshaggarwal18.stackup.core.LengthUnit
import io.github.harshaggarwal18.stackup.core.MassUnit
import io.github.harshaggarwal18.stackup.data.prefs.Settings
import io.github.harshaggarwal18.stackup.data.start.StarterRepository
import io.github.harshaggarwal18.stackup.domain.start.TrainPlace
import io.github.harshaggarwal18.stackup.ui.common.StackField
import io.github.harshaggarwal18.stackup.ui.common.appContainer
import io.github.harshaggarwal18.stackup.ui.components.ButtonKind
import io.github.harshaggarwal18.stackup.ui.components.Mascot
import io.github.harshaggarwal18.stackup.ui.components.MascotImage
import io.github.harshaggarwal18.stackup.ui.components.StackButton
import io.github.harshaggarwal18.stackup.ui.components.StackCard
import io.github.harshaggarwal18.stackup.ui.components.StackIconButton
import io.github.harshaggarwal18.stackup.ui.components.StackIcons
import io.github.harshaggarwal18.stackup.ui.theme.StackUpTheme
import kotlinx.coroutines.launch
import java.time.DayOfWeek
import java.util.Locale

/** Where setup hands over when it ends. */
sealed interface SetupExit {
    data object Today : SetupExit
    data class StartRoutine(val routineId: String) : SetupExit
    data object ImportPlan : SetupExit
    data object Features : SetupExit
}

private enum class Step { Welcome, Place, Days, Units, Ready }

/**
 * First run: three one-tap questions, then a ready plan, so the first screen is never empty.
 * [starterOnly] (from Routines) asks only place and days and adds starter routines.
 */
@Composable
fun SetupScreen(settings: Settings, starterOnly: Boolean, onExit: (SetupExit) -> Unit) {
    val container = appContainer()
    val scope = rememberCoroutineScope()
    val c = StackUpTheme.colors
    val steps = if (starterOnly) listOf(Step.Place, Step.Days, Step.Ready) else Step.entries
    var index by rememberSaveable { mutableStateOf(0) }
    val step = steps[index]
    var name by rememberSaveable { mutableStateOf(settings.userName) }
    var place by rememberSaveable { mutableStateOf<TrainPlace?>(null) }
    var days by rememberSaveable { mutableStateOf(settings.trainDays.ifEmpty { setOf(DayOfWeek.MONDAY, DayOfWeek.WEDNESDAY, DayOfWeek.FRIDAY) }.map { it.name }.toSet()) }
    val dayset = days.map { DayOfWeek.valueOf(it) }.toSet()
    var unit by rememberSaveable { mutableStateOf(if (settings.setupDone) settings.massUnit else defaultMassUnit()) }
    var created by remember { mutableStateOf<StarterRepository.Created?>(null) }
    var busy by remember { mutableStateOf(false) }

    /** Saves "setup done" first, then leaves, so leaving cannot cancel the save. */
    fun finish(exit: SetupExit) = scope.launch {
        if (!starterOnly) container.settings.update { s -> s.copy(setupDone = true, userName = name.trim().take(40)) }
        kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.Main.immediate) { onExit(exit) }
    }
    fun skip() = finish(SetupExit.Today)
    fun build() {
        val p = place ?: return
        busy = true
        scope.launch {
            created = container.starters.create(p, dayset.size)
            container.settings.update { s ->
                val units = if (starterOnly) s else s.copy(
                    massUnit = unit,
                    lengthUnit = if (unit == MassUnit.LB) LengthUnit.IN else LengthUnit.CM,
                    distanceUnit = if (unit == MassUnit.LB) DistanceUnit.MI else DistanceUnit.KM,
                )
                units.copy(trainDays = dayset, setupDone = true, userName = if (starterOnly) s.userName else name.trim().take(40), startHidden = false)
            }
            busy = false
            index = steps.indexOf(Step.Ready)
        }
    }
    fun next() { if (index < steps.lastIndex) index++ }
    BackHandler(enabled = step != Step.Ready) { if (index > 0) index-- else if (starterOnly) onExit(SetupExit.Today) else skip() }
    BackHandler(enabled = step == Step.Ready) { onExit(SetupExit.Today) }

    Column(Modifier.fillMaxSize().background(c.bg).statusBarsPadding().navigationBarsPadding()) {
        Row(Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.size(48.dp)) {
                if (index > 0 && step != Step.Ready) StackIconButton(StackIcons.Back, "Back", { index-- })
                else if (starterOnly && step != Step.Ready) StackIconButton(StackIcons.Close, "Close", { onExit(SetupExit.Today) })
            }
            Dots(index, steps.size, Modifier.weight(1f))
            Box(Modifier.width(72.dp), contentAlignment = Alignment.CenterEnd) {
                if (!starterOnly && step != Step.Ready) StackButton("Skip", { skip() }, kind = ButtonKind.Quiet)
            }
        }
        Column(
            Modifier.weight(1f).fillMaxWidth().verticalScroll(rememberScrollState()).padding(horizontal = 20.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            when (step) {
                Step.Welcome -> {
                    Hero(Mascot.CoachWavingHello, "Hi, I'm Coach", "Answer three quick questions and your first workout will be ready. It takes about 30 seconds.", settings.showMascots)
                    StackField(name, { name = it.take(40) }, Modifier.fillMaxWidth(), hint = "Your name (optional)", label = "What should I call you?")
                    Spacer(Modifier.height(4.dp))
                    StackButton("Let's go", { next() }, Modifier.fillMaxWidth(), kind = ButtonKind.Primary, large = true, icon = StackIcons.ArrowRight)
                    Text("Everything stays on this phone. No account, no ads.", style = StackUpTheme.type.small, color = c.ink2, textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth())
                }
                Step.Place -> {
                    Hero(Mascot.CoachThinking, "Where do you train?", "I'll make starter routines that fit. You can change everything later.", settings.showMascots, small = true)
                    TrainPlace.entries.forEach { p ->
                        ChoiceCard(p.title, p.note, placeMascot(p), selected = p == place, showMascot = settings.showMascots) { place = p; next() }
                    }
                    StackButton("I already have a plan (trainer or AI)", { finish(SetupExit.ImportPlan) }, Modifier.fillMaxWidth(), kind = ButtonKind.Quiet)
                    if (!starterOnly) StackButton("I'll build my own routines", { skip() }, Modifier.fillMaxWidth(), kind = ButtonKind.Quiet)
                }
                Step.Days -> {
                    Hero(Mascot.CoachWritingNotebook, "Which days will you train?", "People who decide when they'll train follow through more often. Missed a day? Your plan simply waits for you.", settings.showMascots, small = true)
                    WeekdayChips(dayset, { days = it.map { d -> d.name }.toSet() })
                    Text(daysText(dayset), style = StackUpTheme.type.bodyStrong, color = c.ink, modifier = Modifier.fillMaxWidth(), textAlign = TextAlign.Center)
                    StackButton(
                        if (starterOnly) "Make my routines" else "Continue", { if (starterOnly) build() else next() },
                        Modifier.fillMaxWidth(), kind = ButtonKind.Primary, large = true, enabled = dayset.isNotEmpty() && !busy, icon = StackIcons.ArrowRight,
                    )
                }
                Step.Units -> {
                    Hero(Mascot.BuddyAddingPlate, "Kilograms or pounds?", "Body sizes and distances follow (cm and km, or in and mi). Change any of them in Settings.", settings.showMascots, small = true)
                    ChoiceCard("Kilograms (kg)", "cm for body sizes, km for distance", null, selected = unit == MassUnit.KG, showMascot = false) { unit = MassUnit.KG; build() }
                    ChoiceCard("Pounds (lb)", "inches for body sizes, miles for distance", null, selected = unit == MassUnit.LB, showMascot = false) { unit = MassUnit.LB; build() }
                    if (busy) Text("Making your routines…", style = StackUpTheme.type.body, color = c.ink2, modifier = Modifier.fillMaxWidth(), textAlign = TextAlign.Center)
                }
                Step.Ready -> {
                    val made = created
                    val who = name.trim().ifEmpty { settings.userName }
                    Hero(Mascot.CoachCelebratingArmsUp, if (who.isEmpty()) "Your plan is ready" else "Your plan is ready, $who", "", settings.showMascots)
                    if (made != null) {
                        StackCard(Modifier.fillMaxWidth()) {
                            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                Text(made.planName.uppercase(), style = StackUpTheme.type.label, color = c.ink2)
                                made.routines.forEachIndexed { i, (_, n) ->
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        Box(Modifier.size(28.dp).background(if (i == 0) c.teal else c.soft, androidx.compose.foundation.shape.CircleShape), contentAlignment = Alignment.Center) {
                                            Text("${i + 1}", style = StackUpTheme.type.bodyStrong, color = if (i == 0) c.onBright else c.ink)
                                        }
                                        Text(n, style = StackUpTheme.type.bodyStrong, color = c.ink, modifier = Modifier.padding(start = 10.dp))
                                    }
                                }
                                Text("They run in this order on your training days (${daysText(dayset).substringBefore(" ·")}). Weights are yours to choose: start light, StackUp remembers them for next time.", style = StackUpTheme.type.small, color = c.ink2)
                            }
                        }
                        StackButton("Start ${made.routines.first().second} now", { onExit(SetupExit.StartRoutine(made.routines.first().first)) }, Modifier.fillMaxWidth(), kind = ButtonKind.Primary, large = true, icon = StackIcons.Play)
                        StackButton(if (starterOnly) "Done" else "Later, show me around", { onExit(SetupExit.Today) }, Modifier.fillMaxWidth())
                        if (!starterOnly) StackButton("See everything StackUp can do", { onExit(SetupExit.Features) }, Modifier.fillMaxWidth(), kind = ButtonKind.Quiet)
                    } else {
                        StackButton("Go to Today", { onExit(SetupExit.Today) }, Modifier.fillMaxWidth(), kind = ButtonKind.Primary, large = true)
                    }
                }
            }
        }
    }
}

private fun defaultMassUnit(): MassUnit = if (Locale.getDefault().country in setOf("US", "LR", "MM")) MassUnit.LB else MassUnit.KG

private fun placeMascot(p: TrainPlace) = when (p) {
    TrainPlace.GYM -> Mascot.CoachFlexingStrong
    TrainPlace.DUMBBELLS -> Mascot.BuddyFlexingStrong
    TrainPlace.BODYWEIGHT -> Mascot.CoachProudHandsOnHips
    TrainPlace.YOGA -> Mascot.CoachRelaxedStretch
}

@Composable
private fun Hero(mascot: Mascot, title: String, body: String, showMascot: Boolean, small: Boolean = false) {
    val c = StackUpTheme.colors
    Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(8.dp)) {
        if (showMascot) MascotImage(mascot, if (small) 132.dp else 200.dp, decorative = true)
        Text(title, style = StackUpTheme.type.screenTitle, color = c.ink, textAlign = TextAlign.Center, modifier = Modifier.semantics { heading() })
        if (body.isNotEmpty()) Text(body, style = StackUpTheme.type.body, color = c.ink2, textAlign = TextAlign.Center)
    }
}

@Composable
private fun ChoiceCard(title: String, note: String, mascot: Mascot?, selected: Boolean, showMascot: Boolean, onClick: () -> Unit) {
    val c = StackUpTheme.colors
    StackCard(Modifier.fillMaxWidth(), onClick = onClick, onClickLabel = "Choose $title", color = if (selected) c.tealL else null) {
        Row(Modifier.padding(start = 16.dp, end = 8.dp, top = 10.dp, bottom = 10.dp).height(if (mascot != null && showMascot) 72.dp else 52.dp), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(title, style = StackUpTheme.type.h3, color = c.ink)
                Text(note, style = StackUpTheme.type.small, color = c.ink2)
            }
            if (mascot != null && showMascot) MascotImage(mascot, 72.dp, decorative = true)
            else androidx.compose.material3.Icon(StackIcons.ChevronRight, null, tint = c.ink2)
        }
    }
}

@Composable
private fun Dots(index: Int, count: Int, modifier: Modifier) {
    val c = StackUpTheme.colors
    Row(modifier.semantics { contentDescription = "Step ${index + 1} of $count" }, horizontalArrangement = Arrangement.Center) {
        repeat(count) { i ->
            Canvas(Modifier.padding(horizontal = 4.dp).size(width = if (i == index) 22.dp else 10.dp, height = 10.dp)) {
                drawRoundRect(if (i <= index) c.teal else c.soft, cornerRadius = androidx.compose.ui.geometry.CornerRadius(size.height / 2))
            }
        }
    }
}
