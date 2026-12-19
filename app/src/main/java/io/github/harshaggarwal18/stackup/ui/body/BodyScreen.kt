package io.github.harshaggarwal18.stackup.ui.body

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Text
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.github.harshaggarwal18.stackup.core.LengthUnit
import io.github.harshaggarwal18.stackup.core.MassUnit
import io.github.harshaggarwal18.stackup.core.NumberText
import io.github.harshaggarwal18.stackup.core.Units
import io.github.harshaggarwal18.stackup.data.db.entity.CustomMeasurementTypeEntity
import io.github.harshaggarwal18.stackup.data.db.entity.CustomUnitKind
import io.github.harshaggarwal18.stackup.data.db.entity.EnteredUnit
import io.github.harshaggarwal18.stackup.data.db.entity.MeasurementEntity
import io.github.harshaggarwal18.stackup.data.db.entity.MeasurementKind
import io.github.harshaggarwal18.stackup.data.prefs.Settings
import io.github.harshaggarwal18.stackup.data.repo.BodyRepository
import io.github.harshaggarwal18.stackup.ui.common.ConfirmDialog
import io.github.harshaggarwal18.stackup.ui.common.Fmt
import io.github.harshaggarwal18.stackup.ui.common.SectionLabel
import io.github.harshaggarwal18.stackup.ui.common.StackField
import io.github.harshaggarwal18.stackup.ui.common.TextDialog
import io.github.harshaggarwal18.stackup.ui.common.ToggleChip
import io.github.harshaggarwal18.stackup.ui.common.TopBar
import io.github.harshaggarwal18.stackup.ui.common.appContainer
import io.github.harshaggarwal18.stackup.ui.components.ButtonKind
import io.github.harshaggarwal18.stackup.ui.components.EmptyState
import io.github.harshaggarwal18.stackup.ui.components.Mascot
import io.github.harshaggarwal18.stackup.ui.components.Muted
import io.github.harshaggarwal18.stackup.ui.components.Segmented
import io.github.harshaggarwal18.stackup.ui.components.StackButton
import io.github.harshaggarwal18.stackup.ui.components.StackCard
import io.github.harshaggarwal18.stackup.ui.components.StackIconButton
import io.github.harshaggarwal18.stackup.ui.components.StackIcons
import io.github.harshaggarwal18.stackup.ui.progress.ChartPoint
import io.github.harshaggarwal18.stackup.ui.progress.LineChart
import io.github.harshaggarwal18.stackup.ui.theme.StackUpTheme
import kotlinx.coroutines.launch
import java.math.BigDecimal
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneOffset
import java.time.format.DateTimeFormatter
import java.util.Locale

/** One thing to track: a built-in kind or a custom measurement. */
data class Measure(val kind: MeasurementKind, val custom: CustomMeasurementTypeEntity? = null) {
    val key get() = custom?.id ?: kind.name
    val title get() = custom?.name ?: when (kind) {
        MeasurementKind.BODY_WEIGHT -> "Weight"; MeasurementKind.WAIST -> "Waist"; MeasurementKind.CHEST -> "Chest"
        MeasurementKind.HIPS -> "Hips"; MeasurementKind.ARM_L -> "Left arm"; MeasurementKind.ARM_R -> "Right arm"
        MeasurementKind.THIGH_L -> "Left thigh"; MeasurementKind.THIGH_R -> "Right thigh"; MeasurementKind.CALF_L -> "Left calf"
        MeasurementKind.CALF_R -> "Right calf"; MeasurementKind.CUSTOM -> "Custom"
    }
    val isMass get() = kind == MeasurementKind.BODY_WEIGHT
    val isNumber get() = custom?.unitKind == CustomUnitKind.NUMBER
    fun matches(m: MeasurementEntity) = if (custom != null) m.customTypeId == custom.id else m.kind == kind && m.customTypeId == null
}

/** Text for a stored value in the person's unit, showing exactly what was typed when the unit matches. */
fun measureText(m: MeasurementEntity, measure: Measure, s: Settings): String = when {
    measure.isMass -> {
        val entered = if (m.enteredX100 != null && m.enteredUnit == Fmt.massUnit(s.massUnit)) NumberText.plain(BigDecimal.valueOf(m.enteredX100, 2)) else NumberText.plain(Units.mgToMass(m.valueCanonical, s.massUnit), 1)
        "$entered ${s.massUnit.symbol}"
    }
    measure.isNumber -> NumberText.plain(BigDecimal.valueOf(m.valueCanonical, 2))
    else -> {
        val want = if (s.lengthUnit == LengthUnit.CM) EnteredUnit.CM else EnteredUnit.IN
        val v = if (m.enteredX100 != null && m.enteredUnit == want) NumberText.plain(BigDecimal.valueOf(m.enteredX100, 2)) else NumberText.plain(Units.umToLength(m.valueCanonical, s.lengthUnit), 1)
        "$v ${s.lengthUnit.symbol}"
    }
}

private fun chartValue(m: MeasurementEntity, measure: Measure, s: Settings): Double = when {
    measure.isMass -> Units.mgToMass(m.valueCanonical, s.massUnit).toDouble()
    measure.isNumber -> m.valueCanonical / 100.0
    else -> Units.umToLength(m.valueCanonical, s.lengthUnit).toDouble()
}

private val shortDate = DateTimeFormatter.ofPattern("d MMM", Locale.getDefault())

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun BodyScreen(settings: Settings, onBack: () -> Unit) {
    val container = appContainer()
    val repo = container.body
    val all by repo.measurements.collectAsStateWithLifecycle(null)
    val customs by repo.customTypes.collectAsStateWithLifecycle(emptyList())
    val c = StackUpTheme.colors
    val scope = rememberCoroutineScope()
    val measures = remember(customs) {
        MeasurementKind.entries.filter { it != MeasurementKind.CUSTOM }.map { Measure(it) } + customs.map { Measure(MeasurementKind.CUSTOM, it) }
    }
    var selectedKey by rememberSaveable { mutableStateOf(MeasurementKind.BODY_WEIGHT.name) }
    val measure = measures.firstOrNull { it.key == selectedKey } ?: measures.first()
    var adding by remember { mutableStateOf(false) }
    var addingCustom by remember { mutableStateOf(false) }
    var deleting by remember { mutableStateOf<MeasurementEntity?>(null) }
    Column(Modifier.fillMaxSize().background(c.bg)) {
        TopBar("Body", onBack)
        Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                measures.forEach { m -> ToggleChip(m.title, m.key == measure.key, { selectedKey = m.key }) }
                ToggleChip("+ Custom", false, { addingCustom = true })
            }
            val entries = all.orEmpty().filter(measure::matches)
            StackButton("Add ${measure.title.lowercase()}", { adding = true }, Modifier.fillMaxWidth(), kind = ButtonKind.Primary, icon = StackIcons.Plus)
            if (all != null && entries.isEmpty()) {
                EmptyState(Mascot.CoachMeasuringTape, "No ${measure.title.lowercase()} yet", "Add an entry and a trend chart appears from the second one.")
            } else if (entries.isNotEmpty()) {
                StackCard(Modifier.fillMaxWidth()) {
                    Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        val latest = entries.first()
                        Text(measureText(latest, measure, settings), style = StackUpTheme.type.numberL, color = c.ink)
                        Muted("Latest · " + Fmt.day(latest.localDate))
                        if (entries.size > 1) {
                            val first = entries.last()
                            val d = chartValue(latest, measure, settings) - chartValue(first, measure, settings)
                            val unit = when { measure.isMass -> settings.massUnit.symbol; measure.isNumber -> ""; else -> settings.lengthUnit.symbol }
                            Muted("Change since ${Fmt.day(first.localDate)}: " + (if (d >= 0) "+" else "−") + "%.1f %s".format(androidx.compose.ui.platform.LocalConfiguration.current.locales[0], kotlin.math.abs(d), unit))
                        }
                        val pts = entries.take(90).reversed().map { ChartPoint(LocalDate.parse(it.localDate).format(shortDate), chartValue(it, measure, settings)) }
                        LineChart(pts, { "%.1f".format(Locale.getDefault(), it) }, "${measure.title} over time")
                    }
                }
                SectionLabel("Entries")
                StackCard(Modifier.fillMaxWidth()) {
                    Column {
                        entries.forEach { m ->
                            Row(Modifier.fillMaxWidth().padding(start = 14.dp), verticalAlignment = Alignment.CenterVertically) {
                                Column(Modifier.weight(1f).padding(vertical = 10.dp)) {
                                    Text(measureText(m, measure, settings), style = StackUpTheme.type.bodyStrong, color = c.ink)
                                    Muted(Fmt.day(m.localDate) + (m.note?.let { " · $it" } ?: ""))
                                }
                                StackIconButton(StackIcons.Trash, "Delete entry from ${Fmt.day(m.localDate)}", { deleting = m })
                            }
                        }
                    }
                }
            }
            if (measure.custom != null) StackButton("Hide “${measure.title}”", { scope.launch { repo.archiveCustomType(measure.custom); selectedKey = MeasurementKind.BODY_WEIGHT.name } }, Modifier.fillMaxWidth(), kind = ButtonKind.Quiet)
            Muted("Private, on this phone only. StackUp records what you enter; it does not estimate body fat or judge health.")
        }
    }
    if (adding) AddMeasurementDialog(measure, settings, onDismiss = { adding = false }) { value, date, note ->
        scope.launch {
            val ok = repo.addMeasurement(measure.kind, measure.custom?.id, value, date, note)
            if (ok) adding = false
        }
    }
    if (addingCustom) TextDialog("New measurement", "", { n ->
        addingCustom = false
        scope.launch { repo.addCustomType(n, CustomUnitKind.LENGTH)?.let { selectedKey = it } }
    }, { addingCustom = false }, hint = "e.g. Neck, Forearm", note = "Measured as a length in ${settings.lengthUnit.symbol}.")
    deleting?.let { m ->
        ConfirmDialog("Delete this entry?", "${measureText(m, measure, settings)} on ${Fmt.day(m.localDate)}.", "Delete", { scope.launch { repo.deleteMeasurement(m.id) }; deleting = null }, { deleting = null }, destructive = true)
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun AddMeasurementDialog(measure: Measure, settings: Settings, onDismiss: () -> Unit, onSave: (BodyRepository.Value, LocalDate, String?) -> Unit) {
    val c = StackUpTheme.colors
    var text by rememberSaveable { mutableStateOf("") }
    var note by rememberSaveable { mutableStateOf("") }
    var massUnit by rememberSaveable { mutableStateOf(settings.massUnit) }
    var lengthUnit by rememberSaveable { mutableStateOf(settings.lengthUnit) }
    var dateText by rememberSaveable { mutableStateOf(LocalDate.now().toString()) }
    var picking by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }
    val date = LocalDate.parse(dateText)
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = c.surface,
        title = { Text("Add ${measure.title.lowercase()}", style = StackUpTheme.type.h2, color = c.ink) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                StackField(text, { text = it.take(8); error = null }, Modifier.fillMaxWidth(), hint = "0.0", label = measure.title, keyboard = KeyboardType.Decimal, style = StackUpTheme.type.field, error = error != null)
                when {
                    measure.isMass -> Segmented(MassUnit.entries, massUnit, { it.symbol }, { massUnit = it })
                    !measure.isNumber -> Segmented(LengthUnit.entries, lengthUnit, { it.symbol }, { lengthUnit = it })
                }
                StackButton("Date: " + Fmt.day(dateText), { picking = true }, Modifier.fillMaxWidth(), kind = ButtonKind.Soft, icon = StackIcons.Calendar)
                StackField(note, { note = it.take(200) }, Modifier.fillMaxWidth(), hint = "Note (optional)", label = "Note")
                error?.let { Text(it, style = StackUpTheme.type.small, color = c.coralD) }
            }
        },
        confirmButton = {
            StackButton("Save", {
                val v = NumberText.parseDecimal(text)
                if (v == null || v <= BigDecimal.ZERO) { error = "Enter a number."; return@StackButton }
                val value = when {
                    measure.isMass -> BodyRepository.Value.Mass(v, massUnit)
                    measure.isNumber -> BodyRepository.Value.Number(v)
                    else -> BodyRepository.Value.Length(v, lengthUnit)
                }
                error = if (measure.isMass) "Use a value between 20 and 400 kg (44–880 lb)." else "Use a value between 1 and 300 cm (0.4–118 in)."
                onSave(value, date, note)
            }, kind = ButtonKind.Primary)
        },
        dismissButton = { StackButton("Cancel", onDismiss, kind = ButtonKind.Quiet) },
    )
    if (picking) {
        val state = rememberDatePickerState(
            initialSelectedDateMillis = date.atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli(),
            selectableDates = object : androidx.compose.material3.SelectableDates {
                override fun isSelectableDate(utcTimeMillis: Long) = utcTimeMillis <= LocalDate.now().atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli()
            },
        )
        DatePickerDialog(
            onDismissRequest = { picking = false },
            confirmButton = {
                StackButton("OK", {
                    state.selectedDateMillis?.let { dateText = Instant.ofEpochMilli(it).atZone(ZoneOffset.UTC).toLocalDate().toString() }
                    picking = false
                }, kind = ButtonKind.Primary)
            },
            dismissButton = { StackButton("Cancel", { picking = false }, kind = ButtonKind.Quiet) },
        ) { DatePicker(state) }
    }
}
