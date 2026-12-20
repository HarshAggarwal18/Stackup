package io.github.harshaggarwal18.stackup.data.start

import io.github.harshaggarwal18.stackup.data.db.StackUpDatabase
import io.github.harshaggarwal18.stackup.data.db.entity.SetTarget
import io.github.harshaggarwal18.stackup.data.plan.PlanItem
import io.github.harshaggarwal18.stackup.data.plan.PlanRepository
import io.github.harshaggarwal18.stackup.data.repo.RoutineDraft
import io.github.harshaggarwal18.stackup.data.repo.RoutineExerciseDraft
import io.github.harshaggarwal18.stackup.data.repo.RoutineRepository
import io.github.harshaggarwal18.stackup.data.repo.RoutineSetDraft
import io.github.harshaggarwal18.stackup.domain.start.StarterPlans
import io.github.harshaggarwal18.stackup.domain.start.TrainPlace

/** Turns a starter plan into real routines and follows it as the active plan. */
class StarterRepository(private val db: StackUpDatabase, private val routines: RoutineRepository, private val plans: PlanRepository) {
    data class Created(val planName: String, val routines: List<Pair<String, String>>)

    /** Creates the routines (exercises missing from the catalog are left out) and starts the plan at its first day. */
    suspend fun create(
        place: TrainPlace, daysPerWeek: Int,
        goal: io.github.harshaggarwal18.stackup.domain.start.TrainGoal = io.github.harshaggarwal18.stackup.domain.start.TrainGoal.MUSCLE,
        experience: io.github.harshaggarwal18.stackup.domain.start.Experience = io.github.harshaggarwal18.stackup.domain.start.Experience.SOME,
    ): Created {
        val plan = StarterPlans.forPlace(place, daysPerWeek, goal, experience)
        val made = plan.routines.map { r ->
            val exercises = r.exercises.mapNotNull { s ->
                val e = db.exerciseDao().getById(s.id) ?: return@mapNotNull null
                val target = SetTarget(repsMin = s.repsMin, repsMax = s.repsMax, durationMs = s.seconds?.let { it * 1000L })
                RoutineExerciseDraft(
                    exerciseId = e.id, name = e.name, tracking = e.tracking, load = e.loadConvention, imageKey = e.imageKey,
                    sets = List(s.sets) { RoutineSetDraft(target = target) },
                )
            }
            val id = routines.save(RoutineDraft(name = r.name, tint = r.tint, note = "Starter routine. Change, add or remove anything.", exercises = exercises))
            id to r.name
        }
        plans.begin(plan.name, made.map { (id, name) -> PlanItem(id, name) })
        return Created(plan.name, made)
    }
}
