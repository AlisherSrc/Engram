package com.example.engram.data.local

import android.content.Context
import com.example.engram.model.CloudBackupStats
import com.example.engram.model.UserProfile
import com.example.engram.model.UserRole
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * Abstraction for persisting authentication sessions, cached user profile data,
 * background scheduling preferences, and backend server URL across application restarts.
 */
interface SessionStore {
    val authTokenFlow: Flow<String?>
    val cachedProfileFlow: Flow<UserProfile?>
    val serverBaseUrlFlow: Flow<String>
    val autoSyncEnabledFlow: Flow<Boolean>
    val dailyReminderEnabledFlow: Flow<Boolean>

    fun getAuthToken(): String?
    fun getCachedProfile(): UserProfile?
    fun getServerBaseUrl(): String
    fun isAutoSyncEnabled(): Boolean
    fun isDailyReminderEnabled(): Boolean

    fun saveSession(token: String, profile: UserProfile)
    fun updateCachedProfile(profile: UserProfile)
    fun clearSession()
    fun setServerBaseUrl(url: String)
    fun setAutoSyncEnabled(enabled: Boolean)
    fun setDailyReminderEnabled(enabled: Boolean)

    companion object {
        const val DEFAULT_BACKEND_URL = "http://127.0.0.1:8080/"
    }
}

/**
 * SharedPreferences-backed [SessionStore] preserving user authentication sessions
 * and cached remote profile metadata safely across full app restarts.
 */
class SharedPrefsSessionStore(context: Context) : SessionStore {

    private val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    private val _authToken = MutableStateFlow(readToken())
    private val _cachedProfile = MutableStateFlow(readProfile())
    private val _serverBaseUrl = MutableStateFlow(readServerUrl())
    private val _autoSyncEnabled = MutableStateFlow(prefs.getBoolean(KEY_AUTO_SYNC, true))
    private val _dailyReminderEnabled = MutableStateFlow(prefs.getBoolean(KEY_DAILY_REMINDER, true))

    override val authTokenFlow: Flow<String?> = _authToken.asStateFlow()
    override val cachedProfileFlow: Flow<UserProfile?> = _cachedProfile.asStateFlow()
    override val serverBaseUrlFlow: Flow<String> = _serverBaseUrl.asStateFlow()
    override val autoSyncEnabledFlow: Flow<Boolean> = _autoSyncEnabled.asStateFlow()
    override val dailyReminderEnabledFlow: Flow<Boolean> = _dailyReminderEnabled.asStateFlow()

    override fun getAuthToken(): String? = _authToken.value
    override fun getCachedProfile(): UserProfile? = _cachedProfile.value
    override fun getServerBaseUrl(): String = _serverBaseUrl.value
    override fun isAutoSyncEnabled(): Boolean = _autoSyncEnabled.value
    override fun isDailyReminderEnabled(): Boolean = _dailyReminderEnabled.value

    override fun saveSession(token: String, profile: UserProfile) {
        prefs.edit()
            .putString(KEY_AUTH_TOKEN, token)
            .apply { writeProfileFields(this, profile) }
            .apply()
        _authToken.value = token
        _cachedProfile.value = profile
    }

    override fun updateCachedProfile(profile: UserProfile) {
        prefs.edit()
            .apply { writeProfileFields(this, profile) }
            .apply()
        _cachedProfile.value = profile
    }

    override fun clearSession() {
        prefs.edit()
            .remove(KEY_AUTH_TOKEN)
            .remove(KEY_USER_ID)
            .remove(KEY_USER_EMAIL)
            .remove(KEY_USER_DISPLAY_NAME)
            .remove(KEY_USER_BIO)
            .remove(KEY_USER_LANG)
            .remove(KEY_USER_CREATED_AT)
            .remove(KEY_USER_LAST_SYNC_AT)
            .remove(KEY_STAT_CONSTANTS)
            .remove(KEY_STAT_LEXICON)
            .remove(KEY_STAT_ROOMS)
            .remove(KEY_STAT_SESSIONS)
            .apply()
        _authToken.value = null
        _cachedProfile.value = null
    }

    override fun setServerBaseUrl(url: String) {
        val normalized = normalizeUrl(url)
        prefs.edit().putString(KEY_SERVER_URL, normalized).apply()
        _serverBaseUrl.value = normalized
    }

    override fun setAutoSyncEnabled(enabled: Boolean) {
        prefs.edit().putBoolean(KEY_AUTO_SYNC, enabled).apply()
        _autoSyncEnabled.value = enabled
    }

    override fun setDailyReminderEnabled(enabled: Boolean) {
        prefs.edit().putBoolean(KEY_DAILY_REMINDER, enabled).apply()
        _dailyReminderEnabled.value = enabled
    }

    private fun readToken(): String? = prefs.getString(KEY_AUTH_TOKEN, null)?.takeIf { it.isNotBlank() }

    private fun readServerUrl(): String =
        normalizeUrl(prefs.getString(KEY_SERVER_URL, SessionStore.DEFAULT_BACKEND_URL) ?: SessionStore.DEFAULT_BACKEND_URL)

    private fun readProfile(): UserProfile? {
        val id = prefs.getString(KEY_USER_ID, null) ?: return null
        val email = prefs.getString(KEY_USER_EMAIL, null) ?: return null
        val displayName = prefs.getString(KEY_USER_DISPLAY_NAME, null) ?: return null
        val lastSyncRaw = prefs.getLong(KEY_USER_LAST_SYNC_AT, -1L)
        return UserProfile(
            id = id,
            email = email,
            displayName = displayName,
            bio = prefs.getString(KEY_USER_BIO, "") ?: "",
            preferredLanguage = prefs.getString(KEY_USER_LANG, "EN") ?: "EN",
            role = UserRole.AUTHENTICATED,
            createdAt = prefs.getLong(KEY_USER_CREATED_AT, 0L),
            lastSyncAt = if (lastSyncRaw > 0L) lastSyncRaw else null,
            cloudStats = CloudBackupStats(
                constantsCount = prefs.getInt(KEY_STAT_CONSTANTS, 0),
                lexiconCount = prefs.getInt(KEY_STAT_LEXICON, 0),
                palaceRoomsCount = prefs.getInt(KEY_STAT_ROOMS, 0),
                recallSessionsCount = prefs.getInt(KEY_STAT_SESSIONS, 0)
            )
        )
    }

    private fun writeProfileFields(editor: android.content.SharedPreferences.Editor, profile: UserProfile) {
        editor.putString(KEY_USER_ID, profile.id)
        editor.putString(KEY_USER_EMAIL, profile.email)
        editor.putString(KEY_USER_DISPLAY_NAME, profile.displayName)
        editor.putString(KEY_USER_BIO, profile.bio)
        editor.putString(KEY_USER_LANG, profile.preferredLanguage)
        editor.putLong(KEY_USER_CREATED_AT, profile.createdAt)
        editor.putLong(KEY_USER_LAST_SYNC_AT, profile.lastSyncAt ?: -1L)
        editor.putInt(KEY_STAT_CONSTANTS, profile.cloudStats.constantsCount)
        editor.putInt(KEY_STAT_LEXICON, profile.cloudStats.lexiconCount)
        editor.putInt(KEY_STAT_ROOMS, profile.cloudStats.palaceRoomsCount)
        editor.putInt(KEY_STAT_SESSIONS, profile.cloudStats.recallSessionsCount)
    }

    companion object {
        private const val PREFS_NAME = "engram_auth_session_prefs"
        private const val KEY_AUTH_TOKEN = "auth_token"
        private const val KEY_USER_ID = "user_id"
        private const val KEY_USER_EMAIL = "user_email"
        private const val KEY_USER_DISPLAY_NAME = "user_display_name"
        private const val KEY_USER_BIO = "user_bio"
        private const val KEY_USER_LANG = "user_lang"
        private const val KEY_USER_CREATED_AT = "user_created_at"
        private const val KEY_USER_LAST_SYNC_AT = "user_last_sync_at"
        private const val KEY_STAT_CONSTANTS = "stat_constants"
        private const val KEY_STAT_LEXICON = "stat_lexicon"
        private const val KEY_STAT_ROOMS = "stat_rooms"
        private const val KEY_STAT_SESSIONS = "stat_sessions"
        private const val KEY_SERVER_URL = "backend_server_url"
        private const val KEY_AUTO_SYNC = "work_auto_sync_enabled"
        private const val KEY_DAILY_REMINDER = "work_daily_reminder_enabled"

        fun normalizeUrl(raw: String): String {
            val trimmed = raw.trim().ifBlank { SessionStore.DEFAULT_BACKEND_URL }
            val withScheme = if (trimmed.startsWith("http://") || trimmed.startsWith("https://")) {
                trimmed
            } else {
                "http://$trimmed"
            }
            return if (withScheme.endsWith("/")) withScheme else "$withScheme/"
        }
    }
}

/**
 * In-memory [SessionStore] for deterministic JVM unit tests and Compose previews.
 */
class InMemorySessionStore(
    initialToken: String? = null,
    initialProfile: UserProfile? = null,
    initialUrl: String = SessionStore.DEFAULT_BACKEND_URL
) : SessionStore {

    private val _authToken = MutableStateFlow(initialToken)
    private val _cachedProfile = MutableStateFlow(initialProfile)
    private val _serverBaseUrl = MutableStateFlow(initialUrl)
    private val _autoSyncEnabled = MutableStateFlow(true)
    private val _dailyReminderEnabled = MutableStateFlow(true)

    override val authTokenFlow: Flow<String?> = _authToken.asStateFlow()
    override val cachedProfileFlow: Flow<UserProfile?> = _cachedProfile.asStateFlow()
    override val serverBaseUrlFlow: Flow<String> = _serverBaseUrl.asStateFlow()
    override val autoSyncEnabledFlow: Flow<Boolean> = _autoSyncEnabled.asStateFlow()
    override val dailyReminderEnabledFlow: Flow<Boolean> = _dailyReminderEnabled.asStateFlow()

    override fun getAuthToken(): String? = _authToken.value
    override fun getCachedProfile(): UserProfile? = _cachedProfile.value
    override fun getServerBaseUrl(): String = _serverBaseUrl.value
    override fun isAutoSyncEnabled(): Boolean = _autoSyncEnabled.value
    override fun isDailyReminderEnabled(): Boolean = _dailyReminderEnabled.value

    override fun saveSession(token: String, profile: UserProfile) {
        _authToken.value = token
        _cachedProfile.value = profile
    }

    override fun updateCachedProfile(profile: UserProfile) {
        _cachedProfile.value = profile
    }

    override fun clearSession() {
        _authToken.value = null
        _cachedProfile.value = null
    }

    override fun setServerBaseUrl(url: String) {
        _serverBaseUrl.value = SharedPrefsSessionStore.normalizeUrl(url)
    }

    override fun setAutoSyncEnabled(enabled: Boolean) {
        _autoSyncEnabled.value = enabled
    }

    override fun setDailyReminderEnabled(enabled: Boolean) {
        _dailyReminderEnabled.value = enabled
    }
}
