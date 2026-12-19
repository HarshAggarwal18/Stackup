package io.github.harshaggarwal18.stackup.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.height
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import io.github.harshaggarwal18.stackup.ui.theme.StackUpTheme

/**
 * The two characters as transparent cut-outs (assets/mascots). Coach guides; Plate Buddy marks
 * plates and rewards. Sizes are stored so layout never jumps while a picture loads.
 * Generated from the asset folder; descriptions are what TalkBack reads.
 */
enum class Mascot(val file: String, val description: String, val width: Int, val height: Int) {
    BuddyAddingPlate("buddy_adding_plate", "Plate Buddy adding a plate", 378, 485),
    BuddyCelebratingTrophy("buddy_celebrating_trophy", "Plate Buddy holding a trophy", 400, 487),
    BuddyExcitedPr("buddy_excited_pr", "Plate Buddy cheering", 370, 469),
    BuddyFlexingStrong("buddy_flexing_strong", "Plate Buddy flexing", 383, 468),
    BuddyHappyIdle("buddy_happy_idle", "Plate Buddy smiling", 391, 468),
    BuddyMainIcon("buddy_main_icon", "Plate Buddy, the StackUp character", 569, 600),
    BuddySadMissedDay("buddy_sad_missed_day", "Plate Buddy looking a little sad", 340, 496),
    BuddyThinking("buddy_thinking", "Plate Buddy thinking", 372, 455),
    BuddyTired("buddy_tired", "Plate Buddy, tired", 362, 467),
    CoachCelebratingArmsUp("coach_celebrating_arms_up", "Coach celebrating", 478, 600),
    CoachCelebratingTrophy("coach_celebrating_trophy", "Coach holding a trophy", 396, 598),
    CoachChartBoard("coach_chart_board", "Coach pointing at a chart board", 602, 600),
    CoachExcitedPr("coach_excited_pr", "Coach jumping with a flag", 291, 600),
    CoachFlexingStrong("coach_flexing_strong", "Coach flexing", 390, 539),
    CoachHappyWelcome("coach_happy_welcome", "Coach waving with a flag", 395, 600),
    CoachHoldingBlankCard("coach_holding_blank_card", "Coach holding a card", 448, 600),
    CoachHoldingBox("coach_holding_box", "Coach holding a box", 331, 600),
    CoachHoldingPhone("coach_holding_phone", "Coach holding a phone", 332, 600),
    CoachMeasuringTape("coach_measuring_tape", "Coach holding a measuring tape", 489, 600),
    CoachOpenPalms("coach_open_palms", "Coach with open palms", 540, 600),
    CoachPointingDownRight("coach_pointing_down_right", "Coach pointing down", 496, 600),
    CoachPointingGear("coach_pointing_gear", "Coach holding a gear", 514, 600),
    CoachPointingYouCanDoIt("coach_pointing_you_can_do_it", "Coach pointing, cheering you on", 308, 551),
    CoachProudHandsOnHips("coach_proud_hands_on_hips", "Coach standing proud", 364, 600),
    CoachReadyThumbsUp("coach_ready_thumbs_up", "Coach giving a thumbs up", 370, 600),
    CoachRelaxedStretch("coach_relaxed_stretch", "Coach stretching", 422, 600),
    CoachRestingTowelBottle("coach_resting_towel_bottle", "Coach resting with a towel", 511, 600),
    CoachSadMissedDay("coach_sad_missed_day", "Coach looking a little sad", 373, 541),
    CoachScratchingHead("coach_scratching_head", "Coach looking puzzled", 389, 600),
    CoachThinking("coach_thinking", "Coach thinking", 326, 550),
    CoachThinkingMagnifier("coach_thinking_magnifier", "Coach looking through a magnifying glass", 370, 600),
    CoachTired("coach_tired", "Coach sitting, tired", 364, 432),
    CoachWalkingPhone("coach_walking_phone", "Coach walking while checking a phone", 428, 600),
    CoachWavingHello("coach_waving_hello", "Coach waving hello", 414, 600),
    CoachWritingNotebook("coach_writing_notebook", "Coach writing in a notebook", 396, 600),
    ;

    val path: String get() = "mascots/$file.webp"
    val aspect: Float get() = width.toFloat() / height
}

/**
 * Draws a character standing free: no box, frame or tile. In dark theme a thin cream halo keeps the
 * outline readable, matching the canvas. [decorative] hides it from TalkBack when nearby text says the same.
 */
@Composable
fun MascotImage(mascot: Mascot, height: Dp, modifier: Modifier = Modifier, decorative: Boolean = false) {
    val c = StackUpTheme.colors
    val bitmap = rememberAssetBitmap(mascot.path)
    val halo = if (c.isDark) Color(0x8CF4EBDC) else null
    val a11y = if (decorative) Modifier.clearAndSetSemantics { } else Modifier.semantics { contentDescription = mascot.description }
    Canvas(modifier.height(height).aspectRatio(mascot.aspect).then(a11y)) {
        val img = bitmap ?: return@Canvas
        val dst = IntSize(size.width.toInt(), size.height.toInt())
        if (halo != null) {
            val o = 1.5.dp.toPx()
            val filter = ColorFilter.tint(halo, BlendMode.SrcIn)
            for ((dx, dy) in listOf(o to 0f, -o to 0f, 0f to o, 0f to -o)) {
                drawImage(img, dstOffset = IntOffset(dx.toInt(), dy.toInt()), dstSize = dst, colorFilter = filter, filterQuality = FilterQuality.High)
            }
        }
        drawImage(img, dstOffset = IntOffset.Zero, dstSize = dst, filterQuality = FilterQuality.High)
    }
}

