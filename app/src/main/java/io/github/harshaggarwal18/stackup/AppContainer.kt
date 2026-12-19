package io.github.harshaggarwal18.stackup

import android.content.Context
import io.github.harshaggarwal18.stackup.core.SystemTimeSource
import io.github.harshaggarwal18.stackup.core.TimeSource
import io.github.harshaggarwal18.stackup.data.db.StackUpDatabase
import io.github.harshaggarwal18.stackup.data.prefs.SettingsStore

/** Hand-written dependency graph. One instance per process, created in [StackUpApp]. */
class AppContainer(context: Context) {
    val appContext: Context = context.applicationContext
    val time: TimeSource = SystemTimeSource
    val database: StackUpDatabase by lazy { StackUpDatabase.build(appContext) }
    val settings: SettingsStore by lazy { SettingsStore(appContext) }
}
