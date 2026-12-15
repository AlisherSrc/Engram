package com.example.engram.worker

import android.content.Context
import androidx.work.BackoffPolicy
import androidx.work.Constraints
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.ExistingWorkPolicy
import androidx.work.NetworkType
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkInfo
import androidx.work.WorkManager
import androidx.work.workDataOf
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import java.util.concurrent.TimeUnit

/**
 * Abstraction over WorkManager scheduling so ViewModels remain clean and unit-testable.
 */
interface BackgroundWorkScheduler {
    fun schedulePeriodicCloudSync(enabled: Boolean)
    fun enqueueImmediateCloudSync()
    fun scheduleDailyRecallReminder(enabled: Boolean)
    fun enqueueImmediateRecallCheck()
    fun observeCloudSyncWorkState(): Flow<String>
    fun observeRecallReminderWorkState(): Flow<String>
}

class WorkManagerScheduler(context: Context) : BackgroundWorkScheduler {

    private val workManager = WorkManager.getInstance(context.applicationContext)

    override fun schedulePeriodicCloudSync(enabled: Boolean) {
        if (!enabled) {
            workManager.cancelUniqueWork(UNIQUE_PERIODIC_CLOUD_SYNC)
            return
        }

        val constraints = Constraints.Builder()
            .setRequiredNetworkType(NetworkType.CONNECTED)
            .setRequiresBatteryNotLow(true)
            .build()

        val request = PeriodicWorkRequestBuilder<CloudSyncWorker>(6, TimeUnit.HOURS)
            .setConstraints(constraints)
            .setBackoffCriteria(BackoffPolicy.EXPONENTIAL, 15, TimeUnit.MINUTES)
            .build()

        workManager.enqueueUniquePeriodicWork(
            UNIQUE_PERIODIC_CLOUD_SYNC,
            ExistingPeriodicWorkPolicy.UPDATE,
            request
        )
    }

    override fun enqueueImmediateCloudSync() {
        val constraints = Constraints.Builder()
            .setRequiredNetworkType(NetworkType.CONNECTED)
            .build()

        val request = OneTimeWorkRequestBuilder<CloudSyncWorker>()
            .setConstraints(constraints)
            .setBackoffCriteria(BackoffPolicy.EXPONENTIAL, 30, TimeUnit.SECONDS)
            .build()

        workManager.enqueueUniqueWork(
            UNIQUE_ONETIME_CLOUD_SYNC,
            ExistingWorkPolicy.REPLACE,
            request
        )
    }

    override fun scheduleDailyRecallReminder(enabled: Boolean) {
        if (!enabled) {
            workManager.cancelUniqueWork(UNIQUE_PERIODIC_RECALL_REMINDER)
            return
        }

        val request = PeriodicWorkRequestBuilder<RecallReminderWorker>(24, TimeUnit.HOURS)
            .setInitialDelay(12, TimeUnit.HOURS)
            .build()

        workManager.enqueueUniquePeriodicWork(
            UNIQUE_PERIODIC_RECALL_REMINDER,
            ExistingPeriodicWorkPolicy.UPDATE,
            request
        )
    }

    override fun enqueueImmediateRecallCheck() {
        val request = OneTimeWorkRequestBuilder<RecallReminderWorker>()
            .setInputData(workDataOf(RecallReminderWorker.KEY_MANUAL_TRIGGER to true))
            .build()

        workManager.enqueueUniqueWork(
            UNIQUE_ONETIME_RECALL_CHECK,
            ExistingWorkPolicy.REPLACE,
            request
        )
    }

    override fun observeCloudSyncWorkState(): Flow<String> =
        workManager.getWorkInfosForUniqueWorkFlow(UNIQUE_ONETIME_CLOUD_SYNC)
            .map { infos -> formatWorkInfoState(infos.firstOrNull()) }

    override fun observeRecallReminderWorkState(): Flow<String> =
        workManager.getWorkInfosForUniqueWorkFlow(UNIQUE_ONETIME_RECALL_CHECK)
            .map { infos -> formatWorkInfoState(infos.firstOrNull()) }

    private fun formatWorkInfoState(info: WorkInfo?): String = when (info?.state) {
        WorkInfo.State.ENQUEUED -> "Scheduled (waiting for constraints)"
        WorkInfo.State.RUNNING -> "Running in background…"
        WorkInfo.State.SUCCEEDED -> "Last run succeeded"
        WorkInfo.State.FAILED -> "Last run failed"
        WorkInfo.State.BLOCKED -> "Blocked"
        WorkInfo.State.CANCELLED -> "Cancelled"
        null -> "Idle"
    }

    companion object {
        private const val UNIQUE_PERIODIC_CLOUD_SYNC = "engram_periodic_cloud_sync"
        private const val UNIQUE_ONETIME_CLOUD_SYNC = "engram_onetime_cloud_sync"
        private const val UNIQUE_PERIODIC_RECALL_REMINDER = "engram_periodic_recall_reminder"
        private const val UNIQUE_ONETIME_RECALL_CHECK = "engram_onetime_recall_check"
    }
}

/**
 * Deterministic no-op [BackgroundWorkScheduler] for JVM unit tests and Compose previews.
 */
class NoOpWorkScheduler : BackgroundWorkScheduler {
    var periodicSyncEnabled: Boolean? = null
    var dailyReminderEnabled: Boolean? = null
    var immediateSyncCount: Int = 0
    var immediateRecallCheckCount: Int = 0

    override fun schedulePeriodicCloudSync(enabled: Boolean) {
        periodicSyncEnabled = enabled
    }

    override fun enqueueImmediateCloudSync() {
        immediateSyncCount++
    }

    override fun scheduleDailyRecallReminder(enabled: Boolean) {
        dailyReminderEnabled = enabled
    }

    override fun enqueueImmediateRecallCheck() {
        immediateRecallCheckCount++
    }

    override fun observeCloudSyncWorkState(): Flow<String> = flowOf("Idle")
    override fun observeRecallReminderWorkState(): Flow<String> = flowOf("Idle")
}
