package io.github.harshaggarwal18.stackup.ui.routines

import io.github.harshaggarwal18.stackup.ui.theme.Dimens
import io.github.harshaggarwal18.stackup.ui.components.SwitchRow
import androidx.compose.material3.AlertDialog
import io.github.harshaggarwal18.stackup.ui.components.TagTone
import io.github.harshaggarwal18.stackup.ui.components.Tag
import androidx.compose.foundation.border
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import io.github.harshaggarwal18.stackup.AppContainer
import io.github.harshaggarwal18.stackup.data.repo.RoutineSummary
import io.github.harshaggarwal18.stackup.ui.common.ConfirmDialog
import io.github.harshaggarwal18.stackup.ui.common.SectionLabel
import io.github.harshaggarwal18.stackup.ui.common.appViewModel
import io.github.harshaggarwal18.stackup.ui.components.Bubble
import io.github.harshaggarwal18.stackup.ui.components.ButtonKind
import io.github.harshaggarwal18.stackup.ui.components.EmptyState
import io.github.harshaggarwal18.stackup.ui.components.Mascot
import io.github.harshaggarwal18.stackup.ui.components.Muted
import io.github.harshaggarwal18.stackup.ui.components.ScreenBody
import io.github.harshaggarwal18.stackup.ui.components.SettingsAction
import io.github.harshaggarwal18.stackup.ui.components.StackButton
import io.github.harshaggarwal18.stackup.ui.components.StackCard
import io.github.harshaggarwal18.stackup.ui.components.StackHeader
import io.github.harshaggarwal18.stackup.ui.components.StackIconButton
import io.github.harshaggarwal18.stackup.ui.components.StackIcons
import io.github.harshaggarwal18.stackup.ui.components.tintSoft
import io.github.harshaggarwal18.stackup.ui.components.tintStrong
import io.github.harshaggarwal18.stackup.ui.start.StartKind
import io.github.harshaggarwal18.stackup.ui.start.rememberStarter
import io.github.harshaggarwal18.stackup.ui.theme.StackUpTheme
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class RoutinesViewModel(private val c: AppContainer) : ViewModel() {
    val routines = c.routines.routines.map<List<RoutineSummary>, List<RoutineSummary>?> { it }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)
    fun duplicate(id: String) = viewModelScope.launch { c.routines.duplicate(id) }
    fun delete(id: String) = viewModelScope.launch { c.plans.deleteRoutine(id) }
    fun clearAll() = viewModelScope.launch { c.plans.clearAllRoutines() }
    fun move(id: String, delta: Int) = viewModelScope.launch {
        val ids = routines.value.orEmpty().map { it.routine.id }.toMutableList()
        val i = ids.indexOf(id); val j = (i + delta).coerceIn(0, ids.lastIndex)
        if (i < 0 || i == j) return@launch
        ids.add(j, ids.removeAt(i)); c.routines.reorder(ids)
    }
}

/** Train > Routines: saved routines with a one-tap start, then ways to add more. */
@Composable
fun RoutinesPane(onEdit: (String?) -> Unit, onOpenWorkout: (String) -> Unit, onOpenStarters: () -> Unit, onOpenPlan: () -> Unit, onRepeat: () -> Unit, nextId: String? = null) {
    val vm = appViewModel { RoutinesViewModel(it) }
    val routines by vm.routines.collectAsStateWithLifecycle()
    val starter = rememberStarter(onOpenWorkout)
    val c = StackUpTheme.colors
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 16.dp).padding(top = 14.dp, bottom = 24.dp)) {
        val list = routines
        if (list != null && list.isEmpty()) {
            EmptyState(Mascot.CoachHoldingBlankCard, "No routines yet", "A routine is a saved list of exercises. Start one and StackUp shows last time's numbers beside every set.") {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    StackButton("Get starter routines", onOpenStarters, Modifier.fillMaxWidth(), kind = ButtonKind.Primary, large = true, icon = StackIcons.ArrowRight)
                    StackButton("Build my own", { onEdit(null) }, Modifier.fillMaxWidth(), icon = StackIcons.Plus)
                }
            }
        }
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            list.orEmpty().forEachIndexed { i, r ->
                RoutineCard(r, i, list!!.size, next = r.routine.id == nextId, onStart = { starter.start(StartKind.Routine(r.routine.id)) }, onEdit = { onEdit(r.routine.id) },
                    onDuplicate = { vm.duplicate(r.routine.id) }, onDelete = { vm.delete(r.routine.id) }, onMove = { vm.move(r.routine.id, it) })
            }
        }
        if (!list.isNullOrEmpty()) {
            Row(Modifier.padding(top = 10.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                StackButton("New routine", { onEdit(null) }, Modifier.weight(1f), icon = StackIcons.Plus)
                StackButton("Repeat a workout", onRepeat, Modifier.weight(1f), icon = StackIcons.Copy)
            }
            StackButton("Starter routines", onOpenStarters, Modifier.fillMaxWidth().padding(top = 4.dp), kind = ButtonKind.Quiet)
        }
        StackCard(Modifier.fillMaxWidth().padding(top = 12.dp)) {
            Row(Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                Column(Modifier.weight(1f)) {
                    Text("Have a plan from a trainer or an AI?", style = StackUpTheme.type.bodyStrong, color = c.ink)
                    Muted("Get the template, have it filled in, import it. Each training day becomes a routine.", Modifier.padding(top = 4.dp))
                }
                StackButton("Import", onOpenPlan)
            }
        }
        if (!list.isNullOrEmpty()) {
            var clearing by remember { mutableStateOf(false) }
            StackButton("Clear all routines", { clearing = true }, Modifier.fillMaxWidth().padding(top = 20.dp), kind = ButtonKind.Quiet, icon = StackIcons.Trash)
            if (clearing) ClearAllDialog(list.size, onDismiss = { clearing = false }) { clearing = false; vm.clearAll() }
        }
    }
}

/** Deleting every routine takes three taps: open, turn the switch on, then Delete all. */
@Composable
private fun ClearAllDialog(count: Int, onDismiss: () -> Unit, onConfirm: () -> Unit) {
    val c = StackUpTheme.colors
    var sure by remember { mutableStateOf(false) }
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = c.surface,
        shape = Dimens.cardShape,
        title = { Text("Delete all ${if (count == 1) "1 routine" else "$count routines"}?", style = StackUpTheme.type.h2, color = c.ink) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text("This can't be undone. The plan you follow and any paused plans are cleared too.", style = StackUpTheme.type.body, color = c.ink)
                Text("Your workouts, records, charts and body data stay. To keep a copy of the routines first, use Import a plan → My routines.", style = StackUpTheme.type.small, color = c.ink2)
                StackCard(Modifier.fillMaxWidth(), color = c.surface2) {
                    SwitchRow("Yes, delete all of them", sure, { sure = it })
                }
            }
        },
        confirmButton = { StackButton("Delete all", onConfirm, kind = ButtonKind.Coral, enabled = sure) },
        dismissButton = { StackButton("Cancel", onDismiss, kind = ButtonKind.Quiet) },
    )
}

@Composable
private fun RoutineCard(r: RoutineSummary, index: Int, count: Int, next: Boolean, onStart: () -> Unit, onEdit: () -> Unit, onDuplicate: () -> Unit, onDelete: () -> Unit, onMove: (Int) -> Unit) {
    val c = StackUpTheme.colors
    var menu by remember { mutableStateOf(false) }
    var confirmDelete by remember { mutableStateOf(false) }
    StackCard(
        Modifier.fillMaxWidth().then(if (next) Modifier.border(1.dp, c.outline, io.github.harshaggarwal18.stackup.ui.theme.Dimens.cardShape) else Modifier),
        onClick = onEdit, onClickLabel = "Edit routine",
    ) {
        Row(Modifier.padding(start = 16.dp, end = 12.dp, top = 12.dp, bottom = 12.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            Column(Modifier.weight(1f)) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(r.routine.name, style = StackUpTheme.type.h3.copy(fontSize = androidx.compose.ui.unit.TextUnit(18f, androidx.compose.ui.unit.TextUnitType.Sp)), color = c.ink, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f, fill = false))
                    if (next) Tag("Next", tone = TagTone.Info)
                }
                val names = r.exerciseNames
                Text(
                    if (names.isEmpty()) "No exercises yet" else names.joinToString(", "),
                    style = StackUpTheme.type.small, color = c.ink2, maxLines = 2, overflow = TextOverflow.Ellipsis, modifier = Modifier.padding(top = 2.dp),
                )
            }
            Box {
                StackIconButton(StackIcons.More, "Options for ${r.routine.name}", { menu = true })
                DropdownMenu(menu, { menu = false }, containerColor = c.surface2) {
                    DropdownMenuItem(text = { Text("Edit", style = StackUpTheme.type.body) }, onClick = { menu = false; onEdit() })
                    DropdownMenuItem(text = { Text("Duplicate", style = StackUpTheme.type.body) }, onClick = { menu = false; onDuplicate() })
                    if (index > 0) DropdownMenuItem(text = { Text("Move up", style = StackUpTheme.type.body) }, onClick = { menu = false; onMove(-1) })
                    if (index < count - 1) DropdownMenuItem(text = { Text("Move down", style = StackUpTheme.type.body) }, onClick = { menu = false; onMove(1) })
                    DropdownMenuItem(text = { Text("Delete", style = StackUpTheme.type.body, color = c.less) }, onClick = { menu = false; confirmDelete = true })
                }
            }
            StackIconButton(StackIcons.Play, "Start ${r.routine.name}", onStart, boxed = true, background = if (r.exerciseNames.isEmpty()) c.surface2 else if (next) c.action else c.surface2,
                tint = if (next && r.exerciseNames.isNotEmpty()) c.onAction else c.ink)
        }
    }
    if (confirmDelete) ConfirmDialog("Delete ${r.routine.name}?", "Past workouts started from it stay in your history.", "Delete", { confirmDelete = false; onDelete() }, { confirmDelete = false }, destructive = true)
}
