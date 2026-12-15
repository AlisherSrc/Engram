package com.example.engram

import android.app.Application
import com.example.engram.data.local.EngramDatabase
import com.example.engram.data.local.SessionStore
import com.example.engram.data.local.SharedPrefsSessionStore
import com.example.engram.data.remote.RetrofitClient
import com.example.engram.data.repository.AuthRepository
import com.example.engram.data.repository.CachedNetworkQuotesRepository
import com.example.engram.data.repository.CloudSyncRepository
import com.example.engram.data.repository.EngramRepository
import com.example.engram.data.repository.QuotesRepository
import com.example.engram.data.repository.RemoteAuthRepository
import com.example.engram.data.repository.RoomEngramRepository
import com.example.engram.data.repository.SyncRepository
import com.example.engram.notifications.NotificationHelper
import com.example.engram.worker.BackgroundWorkScheduler
import com.example.engram.worker.WorkManagerScheduler

/**
 * Application container providing singletons for:
 * - Room Database (v2 with MIGRATION_1_2) & Local EngramRepository
 * - Offline-cached QuotesRepository (Retrofit + Room CachedQuoteDao)
 * - SessionStore, RemoteAuthRepository & CloudSyncRepository
 * - Notification Channels & WorkManager BackgroundWorkScheduler
 */
class EngramApplication : Application() {

    val database: EngramDatabase by lazy {
        EngramDatabase.getInstance(this)
    }

    val sessionStore: SessionStore by lazy {
        SharedPrefsSessionStore(this)
    }

    val repository: EngramRepository by lazy {
        RoomEngramRepository(database, this)
    }

    val quotesRepository: QuotesRepository by lazy {
        CachedNetworkQuotesRepository(
            apiService = RetrofitClient.quotesApiService,
            database = database
        )
    }

    val authRepository: AuthRepository by lazy {
        RemoteAuthRepository(sessionStore = sessionStore)
    }

    val syncRepository: SyncRepository by lazy {
        CloudSyncRepository(
            engramRepository = repository,
            authRepository = authRepository,
            sessionStore = sessionStore,
            syncStatusDao = database.syncStatusDao()
        )
    }

    val workScheduler: BackgroundWorkScheduler by lazy {
        WorkManagerScheduler(this)
    }

    override fun onCreate() {
        super.onCreate()
        NotificationHelper.createNotificationChannels(this)
        if (sessionStore.isDailyReminderEnabled()) {
            workScheduler.scheduleDailyRecallReminder(true)
        }
        if (sessionStore.isAutoSyncEnabled() && authRepository.isAuthenticated()) {
            workScheduler.schedulePeriodicCloudSync(true)
        }
    }
}
