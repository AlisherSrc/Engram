package com.example.engram.worker

import android.content.Context
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import androidx.work.workDataOf
import com.example.engram.EngramApplication
import com.example.engram.model.AuthApiException
import com.example.engram.notifications.NotificationHelper

/**
 * WorkManager background worker responsible for:
 * 1. Refreshing the Room-cached Discover Quotes feed from the DummyJSON REST API.
 * 2. Synchronizing local Room Memory Palace changes to the authenticated REST backend.
 *
 * Configured with `NetworkType.CONNECTED` constraint and handles transient network failures
 * via `Result.retry()` (exponential backoff) while stopping immediately on 401 auth errors.
 */
class CloudSyncWorker(
    appContext: Context,
    workerParams: WorkerParameters
) : CoroutineWorker(appContext, workerParams) {

    override suspend fun doWork(): Result {
        val app = applicationContext as? EngramApplication ?: return Result.failure()

        // 1. Refresh offline quotes cache from external REST API (best effort)
        val quotesResult = app.quotesRepository.fetchQuotesPage(limit = 20, skip = 0)
        val quotesRefreshed = quotesResult.isSuccess

        // 2. If authenticated, synchronize local Room snapshot to the user's cloud backend
        if (!app.authRepository.isAuthenticated()) {
            return if (quotesRefreshed) {
                NotificationHelper.showSyncNotification(
                    context = applicationContext,
                    title = "Offline Quotes Cache Updated",
                    body = "Fresh literary quotes cached locally in Room for offline reading."
                )
                Result.success(workDataOf(KEY_RESULT_MESSAGE to "Quotes cache refreshed"))
            } else if (runAttemptCount < MAX_RETRY_ATTEMPTS) {
                Result.retry()
            } else {
                Result.failure(workDataOf(KEY_RESULT_MESSAGE to "Unable to refresh offline quotes cache"))
            }
        }

        val syncResult = app.syncRepository.syncLocalToCloud()
        return syncResult.fold(
            onSuccess = { status ->
                val summary = if (quotesRefreshed) {
                    "Memory Palace synced & Discover quotes refreshed offline."
                } else {
                    status.lastSyncMessage
                }
                NotificationHelper.showSyncNotification(
                    context = applicationContext,
                    title = "Memory Palace Synced",
                    body = summary
                )
                Result.success(workDataOf(KEY_RESULT_MESSAGE to summary))
            },
            onFailure = { error ->
                val authError = error as? AuthApiException
                when {
                    authError?.isUnauthorized == true -> {
                        NotificationHelper.showSyncNotification(
                            context = applicationContext,
                            title = "Cloud Sync Paused — Sign In Required",
                            body = "Your session expired. Open Presque Vu to sign in and resume cloud backup."
                        )
                        Result.failure(workDataOf(KEY_RESULT_MESSAGE to authError.message))
                    }

                    runAttemptCount < MAX_RETRY_ATTEMPTS -> {
                        Result.retry()
                    }

                    else -> {
                        NotificationHelper.showSyncNotification(
                            context = applicationContext,
                            title = "Cloud Sync Deferred",
                            body = "Could not reach backend server. Local changes remain safely stored in Room."
                        )
                        Result.failure(
                            workDataOf(KEY_RESULT_MESSAGE to (error.message ?: "Background sync failed"))
                        )
                    }
                }
            }
        )
    }

    companion object {
        const val KEY_RESULT_MESSAGE = "result_message"
        private const val MAX_RETRY_ATTEMPTS = 3
    }
}
