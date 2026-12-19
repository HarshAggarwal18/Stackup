package io.github.harshaggarwal18.stackup.ui.history

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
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
import io.github.harshaggarwal18.stackup.data.db.entity.SetType
import io.github.harshaggarwal18.stackup.data.prefs.Settings
import io.github.harshaggarwal18.stackup.domain.workout.SetMath
import io.github.harshaggarwal18.stackup.ui.common.ConfirmDialog
import io.github.harshaggarwal18.stackup.ui.common.Fmt
import io.github.harshaggarwal18.stackup.ui.common.StatBlock
import io.github.harshaggarwal18.stackup.ui.common.TextDialog
import io.github.harshaggarwal18.stackup.ui.common.TopBar
import io.github.harshaggarwal18.stackup.ui.common.appContainer
import io.github.harshaggarwal18.stackup.ui.components.ButtonKind
import io.github.harshaggarwal18.stackup.ui.components.Muted
import io.github.harshaggarwal18.stackup.ui.components.StackButton
import io.github.harshaggarwal18.stackup.ui.components.StackCard
import io.github.harshaggarwal18.stackup.ui.components.StackIconButton
import io.github.harshaggarwal18.stackup.ui.components.StackIcons
import io.github.harshaggarwal18.stackup.ui.start.StartKind
import io.github.harshaggarwal18.stackup.ui.start.rememberStarter
import io.github.harshaggarwal18.stackup.ui.theme.StackUpTheme
import kotlinx.coroutines.launch

/** Read-only view of a finished workout, with edit, repeat, save-as-routine and delete. */
@Composable
fun SessionScreen(id: String, settings: Settings, onBack: () -> Unit, onEdit: () -> Unit, onOpenWorkout: (String) -> Unit, onRoutineSaved: () -> Unit) {
    val container = appContainer()
    val snap by remember(id) { container.workouts.observe(id) }.collectAsStateWithLifecycle(null)
    val scope = rememberCoroutineScope()
    val starter = rememberStarter(onOpenWorkout)
    var delete by remember { mutableStateOf(false) }
    var saveAs by remember { mutableStateOf(false) }
    val c = StackUpTheme.colors
    val s = snap?.session
    Column(Modifier.fillMaxSize().background(c.bg)) {
        TopBar(s?.name ?: "Workout", onBack) {
            StackIconButton(StackIcons.Pencil, "Edit workout", onEdit)
            StackIconButton(StackIcons.Trash, "Delete workout", { delete = true }, tint = c.coralD)
        }
        if (snap == null || s == null) return@Column
        val sets = snap!!.sets
        val volume = snap!!.exercises.sumOf { se -> sets[se.id].orEmpty().sumOf { SetMath.volumeMgReps(se, it) } }
        Column(Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(horizontal = 16.dp)) {
            Muted(Fmt.day(s.localDate) + " · " + Fmt.clock(s.startedAt, s.zoneId) + (s.endedAt?.let { " – " + Fmt.clock(it, s.zoneId) } ?: ""))
            StackCard(Modifier.fillMaxWidth().padding(vertical = 12.dp)) {
                Row(Modifier.padding(14.dp), horizontalArrangement = Arrangement.SpaceEvenly) {
                    StatBlock(s.endedAt?.let { Fmt.minutes(it - s.startedAt) } ?: "—", "Time", Modifier.weight(1f))
                    StatBlock("${sets.values.sumOf { l -> l.count { it.completed } }}", "Sets", Modifier.weight(1f))
                    StatBlock(if (volume > 0) Fmt.volume(volume, settings.massUnit) else "—", "Volume", Modifier.weight(1.4f))
                }
            }
            s.note?.let { Text(it, Modifier.padding(bottom = 10.dp), style = StackUpTheme.type.body, color = c.ink) }
            snap!!.exercises.forEach { se ->
                val list = sets[se.id].orEmpty()
                StackCard(Modifier.fillMaxWidth().padding(bottom = 10.dp)) {
                    Column(Modifier.padding(14.dp)) {
                        Text(se.nameSnapshot, style = StackUpTheme.type.h3, color = c.ink, maxLines = 2, overflow = TextOverflow.Ellipsis)
                        se.note?.let { Muted(it) }
                        var n = 0
                        list.forEach { set ->
                            if (set.setType != SetType.WARMUP) n++
                            Row(Modifier.padding(top = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                                Text(Fmt.setBadge(set.setType, n), Modifier.padding(end = 12.dp), style = StackUpTheme.type.bodyStrong, color = c.ink2)
                                Text(Fmt.setSummary(set, se.trackingSnapshot, settings.massUnit, Fmt.distanceUnitFor(se.trackingSnapshot, settings.distanceUnit)), style = StackUpTheme.type.body, color = if (set.completed) c.ink else c.ink2)
                                if (!set.completed) Muted("  not done")
                            }
                        }
                    }
                }
            }
        }
        Row(Modifier.fillMaxWidth().navigationBarsPadding().padding(16.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            StackButton("Save as routine", { saveAs = true }, Modifier.weight(1f))
            StackButton("Repeat", { starter.start(StartKind.Repeat(id)) }, Modifier.weight(1f), kind = ButtonKind.Primary, icon = StackIcons.Play)
        }
    }
    if (delete) ConfirmDialog("Delete this workout?", "It is removed from history, records and charts. This can't be undone.", "Delete", {
        delete = false; scope.launch { container.workouts.delete(id); onBack() }
    }, { delete = false }, destructive = true)
    if (saveAs) TextDialog("Routine name", s?.name ?: "", { name -> saveAs = false; scope.launch { container.workouts.saveAsRoutine(id, name); onRoutineSaved() } }, { saveAs = false }, note = "Uses this workout's exercises, with what you did as goals.")
}
