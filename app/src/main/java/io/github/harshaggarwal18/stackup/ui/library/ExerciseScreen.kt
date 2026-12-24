package io.github.harshaggarwal18.stackup.ui.library

import kotlinx.coroutines.flow.map
import io.github.harshaggarwal18.stackup.ui.components.ButtonKind
import io.github.harshaggarwal18.stackup.ui.components.StackButton
import io.github.harshaggarwal18.stackup.ui.start.StartKind
import io.github.harshaggarwal18.stackup.ui.start.rememberStarter
import io.github.harshaggarwal18.stackup.ui.common.appContainer
import androidx.compose.foundation.layout.height
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.border
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import io.github.harshaggarwal18.stackup.AppContainer
import io.github.harshaggarwal18.stackup.data.db.entity.ExerciseEntity
import io.github.harshaggarwal18.stackup.data.db.entity.ExerciseUserEntity
import io.github.harshaggarwal18.stackup.data.db.entity.Muscle
import io.github.harshaggarwal18.stackup.data.db.entity.MuscleRole
import io.github.harshaggarwal18.stackup.data.db.entity.SessionEntity
import io.github.harshaggarwal18.stackup.data.db.entity.SessionExerciseEntity
import io.github.harshaggarwal18.stackup.data.db.entity.SessionSetEntity
import io.github.harshaggarwal18.stackup.data.prefs.Settings
import io.github.harshaggarwal18.stackup.ui.common.ExerciseThumb
import io.github.harshaggarwal18.stackup.ui.common.Fmt
import io.github.harshaggarwal18.stackup.ui.common.Labels
import io.github.harshaggarwal18.stackup.ui.common.SectionLabel
import io.github.harshaggarwal18.stackup.ui.common.TextDialog
import io.github.harshaggarwal18.stackup.ui.common.TopBar
import io.github.harshaggarwal18.stackup.ui.common.appViewModel
import io.github.harshaggarwal18.stackup.ui.components.Muted
import io.github.harshaggarwal18.stackup.ui.components.StackCard
import io.github.harshaggarwal18.stackup.ui.components.StackIconButton
import io.github.harshaggarwal18.stackup.ui.components.StackIcons
import io.github.harshaggarwal18.stackup.ui.components.Tag
import io.github.harshaggarwal18.stackup.ui.theme.StackUpTheme
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.mapLatest
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class HistoryEntry(val session: SessionEntity, val se: SessionExerciseEntity, val sets: List<SessionSetEntity>)

data class ExerciseUi(
    val exercise: ExerciseEntity? = null,
    val user: ExerciseUserEntity? = null,
    val primary: List<Muscle> = emptyList(),
    val secondary: List<Muscle> = emptyList(),
    val aliases: List<String> = emptyList(),
    val history: List<HistoryEntry> = emptyList(),
    val stats: io.github.harshaggarwal18.stackup.domain.analytics.ExerciseStats = io.github.harshaggarwal18.stackup.domain.analytics.ExerciseStats.EMPTY,
)

@OptIn(ExperimentalCoroutinesApi::class)
class ExerciseViewModel(private val c: AppContainer, private val id: String) : ViewModel() {
    private val dao = c.database.sessionDao()
    private val meta = flow {
        val m = c.exercises.muscles(id)
        emit(Triple(m.filter { it.role == MuscleRole.PRIMARY }.map { it.muscle }, m.filter { it.role == MuscleRole.SECONDARY }.map { it.muscle }, c.exercises.aliases(id)))
    }
    private val history = dao.observeExerciseHistory(id, 30).mapLatest { rows ->
        val sessions = dao.sessionsByIds(rows.map { it.sessionId }.distinct()).associateBy { it.id }
        val sets = dao.setsFor(rows.map { it.id }).groupBy { it.sessionExerciseId }
        rows.mapNotNull { se -> sessions[se.sessionId]?.let { HistoryEntry(it, se, sets[se.id].orEmpty()) } }
    }
    private val stats = combine(c.exercises.observe(id), c.stats.changes()) { e, _ -> e }.mapLatest { e ->
        if (e == null) io.github.harshaggarwal18.stackup.domain.analytics.ExerciseStats.EMPTY else c.stats.exerciseStats(e)
    }
    val ui = combine(c.exercises.observe(id), c.exercises.observeUser(id), meta, history, stats) { e, u, (p, s, a), h, st ->
        ExerciseUi(e, u, p, s, a, h, st)
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), ExerciseUi())

    fun toggleFavorite() = viewModelScope.launch { c.exercises.toggleFavorite(id) }
    fun setNote(n: String) = viewModelScope.launch { c.exercises.setNote(id, n) }
    fun setRest(s: Int?) = viewModelScope.launch { c.exercises.setRest(id, s) }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ExerciseScreen(id: String, settings: Settings, onBack: () -> Unit, onOpenSession: (String) -> Unit, onOpenWorkout: (String) -> Unit = {}) {
    val vm = appViewModel(key = "exercise-$id") { ExerciseViewModel(it, id) }
    val ui by vm.ui.collectAsStateWithLifecycle()
    val c = StackUpTheme.colors
    val e = ui.exercise
    var editNote by remember { mutableStateOf(false) }
    var editRest by remember { mutableStateOf(false) }
    Column(Modifier.fillMaxSize().background(c.bg)) {
        TopBar(e?.name ?: "", onBack) {
            StackIconButton(StackIcons.Star, if (ui.user?.favorite == true) "Remove from favourites" else "Add to favourites", { vm.toggleFavorite() }, tint = if (ui.user?.favorite == true) c.ink else c.ink3)
        }
        if (e == null) return@Column
        Column(Modifier.weight(1f).fillMaxWidth().verticalScroll(rememberScrollState()).padding(horizontal = 16.dp, vertical = 8.dp)) {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                ExerciseThumb(e.imageKey, 168.dp, Modifier.weight(1f))
                if (e.imageBKey != null) ExerciseThumb(e.imageBKey, 168.dp, Modifier.weight(1f))
            }
            if (e.imageBKey != null) Muted("Start and finish positions", Modifier.padding(top = 6.dp))
            FlowRow(Modifier.padding(top = 12.dp), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf(Labels.group(if (e.isCustom) "custom" else e.groupKey), Labels.equipment(e.equipment), Labels.tracking(e.tracking))
                    .distinct().forEach { Tag(it) }
            }
            if (e.caution != null) {
                Row(Modifier.padding(top = 12.dp).fillMaxWidth().background(c.lessTint, androidx.compose.foundation.shape.RoundedCornerShape(14.dp)).padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
                    Icon(StackIcons.Alert, null, Modifier.size(20.dp), tint = c.less)
                    Text(e.caution, Modifier.padding(start = 10.dp), style = StackUpTheme.type.bodyStrong, color = c.ink)
                }
            }
            if (ui.primary.isNotEmpty()) {
                SectionLabel("Muscles")
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    ui.primary.forEach { MuscleChip(Labels.muscle(it), main = true) }
                    ui.secondary.forEach { MuscleChip(Labels.muscle(it), main = false) }
                }
                Muted(if (ui.secondary.isEmpty()) "Filled: main muscle." else "Filled: main muscle. Outlined: also works.", Modifier.padding(top = 6.dp))
            }
            Labels.loadNote(e.loadConvention, e.implements).takeIf { it.isNotEmpty() }?.let { Muted(it, Modifier.padding(top = 8.dp)) }
            if (ui.aliases.isNotEmpty()) Muted("Also called: " + ui.aliases.joinToString(", "), Modifier.padding(top = 6.dp))

            SectionLabel("Your note")
            StackCard(Modifier.fillMaxWidth(), onClick = { editNote = true }, onClickLabel = "Edit note") {
                Text(ui.user?.note ?: "Seat height, grip, cues… shows every time you do this exercise.", Modifier.padding(14.dp), style = StackUpTheme.type.body, color = if (ui.user?.note == null) c.ink2 else c.ink)
            }
            SectionLabel("Rest")
            val rest = ui.user?.restS ?: e.defaultRestS ?: settings.defaultRestS
            StackCard(Modifier.fillMaxWidth(), onClick = { editRest = true }, onClickLabel = "Change rest time") {
                Text(if (rest <= 0) "No automatic rest timer" else "${Fmt.duration(rest * 1000L)} after each set" + if (ui.user?.restS != null) " (your setting)" else "", Modifier.padding(14.dp), style = StackUpTheme.type.body, color = c.ink)
            }
            if (e.instructions != null) {
                SectionLabel("How to")
                Text(e.instructions, style = StackUpTheme.type.body, color = c.ink)
            }
            io.github.harshaggarwal18.stackup.ui.progress.ExerciseProgress(ui.stats, e.tracking, settings)
            SectionLabel("History")
            if (ui.history.isEmpty()) Muted("No finished workouts with this exercise yet.")
            ui.history.forEach { h ->
                StackCard(Modifier.fillMaxWidth().padding(bottom = 10.dp), onClick = { onOpenSession(h.session.id) }, onClickLabel = "Open workout") {
                    Column(Modifier.padding(14.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(Fmt.day(h.session.localDate) + ", " + h.session.name, style = StackUpTheme.type.bodyStrong, color = c.ink, modifier = Modifier.weight(1f))
                            if (ui.stats.prs.any { it.sessionId == h.session.id }) io.github.harshaggarwal18.stackup.ui.components.PrTag()
                        }
                        val done = h.sets.filter { it.completed }
                        Text(
                            if (done.isEmpty()) "No completed sets" else done.joinToString("   ") { Fmt.setSummary(it, h.se.trackingSnapshot, settings.massUnit, Fmt.distanceUnitFor(h.se.trackingSnapshot, settings.distanceUnit)) },
                            style = StackUpTheme.type.small, color = c.ink2,
                        )
                    }
                }
            }
        }
        AddToWorkoutBar(id, onOpenWorkout)
    }
    if (editNote) TextDialog("Exercise note", ui.user?.note ?: "", { vm.setNote(it); editNote = false }, { editNote = false }, hint = "e.g. Seat on 4, narrow grip", multiline = true)
    if (editRest) TextDialog(
        "Rest after each set", (ui.user?.restS ?: e?.defaultRestS ?: settings.defaultRestS).toString(),
        { vm.setRest(it.trim().toIntOrNull()?.coerceIn(0, 900)); editRest = false }, { editRest = false },
        keyboard = KeyboardType.Number, note = "Seconds. 0 turns the automatic timer off for this exercise.",
    )
}

/** A muscle: filled for a main muscle, outlined for one that also works. Not clickable. */
@Composable
private fun MuscleChip(text: String, main: Boolean) {
    val c = StackUpTheme.colors
    val shape = androidx.compose.foundation.shape.RoundedCornerShape(10.dp)
    Box(
        Modifier.heightIn(min = 32.dp).background(if (main) c.selected else androidx.compose.ui.graphics.Color.Transparent, shape)
            .then(if (main) Modifier else Modifier.border(1.dp, c.outline, shape))
            .padding(horizontal = 12.dp, vertical = 6.dp)
            .semantics { contentDescription = text + if (main) ", main muscle" else ", also works" },
        contentAlignment = Alignment.Center,
    ) { Text(text, style = StackUpTheme.type.bodyStrong, color = if (main) c.onSelected else c.ink) }
}

/** Puts this exercise into the open workout, or starts a workout with it. Hidden while checking and when it is already in the open workout. */
@Composable
private fun AddToWorkoutBar(exerciseId: String, onOpenWorkout: (String) -> Unit) {
    val container = appContainer()
    val c = StackUpTheme.colors
    val scope = rememberCoroutineScope()
    val active by container.workouts.active.collectAsStateWithLifecycle(null)
    // Watched, not read once: a workout started from here gets the exercise a moment after it opens.
    val inWorkout by remember(active?.id) {
        val id = active?.id
        if (id == null) kotlinx.coroutines.flow.flowOf(false) else container.database.sessionDao().observeExercises(id).map { l -> l.any { it.exerciseId == exerciseId } }
    }.collectAsStateWithLifecycle(null)
    var busy by remember { mutableStateOf(false) }
    suspend fun addTo(sessionId: String) {
        if (container.database.sessionDao().exercises(sessionId).none { it.exerciseId == exerciseId }) container.workouts.addExercises(sessionId, listOf(exerciseId))
        onOpenWorkout(sessionId)
    }
    val starter = rememberStarter { sid -> scope.launch { addTo(sid) } }
    if (inWorkout != false) return
    Column(Modifier.fillMaxWidth().background(c.bg)) {
        Box(Modifier.fillMaxWidth().height(1.dp).background(c.line))
        val s = active
        StackButton(
            if (s != null) "Add to workout" else "Start a workout with it",
            {
                if (s == null) starter.start(StartKind.Empty)
                else if (!busy) { busy = true; scope.launch { try { addTo(s.id) } finally { busy = false } } }
            },
            Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 10.dp), kind = ButtonKind.Primary, large = true, icon = StackIcons.Plus, enabled = !busy,
        )
    }
}
