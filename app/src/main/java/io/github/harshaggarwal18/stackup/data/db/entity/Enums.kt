package io.github.harshaggarwal18.stackup.data.db.entity

/** What a set records. Decides which fields the set row shows and which analytics apply. */
enum class Tracking {
    /** load + reps; counts in weighted volume */
    WEIGHT_REPS,
    /** reps, optional added load (push-up, dand, baithak, weighted pull-up) */
    BODYWEIGHT_REPS,
    /** assistance load + reps; assistance is never counted as lifted volume */
    ASSISTED_REPS,
    /** time, optional added load (plank, yoga hold) */
    DURATION,
    /** distance + time (run, cycle, row) */
    DISTANCE_DURATION,
    /** distance per attempt (long jump, shot put) */
    DISTANCE,
    /** counted rounds (Surya Namaskar rounds, skips) */
    REPS_ONLY,
}

/** How a logged load relates to the weight moved. See docs/ANALYTICS.md. */
enum class LoadConvention { TOTAL, PER_IMPLEMENT, BODYWEIGHT_PLUS, ASSISTED, NONE }

enum class ExerciseSource { STACKUP, WGER, USER }

enum class Muscle {
    CHEST, SHOULDERS, BICEPS, TRICEPS, FOREARMS, BACK_LATS, TRAPS_NECK, LOWER_BACK,
    ABS, OBLIQUES, GLUTES, QUADRICEPS, HAMSTRINGS, CALVES, HIPS_ADDUCTORS,
}

enum class MuscleRole { PRIMARY, SECONDARY }

enum class SetType { NORMAL, WARMUP, DROP, FAILURE }

enum class SessionStatus { ACTIVE, FINISHED, DISCARDED }

enum class RoutineTint { TEAL, CORAL, GOLD, SPROUT }

enum class MeasurementKind {
    BODY_WEIGHT, WAIST, CHEST, HIPS, ARM_L, ARM_R, THIGH_L, THIGH_R, CALF_L, CALF_R, CUSTOM,
}

enum class CustomUnitKind { LENGTH, NUMBER }

enum class PhotoPose { FRONT, SIDE, BACK }

enum class TimerState { IDLE, RUNNING, PAUSED, DONE }

enum class EnteredUnit { KG, LB, CM, IN, KM, MI, M }
