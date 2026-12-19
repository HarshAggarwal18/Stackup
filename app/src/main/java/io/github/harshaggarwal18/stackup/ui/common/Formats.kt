package io.github.harshaggarwal18.stackup.ui.common

import io.github.harshaggarwal18.stackup.core.DistanceUnit
import io.github.harshaggarwal18.stackup.core.EnteredMass
import io.github.harshaggarwal18.stackup.core.MassFormat
import io.github.harshaggarwal18.stackup.core.MassUnit
import io.github.harshaggarwal18.stackup.core.NumberText
import io.github.harshaggarwal18.stackup.core.Units
import io.github.harshaggarwal18.stackup.data.db.entity.EnteredUnit
import io.github.harshaggarwal18.stackup.data.db.entity.SessionSetEntity
import io.github.harshaggarwal18.stackup.data.db.entity.SetType
import io.github.harshaggarwal18.stackup.data.db.entity.Tracking
import java.math.BigDecimal
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

object Fmt {
    fun entered(unit: EnteredUnit?, x100: Long?): EnteredMass? {
        if (unit == null || x100 == null) return null
        val m = when (unit) { EnteredUnit.KG -> MassUnit.KG; EnteredUnit.LB -> MassUnit.LB; else -> return null }
        return EnteredMass(x100, m)
    }

    fun mass(mg: Long?, unit: MassUnit, set: SessionSetEntity? = null): String =
        if (mg == null) "" else MassFormat.value(mg, unit, set?.let { entered(it.enteredUnit, it.enteredX100) })

    fun massUnit(u: MassUnit) = if (u == MassUnit.KG) EnteredUnit.KG else EnteredUnit.LB

    /** "1:05", "12:30", "1:02:03". */
    fun duration(ms: Long?): String {
        if (ms == null) return ""
        val total = ms / 1000
        val h = total / 3600; val m = (total % 3600) / 60; val s = total % 60
        return if (h > 0) "%d:%02d:%02d".format(Locale.ROOT, h, m, s) else "%d:%02d".format(Locale.ROOT, m, s)
    }

    /** Accepts "90" (seconds), "1:30", "1:02:03". Null when unreadable or over 24 h. */
    fun parseDuration(raw: String): Long? {
        val parts = raw.trim().split(':')
        if (parts.isEmpty() || parts.size > 3 || parts.any { it.isEmpty() || it.length > 4 || !it.all(Char::isDigit) }) return null
        val nums = parts.map { it.toLong() }
        if (nums.drop(1).any { it >= 60 }) return null
        val s = nums.fold(0L) { acc, n -> acc * 60 + n }
        return (s * 1000).takeIf { it in 1..86_400_000 }
    }

    fun distanceUnitFor(tracking: Tracking, pref: DistanceUnit) = if (tracking == Tracking.DISTANCE) DistanceUnit.M else pref

    fun distance(mm: Long?, unit: DistanceUnit): String =
        if (mm == null) "" else NumberText.plain(Units.mmToDistance(mm, unit), if (unit == DistanceUnit.M) 2 else 2)

    fun parseDistance(raw: String, unit: DistanceUnit): Long? =
        NumberText.parseDecimal(raw)?.takeIf { it > BigDecimal.ZERO }?.let { Units.distanceToMm(it, unit) }

    fun distanceSymbol(u: DistanceUnit) = when (u) { DistanceUnit.KM -> "km"; DistanceUnit.MI -> "mi"; DistanceUnit.M -> "m" }

    fun setBadge(type: SetType, number: Int) = when (type) {
        SetType.NORMAL -> number.toString(); SetType.WARMUP -> "W"; SetType.DROP -> "D"; SetType.FAILURE -> "F"
    }

    fun setTypeName(type: SetType) = when (type) {
        SetType.NORMAL -> "Normal set"; SetType.WARMUP -> "Warm-up"; SetType.DROP -> "Drop set"; SetType.FAILURE -> "To failure"
    }

    /** "60 × 8", "+10 × 12", "−20 × 6", "1:30", "5 km · 25:00". */
    fun setSummary(s: SessionSetEntity, tracking: Tracking, unit: MassUnit, dist: DistanceUnit): String = when (tracking) {
        Tracking.WEIGHT_REPS -> "${mass(s.loadMg, unit, s)} × ${s.reps ?: "–"}"
        Tracking.BODYWEIGHT_REPS -> (s.loadMg?.takeIf { it > 0 }?.let { "+${mass(it, unit, s)} × " } ?: "") + "${s.reps ?: "–"} reps"
        Tracking.ASSISTED_REPS -> "−${mass(s.assistMg, unit, s)} × ${s.reps ?: "–"}"
        Tracking.DURATION -> (s.loadMg?.takeIf { it > 0 }?.let { "+${mass(it, unit, s)} · " } ?: "") + duration(s.durationMs)
        Tracking.DISTANCE_DURATION -> "${distance(s.distanceMm, dist)} ${distanceSymbol(dist)} · ${duration(s.durationMs)}"
        Tracking.DISTANCE -> "${distance(s.distanceMm, DistanceUnit.M)} m"
        Tracking.REPS_ONLY -> "${s.reps ?: "–"}"
    }

    private val dayFmt = DateTimeFormatter.ofPattern("EEE d MMM", Locale.getDefault())
    private val monthFmt = DateTimeFormatter.ofPattern("MMMM yyyy", Locale.getDefault())
    private val timeFmt = DateTimeFormatter.ofPattern("h:mm a", Locale.getDefault())
    fun day(isoDate: String): String = LocalDate.parse(isoDate).format(dayFmt)
    fun month(d: LocalDate): String = d.format(monthFmt)
    fun clock(epochMs: Long, zone: String): String = Instant.ofEpochMilli(epochMs).atZone(ZoneId.of(zone)).format(timeFmt)

    /** Weighted volume in the display unit, rounded to whole units (volume is a big number). */
    fun volume(mgReps: Long, unit: MassUnit): String {
        val v = Units.mgToMass(mgReps, unit).setScale(0, java.math.RoundingMode.HALF_EVEN)
        return "%,d %s".format(Locale.getDefault(), v.toLong(), unit.symbol)
    }

    /** "5.2 km" (or metres under 1 km when the unit is km). */
    fun distanceWithUnit(mm: Long, unit: DistanceUnit): String =
        if (unit == DistanceUnit.KM && mm < Units.MM_PER_KM) "${distance(mm, DistanceUnit.M)} m" else "${distance(mm, unit)} ${distanceSymbol(unit)}"

    /** Pace from ms per km, shown per km or per mile: "5:12 /km". */
    fun pace(msPerKm: Long, unit: DistanceUnit): String {
        val perUnit = if (unit == DistanceUnit.MI) msPerKm * Units.MM_PER_MI / Units.MM_PER_KM else msPerKm
        return duration(perUnit) + if (unit == DistanceUnit.MI) " /mi" else " /km"
    }

    /** Speed from km/h x 100: "12.4 km/h" or "7.7 mph". */
    fun speed(kmhX100: Long, unit: DistanceUnit): String {
        val v = if (unit == DistanceUnit.MI) kmhX100 * Units.MM_PER_KM.toDouble() / Units.MM_PER_MI else kmhX100.toDouble()
        return "%.1f %s".format(Locale.getDefault(), v / 100, if (unit == DistanceUnit.MI) "mph" else "km/h")
    }

    fun minutes(ms: Long): String {
        val m = ms / 60_000
        return if (m >= 60) "${m / 60} h ${m % 60} min" else "$m min"
    }
}
