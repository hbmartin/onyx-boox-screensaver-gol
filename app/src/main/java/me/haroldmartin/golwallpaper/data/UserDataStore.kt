package me.haroldmartin.golwallpaper.data

import android.content.Context
import android.util.Log
import androidx.datastore.core.DataStore
import androidx.datastore.core.handlers.ReplaceFileCorruptionHandler
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private const val USER_PREFERENCES_NAME = "user_preferences"
private const val TAG = "UserDataStore"

@Suppress("PropertyName")
private val Context.dataStore by preferencesDataStore(
    name = USER_PREFERENCES_NAME,
    corruptionHandler = ReplaceFileCorruptionHandler { exception ->
        Log.e(TAG, "User preferences corrupted, resetting to defaults", exception)
        emptyPreferences()
    },
)

class UserDataStore(private val dataStore: DataStore<Preferences>) {
    constructor(context: Context) : this(
        dataStore = context.dataStore,
    )

    operator fun <T : Any> get(key: Keys<T>): Flow<T?> = dataStore.data.map { it[key.prefsKey] }

    // edit() suspends, but detekt 1.23.8 can't read datastore 1.3.0's Kotlin 2.2 metadata, so it misses that.
    @Suppress("RedundantSuspendModifier")
    suspend operator fun <T : Any> set(key: Keys<T>, value: T) {
        dataStore.edit { preferences ->
            preferences[key.prefsKey] = value
        }
    }

    // edit() suspends, but detekt 1.23.8 can't read datastore 1.3.0's Kotlin 2.2 metadata, so it misses that.
    @Suppress("NoCallbacksInFunctions", "RedundantSuspendModifier")
    suspend fun <T : Any> update(key: Keys<T>, transform: (T?) -> T) {
        dataStore.edit { preferences ->
            preferences[key.prefsKey] = transform(preferences[key.prefsKey])
        }
    }

    @Suppress("ClassName")
    sealed class Keys<T : Any>(val prefsKey: Preferences.Key<T>) {
        object FG_COLOR : Keys<Int>(intPreferencesKey("fg_color"))
        object BG_COLOR : Keys<Int>(intPreferencesKey("bg_color"))
        object GAME_STATE : Keys<String>(stringPreferencesKey("game_state"))
        object GAME_STATE_PREV : Keys<String>(stringPreferencesKey("game_state_prev"))
        object CELL_SIZE : Keys<Int>(intPreferencesKey("cell_size"))
        object UPDATE_INTERVAL_MINS : Keys<Long>(longPreferencesKey("update_interval_mins"))
        object RULE : Keys<String>(stringPreferencesKey("rule"))
        object SHOW_STATS : Keys<Boolean>(booleanPreferencesKey("show_stats"))
        object WALLPAPER_TARGET : Keys<String>(stringPreferencesKey("wallpaper_target"))
        object BATTERY_THRESHOLD : Keys<Int>(intPreferencesKey("battery_threshold"))
        object WRAP_EDGES : Keys<Boolean>(booleanPreferencesKey("wrap_edges"))
        object OUTPUT_ORIENTATION : Keys<String>(stringPreferencesKey("output_orientation"))
        object AUTO_RESEED : Keys<Boolean>(booleanPreferencesKey("auto_reseed"))
        object GENERATION : Keys<Int>(intPreferencesKey("generation"))
        object LAYERS : Keys<String>(stringPreferencesKey("layers"))
    }
}
