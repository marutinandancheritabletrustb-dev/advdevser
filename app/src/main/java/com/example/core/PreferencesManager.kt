package com.example.core

import android.content.Context
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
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
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import java.nio.charset.StandardCharsets
import java.security.KeyStore
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec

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
    val lastLocalBackupFile: String = "",
    // Local Direct Email Delivery Config (Admin-only on device; encrypted secret stays on device)
    val directEmailConfig: DirectEmailConfig = DirectEmailConfig()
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

        val EMAIL_DIRECT_ENABLED = booleanPreferencesKey("email_direct_enabled")
        val EMAIL_TRANSPORT = stringPreferencesKey("email_transport")
        val EMAIL_PRESET_ID = stringPreferencesKey("email_preset_id")
        val EMAIL_SMTP_HOST = stringPreferencesKey("email_smtp_host")
        val EMAIL_SMTP_PORT = intPreferencesKey("email_smtp_port")
        val EMAIL_SMTP_SECURITY = stringPreferencesKey("email_smtp_security")
        val EMAIL_SMTP_USER = stringPreferencesKey("email_smtp_user")
        val EMAIL_API_ENDPOINT = stringPreferencesKey("email_api_endpoint")
        val EMAIL_AUTO_DISPATCH = booleanPreferencesKey("email_auto_dispatch")
        val EMAIL_ENCRYPTED_SECRET = stringPreferencesKey("email_encrypted_secret")
        val EMAIL_ENCRYPTED_IV = stringPreferencesKey("email_encrypted_iv")
    }

    private val secretKeyAlias = "hire_advocate_smtp_secret_v1"

    val preferencesFlow: Flow<AppPreferences> = context.hireAdvocateDataStore.data.map { prefs ->
        val encryptedSecret = prefs[Keys.EMAIL_ENCRYPTED_SECRET].orEmpty()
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
            lastLocalBackupFile = prefs[Keys.LAST_LOCAL_BACKUP_FILE] ?: "",
            directEmailConfig = DirectEmailConfig(
                enabled = prefs[Keys.EMAIL_DIRECT_ENABLED] ?: false,
                transport = DirectEmailTransport.fromWire(prefs[Keys.EMAIL_TRANSPORT]),
                presetId = prefs[Keys.EMAIL_PRESET_ID] ?: "GMAIL_SSL",
                smtpHost = prefs[Keys.EMAIL_SMTP_HOST] ?: "smtp.gmail.com",
                smtpPort = prefs[Keys.EMAIL_SMTP_PORT] ?: 465,
                securityMode = SmtpSecurityMode.fromWire(prefs[Keys.EMAIL_SMTP_SECURITY]),
                username = prefs[Keys.EMAIL_SMTP_USER] ?: "",
                hasSavedSecret = encryptedSecret.isNotBlank(),
                apiEndpoint = prefs[Keys.EMAIL_API_ENDPOINT] ?: "https://api.resend.com/emails",
                autoDispatchLiveEmails = prefs[Keys.EMAIL_AUTO_DISPATCH] ?: true
            )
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

    suspend fun saveDirectEmailConfig(
        config: DirectEmailConfig,
        newSecretPlaintext: String? = null,
        clearSecret: Boolean = false
    ) {
        val cleanSecret = newSecretPlaintext?.trim()?.takeIf { it.isNotBlank() }
        val sealedPair = if (cleanSecret != null) sealSecretWithKeystore(cleanSecret) else null
        context.hireAdvocateDataStore.edit { prefs ->
            prefs[Keys.EMAIL_DIRECT_ENABLED] = config.enabled
            prefs[Keys.EMAIL_TRANSPORT] = config.transport.wireValue
            prefs[Keys.EMAIL_PRESET_ID] = config.presetId.take(40)
            prefs[Keys.EMAIL_SMTP_HOST] = config.smtpHost.trim().take(120)
            prefs[Keys.EMAIL_SMTP_PORT] = config.smtpPort.coerceIn(1, 65535)
            prefs[Keys.EMAIL_SMTP_SECURITY] = config.securityMode.wireValue
            prefs[Keys.EMAIL_SMTP_USER] = config.username.trim().take(150)
            prefs[Keys.EMAIL_API_ENDPOINT] = config.apiEndpoint.trim().take(240)
            prefs[Keys.EMAIL_AUTO_DISPATCH] = config.autoDispatchLiveEmails
            if (clearSecret) {
                prefs.remove(Keys.EMAIL_ENCRYPTED_SECRET)
                prefs.remove(Keys.EMAIL_ENCRYPTED_IV)
            } else if (sealedPair != null) {
                prefs[Keys.EMAIL_ENCRYPTED_SECRET] = sealedPair.first
                prefs[Keys.EMAIL_ENCRYPTED_IV] = sealedPair.second
            }
        }
    }

    suspend fun readDirectEmailConfigAndSecret(): Pair<DirectEmailConfig, String> {
        val prefs = context.hireAdvocateDataStore.data.first()
        val encCipher = prefs[Keys.EMAIL_ENCRYPTED_SECRET].orEmpty()
        val encIv = prefs[Keys.EMAIL_ENCRYPTED_IV].orEmpty()
        val config = DirectEmailConfig(
            enabled = prefs[Keys.EMAIL_DIRECT_ENABLED] ?: false,
            transport = DirectEmailTransport.fromWire(prefs[Keys.EMAIL_TRANSPORT]),
            presetId = prefs[Keys.EMAIL_PRESET_ID] ?: "GMAIL_SSL",
            smtpHost = prefs[Keys.EMAIL_SMTP_HOST] ?: "smtp.gmail.com",
            smtpPort = prefs[Keys.EMAIL_SMTP_PORT] ?: 465,
            securityMode = SmtpSecurityMode.fromWire(prefs[Keys.EMAIL_SMTP_SECURITY]),
            username = prefs[Keys.EMAIL_SMTP_USER] ?: "",
            hasSavedSecret = encCipher.isNotBlank(),
            apiEndpoint = prefs[Keys.EMAIL_API_ENDPOINT] ?: "https://api.resend.com/emails",
            autoDispatchLiveEmails = prefs[Keys.EMAIL_AUTO_DISPATCH] ?: true
        )
        val secret = if (encCipher.isNotBlank() && encIv.isNotBlank()) {
            unsealSecretWithKeystore(encCipher, encIv).orEmpty()
        } else {
            ""
        }
        return config to secret
    }

    private fun getOrCreateKeystoreSecretKey(): SecretKey? = runCatching {
        val ks = KeyStore.getInstance("AndroidKeyStore").apply { load(null) }
        val existing = ks.getKey(secretKeyAlias, null) as? SecretKey
        if (existing != null) return@runCatching existing
        val keyGenerator = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, "AndroidKeyStore")
        val spec = KeyGenParameterSpec.Builder(
            secretKeyAlias,
            KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT
        )
            .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
            .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
            .setKeySize(256)
            .build()
        keyGenerator.init(spec)
        keyGenerator.generateKey()
    }.getOrNull()

    private fun sealSecretWithKeystore(plaintext: String): Pair<String, String>? {
        val key = getOrCreateKeystoreSecretKey() ?: return null
        return runCatching {
            val cipher = Cipher.getInstance("AES/GCM/NoPadding")
            cipher.init(Cipher.ENCRYPT_MODE, key)
            val encrypted = cipher.doFinal(plaintext.toByteArray(StandardCharsets.UTF_8))
            val encB64 = android.util.Base64.encodeToString(encrypted, android.util.Base64.NO_WRAP)
            val ivB64 = android.util.Base64.encodeToString(cipher.iv, android.util.Base64.NO_WRAP)
            encB64 to ivB64
        }.getOrNull()
    }

    private fun unsealSecretWithKeystore(cipherB64: String, ivB64: String): String? {
        val key = getOrCreateKeystoreSecretKey() ?: return null
        return runCatching {
            val encrypted = android.util.Base64.decode(cipherB64, android.util.Base64.NO_WRAP)
            val iv = android.util.Base64.decode(ivB64, android.util.Base64.NO_WRAP)
            val cipher = Cipher.getInstance("AES/GCM/NoPadding")
            cipher.init(Cipher.DECRYPT_MODE, key, GCMParameterSpec(128, iv))
            String(cipher.doFinal(encrypted), StandardCharsets.UTF_8)
        }.getOrNull()
    }
}
