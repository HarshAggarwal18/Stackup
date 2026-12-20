package io.github.harshaggarwal18.stackup.ui.tools

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import io.github.harshaggarwal18.stackup.core.MassUnit
import io.github.harshaggarwal18.stackup.core.NumberText
import io.github.harshaggarwal18.stackup.data.prefs.Settings
import io.github.harshaggarwal18.stackup.domain.analytics.PlateMath
import io.github.harshaggarwal18.stackup.ui.common.SectionLabel
import io.github.harshaggarwal18.stackup.ui.common.StackField
import io.github.harshaggarwal18.stackup.ui.common.ToggleChip
import io.github.harshaggarwal18.stackup.ui.common.TopBar
import io.github.harshaggarwal18.stackup.ui.components.ButtonKind
import io.github.harshaggarwal18.stackup.ui.components.Muted
import io.github.harshaggarwal18.stackup.ui.components.Segmented
import io.github.harshaggarwal18.stackup.ui.components.StackButton
import io.github.harshaggarwal18.stackup.ui.components.StackCard
import io.github.harshaggarwal18.stackup.ui.theme.StackUpTheme
import java.math.BigDecimal

private fun milli(v: Long): String = NumberText.plain(BigDecimal.valueOf(v, 3), 3)

/** Plate pairs assumed for each selected size. */
private const val PAIRS = 10

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun PlateScreen(settings: Settings, onChange: ((Settings) -> Settings) -> Unit, onBack: () -> Unit) {
    val c = StackUpTheme.colors
    val unit = settings.massUnit
    val isKg = unit == MassUnit.KG
    val bar = if (isKg) settings.barKg else settings.barLb
    val chosen = if (isKg) settings.platesKg else settings.platesLb
    val all = if (isKg) PlateMath.KG_PLATES else PlateMath.LB_PLATES
    val bars = if (isKg) PlateMath.KG_BARS else PlateMath.LB_BARS
    var target by rememberSaveable { mutableStateOf("") }
    Column(Modifier.fillMaxSize().background(c.bg)) {
        TopBar("Plate calculator", onBack)
        Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            StackField(target, { target = it.take(7) }, Modifier.fillMaxWidth(), hint = "Target weight", label = "Target (${unit.symbol})", keyboard = KeyboardType.Decimal, style = StackUpTheme.type.field)
            SectionLabel("Bar")
            Segmented(bars + 0L, bar, { if (it == 0L) "None" else milli(it) }, { b -> onChange { if (isKg) it.copy(barKg = b) else it.copy(barLb = b) } }, Modifier.fillMaxWidth(), equal = true)
            SectionLabel("Plates you have")
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                all.forEach { p ->
                    ToggleChip(milli(p), p in chosen, {
                        onChange { s ->
                            val cur = if (isKg) s.platesKg else s.platesLb
                            val next = if (p in cur) cur - p else cur + p
                            if (isKg) s.copy(platesKg = next) else s.copy(platesLb = next)
                        }
                    })
                }
            }
            Muted("Weights are ${unit.symbol}, change the unit in Settings. Assumes $PAIRS pairs of each plate.")
            val t = NumberText.parseDecimal(target)?.movePointRight(3)?.toLong()
            if (t != null && t > 0) {
                val res = PlateMath.solve(t, bar, chosen.map { PlateMath.Plate(it, PAIRS) })
                StackCard(Modifier.fillMaxWidth()) {
                    Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        when (res) {
                            is PlateMath.Result.Exact -> Loaded(res, unit)
                            is PlateMath.Result.NotPossible -> {
                                Text(res.reason, style = StackUpTheme.type.bodyStrong, color = c.ink)
                                res.below?.let { b -> StackButton("Use ${milli(b.total)} ${unit.symbol} (lighter)", { target = milli(b.total) }, Modifier.fillMaxWidth(), kind = ButtonKind.Soft) }
                                res.above?.let { a -> StackButton("Use ${milli(a.total)} ${unit.symbol} (heavier)", { target = milli(a.total) }, Modifier.fillMaxWidth(), kind = ButtonKind.Soft) }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun Loaded(r: PlateMath.Result.Exact, unit: MassUnit) {
    val c = StackUpTheme.colors
    val side = if (r.perSide.isEmpty()) "Just the bar." else "Each side: " + r.perSide.joinToString(" + ") { milli(it) }
    Text("${milli(r.total)} ${unit.symbol}", style = StackUpTheme.type.numberL, color = c.ink)
    Text(side, style = StackUpTheme.type.bodyStrong, color = c.ink)
    val max = r.perSide.maxOrNull() ?: 1L
    Canvas(Modifier.fillMaxWidth().height(110.dp).semantics { contentDescription = "$side, total ${milli(r.total)} ${unit.symbol}" }) {
        val cy = size.height / 2
        drawRoundRect(c.ink2, Offset(0f, cy - 6f), Size(size.width, 12f), CornerRadius(6f, 6f))
        val mid = size.width / 2
        drawRoundRect(c.ink, Offset(mid - 70f, cy - 10f), Size(140f, 20f), CornerRadius(6f, 6f))
        fun stack(direction: Int) {
            var x = mid + direction * 80f
            r.perSide.forEach { p ->
                val h = 40f + (p.toFloat() / max) * (size.height - 50f)
                val w = 22f
                val left = if (direction > 0) x else x - w
                val color = when { p >= max -> c.coral; p * 2 >= max -> c.teal; else -> c.gold }
                drawRoundRect(color, Offset(left, cy - h / 2), Size(w, h), CornerRadius(6f, 6f))
                drawRoundRect(c.ink, Offset(left, cy - h / 2), Size(w, h), CornerRadius(6f, 6f), style = Stroke(3f))
                x += direction * (w + 4f)
            }
        }
        stack(1); stack(-1)
    }
}
