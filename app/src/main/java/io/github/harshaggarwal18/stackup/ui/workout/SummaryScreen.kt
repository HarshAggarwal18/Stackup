package io.github.harshaggarwal18.stackup.ui.workout

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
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
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.github.harshaggarwal18.stackup.data.prefs.Settings
import io.github.harshaggarwal18.stackup.domain.workout.SetMath
import io.github.harshaggarwal18.stackup.ui.common.ConfirmDialog
import io.github.harshaggarwal18.stackup.ui.common.Fmt
import io.github.harshaggarwal18.stackup.ui.common.StatBlock
import io.github.harshaggarwal18.stackup.ui.common.TextDialog
import io.github.harshaggarwal18.stackup.ui.common.appContainer
import io.github.harshaggarwal18.stackup.ui.components.ButtonKind
import io.github.harshaggarwal18.stackup.ui.components.Mascot
import io.github.harshaggarwal18.stackup.ui.components.MascotImage
import io.github.harshaggarwal18.stackup.ui.components.Muted
import io.github.harshaggarwal18.stackup.ui.components.StackButton
import io.github.harshaggarwal18.stackup.ui.components.StackCard
import io.github.harshaggarwal18.stackup.ui.theme.StackUpTheme
import kotlinx.coroutines.launch

/** Shown once after finishing. Updating the routine is a deliberate choice here, never automatic. */
@Composable
fun SummaryScreen(id: String, settings: Settings, onDone: () -> Unit) {
    val container = appContainer()
    val snap by remember(id) { container.workouts.observe(id) }.collectAsStateWithLifecycle(null)
    var routineName by remember { mutableStateOf<String?>(null) }
    var routineUpdated by remember { mutableStateOf(false) }
    var savedRoutine by remember { mutableStateOf(false) }
    var askUpdate by remember { mutableStateOf(false) }
    var askSave by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()
    val c = StackUpTheme.colors
    val s = snap?.session
    LaunchedEffect(s?.routineId) { routineName = s?.routineId?.let { container.database.routineDao().byId(it)?.name } }
    var prs by remember { mutableStateOf<List<io.github.harshaggarwal18.stackup.data.repo.ExercisePr>>(emptyList()) }
    LaunchedEffect(id) { prs = container.stats.prsIn(id); container.plans.advanceAfter(id); container.driveBackupAfterWorkout() }
    BackHandler(onBack = onDone)
    Column(Modifier.fillMaxSize().background(c.bg).statusBarsPadding()) {
        Column(Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(16.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            MascotImage(Mascot.CoachCelebratingArmsUp, 190.dp)
            Text("Plate stacked!", style = StackUpTheme.type.screenTitle, color = c.ink, textAlign = TextAlign.Center)
            if (s != null) Muted(s.name + " · " + Fmt.day(s.localDate))
            val sets = snap?.sets.orEmpty()
            val ex = snap?.exercises.orEmpty()
            val volume = ex.sumOf { se -> sets[se.id].orEmpty().sumOf { SetMath.volumeMgReps(se, it) } }
            StackCard(Modifier.fillMaxWidth().padding(vertical = 16.dp)) {
                Row(Modifier.padding(14.dp), horizontalArrangement = Arrangement.SpaceEvenly) {
                    StatBlock(s?.endedAt?.let { Fmt.minutes(it - s.startedAt) } ?: "—", "Time", Modifier.weight(1f))
                    StatBlock("${sets.values.sumOf { l -> l.count { it.completed } }}", "Sets", Modifier.weight(1f))
                    StatBlock(if (volume > 0) Fmt.volume(volume, settings.massUnit) else "—", "Volume", Modifier.weight(1.4f))
                }
            }
            if (volume > 0) Muted("Volume = weight × reps of working sets. Warm-ups and assisted sets are not counted.", Modifier.padding(bottom = 12.dp))
            if (prs.isNotEmpty()) {
                StackCard(Modifier.fillMaxWidth().padding(bottom = 12.dp), color = c.goldL) {
                    Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text("New records", style = StackUpTheme.type.h3, color = c.onBright, modifier = Modifier.weight(1f))
                            io.github.harshaggarwal18.stackup.ui.components.PrTag()
                        }
                        prs.forEach { pr ->
                            Row {
                                Text(pr.name + " · " + pr.event.kind.title, style = StackUpTheme.type.body, color = c.onBright, modifier = Modifier.weight(1f))
                                Text(io.github.harshaggarwal18.stackup.ui.progress.RecordFormat.value(pr.event.kind, pr.event.value, settings), style = StackUpTheme.type.bodyStrong, color = c.onBright)
                            }
                        }
                    }
                }
            }
            if (routineName != null && !routineUpdated) {
                StackButton("Update “$routineName” with today", { askUpdate = true }, Modifier.fillMaxWidth())
                Muted("Only if you changed exercises, sets or weights and want them next time.", Modifier.padding(top = 6.dp, bottom = 10.dp))
            }
            if (routineUpdated) Muted("“$routineName” now matches today's workout.", Modifier.padding(bottom = 10.dp))
            if (routineName == null && s != null && !savedRoutine) StackButton("Save as a routine", { askSave = true }, Modifier.fillMaxWidth())
            if (savedRoutine) Muted("Saved to Routines.", Modifier.padding(top = 6.dp))
        }
        StackButton("Done", onDone, Modifier.fillMaxWidth().navigationBarsPadding().padding(16.dp), kind = ButtonKind.Primary, large = true)
    }
    if (askUpdate) ConfirmDialog(
        "Update routine?", "“$routineName” will use today's exercises, sets and weights as its goals. Past workouts don't change.", "Update",
        { askUpdate = false; scope.launch { routineUpdated = container.workouts.updateRoutineFromSession(id) } }, { askUpdate = false },
    )
    if (askSave) TextDialog("Routine name", s?.name ?: "", { n -> askSave = false; scope.launch { container.workouts.saveAsRoutine(id, n); savedRoutine = true } }, { askSave = false })
}
