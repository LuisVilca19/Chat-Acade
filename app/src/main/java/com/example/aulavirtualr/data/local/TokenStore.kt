package com.example.aulavirtualr.data.local

import android.content.Context
import android.content.SharedPreferences
import androidx.security.crypto.EncryptedSharedPreferences
import androidx.security.crypto.MasterKey
import kotlinx.serialization.decodeFromString
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json

class TokenStore(context: Context) {

    private val prefs: SharedPreferences = createPrefs(context.applicationContext)
    private val accountsJson = Json { ignoreUnknownKeys = true }

    private fun createPrefs(context: Context): SharedPreferences {
        val masterKey = MasterKey.Builder(context)
            .setKeyScheme(MasterKey.KeyScheme.AES256_GCM)
            .build()

        return EncryptedSharedPreferences.create(
            context,
            "sigeun_session",
            masterKey,
            EncryptedSharedPreferences.PrefKeyEncryptionScheme.AES256_SIV,
            EncryptedSharedPreferences.PrefValueEncryptionScheme.AES256_GCM
        )
    }

    fun token(): String? = prefs.getString(KEY_TOKEN, null)

    fun expiresAt(): Long = prefs.getLong(KEY_EXPIRES_AT, 0L)

    fun isValid(): Boolean {
        val currentToken = token()
        return !currentToken.isNullOrBlank() &&
            expiresAt() > System.currentTimeMillis() + 60_000
    }

    fun saveToken(token: String, expiresInSeconds: Long) {
        val ttl = if (expiresInSeconds > 0) expiresInSeconds else 14_400L
        prefs.edit()
            .putString(KEY_TOKEN, token)
            .putLong(KEY_EXPIRES_AT, System.currentTimeMillis() + ttl * 1_000)
            .apply()
    }

    fun saveStudentToken(token: String, expiresInSeconds: Long) {
        val ttl = if (expiresInSeconds > 0) expiresInSeconds else 14_400L
        prefs.edit()
            .putString(KEY_STUDENT_TOKEN, token)
            .putLong(KEY_STUDENT_EXPIRES_AT, System.currentTimeMillis() + ttl * 1_000)
            .apply()
    }

    fun studentToken(): String? = prefs.getString(KEY_STUDENT_TOKEN, null)

    fun isStudentTokenValid(): Boolean =
        !studentToken().isNullOrBlank() &&
            prefs.getLong(KEY_STUDENT_EXPIRES_AT, 0L) > System.currentTimeMillis() + 60_000

    fun saveProfile(
        fullName: String,
        dni: String,
        studentCode: String,
        estudId: Int,
        persId: Int,
        period: Int
    ) {
        prefs.edit()
            .putString(KEY_FULL_NAME, fullName)
            .putString(KEY_DNI, dni)
            .putString(KEY_STUDENT_CODE, studentCode)
            .putInt(KEY_ESTUD_ID, estudId)
            .putInt(KEY_PERS_ID, persId)
            .putInt(KEY_PERIOD, period)
            .apply()
    }

    fun fullName(): String? = prefs.getString(KEY_FULL_NAME, null)

    fun dni(): String? = prefs.getString(KEY_DNI, null)

    fun studentCode(): String? = prefs.getString(KEY_STUDENT_CODE, null)

    fun estudId(): Int = prefs.getInt(KEY_ESTUD_ID, 0)

    fun persId(): Int = prefs.getInt(KEY_PERS_ID, 0)

    fun period(): Int = prefs.getInt(KEY_PERIOD, 20262)

    fun entrySoundEnabled(): Boolean = prefs.getBoolean(KEY_ENTRY_SOUND, true)

    fun setEntrySoundEnabled(enabled: Boolean) {
        prefs.edit().putBoolean(KEY_ENTRY_SOUND, enabled).apply()
    }

    fun themeMode(): String = prefs.getString(KEY_THEME_MODE, "system") ?: "system"

    fun setThemeMode(mode: String) {
        prefs.edit().putString(KEY_THEME_MODE, mode).apply()
    }

    fun serverUrl(): String = prefs.getString(KEY_SERVER_URL, "") ?: ""

    fun setServerUrl(url: String) {
        prefs.edit().putString(KEY_SERVER_URL, url.trim()).apply()
    }

    fun serverToken(): String = prefs.getString(KEY_SERVER_TOKEN, "") ?: ""

    fun setServerToken(token: String) {
        prefs.edit().putString(KEY_SERVER_TOKEN, token.trim()).apply()
    }

    fun savedAccounts(): List<SavedAccount> {
        val raw = prefs.getString(KEY_SAVED_ACCOUNTS, null) ?: return emptyList()
        return runCatching {
            accountsJson.decodeFromString<List<SavedAccount>>(raw)
        }.getOrDefault(emptyList())
    }

    fun saveAccount(dni: String, password: String? = null) {
        val normalized = dni.trim()
        if (normalized.isBlank()) return

        val accounts = savedAccounts().toMutableList()
        val index = accounts.indexOfFirst { it.dni == normalized }
        if (index >= 0) {
            val existing = accounts[index]
            accounts[index] = existing.copy(
                password = password ?: existing.password
            )
        } else {
            accounts += SavedAccount(dni = normalized, password = password)
        }
        prefs.edit()
            .putString(KEY_SAVED_ACCOUNTS, accountsJson.encodeToString(accounts))
            .apply()
    }

    fun forgetAccount(dni: String) {
        val normalized = dni.trim()
        val accounts = savedAccounts().filterNot { it.dni == normalized }
        val dismissed = prefs.getStringSet(KEY_DISMISSED_REMEMBER, emptySet())
            .orEmpty()
            .toMutableSet()
            .apply { remove(normalized) }

        prefs.edit()
            .putString(KEY_SAVED_ACCOUNTS, accountsJson.encodeToString(accounts))
            .putStringSet(KEY_DISMISSED_REMEMBER, dismissed)
            .apply()
    }

    fun forgetAllAccounts() {
        prefs.edit()
            .remove(KEY_SAVED_ACCOUNTS)
            .remove(KEY_DISMISSED_REMEMBER)
            .apply()
    }

    fun isRememberPromptDismissed(dni: String): Boolean =
        prefs.getStringSet(KEY_DISMISSED_REMEMBER, emptySet())
            .orEmpty()
            .contains(dni.trim())

    fun dismissRememberPrompt(dni: String) {
        val dismissed = prefs.getStringSet(KEY_DISMISSED_REMEMBER, emptySet())
            .orEmpty()
            .toMutableSet()
            .apply { add(dni.trim()) }
        prefs.edit().putStringSet(KEY_DISMISSED_REMEMBER, dismissed).apply()
    }

    fun clearRememberPromptDismissed(dni: String) {
        val dismissed = prefs.getStringSet(KEY_DISMISSED_REMEMBER, emptySet())
            .orEmpty()
            .toMutableSet()
            .apply { remove(dni.trim()) }
        prefs.edit().putStringSet(KEY_DISMISSED_REMEMBER, dismissed).apply()
    }

    fun clearSession() {
        val keep = setOf(
            KEY_SAVED_ACCOUNTS,
            KEY_DISMISSED_REMEMBER,
            KEY_ENTRY_SOUND,
            KEY_THEME_MODE,
            KEY_SERVER_URL,
            KEY_SERVER_TOKEN
        )
        val editor = prefs.edit()
        prefs.all.keys
            .filterNot { it in keep }
            .forEach { editor.remove(it) }
        editor.apply()
    }

    fun saveActivityStatus(cacheKey: String, status: String) {
        val key = KEY_ACTIVITY_STATUS_PREFIX + cacheKey
        prefs.edit()
            .putString(key, status)
            .putLong(key + KEY_ACTIVITY_STATUS_AT_SUFFIX, System.currentTimeMillis())
            .apply()
    }

    fun activityStatus(cacheKey: String): String? {
        val key = KEY_ACTIVITY_STATUS_PREFIX + cacheKey
        val savedAt = prefs.getLong(key + KEY_ACTIVITY_STATUS_AT_SUFFIX, 0L)
        if (savedAt <= 0L || System.currentTimeMillis() - savedAt > ACTIVITY_STATUS_TTL_MS) {
            prefs.edit()
                .remove(key)
                .remove(key + KEY_ACTIVITY_STATUS_AT_SUFFIX)
                .apply()
            return null
        }
        return prefs.getString(key, null)
    }

    fun fullStatusSyncAt(): Long = prefs.getLong(KEY_FULL_STATUS_SYNC_AT, 0L)

    fun saveFullStatusSyncAt(timestamp: Long = System.currentTimeMillis()) {
        prefs.edit().putLong(KEY_FULL_STATUS_SYNC_AT, timestamp).apply()
    }

    fun clearActivityStatuses() {
        val keys = prefs.all.keys
            .filter { it.startsWith(KEY_ACTIVITY_STATUS_PREFIX) }
        val editor = prefs.edit()
        keys.forEach { editor.remove(it) }
        editor.remove(KEY_FULL_STATUS_SYNC_AT)
        editor.apply()
    }

    fun clear() {
        prefs.edit().clear().apply()
    }

    private companion object {
        const val KEY_TOKEN = "access_token"
        const val KEY_EXPIRES_AT = "expires_at"
        const val KEY_STUDENT_TOKEN = "student_access_token"
        const val KEY_STUDENT_EXPIRES_AT = "student_expires_at"
        const val KEY_FULL_NAME = "full_name"
        const val KEY_DNI = "dni"
        const val KEY_STUDENT_CODE = "student_code"
        const val KEY_ESTUD_ID = "estud_id"
        const val KEY_PERS_ID = "pers_id"
        const val KEY_PERIOD = "period"
        const val KEY_ENTRY_SOUND = "entry_sound_enabled"
        const val KEY_THEME_MODE = "theme_mode"
        const val KEY_SERVER_URL = "server_url"
        const val KEY_SERVER_TOKEN = "server_token"
        const val KEY_SAVED_ACCOUNTS = "saved_accounts"
        const val KEY_DISMISSED_REMEMBER = "dismissed_remember_accounts"
        const val KEY_ACTIVITY_STATUS_PREFIX = "activity_status_"
        const val KEY_ACTIVITY_STATUS_AT_SUFFIX = "_at"
        const val KEY_FULL_STATUS_SYNC_AT = "full_status_sync_at"
        const val ACTIVITY_STATUS_TTL_MS = 7L * 24 * 60 * 60 * 1000
    }
}
