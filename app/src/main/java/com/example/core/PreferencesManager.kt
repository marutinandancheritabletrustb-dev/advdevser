package com.example.core

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.doublePreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.hireAdvocateDataStore: DataStore<Preferences> by preferencesDataStore(
    name = "hire_advocate_prefs"
)

data class AppPreferences(
    val languageCode: String = "EN",
    val languageChosen: Boolean = false,
    val darkThemeEnabled: Boolean = false,
    val manualCity: String = "Surat",
    val manualState: String = "Gujarat",
    val manualLat: Double = 21.1702,
    val manualLng: Double = 72.8311,
    val useGpsLocation: Boolean = false
)

class PreferencesManager(private val context: Context) {
    private object Keys {
        val LANGUAGE_CODE = stringPreferencesKey("language_code")
        val LANGUAGE_CHOSEN = booleanPreferencesKey("language_chosen")
        val DARK_THEME = booleanPreferencesKey("dark_theme")
        val MANUAL_CITY = stringPreferencesKey("manual_city")
        val MANUAL_STATE = stringPreferencesKey("manual_state")
        val MANUAL_LAT = doublePreferencesKey("manual_lat")
        val MANUAL_LNG = doublePreferencesKey("manual_lng")
        val USE_GPS = booleanPreferencesKey("use_gps")
    }

    val preferencesFlow: Flow<AppPreferences> = context.hireAdvocateDataStore.data.map { prefs ->
        AppPreferences(
            languageCode = prefs[Keys.LANGUAGE_CODE] ?: "EN",
            languageChosen = prefs[Keys.LANGUAGE_CHOSEN] ?: false,
            darkThemeEnabled = prefs[Keys.DARK_THEME] ?: false,
            manualCity = prefs[Keys.MANUAL_CITY] ?: "Surat",
            manualState = prefs[Keys.MANUAL_STATE] ?: "Gujarat",
            manualLat = prefs[Keys.MANUAL_LAT] ?: 21.1702,
            manualLng = prefs[Keys.MANUAL_LNG] ?: 72.8311,
            useGpsLocation = prefs[Keys.USE_GPS] ?: false
        )
    }

    suspend fun setLanguage(code: String) {
        context.hireAdvocateDataStore.edit { prefs ->
            prefs[Keys.LANGUAGE_CODE] = code
            prefs[Keys.LANGUAGE_CHOSEN] = true
        }
    }

    suspend fun setDarkTheme(enabled: Boolean) {
        context.hireAdvocateDataStore.edit { prefs ->
            prefs[Keys.DARK_THEME] = enabled
        }
    }

    suspend fun setManualLocation(city: String, state: String, lat: Double, lng: Double, useGps: Boolean) {
        context.hireAdvocateDataStore.edit { prefs ->
            prefs[Keys.MANUAL_CITY] = city
            prefs[Keys.MANUAL_STATE] = state
            prefs[Keys.MANUAL_LAT] = lat
            prefs[Keys.MANUAL_LNG] = lng
            prefs[Keys.USE_GPS] = useGps
        }
    }
}
