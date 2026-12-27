package com.example.notifications

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.util.Log
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.example.MainActivity
import com.example.R
import com.example.data.RememberedPreferences
import com.example.model.OnlineMatchRoom
import com.google.firebase.messaging.FirebaseMessaging

object AppNotificationHelper {
    private const val TAG = "AppNotificationHelper"

    const val EXTRA_NOTIFICATION_CATEGORY = "extra_notification_category"
    const val EXTRA_OPEN_NOTIFICATIONS = "extra_open_notifications"

    fun ensureChannels(context: Context) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return
        val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager
            ?: return

        val channels = listOf(
            NotificationChannel(
                NotificationCategory.UPDATES.channelId,
                NotificationCategory.UPDATES.title,
                NotificationManager.IMPORTANCE_DEFAULT
            ).apply {
                description = NotificationCategory.UPDATES.description
            },
            NotificationChannel(
                NotificationCategory.FRIEND_REQUESTS.channelId,
                NotificationCategory.FRIEND_REQUESTS.title,
                NotificationManager.IMPORTANCE_HIGH
            ).apply {
                description = NotificationCategory.FRIEND_REQUESTS.description
                enableVibration(true)
            },
            NotificationChannel(
                NotificationCategory.CHALLENGES.channelId,
                NotificationCategory.CHALLENGES.title,
                NotificationManager.IMPORTANCE_HIGH
            ).apply {
                description = NotificationCategory.CHALLENGES.description
                enableVibration(true)
            },
            NotificationChannel(
                NotificationCategory.ANNOUNCEMENTS.channelId,
                NotificationCategory.ANNOUNCEMENTS.title,
                NotificationManager.IMPORTANCE_DEFAULT
            ).apply {
                description = NotificationCategory.ANNOUNCEMENTS.description
            }
        )
        manager.createNotificationChannels(channels)
    }

    fun hasNotificationPermission(context: Context): Boolean {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.POST_NOTIFICATIONS
            ) == PackageManager.PERMISSION_GRANTED
        } else {
            NotificationManagerCompat.from(context).areNotificationsEnabled()
        }
    }

    fun isCategoryEnabled(prefs: RememberedPreferences, category: NotificationCategory): Boolean {
        if (!prefs.notificationsEnabled) return false
        return when (category) {
            NotificationCategory.UPDATES -> prefs.notifyUpdates
            NotificationCategory.FRIEND_REQUESTS -> prefs.notifyFriendRequests
            NotificationCategory.CHALLENGES -> prefs.notifyChallenges
            NotificationCategory.ANNOUNCEMENTS -> prefs.notifyAnnouncements
        }
    }

    fun postNotification(
        context: Context,
        notificationKey: String,
        category: NotificationCategory,
        title: String,
        body: String,
        matchId: String? = null,
        inviteCode: String? = null,
        actionUrl: String? = null
    ) {
        if (!hasNotificationPermission(context)) return
        ensureChannels(context)

        val tapIntent = when {
            !matchId.isNullOrBlank() || !inviteCode.isNullOrBlank() -> {
                val url = OnlineMatchRoom.buildClickableInviteUrl(matchId, inviteCode)
                Intent(Intent.ACTION_VIEW, Uri.parse(url), context, MainActivity::class.java)
            }
            !actionUrl.isNullOrBlank() && actionUrl.startsWith("https://") -> {
                Intent(Intent.ACTION_VIEW, Uri.parse(actionUrl))
            }
            else -> {
                Intent(context, MainActivity::class.java).apply {
                    putExtra(EXTRA_OPEN_NOTIFICATIONS, true)
                    putExtra(EXTRA_NOTIFICATION_CATEGORY, category.name)
                }
            }
        }.apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP
        }

        val requestCode = notificationKey.hashCode()
        val pendingIntent = PendingIntent.getActivity(
            context,
            requestCode,
            tapIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val priority = when (category) {
            NotificationCategory.CHALLENGES, NotificationCategory.FRIEND_REQUESTS -> NotificationCompat.PRIORITY_HIGH
            else -> NotificationCompat.PRIORITY_DEFAULT
        }

        val notification = NotificationCompat.Builder(context, category.channelId)
            .setSmallIcon(R.drawable.ic_stat_notification)
            .setColor(ContextCompat.getColor(context, R.color.notification_accent))
            .setContentTitle(title.ifBlank { context.getString(R.string.app_name) })
            .setContentText(body)
            .setStyle(NotificationCompat.BigTextStyle().bigText(body))
            .setPriority(priority)
            .setCategory(
                if (category == NotificationCategory.CHALLENGES) {
                    NotificationCompat.CATEGORY_EVENT
                } else {
                    NotificationCompat.CATEGORY_SOCIAL
                }
            )
            .setAutoCancel(true)
            .setContentIntent(pendingIntent)
            .build()

        try {
            NotificationManagerCompat.from(context).notify(requestCode, notification)
        } catch (e: SecurityException) {
            Log.w(TAG, "POST_NOTIFICATIONS denied while posting notification", e)
        }
    }

    fun syncTopicSubscriptions(prefs: RememberedPreferences) {
        try {
            val messaging = FirebaseMessaging.getInstance()
            val topicPrefs = listOf(
                NotificationCategory.UPDATES.topicName to (prefs.notificationsEnabled && prefs.notifyUpdates),
                NotificationCategory.ANNOUNCEMENTS.topicName to (prefs.notificationsEnabled && prefs.notifyAnnouncements)
            )
            topicPrefs.forEach { (topic, enabled) ->
                if (topic == null) return@forEach
                if (enabled) {
                    messaging.subscribeToTopic(topic)
                } else {
                    messaging.unsubscribeFromTopic(topic)
                }
            }
        } catch (e: Exception) {
            Log.w(TAG, "Skipping FCM topic sync (Firebase Messaging unavailable)", e)
        }
    }

    fun buildDeviceId(context: Context): String {
        val raw = "${android.os.Build.MANUFACTURER}_${android.os.Build.MODEL}_${context.packageName}"
        return raw.replace(Regex("[^a-zA-Z0-9_-]"), "_").take(64).ifBlank { "android_device" }
    }
}
