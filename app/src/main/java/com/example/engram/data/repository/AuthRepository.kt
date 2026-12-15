package com.example.engram.data.repository

import com.example.engram.data.local.InMemorySessionStore
import com.example.engram.data.local.SessionStore
import com.example.engram.data.remote.ApiErrorDto
import com.example.engram.data.remote.EngramBackendApiService
import com.example.engram.data.remote.LoginRequestDto
import com.example.engram.data.remote.RegisterRequestDto
import com.example.engram.data.remote.RetrofitClient
import com.example.engram.data.remote.UpdateProfileRequestDto
import com.example.engram.data.remote.toDomain
import com.example.engram.model.AuthApiException
import com.example.engram.model.CloudBackupStats
import com.example.engram.model.UserProfile
import com.example.engram.model.UserRole
import com.google.gson.Gson
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.withContext
import retrofit2.HttpException
import java.io.IOException
import java.net.ConnectException
import java.net.SocketTimeoutException
import java.net.UnknownHostException
import java.util.UUID

/**
 * Repository contract abstracting user authentication, session persistence,
 * and remote user profile operations.
 */
interface AuthRepository {
    val authToken: Flow<String?>
    val currentUser: Flow<UserProfile?>
    val serverBaseUrl: Flow<String>
    val autoSyncEnabled: Flow<Boolean>
    val dailyReminderEnabled: Flow<Boolean>

    fun isAuthenticated(): Boolean
    fun getCachedProfile(): UserProfile?
    fun getServerBaseUrl(): String
    fun getBackendService(): EngramBackendApiService

    suspend fun register(
        email: String,
        password: String,
        displayName: String,
        bio: String = "",
        preferredLanguage: String = "EN"
    ): Result<UserProfile>

    suspend fun login(email: String, password: String): Result<UserProfile>

    suspend fun logout(): Result<Unit>

    suspend fun fetchRemoteProfile(): Result<UserProfile>

    suspend fun updateRemoteProfile(
        displayName: String,
        bio: String,
        preferredLanguage: String
    ): Result<UserProfile>

    fun updateServerBaseUrl(url: String)
    fun setAutoSyncEnabled(enabled: Boolean)
    fun setDailyReminderEnabled(enabled: Boolean)
    fun clearSessionLocally()
}

/**
 * Production Retrofit-backed [AuthRepository] communicating with the Presque Vu REST Backend.
 * Persists JWT sessions and cached remote user profiles across restarts via [SessionStore].
 */
class RemoteAuthRepository(
    private val sessionStore: SessionStore,
    private val serviceFactory: (String, SessionStore) -> EngramBackendApiService = { url, store ->
        RetrofitClient.createBackendApiService(url, store)
    },
    private val ioDispatcher: CoroutineDispatcher = Dispatchers.IO
) : AuthRepository {

    private val gson = Gson()
    @Volatile
    private var cachedUrl: String = sessionStore.getServerBaseUrl()
    @Volatile
    private var cachedService: EngramBackendApiService = serviceFactory(cachedUrl, sessionStore)

    override val authToken: Flow<String?> = sessionStore.authTokenFlow
    override val currentUser: Flow<UserProfile?> = sessionStore.cachedProfileFlow
    override val serverBaseUrl: Flow<String> = sessionStore.serverBaseUrlFlow
    override val autoSyncEnabled: Flow<Boolean> = sessionStore.autoSyncEnabledFlow
    override val dailyReminderEnabled: Flow<Boolean> = sessionStore.dailyReminderEnabledFlow

    override fun isAuthenticated(): Boolean = !sessionStore.getAuthToken().isNullOrBlank()

    override fun getCachedProfile(): UserProfile? = sessionStore.getCachedProfile()

    override fun getServerBaseUrl(): String = sessionStore.getServerBaseUrl()

    override fun getBackendService(): EngramBackendApiService {
        val currentUrl = sessionStore.getServerBaseUrl()
        if (currentUrl != cachedUrl) {
            synchronized(this) {
                if (currentUrl != cachedUrl) {
                    cachedUrl = currentUrl
                    cachedService = serviceFactory(currentUrl, sessionStore)
                }
            }
        }
        return cachedService
    }

    override suspend fun register(
        email: String,
        password: String,
        displayName: String,
        bio: String,
        preferredLanguage: String
    ): Result<UserProfile> = withContext(ioDispatcher) {
        try {
            val response = getBackendService().register(
                RegisterRequestDto(
                    email = email.trim(),
                    password = password,
                    displayName = displayName.trim(),
                    bio = bio.trim(),
                    preferredLanguage = preferredLanguage.trim().uppercase().ifBlank { "EN" }
                )
            )
            val userDto = response.user
                ?: return@withContext Result.failure(AuthApiException("Server returned an empty user profile."))
            val token = response.accessToken.takeIf { it.isNotBlank() }
                ?: return@withContext Result.failure(AuthApiException("Server did not issue an access token."))
            val profile = userDto.toDomain()
            sessionStore.saveSession(token, profile)
            Result.success(profile)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(mapBackendException(e, handleSessionExpiry = false))
        }
    }

    override suspend fun login(email: String, password: String): Result<UserProfile> =
        withContext(ioDispatcher) {
            try {
                val response = getBackendService().login(
                    LoginRequestDto(email = email.trim(), password = password)
                )
                val userDto = response.user
                    ?: return@withContext Result.failure(AuthApiException("Server returned an empty user profile."))
                val token = response.accessToken.takeIf { it.isNotBlank() }
                    ?: return@withContext Result.failure(AuthApiException("Server did not issue an access token."))
                val profile = userDto.toDomain()
                sessionStore.saveSession(token, profile)
                Result.success(profile)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Result.failure(mapBackendException(e, handleSessionExpiry = false))
            }
        }

    override suspend fun logout(): Result<Unit> = withContext(ioDispatcher) {
        try {
            if (isAuthenticated()) {
                runCatching { getBackendService().logout() }
            }
            sessionStore.clearSession()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            sessionStore.clearSession()
            Result.success(Unit)
        }
    }

    override suspend fun fetchRemoteProfile(): Result<UserProfile> = withContext(ioDispatcher) {
        if (!isAuthenticated()) {
            return@withContext Result.failure(
                AuthApiException(
                    message = "Sign in to view your remote profile.",
                    isUnauthorized = true,
                    httpCode = 401
                )
            )
        }
        try {
            val response = getBackendService().getProfile()
            val profile = response.user?.toDomain()
                ?: return@withContext Result.failure(AuthApiException("Remote profile response was empty."))
            sessionStore.updateCachedProfile(profile)
            Result.success(profile)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(mapBackendException(e, handleSessionExpiry = true))
        }
    }

    override suspend fun updateRemoteProfile(
        displayName: String,
        bio: String,
        preferredLanguage: String
    ): Result<UserProfile> = withContext(ioDispatcher) {
        if (!isAuthenticated()) {
            return@withContext Result.failure(
                AuthApiException(
                    message = "Sign in to update your profile.",
                    isUnauthorized = true,
                    httpCode = 401
                )
            )
        }
        try {
            val response = getBackendService().updateProfile(
                UpdateProfileRequestDto(
                    displayName = displayName.trim(),
                    bio = bio.trim(),
                    preferredLanguage = preferredLanguage.trim().uppercase().ifBlank { "EN" }
                )
            )
            val profile = response.user?.toDomain()
                ?: return@withContext Result.failure(AuthApiException("Updated profile response was empty."))
            sessionStore.updateCachedProfile(profile)
            Result.success(profile)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(mapBackendException(e, handleSessionExpiry = true))
        }
    }

    override fun updateServerBaseUrl(url: String) {
        sessionStore.setServerBaseUrl(url)
    }

    override fun setAutoSyncEnabled(enabled: Boolean) {
        sessionStore.setAutoSyncEnabled(enabled)
    }

    override fun setDailyReminderEnabled(enabled: Boolean) {
        sessionStore.setDailyReminderEnabled(enabled)
    }

    override fun clearSessionLocally() {
        sessionStore.clearSession()
    }

    private fun mapBackendException(error: Throwable, handleSessionExpiry: Boolean): AuthApiException {
        if (error is AuthApiException) return error
        return when (error) {
            is HttpException -> {
                val code = error.code()
                val rawBody = runCatching { error.response()?.errorBody()?.string() }.getOrNull()
                val parsed = rawBody?.let {
                    runCatching { gson.fromJson(it, ApiErrorDto::class.java) }.getOrNull()
                }
                val isAuthFailure = code == 401 || code == 403
                if (isAuthFailure && handleSessionExpiry) {
                    sessionStore.clearSession()
                }
                val defaultMsg = when (code) {
                    400 -> "Please check your input and try again."
                    401 -> "Authentication failed or your session expired. Please sign in again."
                    403 -> "You do not have permission to access this feature."
                    409 -> "An account with this email already exists."
                    in 500..599 -> "Server encountered an error (HTTP $code). Please retry."
                    else -> "Request failed with HTTP $code."
                }
                AuthApiException(
                    message = parsed?.error?.takeIf { it.isNotBlank() } ?: defaultMsg,
                    isUnauthorized = isAuthFailure,
                    isNetworkError = false,
                    httpCode = code,
                    errorCode = parsed?.code,
                    cause = error
                )
            }

            is ConnectException -> AuthApiException(
                message = "Cannot connect to backend at ${sessionStore.getServerBaseUrl()}. Make sure the Presque Vu backend server is running.",
                isNetworkError = true,
                cause = error
            )

            is UnknownHostException -> AuthApiException(
                message = "No internet or host unreachable (${sessionStore.getServerBaseUrl()}). Check your network or server URL.",
                isNetworkError = true,
                cause = error
            )

            is SocketTimeoutException -> AuthApiException(
                message = "Connection to server timed out. Please retry.",
                isNetworkError = true,
                cause = error
            )

            is IOException -> AuthApiException(
                message = "Network error communicating with server. Please check your connection.",
                isNetworkError = true,
                cause = error
            )

            else -> AuthApiException(
                message = error.localizedMessage ?: "Unexpected authentication error.",
                cause = error
            )
        }
    }
}

/**
 * Deterministic in-memory [AuthRepository] for unit tests and Jetpack Compose previews.
 * Contains no hardcoded user accounts; callers register accounts explicitly in tests.
 */
class FakeAuthRepository(
    private val sessionStore: InMemorySessionStore = InMemorySessionStore()
) : AuthRepository {

    private data class StoredAccount(
        val password: String,
        val profile: UserProfile
    )

    private val accounts = mutableMapOf<String, StoredAccount>()
    var simulateNetworkFailure: Boolean = false
    var simulateUnauthorizedOnProfile: Boolean = false

    override val authToken: Flow<String?> = sessionStore.authTokenFlow
    override val currentUser: Flow<UserProfile?> = sessionStore.cachedProfileFlow
    override val serverBaseUrl: Flow<String> = sessionStore.serverBaseUrlFlow
    override val autoSyncEnabled: Flow<Boolean> = sessionStore.autoSyncEnabledFlow
    override val dailyReminderEnabled: Flow<Boolean> = sessionStore.dailyReminderEnabledFlow

    override fun isAuthenticated(): Boolean = !sessionStore.getAuthToken().isNullOrBlank()
    override fun getCachedProfile(): UserProfile? = sessionStore.getCachedProfile()
    override fun getServerBaseUrl(): String = sessionStore.getServerBaseUrl()

    override fun getBackendService(): EngramBackendApiService =
        throw UnsupportedOperationException("FakeAuthRepository does not expose a network Retrofit service.")

    override suspend fun register(
        email: String,
        password: String,
        displayName: String,
        bio: String,
        preferredLanguage: String
    ): Result<UserProfile> {
        if (simulateNetworkFailure) {
            return Result.failure(AuthApiException("Simulated network offline", isNetworkError = true))
        }
        val key = email.trim().lowercase()
        if (accounts.containsKey(key)) {
            return Result.failure(
                AuthApiException(
                    message = "An account with this email already exists.",
                    httpCode = 409,
                    errorCode = "EMAIL_EXISTS"
                )
            )
        }
        val profile = UserProfile(
            id = UUID.randomUUID().toString(),
            email = key,
            displayName = displayName.trim(),
            bio = bio.trim(),
            preferredLanguage = preferredLanguage.uppercase(),
            role = UserRole.AUTHENTICATED,
            createdAt = System.currentTimeMillis(),
            cloudStats = CloudBackupStats()
        )
        accounts[key] = StoredAccount(password = password, profile = profile)
        sessionStore.saveSession("fake-jwt-${profile.id}", profile)
        return Result.success(profile)
    }

    override suspend fun login(email: String, password: String): Result<UserProfile> {
        if (simulateNetworkFailure) {
            return Result.failure(AuthApiException("Simulated network offline", isNetworkError = true))
        }
        val key = email.trim().lowercase()
        val stored = accounts[key]
        if (stored == null || stored.password != password) {
            return Result.failure(
                AuthApiException(
                    message = "Invalid email or password.",
                    isUnauthorized = true,
                    httpCode = 401,
                    errorCode = "INVALID_CREDENTIALS"
                )
            )
        }
        sessionStore.saveSession("fake-jwt-${stored.profile.id}", stored.profile)
        return Result.success(stored.profile)
    }

    override suspend fun logout(): Result<Unit> {
        sessionStore.clearSession()
        return Result.success(Unit)
    }

    override suspend fun fetchRemoteProfile(): Result<UserProfile> {
        if (!isAuthenticated()) {
            return Result.failure(AuthApiException("Sign in required", isUnauthorized = true, httpCode = 401))
        }
        if (simulateUnauthorizedOnProfile) {
            sessionStore.clearSession()
            return Result.failure(
                AuthApiException("Session expired. Please sign in again.", isUnauthorized = true, httpCode = 401)
            )
        }
        if (simulateNetworkFailure) {
            return Result.failure(AuthApiException("Simulated network offline", isNetworkError = true))
        }
        val cached = sessionStore.getCachedProfile()
            ?: return Result.failure(AuthApiException("Profile not found", httpCode = 404))
        val latest = accounts[cached.email]?.profile ?: cached
        sessionStore.updateCachedProfile(latest)
        return Result.success(latest)
    }

    override suspend fun updateRemoteProfile(
        displayName: String,
        bio: String,
        preferredLanguage: String
    ): Result<UserProfile> {
        if (!isAuthenticated()) {
            return Result.failure(AuthApiException("Sign in required", isUnauthorized = true, httpCode = 401))
        }
        if (simulateNetworkFailure) {
            return Result.failure(AuthApiException("Simulated network offline", isNetworkError = true))
        }
        val current = sessionStore.getCachedProfile()
            ?: return Result.failure(AuthApiException("Profile not found", httpCode = 404))
        val updated = current.copy(
            displayName = displayName.trim(),
            bio = bio.trim(),
            preferredLanguage = preferredLanguage.uppercase()
        )
        accounts[current.email]?.let { existing ->
            accounts[current.email] = existing.copy(profile = updated)
        }
        sessionStore.updateCachedProfile(updated)
        return Result.success(updated)
    }

    override fun updateServerBaseUrl(url: String) = sessionStore.setServerBaseUrl(url)
    override fun setAutoSyncEnabled(enabled: Boolean) = sessionStore.setAutoSyncEnabled(enabled)
    override fun setDailyReminderEnabled(enabled: Boolean) = sessionStore.setDailyReminderEnabled(enabled)
    override fun clearSessionLocally() = sessionStore.clearSession()
}
