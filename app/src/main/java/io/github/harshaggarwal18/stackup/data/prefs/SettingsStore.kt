package io.github.harshaggarwal18.stackup.data.prefs

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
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
    val theme: ThemeMode = ThemeMode.SYSTEM,
    val defaultRestS: Int = 120,
    val restSound: Boolean = true,
    val restVibrate: Boolean = true,
    val showMascots: Boolean = true,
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
    }

    val settings: Flow<Settings> = store.data.map { p ->
        val d = Settings()
        Settings(
            massUnit = enumOr(p[Keys.mass], d.massUnit),
            lengthUnit = enumOr(p[Keys.length], d.lengthUnit),
            distanceUnit = enumOr(p[Keys.distance], d.distanceUnit),
            theme = enumOr(p[Keys.theme], d.theme),
            defaultRestS = p[Keys.rest]?.coerceIn(0, 3600) ?: d.defaultRestS,
            restSound = p[Keys.sound] ?: d.restSound,
            restVibrate = p[Keys.vibrate] ?: d.restVibrate,
            showMascots = p[Keys.mascots] ?: d.showMascots,
        )
    }

    suspend fun update(transform: (Settings) -> Settings) {
        store.edit { p ->
            val cur = Settings(
                massUnit = enumOr(p[Keys.mass], MassUnit.KG), lengthUnit = enumOr(p[Keys.length], LengthUnit.CM),
                distanceUnit = enumOr(p[Keys.distance], DistanceUnit.KM), theme = enumOr(p[Keys.theme], ThemeMode.SYSTEM),
                defaultRestS = p[Keys.rest] ?: 120, restSound = p[Keys.sound] ?: true, restVibrate = p[Keys.vibrate] ?: true,
                showMascots = p[Keys.mascots] ?: true,
            )
            val n = transform(cur)
            p[Keys.mass] = n.massUnit.name
            p[Keys.length] = n.lengthUnit.name
            p[Keys.distance] = n.distanceUnit.name
            p[Keys.theme] = n.theme.name
            p[Keys.rest] = n.defaultRestS.coerceIn(0, 3600)
            p[Keys.sound] = n.restSound
            p[Keys.vibrate] = n.restVibrate
            p[Keys.mascots] = n.showMascots
        }
    }

    private inline fun <reified E : Enum<E>> enumOr(raw: String?, default: E): E =
        raw?.let { r -> enumValues<E>().firstOrNull { it.name == r } } ?: default
}
