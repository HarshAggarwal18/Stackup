package io.github.harshaggarwal18.stackup.nav

import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.ui.unit.dp
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.clickable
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
import io.github.harshaggarwal18.stackup.ui.train.TrainActions
import io.github.harshaggarwal18.stackup.ui.train.TrainScreen
import io.github.harshaggarwal18.stackup.ui.train.TrainTab
import io.github.harshaggarwal18.stackup.ui.components.TopTab
import io.github.harshaggarwal18.stackup.ui.history.HistoryScreen
import io.github.harshaggarwal18.stackup.ui.history.SessionScreen
import io.github.harshaggarwal18.stackup.ui.library.CustomExerciseScreen
import io.github.harshaggarwal18.stackup.ui.library.ExerciseScreen
import io.github.harshaggarwal18.stackup.ui.library.LibraryScreen
import io.github.harshaggarwal18.stackup.ui.progress.ProgressScreen
import io.github.harshaggarwal18.stackup.ui.routines.RoutineEditScreen
import io.github.harshaggarwal18.stackup.ui.settings.SettingsScreen
import io.github.harshaggarwal18.stackup.ui.setup.SetupExit
import io.github.harshaggarwal18.stackup.ui.setup.SetupScreen
import io.github.harshaggarwal18.stackup.ui.help.FeaturesScreen
import io.github.harshaggarwal18.stackup.ui.start.StartKind
import io.github.harshaggarwal18.stackup.ui.start.rememberStarter
import io.github.harshaggarwal18.stackup.ui.theme.StackUpTheme
import io.github.harshaggarwal18.stackup.ui.workout.SummaryScreen
import io.github.harshaggarwal18.stackup.ui.workout.WorkoutScreen

private fun TopTab.route(): Any = when (this) {
    TopTab.Train -> TrainRoute()
    TopTab.History -> HistoryRoute
    TopTab.Stats -> ProgressRoute
    TopTab.Body -> BodyRoute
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
            popUpTo<TrainRoute> { saveState = true }
            launchSingleTop = true
            restoreState = true
        }
    }
    val openTrain = { t: TrainTab -> nav.navigate(TrainRoute(t.ordinal)) { popUpTo<TrainRoute> { inclusive = true }; launchSingleTop = true } }
    // Chosen once: setup changes settings while it runs, and the graph must not reset under it.
    val start: Any = remember { if (settings.setupDone) TrainRoute() else SetupRoute() }
    val openFeatures = { nav.navigate(FeaturesRoute) { launchSingleTop = true } }
    Column(Modifier.fillMaxSize().background(StackUpTheme.colors.bg)) {
        // Screens without the tab bar stop above Android's navigation buttons, so their last row and bottom buttons are never covered.
        Box(Modifier.weight(1f).fillMaxWidth().then(if (tab == null) Modifier.navigationBarsPadding() else Modifier)) {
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
                        if (firstRun) nav.navigate(TrainRoute()) { popUpTo<SetupRoute> { inclusive = true } } else nav.popBackStack()
                        when (exit) {
                            SetupExit.Today -> Unit
                            is SetupExit.StartRoutine -> starter.start(StartKind.Routine(exit.routineId))
                            SetupExit.ImportPlan -> nav.navigate(PlanImportRoute)
                            SetupExit.Features -> openFeatures()
                            SetupExit.NewRoutine -> nav.navigate(RoutineEditRoute())
                        }
                    }
                }
                composable<FeaturesRoute> { FeaturesScreen(onBack = { nav.popBackStack() }) }
                composable<TrainRoute> { e ->
                    TrainScreen(
                        settings.userName, TrainTab.entries.getOrElse(e.toRoute<TrainRoute>().tab) { TrainTab.Today },
                        TrainActions(
                            openSettings = openSettings, openWorkout = openWorkout, openSession = openSession,
                            openSteps = { nav.navigate(StepsRoute) }, openPlan = { nav.navigate(PlanImportRoute) },
                            openSetup = { nav.navigate(SetupRoute(starter = true)) }, openFeatures = openFeatures,
                            openBody = { switchTab(TopTab.Body) }, editRoutine = { nav.navigate(RoutineEditRoute(it)) },
                            openExercise = { nav.navigate(ExerciseRoute(it)) }, newExercise = { nav.navigate(CustomExerciseRoute) },
                            openHistory = { switchTab(TopTab.History) },
                        ),
                    )
                }
                composable<HistoryRoute> { HistoryScreen(settings.userName, openSettings, openSession) }
                composable<ProgressRoute> {
                    ProgressScreen(
                        settings, onOpenSettings = openSettings, onOpenExercise = { nav.navigate(ExerciseRoute(it)) },
                        onOpenPlates = { nav.navigate(PlatesRoute) },
                    )
                }
                composable<SettingsRoute> {
                    SettingsScreen(settings, onSettingsChange, onBack = { nav.popBackStack() },
                        onOpenBackup = { nav.navigate(BackupRoute) }, onOpenSteps = { nav.navigate(StepsRoute) }, onOpenPlan = { nav.navigate(PlanImportRoute) },
                        onOpenFeatures = openFeatures, onRedoSetup = { nav.navigate(SetupRoute(starter = true)) })
                }
                composable<BodyRoute> { io.github.harshaggarwal18.stackup.ui.body.BodyScreen(settings, onOpenSettings = openSettings, onOpenPhotos = { nav.navigate(PhotosRoute) }, onOpenSteps = { nav.navigate(StepsRoute) }) }
                composable<PhotosRoute> { io.github.harshaggarwal18.stackup.ui.body.PhotosScreen(onBack = { nav.popBackStack() }) }
                composable<StepsRoute> { io.github.harshaggarwal18.stackup.ui.steps.StepsScreen(onBack = { nav.popBackStack() }) }
                composable<PlatesRoute> { io.github.harshaggarwal18.stackup.ui.tools.PlateScreen(settings, onSettingsChange, onBack = { nav.popBackStack() }) }
                composable<BackupRoute> { io.github.harshaggarwal18.stackup.ui.data.BackupScreen(settings, onSettingsChange, onBack = { nav.popBackStack() }) }
                composable<PlanImportRoute> {
                    io.github.harshaggarwal18.stackup.ui.plan.PlanImportScreen(settings, onBack = { nav.popBackStack() }, onDone = { openTrain(TrainTab.Today) })
                }
                composable<LibraryRoute> { e ->
                    val r = e.toRoute<LibraryRoute>()
                    LibraryScreen(
                        pickMode = r.pick, onBack = { nav.popBackStack() },
                        onOpen = { nav.navigate(ExerciseRoute(it)) }, onCreate = { nav.navigate(CustomExerciseRoute) },
                        onPicked = { ids -> nav.previousBackStackEntry?.savedStateHandle?.set(PICKED, ArrayList(ids)); nav.popBackStack() },
                    )
                }
                composable<ExerciseRoute> { e -> ExerciseScreen(e.toRoute<ExerciseRoute>().id, settings, onBack = { nav.popBackStack() }, onOpenSession = openSession, onOpenWorkout = openWorkout) }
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
                    SessionScreen(id, settings, onBack = { nav.popBackStack() }, onEdit = { openWorkout(id) }, onOpenWorkout = openWorkout, onRoutineSaved = { openTrain(TrainTab.Routines) })
                }
            }
        }
        if (tab != null) {
            val running = active
            if (running != null) ResumeBar(running, onClick = { openWorkout(running.id) })
            StackNavBar(selected = tab, onSelect = switchTab)
        }
    }
}

/** A running workout stays one tap away from every tab. */
@Composable
private fun ResumeBar(session: io.github.harshaggarwal18.stackup.data.db.entity.SessionEntity, onClick: () -> Unit) {
    val c = StackUpTheme.colors
    val now = androidx.compose.runtime.remember { androidx.compose.runtime.mutableLongStateOf(System.currentTimeMillis()) }
    androidx.compose.runtime.LaunchedEffect(session.startedAt) { while (true) { now.longValue = System.currentTimeMillis(); kotlinx.coroutines.delay(1000) } }
    androidx.compose.foundation.layout.Row(
        Modifier.fillMaxWidth().background(c.surface).clickable(onClickLabel = "Resume workout", role = androidx.compose.ui.semantics.Role.Button, onClick = onClick).padding(horizontal = 16.dp, vertical = 10.dp).heightIn(min = 44.dp),
        verticalAlignment = androidx.compose.ui.Alignment.CenterVertically,
        horizontalArrangement = androidx.compose.foundation.layout.Arrangement.spacedBy(10.dp),
    ) {
        Box(Modifier.size(8.dp).background(c.action, androidx.compose.foundation.shape.CircleShape))
        androidx.compose.material3.Text(session.name, style = StackUpTheme.type.bodyStrong, color = c.ink, maxLines = 1, modifier = Modifier.weight(1f))
        androidx.compose.material3.Text(io.github.harshaggarwal18.stackup.ui.common.Fmt.duration((now.longValue - session.startedAt).coerceAtLeast(0)), style = StackUpTheme.type.numberS, color = c.ink2)
        androidx.compose.material3.Text("Resume", style = StackUpTheme.type.button, color = c.up)
    }
}

