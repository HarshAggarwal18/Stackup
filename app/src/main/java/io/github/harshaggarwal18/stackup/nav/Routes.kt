package io.github.harshaggarwal18.stackup.nav

import kotlinx.serialization.Serializable

/** Train tab; [tab] = index into TrainTab (Today, Routines, Exercises). */
@Serializable data class TrainRoute(val tab: Int = 0)
@Serializable data object HistoryRoute
@Serializable data object ProgressRoute
@Serializable data object SettingsRoute
@Serializable data class LibraryRoute(val pick: Boolean = false)
@Serializable data class ExerciseRoute(val id: String)
@Serializable data object CustomExerciseRoute
@Serializable data class RoutineEditRoute(val id: String? = null)
@Serializable data class WorkoutRoute(val id: String)
@Serializable data class SummaryRoute(val id: String)
@Serializable data class SessionRoute(val id: String)
@Serializable data object BodyRoute
@Serializable data object PhotosRoute
@Serializable data object StepsRoute
@Serializable data object PlatesRoute
@Serializable data object BackupRoute
@Serializable data object PlanImportRoute
/** First-run setup; [starter] = only add starter routines (opened from Routines). */
@Serializable data class SetupRoute(val starter: Boolean = false)
@Serializable data object FeaturesRoute
