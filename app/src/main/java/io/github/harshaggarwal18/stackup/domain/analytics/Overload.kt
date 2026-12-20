package io.github.harshaggarwal18.stackup.domain.analytics

import java.time.DayOfWeek
import java.time.LocalDate
import java.time.temporal.TemporalAdjusters
import kotlin.math.abs

/** One week of one lift, against the last week that lift was trained. */
enum class WeekCell { UP, SAME, DOWN, NONE }

/** The lift over the whole window, in one word or number. */
sealed interface Verdict {
    data class Up(val deltaMg: Long) : Verdict
    data class Down(val deltaMg: Long) : Verdict
    data object Record : Verdict
    data object Steady : Verdict
    data object New : Verdict
}

data class OverloadRow(val exerciseId: String, val name: String, val cells: List<WeekCell>, val verdict: Verdict, val latestMg: Long) {
    val isUp get() = verdict is Verdict.Up || verdict == Verdict.Record
}

/**
 * "Am I getting stronger?" from logged sets only. Each week's value is the best estimated 1-rep max (Epley,
 * working sets of 1-12 reps, warm-ups excluded) of that lift. A week is compared with the previous week the
 * lift was trained, which can be before the window. Changes under 1% count as the same, so rounding and
 * plate-size noise do not read as progress or loss.
 */
object Overload {
    const val SAME_BAND = 0.01

    fun monday(d: LocalDate): LocalDate = d.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY))

    /** The window's Mondays, oldest first, ending with the week that holds [today]. */
    fun weeks(today: LocalDate, count: Int = 8): List<LocalDate> = (count - 1 downTo 0).map { monday(today).minusWeeks(it.toLong()) }

    /** Monday -> best e1RM that week. */
    fun weeklyBest(history: List<HistorySet>): Map<LocalDate, Long> = history
        .filter { Analytics.isWorking(it.set) }
        .mapNotNull { h -> Analytics.e1rmMg(h.set.loadMg, h.set.reps)?.let { monday(LocalDate.parse(h.localDate)) to it } }
        .groupBy({ it.first }, { it.second })
        .mapValues { (_, v) -> v.max() }

    fun compare(now: Long, before: Long): WeekCell = when {
        before <= 0 -> WeekCell.SAME
        abs(now - before).toDouble() / before < SAME_BAND -> WeekCell.SAME
        now > before -> WeekCell.UP
        else -> WeekCell.DOWN
    }

    /** null when the lift was not trained in the window. */
    fun row(exerciseId: String, name: String, best: Map<LocalDate, Long>, weeks: List<LocalDate>): OverloadRow? {
        val inWindow = weeks.filter { it in best }
        if (inWindow.isEmpty()) return null
        val sorted = best.keys.sorted()
        fun previous(w: LocalDate) = sorted.lastOrNull { it < w }
        val cells = weeks.map { w ->
            val now = best[w] ?: return@map WeekCell.NONE
            previous(w)?.let { compare(now, best.getValue(it)) } ?: WeekCell.SAME
        }
        val latestWeek = inWindow.last()
        val latest = best.getValue(latestWeek)
        val baseWeek = previous(inWindow.first()) ?: inWindow.first()
        val verdict = if (baseWeek == latestWeek) {
            Verdict.New
        } else {
            val base = best.getValue(baseWeek)
            when (compare(latest, base)) {
                WeekCell.UP -> Verdict.Up(latest - base)
                WeekCell.DOWN -> Verdict.Down(base - latest)
                else -> {
                    // A new all-time best inside the window, even if the end is level with the start.
                    val record = inWindow.any { w -> val before = sorted.filter { it < w }; before.isNotEmpty() && best.getValue(w) > before.maxOf { best.getValue(it) } }
                    if (record) Verdict.Record else Verdict.Steady
                }
            }
        }
        return OverloadRow(exerciseId, name, cells, verdict, latest)
    }
}
