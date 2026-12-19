package io.github.harshaggarwal18.stackup.core

import java.math.BigDecimal
import java.math.RoundingMode

/** Parsing and formatting of numbers the person types or reads. Locale-neutral on purpose: '.' or ',' both work. */
object NumberText {
    private val pattern = Regex("^\\d{1,7}([.,]\\d{0,2})?$")

    /** Returns null for anything that is not a plain non-negative number with at most two decimals. */
    fun parseDecimal(raw: String): BigDecimal? {
        val t = raw.trim()
        if (!pattern.matches(t)) return null
        return BigDecimal(t.replace(',', '.'))
    }

    fun parseWhole(raw: String, max: Int = 100_000): Int? {
        val t = raw.trim()
        if (t.isEmpty() || t.length > 7 || !t.all { it.isDigit() }) return null
        return t.toInt().takeIf { it <= max }
    }

    /** Shortest plain text for a value: 72.50 -> "72.5", 80.00 -> "80". */
    fun plain(value: BigDecimal, maxDecimals: Int = 2): String {
        val scaled = value.setScale(maxDecimals, RoundingMode.HALF_EVEN).stripTrailingZeros()
        return (if (scaled.scale() < 0) scaled.setScale(0) else scaled).toPlainString()
    }
}

/** How a stored mass is shown in the person's chosen unit. */
object MassFormat {
    /**
     * If the value was typed in [display], show exactly what was typed.
     * Otherwise convert from milligrams and round half-even to 0.1, the precision a gym plate allows.
     */
    fun value(mg: Long, display: MassUnit, entered: EnteredMass? = null): String =
        if (entered != null && entered.unit == display) NumberText.plain(entered.value)
        else NumberText.plain(Units.mgToMass(mg, display), maxDecimals = 1)

    fun withUnit(mg: Long, display: MassUnit, entered: EnteredMass? = null): String =
        value(mg, display, entered) + " " + display.symbol
}
