package io.github.harshaggarwal18.stackup.nav

import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavBackStackEntry
import androidx.navigation.NavDestination.Companion.hasRoute
import androidx.navigation.NavHostController
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.toRoute
import io.github.harshaggarwal18.stackup.data.prefs.Settings
import io.github.harshaggarwal18.stackup.ui.common.appContainer
import io.github.harshaggarwal18.stackup.ui.components.StackNavBar
import io.github.harshaggarwal18.stackup.ui.components.TopTab
import io.github.harshaggarwal18.stackup.ui.history.HistoryScreen
import io.github.harshaggarwal18.stackup.ui.history.SessionScreen
import io.github.harshaggarwal18.stackup.ui.library.CustomExerciseScreen
import io.github.harshaggarwal18.stackup.ui.library.ExerciseScreen
import io.github.harshaggarwal18.stackup.ui.library.LibraryScreen
import io.github.harshaggarwal18.stackup.ui.progress.ProgressScreen
import io.github.harshaggarwal18.stackup.ui.routines.RoutineEditScreen
import io.github.harshaggarwal18.stackup.ui.routines.RoutinesScreen
import io.github.harshaggarwal18.stackup.ui.settings.SettingsScreen
import io.github.harshaggarwal18.stackup.ui.setup.SetupExit
import io.github.harshaggarwal18.stackup.ui.setup.SetupScreen
import io.github.harshaggarwal18.stackup.ui.help.FeaturesScreen
import io.github.harshaggarwal18.stackup.ui.start.StartKind
import io.github.harshaggarwal18.stackup.ui.start.rememberStarter
import io.github.harshaggarwal18.stackup.ui.theme.StackUpTheme
import io.github.harshaggarwal18.stackup.ui.today.TodayScreen
import io.github.harshaggarwal18.stackup.ui.workout.SummaryScreen
import io.github.harshaggarwal18.stackup.ui.workout.WorkoutScreen

private fun TopTab.route(): Any = when (this) {
    TopTab.Today -> TodayRoute
    TopTab.Routines -> RoutinesRoute
    TopTab.History -> HistoryRoute
    TopTab.Progress -> ProgressRoute
}

private const val PICKED = "picked_exercise_ids"

/** Ids the library picker handed back to this screen, if any. */
@Composable
private fun NavBackStackEntry.picked(): List<String>? {
    val v by savedStateHandle.getStateFlow<ArrayList<String>?>(PICKED, null).collectAsStateWithLifecycle()
    return v
}

@Composable
fun StackUpRoot(settings: Settings, onSettingsChange: ((Settings) -> Settings) -> Unit, nav: NavHostController = rememberNavController()) {
    val entry by nav.currentBackStackEntryAsState()
    val dest = entry?.destination
    val tab = TopTab.entries.firstOrNull { t -> dest?.hasRoute(t.route()::class) == true }
    val container = appContainer()
    val active by container.workouts.active.collectAsStateWithLifecycle(null)
    val openWorkout = { id: String -> nav.navigate(WorkoutRoute(id)) { launchSingleTop = true } }
    val starter = rememberStarter(openWorkout)
    val openSettings = { nav.navigate(SettingsRoute) { launchSingleTop = true } }
    val openSession = { id: String -> nav.navigate(SessionRoute(id)) }
    val switchTab = { t: TopTab ->
        nav.navigate(t.route()) {
            popUpTo<TodayRoute> { saveState = true }
            launchSingleTop = true
            restoreState = true
        }
    }
    // Chosen once: setup changes settings while it runs, and the graph must not reset under it.
    val start: Any = remember { if (settings.setupDone) TodayRoute else SetupRoute() }
    val openFeatures = { nav.navigate(FeaturesRoute) { launchSingleTop = true } }
    Column(Modifier.fillMaxSize().background(StackUpTheme.colors.bg)) {
        Box(Modifier.weight(1f).fillMaxWidth()) {
            val reduced = StackUpTheme.reducedMotion
            NavHost(
                nav, startDestination = start,
                // Short fades instead of the 0.7 s default; none at all when Android's "Remove animations" is on.
                enterTransition = { if (reduced) EnterTransition.None else fadeIn(tween(180)) },
                exitTransition = { if (reduced) ExitTransition.None else fadeOut(tween(120)) },
                popEnterTransition = { if (reduced) EnterTransition.None else fadeIn(tween(180)) },
                popExitTransition = { if (reduced) ExitTransition.None else fadeOut(tween(120)) },
            ) {
                composable<SetupRoute> { e ->
                    val firstRun = !e.toRoute<SetupRoute>().starter
                    SetupScreen(settings, starterOnly = !firstRun) { exit ->
                        if (firstRun) nav.navigate(TodayRoute) { popUpTo<SetupRoute> { inclusive = true } } else nav.popBackStack()
                        when (exit) {
                            SetupExit.Today -> Unit
                            is SetupExit.StartRoutine -> starter.start(StartKind.Routine(exit.routineId))
                            SetupExit.ImportPlan -> nav.navigate(PlanImportRoute)
                            SetupExit.Features -> openFeatures()
                        }
                    }
                }
                composable<FeaturesRoute> { FeaturesScreen(onBack = { nav.popBackStack() }) }
                composable<TodayRoute> {
                    TodayScreen(openSettings, openWorkout, openSession, onOpenRoutines = { switchTab(TopTab.Routines) },
                        onOpenSteps = { nav.navigate(StepsRoute) }, onOpenPlan = { nav.navigate(PlanImportRoute) },
                        onOpenSetup = { nav.navigate(SetupRoute(starter = true)) }, onOpenFeatures = openFeatures,
                        onOpenBody = { nav.navigate(BodyRoute) }, onNewRoutine = { nav.navigate(RoutineEditRoute()) })
                }
                composable<RoutinesRoute> {
                    RoutinesScreen(openSettings, onOpenLibrary = { nav.navigate(LibraryRoute()) }, onEdit = { nav.navigate(RoutineEditRoute(it)) }, onOpenWorkout = openWorkout,
                        onOpenStarters = { nav.navigate(SetupRoute(starter = true)) }, onOpenPlan = { nav.navigate(PlanImportRoute) })
                }
                composable<HistoryRoute> { HistoryScreen(openSettings, openSession) }
                composable<ProgressRoute> {
                    ProgressScreen(
                        settings, onOpenSettings = openSettings, onOpenExercise = { nav.navigate(ExerciseRoute(it)) },
                        onOpenBody = { nav.navigate(BodyRoute) }, onOpenPhotos = { nav.navigate(PhotosRoute) },
                        onOpenSteps = { nav.navigate(StepsRoute) }, onOpenPlates = { nav.navigate(PlatesRoute) },
                    )
                }
                composable<SettingsRoute> {
                    SettingsScreen(settings, onSettingsChange, onBack = { nav.popBackStack() },
                        onOpenBackup = { nav.navigate(BackupRoute) }, onOpenSteps = { nav.navigate(StepsRoute) }, onOpenPlan = { nav.navigate(PlanImportRoute) },
                        onOpenFeatures = openFeatures, onRedoSetup = { nav.navigate(SetupRoute(starter = true)) })
                }
                composable<BodyRoute> { io.github.harshaggarwal18.stackup.ui.body.BodyScreen(settings, onBack = { nav.popBackStack() }) }
                composable<PhotosRoute> { io.github.harshaggarwal18.stackup.ui.body.PhotosScreen(onBack = { nav.popBackStack() }) }
                composable<StepsRoute> { io.github.harshaggarwal18.stackup.ui.steps.StepsScreen(onBack = { nav.popBackStack() }) }
                composable<PlatesRoute> { io.github.harshaggarwal18.stackup.ui.tools.PlateScreen(settings, onSettingsChange, onBack = { nav.popBackStack() }) }
                composable<BackupRoute> { io.github.harshaggarwal18.stackup.ui.data.BackupScreen(settings, onSettingsChange, onBack = { nav.popBackStack() }) }
                composable<PlanImportRoute> {
                    io.github.harshaggarwal18.stackup.ui.plan.PlanImportScreen(settings, onBack = { nav.popBackStack() }, onDone = { switchTab(TopTab.Today) })
                }
                composable<LibraryRoute> { e ->
                    val r = e.toRoute<LibraryRoute>()
                    LibraryScreen(
                        pickMode = r.pick, onBack = { nav.popBackStack() },
                        onOpen = { nav.navigate(ExerciseRoute(it)) }, onCreate = { nav.navigate(CustomExerciseRoute) },
                        onPicked = { ids -> nav.previousBackStackEntry?.savedStateHandle?.set(PICKED, ArrayList(ids)); nav.popBackStack() },
                    )
                }
                composable<ExerciseRoute> { e -> ExerciseScreen(e.toRoute<ExerciseRoute>().id, settings, onBack = { nav.popBackStack() }, onOpenSession = openSession) }
                composable<CustomExerciseRoute> { CustomExerciseScreen(onBack = { nav.popBackStack() }, onCreated = { nav.popBackStack() }) }
                composable<RoutineEditRoute> { e ->
                    RoutineEditScreen(
                        e.toRoute<RoutineEditRoute>().id, settings, e.picked(), onPickedConsumed = { e.savedStateHandle[PICKED] = null },
                        onBack = { nav.popBackStack() }, onAddExercises = { nav.navigate(LibraryRoute(pick = true)) },
                    )
                }
                composable<WorkoutRoute> { e ->
                    val id = e.toRoute<WorkoutRoute>().id
                    WorkoutScreen(
                        id, settings, e.picked(), onPickedConsumed = { e.savedStateHandle[PICKED] = null },
                        onBack = { nav.popBackStack() }, onAddExercises = { nav.navigate(LibraryRoute(pick = true)) },
                        onOpenExercise = { nav.navigate(ExerciseRoute(it)) },
                        onFinished = { nav.navigate(SummaryRoute(id)) { popUpTo<WorkoutRoute> { inclusive = true } } },
                        onDiscarded = { nav.popBackStack() },
                    )
                }
                composable<SummaryRoute> { e -> SummaryScreen(e.toRoute<SummaryRoute>().id, settings, onDone = { nav.popBackStack() }) }
                composable<SessionRoute> { e ->
                    val id = e.toRoute<SessionRoute>().id
                    SessionScreen(id, settings, onBack = { nav.popBackStack() }, onEdit = { openWorkout(id) }, onOpenWorkout = openWorkout, onRoutineSaved = { switchTab(TopTab.Routines) })
                }
            }
        }
        if (tab != null) {
            StackNavBar(
                selected = tab,
                onSelect = switchTab,
                onStart = { active?.let { openWorkout(it.id) } ?: starter.start(StartKind.Empty) },
            )
        }
    }
}
