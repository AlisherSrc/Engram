package com.example.engram.notifications

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.example.engram.MainActivity
import com.example.engram.R

/**
 * Centralizes Android Notification Channels, runtime permission checks (Android 13+),
 * and meaningful notifications triggered by real app events and WorkManager jobs.
 */
object NotificationHelper {

    const val CHANNEL_RECALL_REMINDERS = "engram_recall_reminders"
    const val CHANNEL_CLOUD_SYNC = "engram_cloud_sync"

    private const val NOTIFICATION_ID_RECALL_REMINDER = 1001
    private const val NOTIFICATION_ID_MASTERY_EVENT = 1002
    private const val NOTIFICATION_ID_CLOUD_SYNC = 1003

    /**
     * Creates all notification channels idempotently on Android 8.0+ (API 26+).
     */
    fun createNotificationChannels(context: Context) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return

        val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager

        val recallChannel = NotificationChannel(
            CHANNEL_RECALL_REMINDERS,
            "Recall & Mastery Reminders",
            NotificationManager.IMPORTANCE_DEFAULT
        ).apply {
            description = "Reminders for memory nodes needing active recall and Mastery Trial achievements."
        }

        val syncChannel = NotificationChannel(
            CHANNEL_CLOUD_SYNC,
            "Cloud Sync & Offline Cache",
            NotificationManager.IMPORTANCE_LOW
        ).apply {
            description = "Status updates for background Memory Palace cloud synchronization and quote caching."
        }

        manager.createNotificationChannel(recallChannel)
        manager.createNotificationChannel(syncChannel)
    }

    /**
     * Returns true if the app is allowed to post notifications on the current Android version.
     */
    fun hasNotificationPermission(context: Context): Boolean {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.POST_NOTIFICATIONS
            ) == PackageManager.PERMISSION_GRANTED
        } else {
            true
        }
    }

    /**
     * Posts a background recall reminder computed from real Room database mastery levels.
     */
    fun showRecallReminderNotification(context: Context, reviewNeededCount: Int): Boolean {
        if (!hasNotificationPermission(context)) return false

        val title = if (reviewNeededCount > 0) {
            "$reviewNeededCount memory nodes need active recall"
        } else {
            "Your Memory Palace is sharp today!"
        }
        val body = if (reviewNeededCount > 0) {
            "Open Presque Vu for a quick 15-second timed drill before these engrams fade."
        } else {
            "All Vital Constants and Wordsmith phrases are above review threshold. Keep the streak going."
        }

        val notification = NotificationCompat.Builder(context, CHANNEL_RECALL_REMINDERS)
            .setSmallIcon(R.drawable.ic_launcher_foreground)
            .setContentTitle(title)
            .setContentText(body)
            .setStyle(NotificationCompat.BigTextStyle().bigText(body))
            .setPriority(NotificationCompat.PRIORITY_DEFAULT)
            .setContentIntent(createLaunchIntent(context))
            .setAutoCancel(true)
            .build()

        return safeNotify(context, NOTIFICATION_ID_RECALL_REMINDER, notification)
    }

    /**
     * Posts a real-event notification when the user seals a Memory Palace room
     * or completes a high-accuracy timed recall drill.
     */
    fun showMasteryAchievementNotification(
        context: Context,
        roomName: String?,
        accuracyPercent: Int
    ): Boolean {
        if (!hasNotificationPermission(context)) return false

        val title = if (roomName != null) {
            "Palace Room Sealed: $roomName"
        } else {
            "Timed Recall Milestone ($accuracyPercent%)"
        }
        val body = if (roomName != null) {
            "Mastery Trial passed with $accuracyPercent% accuracy. Your spatial loci are locked in."
        } else {
            "Strong active recall session completed with $accuracyPercent% accuracy."
        }

        val notification = NotificationCompat.Builder(context, CHANNEL_RECALL_REMINDERS)
            .setSmallIcon(R.drawable.ic_launcher_foreground)
            .setContentTitle(title)
            .setContentText(body)
            .setPriority(NotificationCompat.PRIORITY_DEFAULT)
            .setContentIntent(createLaunchIntent(context))
            .setAutoCancel(true)
            .build()

        return safeNotify(context, NOTIFICATION_ID_MASTERY_EVENT, notification)
    }

    /**
     * Posts a background WorkManager synchronization status notification.
     */
    fun showSyncNotification(
        context: Context,
        title: String,
        body: String
    ): Boolean {
        if (!hasNotificationPermission(context)) return false

        val notification = NotificationCompat.Builder(context, CHANNEL_CLOUD_SYNC)
            .setSmallIcon(R.drawable.ic_launcher_foreground)
            .setContentTitle(title)
            .setContentText(body)
            .setStyle(NotificationCompat.BigTextStyle().bigText(body))
            .setPriority(NotificationCompat.PRIORITY_LOW)
            .setContentIntent(createLaunchIntent(context))
            .setAutoCancel(true)
            .build()

        return safeNotify(context, NOTIFICATION_ID_CLOUD_SYNC, notification)
    }

    private fun createLaunchIntent(context: Context): PendingIntent {
        val intent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        return PendingIntent.getActivity(
            context,
            0,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
    }

    @Suppress("MissingPermission")
    private fun safeNotify(
        context: Context,
        notificationId: Int,
        notification: android.app.Notification
    ): Boolean {
        return try {
            NotificationManagerCompat.from(context).notify(notificationId, notification)
            true
        } catch (_: SecurityException) {
            false
        }
    }
}
