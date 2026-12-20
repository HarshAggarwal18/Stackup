package io.github.harshaggarwal18.stackup.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.unit.dp

/** Shapes and spacing from the C final design. No outlines on cards and no hard shadows. Touch targets at least 48 dp. */
object Dimens {
    val stroke = 1.dp
    val gutter = 16.dp
    val gap = 12.dp
    val touch = 48.dp
    val touchLarge = 60.dp
    val shadowButton = 0.dp
    val shadowCard = 0.dp
    val shadowHero = 0.dp
    val cardShape = RoundedCornerShape(18.dp)
    val flatShape = RoundedCornerShape(18.dp)
    val bubbleShape = RoundedCornerShape(16.dp)
    val fieldShape = RoundedCornerShape(14.dp)
    val tileShape = RoundedCornerShape(14.dp)
    val chipShape = RoundedCornerShape(14.dp)
    val buttonShape = RoundedCornerShape(18.dp)
    val pill = RoundedCornerShape(50)
    val sheetShape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp)
    val headerShape = RoundedCornerShape(0.dp)
    /** Characters stand free (no box) and are one size per role. */
    val headerMascot = 132.dp
    val headerMascotOverhang = 0.dp
    val emptyMascot = 168.dp
}
