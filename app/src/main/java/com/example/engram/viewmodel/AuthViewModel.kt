package com.example.engram.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.engram.data.repository.AuthRepository
import com.example.engram.data.repository.FakeAuthRepository
import com.example.engram.data.repository.FakeSyncRepository
import com.example.engram.data.repository.InMemoryEngramRepository
import com.example.engram.data.repository.SyncRepository
import com.example.engram.model.AuthApiException
import com.example.engram.model.SyncStatus
import com.example.engram.model.UserProfile
import com.example.engram.model.UserRole
import com.example.engram.worker.BackgroundWorkScheduler
import com.example.engram.worker.NoOpWorkScheduler
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

private data class AuthOperationState(
    val isAuthLoading: Boolean = false,
    val authError: String? = null,
    val authCompletedEventId: Long? = null,
    val isProfileRefreshing: Boolean = false,
    val profileError: String? = null,
    val isUpdatingProfile: Boolean = false,
    val isSyncing: Boolean = false,
    val syncError: String? = null,
    val feedbackMessage: UiFeedbackMessage? = null
)

/**
 * MVVM ViewModel managing:
 * - Sign-Up, Sign-In, Logout, and session persistence across restarts
 * - Guest vs Authenticated role state and remote user profile retrieval/editing
 * - Cloud Memory Palace synchronization (upload & restore)
 * - WorkManager background task scheduling and status observation
 */
class AuthViewModel(
    private val authRepository: AuthRepository = FakeAuthRepository(),
    private val syncRepository: SyncRepository = FakeSyncRepository(
        InMemoryEngramRepository(),
        authRepository
    ),
    private val workScheduler: BackgroundWorkScheduler = NoOpWorkScheduler()
) : ViewModel() {

    private val opsState = MutableStateFlow(AuthOperationState())
    private var lastProfileFetchTimestamp: Long = 0L

    private val sessionFlow = combine(
        authRepository.authToken,
        authRepository.currentUser,
        authRepository.serverBaseUrl,
        authRepository.autoSyncEnabled,
        authRepository.dailyReminderEnabled
    ) { token, profile, serverUrl, autoSync, dailyReminder ->
        SessionSnapshot(
            token = token,
            profile = profile,
            serverUrl = serverUrl,
            autoSync = autoSync,
            dailyReminder = dailyReminder
        )
    }

    private val workFlow = combine(
        syncRepository.syncStatus,
        workScheduler.observeCloudSyncWorkState(),
        workScheduler.observeRecallReminderWorkState()
    ) { syncStatus, cloudWork, recallWork ->
        WorkSnapshot(syncStatus, cloudWork, recallWork)
    }

    val uiState: StateFlow<AuthUiState> = combine(
        sessionFlow,
        workFlow,
        opsState
    ) { session, work, ops ->
        val authenticated = !session.token.isNullOrBlank() && session.profile != null
        AuthUiState(
            user = if (authenticated) session.profile else null,
            role = if (authenticated) UserRole.AUTHENTICATED else UserRole.GUEST,
            isAuthLoading = ops.isAuthLoading,
            authError = ops.authError,
            authCompletedEventId = ops.authCompletedEventId,
            isProfileRefreshing = ops.isProfileRefreshing,
            profileError = ops.profileError,
            isUpdatingProfile = ops.isUpdatingProfile,
            syncStatus = work.syncStatus,
            isSyncing = ops.isSyncing,
            syncError = ops.syncError,
            serverBaseUrl = session.serverUrl,
            autoSyncEnabled = session.autoSync,
            dailyReminderEnabled = session.dailyReminder,
            cloudSyncWorkState = work.cloudWorkState,
            recallReminderWorkState = work.recallWorkState,
            feedbackMessage = ops.feedbackMessage
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.Eagerly,
        initialValue = AuthUiState(
            user = authRepository.getCachedProfile(),
            role = if (authRepository.isAuthenticated() && authRepository.getCachedProfile() != null) {
                UserRole.AUTHENTICATED
            } else {
                UserRole.GUEST
            },
            serverBaseUrl = authRepository.getServerBaseUrl()
        )
    )

    // --- Validation Helpers ---

    fun validateEmail(email: String): String? {
        val trimmed = email.trim()
        if (trimmed.isEmpty()) return "Email is required"
        if (!EMAIL_PATTERN.matches(trimmed)) return "Enter a valid email address"
        return null
    }

    fun validatePassword(password: String): String? {
        if (password.isEmpty()) return "Password is required"
        if (password.length < 8) return "Password must be at least 8 characters"
        return null
    }

    fun validateDisplayName(displayName: String): String? {
        val trimmed = displayName.trim()
        if (trimmed.length < 2) return "Display name must be at least 2 characters"
        if (trimmed.length > 50) return "Display name must be 50 characters or fewer"
        return null
    }

    // --- Authentication Actions ---

    fun signUp(
        email: String,
        password: String,
        confirmPassword: String,
        displayName: String,
        bio: String,
        preferredLanguage: String
    ) {
        val emailErr = validateEmail(email)
        val passErr = validatePassword(password)
        val nameErr = validateDisplayName(displayName)
        val confirmErr = if (password != confirmPassword) "Passwords do not match" else null

        val firstError = emailErr ?: passErr ?: confirmErr ?: nameErr
        if (firstError != null) {
            opsState.update { it.copy(authError = firstError) }
            return
        }

        opsState.update { it.copy(isAuthLoading = true, authError = null) }
        viewModelScope.launch {
            val result = authRepository.register(
                email = email,
                password = password,
                displayName = displayName,
                bio = bio,
                preferredLanguage = preferredLanguage
            )
            result.fold(
                onSuccess = { profile ->
                    lastProfileFetchTimestamp = System.currentTimeMillis()
                    if (uiState.value.autoSyncEnabled) {
                        workScheduler.schedulePeriodicCloudSync(true)
                    }
                    opsState.update {
                        it.copy(
                            isAuthLoading = false,
                            authError = null,
                            authCompletedEventId = System.nanoTime(),
                            feedbackMessage = UiFeedbackMessage(
                                id = System.nanoTime(),
                                message = "Welcome to Presque Vu, ${profile.displayName}!"
                            )
                        )
                    }
                },
                onFailure = { error ->
                    opsState.update {
                        it.copy(
                            isAuthLoading = false,
                            authError = error.message ?: "Could not create account."
                        )
                    }
                }
            )
        }
    }

    fun signIn(email: String, password: String) {
        val emailErr = validateEmail(email)
        val passErr = if (password.isEmpty()) "Password is required" else null
        val firstError = emailErr ?: passErr
        if (firstError != null) {
            opsState.update { it.copy(authError = firstError) }
            return
        }

        opsState.update { it.copy(isAuthLoading = true, authError = null) }
        viewModelScope.launch {
            val result = authRepository.login(email = email, password = password)
            result.fold(
                onSuccess = { profile ->
                    lastProfileFetchTimestamp = System.currentTimeMillis()
                    if (uiState.value.autoSyncEnabled) {
                        workScheduler.schedulePeriodicCloudSync(true)
                    }
                    opsState.update {
                        it.copy(
                            isAuthLoading = false,
                            authError = null,
                            authCompletedEventId = System.nanoTime(),
                            feedbackMessage = UiFeedbackMessage(
                                id = System.nanoTime(),
                                message = "Signed in as ${profile.displayName}"
                            )
                        )
                    }
                },
                onFailure = { error ->
                    opsState.update {
                        it.copy(
                            isAuthLoading = false,
                            authError = error.message ?: "Sign-in failed."
                        )
                    }
                }
            )
        }
    }

    fun logout() {
        opsState.update { it.copy(isAuthLoading = true, authError = null, profileError = null, syncError = null) }
        viewModelScope.launch {
            authRepository.logout()
            workScheduler.schedulePeriodicCloudSync(false)
            lastProfileFetchTimestamp = 0L
            opsState.update {
                it.copy(
                    isAuthLoading = false,
                    feedbackMessage = UiFeedbackMessage(
                        id = System.nanoTime(),
                        message = "Signed out. Switched to Guest Mode."
                    )
                )
            }
        }
    }

    fun clearAuthError() {
        opsState.update { it.copy(authError = null) }
    }

    fun consumeAuthCompletedEvent() {
        opsState.update { it.copy(authCompletedEventId = null) }
    }

    // --- Remote Profile ---

    /**
     * Fetches the authenticated user's profile remotely from `GET /api/profile`.
     * Skips unnecessary duplicate requests if freshly fetched unless [force] is true.
     */
    fun refreshRemoteProfile(force: Boolean = false) {
        if (!authRepository.isAuthenticated()) return
        if (opsState.value.isProfileRefreshing) return

        val now = System.currentTimeMillis()
        if (!force && lastProfileFetchTimestamp > 0L && (now - lastProfileFetchTimestamp) < PROFILE_TTL_MS) {
            return
        }

        opsState.update { it.copy(isProfileRefreshing = true, profileError = null) }
        viewModelScope.launch {
            val result = authRepository.fetchRemoteProfile()
            result.fold(
                onSuccess = {
                    lastProfileFetchTimestamp = System.currentTimeMillis()
                    opsState.update {
                        it.copy(
                            isProfileRefreshing = false,
                            profileError = null,
                            feedbackMessage = if (force) {
                                UiFeedbackMessage(System.nanoTime(), "Profile refreshed from server")
                            } else {
                                it.feedbackMessage
                            }
                        )
                    }
                },
                onFailure = { error ->
                    val authError = error as? AuthApiException
                    opsState.update {
                        it.copy(
                            isProfileRefreshing = false,
                            profileError = error.message ?: "Could not refresh profile.",
                            feedbackMessage = if (authError?.isUnauthorized == true) {
                                UiFeedbackMessage(
                                    System.nanoTime(),
                                    "Session expired. Please sign in again."
                                )
                            } else {
                                it.feedbackMessage
                            }
                        )
                    }
                }
            )
        }
    }

    fun updateRemoteProfile(
        displayName: String,
        bio: String,
        preferredLanguage: String
    ) {
        val nameErr = validateDisplayName(displayName)
        if (nameErr != null) {
            opsState.update { it.copy(profileError = nameErr) }
            return
        }

        opsState.update { it.copy(isUpdatingProfile = true, profileError = null) }
        viewModelScope.launch {
            val result = authRepository.updateRemoteProfile(
                displayName = displayName,
                bio = bio,
                preferredLanguage = preferredLanguage
            )
            result.fold(
                onSuccess = {
                    lastProfileFetchTimestamp = System.currentTimeMillis()
                    opsState.update {
                        it.copy(
                            isUpdatingProfile = false,
                            profileError = null,
                            feedbackMessage = UiFeedbackMessage(
                                System.nanoTime(),
                                "Profile saved remotely"
                            )
                        )
                    }
                },
                onFailure = { error ->
                    opsState.update {
                        it.copy(
                            isUpdatingProfile = false,
                            profileError = error.message ?: "Failed to update profile."
                        )
                    }
                }
            )
        }
    }

    // --- Cloud Synchronization ---

    fun syncLocalToCloud() {
        if (!authRepository.isAuthenticated()) {
            opsState.update {
                it.copy(
                    syncError = "Sign in to synchronize your Memory Palace to the cloud.",
                    feedbackMessage = UiFeedbackMessage(System.nanoTime(), "Sign in required for Cloud Sync")
                )
            }
            return
        }
        if (opsState.value.isSyncing) return

        opsState.update { it.copy(isSyncing = true, syncError = null) }
        viewModelScope.launch {
            val result = syncRepository.syncLocalToCloud()
            result.fold(
                onSuccess = { status ->
                    opsState.update {
                        it.copy(
                            isSyncing = false,
                            syncError = null,
                            feedbackMessage = UiFeedbackMessage(
                                System.nanoTime(),
                                status.lastSyncMessage
                            )
                        )
                    }
                },
                onFailure = { error ->
                    opsState.update {
                        it.copy(
                            isSyncing = false,
                            syncError = error.message ?: "Cloud synchronization failed."
                        )
                    }
                }
            )
        }
    }

    fun restoreFromCloud() {
        if (!authRepository.isAuthenticated()) {
            opsState.update {
                it.copy(
                    syncError = "Sign in to restore your cloud backup.",
                    feedbackMessage = UiFeedbackMessage(System.nanoTime(), "Sign in required to restore backup")
                )
            }
            return
        }
        if (opsState.value.isSyncing) return

        opsState.update { it.copy(isSyncing = true, syncError = null) }
        viewModelScope.launch {
            val result = syncRepository.restoreFromCloud()
            result.fold(
                onSuccess = { status ->
                    opsState.update {
                        it.copy(
                            isSyncing = false,
                            syncError = null,
                            feedbackMessage = UiFeedbackMessage(
                                System.nanoTime(),
                                status.lastSyncMessage
                            )
                        )
                    }
                },
                onFailure = { error ->
                    opsState.update {
                        it.copy(
                            isSyncing = false,
                            syncError = error.message ?: "Cloud restore failed."
                        )
                    }
                }
            )
        }
    }

    // --- WorkManager & Settings ---

    fun setAutoSyncEnabled(enabled: Boolean) {
        authRepository.setAutoSyncEnabled(enabled)
        workScheduler.schedulePeriodicCloudSync(enabled && authRepository.isAuthenticated())
        emitFeedback(
            if (enabled) "Periodic background sync enabled (Wi-Fi/Network)" else "Periodic background sync paused"
        )
    }

    fun setDailyReminderEnabled(enabled: Boolean) {
        authRepository.setDailyReminderEnabled(enabled)
        workScheduler.scheduleDailyRecallReminder(enabled)
        emitFeedback(
            if (enabled) "Daily recall reminders scheduled via WorkManager" else "Daily recall reminders paused"
        )
    }

    fun enqueueBackgroundCloudSync() {
        workScheduler.enqueueImmediateCloudSync()
        emitFeedback("Background sync job queued with network constraint")
    }

    fun enqueueImmediateRecallReminderCheck() {
        workScheduler.enqueueImmediateRecallCheck()
        emitFeedback("Recall reminder check queued via WorkManager")
    }

    fun updateServerBaseUrl(url: String) {
        authRepository.updateServerBaseUrl(url)
        emitFeedback("Backend server URL updated")
    }

    fun emitFeedback(message: String) {
        opsState.update {
            it.copy(feedbackMessage = UiFeedbackMessage(System.nanoTime(), message))
        }
    }

    fun clearFeedbackMessage() {
        opsState.update { it.copy(feedbackMessage = null) }
    }

    private data class SessionSnapshot(
        val token: String?,
        val profile: UserProfile?,
        val serverUrl: String,
        val autoSync: Boolean,
        val dailyReminder: Boolean
    )

    private data class WorkSnapshot(
        val syncStatus: SyncStatus,
        val cloudWorkState: String,
        val recallWorkState: String
    )

    companion object {
        private val EMAIL_PATTERN = Regex("^[A-Za-z0-9._%+-]+@[A-Za-z0-9.-]+\\.[A-Za-z]{2,}$")
        private const val PROFILE_TTL_MS = 60_000L

        fun provideFactory(
            authRepository: AuthRepository,
            syncRepository: SyncRepository,
            workScheduler: BackgroundWorkScheduler
        ): ViewModelProvider.Factory = object : ViewModelProvider.Factory {
            @Suppress("UNCHECKED_CAST")
            override fun <T : ViewModel> create(modelClass: Class<T>): T {
                if (modelClass.isAssignableFrom(AuthViewModel::class.java)) {
                    return AuthViewModel(authRepository, syncRepository, workScheduler) as T
                }
                throw IllegalArgumentException("Unknown ViewModel class: ${modelClass.name}")
            }
        }
    }
}
