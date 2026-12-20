package io.github.harshaggarwal18.stackup.domain.start

import io.github.harshaggarwal18.stackup.data.db.entity.RoutineTint

/** Where someone trains; picks the exercises of their starter routines. */
enum class TrainPlace(val title: String, val note: String) {
    GYM("At a gym", "Barbells, dumbbells and machines"),
    DUMBBELLS("At home with dumbbells", "A pair of dumbbells is enough"),
    BODYWEIGHT("At home, no equipment", "Dand, baithak, push-ups and more"),
    YOGA("Yoga and mobility", "Surya Namaskar, asanas and stretches"),
}

/** What the person mostly wants; picks the starting rep ranges. Labels only, not a prescription. */
enum class TrainGoal(val title: String, val note: String) {
    STRENGTH("Strength", "Heavier weights, fewer reps"),
    MUSCLE("Muscle", "Moderate weights, about 8 to 12 reps"),
    GENERAL("General fitness", "Lighter weights, more reps"),
}

/** How long the person has trained; picks how many sets the starter routines begin with. */
enum class Experience(val title: String, val note: String) {
    NEW("New to this", "2 sets of each to start"),
    SOME("Under a year", "3 sets of each"),
    YEARS("A year or more", "An extra set on the first two lifts"),
}

/** One exercise in a starter routine: [sets] of [repsMin]–[repsMax] reps, or of [seconds] for holds. */
data class StarterExercise(val id: String, val sets: Int, val repsMin: Int? = null, val repsMax: Int? = null, val seconds: Int? = null)

data class StarterRoutine(val name: String, val tint: RoutineTint, val exercises: List<StarterExercise>)

/** The routines, in the order the plan runs them. */
data class StarterPlan(val name: String, val routines: List<StarterRoutine>)

/**
 * Editable starting points so a new person never faces an empty app. Common set and rep ranges, no weights:
 * the person chooses every load, and can change or delete anything. Not a training prescription.
 */
object StarterPlans {
    private fun reps(id: String, min: Int, max: Int, sets: Int = 3) = StarterExercise(id, sets, repsMin = min, repsMax = max)
    private fun hold(id: String, seconds: Int, sets: Int = 3) = StarterExercise(id, sets, seconds = seconds)

    private val gymFullA = StarterRoutine("Full body A", RoutineTint.TEAL, listOf(
        reps("BB01", 6, 10), reps("BB03", 6, 10), reps("MC20", 8, 12), reps("DB06", 8, 12), reps("MC06", 10, 15), hold("CO01", 30),
    ))
    private val gymFullB = StarterRoutine("Full body B", RoutineTint.CORAL, listOf(
        reps("BB09", 8, 10), reps("MC18", 8, 12), reps("DB01", 8, 12), reps("MC01", 10, 15), reps("DB08", 12, 15), reps("DB15", 10, 12),
    ))
    private val gymUpperA = StarterRoutine("Upper A", RoutineTint.TEAL, listOf(
        reps("BB03", 6, 10), reps("BB11", 6, 10), reps("DB06", 8, 12), reps("MC18", 8, 12), reps("DB15", 10, 12), reps("CB04", 10, 12),
    ))
    private val gymLowerA = StarterRoutine("Lower A", RoutineTint.GOLD, listOf(
        reps("BB01", 6, 10), reps("BB09", 8, 10), reps("MC01", 10, 12), reps("MC06", 10, 15), reps("MC08", 10, 15), hold("CO01", 30),
    ))
    private val gymUpperB = StarterRoutine("Upper B", RoutineTint.CORAL, listOf(
        reps("DB01", 8, 12), reps("CB01", 8, 12), reps("BB10", 6, 10), reps("MC19", 8, 12), reps("DB08", 12, 15), reps("DB16", 10, 12),
    ))
    private val gymLowerB = StarterRoutine("Lower B", RoutineTint.SPROUT, listOf(
        reps("BB07", 5, 8), reps("DB24", 8, 12), reps("MC05", 10, 15), reps("MC07", 10, 15), reps("BB13", 8, 12), reps("CB13", 10, 15),
    ))
    private val gymPush = StarterRoutine("Push", RoutineTint.CORAL, listOf(
        reps("BB03", 6, 10), reps("BB10", 6, 10), reps("BB04", 8, 12), reps("DB08", 12, 15), reps("CB05", 10, 12), reps("MC14", 10, 15),
    ))
    private val gymPull = StarterRoutine("Pull", RoutineTint.TEAL, listOf(
        reps("BB07", 5, 8), reps("MC18", 8, 12), reps("BB11", 8, 10), reps("CB08", 12, 15), reps("BB16", 8, 12), reps("DB16", 10, 12),
    ))
    private val gymLegs = StarterRoutine("Legs", RoutineTint.GOLD, listOf(
        reps("BB01", 6, 10), reps("BB09", 8, 10), reps("MC01", 10, 12), reps("MC06", 10, 15), reps("MC08", 10, 15), hold("CO01", 30),
    ))

    private val dbFullA = StarterRoutine("Dumbbell full body A", RoutineTint.TEAL, listOf(
        reps("DB22", 8, 12), reps("DB01", 8, 12), reps("DB12", 8, 12), reps("DB06", 8, 12), reps("DB23", 8, 12), hold("CO01", 30),
    ))
    private val dbFullB = StarterRoutine("Dumbbell full body B", RoutineTint.CORAL, listOf(
        reps("DB24", 8, 12), reps("BW01", 8, 15), reps("DB10", 12, 15), reps("DB08", 12, 15), reps("DB15", 10, 12), reps("BW17", 12, 15),
    ))
    private val dbUpper = StarterRoutine("Dumbbell upper", RoutineTint.TEAL, listOf(
        reps("DB01", 8, 12), reps("DB12", 8, 12), reps("DB06", 8, 12), reps("DB08", 12, 15), reps("DB15", 10, 12), reps("DB20", 10, 12),
    ))
    private val dbLower = StarterRoutine("Dumbbell lower", RoutineTint.GOLD, listOf(
        reps("DB22", 8, 12), reps("DB23", 8, 12), reps("DB24", 8, 12), reps("DB31", 12, 15), reps("BW17", 12, 15), hold("CO01", 30),
    ))

    private val desi = StarterRoutine("Desi strength", RoutineTint.GOLD, listOf(
        reps("IN01", 10, 20), reps("IN02", 15, 30), reps("BW14", 10, 12), reps("BW17", 12, 20), hold("CO01", 30),
    ))
    private val bodyweight = StarterRoutine("Bodyweight full body", RoutineTint.TEAL, listOf(
        reps("BW01", 8, 15), reps("BW12", 15, 20), reps("BW33", 12, 15), reps("BW45", 10, 12), reps("BW22", 20, 30), reps("CO15", 10, 12),
    ))
    private val suryaMobility = StarterRoutine("Surya Namaskar and mobility", RoutineTint.SPROUT, listOf(
        reps("YS00", 3, 5), reps("MO10", 5, 8, sets = 2), reps("MO01", 8, 10, sets = 2), hold("MO02", 30, sets = 2), hold("MO04", 30, sets = 2),
    ))

    private val surya = StarterRoutine("Surya Namaskar", RoutineTint.GOLD, listOf(
        reps("MO01", 8, 10, sets = 1), reps("YS00", 3, 6), hold("YO01", 30, sets = 1), hold("YO07", 60, sets = 1),
    ))
    private val standing = StarterRoutine("Standing asanas", RoutineTint.TEAL, listOf(
        hold("YO01", 30, 2), hold("YO02", 30, 2), hold("YO03", 30, 2), hold("YO05", 30, 2), hold("YO06", 30, 2),
    ))
    private val floor = StarterRoutine("Floor asanas and stretch", RoutineTint.SPROUT, listOf(
        hold("YO08", 30, 2), hold("YO12", 30, 2), hold("YO15", 30, 2), hold("YO13", 30, 2), hold("YO07", 60, 1),
    ))

    /**
     * Starter plan for [place] and [daysPerWeek] training days (full body for 2–3 days, splits for more),
     * with rep ranges from [goal] and set counts from [experience]. Goal changes only weighted plans (gym, dumbbells);
     * holds and bodyweight or yoga ranges stay as they are.
     */
    fun forPlace(place: TrainPlace, daysPerWeek: Int, goal: TrainGoal = TrainGoal.MUSCLE, experience: Experience = Experience.SOME): StarterPlan =
        tailor(base(place, daysPerWeek), place, goal, experience)

    internal fun tailor(plan: StarterPlan, place: TrainPlace, goal: TrainGoal, experience: Experience): StarterPlan {
        val weighted = place == TrainPlace.GYM || place == TrainPlace.DUMBBELLS
        return plan.copy(routines = plan.routines.map { r ->
            r.copy(exercises = r.exercises.mapIndexed { i, e ->
                var x = e
                if (weighted && e.repsMin != null && e.repsMax != null) x = when (goal) {
                    TrainGoal.STRENGTH -> { val lo = (e.repsMin - 2).coerceAtLeast(3); x.copy(repsMin = lo, repsMax = (e.repsMax - 2).coerceAtLeast(lo + 1)) }
                    TrainGoal.MUSCLE -> x
                    TrainGoal.GENERAL -> x.copy(repsMin = e.repsMin + 2, repsMax = e.repsMax + 3)
                }
                x = when (experience) {
                    Experience.NEW -> x.copy(sets = x.sets.coerceAtMost(2))
                    Experience.SOME -> x
                    Experience.YEARS -> if (weighted && i < 2 && x.seconds == null) x.copy(sets = x.sets + 1) else x
                }
                x
            })
        })
    }

    private fun base(place: TrainPlace, daysPerWeek: Int): StarterPlan = when (place) {
        TrainPlace.GYM -> when {
            daysPerWeek <= 3 -> StarterPlan("Gym full body", listOf(gymFullA, gymFullB))
            daysPerWeek == 4 -> StarterPlan("Gym upper and lower", listOf(gymUpperA, gymLowerA, gymUpperB, gymLowerB))
            else -> StarterPlan("Gym push, pull, legs", listOf(gymPush, gymPull, gymLegs))
        }
        TrainPlace.DUMBBELLS -> if (daysPerWeek <= 3) StarterPlan("Dumbbells at home", listOf(dbFullA, dbFullB))
        else StarterPlan("Dumbbells upper and lower", listOf(dbUpper, dbLower))
        TrainPlace.BODYWEIGHT -> if (daysPerWeek <= 3) StarterPlan("Home, no equipment", listOf(desi, bodyweight))
        else StarterPlan("Home, no equipment", listOf(desi, bodyweight, suryaMobility))
        TrainPlace.YOGA -> if (daysPerWeek <= 2) StarterPlan("Yoga and mobility", listOf(surya, floor))
        else StarterPlan("Yoga and mobility", listOf(surya, standing, floor))
    }

    /** Every routine of every plan, for checks against the catalog. */
    fun all(): List<StarterRoutine> = TrainPlace.entries.flatMap { p -> (2..6).flatMap { forPlace(p, it).routines } }.distinctBy { it.name }
}
