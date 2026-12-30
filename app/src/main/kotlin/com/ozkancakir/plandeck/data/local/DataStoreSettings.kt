package com.ozkancakir.plandeck.data.local

import android.util.Log
import androidx.datastore.core.DataStore
import androidx.datastore.core.handlers.ReplaceFileCorruptionHandler
import androidx.datastore.preferences.core.MutablePreferences
import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.core.stringSetPreferencesKey
import com.ozkancakir.plandeck.domain.OwnRooms
import com.ozkancakir.plandeck.domain.Settings
import com.ozkancakir.plandeck.domain.SettingsStore
import com.ozkancakir.plandeck.domain.ThemeMode
import java.io.File
import java.io.IOException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map

class DataStoreSettings(private val dataStore: DataStore<Preferences>) :
    SettingsStore,
    OwnRooms {
    private val preferences: Flow<Preferences> = dataStore.data
        .catch { if (it is IOException) emit(emptyPreferences()) else throw it }

    override val settings: Flow<Settings> = preferences.map { stored ->
        Settings(
            themeMode = ThemeMode.entries.find { it.name == stored[THEME_MODE] } ?: ThemeMode.System,
            displayName = stored[DISPLAY_NAME].orEmpty()
        )
    }

    override suspend fun setThemeMode(mode: ThemeMode) = store { it[THEME_MODE] = mode.name }

    override suspend fun setDisplayName(name: String) = store { it[DISPLAY_NAME] = name }

    override suspend fun all(): Map<String, Long> = preferences.first()[OWN_ROOMS].orEmpty()
        .mapNotNull { entry -> entry.substringAfter(':').toLongOrNull()?.let { entry.substringBefore(':') to it } }
        .toMap()

    override suspend fun add(code: String, openedAt: Long) =
        store { it[OWN_ROOMS] = it[OWN_ROOMS].orEmpty() + "$code:$openedAt" }

    override suspend fun remove(code: String) = store { stored ->
        stored[OWN_ROOMS] = stored[OWN_ROOMS].orEmpty().filterNot { it.startsWith("$code:") }.toSet()
    }

    /** A full disk should cost the user this setting, not the room they are about to open. */
    private suspend fun store(change: (MutablePreferences) -> Unit) {
        try {
            dataStore.edit(change)
        } catch (e: IOException) {
            Log.w(TAG, "Setting not stored", e)
        }
    }

    private companion object {
        val THEME_MODE = stringPreferencesKey("theme_mode")
        val DISPLAY_NAME = stringPreferencesKey("display_name")
        val OWN_ROOMS = stringSetPreferencesKey("own_rooms")
        const val TAG = "Settings"
    }
}

/** An unreadable file is replaced with an empty one. */
fun settingsDataStore(scope: CoroutineScope, file: () -> File): DataStore<Preferences> =
    PreferenceDataStoreFactory.create(
        ReplaceFileCorruptionHandler {
            emptyPreferences()
        },
        scope = scope,
        produceFile = file
    )
