package io.github.harshaggarwal18.stackup.ui.routines

import androidx.compose.ui.semantics.semantics
import io.github.harshaggarwal18.stackup.ui.start.CoachTip
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import io.github.harshaggarwal18.stackup.AppContainer
import io.github.harshaggarwal18.stackup.core.EnteredMass
import io.github.harshaggarwal18.stackup.core.MassUnit
import io.github.harshaggarwal18.stackup.core.NumberText
import io.github.harshaggarwal18.stackup.data.db.entity.RoutineTint
import io.github.harshaggarwal18.stackup.data.db.entity.SetTarget
import io.github.harshaggarwal18.stackup.data.db.entity.Tracking
import io.github.harshaggarwal18.stackup.data.prefs.Settings
import io.github.harshaggarwal18.stackup.data.repo.RoutineDraft
import io.github.harshaggarwal18.stackup.data.repo.RoutineExerciseDraft
import io.github.harshaggarwal18.stackup.data.repo.RoutineSetDraft
import io.github.harshaggarwal18.stackup.ui.common.ConfirmDialog
import io.github.harshaggarwal18.stackup.ui.common.ExerciseThumb
import io.github.harshaggarwal18.stackup.ui.common.Fmt
import io.github.harshaggarwal18.stackup.ui.common.SectionLabel
import io.github.harshaggarwal18.stackup.ui.common.StackField
import io.github.harshaggarwal18.stackup.ui.common.TopBar
import io.github.harshaggarwal18.stackup.ui.common.appViewModel
import io.github.harshaggarwal18.stackup.ui.components.ButtonKind
import io.github.harshaggarwal18.stackup.ui.components.Muted
import io.github.harshaggarwal18.stackup.ui.components.StackButton
import io.github.harshaggarwal18.stackup.ui.components.StackCard
import io.github.harshaggarwal18.stackup.ui.components.StackIconButton
import io.github.harshaggarwal18.stackup.ui.components.StackIcons
import io.github.harshaggarwal18.stackup.ui.components.tintStrong
import io.github.harshaggarwal18.stackup.ui.theme.Dimens
import io.github.harshaggarwal18.stackup.ui.theme.StackUpTheme
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

class RoutineEditViewModel(private val c: AppContainer, private val id: String?) : ViewModel() {
    val draft = MutableStateFlow(RoutineDraft())
    val loaded = MutableStateFlow(id == null)
    val dirty = MutableStateFlow(false)
    val error = MutableStateFlow<String?>(null)
    val saved = MutableSharedFlow<String>(extraBufferCapacity = 1)

    init {
        if (id != null) viewModelScope.launch { c.routines.load(id)?.let { draft.value = it }; loaded.value = true }
    }

    fun edit(f: (RoutineDraft) -> RoutineDraft) { draft.update(f); dirty.value = true; error.value = null }
    fun editExercise(exId: String, f: (RoutineExerciseDraft) -> RoutineExerciseDraft) = edit { d -> d.copy(exercises = d.exercises.map { if (it.id == exId) f(it) else it }) }

    fun add(ids: List<String>) = viewModelScope.launch {
        val ex = c.database.exerciseDao().byIds(ids).associateBy { it.id }
        val add = ids.mapNotNull { ex[it] }.map { e -> RoutineExerciseDraft(exerciseId = e.id, name = e.name, tracking = e.tracking, load = e.loadConvention, imageKey = e.imageKey) }
        edit { it.copy(exercises = it.exercises + add) }
    }

    fun move(exId: String, delta: Int) = edit { d ->
        val l = d.exercises.toMutableList(); val i = l.indexOfFirst { it.id == exId }; val j = (i + delta).coerceIn(0, l.lastIndex)
        if (i >= 0 && i != j) l.add(j, l.removeAt(i)); d.copy(exercises = l)
    }

    fun save() = viewModelScope.launch {
        runCatching { c.routines.save(draft.value) }
            .onSuccess { dirty.value = false; saved.emit(it) }
            .onFailure { error.value = it.message }
    }
}

@Composable
fun RoutineEditScreen(id: String?, settings: Settings, pickedIds: List<String>?, onPickedConsumed: () -> Unit, onBack: () -> Unit, onAddExercises: () -> Unit) {
    val vm = appViewModel(key = "routine-${id ?: "new"}") { RoutineEditViewModel(it, id) }
    val d by vm.draft.collectAsStateWithLifecycle()
    val dirty by vm.dirty.collectAsStateWithLifecycle()
    val loaded by vm.loaded.collectAsStateWithLifecycle()
    val error by vm.error.collectAsStateWithLifecycle()
    var leave by remember { mutableStateOf(false) }
    val c = StackUpTheme.colors
    LaunchedEffect(pickedIds) { if (!pickedIds.isNullOrEmpty()) { vm.add(pickedIds); onPickedConsumed() } }
    LaunchedEffect(Unit) { vm.saved.collect { onBack() } }
    val tryBack = { if (dirty) leave = true else onBack() }
    BackHandler(onBack = tryBack)
    Column(Modifier.fillMaxSize().background(c.bg).imePadding()) {
        TopBar(if (id == null) "New routine" else "Edit routine", tryBack, backLabel = "Close")
        if (!loaded) return@Column
        LazyColumn(Modifier.weight(1f), contentPadding = androidx.compose.foundation.layout.PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            item("name") {
                Column {
                    StackField(d.name, { n -> vm.edit { it.copy(name = n.take(60)) } }, Modifier.fillMaxWidth(), hint = "Name, e.g. Push day", label = "Routine name", style = StackUpTheme.type.h3, error = error != null)
                    error?.let { Text(it, Modifier.padding(top = 6.dp), style = StackUpTheme.type.small, color = c.coralD) }
                    Row(Modifier.padding(top = 12.dp), horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
                        Muted("Colour")
                        RoutineTint.entries.forEach { t ->
                            Box(
                                Modifier.size(40.dp).background(c.tintStrong(t), CircleShape)
                                    .border(if (d.tint == t) 3.dp else Dimens.stroke, if (d.tint == t) c.ink else c.line, CircleShape)
                                    .selectable(d.tint == t, role = Role.RadioButton) { vm.edit { it.copy(tint = t) } },
                            )
                        }
                    }
                    StackField(d.note ?: "", { n -> vm.edit { it.copy(note = n) } }, Modifier.fillMaxWidth().padding(top = 12.dp), hint = "Routine note (optional): warm-up, order, cues", label = "Routine note", singleLine = false, minHeight = 64.dp)
                }
            }
            items(d.exercises, key = { it.id }) { e ->
                RoutineExerciseCard(e, d.exercises.indexOf(e), d.exercises.size, settings.massUnit, vm)
            }
            item("tip") { CoachTip("routine_edit", "A routine is a list you reuse. Add exercises, set how many sets, and goals if you like. Weights come from what you did last time.", mascot = io.github.harshaggarwal18.stackup.ui.components.Mascot.CoachWritingNotebook) }
            item("add") { StackButton("Add exercises", onAddExercises, Modifier.fillMaxWidth(), kind = ButtonKind.Soft, icon = StackIcons.Plus, large = true) }
            item("help") { Muted("Goals are optional. Leave them empty and StackUp shows what you did last time instead.") }
        }
        StackButton("Save routine", { vm.save() }, Modifier.fillMaxWidth().navigationBarsPadding().padding(16.dp), kind = ButtonKind.Primary, large = true)
    }
    if (leave) ConfirmDialog("Discard changes?", "Your edits to this routine will be lost.", "Discard", { leave = false; onBack() }, { leave = false }, destructive = true, dismiss = "Keep editing")
}

@Composable
private fun RoutineExerciseCard(e: RoutineExerciseDraft, index: Int, count: Int, mass: MassUnit, vm: RoutineEditViewModel) {
    val c = StackUpTheme.colors
    var menu by remember { mutableStateOf(false) }
    val usesLoad = e.tracking == Tracking.WEIGHT_REPS || e.tracking == Tracking.ASSISTED_REPS
    val usesReps = e.tracking in setOf(Tracking.WEIGHT_REPS, Tracking.BODYWEIGHT_REPS, Tracking.ASSISTED_REPS, Tracking.REPS_ONLY)
    StackCard(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(12.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                ExerciseThumb(e.imageKey, 44.dp)
                Text(e.name, Modifier.weight(1f).padding(horizontal = 10.dp), style = StackUpTheme.type.h3, color = c.ink, maxLines = 2, overflow = TextOverflow.Ellipsis)
                Box {
                    StackIconButton(StackIcons.More, "Exercise options", { menu = true })
                    DropdownMenu(menu, { menu = false }, containerColor = c.surface) {
                        if (index > 0) DropdownMenuItem(text = { Text("Move up", style = StackUpTheme.type.body) }, onClick = { menu = false; vm.move(e.id, -1) })
                        if (index < count - 1) DropdownMenuItem(text = { Text("Move down", style = StackUpTheme.type.body) }, onClick = { menu = false; vm.move(e.id, 1) })
                        DropdownMenuItem(text = { Text("Remove", style = StackUpTheme.type.body, color = c.coralD) }, onClick = { menu = false; vm.edit { d -> d.copy(exercises = d.exercises - e) } })
                    }
                }
            }
            if (usesReps || usesLoad) Row(Modifier.padding(top = 8.dp)) {
                Text("SET", Modifier.width(40.dp), style = StackUpTheme.type.label, color = c.ink2)
                if (usesLoad) Text("Goal ${mass.symbol}", Modifier.weight(1f), style = StackUpTheme.type.label, color = c.ink2, textAlign = TextAlign.Center)
                if (usesReps) Text("GOAL REPS", Modifier.weight(1f), style = StackUpTheme.type.label, color = c.ink2, textAlign = TextAlign.Center)
                Box(Modifier.width(48.dp))
            }
            e.sets.forEachIndexed { i, s ->
                Row(Modifier.padding(vertical = 3.dp), verticalAlignment = Alignment.CenterVertically) {
                    Text("${i + 1}", Modifier.width(40.dp), style = StackUpTheme.type.bodyStrong, color = c.ink)
                    if (usesLoad) LoadTarget(s, mass, Modifier.weight(1f).padding(horizontal = 3.dp)) { t -> vm.editExercise(e.id) { x -> x.copy(sets = x.sets.map { if (it.id == s.id) it.copy(target = t) else it }) } }
                    if (usesReps) RepsTarget(s, Modifier.weight(1f).padding(horizontal = 3.dp)) { t -> vm.editExercise(e.id) { x -> x.copy(sets = x.sets.map { if (it.id == s.id) it.copy(target = t) else it }) } }
                    if (!usesReps && !usesLoad) Muted("Set ${i + 1}", Modifier.weight(1f))
                    StackIconButton(StackIcons.Close, "Remove set ${i + 1}", { vm.editExercise(e.id) { x -> x.copy(sets = x.sets - s) } }, tint = c.ink2)
                }
            }
            StackButton("Add set", { vm.editExercise(e.id) { x -> x.copy(sets = x.sets + RoutineSetDraft(target = x.sets.lastOrNull()?.target ?: SetTarget())) } }, Modifier.fillMaxWidth().padding(top = 4.dp), kind = ButtonKind.Quiet, icon = StackIcons.Plus)
        }
    }
}

@Composable
private fun LoadTarget(s: RoutineSetDraft, mass: MassUnit, modifier: Modifier, onChange: (SetTarget) -> Unit) {
    val shown = s.target.loadMg?.let { mg ->
        val entered = Fmt.entered(s.target.loadUnit, s.target.loadX100)
        io.github.harshaggarwal18.stackup.core.MassFormat.value(mg, mass, entered)
    } ?: ""
    var text by remember(s.id) { mutableStateOf(shown) }
    StackField(text, { t ->
        text = t
        val v = NumberText.parseDecimal(t)
        if (t.isEmpty()) onChange(s.target.copy(loadMg = null, loadUnit = null, loadX100 = null))
        else if (v != null) { val e = EnteredMass.of(v, mass); onChange(s.target.copy(loadMg = e.milligrams, loadUnit = Fmt.massUnit(mass), loadX100 = e.x100)) }
    }, modifier, hint = "—", label = "Goal weight", keyboard = KeyboardType.Decimal, style = StackUpTheme.type.field, align = TextAlign.Center)
}

/** "8" or "8-12". */
@Composable
private fun RepsTarget(s: RoutineSetDraft, modifier: Modifier, onChange: (SetTarget) -> Unit) {
    val shown = when {
        s.target.repsMin == null -> ""
        s.target.repsMax != null && s.target.repsMax != s.target.repsMin -> "${s.target.repsMin}-${s.target.repsMax}"
        else -> s.target.repsMin.toString()
    }
    var text by remember(s.id) { mutableStateOf(shown) }
    val parsed = parseRange(text)
    StackField(text, { t ->
        text = t
        if (t.isEmpty()) onChange(s.target.copy(repsMin = null, repsMax = null))
        else parseRange(t)?.let { (a, b) -> onChange(s.target.copy(repsMin = a, repsMax = b)) }
    }, modifier, hint = "8-12", label = "Goal reps", keyboard = KeyboardType.Phone, style = StackUpTheme.type.field, align = TextAlign.Center, error = text.isNotEmpty() && parsed == null)
}

internal fun parseRange(t: String): Pair<Int, Int>? {
    val parts = t.trim().split('-', '–').map { it.trim() }
    val nums = parts.map { it.toIntOrNull()?.takeIf { n -> n in 1..1000 } ?: return null }
    return when (nums.size) { 1 -> nums[0] to nums[0]; 2 -> if (nums[0] <= nums[1]) nums[0] to nums[1] else null; else -> null }
}
