package io.github.harshaggarwal18.stackup.ui.workout

import io.github.harshaggarwal18.stackup.ui.start.CoachTip
import android.Manifest
import android.os.Build
import android.os.VibrationEffect
import android.os.Vibrator
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.github.harshaggarwal18.stackup.data.db.entity.SessionSetEntity
import io.github.harshaggarwal18.stackup.data.db.entity.TimerState
import io.github.harshaggarwal18.stackup.data.prefs.Settings
import io.github.harshaggarwal18.stackup.data.repo.FinishSummary
import io.github.harshaggarwal18.stackup.ui.common.ConfirmDialog
import io.github.harshaggarwal18.stackup.ui.common.ExerciseThumb
import io.github.harshaggarwal18.stackup.ui.common.Fmt
import io.github.harshaggarwal18.stackup.ui.common.TextDialog
import io.github.harshaggarwal18.stackup.ui.common.appContainer
import io.github.harshaggarwal18.stackup.ui.common.appViewModel
import io.github.harshaggarwal18.stackup.ui.components.ButtonKind
import io.github.harshaggarwal18.stackup.ui.components.EmptyState
import io.github.harshaggarwal18.stackup.ui.components.Mascot
import io.github.harshaggarwal18.stackup.ui.components.Muted
import io.github.harshaggarwal18.stackup.ui.components.StackButton
import io.github.harshaggarwal18.stackup.ui.components.StackCard
import io.github.harshaggarwal18.stackup.ui.components.StackIconButton
import io.github.harshaggarwal18.stackup.ui.components.StackIcons
import io.github.harshaggarwal18.stackup.ui.components.Tag
import io.github.harshaggarwal18.stackup.ui.theme.Dimens
import io.github.harshaggarwal18.stackup.ui.theme.StackUpTheme
import kotlinx.coroutines.delay

@Composable
fun WorkoutScreen(
    sessionId: String,
    settings: Settings,
    pickedIds: List<String>?,
    onPickedConsumed: () -> Unit,
    onBack: () -> Unit,
    onAddExercises: () -> Unit,
    onOpenExercise: (String) -> Unit,
    onFinished: (FinishSummary) -> Unit,
    onDiscarded: () -> Unit,
) {
    val vm = appViewModel(key = "workout-$sessionId") { WorkoutViewModel(it, sessionId) }
    val ui by vm.ui.collectAsStateWithLifecycle()
    val c = StackUpTheme.colors
    val snack = remember { SnackbarHostState() }
    val context = LocalContext.current
    val askPermission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { }
    var confirmFinish by remember { mutableStateOf(false) }
    var rename by remember { mutableStateOf(false) }
    var noteFor by remember { mutableStateOf<String?>(null) }
    var restFor by remember { mutableStateOf<String?>(null) }
    var effortFor by remember { mutableStateOf<SessionSetEntity?>(null) }
    var sessionNote by remember { mutableStateOf(false) }

    LaunchedEffect(pickedIds) { if (!pickedIds.isNullOrEmpty()) { vm.addExercises(pickedIds); onPickedConsumed() } }
    LaunchedEffect(Unit) {
        vm.events.collect { e ->
            when (e) {
                is WorkoutEvent.Message -> snack.showSnackbar(e.text)
                is WorkoutEvent.Finished -> onFinished(e.summary)
                WorkoutEvent.Discarded -> onDiscarded()
                WorkoutEvent.AskNotifications -> if (Build.VERSION.SDK_INT >= 33) askPermission.launch(Manifest.permission.POST_NOTIFICATIONS)
            }
        }
    }
    BackHandler(onBack = onBack)
    val session = ui.session
    Box(Modifier.fillMaxSize().background(c.bg)) {
        Column(Modifier.fillMaxSize().imePadding()) {
            // Top bar: minimise, name + clock, finish.
            Row(Modifier.fillMaxWidth().background(c.bg).statusBarsPadding().padding(horizontal = 6.dp, vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                StackIconButton(StackIcons.ChevronDown, if (ui.editing) "Back" else "Minimise workout", onBack)
                Column(Modifier.weight(1f).padding(horizontal = 4.dp)) {
                    Text(session?.name ?: "", style = StackUpTheme.type.h2, color = c.ink, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    if (session != null) ElapsedText(session.startedAt, session.endedAt)
                }
                StackIconButton(StackIcons.Pencil, "Rename workout", { rename = true })
                if (!ui.editing) StackButton("Finish", { confirmFinish = true }, kind = ButtonKind.Primary)
                else StackButton("Done", onBack, kind = ButtonKind.Primary)
            }
            if (!ui.loaded) return@Column
            if (session == null) {
                EmptyState(Mascot.CoachScratchingHead, "Workout not found", "It may have been deleted.") { StackButton("Back", onBack) }
                return@Column
            }
            LazyColumn(Modifier.weight(1f).fillMaxWidth(), contentPadding = androidx.compose.foundation.layout.PaddingValues(start = 12.dp, end = 12.dp, top = 4.dp, bottom = 120.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                if (ui.cards.isNotEmpty()) item("tip") {
                    CoachTip("workout", "Type what you lifted, then tap ✓. Grey numbers are last time's: ✓ on an empty set uses them. Rest starts by itself.")
                }
                if (ui.cards.isEmpty()) {
                    item("empty") { EmptyState(Mascot.CoachReadyThumbsUp, "Add your first exercise", "Search the library — barbell, yoga, dand-baithak and more.") }
                }
                items(ui.cards, key = { it.se.id }) { card ->
                    ExerciseCard(
                        card, ui.cards, settings,
                        onOpen = { card.se.exerciseId?.let(onOpenExercise) },
                        onNote = { noteFor = card.se.id }, onRest = { restFor = card.se.id },
                        onMove = { d -> vm.move(card.se.id, d) }, onSuperset = { vm.superset(card.se.id) }, onRemove = { vm.removeExercise(card.se.id) },
                        onAddSet = { vm.addSet(card.se.id) },
                        row = { row ->
                            SetRow(
                                row, card, fieldsFor(card), settings.massUnit, Fmt.distanceUnitFor(card.se.trackingSnapshot, settings.distanceUnit),
                                onEdit = { f -> vm.editSet(row.set.id, f) },
                                onToggle = { vm.toggleDone(row, card, settings.defaultRestS, settings.restSound || settings.restVibrate) },
                                onUseLast = { vm.useLast(row) }, onType = { t -> vm.setType(row.set.id, t) }, onEffort = { effortFor = row.set },
                                onDuplicate = { vm.duplicateSet(row.set.id) }, onDelete = { vm.deleteSet(row.set.id) },
                            )
                        },
                    )
                }
                item("add") { StackButton("Add exercise", onAddExercises, Modifier.fillMaxWidth(), kind = ButtonKind.Soft, icon = StackIcons.Plus, large = true) }
                item("note") {
                    StackCard(Modifier.fillMaxWidth(), onClick = { sessionNote = true }, onClickLabel = "Edit workout note") {
                        Row(Modifier.padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
                            Icon(StackIcons.Note, null, Modifier.size(20.dp), tint = c.ink2)
                            Text(session?.note ?: "Workout note — how it felt, where you trained…", Modifier.padding(start = 10.dp), style = StackUpTheme.type.body, color = if (session?.note == null) c.ink2 else c.ink)
                        }
                    }
                }
                if (!ui.editing) item("discard") {
                    var ask by remember { mutableStateOf(false) }
                    StackButton("Discard workout", { ask = true }, Modifier.fillMaxWidth(), kind = ButtonKind.Quiet)
                    if (ask) ConfirmDialog("Discard this workout?", "Nothing from it will be saved to your history.", "Discard", { ask = false; vm.discard() }, { ask = false }, destructive = true)
                }
            }
        }
        if (!ui.editing) RestBar(ui.timer, settings, vm, context, Modifier.align(Alignment.BottomCenter))
        SnackbarHost(snack, Modifier.align(Alignment.BottomCenter).navigationBarsPadding().padding(bottom = 96.dp))
    }

    if (confirmFinish) {
        val done = ui.doneSets
        if (done == 0) ConfirmDialog(
            "No sets ticked yet", "Tick the sets you did, or discard this workout if you didn't train.", "Keep going",
            { confirmFinish = false }, { confirmFinish = false; vm.discard() }, dismiss = "Discard",
        ) else ConfirmDialog(
            "Finish workout?", "$done set${if (done == 1) "" else "s"} done. Empty sets you didn't tick are dropped.", "Finish",
            { confirmFinish = false; vm.finish() }, { confirmFinish = false },
        )
    }
    if (rename) TextDialog("Workout name", session?.name ?: "", { vm.rename(it); rename = false }, { rename = false })
    if (sessionNote) TextDialog("Workout note", session?.note ?: "", { vm.sessionNote(it); sessionNote = false }, { sessionNote = false }, multiline = true, note = "Only for this workout.")
    noteFor?.let { id ->
        TextDialog("Note for today", ui.cards.firstOrNull { it.se.id == id }?.se?.note ?: "", { vm.exerciseNote(id, it); noteFor = null }, { noteFor = null }, multiline = true, note = "Only for this workout. For a note that shows every time, open the exercise details.")
    }
    restFor?.let { id ->
        TextDialog(
            "Rest after each set", (ui.cards.firstOrNull { it.se.id == id }?.se?.restS ?: settings.defaultRestS).toString(),
            { vm.exerciseRest(id, it.trim().toIntOrNull()?.coerceIn(0, 900) ?: settings.defaultRestS); restFor = null }, { restFor = null },
            keyboard = KeyboardType.Number, note = "Seconds, for this workout. 0 = no timer.",
        )
    }
    effortFor?.let { s -> EffortDialog(s, { rpe, rir -> vm.setEffort(s.id, rpe, rir); effortFor = null }, { effortFor = null }) }
}

@Composable
private fun ElapsedText(startedAt: Long, endedAt: Long?) {
    var now by remember { mutableLongStateOf(System.currentTimeMillis()) }
    if (endedAt == null) LaunchedEffect(startedAt) { while (true) { now = System.currentTimeMillis(); delay(1000) } }
    val ms = ((endedAt ?: now) - startedAt).coerceAtLeast(0)
    Text(Fmt.duration(ms) + if (endedAt != null) " total" else "", style = StackUpTheme.type.small, color = StackUpTheme.colors.ink2)
}

@Composable
private fun ExerciseCard(
    card: ExerciseCardUi,
    all: List<ExerciseCardUi>,
    settings: Settings,
    onOpen: () -> Unit,
    onNote: () -> Unit,
    onRest: () -> Unit,
    onMove: (Int) -> Unit,
    onSuperset: () -> Unit,
    onRemove: () -> Unit,
    onAddSet: () -> Unit,
    row: @Composable (SetRowUi) -> Unit,
) {
    val c = StackUpTheme.colors
    val idx = all.indexOf(card)
    val inSuperset = card.se.supersetKey != null
    var menu by remember { mutableStateOf(false) }
    var confirmRemove by remember { mutableStateOf(false) }
    StackCard(Modifier.fillMaxWidth()) {
        Row {
            if (inSuperset) Box(Modifier.width(6.dp).fillMaxHeight().background(c.gold))
            Column(Modifier.padding(start = 10.dp, end = 6.dp, top = 10.dp, bottom = 10.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    ExerciseThumb(card.exercise?.imageKey, 48.dp)
                    Column(Modifier.weight(1f).padding(horizontal = 10.dp)) {
                        Text(card.se.nameSnapshot, style = StackUpTheme.type.h3, color = c.ink, maxLines = 2, overflow = TextOverflow.Ellipsis)
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            if (inSuperset) Tag("Superset", color = c.gold)
                            val rest = card.se.restS ?: settings.defaultRestS
                            Muted(if (rest > 0) "Rest ${Fmt.duration(rest * 1000L)}" else "No rest timer")
                        }
                    }
                    Box {
                        StackIconButton(StackIcons.More, "Exercise options", { menu = true })
                        DropdownMenu(menu, { menu = false }, containerColor = c.surface) {
                            if (card.se.exerciseId != null) Item("Details & history") { menu = false; onOpen() }
                            Item("Note for today") { menu = false; onNote() }
                            Item("Rest time") { menu = false; onRest() }
                            if (idx > 0) Item("Move up") { menu = false; onMove(-1) }
                            if (idx < all.lastIndex) Item("Move down") { menu = false; onMove(1) }
                            if (idx < all.lastIndex) Item(if (inSuperset && all[idx + 1].se.supersetKey == card.se.supersetKey) "Unlink superset" else "Superset with next") { menu = false; onSuperset() }
                            Item("Remove exercise", danger = true) { menu = false; confirmRemove = true }
                        }
                    }
                }
                card.persistentNote?.let { NoteLine("Note", it) }
                card.se.note?.let { NoteLine("Today", it) }
                card.exercise?.caution?.let { NoteLine("Careful", it) }
                if (card.rows.isNotEmpty()) SetHeader(fieldsFor(card), settings.massUnit, Fmt.distanceUnitFor(card.se.trackingSnapshot, settings.distanceUnit), card.se.loadConventionSnapshot)
                card.rows.forEach { row(it) }
                card.comparison?.let { cmp -> Comparison(cmp, card.se.trackingSnapshot, settings) }
                StackButton("Add set", onAddSet, Modifier.fillMaxWidth().padding(top = 6.dp), kind = ButtonKind.Quiet, icon = StackIcons.Plus)
            }
        }
    }
    if (confirmRemove) ConfirmDialog("Remove ${card.se.nameSnapshot}?", "Its sets in this workout are removed too.", "Remove", { confirmRemove = false; onRemove() }, { confirmRemove = false }, destructive = true)
}

@Composable
private fun Item(text: String, danger: Boolean = false, onClick: () -> Unit) =
    DropdownMenuItem(text = { Text(text, style = StackUpTheme.type.body, color = if (danger) StackUpTheme.colors.coralD else StackUpTheme.colors.ink) }, onClick = onClick)

@Composable
private fun NoteLine(label: String, text: String) {
    val c = StackUpTheme.colors
    Row(Modifier.padding(top = 8.dp).fillMaxWidth().background(c.surface2, Dimens.fieldShape).padding(horizontal = 10.dp, vertical = 8.dp)) {
        Text(label.uppercase() + "  ", style = StackUpTheme.type.label, color = c.ink2)
        Text(text, style = StackUpTheme.type.small, color = c.ink)
    }
}

/** Sticky rest timer. Shows the true time left, rebuilt from the saved start, every quarter second. */
@Composable
private fun RestBar(timer: io.github.harshaggarwal18.stackup.data.db.entity.RestTimerEntity, settings: Settings, vm: WorkoutViewModel, context: android.content.Context, modifier: Modifier) {
    if (timer.state != TimerState.RUNNING && timer.state != TimerState.PAUSED) return
    val c = StackUpTheme.colors
    val container = appContainer()
    var left by remember { mutableLongStateOf(container.restTimer.remainingMs(timer)) }
    LaunchedEffect(timer) {
        while (true) {
            left = container.restTimer.remainingMs(timer)
            if (timer.state == TimerState.RUNNING && left <= 0) {
                if (settings.restVibrate) context.getSystemService(Vibrator::class.java)?.vibrate(VibrationEffect.createOneShot(400, VibrationEffect.DEFAULT_AMPLITUDE))
                if (settings.restSound) runCatching {
                    android.media.ToneGenerator(android.media.AudioManager.STREAM_NOTIFICATION, 80).startTone(android.media.ToneGenerator.TONE_PROP_ACK, 300)
                }
                vm.timerDone()
                break
            }
            delay(250)
        }
    }
    Row(
        modifier.fillMaxWidth().navigationBarsPadding().padding(12.dp).background(c.ink, Dimens.pill).padding(horizontal = 8.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        StackIconButton(StackIcons.Timer, "Rest timer", {}, tint = c.bg)
        Text(Fmt.duration(left + 999), Modifier.weight(1f), style = StackUpTheme.type.numberL, color = c.bg)
        TimerChip("−15", "Remove 15 seconds") { vm.adjustTimer(-15) }
        TimerChip("+15", "Add 15 seconds") { vm.adjustTimer(15) }
        if (timer.state == TimerState.RUNNING) StackIconButton(StackIcons.Pause, "Pause rest", { vm.pauseTimer() }, tint = c.bg)
        else StackIconButton(StackIcons.Play, "Resume rest", { vm.resumeTimer() }, tint = c.bg)
        StackIconButton(StackIcons.Close, "Skip rest", { vm.skipTimer() }, tint = c.bg)
    }
}

@Composable
private fun TimerChip(text: String, label: String, onClick: () -> Unit) {
    val c = StackUpTheme.colors
    Box(
        Modifier.padding(horizontal = 2.dp).size(48.dp).background(c.bg.copy(alpha = 0.14f), Dimens.pill)
            .clickable(onClickLabel = label, onClick = onClick),
        contentAlignment = Alignment.Center,
    ) { Text(text, style = StackUpTheme.type.bodyStrong, color = c.bg) }
}

@Composable
private fun EffortDialog(s: SessionSetEntity, onSave: (Int?, Int?) -> Unit, onDismiss: () -> Unit) {
    var rpe by remember { mutableStateOf(s.rpeX10?.let { io.github.harshaggarwal18.stackup.core.NumberText.plain(java.math.BigDecimal.valueOf(it.toLong(), 1)) } ?: "") }
    var rir by remember { mutableStateOf(s.rir?.toString() ?: "") }
    val c = StackUpTheme.colors
    androidx.compose.material3.AlertDialog(
        onDismissRequest = onDismiss, containerColor = c.surface, shape = Dimens.cardShape,
        title = { Text("Effort", style = StackUpTheme.type.h2, color = c.ink) },
        text = {
            Column {
                Muted("Optional. RPE 1–10 (half steps allowed): how hard it felt. RIR: reps you had left.")
                Row(Modifier.padding(top = 10.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    io.github.harshaggarwal18.stackup.ui.common.StackField(rpe, { rpe = it.take(4) }, Modifier.weight(1f), hint = "RPE", label = "RPE", keyboard = KeyboardType.Decimal)
                    io.github.harshaggarwal18.stackup.ui.common.StackField(rir, { rir = it.take(2) }, Modifier.weight(1f), hint = "RIR", label = "Reps in reserve", keyboard = KeyboardType.Number)
                }
            }
        },
        confirmButton = {
            StackButton("Save", {
                val r = io.github.harshaggarwal18.stackup.core.NumberText.parseDecimal(rpe)?.movePointRight(1)?.toInt()?.takeIf { io.github.harshaggarwal18.stackup.domain.validation.Ranges.isValidRpeX10(it) }
                val i = rir.toIntOrNull()?.takeIf { it in io.github.harshaggarwal18.stackup.domain.validation.Ranges.rir }
                onSave(r, i)
            }, kind = ButtonKind.Primary)
        },
        dismissButton = { StackButton("Cancel", onDismiss, kind = ButtonKind.Quiet) },
    )
}


/** "vs last time: top +2.5 kg · reps +3 · volume +120 kg". Plain differences, no advice. */
@Composable
private fun Comparison(cmp: io.github.harshaggarwal18.stackup.domain.analytics.Analytics.Comparison, tracking: io.github.harshaggarwal18.stackup.data.db.entity.Tracking, settings: Settings) {
    val u = settings.massUnit
    fun signed(v: Long, text: (Long) -> String) = when { v > 0 -> "+" + text(v); v < 0 -> "−" + text(-v); else -> "same" }
    val parts = buildList {
        cmp.topLoadMg?.let { add("top " + signed(it) { v -> Fmt.mass(v, u) + " " + u.symbol }) }
        cmp.repsDiff?.let { add("reps " + signed(it.toLong()) { v -> v.toString() }) }
        cmp.volumeDiffMgReps?.let { add("volume " + signed(it) { v -> Fmt.volume(v, u) }) }
        cmp.durationDiffMs?.let { add("time " + signed(it) { v -> Fmt.duration(v) }) }
        cmp.distanceDiffMm?.let { add("distance " + signed(it) { v -> Fmt.distanceWithUnit(v, Fmt.distanceUnitFor(tracking, settings.distanceUnit)) }) }
    }
    if (parts.isEmpty()) return
    io.github.harshaggarwal18.stackup.ui.components.Muted("vs last time: " + parts.joinToString(" · "), Modifier.padding(top = 6.dp))
}
