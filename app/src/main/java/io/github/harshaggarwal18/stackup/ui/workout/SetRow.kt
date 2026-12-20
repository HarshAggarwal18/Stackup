package io.github.harshaggarwal18.stackup.ui.workout

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.selection.toggleable
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import io.github.harshaggarwal18.stackup.core.DistanceUnit
import io.github.harshaggarwal18.stackup.core.EnteredMass
import io.github.harshaggarwal18.stackup.core.MassUnit
import io.github.harshaggarwal18.stackup.core.NumberText
import io.github.harshaggarwal18.stackup.data.db.entity.SessionSetEntity
import io.github.harshaggarwal18.stackup.data.db.entity.SetType
import io.github.harshaggarwal18.stackup.domain.validation.Ranges
import io.github.harshaggarwal18.stackup.domain.workout.Field
import io.github.harshaggarwal18.stackup.domain.workout.SetMath
import io.github.harshaggarwal18.stackup.ui.common.Fmt
import io.github.harshaggarwal18.stackup.ui.common.StackField
import io.github.harshaggarwal18.stackup.ui.components.StackIcons
import io.github.harshaggarwal18.stackup.ui.theme.Dimens
import io.github.harshaggarwal18.stackup.ui.theme.StackUpTheme
import io.github.harshaggarwal18.stackup.ui.components.Tag
import io.github.harshaggarwal18.stackup.ui.components.TagTone

/** Column header for a card's set rows. */
@Composable
fun SetHeader(fields: List<Field>, mass: MassUnit, dist: DistanceUnit, load: io.github.harshaggarwal18.stackup.data.db.entity.LoadConvention) {
    val c = StackUpTheme.colors
    Row(Modifier.fillMaxWidth().padding(top = 8.dp, bottom = 2.dp), verticalAlignment = Alignment.CenterVertically) {
        H("Set", Modifier.width(40.dp))
        H("Last time", Modifier.weight(1f))
        fields.forEach { f -> H(fieldLabel(f, mass, dist, load), Modifier.width(fieldWidth(fields)), TextAlign.Center) }
        Box(Modifier.width(52.dp), contentAlignment = Alignment.Center) { Text("Done", style = StackUpTheme.type.label, color = c.ink2) }
    }
}

@Composable
private fun H(t: String, m: Modifier, align: TextAlign = TextAlign.Start) =
    Text(t, m, style = StackUpTheme.type.label, color = StackUpTheme.colors.ink2, textAlign = align, maxLines = 1)

private fun fieldWidth(fields: List<Field>) = if (fields.size == 1) 96.dp else 72.dp

private fun fieldLabel(f: Field, mass: MassUnit, dist: DistanceUnit, load: io.github.harshaggarwal18.stackup.data.db.entity.LoadConvention) = when (f) {
    Field.LOAD -> (if (load == io.github.harshaggarwal18.stackup.data.db.entity.LoadConvention.BODYWEIGHT_PLUS) "+" else "") + mass.symbol
    Field.ASSIST -> "−" + mass.symbol
    Field.REPS -> "Reps"
    Field.DURATION -> "Time"
    Field.DISTANCE -> Fmt.distanceSymbol(dist)
}

@Composable
fun SetRow(
    row: SetRowUi,
    card: ExerciseCardUi,
    fields: List<Field>,
    mass: MassUnit,
    dist: DistanceUnit,
    onEdit: ((SessionSetEntity) -> SessionSetEntity) -> Unit,
    onToggle: () -> Unit,
    onUseLast: () -> Unit,
    onType: (SetType) -> Unit,
    onEffort: () -> Unit,
    onDuplicate: () -> Unit,
    onDelete: () -> Unit,
    onLogNext: (() -> Unit)? = null,
    settings: io.github.harshaggarwal18.stackup.data.prefs.Settings? = null,
) {
    val c = StackUpTheme.colors
    val s = row.set
    val tracking = card.se.trackingSnapshot
    val bg = if (s.completed) c.surface2 else androidx.compose.ui.graphics.Color.Transparent
    Row(
        Modifier.fillMaxWidth().clip(Dimens.fieldShape).background(bg).padding(vertical = 3.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        var menu by remember { mutableStateOf(false) }
        Box(Modifier.width(40.dp)) {
            val label = Fmt.setBadge(s.setType, row.number)
            Box(
                Modifier.size(34.dp, 44.dp).clip(Dimens.fieldShape).background(typeColor(s.setType)).clickable(onClickLabel = "Set options") { menu = true }
                    .semantics { contentDescription = "${Fmt.setTypeName(s.setType)} ${row.number}, options" },
                contentAlignment = Alignment.Center,
            ) { Text(label, style = StackUpTheme.type.bodyStrong, color = typeInk(s.setType)) }
            DropdownMenu(menu, { menu = false }, containerColor = c.surface2) {
                if (onLogNext != null && !s.completed) DropdownMenuItem(text = { Text("Log this set next", style = StackUpTheme.type.body) }, onClick = { onLogNext(); menu = false })
                SetType.entries.forEach { t -> DropdownMenuItem(text = { Text(Fmt.setTypeName(t) + if (t == s.setType) "  ✓" else "", style = StackUpTheme.type.body) }, onClick = { onType(t); menu = false }) }
                DropdownMenuItem(text = { Text("Effort (RPE / RIR)…", style = StackUpTheme.type.body) }, onClick = { onEffort(); menu = false })
                DropdownMenuItem(text = { Text("Duplicate set", style = StackUpTheme.type.body) }, onClick = { onDuplicate(); menu = false })
                DropdownMenuItem(text = { Text("Delete set", style = StackUpTheme.type.body, color = c.less) }, onClick = { onDelete(); menu = false })
            }
        }
        Column(
            Modifier.weight(1f).heightIn(min = 44.dp).clickable(enabled = row.last != null, onClickLabel = "Use last time's values", onClick = onUseLast).padding(end = 4.dp),
            verticalArrangement = androidx.compose.foundation.layout.Arrangement.Center,
        ) {
            val change = if (s.completed) io.github.harshaggarwal18.stackup.domain.workout.SetChange.of(s, row.last) else null
            if (change != null && settings != null) {
                Tag(
                    changeText(change, settings, dist),
                    tone = when {
                        change == io.github.harshaggarwal18.stackup.domain.workout.SetChange.Same -> TagTone.Neutral
                        change.better == true -> TagTone.Up
                        else -> TagTone.Down
                    },
                )
            } else {
                Text(row.last?.let { Fmt.setSummary(it, tracking, mass, dist) } ?: "First time", style = StackUpTheme.type.small, color = if (row.last != null) c.info else c.ink3, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
            targetText(s, tracking, mass, dist)?.let { Text("Goal $it", style = StackUpTheme.type.small, color = c.ink2, maxLines = 1, overflow = TextOverflow.Ellipsis) }
            effortText(s)?.let { Text(it, style = StackUpTheme.type.small, color = c.ink2, maxLines = 1) }
        }
        fields.forEach { f ->
            ValueField(f, s, row.hint, mass, dist, Modifier.width(fieldWidth(fields)).padding(horizontal = 3.dp), onEdit)
        }
        Box(Modifier.width(52.dp), contentAlignment = Alignment.Center) {
            Box(
                Modifier.size(44.dp).clip(Dimens.fieldShape).background(if (s.completed) c.action else c.surface2)
                    .toggleable(s.completed, role = Role.Checkbox, onValueChange = { onToggle() })
                    .semantics { contentDescription = if (s.completed) "Set done" else "Mark set done" },
                contentAlignment = Alignment.Center,
            ) { Icon(StackIcons.Check, null, Modifier.size(24.dp), tint = if (s.completed) c.onAction else c.ink3) }
        }
    }
}

@Composable
private fun typeColor(t: SetType) = when (t) {
    SetType.NORMAL -> StackUpTheme.colors.surface3
    SetType.WARMUP -> StackUpTheme.colors.infoTint
    SetType.DROP -> StackUpTheme.colors.lessTint
    SetType.FAILURE -> StackUpTheme.colors.less
}

@Composable
private fun typeInk(t: SetType) = when (t) {
    SetType.NORMAL -> StackUpTheme.colors.ink
    SetType.WARMUP -> StackUpTheme.colors.info
    SetType.DROP -> StackUpTheme.colors.less
    SetType.FAILURE -> StackUpTheme.colors.onAction
}

private fun targetText(s: SessionSetEntity, tracking: io.github.harshaggarwal18.stackup.data.db.entity.Tracking, mass: MassUnit, dist: DistanceUnit): String? {
    val t = s.target
    val reps = when {
        t.repsMin != null && t.repsMax != null && t.repsMin != t.repsMax -> "${t.repsMin}–${t.repsMax}"
        else -> (t.repsMin ?: t.repsMax)?.toString()
    }
    val parts = listOfNotNull(
        t.loadMg?.let { Fmt.mass(it, mass) + " ${mass.symbol}" }, reps?.let { "$it reps" },
        t.durationMs?.let { Fmt.duration(it) }, t.distanceMm?.let { Fmt.distance(it, Fmt.distanceUnitFor(tracking, dist)) + " " + Fmt.distanceSymbol(Fmt.distanceUnitFor(tracking, dist)) },
    )
    return parts.takeIf { it.isNotEmpty() }?.joinToString(", ")
}

private fun effortText(s: SessionSetEntity): String? = listOfNotNull(
    s.rpeX10?.let { "RPE " + NumberText.plain(java.math.BigDecimal.valueOf(it.toLong(), 1)) }, s.rir?.let { "RIR $it" },
).takeIf { it.isNotEmpty() }?.joinToString(", ")

/** One editable value. Keeps what the person types (e.g. "62.") and saves the parsed value immediately. */
@Composable
private fun ValueField(
    f: Field, s: SessionSetEntity, hint: SessionSetEntity?, mass: MassUnit, dist: DistanceUnit, modifier: Modifier,
    onEdit: ((SessionSetEntity) -> SessionSetEntity) -> Unit,
) {
    val stored: Long? = when (f) { Field.LOAD -> s.loadMg; Field.ASSIST -> s.assistMg; Field.REPS -> s.reps?.toLong(); Field.DURATION -> s.durationMs; Field.DISTANCE -> s.distanceMm }
    val du = if (s.distanceMm != null || hint?.distanceMm != null) dist else dist
    fun show(set: SessionSetEntity?): String = when (f) {
        Field.LOAD -> Fmt.mass(set?.loadMg, mass, set)
        Field.ASSIST -> Fmt.mass(set?.assistMg, mass, set)
        Field.REPS -> set?.reps?.toString() ?: ""
        Field.DURATION -> Fmt.duration(set?.durationMs)
        Field.DISTANCE -> Fmt.distance(set?.distanceMm, du)
    }
    fun parse(text: String): Long? = when (f) {
        Field.LOAD, Field.ASSIST -> NumberText.parseDecimal(text)?.let { EnteredMass.of(it, mass).milligrams }?.takeIf { it in Ranges.loadMg }
        Field.REPS -> NumberText.parseWhole(text, 1000)?.toLong()
        Field.DURATION -> Fmt.parseDuration(text)
        Field.DISTANCE -> Fmt.parseDistance(text, du)
    }
    var text by remember(s.id, f) { mutableStateOf(show(s)) }
    LaunchedEffect(stored) { if (parse(text) != stored) text = show(s) }
    val bad = text.isNotEmpty() && parse(text) == null
    StackField(
        text,
        { new ->
            text = new
            val v = parse(new)
            if (new.isEmpty() || v != null) onEdit { set -> apply(set, f, v, new, mass) }
        },
        modifier,
        hint = show(hint),
        label = f.name.lowercase(),
        keyboard = when (f) { Field.REPS -> KeyboardType.Number; Field.DURATION -> KeyboardType.Phone; else -> KeyboardType.Decimal },
        style = StackUpTheme.type.field,
        align = TextAlign.Center,
        error = bad,
        background = if (s.completed) StackUpTheme.colors.surface else null,
    )
}

private fun apply(set: SessionSetEntity, f: Field, v: Long?, raw: String, mass: MassUnit): SessionSetEntity = when (f) {
    Field.LOAD, Field.ASSIST -> {
        val entered = NumberText.parseDecimal(raw)?.let { EnteredMass.of(it, mass) }
        val base = set.copy(enteredUnit = entered?.let { Fmt.massUnit(mass) }, enteredX100 = entered?.x100)
        if (f == Field.LOAD) base.copy(loadMg = v) else base.copy(assistMg = v)
    }
    Field.REPS -> set.copy(reps = v?.toInt())
    Field.DURATION -> set.copy(durationMs = v)
    Field.DISTANCE -> set.copy(distanceMm = v)
}

/** Fields shown for an exercise, from its saved snapshot. */
fun fieldsFor(card: ExerciseCardUi) = SetMath.fields(card.se.trackingSnapshot, card.se.loadConventionSnapshot)
