package io.github.harshaggarwal18.stackup.core

import java.math.BigDecimal
import java.math.RoundingMode

enum class MassUnit(val symbol: String) { KG("kg"), LB("lb") }
enum class LengthUnit(val symbol: String) { CM("cm"), IN("in") }
enum class DistanceUnit(val symbol: String) { KM("km"), MI("mi"), M("m") }

/**
 * Exact unit maths. Everything is stored as whole canonical units (Long) so sums never drift:
 * mass in milligrams, length in micrometres, distance in millimetres, time in milliseconds.
 * Conversions use the legal definitions: 1 lb = 0.45359237 kg, 1 in = 25.4 mm, 1 mi = 1609.344 m.
 */
object Units {
    const val MG_PER_KG = 1_000_000L
    private val MG_PER_LB = BigDecimal("453592.37")
    private val MG_PER_KG_BD = BigDecimal(MG_PER_KG)
    const val UM_PER_CM = 10_000L
    const val UM_PER_IN = 25_400L
    const val MM_PER_M = 1_000L
    const val MM_PER_KM = 1_000_000L
    const val MM_PER_MI = 1_609_344L

    fun massToMg(value: BigDecimal, unit: MassUnit): Long = when (unit) {
        MassUnit.KG -> value.multiply(MG_PER_KG_BD)
        MassUnit.LB -> value.multiply(MG_PER_LB)
    }.setScale(0, RoundingMode.HALF_EVEN).longValueExact()

    /** Exact value in [unit]; kg is exact, lb has at most 10 decimals here. Round for display only. */
    fun mgToMass(mg: Long, unit: MassUnit): BigDecimal = when (unit) {
        MassUnit.KG -> BigDecimal(mg).divide(MG_PER_KG_BD)
        MassUnit.LB -> BigDecimal(mg).divide(MG_PER_LB, 10, RoundingMode.HALF_EVEN)
    }

    fun lengthToUm(value: BigDecimal, unit: LengthUnit): Long = value.multiply(
        BigDecimal(if (unit == LengthUnit.CM) UM_PER_CM else UM_PER_IN),
    ).setScale(0, RoundingMode.HALF_EVEN).longValueExact()

    fun umToLength(um: Long, unit: LengthUnit): BigDecimal =
        BigDecimal(um).divide(BigDecimal(if (unit == LengthUnit.CM) UM_PER_CM else UM_PER_IN), 10, RoundingMode.HALF_EVEN)

    fun distanceToMm(value: BigDecimal, unit: DistanceUnit): Long = value.multiply(
        BigDecimal(mmPer(unit)),
    ).setScale(0, RoundingMode.HALF_EVEN).longValueExact()

    fun mmToDistance(mm: Long, unit: DistanceUnit): BigDecimal =
        BigDecimal(mm).divide(BigDecimal(mmPer(unit)), 10, RoundingMode.HALF_EVEN)

    private fun mmPer(unit: DistanceUnit) = when (unit) {
        DistanceUnit.KM -> MM_PER_KM
        DistanceUnit.MI -> MM_PER_MI
        DistanceUnit.M -> MM_PER_M
    }
}

/**
 * A number as the person typed it, kept with its unit so showing it again in the same unit
 * is exact (no kg -> lb -> kg drift). [x100] is the value times 100 (two decimals of input precision).
 */
data class EnteredMass(val x100: Long, val unit: MassUnit) {
    val value: BigDecimal get() = BigDecimal.valueOf(x100, 2)
    val milligrams: Long get() = Units.massToMg(value, unit)

    companion object {
        fun of(value: BigDecimal, unit: MassUnit): EnteredMass =
            EnteredMass(value.setScale(2, RoundingMode.HALF_EVEN).unscaledValue().longValueExact(), unit)
    }
}
