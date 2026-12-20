package io.github.harshaggarwal18.stackup.ui.workout

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.github.harshaggarwal18.stackup.data.db.entity.SessionExerciseEntity
import io.github.harshaggarwal18.stackup.data.prefs.Settings
import io.github.harshaggarwal18.stackup.domain.analytics.Analytics
import io.github.harshaggarwal18.stackup.domain.workout.SetMath
import io.github.harshaggarwal18.stackup.ui.common.ConfirmDialog
import io.github.harshaggarwal18.stackup.ui.common.Fmt
import io.github.harshaggarwal18.stackup.ui.common.SectionLabel
import io.github.harshaggarwal18.stackup.ui.common.StatBlock
import io.github.harshaggarwal18.stackup.ui.common.TextDialog
import io.github.harshaggarwal18.stackup.ui.common.appContainer
import io.github.harshaggarwal18.stackup.ui.components.ButtonKind
import io.github.harshaggarwal18.stackup.ui.components.Mascot
import io.github.harshaggarwal18.stackup.ui.components.MascotImage
import io.github.harshaggarwal18.stackup.ui.components.Muted
import io.github.harshaggarwal18.stackup.ui.components.PrTag
import io.github.harshaggarwal18.stackup.ui.components.StackButton
import io.github.harshaggarwal18.stackup.ui.components.StackCard
import io.github.harshaggarwal18.stackup.ui.components.Tag
import io.github.harshaggarwal18.stackup.ui.components.TagTone
import io.github.harshaggarwal18.stackup.ui.theme.StackUpTheme
import kotlinx.coroutines.launch
import kotlin.math.abs

/** One lift on the finish screen: today's best working set and how it compares with last time (null = first time). */
private data class LiftResult(val se: SessionExerciseEntity, val best: String, val cmp: Analytics.Comparison?)

/**
 * Shown once after finishing: what went up, records, totals. Making today's numbers the routine's goals is a
 * deliberate choice here, never automatic.
 */
@Composable
fun SummaryScreen(id: String, settings: Settings, onDone: () -> Unit) {
    val container = appContainer()
    val snap by remember(id) { container.workouts.observe(id) }.collectAsStateWithLifecycle(null)
    var routineName by remember { mutableStateOf<String?>(null) }
    var routineUpdated by remember { mutableStateOf(false) }
    var savedRoutine by remember { mutableStateOf(false) }
    var askUpdate by remember { mutableStateOf(false) }
    var askSave by remember { mutableStateOf(false) }
    var lifts by remember { mutableStateOf<List<LiftResult>?>(null) }
    val scope = rememberCoroutineScope()
    val c = StackUpTheme.colors
    val s = snap?.session
    val unit = settings.massUnit
    LaunchedEffect(s?.routineId) { routineName = s?.routineId?.let { container.database.routineDao().byId(it)?.name } }
    var prs by remember { mutableStateOf<List<io.github.harshaggarwal18.stackup.data.repo.ExercisePr>>(emptyList()) }
    LaunchedEffect(id) { prs = container.stats.prsIn(id); container.plans.advanceAfter(id); container.driveBackupAfterWorkout() }
    LaunchedEffect(snap != null) {
        val sn = snap ?: return@LaunchedEffect
        lifts = sn.exercises.mapNotNull { se ->
            val today = sn.sets[se.id].orEmpty().filter(Analytics::isWorking)
            if (today.isEmpty()) return@mapNotNull null
            val last = se.exerciseId?.let { container.workouts.lastTime(it, id) }.orEmpty()
            val dist = Fmt.distanceUnitFor(se.trackingSnapshot, settings.distanceUnit)
            val best = today.maxWith(compareBy({ it.loadMg ?: 0L }, { it.reps ?: 0 }, { it.durationMs ?: 0L }, { it.distanceMm ?: 0L }))
            LiftResult(se, Fmt.setSummary(best, se.trackingSnapshot, unit, dist), Analytics.compare(se, today, last))
        }
    }
    BackHandler(onBack = onDone)
    Column(Modifier.fillMaxSize().background(c.bg).statusBarsPadding()) {
        Column(Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            val compared = lifts.orEmpty().filter { it.cmp != null }
            val up = compared.count { it.cmp!!.direction > 0 }
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text("Workout saved", style = StackUpTheme.type.label, color = c.ink2)
                    Text(
                        when {
                            compared.isEmpty() -> "First time logged. Next time you'll see what went up."
                            up == 0 -> "Steady day. Nothing went up, and that's normal."
                            else -> "More than last time on $up of ${compared.size} lift${if (compared.size == 1) "" else "s"}"
                        },
                        style = StackUpTheme.type.h2, color = c.ink,
                    )
                    if (s != null) Muted(s.name + ", " + Fmt.day(s.localDate))
                }
                MascotImage(if (up > 0 || prs.isNotEmpty()) Mascot.CoachCelebratingArmsUp else Mascot.CoachReadyThumbsUp, 120.dp)
            }
            val sets = snap?.sets.orEmpty()
            val ex = snap?.exercises.orEmpty()
            val volume = ex.sumOf { se -> sets[se.id].orEmpty().sumOf { SetMath.volumeMgReps(se, it) } }
            StackCard(Modifier.fillMaxWidth()) {
                Row(Modifier.padding(14.dp)) {
                    StatBlock(s?.endedAt?.let { Fmt.minutes(it - s.startedAt) } ?: "–", "Time", Modifier.weight(1f))
                    StatBlock("${sets.values.sumOf { l -> l.count { it.completed } }}", "Sets", Modifier.weight(1f))
                    StatBlock(if (volume > 0) Fmt.volume(volume, unit) else "–", "Volume", Modifier.weight(1.4f))
                }
            }
            val shown = lifts.orEmpty()
            if (shown.isNotEmpty()) {
                SectionLabel("Each lift against last time")
                StackCard(Modifier.fillMaxWidth()) {
                    Column(Modifier.padding(horizontal = 14.dp, vertical = 6.dp)) {
                        shown.forEach { l ->
                            Row(Modifier.fillMaxWidth().heightIn(min = 52.dp), verticalAlignment = Alignment.CenterVertically) {
                                Column(Modifier.weight(1f).padding(end = 8.dp)) {
                                    Text(l.se.nameSnapshot, style = StackUpTheme.type.bodyStrong, color = c.ink, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                    Text("Best " + l.best, style = StackUpTheme.type.small, color = c.ink2, maxLines = 1)
                                }
                                val cmp = l.cmp
                                when {
                                    cmp == null -> Tag("First time", tone = TagTone.Info)
                                    cmp.direction == 0 -> Tag("Same", tone = TagTone.Neutral)
                                    else -> Tag(changeLabel(cmp, l.se, settings), tone = if (cmp.direction > 0) TagTone.Up else TagTone.Down)
                                }
                            }
                        }
                    }
                }
            }
            if (prs.isNotEmpty()) {
                SectionLabel("New records")
                StackCard(Modifier.fillMaxWidth()) {
                    Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        prs.groupBy { it.name }.forEach { (name, list) ->
                            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(top = 4.dp)) {
                                Text(name, style = StackUpTheme.type.bodyStrong, color = c.ink, modifier = Modifier.weight(1f))
                                PrTag()
                            }
                            list.forEach { pr ->
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Text(pr.event.kind.title, style = StackUpTheme.type.body, color = c.ink2, modifier = Modifier.weight(1f))
                                    Text(io.github.harshaggarwal18.stackup.ui.progress.RecordFormat.value(pr.event.kind, pr.event.value, settings), style = StackUpTheme.type.numberS, color = c.ink)
                                }
                            }
                        }
                    }
                }
            }
            if (volume > 0) Muted("Volume = weight × reps of working sets. Warm-ups and assisted sets are not counted.")
            if (routineName != null && !routineUpdated) {
                StackButton("Make today's numbers the goals", { askUpdate = true }, Modifier.fillMaxWidth(), kind = ButtonKind.Default)
                Muted("For “$routineName” next time. Only if you want it: nothing changes unless you tap this.")
            }
            if (routineUpdated) Muted("“$routineName” now uses today's exercises, sets and weights as its goals.")
            if (routineName == null && s != null && !savedRoutine) StackButton("Save as a routine", { askSave = true }, Modifier.fillMaxWidth(), kind = ButtonKind.Default)
            if (savedRoutine) Muted("Saved to Routines.")
        }
        StackButton("Done", onDone, Modifier.fillMaxWidth().navigationBarsPadding().padding(16.dp), kind = ButtonKind.Primary, large = true)
    }
    if (askUpdate) ConfirmDialog(
        "Make today's numbers the goals?", "“$routineName” will use today's exercises, sets and weights as its goals. Past workouts don't change.", "Update goals",
        { askUpdate = false; scope.launch { routineUpdated = container.workouts.updateRoutineFromSession(id) } }, { askUpdate = false },
    )
    if (askSave) TextDialog("Routine name", s?.name ?: "", { n -> askSave = false; scope.launch { container.workouts.saveAsRoutine(id, n); savedRoutine = true } }, { askSave = false })
}

/** The change that decided the lift's direction, e.g. "+2.5 kg" or "−1 rep". */
private fun changeLabel(cmp: Analytics.Comparison, se: SessionExerciseEntity, settings: Settings): String {
    val u = settings.massUnit
    fun sign(v: Long) = if (v > 0) "+" else "−"
    cmp.topLoadMg?.takeIf { it != 0L }?.let { return sign(it) + Fmt.mass(abs(it), u) + " " + u.symbol }
    cmp.repsDiff?.takeIf { it != 0 }?.let { return sign(it.toLong()) + abs(it) + if (abs(it) == 1) " rep" else " reps" }
    cmp.durationDiffMs?.takeIf { it != 0L }?.let { return sign(it) + Fmt.duration(abs(it)) }
    cmp.distanceDiffMm?.takeIf { it != 0L }?.let { return sign(it) + Fmt.distanceWithUnit(abs(it), Fmt.distanceUnitFor(se.trackingSnapshot, settings.distanceUnit)) }
    return "Same"
}
