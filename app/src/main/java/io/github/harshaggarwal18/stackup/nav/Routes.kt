package io.github.harshaggarwal18.stackup.nav

import kotlinx.serialization.Serializable

@Serializable data object TodayRoute
@Serializable data object RoutinesRoute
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
