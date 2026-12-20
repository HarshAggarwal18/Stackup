package io.github.harshaggarwal18.stackup.ui.train

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import io.github.harshaggarwal18.stackup.ui.components.InitialsButton
import io.github.harshaggarwal18.stackup.ui.library.LibraryScreen
import io.github.harshaggarwal18.stackup.ui.routines.RoutinesPane
import io.github.harshaggarwal18.stackup.ui.theme.StackUpTheme
import io.github.harshaggarwal18.stackup.ui.today.TodayPane
import java.time.LocalDate
import java.time.format.DateTimeFormatter

enum class TrainTab(val label: String) { Today("Today"), Routines("Routines"), Exercises("Exercises") }

/** What the Train tab can open; one object so the nav host wires it once. */
class TrainActions(
    val openSettings: () -> Unit,
    val openWorkout: (String) -> Unit,
    val openSession: (String) -> Unit,
    val openSteps: () -> Unit,
    val openPlan: () -> Unit,
    val openSetup: () -> Unit,
    val openFeatures: () -> Unit,
    val openBody: () -> Unit,
    val editRoutine: (String?) -> Unit,
    val openExercise: (String) -> Unit,
    val newExercise: () -> Unit,
    val openHistory: () -> Unit,
)

/** Header with today's date and the initials button (Settings), then Today / Routines / Exercises. */
@Composable
fun TrainScreen(userName: String, initial: TrainTab, a: TrainActions) {
    val c = StackUpTheme.colors
    var tab by rememberSaveable(initial) { mutableStateOf(initial) }
    Column(Modifier.fillMaxSize().background(c.bg)) {
        Row(
            Modifier.fillMaxWidth().statusBarsPadding().height(64.dp).padding(start = 20.dp, end = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(Modifier.weight(1f)) {
                Text(LocalDate.now().format(DateTimeFormatter.ofPattern("EEEE, d MMMM")), style = StackUpTheme.type.label, color = c.ink2)
                Text("Train", style = StackUpTheme.type.screenTitle.copy(fontSize = androidx.compose.ui.unit.TextUnit(24f, androidx.compose.ui.unit.TextUnitType.Sp)), color = c.ink, modifier = Modifier.semantics { heading() })
            }
            InitialsButton(userName, a.openSettings)
        }
        Row(
            Modifier.fillMaxWidth().padding(horizontal = 16.dp).drawBehind { drawLine(c.line, Offset(0f, size.height), Offset(size.width, size.height), 1.dp.toPx()) }
                .horizontalScroll(androidx.compose.foundation.rememberScrollState()).selectableGroup(),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            TrainTab.entries.forEach { t ->
                val on = t == tab
                Box(
                    Modifier.height(48.dp).selectable(on, role = Role.Tab, onClick = { tab = t })
                        .drawBehind { if (on) drawLine(c.ink, Offset(0f, size.height - 1.dp.toPx()), Offset(size.width, size.height - 1.dp.toPx()), 2.dp.toPx()) }
                        .padding(horizontal = 10.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(t.label, style = StackUpTheme.type.button, color = if (on) c.ink else c.ink2, maxLines = 1, softWrap = false)
                }
            }
        }
        Box(Modifier.weight(1f).fillMaxWidth()) {
            when (tab) {
                TrainTab.Today -> TodayPane(
                    a.openWorkout, a.openSession, onOpenRoutines = { tab = TrainTab.Routines }, a.openSteps, a.openPlan, a.openSetup, a.openFeatures,
                    a.openBody, onNewRoutine = { a.editRoutine(null) },
                )
                TrainTab.Routines -> RoutinesPane(a.editRoutine, a.openWorkout, a.openSetup, a.openPlan, a.openHistory)
                TrainTab.Exercises -> LibraryScreen(pickMode = false, onBack = {}, onOpen = a.openExercise, onCreate = a.newExercise, onPicked = {}, embedded = true)
            }
        }
    }
}
