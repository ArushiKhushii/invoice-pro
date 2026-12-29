package com.invoicepro.data.repository

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.ui.theme.ThemeMode
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.settingsDataStore: DataStore<Preferences> by preferencesDataStore(name = "invoicepro_settings")

class SettingsPreferencesRepository(private val context: Context) {
    private val themeModeKey = stringPreferencesKey("theme_mode")
    private val adConsentGivenKey = booleanPreferencesKey("ad_consent_given")
    private val personalizedAdsKey = booleanPreferencesKey("personalized_ads")

    val themeMode: Flow<ThemeMode> = context.settingsDataStore.data.map { prefs ->
        val raw = prefs[themeModeKey]
        ThemeMode.entries.firstOrNull { it.name == raw } ?: ThemeMode.SYSTEM
    }

    val adConsentGiven: Flow<Boolean> = context.settingsDataStore.data.map { prefs ->
        prefs[adConsentGivenKey] ?: false
    }

    val personalizedAds: Flow<Boolean> = context.settingsDataStore.data.map { prefs ->
        prefs[personalizedAdsKey] ?: false
    }

    suspend fun setThemeMode(mode: ThemeMode) {
        context.settingsDataStore.edit { prefs ->
            prefs[themeModeKey] = mode.name
        }
    }

    suspend fun setAdConsent(personalized: Boolean) {
        context.settingsDataStore.edit { prefs ->
            prefs[adConsentGivenKey] = true
            prefs[personalizedAdsKey] = personalized
        }
    }
}
