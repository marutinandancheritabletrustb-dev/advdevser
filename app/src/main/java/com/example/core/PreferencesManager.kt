package com.example.core

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.doublePreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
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
    val useGpsLocation: Boolean = false,
    // Local Device Security Settings (hashes never leave device)
    val appLockEnabled: Boolean = false,
    val biometricEnabled: Boolean = false,
    val screenshotProtectionEnabled: Boolean = true,
    val appPinSalt: String = "",
    val appPinHash: String = "",
    val paymentPinSalt: String = "",
    val paymentPinHash: String = "",
    val failedPinAttempts: Int = 0,
    val pinLockoutUntilMs: Long = 0L,
    val lastLocalBackupAtMs: Long = 0L,
    val lastLocalBackupFile: String = ""
) {
    val hasAppPin: Boolean get() = appPinSalt.isNotBlank() && appPinHash.isNotBlank()
    val hasPaymentPin: Boolean get() = paymentPinSalt.isNotBlank() && paymentPinHash.isNotBlank()
}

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
        val APP_LOCK_ENABLED = booleanPreferencesKey("app_lock_enabled")
        val BIOMETRIC_ENABLED = booleanPreferencesKey("biometric_enabled")
        val SCREENSHOT_PROTECTION = booleanPreferencesKey("screenshot_protection")
        val APP_PIN_SALT = stringPreferencesKey("app_pin_salt")
        val APP_PIN_HASH = stringPreferencesKey("app_pin_hash")
        val PAYMENT_PIN_SALT = stringPreferencesKey("payment_pin_salt")
        val PAYMENT_PIN_HASH = stringPreferencesKey("payment_pin_hash")
        val FAILED_PIN_ATTEMPTS = intPreferencesKey("failed_pin_attempts")
        val PIN_LOCKOUT_UNTIL_MS = longPreferencesKey("pin_lockout_until_ms")
        val LAST_LOCAL_BACKUP_MS = longPreferencesKey("last_local_backup_ms")
        val LAST_LOCAL_BACKUP_FILE = stringPreferencesKey("last_local_backup_file")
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
            useGpsLocation = prefs[Keys.USE_GPS] ?: false,
            appLockEnabled = prefs[Keys.APP_LOCK_ENABLED] ?: false,
            biometricEnabled = prefs[Keys.BIOMETRIC_ENABLED] ?: false,
            screenshotProtectionEnabled = prefs[Keys.SCREENSHOT_PROTECTION] ?: true,
            appPinSalt = prefs[Keys.APP_PIN_SALT] ?: "",
            appPinHash = prefs[Keys.APP_PIN_HASH] ?: "",
            paymentPinSalt = prefs[Keys.PAYMENT_PIN_SALT] ?: "",
            paymentPinHash = prefs[Keys.PAYMENT_PIN_HASH] ?: "",
            failedPinAttempts = prefs[Keys.FAILED_PIN_ATTEMPTS] ?: 0,
            pinLockoutUntilMs = prefs[Keys.PIN_LOCKOUT_UNTIL_MS] ?: 0L,
            lastLocalBackupAtMs = prefs[Keys.LAST_LOCAL_BACKUP_MS] ?: 0L,
            lastLocalBackupFile = prefs[Keys.LAST_LOCAL_BACKUP_FILE] ?: ""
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

    suspend fun setAppLockEnabled(enabled: Boolean) {
        context.hireAdvocateDataStore.edit { prefs ->
            prefs[Keys.APP_LOCK_ENABLED] = enabled
        }
    }

    suspend fun setBiometricEnabled(enabled: Boolean) {
        context.hireAdvocateDataStore.edit { prefs ->
            prefs[Keys.BIOMETRIC_ENABLED] = enabled
        }
    }

    suspend fun setScreenshotProtectionEnabled(enabled: Boolean) {
        context.hireAdvocateDataStore.edit { prefs ->
            prefs[Keys.SCREENSHOT_PROTECTION] = enabled
        }
    }

    suspend fun saveAppPin(record: PinHashRecord) {
        context.hireAdvocateDataStore.edit { prefs ->
            prefs[Keys.APP_PIN_SALT] = record.saltBase64
            prefs[Keys.APP_PIN_HASH] = record.hashBase64
            prefs[Keys.APP_LOCK_ENABLED] = true
            prefs[Keys.FAILED_PIN_ATTEMPTS] = 0
            prefs[Keys.PIN_LOCKOUT_UNTIL_MS] = 0L
        }
    }

    suspend fun savePaymentPin(record: PinHashRecord) {
        context.hireAdvocateDataStore.edit { prefs ->
            prefs[Keys.PAYMENT_PIN_SALT] = record.saltBase64
            prefs[Keys.PAYMENT_PIN_HASH] = record.hashBase64
            prefs[Keys.FAILED_PIN_ATTEMPTS] = 0
            prefs[Keys.PIN_LOCKOUT_UNTIL_MS] = 0L
        }
    }

    suspend fun recordPinFailure(currentAttempts: Int) {
        val next = currentAttempts + 1
        val now = System.currentTimeMillis()
        val lockoutUntil = when {
            next >= SecurityEngine.MAX_PIN_ATTEMPTS_HARD -> now + SecurityEngine.LOCKOUT_HARD_MS
            next >= SecurityEngine.MAX_PIN_ATTEMPTS_SOFT -> now + SecurityEngine.LOCKOUT_SOFT_MS
            else -> 0L
        }
        context.hireAdvocateDataStore.edit { prefs ->
            prefs[Keys.FAILED_PIN_ATTEMPTS] = next
            if (lockoutUntil > 0L) {
                prefs[Keys.PIN_LOCKOUT_UNTIL_MS] = lockoutUntil
            }
        }
    }

    suspend fun resetPinFailures() {
        context.hireAdvocateDataStore.edit { prefs ->
            prefs[Keys.FAILED_PIN_ATTEMPTS] = 0
            prefs[Keys.PIN_LOCKOUT_UNTIL_MS] = 0L
        }
    }

    suspend fun clearAllPinSecurity() {
        context.hireAdvocateDataStore.edit { prefs ->
            prefs[Keys.APP_LOCK_ENABLED] = false
            prefs[Keys.BIOMETRIC_ENABLED] = false
            prefs[Keys.APP_PIN_SALT] = ""
            prefs[Keys.APP_PIN_HASH] = ""
            prefs[Keys.PAYMENT_PIN_SALT] = ""
            prefs[Keys.PAYMENT_PIN_HASH] = ""
            prefs[Keys.FAILED_PIN_ATTEMPTS] = 0
            prefs[Keys.PIN_LOCKOUT_UNTIL_MS] = 0L
        }
    }

    suspend fun recordLocalBackupMeta(timestampMs: Long, fileName: String) {
        context.hireAdvocateDataStore.edit { prefs ->
            prefs[Keys.LAST_LOCAL_BACKUP_MS] = timestampMs
            prefs[Keys.LAST_LOCAL_BACKUP_FILE] = fileName
        }
    }
}
