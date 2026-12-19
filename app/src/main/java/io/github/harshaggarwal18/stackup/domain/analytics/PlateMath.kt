package io.github.harshaggarwal18.stackup.domain.analytics

/**
 * Symmetric barbell loading. All weights are in thousandths of the chosen unit (kg or lb), so 1.25 kg = 1250 and
 * 0.5 lb = 500 are exact. Each plate size has a number of pairs available (one plate per side per pair).
 * Uses an exact search, not greedy, so limited plates never give a wrong answer.
 */
object PlateMath {
    data class Plate(val size: Long, val pairs: Int)

    sealed interface Result {
        /** [perSide] heaviest first; total = bar + 2 x sum(perSide). */
        data class Exact(val perSide: List<Long>, val total: Long) : Result
        /** The target cannot be made. The nearest totals that can, if any. */
        data class NotPossible(val below: Exact?, val above: Exact?, val reason: String) : Result
    }

    fun solve(target: Long, bar: Long, plates: List<Plate>): Result {
        val usable = plates.filter { it.size > 0 && it.pairs > 0 }.sortedByDescending { it.size }
        if (target < bar) return Result.NotPossible(null, Result.Exact(emptyList(), bar), "The target is lighter than the bar.")
        if (target == bar) return Result.Exact(emptyList(), bar)
        if (usable.isEmpty()) return Result.NotPossible(Result.Exact(emptyList(), bar), null, "No plates are selected.")
        val g = usable.fold(0L) { acc, p -> gcd(acc, p.size) }
        val maxSide = usable.sumOf { it.size * it.pairs } / g
        val reach = reachable(usable, g, maxSide.toInt())
        val diff = target - bar
        if (diff % 2 == 0L && (diff / 2) % g == 0L) {
            val units = (diff / 2 / g).toInt()
            if (units <= maxSide && reach[units] != null) return build(units, reach, g, bar)
        }
        val wantSide = diff / 2.0 / g
        var below: Result.Exact? = null
        var above: Result.Exact? = null
        for (u in minOf(maxSide.toInt(), kotlin.math.floor(wantSide).toInt()) downTo 0) if (reach[u] != null) { below = build(u, reach, g, bar); break }
        for (u in kotlin.math.ceil(wantSide).toInt().coerceAtLeast(0)..maxSide.toInt()) if (reach[u] != null && bar + 2 * u * g > target) { above = build(u, reach, g, bar); break }
        val reason = if (diff / 2.0 > maxSide * g) "Not enough plates for this weight." else "This weight cannot be loaded evenly with these plates."
        return Result.NotPossible(below, above, reason)
    }

    /** reach[u] = list of plate sizes (per side, heaviest first) making u units with the fewest plates. */
    private fun reachable(plates: List<Plate>, g: Long, max: Int): Array<List<Long>?> {
        val best = arrayOfNulls<List<Long>>(max + 1)
        best[0] = emptyList()
        for (p in plates) {
            val step = (p.size / g).toInt()
            repeat(p.pairs) {
                for (u in max downTo step) {
                    val prev = best[u - step] ?: continue
                    val cand = (prev + p.size).sortedDescending()
                    val cur = best[u]
                    if (cur == null || cand.size < cur.size || (cand.size == cur.size && heavierFirst(cand, cur))) best[u] = cand
                }
            }
        }
        return best
    }

    /** Among equally few plates, prefer the set whose biggest plates are biggest (25+15 over 20+20). */
    private fun heavierFirst(a: List<Long>, b: List<Long>): Boolean {
        for (i in a.indices) if (a[i] != b[i]) return a[i] > b[i]
        return false
    }

    private fun build(units: Int, reach: Array<List<Long>?>, g: Long, bar: Long): Result.Exact {
        val side = reach[units]!!.sortedDescending()
        return Result.Exact(side, bar + 2 * units * g)
    }

    private tailrec fun gcd(a: Long, b: Long): Long = if (b == 0L) a else gcd(b, a % b)

    val KG_PLATES = listOf(25_000L, 20_000L, 15_000L, 10_000L, 5_000L, 2_500L, 1_250L)
    val LB_PLATES = listOf(45_000L, 35_000L, 25_000L, 10_000L, 5_000L, 2_500L)
    val KG_BARS = listOf(20_000L, 15_000L, 10_000L, 7_000L)
    val LB_BARS = listOf(45_000L, 35_000L, 25_000L, 15_000L)
}
