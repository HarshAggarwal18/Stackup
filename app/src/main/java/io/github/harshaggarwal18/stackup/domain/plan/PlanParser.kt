package io.github.harshaggarwal18.stackup.domain.plan

import io.github.harshaggarwal18.stackup.core.DistanceUnit
import io.github.harshaggarwal18.stackup.core.MassUnit
import io.github.harshaggarwal18.stackup.core.Units
import io.github.harshaggarwal18.stackup.data.db.entity.SetType
import java.math.BigDecimal

sealed interface WeightSpec {
    data class Load(val value: BigDecimal, val unit: MassUnit) : WeightSpec
    /** Bodyweight, optionally with added load. */
    data class Bodyweight(val added: BigDecimal?, val unit: MassUnit) : WeightSpec
    /** Percent of the person's estimated 1-rep max, x10 (70% = 700). */
    data class Percent(val x10: Int) : WeightSpec
}

data class PlanSetGroup(
    val sets: Int,
    val repsMin: Int? = null,
    val repsMax: Int? = null,
    val amrap: Boolean = false,
    val weight: WeightSpec? = null,
    val durationMs: Long? = null,
    val distanceMm: Long? = null,
    val rpeX10: Int? = null,
    val rir: Int? = null,
    val restS: Int? = null,
    val setType: SetType = SetType.NORMAL,
)

data class PlanExercise(val order: Int, val superset: Char?, val ref: String, val row: Int, val groups: List<PlanSetGroup>, val notes: String?)

data class PlanDay(val week: Int, val day: Int, val name: String, val rest: Boolean, val note: String?, val exercises: List<PlanExercise>) {
    val totalSets get() = exercises.sumOf { e -> e.groups.sumOf { it.sets } }
}

data class Issue(val row: Int, val message: String, val error: Boolean)

data class ParsedPlan(val name: String, val days: List<PlanDay>, val issues: List<Issue>) {
    val ok get() = issues.none { it.error } && days.any { !it.rest }
    val weeks get() = days.map { it.week }.distinct().size
    val exerciseRefs get() = days.flatMap { d -> d.exercises.map { it.ref } }.distinct()
}

/**
 * Reads the StackUp plan format (docs/PLAN_IMPORT.md) from a table of text cells: CSV, a pasted AI reply or
 * an Excel sheet. Never throws on bad input; every problem becomes an [Issue] with its row number
 * (row 1 = header). Errors block the import, warnings do not.
 */
object PlanParser {
    const val MAX_ROWS = 3000
    const val MAX_CHARS = 2_000_000
    val COLUMNS = listOf("plan", "week", "day", "day_name", "order", "superset", "exercise", "sets", "reps", "weight", "unit", "time", "distance", "rpe", "rir", "rest", "set_type", "notes")
    private val REQUIRED = listOf("day", "day_name", "exercise")

    /** Splits CSV text (comma, semicolon or tab, quotes per RFC 4180). Takes the first ``` block of an AI reply. */
    fun table(text: String): List<List<String>> {
        var t = text.take(MAX_CHARS).removePrefix("\uFEFF").replace("\r\n", "\n").replace('\r', '\n')
        val fence = Regex("```[a-zA-Z]*\\n(.*?)```", RegexOption.DOT_MATCHES_ALL).find(t)
        if (fence != null) t = fence.groupValues[1]
        val lines = t.split('\n')
        val headerAt = lines.indexOfFirst { l -> val low = l.lowercase(); "day" in low && "exercise" in low }
        if (headerAt < 0) return emptyList()
        val header = lines[headerAt]
        val sep = listOf('\t', ';', ',').maxBy { c -> header.count { it == c } }
        return parseCsv(lines.drop(headerAt).joinToString("\n"), sep)
    }

    fun parseCsv(text: String, sep: Char): List<List<String>> {
        val rows = ArrayList<List<String>>()
        var row = ArrayList<String>()
        val cell = StringBuilder()
        var quoted = false
        var i = 0
        while (i < text.length) {
            val ch = text[i]
            if (quoted) {
                if (ch == '"') { if (i + 1 < text.length && text[i + 1] == '"') { cell.append('"'); i++ } else quoted = false } else cell.append(ch)
            } else when (ch) {
                '"' -> quoted = true
                sep -> { row.add(cell.toString()); cell.clear() }
                '\n' -> { row.add(cell.toString()); cell.clear(); rows.add(row); row = ArrayList() }
                else -> cell.append(ch)
            }
            i++
            if (rows.size > MAX_ROWS + 1) break
        }
        if (cell.isNotEmpty() || row.isNotEmpty()) { row.add(cell.toString()); rows.add(row) }
        return rows
    }

    private class Builder(val week: Int, val day: Int, val name: String) {
        var note: String? = null
        val exercises = LinkedHashMap<String, MutableList<Pair<Int, Any>>>()
        val order = ArrayList<Triple<String, Int, Char?>>()
    }

    fun parse(table: List<List<String>>, defaultUnit: MassUnit): ParsedPlan {
        val issues = ArrayList<Issue>()
        if (table.isEmpty()) return ParsedPlan("", emptyList(), listOf(Issue(0, "No plan found. The first row must be the header: ${COLUMNS.joinToString(",")}", true)))
        val header = table[0].map { it.trim().lowercase().replace(' ', '_').replace('-', '_') }
        val col = HashMap<String, Int>()
        header.forEachIndexed { i, h -> if (h in COLUMNS && h !in col) col[h] = i else if (h.isNotEmpty() && h !in COLUMNS) issues += Issue(1, "Column “$h” is not used and was ignored.", false) }
        REQUIRED.filter { it !in col }.forEach { issues += Issue(1, "Missing column “$it”.", true) }
        if (issues.any { it.error }) return ParsedPlan("", emptyList(), issues)
        if (table.size - 1 > MAX_ROWS) issues += Issue(0, "Only the first $MAX_ROWS rows are read.", false)

        var planName = ""
        data class Ex(val order: Int, val superset: Char?, val ref: String, val row: Int, val groups: MutableList<PlanSetGroup>, var notes: String?)
        data class Day(val week: Int, val day: Int, val name: String, var note: String?, val exercises: MutableList<Ex>, var rest: Boolean)
        val days = LinkedHashMap<Pair<Int, Int>, Day>()

        table.drop(1).take(MAX_ROWS).forEachIndexed { idx, cells ->
            val r = idx + 2
            fun get(name: String) = col[name]?.let { cells.getOrNull(it) }?.trim().orEmpty()
            if (cells.all { it.isBlank() }) return@forEachIndexed
            fun err(m: String) { issues += Issue(r, m, true) }
            fun warn(m: String) { issues += Issue(r, m, false) }
            if (planName.isEmpty()) planName = get("plan").take(60)
            val week = get("week").let { if (it.isEmpty()) 1 else it.toIntOrNull()?.takeIf { w -> w in 1..52 } ?: run { err("Week “$it” must be a whole number from 1 to 52."); return@forEachIndexed } }
            val day = get("day").toIntOrNull()?.takeIf { it in 1..14 } ?: run { err("Day “${get("day")}” must be a whole number from 1 to 14."); return@forEachIndexed }
            val dayName = get("day_name").ifEmpty { "Day $day" }.take(40)
            val d = days.getOrPut(week to day) { Day(week, day, dayName, null, ArrayList(), false) }
            if (!d.name.equals(dayName, true)) warn("Day $day of week $week is called both “${d.name}” and “$dayName”; using “${d.name}”.")
            val exercise = get("exercise")
            val notes = get("notes").let { if (it.length > 200) { warn("Note shortened to 200 characters."); it.take(200) } else it }.ifEmpty { null }
            if (exercise.isEmpty()) {
                when {
                    dayName.equals("rest", true) || dayName.lowercase().startsWith("rest") -> d.rest = true
                    notes != null -> d.note = listOfNotNull(d.note, notes).joinToString("\n")
                    else -> err("Exercise is empty.")
                }
                return@forEachIndexed
            }
            if (exercise.length > 80) { err("Exercise name is longer than 80 characters."); return@forEachIndexed }
            val order = get("order").let { if (it.isEmpty()) (d.exercises.maxOfOrNull { e -> e.order } ?: 0) + 1 else it.toIntOrNull()?.takeIf { o -> o in 1..50 } ?: run { err("Order “$it” must be a whole number from 1 to 50."); return@forEachIndexed } }
            val superset = get("superset").let { s -> if (s.isEmpty()) null else s.uppercase().singleOrNull()?.takeIf { it in 'A'..'Z' } ?: run { warn("Superset “$s” should be one letter A–Z; ignored."); null } }
            val sets = get("sets").let { if (it.isEmpty()) { warn("Sets is empty; using 1."); 1 } else it.toIntOrNull()?.takeIf { n -> n in 1..20 } ?: run { err("Sets “$it” must be a whole number from 1 to 20."); return@forEachIndexed } }
            val group = parseGroup(sets, ::get, defaultUnit, ::err, ::warn) ?: return@forEachIndexed
            val existing = d.exercises.firstOrNull { it.order == order && it.ref.equals(exercise, true) }
            if (existing != null) { existing.groups += group; if (notes != null) existing.notes = listOfNotNull(existing.notes, notes).joinToString("\n") }
            else d.exercises += Ex(order, superset, exercise, r, mutableListOf(group), notes)
        }
        if (planName.isEmpty()) planName = "Imported plan"
        val out = days.values.sortedWith(compareBy({ it.week }, { it.day })).map { d ->
            if (d.rest && d.exercises.isNotEmpty()) issues += Issue(0, "Day ${d.day} of week ${d.week} is marked Rest but has exercises; it is kept as a workout.", false)
            PlanDay(d.week, d.day, d.name, d.rest && d.exercises.isEmpty(), d.note,
                d.exercises.sortedWith(compareBy({ it.order }, { it.row })).map { PlanExercise(it.order, it.superset, it.ref, it.row, it.groups.toList(), it.notes) })
        }
        if (out.none { !it.rest } && issues.none { it.error }) issues += Issue(0, "The plan has no exercises.", true)
        return ParsedPlan(planName, out, issues)
    }

    private fun parseGroup(sets: Int, get: (String) -> String, defaultUnit: MassUnit, err: (String) -> Unit, warn: (String) -> Unit): PlanSetGroup? {
        val repsRaw = get("reps").lowercase().replace('–', '-').replace('—', '-').replace(" to ", "-").replace(" ", "")
        var amrap = false
        var rMin: Int? = null; var rMax: Int? = null
        when {
            repsRaw.isEmpty() -> Unit
            repsRaw in setOf("amrap", "max", "maxreps") -> amrap = true
            repsRaw.matches(Regex("\\d{1,3}")) -> { rMin = repsRaw.toInt(); rMax = rMin }
            repsRaw.matches(Regex("\\d{1,3}-\\d{1,3}")) -> repsRaw.split('-').map { it.toInt() }.let { (a, b) -> rMin = minOf(a, b); rMax = maxOf(a, b) }
            else -> { err("Reps “${get("reps")}” should be like 8, 8-12 or AMRAP."); return null }
        }
        if ((rMax ?: 0) > 200) { err("Reps must be 200 or fewer."); return null }
        val unit = when (get("unit").lowercase().trim('.')) { "" -> defaultUnit; "kg", "kgs", "kilo", "kilos" -> MassUnit.KG; "lb", "lbs", "pound", "pounds" -> MassUnit.LB
            else -> { warn("Unit “${get("unit")}” is not kg or lb; using ${defaultUnit.symbol}."); defaultUnit } }
        val wRaw = get("weight").replace(" ", "").lowercase()
        val weight: WeightSpec? = when {
            wRaw.isEmpty() -> null
            wRaw == "bw" || wRaw == "bodyweight" -> WeightSpec.Bodyweight(null, unit)
            wRaw.startsWith("bw+") -> number(wRaw.removePrefix("bw+"))?.takeIf { it > BigDecimal.ZERO && it < BigDecimal(500) }?.let { WeightSpec.Bodyweight(it, unit) } ?: run { err("Weight “${get("weight")}” should be like BW+10."); return null }
            wRaw.endsWith("%") -> number(wRaw.removeSuffix("%"))?.takeIf { it > BigDecimal.ZERO && it <= BigDecimal(110) }?.let { WeightSpec.Percent(it.movePointRight(1).toInt()) } ?: run { err("Percent “${get("weight")}” should be between 1% and 110%."); return null }
            else -> number(wRaw.removeSuffix("kg").removeSuffix("lbs").removeSuffix("lb"))?.takeIf { it >= BigDecimal.ZERO && it < BigDecimal(1000) }?.let { WeightSpec.Load(it, unit) } ?: run { err("Weight “${get("weight")}” should be a number, BW, BW+10 or 70%."); return null }
        }
        val time = get("time").let { if (it.isEmpty()) null else duration(it) ?: run { err("Time “$it” should be seconds (45) or m:ss (0:45)."); return null } }
        val distance = get("distance").let { if (it.isEmpty()) null else distance(it, warn) ?: run { err("Distance “$it” should be like 400 m, 5 km or 3 mi."); return null } }
        var rpe = get("rpe").let { if (it.isEmpty()) null else number(it)?.takeIf { v -> v >= BigDecimal.ONE && v <= BigDecimal.TEN }?.movePointRight(1)?.toInt()?.let { x -> x - x % 5 } ?: run { err("RPE “$it” should be 1–10."); return null } }
        val rir = get("rir").let { if (it.isEmpty()) null else it.toIntOrNull()?.takeIf { v -> v in 0..5 } ?: run { err("RIR “$it” should be 0–5."); return null } }
        if (rpe != null && rir != null) { warn("Both RPE and RIR given; keeping RPE."); }
        val rest = get("rest").let { if (it.isEmpty()) null else (duration(it)?.div(1000))?.toInt()?.takeIf { s -> s in 0..900 } ?: run { err("Rest “$it” should be seconds or m:ss, up to 15:00."); return null } }
        val type = when (get("set_type").lowercase().replace("-", "").replace(" ", "")) {
            "", "normal", "working", "work" -> SetType.NORMAL
            "warmup", "warm" -> SetType.WARMUP
            "drop", "dropset" -> SetType.DROP
            "failure", "tofailure" -> SetType.FAILURE
            else -> { warn("Set type “${get("set_type")}” not recognised; using normal."); SetType.NORMAL }
        }
        if (rpe == null && rir == null) rpe = null
        return PlanSetGroup(sets, rMin, rMax, amrap, weight, time, distance, rpe, if (rpe != null) null else rir, rest, type)
    }

    private fun number(s: String): BigDecimal? = s.replace(',', '.').toBigDecimalOrNull()

    /** "45" (seconds), "0:45", "30:00", "1:02:03". */
    fun duration(raw: String): Long? {
        val t = raw.trim().lowercase().removeSuffix("s").removeSuffix("sec").trim()
        val parts = t.split(':')
        if (parts.size > 3 || parts.any { it.isEmpty() || it.length > 4 || !it.all(Char::isDigit) }) return null
        val n = parts.map { it.toLong() }
        if (n.drop(1).any { it >= 60 }) return null
        val s = n.fold(0L) { acc, v -> acc * 60 + v }
        return (s * 1000).takeIf { it in 1000..86_400_000 }
    }

    private fun distance(raw: String, warn: (String) -> Unit): Long? {
        val m = Regex("^([0-9]+(?:[.,][0-9]+)?)\\s*([a-z]*)$").find(raw.trim().lowercase()) ?: return null
        val v = number(m.groupValues[1]) ?: return null
        val unit = when (m.groupValues[2]) {
            "m", "meter", "meters", "metre", "metres" -> DistanceUnit.M
            "km", "kms" -> DistanceUnit.KM
            "mi", "mile", "miles" -> DistanceUnit.MI
            "" -> { warn("Distance “$raw” has no unit; read as metres."); DistanceUnit.M }
            else -> return null
        }
        return Units.distanceToMm(v, unit).takeIf { it in 1..1_000_000_000 }
    }
}
