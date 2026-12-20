package io.github.harshaggarwal18.stackup.ui.body

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Icon
import androidx.compose.ui.draw.clip
import io.github.harshaggarwal18.stackup.ui.common.ClickRow
import io.github.harshaggarwal18.stackup.ui.components.MascotImage
import io.github.harshaggarwal18.stackup.ui.components.StackCard
import io.github.harshaggarwal18.stackup.ui.components.StackIconButton
import io.github.harshaggarwal18.stackup.ui.components.StackIcons
import io.github.harshaggarwal18.stackup.ui.components.StackButton
import io.github.harshaggarwal18.stackup.ui.components.TabHeader
import io.github.harshaggarwal18.stackup.ui.progress.ChartPoint
import io.github.harshaggarwal18.stackup.ui.progress.ColumnBars
import io.github.harshaggarwal18.stackup.ui.progress.LineChart
import io.github.harshaggarwal18.stackup.ui.theme.StackUpTheme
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

/** Average of the entries in the 7 days up to the latest one; null with fewer than two. */
internal fun sevenDayAverage(entries: List<MeasurementEntity>): Long? {
    val latest = entries.maxByOrNull { it.localDate } ?: return null
    val from = LocalDate.parse(latest.localDate).minusDays(6).toString()
    val week = entries.filter { it.localDate >= from }
    return if (week.size < 2) null else week.sumOf { it.valueCanonical } / week.size
}

/** Body: weight (7-day average and chart), progress photos, measurement tiles and steps. One "Log" button for all of it. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun BodyScreen(settings: Settings, onOpenSettings: () -> Unit, onOpenPhotos: () -> Unit, onOpenSteps: () -> Unit) {
    val container = appContainer()
    val repo = container.body
    val all by repo.measurements.collectAsStateWithLifecycle(null)
    val customs by repo.customTypes.collectAsStateWithLifecycle(emptyList())
    val photos by repo.photos.collectAsStateWithLifecycle(emptyList())
    val today = remember { LocalDate.now() }
    val steps by container.steps.observe(today.minusDays(6), today).collectAsStateWithLifecycle(emptyList())
    val c = StackUpTheme.colors
    val scope = rememberCoroutineScope()
    val measures = remember(customs) {
        MeasurementKind.entries.filter { it != MeasurementKind.CUSTOM }.map { Measure(it) } + customs.map { Measure(MeasurementKind.CUSTOM, it) }
    }
    val weightMeasure = measures.first { it.kind == MeasurementKind.BODY_WEIGHT && it.custom == null }
    var selectedKey by rememberSaveable { mutableStateOf<String?>(null) }
    var adding by remember { mutableStateOf<Measure?>(null) }
    var addingCustom by remember { mutableStateOf(false) }
    var deleting by remember { mutableStateOf<Pair<MeasurementEntity, Measure>?>(null) }
    var sheet by remember { mutableStateOf(false) }
    var pickMeasure by remember { mutableStateOf(false) }
    Column(Modifier.fillMaxSize().background(c.bg)) {
        TabHeader("Body", settings.userName, onOpenSettings) {
            StackButton("Log", { sheet = true }, icon = StackIcons.Plus)
        }
        Column(Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(horizontal = 16.dp).padding(top = 4.dp, bottom = 24.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            val weights = all.orEmpty().filter(weightMeasure::matches)
            WeightCard(weights, weightMeasure, settings, onLog = { adding = weightMeasure }, onDelete = { deleting = it to weightMeasure })
            PhotosCard(photos, repo, onOpenPhotos)
            SectionLabel("Measurements")
            val logged = measures.filter { it.kind != MeasurementKind.BODY_WEIGHT && all.orEmpty().any(it::matches) }
            if (logged.isEmpty()) {
                StackCard(Modifier.fillMaxWidth(), onClick = { pickMeasure = true }, onClickLabel = "Add a measurement") {
                    Row(Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Text("Waist, chest, arms and more", style = StackUpTheme.type.bodyStrong, color = c.ink)
                            Muted("Optional. Add one when you like; each gets its own trend.")
                        }
                        Icon(StackIcons.Plus, null, tint = c.ink2)
                    }
                }
            } else {
                logged.chunked(2).forEach { pair ->
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        pair.forEach { m ->
                            val entries = all.orEmpty().filter(m::matches)
                            MeasureTile(m, entries, settings, selected = selectedKey == m.key, onClick = { selectedKey = if (selectedKey == m.key) null else m.key }, modifier = Modifier.weight(1f))
                        }
                        if (pair.size == 1) Box(Modifier.weight(1f))
                    }
                }
                StackButton("Add a measurement", { pickMeasure = true }, Modifier.fillMaxWidth(), icon = StackIcons.Plus)
                logged.firstOrNull { it.key == selectedKey }?.let { m ->
                    MeasureDetail(m, all.orEmpty().filter(m::matches), settings, onAdd = { adding = m }, onDelete = { deleting = it to m },
                        onHide = m.custom?.let { cu -> { scope.launch { repo.archiveCustomType(cu); selectedKey = null } } })
                }
            }
            StepsCard(steps, settings, onOpenSteps)
            Muted("Private, on this phone only. StackUp records what you enter; it does not estimate body fat or judge health.")
        }
    }
    if (sheet) {
        androidx.compose.material3.ModalBottomSheet(onDismissRequest = { sheet = false }, containerColor = c.surface) {
            Column(Modifier.padding(start = 16.dp, end = 16.dp, bottom = 24.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("Log", style = StackUpTheme.type.h2, color = c.ink, modifier = Modifier.padding(bottom = 4.dp))
                SheetRow(StackIcons.Scale, "Weight", "Today or another day") { sheet = false; adding = weightMeasure }
                SheetRow(StackIcons.Tape, "A measurement", "Waist, chest, arms, thighs, calves or your own") { sheet = false; pickMeasure = true }
                SheetRow(StackIcons.Camera, "Progress photo", "Camera or gallery; stays private in the app") { sheet = false; onOpenPhotos() }
            }
        }
    }
    if (pickMeasure) {
        androidx.compose.material3.ModalBottomSheet(onDismissRequest = { pickMeasure = false }, containerColor = c.surface) {
            Column(Modifier.verticalScroll(rememberScrollState()).padding(start = 16.dp, end = 16.dp, bottom = 24.dp)) {
                Text("Which measurement?", style = StackUpTheme.type.h2, color = c.ink, modifier = Modifier.padding(bottom = 8.dp))
                measures.filter { it.kind != MeasurementKind.BODY_WEIGHT }.forEach { m ->
                    ClickRow({ pickMeasure = false; selectedKey = m.key; adding = m }, label = "Log ${m.title}") {
                        Text(m.title, style = StackUpTheme.type.body, color = c.ink, modifier = Modifier.weight(1f))
                        Icon(StackIcons.ChevronRight, null, tint = c.ink2)
                    }
                }
                ClickRow({ pickMeasure = false; addingCustom = true }, label = "New custom measurement") {
                    Icon(StackIcons.Plus, null, tint = c.info)
                    Text("Your own measurement", style = StackUpTheme.type.bodyStrong, color = c.info, modifier = Modifier.padding(start = 10.dp))
                }
            }
        }
    }
    adding?.let { m ->
        AddMeasurementDialog(m, settings, onDismiss = { adding = null }) { value, date, note ->
            scope.launch {
                val ok = repo.addMeasurement(m.kind, m.custom?.id, value, date, note)
                if (ok) adding = null
            }
        }
    }
    if (addingCustom) TextDialog("New measurement", "", { n ->
        addingCustom = false
        scope.launch { repo.addCustomType(n, CustomUnitKind.LENGTH)?.let { selectedKey = it } }
    }, { addingCustom = false }, hint = "e.g. Neck, Forearm", note = "Measured as a length in ${settings.lengthUnit.symbol}.")
    deleting?.let { (m, measure) ->
        ConfirmDialog("Delete this entry?", "${measureText(m, measure, settings)} on ${Fmt.day(m.localDate)}.", "Delete", { scope.launch { repo.deleteMeasurement(m.id) }; deleting = null }, { deleting = null }, destructive = true)
    }
}

@Composable
private fun SheetRow(icon: androidx.compose.ui.graphics.vector.ImageVector, title: String, note: String, onClick: () -> Unit) {
    val c = StackUpTheme.colors
    StackCard(Modifier.fillMaxWidth(), color = c.surface2, onClick = onClick, onClickLabel = "Log $title") {
        Row(Modifier.padding(horizontal = 16.dp, vertical = 14.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp)) {
            Icon(icon, null, tint = c.ink, modifier = Modifier.size(24.dp))
            Column(Modifier.weight(1f)) {
                Text(title, style = StackUpTheme.type.bodyStrong, color = c.ink)
                Muted(note)
            }
        }
    }
}

/** A change written plainly: no green or red, because a body change is not good or bad by itself. */
private fun changeText(latest: MeasurementEntity, first: MeasurementEntity, measure: Measure, s: Settings, locale: Locale): String {
    val d = chartValue(latest, measure, s) - chartValue(first, measure, s)
    val unit = when { measure.isMass -> s.massUnit.symbol; measure.isNumber -> ""; else -> s.lengthUnit.symbol }
    val sign = if (d > 0.05) "+" else if (d < -0.05) "−" else "±"
    return "$sign" + "%.1f %s since %s".format(locale, kotlin.math.abs(d), unit, LocalDate.parse(first.localDate).format(shortDate))
}

@Composable
private fun WeightCard(entries: List<MeasurementEntity>, measure: Measure, s: Settings, onLog: () -> Unit, onDelete: (MeasurementEntity) -> Unit) {
    val c = StackUpTheme.colors
    val locale = androidx.compose.ui.platform.LocalConfiguration.current.locales[0]
    var showAll by rememberSaveable { mutableStateOf(false) }
    StackCard(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(16.dp)) {
            Row(verticalAlignment = Alignment.Bottom) {
                Column(Modifier.weight(1f)) {
                    val avg = sevenDayAverage(entries)
                    Text(if (avg != null) "Weight, 7-day average" else "Weight", style = StackUpTheme.type.label, color = c.ink2)
                    if (entries.isEmpty()) {
                        Text("Not logged yet", style = StackUpTheme.type.h2, color = c.ink, modifier = Modifier.padding(top = 4.dp))
                        Muted("Log it now and then; the chart and average fill in from the second entry.")
                    } else {
                        val value = avg?.let { NumberText.plain(Units.mgToMass(it, s.massUnit), 1) } ?: measureText(entries.first(), measure, s).substringBefore(' ')
                        Row(verticalAlignment = Alignment.Bottom, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            Text(value, style = StackUpTheme.type.numberXl, color = c.ink)
                            Text(s.massUnit.symbol, style = StackUpTheme.type.bodyStrong, color = c.ink2, modifier = Modifier.padding(bottom = 6.dp))
                        }
                        if (entries.size > 1) Muted(changeText(entries.first(), entries.last(), measure, s, locale))
                        else Muted("Logged " + Fmt.day(entries.first().localDate))
                    }
                }
                MascotImage(Mascot.CoachMeasuringTape, 104.dp, decorative = true)
            }
            if (entries.size > 1) {
                val pts = entries.take(90).reversed().map { ChartPoint(LocalDate.parse(it.localDate).format(shortDate), chartValue(it, measure, s)) }
                LineChart(pts, { "%.1f".format(Locale.getDefault(), it) + " " + s.massUnit.symbol }, "Body weight over time", Modifier.padding(top = 8.dp))
            }
            Row(Modifier.fillMaxWidth().padding(top = 8.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                StackButton("Log weight", onLog, Modifier.weight(1f), icon = StackIcons.Plus)
                if (entries.isNotEmpty()) StackButton(if (showAll) "Hide entries" else "Entries", { showAll = !showAll }, Modifier.weight(1f), kind = ButtonKind.Soft)
            }
            if (showAll) EntryList(entries, measure, s, onDelete)
        }
    }
}

@Composable
private fun EntryList(entries: List<MeasurementEntity>, measure: Measure, s: Settings, onDelete: (MeasurementEntity) -> Unit) {
    val c = StackUpTheme.colors
    Column(Modifier.padding(top = 8.dp)) {
        entries.take(60).forEach { m ->
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f).padding(vertical = 8.dp)) {
                    Text(measureText(m, measure, s), style = StackUpTheme.type.bodyStrong, color = c.ink)
                    Muted(Fmt.day(m.localDate) + (m.note?.let { ", $it" } ?: ""))
                }
                StackIconButton(StackIcons.Trash, "Delete entry from ${Fmt.day(m.localDate)}", { onDelete(m) }, tint = c.ink2)
            }
        }
        if (entries.size > 60) Muted("Showing the latest 60.")
    }
}

@Composable
private fun MeasureTile(m: Measure, entries: List<MeasurementEntity>, s: Settings, selected: Boolean, onClick: () -> Unit, modifier: Modifier) {
    val c = StackUpTheme.colors
    val locale = androidx.compose.ui.platform.LocalConfiguration.current.locales[0]
    StackCard(modifier.then(if (selected) Modifier.border(1.dp, c.ink2, io.github.harshaggarwal18.stackup.ui.theme.Dimens.cardShape) else Modifier), onClick = onClick, onClickLabel = if (selected) "Close ${m.title}" else "Open ${m.title}") {
        Column(Modifier.padding(horizontal = 14.dp, vertical = 12.dp)) {
            Text(m.title, style = StackUpTheme.type.label, color = c.ink2)
            val latest = entries.first()
            val parts = measureText(latest, m, s).split(' ')
            Row(verticalAlignment = Alignment.Bottom, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(parts.first(), style = StackUpTheme.type.numberL, color = c.ink)
                if (parts.size > 1) Text(parts.drop(1).joinToString(" "), style = StackUpTheme.type.label, color = c.ink2, modifier = Modifier.padding(bottom = 3.dp))
            }
            Text(if (entries.size > 1) changeText(latest, entries.last(), m, s, locale) else Fmt.day(latest.localDate), style = StackUpTheme.type.label, color = c.ink2, maxLines = 1)
        }
    }
}

@Composable
private fun MeasureDetail(m: Measure, entries: List<MeasurementEntity>, s: Settings, onAdd: () -> Unit, onDelete: (MeasurementEntity) -> Unit, onHide: (() -> Unit)?) {
    val c = StackUpTheme.colors
    StackCard(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(16.dp)) {
            Text(m.title, style = StackUpTheme.type.h3, color = c.ink)
            if (entries.size > 1) {
                val pts = entries.take(90).reversed().map { ChartPoint(LocalDate.parse(it.localDate).format(shortDate), chartValue(it, m, s)) }
                LineChart(pts, { "%.1f".format(Locale.getDefault(), it) }, "${m.title} over time", Modifier.padding(top = 8.dp))
            }
            StackButton("Log ${m.title.lowercase()}", onAdd, Modifier.fillMaxWidth().padding(top = 8.dp), icon = StackIcons.Plus)
            EntryList(entries, m, s, onDelete)
            if (onHide != null) StackButton("Hide “${m.title}”", onHide, Modifier.fillMaxWidth(), kind = ButtonKind.Quiet)
        }
    }
}

@Composable
private fun PhotosCard(photos: List<io.github.harshaggarwal18.stackup.data.db.entity.ProgressPhotoEntity>, repo: BodyRepository, onOpen: () -> Unit) {
    val c = StackUpTheme.colors
    StackCard(Modifier.fillMaxWidth(), onClick = onOpen, onClickLabel = "Open progress photos") {
        Column(Modifier.padding(16.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("Progress photos", style = StackUpTheme.type.h3, color = c.ink, modifier = Modifier.weight(1f))
                if (photos.isNotEmpty()) Text("${photos.size}", style = StackUpTheme.type.numberS, color = c.ink2)
                Icon(StackIcons.ChevronRight, null, tint = c.ink2)
            }
            if (photos.isEmpty()) {
                Muted("Take or pick one to compare later. They stay in StackUp on this phone and are never uploaded.", Modifier.padding(top = 4.dp))
            } else {
                // Oldest and newest side by side: the comparison people actually want.
                val pair = if (photos.size >= 2) listOf(photos.last(), photos.first()) else listOf(photos.first())
                Row(Modifier.fillMaxWidth().padding(top = 10.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    pair.forEach { p ->
                        Column(Modifier.weight(1f)) {
                            val bmp = rememberFileBitmap(repo.photoFile(p), 600)
                            Box(Modifier.fillMaxWidth().aspectRatio(0.75f).clip(androidx.compose.foundation.shape.RoundedCornerShape(12.dp)).background(c.surface2)) {
                                if (bmp != null) androidx.compose.foundation.Image(bmp, "Progress photo from ${Fmt.day(p.localDate)}", Modifier.fillMaxSize(), contentScale = androidx.compose.ui.layout.ContentScale.Crop)
                            }
                            Text(Fmt.day(p.localDate), style = StackUpTheme.type.label, color = c.ink2, modifier = Modifier.padding(top = 4.dp))
                        }
                    }
                    if (pair.size == 1) Box(Modifier.weight(1f))
                }
                Muted("Private: stored only in StackUp on this phone.", Modifier.padding(top = 6.dp))
            }
        }
    }
}

@Composable
private fun StepsCard(days: List<io.github.harshaggarwal18.stackup.data.db.entity.StepDayEntity>, s: Settings, onOpen: () -> Unit) {
    val c = StackUpTheme.colors
    val today = LocalDate.now()
    val byDay = days.associateBy { it.localDate }
    StackCard(Modifier.fillMaxWidth(), onClick = onOpen, onClickLabel = "Open steps") {
        Column(Modifier.padding(16.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text("Steps", style = StackUpTheme.type.label, color = c.ink2)
                    val t = byDay[today.toString()]
                    if (t != null) {
                        Row(verticalAlignment = Alignment.Bottom, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            Text(io.github.harshaggarwal18.stackup.ui.steps.stepsText(t.steps), style = StackUpTheme.type.numberL, color = c.ink)
                            Text(if (s.stepGoal > 0) "of " + io.github.harshaggarwal18.stackup.ui.steps.stepsText(s.stepGoal.toLong()) else "today", style = StackUpTheme.type.label, color = c.ink2, modifier = Modifier.padding(bottom = 3.dp))
                        }
                    } else {
                        Text("Connect Health Connect", style = StackUpTheme.type.bodyStrong, color = c.ink)
                        Muted("Daily totals from Samsung Health or other apps that share steps.")
                    }
                }
                Icon(StackIcons.ChevronRight, null, tint = c.ink2)
            }
            if (days.isNotEmpty()) {
                val week = (6 downTo 0).map { today.minusDays(it.toLong()) }
                ColumnBars(
                    week.map { it.dayOfWeek.getDisplayName(java.time.format.TextStyle.NARROW, androidx.compose.ui.platform.LocalConfiguration.current.locales[0]) },
                    week.map { byDay[it.toString()]?.steps },
                    "Steps for the last 7 days", Modifier.padding(top = 10.dp), goal = s.stepGoal.takeIf { it > 0 }?.toLong(),
                )
            }
        }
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
