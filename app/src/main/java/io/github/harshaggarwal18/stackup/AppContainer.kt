package io.github.harshaggarwal18.stackup

import android.content.Context
import io.github.harshaggarwal18.stackup.core.SystemTimeSource
import io.github.harshaggarwal18.stackup.core.TimeSource
import io.github.harshaggarwal18.stackup.data.catalog.CatalogSeeder
import io.github.harshaggarwal18.stackup.data.db.StackUpDatabase
import io.github.harshaggarwal18.stackup.data.prefs.SettingsStore
import io.github.harshaggarwal18.stackup.data.repo.ExerciseRepository
import io.github.harshaggarwal18.stackup.data.repo.RoutineRepository
import io.github.harshaggarwal18.stackup.data.repo.WorkoutRepository
import io.github.harshaggarwal18.stackup.data.timer.RestTimerController
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch

/** Hand-written dependency graph. One instance per process, created in [StackUpApp]. */
class AppContainer(context: Context) {
    val appContext: Context = context.applicationContext
    val time: TimeSource = SystemTimeSource
    val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    val database: StackUpDatabase by lazy { StackUpDatabase.build(appContext) }
    val settings: SettingsStore by lazy { SettingsStore(appContext) }
    val exercises by lazy { ExerciseRepository(database, time) }
    val routines by lazy { RoutineRepository(database, time) }
    val workouts by lazy { WorkoutRepository(database, time) }
    val restTimer by lazy { RestTimerController(appContext, database.metaDao(), time) }

    private val _catalogReady = MutableStateFlow(false)
    /** False only during the first launch (or after an app update) while the exercise list is written. */
    val catalogReady: StateFlow<Boolean> = _catalogReady

    fun seedCatalog() {
        scope.launch {
            runCatching { CatalogSeeder(appContext, database).seedIfNeeded(time.nowMillis()) }
            _catalogReady.value = true
        }
    }
}
