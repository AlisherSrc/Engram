package com.example.engram.worker

import android.content.Context
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import androidx.work.workDataOf
import com.example.engram.EngramApplication
import com.example.engram.notifications.NotificationHelper

/**
 * WorkManager background worker that inspects Room persistence directly to determine
 * how many Vital Constants and Wordsmith Lexicon nodes have mastery < 3 ("Need Review"),
 * and posts a meaningful active-recall notification.
 */
class RecallReminderWorker(
    appContext: Context,
    workerParams: WorkerParameters
) : CoroutineWorker(appContext, workerParams) {

    override suspend fun doWork(): Result {
        val app = applicationContext as? EngramApplication ?: return Result.failure()
        val isManualTrigger = inputData.getBoolean(KEY_MANUAL_TRIGGER, false)

        return try {
            app.repository.ensureSeeded()
            val reviewNeededCount = app.repository.getReviewNeededCount()

            if (reviewNeededCount > 0 || isManualTrigger) {
                NotificationHelper.showRecallReminderNotification(
                    context = applicationContext,
                    reviewNeededCount = reviewNeededCount
                )
            }

            Result.success(
                workDataOf(
                    KEY_REVIEW_NEEDED_COUNT to reviewNeededCount
                )
            )
        } catch (e: Exception) {
            if (runAttemptCount < 2) {
                Result.retry()
            } else {
                Result.failure(workDataOf("error" to (e.message ?: "Reminder check failed")))
            }
        }
    }

    companion object {
        const val KEY_MANUAL_TRIGGER = "manual_trigger"
        const val KEY_REVIEW_NEEDED_COUNT = "review_needed_count"
    }
}
