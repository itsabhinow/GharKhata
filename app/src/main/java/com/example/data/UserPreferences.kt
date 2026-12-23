package com.example.data

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.appDataStore: DataStore<Preferences> by preferencesDataStore(name = "gharkhata_prefs")

class UserPreferences(private val context: Context) {
    private val keyLanguage = stringPreferencesKey("language")
    private val keyTheme = stringPreferencesKey("theme_mode")

    val languageFlow: Flow<String> = context.appDataStore.data.map { prefs ->
        prefs[keyLanguage] ?: "en"
    }

    val themeModeFlow: Flow<ThemeMode> = context.appDataStore.data.map { prefs ->
        safeEnum(prefs[keyTheme] ?: ThemeMode.SYSTEM.name, ThemeMode.SYSTEM)
    }

    suspend fun setLanguage(lang: String) {
        context.appDataStore.edit { prefs ->
            prefs[keyLanguage] = if (lang == "hi") "hi" else "en"
        }
    }

    suspend fun setThemeMode(mode: ThemeMode) {
        context.appDataStore.edit { prefs ->
            prefs[keyTheme] = mode.name
        }
    }
}
