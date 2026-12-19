package io.github.harshaggarwal18.stackup.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.unit.dp

/** Shapes, strokes and spacing from the canvas. 4-based spacing; every touch target at least 48 dp. */
object Dimens {
    val stroke = 2.dp
    val gutter = 16.dp
    val gap = 12.dp
    val touch = 48.dp
    val touchLarge = 58.dp

    /** Hard "plate" shadow depth: it means "you can press this". */
    val shadowButton = 3.dp
    val shadowCard = 4.dp
    val shadowHero = 5.dp

    val cardShape = RoundedCornerShape(22.dp)
    val flatShape = RoundedCornerShape(18.dp)
    val bubbleShape = RoundedCornerShape(18.dp)
    val fieldShape = RoundedCornerShape(14.dp)
    val tileShape = RoundedCornerShape(16.dp)
    val pill = RoundedCornerShape(50)
    val sheetShape = RoundedCornerShape(topStart = 26.dp, topEnd = 26.dp)
    val headerShape = RoundedCornerShape(bottomStart = 30.dp, bottomEnd = 30.dp)

    /** Mascots in headers are one size everywhere and stand on the header's bottom edge. */
    val headerMascot = 112.dp
    val headerMascotOverhang = 14.dp
    val emptyMascot = 180.dp
}
