package com.example.engram.viewmodel

import com.example.engram.data.local.SessionStore
import com.example.engram.model.SyncStatus
import com.example.engram.model.UserProfile
import com.example.engram.model.UserRole

/**
 * Immutable UI state for Authentication, Remote User Profile, Cloud Sync,
 * and WorkManager / Notification preferences.
 */
data class AuthUiState(
    val user: UserProfile? = null,
    val role: UserRole = UserRole.GUEST,
    val isAuthLoading: Boolean = false,
    val authError: String? = null,
    val authCompletedEventId: Long? = null,
    val isProfileRefreshing: Boolean = false,
    val profileError: String? = null,
    val isUpdatingProfile: Boolean = false,
    val syncStatus: SyncStatus = SyncStatus(),
    val isSyncing: Boolean = false,
    val syncError: String? = null,
    val serverBaseUrl: String = SessionStore.DEFAULT_BACKEND_URL,
    val autoSyncEnabled: Boolean = true,
    val dailyReminderEnabled: Boolean = true,
    val cloudSyncWorkState: String = "Idle",
    val recallReminderWorkState: String = "Idle",
    val feedbackMessage: UiFeedbackMessage? = null
) {
    val isAuthenticated: Boolean
        get() = role == UserRole.AUTHENTICATED && user != null
}
