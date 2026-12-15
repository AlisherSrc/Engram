package com.example.engram.model

/**
 * Application role distinguishing unauthenticated Guest users from signed-in Authenticated users.
 */
enum class UserRole(val displayLabel: String) {
    GUEST("Guest"),
    AUTHENTICATED("Authenticated")
}

/**
 * Remote backup summary counts returned by the backend profile and sync endpoints.
 */
data class CloudBackupStats(
    val constantsCount: Int = 0,
    val lexiconCount: Int = 0,
    val palaceRoomsCount: Int = 0,
    val recallSessionsCount: Int = 0
) {
    val totalNodes: Int get() = constantsCount + lexiconCount
}

/**
 * Domain model representing a remotely retrieved user profile.
 */
data class UserProfile(
    val id: String,
    val email: String,
    val displayName: String,
    val bio: String = "",
    val preferredLanguage: String = "EN",
    val role: UserRole = UserRole.AUTHENTICATED,
    val createdAt: Long = 0L,
    val lastSyncAt: Long? = null,
    val cloudStats: CloudBackupStats = CloudBackupStats()
) {
    val initials: String
        get() = displayName
            .trim()
            .split(Regex("\\s+"))
            .filter { it.isNotBlank() }
            .take(2)
            .joinToString("") { it.first().uppercase() }
            .ifBlank { "PV" }
}

/**
 * Domain model representing local-to-cloud synchronization metadata persisted in Room.
 */
data class SyncStatus(
    val pendingChangesCount: Int = 0,
    val lastSyncedAt: Long? = null,
    val lastSyncMessage: String = "Ready for cloud sync",
    val isSyncError: Boolean = false,
    val ownerUserId: String? = null
)

/**
 * Complete Memory Palace data snapshot exchanged during cloud synchronization.
 */
data class PalaceSnapshot(
    val constants: List<ConstantItem>,
    val lexicon: List<LexiconItem>,
    val palaceRooms: List<PalaceRoom>,
    val palaceLinks: List<PalaceNodeLink>,
    val recallSessions: List<RecallSessionRecord>,
    val syncedAt: Long? = null,
    val hasSnapshot: Boolean = true
)

/**
 * Typed authentication and remote API exception carrying HTTP/auth classification
 * so ViewModels and Workers can distinguish 401 session expiration from transient network errors.
 */
class AuthApiException(
    override val message: String,
    val isUnauthorized: Boolean = false,
    val isNetworkError: Boolean = false,
    val httpCode: Int? = null,
    val errorCode: String? = null,
    cause: Throwable? = null
) : Exception(message, cause)

/**
 * Cached remote quotes bundle read reactively from Room for offline viewing.
 */
data class CachedQuotesBundle(
    val quotes: List<RemoteQuote> = emptyList(),
    val lastCachedAt: Long? = null,
    val isRandomBatch: Boolean = false,
    val totalAvailable: Int = 0
) {
    val isEmpty: Boolean get() = quotes.isEmpty()
}
