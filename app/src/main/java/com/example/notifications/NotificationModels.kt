package com.example.notifications

import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp

enum class NotificationCategory(
    val channelId: String,
    val topicName: String?,
    val title: String,
    val description: String,
    val shortLabel: String
) {
    UPDATES(
        channelId = "asta_chamma_updates",
        topicName = "asta_chamma_updates",
        title = "App Updates",
        description = "New versions, bug fixes, and feature drops",
        shortLabel = "Update"
    ),
    FRIEND_REQUESTS(
        channelId = "asta_chamma_friend_requests",
        topicName = null,
        title = "Friend Requests",
        description = "When a player invites you to be friends",
        shortLabel = "Friend"
    ),
    CHALLENGES(
        channelId = "asta_chamma_challenges",
        topicName = null,
        title = "Challenges & Rematches",
        description = "Incoming match invitations and replay challenges",
        shortLabel = "Challenge"
    ),
    ANNOUNCEMENTS(
        channelId = "asta_chamma_announcements",
        topicName = "asta_chamma_announcements",
        title = "Announcements & Events",
        description = "Tournaments, seasonal packs, and community news",
        shortLabel = "News"
    );

    companion object {
        fun fromRaw(raw: String?): NotificationCategory {
            val clean = raw?.trim()?.uppercase() ?: return ANNOUNCEMENTS
            return entries.firstOrNull { it.name == clean }
                ?: when (clean) {
                    "UPDATE", "APP_UPDATE", "VERSION" -> UPDATES
                    "FRIEND", "FRIEND_REQUEST", "FRIENDS" -> FRIEND_REQUESTS
                    "CHALLENGE", "INVITE", "REMATCH", "REPLAY" -> CHALLENGES
                    "ANNOUNCEMENT", "NEWS", "EVENT", "PROMO" -> ANNOUNCEMENTS
                    else -> ANNOUNCEMENTS
                }
        }
    }
}

@Keep
@IgnoreExtraProperties
data class AppAnnouncement(
    @DocumentId val id: String = "",
    val title: String = "",
    val body: String = "",
    val category: String = NotificationCategory.ANNOUNCEMENTS.name,
    val actionUrl: String? = null,
    @ServerTimestamp val createdAt: Timestamp? = null
) {
    fun resolvedCategory(): NotificationCategory = NotificationCategory.fromRaw(category)
}

data class NotificationFeedItem(
    val id: String,
    val category: NotificationCategory,
    val title: String,
    val body: String,
    val timestampMs: Long,
    val isUnread: Boolean,
    val deepLinkMatchId: String? = null,
    val deepLinkInviteCode: String? = null,
    val actionUrl: String? = null
)
