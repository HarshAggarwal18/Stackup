package io.github.harshaggarwal18.stackup.ui.progress

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import io.github.harshaggarwal18.stackup.data.db.entity.Muscle
import io.github.harshaggarwal18.stackup.ui.common.Labels
import io.github.harshaggarwal18.stackup.ui.theme.StackUpTheme

data class ChartPoint(val label: String, val value: Double, val highlight: Boolean = false)

/**
 * A plain line chart of real logged values. Filled dots mark records. The y range is padded around the data
 * (it does not start at zero) and the first, best and last values are written out for screen readers.
 */
@Composable
fun LineChart(points: List<ChartPoint>, format: (Double) -> String, description: String, modifier: Modifier = Modifier) {
    val c = StackUpTheme.colors
    if (points.size < 2) {
        Text(
            if (points.isEmpty()) "No data yet." else "One workout so far: ${format(points[0].value)}. The chart starts after the second.",
            style = StackUpTheme.type.small, color = c.ink2, modifier = modifier.padding(vertical = 8.dp),
        )
        return
    }
    val min = points.minOf { it.value }
    val max = points.maxOf { it.value }
    val pad = if (max == min) maxOf(1.0, max * 0.05) else (max - min) * 0.12
    val lo = min - pad
    val hi = max + pad
    val a11y = "$description. ${points.size} workouts, from ${format(points.first().value)} on ${points.first().label} to " +
        "${format(points.last().value)} on ${points.last().label}. Highest ${format(max)}."
    Column(modifier.semantics { contentDescription = a11y }) {
        Row(Modifier.fillMaxWidth()) {
            Text(format(max), style = StackUpTheme.type.small, color = c.ink2)
        }
        Canvas(Modifier.fillMaxWidth().height(150.dp).padding(vertical = 6.dp)) {
            val w = size.width; val h = size.height
            fun x(i: Int) = if (points.size == 1) w / 2 else i * w / (points.size - 1)
            fun y(v: Double) = (h - ((v - lo) / (hi - lo) * h)).toFloat()
            for (k in 0..3) {
                val gy = h * k / 3f
                drawLine(c.line, Offset(0f, gy), Offset(w, gy), strokeWidth = 1.dp.toPx())
            }
            val path = Path()
            points.forEachIndexed { i, p -> if (i == 0) path.moveTo(x(i), y(p.value)) else path.lineTo(x(i), y(p.value)) }
            drawPath(path, c.up, style = Stroke(width = 2.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round))
            points.forEachIndexed { i, p ->
                val r = if (p.highlight) 5.dp.toPx() else 4.dp.toPx()
                drawCircle(c.surface, r + 2.dp.toPx(), Offset(x(i), y(p.value)))
                drawCircle(c.up, r, Offset(x(i), y(p.value)), style = if (p.highlight) androidx.compose.ui.graphics.drawscope.Fill else Stroke(2.dp.toPx()))
            }
        }
        Row(Modifier.fillMaxWidth()) {
            Text(format(min), style = StackUpTheme.type.small, color = c.ink2, modifier = Modifier.weight(1f))
        }
        Row(Modifier.fillMaxWidth()) {
            Text(points.first().label, style = StackUpTheme.type.small, color = c.ink2, modifier = Modifier.weight(1f))
            Text(points.last().label, style = StackUpTheme.type.small, color = c.ink2)
        }
    }
}

/** A labelled horizontal bar with the number written out, so the value never depends on colour. */
@Composable
fun BarRow(label: String, value: Int, max: Int, valueText: String = value.toString(), color: Color = StackUpTheme.colors.info, modifier: Modifier = Modifier) {
    val c = StackUpTheme.colors
    Row(modifier.fillMaxWidth().padding(vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
        Text(label, style = StackUpTheme.type.small, color = c.ink, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.width(104.dp))
        Box(Modifier.weight(1f).height(10.dp).clip(RoundedCornerShape(5.dp)).background(c.surface2)) {
            val f = if (max <= 0) 0f else (value.toFloat() / max).coerceIn(0f, 1f)
            if (f > 0f) Box(Modifier.fillMaxWidth(f).height(10.dp).clip(RoundedCornerShape(5.dp)).background(color))
        }
        Text(valueText, style = StackUpTheme.type.numberS, color = c.ink, textAlign = androidx.compose.ui.text.style.TextAlign.End, modifier = Modifier.padding(start = 8.dp).width(44.dp))
    }
}

/** Vertical bars for a short series (steps per day). [values] null = no data that day, drawn as a dash. */
@Composable
fun ColumnBars(labels: List<String>, values: List<Long?>, description: String, modifier: Modifier = Modifier, goal: Long? = null) {
    val c = StackUpTheme.colors
    val max = (values.filterNotNull().maxOrNull() ?: 0L).coerceAtLeast(goal ?: 1L).coerceAtLeast(1L)
    Column(modifier.semantics { contentDescription = description }) {
        Canvas(Modifier.fillMaxWidth().height(120.dp)) {
            val n = values.size.coerceAtLeast(1)
            val slot = size.width / n
            val bw = slot * 0.62f
            values.forEachIndexed { i, v ->
                val left = i * slot + (slot - bw) / 2
                if (v == null) {
                    drawLine(c.outline, Offset(left, size.height - 2f), Offset(left + bw, size.height - 2f), strokeWidth = 2.dp.toPx())
                } else {
                    val bh = (v.toFloat() / max * size.height).coerceAtLeast(3.dp.toPx())
                    drawRoundRect(if (i == values.lastIndex) c.ink else c.info, Offset(left, size.height - bh), Size(bw, bh), CornerRadius(4.dp.toPx(), 4.dp.toPx()))
                }
            }
            goal?.let {
                val gy = size.height - it.toFloat() / max * size.height
                drawLine(c.ink2, Offset(0f, gy), Offset(size.width, gy), strokeWidth = 1.5.dp.toPx(), pathEffect = androidx.compose.ui.graphics.PathEffect.dashPathEffect(floatArrayOf(10f, 8f)))
            }
        }
        Row(Modifier.fillMaxWidth()) {
            labels.forEach { Text(it, style = StackUpTheme.type.small, color = c.ink2, modifier = Modifier.weight(1f), maxLines = 1, softWrap = false, overflow = androidx.compose.ui.text.style.TextOverflow.Visible, textAlign = androidx.compose.ui.text.style.TextAlign.Center) }
        }
    }
}

/** 0 sets, 1-3, 4-6, 7-9, 10 or more. */
fun muscleLevel(sets: Int) = when { sets <= 0 -> 0; sets <= 3 -> 1; sets <= 6 -> 2; sets <= 9 -> 3; else -> 4 }

@Composable
private fun levelColor(level: Int): Color {
    val c = StackUpTheme.colors
    return when (level) { 0 -> c.surface2; 1 -> c.info.copy(alpha = 0.3f); 2 -> c.info.copy(alpha = 0.55f); 3 -> c.info.copy(alpha = 0.8f); else -> c.info }
}

/**
 * Original schematic body map, front and back. Each region is filled by the number of working sets that had
 * that muscle as a primary muscle. It shows what was logged, not muscle activation or recovery.
 */
@Composable
fun BodyMap(primary: Map<Muscle, Int>, modifier: Modifier = Modifier) {
    val c = StackUpTheme.colors
    val fills = Muscle.entries.associateWith { levelColor(muscleLevel(primary[it] ?: 0)) }
    val worked = primary.filterValues { it > 0 }.entries.sortedByDescending { it.value }
    val a11y = if (worked.isEmpty()) "Body map: no working sets this period."
    else "Body map. " + worked.joinToString("; ") { "${Labels.muscle(it.key)} ${it.value} sets" }
    Column(modifier.semantics { contentDescription = a11y }, horizontalAlignment = Alignment.CenterHorizontally) {
        Row(horizontalArrangement = Arrangement.spacedBy(18.dp)) {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Canvas(Modifier.size(width = 112.dp, height = 220.dp)) { drawFigure(c.surface2, c.outline, fills, front = true) }
                Text("Front", style = StackUpTheme.type.small, color = c.ink2)
            }
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Canvas(Modifier.size(width = 112.dp, height = 220.dp)) { drawFigure(c.surface2, c.outline, fills, front = false) }
                Text("Back", style = StackUpTheme.type.small, color = c.ink2)
            }
        }
        Row(Modifier.padding(top = 8.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            listOf("0", "1–3", "4–6", "7–9", "10+").forEachIndexed { i, t ->
                Box(Modifier.size(14.dp).clip(RoundedCornerShape(4.dp)).background(levelColor(i)))
                Text(t, style = StackUpTheme.type.small, color = c.ink2)
            }
        }
    }
}

private fun DrawScope.drawFigure(base: Color, outline: Color, fills: Map<Muscle, Color>, front: Boolean) {
    val sx = size.width / 100f
    val sy = size.height / 200f
    fun r(x: Float, y: Float, w: Float, h: Float, color: Color, radius: Float = 6f) {
        drawRoundRect(color, Offset(x * sx, y * sy), Size(w * sx, h * sy), CornerRadius(radius * sx, radius * sx))
        drawRoundRect(outline, Offset(x * sx, y * sy), Size(w * sx, h * sy), CornerRadius(radius * sx, radius * sx), style = Stroke(width = 2.5f))
    }
    fun m(muscle: Muscle) = fills[muscle] ?: base
    // head and neck
    drawCircle(base, 11f * sx, Offset(50f * sx, 13f * sy))
    drawCircle(outline, 11f * sx, Offset(50f * sx, 13f * sy), style = Stroke(width = 2.5f))
    r(44f, 23f, 12f, 7f, if (front) base else m(Muscle.TRAPS_NECK), 3f)
    // shoulders
    r(20f, 30f, 15f, 14f, m(Muscle.SHOULDERS), 7f)
    r(65f, 30f, 15f, 14f, m(Muscle.SHOULDERS), 7f)
    if (front) {
        r(35f, 30f, 14.5f, 20f, m(Muscle.CHEST))
        r(50.5f, 30f, 14.5f, 20f, m(Muscle.CHEST))
        r(41f, 52f, 18f, 34f, m(Muscle.ABS))
        r(35f, 52f, 5f, 30f, m(Muscle.OBLIQUES), 3f)
        r(60f, 52f, 5f, 30f, m(Muscle.OBLIQUES), 3f)
        r(17f, 45f, 11f, 26f, m(Muscle.BICEPS))
        r(72f, 45f, 11f, 26f, m(Muscle.BICEPS))
        r(35f, 88f, 30f, 10f, base, 4f)
        r(34f, 99f, 14f, 44f, m(Muscle.QUADRICEPS))
        r(52f, 99f, 14f, 44f, m(Muscle.QUADRICEPS))
        r(46f, 100f, 8f, 24f, m(Muscle.HIPS_ADDUCTORS), 4f)
    } else {
        r(35f, 30f, 30f, 12f, m(Muscle.TRAPS_NECK))
        r(35f, 43f, 13f, 28f, m(Muscle.BACK_LATS))
        r(52f, 43f, 13f, 28f, m(Muscle.BACK_LATS))
        r(40f, 72f, 20f, 15f, m(Muscle.LOWER_BACK))
        r(17f, 45f, 11f, 26f, m(Muscle.TRICEPS))
        r(72f, 45f, 11f, 26f, m(Muscle.TRICEPS))
        r(35f, 88f, 14.5f, 16f, m(Muscle.GLUTES))
        r(50.5f, 88f, 14.5f, 16f, m(Muscle.GLUTES))
        r(34f, 106f, 14f, 37f, m(Muscle.HAMSTRINGS))
        r(52f, 106f, 14f, 37f, m(Muscle.HAMSTRINGS))
    }
    // forearms and calves on both sides
    r(14f, 73f, 11f, 26f, m(Muscle.FOREARMS))
    r(75f, 73f, 11f, 26f, m(Muscle.FOREARMS))
    r(35f, 146f, 12f, 38f, m(Muscle.CALVES))
    r(53f, 146f, 12f, 38f, m(Muscle.CALVES))
    r(33f, 186f, 15f, 8f, base, 4f)
    r(52f, 186f, 15f, 8f, base, 4f)
}
