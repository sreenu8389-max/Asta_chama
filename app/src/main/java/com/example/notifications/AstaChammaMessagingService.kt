package com.example.notifications

import android.util.Log
import com.example.R
import com.example.data.PlayerPreferencesRepository
import com.example.data.safeFirebaseAuth
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.messaging.FirebaseMessagingService
import com.google.firebase.messaging.RemoteMessage
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.tasks.await

class AstaChammaMessagingService : FirebaseMessagingService() {

    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    override fun onNewToken(token: String) {
        super.onNewToken(token)
        val uid = safeFirebaseAuth()?.currentUser?.uid ?: return
        val deviceId = AppNotificationHelper.buildDeviceId(applicationContext)
        serviceScope.launch {
            try {
                val dbId = applicationContext.getString(R.string.firestore_database_id)
                val db = FirebaseFirestore.getInstance(dbId)
                db.collection("users")
                    .document(uid)
                    .collection("devices")
                    .document(deviceId)
                    .set(
                        mapOf(
                            "token" to token,
                            "platform" to "ANDROID",
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    )
                    .await()
            } catch (e: Exception) {
                Log.w(TAG, "Unable to persist refreshed FCM token", e)
            }
        }
    }

    override fun onMessageReceived(remoteMessage: RemoteMessage) {
        super.onMessageReceived(remoteMessage)
        val data = remoteMessage.data
        val category = NotificationCategory.fromRaw(data["category"] ?: data["type"])
        val title = remoteMessage.notification?.title
            ?: data["title"]
            ?: getString(R.string.app_name)
        val body = remoteMessage.notification?.body
            ?: data["body"]
            ?: data["message"]
            ?: return
        val matchId = data["matchId"]
        val inviteCode = data["inviteCode"]
        val actionUrl = data["actionUrl"]
        val key = remoteMessage.messageId ?: "${category.name}_${title}_${body.hashCode()}"

        serviceScope.launch {
            val prefs = PlayerPreferencesRepository(applicationContext).preferencesFlow.first()
            if (!AppNotificationHelper.isCategoryEnabled(prefs, category)) {
                return@launch
            }
            AppNotificationHelper.postNotification(
                context = applicationContext,
                notificationKey = key,
                category = category,
                title = title,
                body = body,
                matchId = matchId,
                inviteCode = inviteCode,
                actionUrl = actionUrl
            )
        }
    }

    companion object {
        private const val TAG = "AstaChammaFCM"
    }
}
