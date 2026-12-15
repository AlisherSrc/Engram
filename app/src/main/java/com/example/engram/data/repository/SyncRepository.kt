package com.example.engram.data.repository

import com.example.engram.data.local.SessionStore
import com.example.engram.data.local.SyncStatusDao
import com.example.engram.data.local.SyncStatusEntity
import com.example.engram.data.remote.toDomain
import com.example.engram.data.remote.toRequestDto
import com.example.engram.model.AuthApiException
import com.example.engram.model.CloudBackupStats
import com.example.engram.model.PalaceSnapshot
import com.example.engram.model.SyncStatus
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext
import retrofit2.HttpException
import java.io.IOException

/**
 * Repository coordinating bidirectional Memory Palace synchronization between
 * local Room storage and the authenticated REST backend.
 */
interface SyncRepository {
    val syncStatus: Flow<SyncStatus>

    suspend fun markLocalChangePending()
    suspend fun syncLocalToCloud(): Result<SyncStatus>
    suspend fun restoreFromCloud(): Result<SyncStatus>
}

class CloudSyncRepository(
    private val engramRepository: EngramRepository,
    private val authRepository: AuthRepository,
    private val sessionStore: SessionStore,
    private val syncStatusDao: SyncStatusDao,
    private val ioDispatcher: CoroutineDispatcher = Dispatchers.IO
) : SyncRepository {

    override val syncStatus: Flow<SyncStatus> = syncStatusDao.observeSyncStatus().map { entity ->
        if (entity == null) {
            SyncStatus()
        } else {
            SyncStatus(
                pendingChangesCount = entity.pendingChangesCount,
                lastSyncedAt = entity.lastSyncedAt,
                lastSyncMessage = entity.lastSyncMessage,
                isSyncError = entity.isSyncError,
                ownerUserId = entity.ownerUserId
            )
        }
    }

    override suspend fun markLocalChangePending() = withContext(ioDispatcher) {
        val current = syncStatusDao.getSyncStatusOnce() ?: SyncStatusEntity()
        val updatedCount = current.pendingChangesCount + 1
        syncStatusDao.upsertSyncStatus(
            current.copy(
                pendingChangesCount = updatedCount,
                lastSyncMessage = "$updatedCount offline change(s) pending sync",
                isSyncError = false,
                ownerUserId = sessionStore.getCachedProfile()?.id
            )
        )
    }

    override suspend fun syncLocalToCloud(): Result<SyncStatus> = withContext(ioDispatcher) {
        if (!authRepository.isAuthenticated()) {
            return@withContext Result.failure(
                AuthApiException(
                    message = "Sign in to synchronize your Memory Palace to the cloud.",
                    isUnauthorized = true,
                    httpCode = 401
                )
            )
        }

        try {
            val snapshot = engramRepository.exportSnapshot()
            val receipt = authRepository.getBackendService().uploadSnapshot(snapshot.toRequestDto())
            val syncedAt = if (receipt.syncedAt > 0L) receipt.syncedAt else System.currentTimeMillis()
            val stats = receipt.cloudStats?.toDomain() ?: CloudBackupStats(
                constantsCount = snapshot.constants.size,
                lexiconCount = snapshot.lexicon.size,
                palaceRoomsCount = snapshot.palaceRooms.size,
                recallSessionsCount = snapshot.recallSessions.size
            )

            sessionStore.getCachedProfile()?.let { cached ->
                sessionStore.updateCachedProfile(
                    cached.copy(lastSyncAt = syncedAt, cloudStats = stats)
                )
            }

            val updatedEntity = SyncStatusEntity(
                pendingChangesCount = 0,
                lastSyncedAt = syncedAt,
                lastSyncMessage = receipt.message.ifBlank { "Memory Palace synced to cloud" },
                isSyncError = false,
                ownerUserId = sessionStore.getCachedProfile()?.id
            )
            syncStatusDao.upsertSyncStatus(updatedEntity)

            Result.success(
                SyncStatus(
                    pendingChangesCount = 0,
                    lastSyncedAt = syncedAt,
                    lastSyncMessage = updatedEntity.lastSyncMessage,
                    isSyncError = false,
                    ownerUserId = updatedEntity.ownerUserId
                )
            )
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            val mapped = mapSyncError(e)
            val current = syncStatusDao.getSyncStatusOnce() ?: SyncStatusEntity()
            syncStatusDao.upsertSyncStatus(
                current.copy(
                    lastSyncMessage = mapped.message,
                    isSyncError = true
                )
            )
            Result.failure(mapped)
        }
    }

    override suspend fun restoreFromCloud(): Result<SyncStatus> = withContext(ioDispatcher) {
        if (!authRepository.isAuthenticated()) {
            return@withContext Result.failure(
                AuthApiException(
                    message = "Sign in to restore your Memory Palace from the cloud.",
                    isUnauthorized = true,
                    httpCode = 401
                )
            )
        }

        try {
            val response = authRepository.getBackendService().downloadSnapshot()
            if (!response.hasSnapshot) {
                return@withContext Result.failure(
                    AuthApiException("No cloud backup exists yet for this account. Upload a backup first.")
                )
            }
            val snapshot = response.toDomain()
            engramRepository.replaceAllFromSnapshot(snapshot)
            val syncedAt = snapshot.syncedAt ?: System.currentTimeMillis()
            val message = "Restored ${snapshot.constants.size} constants, ${snapshot.lexicon.size} lexicon items & ${snapshot.palaceRooms.size} rooms"

            val updatedEntity = SyncStatusEntity(
                pendingChangesCount = 0,
                lastSyncedAt = syncedAt,
                lastSyncMessage = message,
                isSyncError = false,
                ownerUserId = sessionStore.getCachedProfile()?.id
            )
            syncStatusDao.upsertSyncStatus(updatedEntity)

            Result.success(
                SyncStatus(
                    pendingChangesCount = 0,
                    lastSyncedAt = syncedAt,
                    lastSyncMessage = message,
                    isSyncError = false,
                    ownerUserId = updatedEntity.ownerUserId
                )
            )
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            val mapped = mapSyncError(e)
            val current = syncStatusDao.getSyncStatusOnce() ?: SyncStatusEntity()
            syncStatusDao.upsertSyncStatus(
                current.copy(
                    lastSyncMessage = mapped.message,
                    isSyncError = true
                )
            )
            Result.failure(mapped)
        }
    }

    private fun mapSyncError(error: Throwable): AuthApiException {
        if (error is AuthApiException) return error
        return when (error) {
            is HttpException -> {
                val isAuth = error.code() == 401 || error.code() == 403
                if (isAuth) {
                    authRepository.clearSessionLocally()
                }
                AuthApiException(
                    message = if (isAuth) {
                        "Session expired during sync. Please sign in again."
                    } else {
                        "Cloud sync failed with HTTP ${error.code()}."
                    },
                    isUnauthorized = isAuth,
                    httpCode = error.code(),
                    cause = error
                )
            }

            is IOException -> AuthApiException(
                message = "Offline or backend unreachable. Changes remain safely stored locally in Room.",
                isNetworkError = true,
                cause = error
            )

            else -> AuthApiException(
                message = error.localizedMessage ?: "Unexpected synchronization error.",
                cause = error
            )
        }
    }
}

/**
 * Deterministic in-memory [SyncRepository] for JVM unit tests and Compose previews.
 */
class FakeSyncRepository(
    private val engramRepository: EngramRepository,
    private val authRepository: AuthRepository
) : SyncRepository {

    private val _syncStatus = MutableStateFlow(SyncStatus())
    private var cloudBackup: PalaceSnapshot? = null
    var simulateNetworkError: Boolean = false

    override val syncStatus: Flow<SyncStatus> = _syncStatus.asStateFlow()

    override suspend fun markLocalChangePending() {
        val next = _syncStatus.value.pendingChangesCount + 1
        _syncStatus.value = _syncStatus.value.copy(
            pendingChangesCount = next,
            lastSyncMessage = "$next offline change(s) pending sync",
            isSyncError = false
        )
    }

    override suspend fun syncLocalToCloud(): Result<SyncStatus> {
        if (!authRepository.isAuthenticated()) {
            return Result.failure(
                AuthApiException("Sign in to enable cloud sync.", isUnauthorized = true, httpCode = 401)
            )
        }
        if (simulateNetworkError) {
            val status = _syncStatus.value.copy(lastSyncMessage = "Network error during sync", isSyncError = true)
            _syncStatus.value = status
            return Result.failure(AuthApiException("Network error during sync", isNetworkError = true))
        }
        val snapshot = engramRepository.exportSnapshot()
        val now = System.currentTimeMillis()
        cloudBackup = snapshot.copy(syncedAt = now, hasSnapshot = true)
        val synced = SyncStatus(
            pendingChangesCount = 0,
            lastSyncedAt = now,
            lastSyncMessage = "Memory Palace synchronized to cloud",
            isSyncError = false,
            ownerUserId = authRepository.getCachedProfile()?.id
        )
        _syncStatus.value = synced
        return Result.success(synced)
    }

    override suspend fun restoreFromCloud(): Result<SyncStatus> {
        if (!authRepository.isAuthenticated()) {
            return Result.failure(
                AuthApiException("Sign in to restore from cloud.", isUnauthorized = true, httpCode = 401)
            )
        }
        val backup = cloudBackup
            ?: return Result.failure(AuthApiException("No cloud backup exists yet."))
        engramRepository.replaceAllFromSnapshot(backup)
        val restored = SyncStatus(
            pendingChangesCount = 0,
            lastSyncedAt = backup.syncedAt ?: System.currentTimeMillis(),
            lastSyncMessage = "Restored cloud backup",
            isSyncError = false,
            ownerUserId = authRepository.getCachedProfile()?.id
        )
        _syncStatus.value = restored
        return Result.success(restored)
    }
}
