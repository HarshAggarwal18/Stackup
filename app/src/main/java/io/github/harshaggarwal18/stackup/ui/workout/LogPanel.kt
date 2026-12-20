package io.github.harshaggarwal18.stackup.ui.workout

import android.content.Context
import android.os.VibrationEffect
import android.os.Vibrator
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.harshaggarwal18.stackup.core.MassUnit
import io.github.harshaggarwal18.stackup.core.EnteredMass
import io.github.harshaggarwal18.stackup.core.NumberText
import io.github.harshaggarwal18.stackup.core.Units
import io.github.harshaggarwal18.stackup.data.db.entity.RestTimerEntity
import io.github.harshaggarwal18.stackup.data.db.entity.SessionSetEntity
import io.github.harshaggarwal18.stackup.data.db.entity.SetType
import io.github.harshaggarwal18.stackup.data.db.entity.TimerState
import io.github.harshaggarwal18.stackup.data.prefs.Settings
import io.github.harshaggarwal18.stackup.domain.analytics.PlateMath
import io.github.harshaggarwal18.stackup.domain.workout.Field
import io.github.harshaggarwal18.stackup.domain.workout.SetChange
import io.github.harshaggarwal18.stackup.domain.workout.SetMath
import io.github.harshaggarwal18.stackup.ui.common.Fmt
import io.github.harshaggarwal18.stackup.ui.common.appContainer
import io.github.harshaggarwal18.stackup.ui.components.*
import io.github.harshaggarwal18.stackup.ui.theme.StackUpTheme
import kotlinx.coroutines.delay
import java.math.BigDecimal
import java.math.RoundingMode

/** The set the panel logs: the one the person chose, else the first unfinished set in workout order. */
fun currentRow(cards: List<ExerciseCardUi>, focusId: String?): Pair<ExerciseCardUi, SetRowUi>? {
    if (focusId != null) cards.forEach { c -> c.rows.firstOrNull { it.set.id == focusId && !it.set.completed }?.let { return c to it } }
    cards.forEach { c -> c.rows.firstOrNull { !it.set.completed }?.let { return c to it } }
    return null
}

/** What the set will be saved as: typed values, else last time's (the grey hints). */
private fun effective(row: SetRowUi): SessionSetEntity = SetMath.fillFrom(row.set, row.hint)

private fun shownMass(set: SessionSetEntity, mg: Long?, unit: MassUnit): BigDecimal? {
    if (mg == null) return null
    if (set.enteredX100 != null && set.enteredUnit == Fmt.massUnit(unit)) return BigDecimal.valueOf(set.enteredX100, 2).stripTrailingZeros()
    return Units.mgToMass(mg, unit).setScale(2, RoundingMode.HALF_EVEN).stripTrailingZeros()
}

fun changeText(c: SetChange, settings: Settings, dist: io.github.harshaggarwal18.stackup.core.DistanceUnit): String {
    val u = settings.massUnit
    fun sign(v: Long) = if (v > 0) "+" else "−"
    return when (c) {
        is SetChange.Load -> sign(c.deltaMg) + Fmt.mass(kotlin.math.abs(c.deltaMg), u) + " " + u.symbol
        is SetChange.Assist -> sign(c.deltaMg) + Fmt.mass(kotlin.math.abs(c.deltaMg), u) + " " + u.symbol + " help"
        is SetChange.Reps -> sign(c.delta.toLong()) + kotlin.math.abs(c.delta) + if (kotlin.math.abs(c.delta) == 1) " rep" else " reps"
        is SetChange.Time -> sign(c.deltaMs) + Fmt.duration(kotlin.math.abs(c.deltaMs))
        is SetChange.Distance -> sign(c.deltaMm) + Fmt.distanceWithUnit(kotlin.math.abs(c.deltaMm), dist)
        SetChange.Same -> "Same"
    }
}

/**
 * The logging panel in the thumb zone: weight in plate-sized steps (with the plates for a barbell),
 * reps as a row of numbers with last time's marked, and one Log button that also starts the rest timer.
 */
@Composable
fun LogPanel(
    card: ExerciseCardUi, row: SetRowUi, settings: Settings,
    onEdit: ((SessionSetEntity) -> SessionSetEntity) -> Unit, onType: (SetType) -> Unit, onLog: () -> Unit, modifier: Modifier = Modifier,
) {
    val c = StackUpTheme.colors
    val t = StackUpTheme.type
    val fields = fieldsFor(card)
    val tracking = card.se.trackingSnapshot
    val unit = settings.massUnit
    val dist = Fmt.distanceUnitFor(tracking, settings.distanceUnit)
    val eff = effective(row)
    val massField = fields.firstOrNull { it == Field.LOAD || it == Field.ASSIST }
    Column(
        modifier.fillMaxWidth().clip(RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp)).background(c.surface)
            .navigationBarsPadding().padding(start = 16.dp, end = 16.dp, top = 14.dp, bottom = 12.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(card.se.nameSnapshot, style = t.bodyStrong, color = c.ink, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text("Set ${row.number} of ${card.rows.size}", style = t.label, color = c.ink2)
            }
            var menu by remember { mutableStateOf(false) }
            Box {
                Row(
                    Modifier.heightIn(min = 48.dp).clip(RoundedCornerShape(12.dp)).background(c.surface2).clickable(onClickLabel = "Change set type") { menu = true }.padding(horizontal = 12.dp),
                    verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    Text(Fmt.setTypeName(row.set.setType), style = t.button, color = c.ink)
                    androidx.compose.material3.Icon(StackIcons.ChevronDown, null, tint = c.ink2, modifier = Modifier.size(16.dp))
                }
                DropdownMenu(menu, { menu = false }, containerColor = c.surface2) {
                    SetType.entries.forEach { st -> DropdownMenuItem(text = { Text(Fmt.setTypeName(st), style = t.body, color = c.ink) }, onClick = { onType(st); menu = false }) }
                }
            }
        }
        if (massField != null) {
            val mg = if (massField == Field.LOAD) eff.loadMg else eff.assistMg
            val shown = shownMass(eff, mg, unit)
            Row(verticalAlignment = Alignment.Bottom, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(
                    (if (massField == Field.ASSIST) "−" else "") + (shown?.let { NumberText.plain(it) } ?: "–"),
                    style = t.numberXl, color = if (row.set.loadMg == null && row.set.assistMg == null) c.info else c.ink,
                    modifier = Modifier.semantics { contentDescription = (if (massField == Field.ASSIST) "Assistance " else "Weight ") + (shown?.let { NumberText.plain(it) } ?: "not set") + " " + unit.symbol },
                )
                Text(unit.symbol + if (massField == Field.ASSIST) " help" else "", style = t.bodyStrong, color = c.ink2, modifier = Modifier.padding(bottom = 8.dp))
                Spacer(Modifier.weight(1f))
                if (massField == Field.LOAD && card.exercise?.equipment == "barbell" && shown != null) {
                    platesText(shown, settings)?.let { Text(it, style = t.label, color = c.info, textAlign = TextAlign.End, modifier = Modifier.padding(bottom = 10.dp)) }
                }
            }
            val small = if (unit == MassUnit.KG) BigDecimal("1.25") else BigDecimal("2.5")
            val big = small.multiply(BigDecimal(2))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf(big.negate(), small.negate(), small, big).forEach { step ->
                    val label = (if (step.signum() > 0) "+" else "−") + NumberText.plain(step.abs())
                    NumberChip(label, {
                        val next = ((shown ?: BigDecimal.ZERO) + step).max(BigDecimal.ZERO)
                        val e = EnteredMass.of(next, unit)
                        onEdit { s ->
                            val base = s.copy(enteredUnit = Fmt.massUnit(unit), enteredX100 = e.x100)
                            if (massField == Field.LOAD) base.copy(loadMg = e.milligrams) else base.copy(assistMg = e.milligrams)
                        }
                    }, Modifier.weight(1f), description = "${if (step.signum() > 0) "Add" else "Remove"} ${NumberText.plain(step.abs())} ${unit.symbol}")
                }
            }
        }
        if (Field.REPS in fields) {
            val cur = eff.reps
            val last = row.last?.reps
            val center = cur ?: last ?: 8
            val range = ((center - 3).coerceAtLeast(1)..(center + 3)).toMutableList().apply { if (last != null && last !in this) add(last); sort() }
            Text("Reps", style = t.label, color = c.ink2)
            Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                range.forEach { n ->
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        NumberChip("$n", { onEdit { it.copy(reps = n) } }, on = n == cur, description = "$n reps" + (if (n == last) ", last time" else "") + if (n == cur) ", selected" else "")
                        Box(Modifier.padding(top = 4.dp).size(6.dp).clip(CircleShape).background(if (n == last) c.info else androidx.compose.ui.graphics.Color.Transparent))
                    }
                }
            }
        }
        if (Field.DURATION in fields) {
            val ms = eff.durationMs
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(ms?.let { Fmt.duration(it) } ?: "–", style = t.numberXl, color = c.ink, modifier = Modifier.weight(1f))
                listOf(-15_000L, 15_000L, 30_000L).forEach { d ->
                    NumberChip((if (d > 0) "+" else "−") + (kotlin.math.abs(d) / 1000) + "s", { onEdit { s -> s.copy(durationMs = ((ms ?: 0L) + d).coerceAtLeast(0L)) } }, description = "${if (d > 0) "Add" else "Remove"} ${kotlin.math.abs(d) / 1000} seconds")
                }
            }
        }
        if (Field.DISTANCE in fields) {
            Text("Distance: " + (eff.distanceMm?.let { Fmt.distanceWithUnit(it, dist) } ?: "type it in the set above"), style = t.body, color = c.ink2)
        }
        val ready = SetMath.required(tracking).all { SetMath.has(eff, it) }
        StackButton(
            if (ready) "Log " + Fmt.setSummary(eff, tracking, unit, dist) else "Enter the set first",
            onLog, Modifier.fillMaxWidth(), kind = ButtonKind.Primary, large = true, enabled = ready, icon = StackIcons.Check,
        )
    }
}

/** "20 + 1.25 each side" for a barbell weight, from the plates set in the plate calculator. */
private fun platesText(shown: BigDecimal, s: Settings): String? {
    val kg = s.massUnit == MassUnit.KG
    val target = shown.movePointRight(3).setScale(0, RoundingMode.HALF_EVEN).toLong()
    val bar = if (kg) s.barKg else s.barLb
    if (target <= bar) return if (target == bar) "Empty bar" else null
    val plates = (if (kg) s.platesKg else s.platesLb).map { PlateMath.Plate(it, 10) }
    val r = PlateMath.solve(target, bar, plates) as? PlateMath.Result.Exact ?: return null
    if (r.perSide.isEmpty()) return null
    return r.perSide.joinToString(" + ") { NumberText.plain(BigDecimal.valueOf(it, 3)) } + "\neach side"
}

/** Rest takes over the panel: the true time left (rebuilt from the saved start), and the controls under the thumb. */
@Composable
fun RestPanel(timer: RestTimerEntity, settings: Settings, vm: WorkoutViewModel, context: Context, upNext: String?, modifier: Modifier = Modifier) {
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
    Column(
        modifier.fillMaxWidth().clip(RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp)).background(c.surface)
            .navigationBarsPadding().padding(start = 16.dp, end = 16.dp, top = 14.dp, bottom = 12.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(if (timer.state == TimerState.PAUSED) "Rest, paused" else "Rest", style = StackUpTheme.type.label, color = c.ink2, modifier = Modifier.weight(1f))
            if (upNext != null) Text("Next: $upNext", style = StackUpTheme.type.label, color = c.info, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(2f), textAlign = TextAlign.End)
        }
        val shown = Fmt.duration(left + 999)
        Text(
            shown, style = StackUpTheme.type.numberHero.copy(fontSize = 72.sp, lineHeight = 76.sp), color = c.ink, textAlign = TextAlign.Center,
            modifier = Modifier.fillMaxWidth().semantics { contentDescription = "Rest, $shown left"; liveRegion = LiveRegionMode.Polite },
        )
        val total = timer.durationMs.coerceAtLeast(1)
        Canvas(Modifier.fillMaxWidth().height(6.dp)) {
            drawRoundRect(c.surface3, cornerRadius = CornerRadius(size.height / 2))
            drawRoundRect(c.info, size = Size(size.width * (left.toFloat() / total).coerceIn(0f, 1f), size.height), cornerRadius = CornerRadius(size.height / 2))
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            StackButton("−15 s", { vm.adjustTimer(-15) }, Modifier.weight(1f), kind = ButtonKind.Soft)
            if (timer.state == TimerState.RUNNING) StackButton("Pause", { vm.pauseTimer() }, Modifier.weight(1f), kind = ButtonKind.Soft)
            else StackButton("Resume", { vm.resumeTimer() }, Modifier.weight(1f), kind = ButtonKind.Soft)
            StackButton("+15 s", { vm.adjustTimer(15) }, Modifier.weight(1f), kind = ButtonKind.Soft)
        }
        StackButton("Skip rest", { vm.skipTimer() }, Modifier.fillMaxWidth(), kind = ButtonKind.Primary, large = true)
        Text(
            if (container.restTimer.canNotify()) "Keeps running if you leave the app."
            else "Keeps running if you leave the app. Allow notifications for an alert at 0:00.",
            style = StackUpTheme.type.label, color = c.ink3, textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth(),
        )
    }
}
