package io.github.harshaggarwal18.stackup.data.prefs

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import io.github.harshaggarwal18.stackup.core.DistanceUnit
import io.github.harshaggarwal18.stackup.core.LengthUnit
import io.github.harshaggarwal18.stackup.core.MassUnit
import io.github.harshaggarwal18.stackup.ui.theme.ThemeMode
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

data class Settings(
    val massUnit: MassUnit = MassUnit.KG,
    val lengthUnit: LengthUnit = LengthUnit.CM,
    val distanceUnit: DistanceUnit = DistanceUnit.KM,
    val theme: ThemeMode = ThemeMode.DARK,
    val defaultRestS: Int = 120,
    val restSound: Boolean = true,
    val restVibrate: Boolean = true,
    val showMascots: Boolean = true,
    /** Plate calculator, thousandths of the unit (20 kg = 20000). */
    val barKg: Long = 20_000,
    val barLb: Long = 45_000,
    val platesKg: Set<Long> = setOf(25_000, 20_000, 15_000, 10_000, 5_000, 2_500, 1_250),
    val platesLb: Set<Long> = setOf(45_000, 35_000, 25_000, 10_000, 5_000, 2_500),
    /** Back up to Google Drive after each finished workout (only once Drive is connected). */
    val driveAutoBackup: Boolean = false,
    /** Daily step goal line on the steps chart; 0 = none. */
    val stepGoal: Int = 0,
    /** Shown in greetings only; never leaves the phone. */
    val userName: String = "",
    /** First-run setup finished or skipped. */
    val setupDone: Boolean = false,
    /** Days the person plans to train; empty = not set. Its size is the weekly goal. */
    val trainDays: Set<java.time.DayOfWeek> = emptySet(),
    /** One-time tips already dismissed, and checklist items already done ("features"). */
    val seenTips: Set<String> = emptySet(),
    /** The getting-started card on Today was hidden. */
    val startHidden: Boolean = false,
    /** Answers from setup; null = not asked or skipped. Used for starter routines only. */
    val trainGoal: io.github.harshaggarwal18.stackup.domain.start.TrainGoal? = null,
    val experience: io.github.harshaggarwal18.stackup.domain.start.Experience? = null,
)

private val Context.settingsDataStore: DataStore<Preferences> by preferencesDataStore(name = "settings")

/** Preferences DataStore (files/datastore/settings.preferences_pb). Unknown stored values fall back to defaults. */
class SettingsStore(context: Context) {
    private val store = context.applicationContext.settingsDataStore

    private object Keys {
        val mass = stringPreferencesKey("mass_unit")
        val length = stringPreferencesKey("length_unit")
        val distance = stringPreferencesKey("distance_unit")
        val theme = stringPreferencesKey("theme")
        val rest = intPreferencesKey("default_rest_s")
        val sound = booleanPreferencesKey("rest_sound")
        val vibrate = booleanPreferencesKey("rest_vibrate")
        val mascots = booleanPreferencesKey("show_mascots")
        val barKg = longPreferencesKey("bar_kg")
        val barLb = longPreferencesKey("bar_lb")
        val platesKg = stringPreferencesKey("plates_kg")
        val platesLb = stringPreferencesKey("plates_lb")
        val driveAuto = booleanPreferencesKey("drive_auto_backup")
        val stepGoal = intPreferencesKey("step_goal")
        val lastDrive = longPreferencesKey("last_drive_backup")
        val name = stringPreferencesKey("user_name")
        val setupDone = booleanPreferencesKey("setup_done")
        val trainDays = stringPreferencesKey("train_days")
        val seenTips = stringPreferencesKey("seen_tips")
        val startHidden = booleanPreferencesKey("start_hidden")
        val goal = stringPreferencesKey("train_goal")
        val experience = stringPreferencesKey("experience")
    }

    val settings: Flow<Settings> = store.data.map(::read)

    private fun longs(raw: String?, default: Set<Long>): Set<Long> =
        raw?.split(',')?.mapNotNull { it.trim().toLongOrNull()?.takeIf { v -> v in 1..1_000_000 } }?.toSet() ?: default

    private fun read(p: Preferences): Settings {
        val d = Settings()
        return Settings(
            massUnit = enumOr(p[Keys.mass], d.massUnit),
            lengthUnit = enumOr(p[Keys.length], d.lengthUnit),
            distanceUnit = enumOr(p[Keys.distance], d.distanceUnit),
            theme = enumOr(p[Keys.theme], d.theme),
            defaultRestS = p[Keys.rest]?.coerceIn(0, 3600) ?: d.defaultRestS,
            restSound = p[Keys.sound] ?: d.restSound,
            restVibrate = p[Keys.vibrate] ?: d.restVibrate,
            showMascots = p[Keys.mascots] ?: d.showMascots,
            barKg = p[Keys.barKg]?.coerceIn(0, 100_000) ?: d.barKg,
            barLb = p[Keys.barLb]?.coerceIn(0, 200_000) ?: d.barLb,
            platesKg = longs(p[Keys.platesKg], d.platesKg),
            platesLb = longs(p[Keys.platesLb], d.platesLb),
            driveAutoBackup = p[Keys.driveAuto] ?: d.driveAutoBackup,
            stepGoal = p[Keys.stepGoal]?.coerceIn(0, 100_000) ?: d.stepGoal,
            userName = p[Keys.name]?.take(40) ?: d.userName,
            setupDone = p[Keys.setupDone] ?: d.setupDone,
            trainDays = p[Keys.trainDays]?.split(',')?.mapNotNull { n -> java.time.DayOfWeek.entries.firstOrNull { it.name == n } }?.toSet() ?: d.trainDays,
            seenTips = p[Keys.seenTips]?.split(',')?.filter { it.isNotBlank() }?.toSet() ?: d.seenTips,
            startHidden = p[Keys.startHidden] ?: d.startHidden,
            trainGoal = p[Keys.goal]?.let { r -> io.github.harshaggarwal18.stackup.domain.start.TrainGoal.entries.firstOrNull { it.name == r } },
            experience = p[Keys.experience]?.let { r -> io.github.harshaggarwal18.stackup.domain.start.Experience.entries.firstOrNull { it.name == r } },
        )
    }

    suspend fun update(transform: (Settings) -> Settings) {
        store.edit { p ->
            val n = transform(read(p))
            p[Keys.mass] = n.massUnit.name
            p[Keys.length] = n.lengthUnit.name
            p[Keys.distance] = n.distanceUnit.name
            p[Keys.theme] = n.theme.name
            p[Keys.rest] = n.defaultRestS.coerceIn(0, 3600)
            p[Keys.sound] = n.restSound
            p[Keys.vibrate] = n.restVibrate
            p[Keys.mascots] = n.showMascots
            p[Keys.barKg] = n.barKg
            p[Keys.barLb] = n.barLb
            p[Keys.platesKg] = n.platesKg.joinToString(",")
            p[Keys.platesLb] = n.platesLb.joinToString(",")
            p[Keys.driveAuto] = n.driveAutoBackup
            p[Keys.stepGoal] = n.stepGoal
            p[Keys.name] = n.userName.trim().take(40)
            p[Keys.setupDone] = n.setupDone
            p[Keys.trainDays] = n.trainDays.sorted().joinToString(",") { it.name }
            p[Keys.seenTips] = n.seenTips.filter { it.matches(Regex("[a-z_]{1,30}")) }.sorted().joinToString(",")
            p[Keys.startHidden] = n.startHidden
            n.trainGoal?.let { p[Keys.goal] = it.name } ?: p.remove(Keys.goal)
            n.experience?.let { p[Keys.experience] = it.name } ?: p.remove(Keys.experience)
        }
    }

    /** When the last Drive backup finished (epoch ms), 0 = never. */
    val lastDriveBackup: Flow<Long> = store.data.map { it[Keys.lastDrive] ?: 0L }
    suspend fun markDriveBackup(at: Long) { store.edit { it[Keys.lastDrive] = at } }

    private inline fun <reified E : Enum<E>> enumOr(raw: String?, default: E): E =
        raw?.let { r -> enumValues<E>().firstOrNull { it.name == r } } ?: default
}
