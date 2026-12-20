package io.github.harshaggarwal18.stackup.ui.routines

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
    fun delete(id: String) = viewModelScope.launch { c.routines.delete(id) }
    fun move(id: String, delta: Int) = viewModelScope.launch {
        val ids = routines.value.orEmpty().map { it.routine.id }.toMutableList()
        val i = ids.indexOf(id); val j = (i + delta).coerceIn(0, ids.lastIndex)
        if (i < 0 || i == j) return@launch
        ids.add(j, ids.removeAt(i)); c.routines.reorder(ids)
    }
}

@Composable
fun RoutinesScreen(onOpenSettings: () -> Unit, onOpenLibrary: () -> Unit, onEdit: (String?) -> Unit, onOpenWorkout: (String) -> Unit, onOpenStarters: () -> Unit = {}, onOpenPlan: () -> Unit = {}) {
    val vm = appViewModel { RoutinesViewModel(it) }
    val routines by vm.routines.collectAsStateWithLifecycle()
    val starter = rememberStarter(onOpenWorkout)
    val c = StackUpTheme.colors
    Column(Modifier.fillMaxSize()) {
        StackHeader(
            title = "Routines", tint = if (c.isDark) c.coralL else c.coral,
            actions = { SettingsAction(onOpenSettings) },
            bubble = { Bubble("Plan once. Start in one tap.", it) },
            mascot = Mascot.CoachWritingNotebook,
        )
        ScreenBody(withMascot = true) {
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                StackButton("New routine", { onEdit(null) }, Modifier.weight(1f), kind = ButtonKind.Primary, icon = StackIcons.Plus)
                StackButton("Exercises", onOpenLibrary, Modifier.weight(1f), icon = StackIcons.Search)
            }
            val list = routines
            if (list != null && list.isEmpty()) {
                EmptyState(Mascot.CoachHoldingBlankCard, "No routines yet", "A routine is a saved list of exercises. Start one and StackUp shows last time's numbers beside every set.") {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        StackButton("Get starter routines", onOpenStarters, Modifier.fillMaxWidth(), kind = ButtonKind.Primary, icon = StackIcons.ArrowRight)
                        StackButton("Import a plan (trainer or AI)", onOpenPlan, Modifier.fillMaxWidth(), icon = StackIcons.File)
                    }
                }
            }
            if (!list.isNullOrEmpty()) SectionLabel("Your routines")
            list.orEmpty().forEachIndexed { i, r ->
                RoutineCard(r, i, list!!.size, onStart = { starter.start(StartKind.Routine(r.routine.id)) }, onEdit = { onEdit(r.routine.id) },
                    onDuplicate = { vm.duplicate(r.routine.id) }, onDelete = { vm.delete(r.routine.id) }, onMove = { vm.move(r.routine.id, it) })
            }
            if (!list.isNullOrEmpty()) {
                SectionLabel("Add more")
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    StackButton("Starter routines", onOpenStarters, Modifier.weight(1f), kind = ButtonKind.Soft)
                    StackButton("Import a plan", onOpenPlan, Modifier.weight(1f), kind = ButtonKind.Soft, icon = StackIcons.File)
                }
            }
        }
    }
}

@Composable
private fun RoutineCard(r: RoutineSummary, index: Int, count: Int, onStart: () -> Unit, onEdit: () -> Unit, onDuplicate: () -> Unit, onDelete: () -> Unit, onMove: (Int) -> Unit) {
    val c = StackUpTheme.colors
    var menu by remember { mutableStateOf(false) }
    var confirmDelete by remember { mutableStateOf(false) }
    StackCard(Modifier.fillMaxWidth().padding(bottom = 12.dp), onClick = onEdit, onClickLabel = "Edit routine", color = c.tintSoft(r.routine.tint)) {
        Column(Modifier.padding(14.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.size(14.dp).background(c.tintStrong(r.routine.tint), androidx.compose.foundation.shape.CircleShape))
                Text(r.routine.name, Modifier.weight(1f).padding(horizontal = 10.dp), style = StackUpTheme.type.h3, color = c.ink, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Box {
                    StackIconButton(StackIcons.More, "Routine options", { menu = true })
                    DropdownMenu(menu, { menu = false }, containerColor = c.surface) {
                        DropdownMenuItem(text = { Text("Edit", style = StackUpTheme.type.body) }, onClick = { menu = false; onEdit() })
                        DropdownMenuItem(text = { Text("Duplicate", style = StackUpTheme.type.body) }, onClick = { menu = false; onDuplicate() })
                        if (index > 0) DropdownMenuItem(text = { Text("Move up", style = StackUpTheme.type.body) }, onClick = { menu = false; onMove(-1) })
                        if (index < count - 1) DropdownMenuItem(text = { Text("Move down", style = StackUpTheme.type.body) }, onClick = { menu = false; onMove(1) })
                        DropdownMenuItem(text = { Text("Delete", style = StackUpTheme.type.body, color = c.coralD) }, onClick = { menu = false; confirmDelete = true })
                    }
                }
            }
            val names = r.exerciseNames
            Muted(
                if (names.isEmpty()) "No exercises yet" else names.take(3).joinToString(" · ") + if (names.size > 3) "  +${names.size - 3} more" else "",
                Modifier.padding(top = 4.dp, bottom = 10.dp),
            )
            StackButton("Start", onStart, Modifier.fillMaxWidth(), kind = ButtonKind.Primary, icon = StackIcons.Play, enabled = names.isNotEmpty())
        }
    }
    if (confirmDelete) ConfirmDialog("Delete ${r.routine.name}?", "Past workouts started from it stay in your history.", "Delete", { confirmDelete = false; onDelete() }, { confirmDelete = false }, destructive = true)
}
