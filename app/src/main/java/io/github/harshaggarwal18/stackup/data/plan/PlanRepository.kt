package io.github.harshaggarwal18.stackup.data.plan

import android.content.Context
import androidx.room.withTransaction
import io.github.harshaggarwal18.stackup.core.MassUnit
import io.github.harshaggarwal18.stackup.core.Units
import io.github.harshaggarwal18.stackup.data.db.StackUpDatabase
import io.github.harshaggarwal18.stackup.data.db.entity.AppMetaEntity
import io.github.harshaggarwal18.stackup.data.db.entity.EnteredUnit
import io.github.harshaggarwal18.stackup.data.db.entity.ExerciseEntity
import io.github.harshaggarwal18.stackup.data.db.entity.LoadConvention
import io.github.harshaggarwal18.stackup.data.db.entity.RoutineEntity
import io.github.harshaggarwal18.stackup.data.db.entity.RoutineTint
import io.github.harshaggarwal18.stackup.data.db.entity.SetTarget
import io.github.harshaggarwal18.stackup.data.db.entity.Tracking
import io.github.harshaggarwal18.stackup.data.repo.CustomExerciseInput
import io.github.harshaggarwal18.stackup.data.repo.ExerciseRepository
import io.github.harshaggarwal18.stackup.data.repo.RoutineDraft
import io.github.harshaggarwal18.stackup.data.repo.RoutineExerciseDraft
import io.github.harshaggarwal18.stackup.data.repo.RoutineRepository
import io.github.harshaggarwal18.stackup.data.repo.RoutineSetDraft
import io.github.harshaggarwal18.stackup.data.repo.SearchQuery
import io.github.harshaggarwal18.stackup.domain.plan.ParsedPlan
import io.github.harshaggarwal18.stackup.domain.plan.PlanExercise
import io.github.harshaggarwal18.stackup.domain.plan.PlanParser
import io.github.harshaggarwal18.stackup.domain.plan.WeightSpec
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable
import kotlinx.serialization.builtins.ListSerializer
import kotlinx.serialization.json.Json
import java.io.InputStream
import java.io.OutputStream

@Serializable data class PlanItem(val routineId: String? = null, val title: String)

/** The plan being followed: days in order. "Next" moves on when a workout from that day is finished, so a missed day never breaks it. */
@Serializable data class PlanState(val name: String, val items: List<PlanItem>, val next: Int = 0, val lastSession: String? = null, val round: Int = 1) {
    val current get() = items.getOrNull(next.coerceIn(0, (items.size - 1).coerceAtLeast(0)))
}

/** What Replace would do: routines updated in place (same name), routines added, and the names of routines removed. */
data class ReplaceEffect(val updates: Int, val adds: Int, val removes: List<String>)

/** What an import will do to the routines you already have, shown before anything is saved. */
data class ImportImpact(
    /** The plan being followed now, if any. */
    val old: PlanState?,
    /** Routines the new plan makes (days that are the same share one). */
    val routines: Int,
    /** Routines you have now. */
    val existing: Int,
    /** Of those, routines you made yourself (not from a plan or the starter routines). */
    val own: Int,
    val replaceAll: ReplaceEffect,
    val replaceKeepOwn: ReplaceEffect,
) {
    /** Anything to replace: the person chooses Replace or Keep both. */
    val asks get() = existing > 0
}

/** What an import did. */
data class ImportResult(val created: Int, val updated: Int, val removed: Int, val next: Int)

/** How to handle one exercise name from the file. */
sealed interface Match {
    data class Existing(val exercise: ExerciseEntity) : Match
    data object CreateCustom : Match
    data object Skip : Match
}

class PlanRepository(
    private val context: Context,
    private val db: StackUpDatabase,
    private val exercises: ExerciseRepository,
    private val routines: RoutineRepository,
) {
    private val meta = db.metaDao()
    private val json = Json { ignoreUnknownKeys = true }

    val state: Flow<PlanState?> = meta.observe(KEY).map { it?.let { s -> runCatching { json.decodeFromString(PlanState.serializer(), s) }.getOrNull() } }

    /** Plans set aside with their place kept (newest first), so you can go back to one. */
    val paused: Flow<List<PlanState>> = meta.observe(PAUSED).map { decodeList(it) }

    private fun decodeList(s: String?) = s?.let { runCatching { json.decodeFromString(LIST, it) }.getOrNull() }.orEmpty()
    private suspend fun pausedList() = decodeList(meta.get(PAUSED))
    private suspend fun putPaused(list: List<PlanState>) = if (list.isEmpty()) meta.delete(PAUSED) else meta.put(AppMetaEntity(PAUSED, json.encodeToString(LIST, list.take(MAX_PAUSED))))

    /** Sets [s] aside with its place, newest first; the same plan is kept once. */
    private suspend fun park(s: PlanState?) {
        s ?: return
        putPaused(listOf(s) + pausedList().filterNot { it.name == s.name && it.items == s.items })
    }

    private suspend fun save(s: PlanState?) = if (s == null) meta.delete(KEY) else meta.put(AppMetaEntity(KEY, json.encodeToString(PlanState.serializer(), s)))
    private suspend fun load(): PlanState? = meta.get(KEY)?.let { runCatching { json.decodeFromString(PlanState.serializer(), it) }.getOrNull() }

    /** Called when a workout is finished. Only a workout from the plan's current day moves it on; calling twice is safe. */
    suspend fun advanceAfter(sessionId: String) {
        val s = load() ?: return
        if (s.lastSession == sessionId) return
        val session = db.sessionDao().byId(sessionId) ?: return
        if (session.routineId == null || s.current?.routineId != session.routineId) return
        save(step(s).copy(lastSession = sessionId))
    }

    suspend fun skip() { load()?.let { save(step(it)) } }
    suspend fun choose(index: Int) { load()?.let { if (index in it.items.indices) save(it.copy(next = index)) } }
    /** Stops following the plan. It is set aside with its place, so it can be continued later; its routines stay. */
    suspend fun stop() = db.withTransaction { park(load()); save(null) }

    /** Follows [items] in order from the first. A plan being followed is set aside with its place. */
    suspend fun begin(name: String, items: List<PlanItem>) = db.withTransaction { park(load()); save(PlanState(name, items)) }

    /**
     * Continues the paused plan at [index] where it was left. The plan being followed now is set aside in its place.
     * Days whose routine has since been deleted become rest days. Returns false if none of its routines is left.
     */
    suspend fun resume(index: Int): Boolean = db.withTransaction {
        val list = pausedList()
        val s = list.getOrNull(index) ?: return@withTransaction false
        val live = db.routineDao().observeAll().first().map { it.id }.toSet()
        val fixed = s.copy(items = s.items.map { if (it.routineId != null && it.routineId !in live) PlanItem(null, "${it.title} (deleted)") else it })
        val rest = list.filterIndexed { i, _ -> i != index }
        if (fixed.items.none { it.routineId != null }) { putPaused(rest); return@withTransaction false }
        val now = load()
        putPaused(listOfNotNull(now) + rest.filterNot { now != null && it.name == now.name && it.items == now.items })
        save(fixed)
        true
    }

    /** Removes a paused plan from the list. Its routines stay in Routines. */
    suspend fun forget(index: Int) = db.withTransaction { putPaused(pausedList().filterIndexed { i, _ -> i != index }) }

    private fun step(s: PlanState): PlanState {
        val n = s.next + 1
        return if (n >= s.items.size) s.copy(next = 0, round = s.round + 1) else s.copy(next = n)
    }

    // ---- reading files ----

    suspend fun parseText(text: String, unit: MassUnit): ParsedPlan = withContext(Dispatchers.Default) { PlanParser.parse(PlanParser.table(text), unit) }

    suspend fun parseStream(input: InputStream, isXlsx: Boolean, unit: MassUnit): ParsedPlan = withContext(Dispatchers.IO) {
        if (isXlsx) {
            val rows = runCatching { Xlsx.read(input) }.getOrElse { return@withContext ParsedPlan("", emptyList(), listOf(io.github.harshaggarwal18.stackup.domain.plan.Issue(0, "This Excel file could not be read (${it.message}).", true))) }
            PlanParser.parse(rows, unit)
        } else {
            val bytes = readUpTo(input, PlanParser.MAX_CHARS + 1)
            PlanParser.parse(PlanParser.table(bytes.decodeToString()), unit)
        }
    }

    /** Matches each exercise in the file by id, exact name or nickname (accents and case ignored). */
    suspend fun match(plan: ParsedPlan): Map<String, ExerciseEntity?> = withContext(Dispatchers.IO) {
        val all = db.exerciseDao().allActive()
        val byId = all.associateBy { it.id.lowercase() }
        fun norm(x: String) = SearchQuery.fold(x).replace(Regex("[^a-z0-9]+"), " ").trim()
        val byName = all.associateBy { norm(it.name) }
        val aliases = db.exerciseDao().allAliases()
        val idOf = all.associateBy { it.id }
        val byAlias = aliases.mapNotNull { a -> idOf[a.exerciseId]?.let { norm(a.alias) to it } }.toMap()
        plan.exerciseRefs.associateWith { ref ->
            val f = norm(ref)
            byId[ref.trim().lowercase()] ?: byName[f] ?: byAlias[f] ?: byName[f.removeSuffix("s")] ?: byAlias[f.removeSuffix("s")]
        }
    }

    suspend fun suggestions(ref: String): List<ExerciseEntity> = withContext(Dispatchers.IO) {
        val ids = exercises.searchIds(ref)?.toList() ?: return@withContext emptyList()
        db.exerciseDao().byIds(ids.take(30)).sortedBy { ids.indexOf(it.id) }.take(5)
    }

    private fun key(x: String) = SearchQuery.fold(x).trim().replace(Regex("\\s+"), " ")

    /**
     * Which days build a routine and which reuse one. Days with the same name and the same exercises and sets share one routine,
     * so an 8-week plan whose weeks repeat makes 4 routines, not 32. [titles] is set on the day a routine is built from;
     * [owner] is that day's index for every day using it (null for rest days and days whose exercises were all left out).
     */
    private class Layout(val titles: List<String?>, val owner: List<Int?>) {
        val builders get() = titles.indices.filter { titles[it] != null }
    }

    private fun layout(plan: ParsedPlan, matches: Map<String, Match>): Layout {
        fun used(e: PlanExercise) = matches[e.ref].let { it != null && it != Match.Skip }
        val n = plan.days.size
        val titles = arrayOfNulls<String>(n)
        val owner = arrayOfNulls<Int>(n)
        val train = plan.days.indices.filter { i -> plan.days[i].let { !it.rest && it.exercises.any(::used) } }
        train.groupBy { key(plan.days[it].name) }.values.forEach { days ->
            val first = LinkedHashMap<List<Any?>, Int>()
            days.forEach { i ->
                val d = plan.days[i]
                val sig = listOf<Any?>(d.note) + d.exercises.filter(::used).map { listOf(key(it.ref), it.superset, it.groups, it.notes) }
                owner[i] = first.getOrPut(sig) { i }
            }
            first.values.forEach { i ->
                val d = plan.days[i]
                titles[i] = (if (first.size > 1 && plan.weeks > 1) "${d.name} · Week ${d.week}" else d.name).take(60)
            }
        }
        return Layout(titles.toList(), owner.toList())
    }

    /** Routines made by hand: not from an imported plan and not a starter routine. */
    private fun isOwn(r: RoutineEntity) = r.note.let { it == null || !(it.startsWith(PLAN_NOTE) || it.startsWith(STARTER_NOTE)) }

    private class Mapping(val old: PlanState?, val reuse: Map<Int, String>, val remove: List<RoutineEntity>, val kept: List<RoutineEntity>)

    /**
     * With [replace], each new routine reuses one with the same name (the followed plan's first) and every other routine is removed,
     * except, with [keepOwn], the ones made by hand, which are then left untouched. Without [replace], nothing is reused or removed.
     */
    private suspend fun mapping(plan: ParsedPlan, matches: Map<String, Match>, replace: Boolean, keepOwn: Boolean): Mapping {
        val old = load()
        val all = db.routineDao().observeAll().first()
        if (!replace) return Mapping(old, emptyMap(), emptyList(), all)
        val planIds = old?.items?.mapNotNull { it.routineId }?.toSet().orEmpty()
        val candidates = all.filter { !(keepOwn && isOwn(it)) }
        val pool = (candidates.filter { it.id in planIds } + candidates.filter { it.id !in planIds }).toMutableList()
        val reuse = HashMap<Int, String>()
        val lay = layout(plan, matches)
        lay.builders.forEach { i ->
            val k = key(lay.titles[i]!!)
            pool.firstOrNull { key(it.name) == k }?.let { hit -> reuse[i] = hit.id; pool.remove(hit) }
        }
        return Mapping(old, reuse, pool.toList(), all.filter { keepOwn && isOwn(it) })
    }

    /** What [import] would do, without changing anything. */
    suspend fun impact(plan: ParsedPlan, matches: Map<String, Match>): ImportImpact = withContext(Dispatchers.IO) {
        val made = layout(plan, matches).builders.size
        fun effect(m: Mapping) = ReplaceEffect(m.reuse.size, made - m.reuse.size, m.remove.map { it.name })
        val all = mapping(plan, matches, replace = true, keepOwn = false)
        val keep = mapping(plan, matches, replace = true, keepOwn = true)
        val existing = db.routineDao().observeAll().first()
        ImportImpact(all.old, made, existing.size, existing.count(::isOwn), effect(all), effect(keep))
    }

    /**
     * Makes the plan's routines and starts following it, in one transaction.
     * [replace]: routines with the same name are updated in place (their workout history stays linked) and every other routine is
     * removed, except, with [keepOwn], routines made by hand. A weight, rest time or note the file leaves blank keeps what the
     * updated routine had. Otherwise everything stays, and the old plan is paused with its place.
     * [keepPlace]: with [replace], carry on from the old plan's day and round instead of day 1.
     * Workouts, records and charts are never changed: each workout keeps its own copy of what was done.
     */
    suspend fun import(
        plan: ParsedPlan, matches: Map<String, Match>, unit: MassUnit,
        replace: Boolean = false, keepPlace: Boolean = false, keepOwn: Boolean = false,
    ): ImportResult = withContext(Dispatchers.IO) {
        require(plan.ok) { "The plan has errors." }
        db.withTransaction {
            val m = mapping(plan, matches, replace, keepOwn)
            val lay = layout(plan, matches)
            val created = HashMap<String, ExerciseEntity>()
            suspend fun exerciseFor(e: PlanExercise): ExerciseEntity? = when (val mt = matches[e.ref]) {
                is Match.Existing -> mt.exercise
                Match.CreateCustom -> created[e.ref] ?: run {
                    val (tracking, load) = inferTracking(e)
                    val id = exercises.createCustom(CustomExerciseInput(e.ref.trim().take(80), "custom", "other", tracking, load, 1, emptyList(), emptyList()))
                    db.exerciseDao().getById(id)!!.also { created[e.ref] = it }
                }
                Match.Skip, null -> null
            }
            val tints = RoutineTint.entries
            val built = HashMap<Int, String>()
            var updated = 0
            lay.builders.forEach { i ->
                val day = plan.days[i]
                val drafts = day.exercises.mapNotNull { pe ->
                    val ex = exerciseFor(pe) ?: return@mapNotNull null
                    val sets = pe.groups.flatMap { g -> List(g.sets) { RoutineSetDraft(setType = g.setType, target = target(g, ex, unit)) } }
                    val note = listOfNotNull(pe.notes, if (pe.groups.any { it.amrap }) "Last set: as many reps as you can" else null).joinToString("\n").ifEmpty { null }
                    RoutineExerciseDraft(
                        exerciseId = ex.id, name = ex.name, tracking = ex.tracking, load = ex.loadConvention, imageKey = ex.imageKey,
                        restS = pe.groups.firstNotNullOfOrNull { it.restS }, note = note, supersetKey = pe.superset?.toString(), sets = sets,
                    )
                }
                val note = listOfNotNull("$PLAN_NOTE${plan.name}”", day.note).joinToString("\n")
                val reuse = m.reuse[i]?.let { routines.load(it) }
                val draft = RoutineDraft(name = lay.titles[i]!!, note = note, tint = tints[built.size % tints.size], exercises = drafts)
                built[i] = routines.save(if (reuse == null) draft else { updated++; keepBlanks(draft.copy(id = reuse.id, tint = reuse.tint), reuse) })
            }
            val items = plan.days.mapIndexed { i, day ->
                val label = (if (plan.weeks > 1) "${day.name} · Week ${day.week}" else day.name).take(60)
                lay.owner[i]?.let { PlanItem(built.getValue(it), label) } ?: PlanItem(null, if (day.rest) label else "${day.name.take(45)} (no exercises)")
            }
            m.remove.forEach { routines.delete(it.id) }
            if (replace) {
                prunePaused(m.remove.map { it.id }.toSet())
                // The plan's routines first, in plan order, then any kept ones.
                routines.reorder(lay.builders.map { built.getValue(it) } + m.kept.map { it.id })
            } else park(m.old)
            val old = m.old
            val next = if (replace && keepPlace && old != null && items.isNotEmpty()) {
                // Same day number if it is still the same routine (weeks can share one), else where that routine is now.
                val r = old.current?.routineId
                val same = r?.let { id -> items.indexOfFirst { it.routineId == id } } ?: -1
                when {
                    old.next < items.size && (r == null || items[old.next].routineId == r) -> old.next
                    same >= 0 -> same
                    old.next < items.size -> old.next
                    else -> 0
                }
            } else 0
            save(
                if (replace && keepPlace && old != null) PlanState(plan.name, items, next = next, lastSession = old.lastSession, round = old.round)
                else PlanState(plan.name, items),
            )
            ImportResult(created = built.size - updated, updated = updated, removed = m.remove.size, next = next)
        }
    }

    /** Days of paused plans whose routine is in [deleted] become rest days; a paused plan with no routine left is dropped. */
    private suspend fun prunePaused(deleted: Set<String>) {
        if (deleted.isEmpty()) return
        putPaused(pausedList().mapNotNull { p -> without(p, deleted).takeIf { s -> s.items.any { it.routineId != null } } })
    }

    private fun without(s: PlanState, deleted: Set<String>) =
        s.copy(items = s.items.map { if (it.routineId != null && it.routineId in deleted) PlanItem(null, "${it.title.take(50)} (deleted)") else it })

    /** Deletes one routine. A plan day that used it becomes a rest day; a plan left with no routine stops. Workouts stay. */
    suspend fun deleteRoutine(id: String) = db.withTransaction {
        routines.delete(id)
        load()?.let { s -> val f = without(s, setOf(id)); save(f.takeIf { x -> x.items.any { it.routineId != null } }) }
        prunePaused(setOf(id))
    }

    /** Deletes every routine and stops following any plan, paused ones included. Workouts, records and charts stay. Returns how many. */
    suspend fun clearAllRoutines(): Int = withContext(Dispatchers.IO) {
        db.withTransaction {
            val all = db.routineDao().observeAll().first()
            all.forEach { routines.delete(it.id) }
            save(null)
            putPaused(emptyList())
            all.size
        }
    }

    /** Where the file leaves a weight, rest time or note blank, keeps what the same exercise had in [old]. */
    private fun keepBlanks(new: RoutineDraft, old: RoutineDraft): RoutineDraft {
        val pool = old.exercises.toMutableList()
        return new.copy(exercises = new.exercises.map { e ->
            val was = pool.firstOrNull { it.exerciseId == e.exerciseId }?.also { pool.remove(it) } ?: return@map e
            e.copy(
                restS = e.restS ?: was.restS,
                note = e.note ?: was.note,
                sets = e.sets.mapIndexed { i, st ->
                    val t = st.target
                    val prev = (was.sets.getOrNull(i) ?: was.sets.lastOrNull())?.target
                    if (prev != null && t.loadMg == null && t.pct1rmX10 == null && prev.loadMg != null) st.copy(target = t.copy(loadMg = prev.loadMg, loadUnit = prev.loadUnit, loadX100 = prev.loadX100)) else st
                },
            )
        })
    }

    private fun target(g: io.github.harshaggarwal18.stackup.domain.plan.PlanSetGroup, ex: ExerciseEntity, unit: MassUnit): SetTarget {
        var t = SetTarget(repsMin = g.repsMin, repsMax = g.repsMax, durationMs = g.durationMs, distanceMm = g.distanceMm, rpeX10 = g.rpeX10, rir = g.rir)
        when (val w = g.weight) {
            is WeightSpec.Load -> t = t.copy(loadMg = Units.massToMg(w.value, w.unit), loadUnit = if (w.unit == MassUnit.KG) EnteredUnit.KG else EnteredUnit.LB, loadX100 = x100(w.value))
            is WeightSpec.Bodyweight -> w.added?.let { a -> t = t.copy(loadMg = Units.massToMg(a, w.unit), loadUnit = if (w.unit == MassUnit.KG) EnteredUnit.KG else EnteredUnit.LB, loadX100 = x100(a)) }
            is WeightSpec.Percent -> t = t.copy(pct1rmX10 = w.x10)
            null -> Unit
        }
        if (ex.tracking == Tracking.ASSISTED_REPS) t = t.copy(loadMg = null, loadUnit = null, loadX100 = null)
        return t
    }

    private fun x100(v: java.math.BigDecimal) = v.setScale(2, java.math.RoundingMode.HALF_EVEN).unscaledValue().longValueExact()

    private fun inferTracking(e: PlanExercise): Pair<Tracking, LoadConvention> {
        val g = e.groups
        return when {
            g.any { it.distanceMm != null } && g.any { it.durationMs != null } -> Tracking.DISTANCE_DURATION to LoadConvention.NONE
            g.any { it.distanceMm != null } -> Tracking.DISTANCE to LoadConvention.NONE
            g.any { it.durationMs != null } && g.none { it.repsMin != null } -> Tracking.DURATION to LoadConvention.BODYWEIGHT_PLUS
            g.any { it.weight is WeightSpec.Load || it.weight is WeightSpec.Percent } -> Tracking.WEIGHT_REPS to LoadConvention.TOTAL
            else -> Tracking.BODYWEIGHT_REPS to LoadConvention.BODYWEIGHT_PLUS
        }
    }

    // ---- template and AI instructions ----

    suspend fun exerciseList(): List<List<String>> = withContext(Dispatchers.IO) {
        val aliases = db.exerciseDao().allAliases().groupBy({ it.exerciseId }, { it.alias })
        db.exerciseDao().allActive().sortedBy { it.id }.map { listOf(it.id, it.name, aliases[it.id].orEmpty().joinToString("; ")) }
    }

    suspend fun aiPrompt(): String = withContext(Dispatchers.IO) {
        val template = context.assets.open("plan/ai_prompt_v1.txt").bufferedReader().use { it.readText() }
        template.replace("{{EXERCISE_LIST}}", exerciseList().joinToString("\n") { r -> r.filter { it.isNotEmpty() }.joinToString(", ") })
    }

    suspend fun writeTemplate(out: OutputStream) = withContext(Dispatchers.IO) {
        val header = PlanParser.COLUMNS
        val howTo = listOf(listOf("column", "required", "what to write")) + HOW_TO
        Xlsx.write(out, listOf(
            "Plan" to listOf(header),
            "How to fill" to howTo,
            "Exercises" to listOf(listOf("id", "name", "nicknames")) + exerciseList(),
            "Example" to listOf(header) + EXAMPLE.map { r -> header.map { r[it].orEmpty() } },
        ))
    }

    /**
     * Writes your routines into the same template, one routine per day (in the plan's order if you follow a plan),
     * so an AI or trainer can change them and you can import the result again.
     */
    suspend fun exportRoutines(out: OutputStream, unit: MassUnit): Int = withContext(Dispatchers.IO) {
        val plan = load()
        val all = db.routineDao().observeAll().first()
        val ordered = plan?.items?.mapNotNull { it.routineId }?.distinct()?.mapNotNull { id -> all.firstOrNull { it.id == id } }?.takeIf { it.isNotEmpty() } ?: all
        val header = PlanParser.COLUMNS
        val rows = ArrayList<List<String>>()
        rows += header
        val planName = plan?.name ?: "My routines"
        ordered.forEachIndexed { i, r ->
            val draft = routines.load(r.id) ?: return@forEachIndexed
            val dayName = draft.name.take(40)
            if (!draft.note.isNullOrBlank()) rows += cells(header, mapOf("plan" to planName, "day" to "${i + 1}", "day_name" to dayName, "notes" to draft.note.take(200)))
            draft.exercises.forEachIndexed { order, e ->
                // Consecutive identical sets become one row with a set count.
                val groups = ArrayList<Pair<RoutineSetDraft, Int>>()
                e.sets.forEach { st -> val last = groups.lastOrNull(); if (last != null && last.first.setType == st.setType && last.first.target == st.target) groups[groups.lastIndex] = last.first to last.second + 1 else groups += st to 1 }
                groups.forEachIndexed { gi, (st, n) ->
                    val t = st.target
                    val m = HashMap<String, String>()
                    m["plan"] = planName; m["day"] = "${i + 1}"; m["day_name"] = dayName; m["order"] = "${order + 1}"
                    e.supersetKey?.let { m["superset"] = it.take(1).uppercase() }
                    m["exercise"] = e.name; m["sets"] = "$n"
                    m["reps"] = when { t.repsMin == null -> ""; t.repsMax == null || t.repsMax == t.repsMin -> "${t.repsMin}"; else -> "${t.repsMin}-${t.repsMax}" }
                    when {
                        t.pct1rmX10 != null -> m["weight"] = java.math.BigDecimal.valueOf(t.pct1rmX10.toLong(), 1).stripTrailingZeros().toPlainString() + "%"
                        t.loadMg != null -> {
                            val (v, u) = if (t.loadX100 != null && t.loadUnit != null) java.math.BigDecimal.valueOf(t.loadX100, 2) to (if (t.loadUnit == EnteredUnit.LB) MassUnit.LB else MassUnit.KG)
                                else Units.mgToMass(t.loadMg, unit).setScale(2, java.math.RoundingMode.HALF_EVEN) to unit
                            val num = v.stripTrailingZeros().toPlainString()
                            m["weight"] = if (e.load == LoadConvention.BODYWEIGHT_PLUS) "BW+$num" else num
                            m["unit"] = u.symbol
                        }
                        e.tracking == Tracking.BODYWEIGHT_REPS -> m["weight"] = "BW"
                    }
                    t.durationMs?.let { m["time"] = (it / 1000).let { s -> if (s >= 60) "%d:%02d".format(s / 60, s % 60) else "$s" } }
                    t.distanceMm?.let { m["distance"] = if (it >= 1_000_000) java.math.BigDecimal.valueOf(it, 6).stripTrailingZeros().toPlainString() + " km" else java.math.BigDecimal.valueOf(it, 3).stripTrailingZeros().toPlainString() + " m" }
                    t.rpeX10?.let { m["rpe"] = java.math.BigDecimal.valueOf(it.toLong(), 1).stripTrailingZeros().toPlainString() }
                    t.rir?.let { m["rir"] = "$it" }
                    if (gi == 0) e.restS?.let { m["rest"] = "%d:%02d".format(it / 60, it % 60) }
                    if (st.setType != io.github.harshaggarwal18.stackup.data.db.entity.SetType.NORMAL) m["set_type"] = st.setType.name.lowercase()
                    if (gi == 0) e.note?.let { m["notes"] = it.replace('\n', ' ').take(200) }
                    rows += cells(header, m)
                }
            }
        }
        Xlsx.write(out, listOf(
            "Plan" to rows,
            "How to fill" to listOf(listOf("column", "required", "what to write")) + HOW_TO,
            "Exercises" to listOf(listOf("id", "name", "nicknames")) + exerciseList(),
        ))
        ordered.size
    }

    private fun cells(header: List<String>, m: Map<String, String>) = header.map { m[it].orEmpty() }

    companion object {
        private const val KEY = "active_plan"
        /** Start of the note on routines made from a plan; [STARTER_NOTE] starts the starter routines' note. */
        const val PLAN_NOTE = "From plan “"
        const val STARTER_NOTE = "Starter routine"
        private const val PAUSED = "paused_plans"
        private const val MAX_PAUSED = 8
        private val LIST = ListSerializer(PlanState.serializer())
        val HOW_TO = listOf(
            listOf("plan", "first row", "Plan name, up to 60 characters."),
            listOf("week", "no", "Week number 1-52. Leave blank if the same week repeats."),
            listOf("day", "yes", "Day number inside the week, 1-14."),
            listOf("day_name", "yes", "Name of that day's workout, e.g. Push A. Same on every row of the day. Rest with no exercise = rest day."),
            listOf("order", "yes", "Exercise position in the day, 1, 2, 3. Same order and exercise on two rows = warm-up sets then working sets."),
            listOf("superset", "no", "A letter (A, B...) on exercises done back to back."),
            listOf("exercise", "yes", "A name or nickname from the Exercises sheet, or its id (e.g. BB03). Anything else: the app asks you."),
            listOf("sets", "yes", "Number of sets in this row, 1-20."),
            listOf("reps", "no", "8, 8-12 or AMRAP. Blank for timed or distance work."),
            listOf("weight", "no", "A number (62.5), BW, BW+10, or 70% (of your estimated 1-rep max). Blank = you choose."),
            listOf("unit", "no", "kg or lb. Blank = the unit set in the app."),
            listOf("time", "no", "Seconds (45) or m:ss (0:45, 30:00)."),
            listOf("distance", "no", "400 m, 5 km or 3 mi."),
            listOf("rpe", "no", "Target effort 1-10 (halves allowed). Use rpe or rir, not both."),
            listOf("rir", "no", "Reps in reserve, 0-5."),
            listOf("rest", "no", "Rest after each set: seconds or m:ss."),
            listOf("set_type", "no", "Blank (normal), warmup, drop or failure."),
            listOf("notes", "no", "A short cue, up to 200 characters. A row with only notes = a note for the whole day."),
        )
        private fun r(vararg p: Pair<String, String>) = p.toMap()
        val EXAMPLE = listOf(
            r("plan" to "Starter Full Body", "day" to "1", "day_name" to "Full Body A", "order" to "1", "exercise" to "Barbell Back Squat", "sets" to "2", "reps" to "8", "weight" to "40", "unit" to "kg", "rest" to "1:00", "set_type" to "warmup"),
            r("day" to "1", "day_name" to "Full Body A", "order" to "1", "exercise" to "Barbell Back Squat", "sets" to "3", "reps" to "5-8", "weight" to "60", "unit" to "kg", "rpe" to "8", "rest" to "2:30", "notes" to "Brace before each rep"),
            r("day" to "1", "day_name" to "Full Body A", "order" to "2", "exercise" to "Barbell Bench Press", "sets" to "3", "reps" to "6-10", "weight" to "70%", "rest" to "2:00"),
            r("day" to "1", "day_name" to "Full Body A", "order" to "3", "superset" to "A", "exercise" to "Seated Cable Row", "sets" to "3", "reps" to "10-12", "rest" to "1:30"),
            r("day" to "1", "day_name" to "Full Body A", "order" to "4", "superset" to "A", "exercise" to "Plank", "sets" to "3", "time" to "0:45"),
            r("day" to "2", "day_name" to "Rest"),
            r("day" to "3", "day_name" to "Full Body B", "order" to "1", "exercise" to "Deadlift (Conventional)", "sets" to "3", "reps" to "5", "rir" to "2", "rest" to "3:00"),
            r("day" to "3", "day_name" to "Full Body B", "order" to "2", "exercise" to "Pull-Up", "sets" to "3", "reps" to "AMRAP", "weight" to "BW"),
            r("day" to "3", "day_name" to "Full Body B", "order" to "3", "exercise" to "Overhead Press (Standing)", "sets" to "3", "reps" to "8-10", "rest" to "2:00"),
            r("day" to "3", "day_name" to "Full Body B", "order" to "4", "exercise" to "Treadmill Running", "sets" to "1", "time" to "20:00", "distance" to "3 km"),
        )
    }
}

/** Reads at most [limit] bytes (InputStream.readNBytes needs API 33). */
internal fun readUpTo(input: java.io.InputStream, limit: Int): ByteArray {
    val out = java.io.ByteArrayOutputStream()
    val buf = ByteArray(8192)
    while (out.size() < limit) {
        val n = input.read(buf, 0, minOf(buf.size, limit - out.size()))
        if (n < 0) break
        out.write(buf, 0, n)
    }
    return out.toByteArray()
}
