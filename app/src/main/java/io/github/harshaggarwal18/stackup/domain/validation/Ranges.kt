package io.github.harshaggarwal18.stackup.domain.validation

import io.github.harshaggarwal18.stackup.core.Units

/**
 * Plausible ranges. Values outside are not errors: the UI asks "That looks unusual, save anyway?"
 * Only impossible values (negative, not a number) are refused, and the parser already refuses those.
 */
object Ranges {
    val loadMg = 0L..1_000L * Units.MG_PER_KG
    val reps = 0..1_000
    val durationMs = 0L..24L * 60 * 60 * 1000
    val distanceMm = 0L..1_000L * Units.MM_PER_KM
    val bodyWeightMg = 20L * Units.MG_PER_KG..400L * Units.MG_PER_KG
    val lengthUm = 1L * Units.UM_PER_CM..300L * Units.UM_PER_CM
    val rpeX10 = 10..100
    val rir = 0..10

    /** RPE is entered in half steps: 1, 1.5 ... 10. */
    fun isValidRpeX10(v: Int) = v in rpeX10 && v % 5 == 0
}
