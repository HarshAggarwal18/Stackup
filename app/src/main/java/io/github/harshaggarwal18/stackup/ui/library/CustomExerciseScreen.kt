package io.github.harshaggarwal18.stackup.ui.library

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import io.github.harshaggarwal18.stackup.data.db.entity.LoadConvention
import io.github.harshaggarwal18.stackup.data.db.entity.Muscle
import io.github.harshaggarwal18.stackup.data.db.entity.Tracking
import io.github.harshaggarwal18.stackup.data.repo.CustomExerciseInput
import io.github.harshaggarwal18.stackup.ui.common.Labels
import io.github.harshaggarwal18.stackup.ui.common.SectionLabel
import io.github.harshaggarwal18.stackup.ui.common.StackField
import io.github.harshaggarwal18.stackup.ui.common.ToggleChip
import io.github.harshaggarwal18.stackup.ui.common.TopBar
import io.github.harshaggarwal18.stackup.ui.common.appContainer
import io.github.harshaggarwal18.stackup.ui.components.ButtonKind
import io.github.harshaggarwal18.stackup.ui.components.Muted
import io.github.harshaggarwal18.stackup.ui.components.StackButton
import io.github.harshaggarwal18.stackup.ui.theme.StackUpTheme
import kotlinx.coroutines.launch

private val trackingChoices = listOf(Tracking.WEIGHT_REPS, Tracking.BODYWEIGHT_REPS, Tracking.ASSISTED_REPS, Tracking.DURATION, Tracking.DISTANCE_DURATION, Tracking.DISTANCE, Tracking.REPS_ONLY)

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun CustomExerciseScreen(onBack: () -> Unit, onCreated: (String) -> Unit) {
    val c = StackUpTheme.colors
    val container = appContainer()
    val scope = rememberCoroutineScope()
    var name by rememberSaveable { mutableStateOf("") }
    var tracking by rememberSaveable { mutableStateOf(Tracking.WEIGHT_REPS) }
    var equipment by rememberSaveable { mutableStateOf("barbell") }
    var perHand by rememberSaveable { mutableStateOf(false) }
    var primary by rememberSaveable { mutableStateOf(listOf<Muscle>()) }
    var secondary by rememberSaveable { mutableStateOf(listOf<Muscle>()) }
    var error by rememberSaveable { mutableStateOf<String?>(null) }
    Column(Modifier.fillMaxSize().background(c.bg).imePadding()) {
        TopBar("New exercise", onBack, backLabel = "Cancel")
        Column(Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(horizontal = 16.dp)) {
            StackField(name, { name = it.take(80); error = null }, Modifier.fillMaxWidth(), hint = "Name, e.g. Landmine row", label = "Exercise name", error = error != null)
            error?.let { Text(it, Modifier.padding(top = 6.dp), style = StackUpTheme.type.small, color = c.coralD) }
            SectionLabel("What you log")
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                trackingChoices.forEach { t -> ToggleChip(Labels.tracking(t), tracking == t, { tracking = t }) }
            }
            SectionLabel("Equipment")
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Labels.equipment.forEach { (k, l) -> ToggleChip(l, equipment == k, { equipment = k }) }
            }
            if (tracking == Tracking.WEIGHT_REPS && (equipment == "dumbbell" || equipment == "kettlebell")) {
                SectionLabel("Weight you type")
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    ToggleChip("Total", !perHand, { perHand = false })
                    ToggleChip("Per dumbbell, both hands", perHand, { perHand = true })
                }
            }
            SectionLabel("Main muscles")
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Muscle.entries.forEach { m -> ToggleChip(Labels.muscle(m), m in primary, { primary = if (m in primary) primary - m else primary + m; secondary = secondary - m }) }
            }
            SectionLabel("Also works (optional)")
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Muscle.entries.filter { it !in primary }.forEach { m -> ToggleChip(Labels.muscle(m), m in secondary, { secondary = if (m in secondary) secondary - m else secondary + m }) }
            }
            Muted("Main muscles decide where this exercise's sets count in your weekly muscle chart.", Modifier.padding(vertical = 12.dp))
        }
        StackButton(
            "Save exercise",
            {
                if (name.isBlank()) { error = "Give it a name"; return@StackButton }
                val load = when (tracking) {
                    Tracking.WEIGHT_REPS -> if (perHand) LoadConvention.PER_IMPLEMENT else LoadConvention.TOTAL
                    Tracking.BODYWEIGHT_REPS, Tracking.DURATION -> LoadConvention.BODYWEIGHT_PLUS
                    Tracking.ASSISTED_REPS -> LoadConvention.ASSISTED
                    else -> LoadConvention.NONE
                }
                scope.launch {
                    val id = container.exercises.createCustom(CustomExerciseInput(name, "custom", equipment, tracking, load, if (perHand) 2 else 1, primary, secondary))
                    onCreated(id)
                }
            },
            Modifier.fillMaxWidth().navigationBarsPadding().padding(16.dp), kind = ButtonKind.Primary, large = true,
        )
    }
}
