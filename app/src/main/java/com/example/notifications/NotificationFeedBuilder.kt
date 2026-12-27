package com.example.notifications

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.Settings
import com.example.model.FriendInviteStatus
import com.example.model.FriendMatchInvite
import com.example.model.FriendRequestEntry
import com.example.model.FriendRequestStatus

/**
 * Combines admin announcements, pending incoming friend requests, and pending match/replay
 * invitations into a single newest-first inbox feed.
 */
fun buildNotificationFeed(
    announcements: List<AppAnnouncement>,
    incomingInvites: List<FriendMatchInvite>,
    incomingFriendRequests: List<FriendRequestEntry>,
    readIds: Set<String>
): List<NotificationFeedItem> {
    val items = ArrayList<NotificationFeedItem>(
        announcements.size + incomingInvites.size + incomingFriendRequests.size
    )

    incomingInvites.forEach { invite ->
        if (invite.id.isBlank() || invite.resolvedStatus() != FriendInviteStatus.PENDING) return@forEach
        val feedId = "challenge_${invite.id}"
        val modeLabel = invite.resolvedMode().title
        val levelLabel = invite.resolvedGameLevel().shortBadge
        val title = "${invite.senderName.ifBlank { "A friend" }} challenged you!"
        val body = "Tap to join $modeLabel ($levelLabel) • Code: ${invite.inviteCode}"
        items.add(
            NotificationFeedItem(
                id = feedId,
                category = NotificationCategory.CHALLENGES,
                title = title,
                body = body,
                timestampMs = invite.createdAt?.toDate()?.time ?: 0L,
                isUnread = feedId !in readIds,
                deepLinkMatchId = invite.matchId.takeIf { it.isNotBlank() },
                deepLinkInviteCode = invite.inviteCode.takeIf { it.isNotBlank() }
            )
        )
    }

    incomingFriendRequests.forEach { req ->
        if (req.id.isBlank() || req.resolvedStatus() != FriendRequestStatus.PENDING) return@forEach
        val feedId = "friend_${req.id}"
        val sender = req.senderName.ifBlank { "A player" }
        items.add(
            NotificationFeedItem(
                id = feedId,
                category = NotificationCategory.FRIEND_REQUESTS,
                title = "Friend request from $sender",
                body = "Open Online Play to accept or decline $sender's friend invitation.",
                timestampMs = req.createdAt?.toDate()?.time ?: 0L,
                isUnread = feedId !in readIds
            )
        )
    }

    announcements.forEach { announcement ->
        if (announcement.id.isBlank()) return@forEach
        if (announcement.title.isBlank() && announcement.body.isBlank()) return@forEach
        val feedId = "announcement_${announcement.id}"
        items.add(
            NotificationFeedItem(
                id = feedId,
                category = announcement.resolvedCategory(),
                title = announcement.title.ifBlank { "Asta Chamma Update" },
                body = announcement.body,
                timestampMs = announcement.createdAt?.toDate()?.time ?: 0L,
                isUnread = feedId !in readIds,
                actionUrl = announcement.actionUrl?.takeIf { it.startsWith("https://") }
            )
        )
    }

    return items.sortedByDescending { it.timestampMs }
}

/**
 * Opens Android's app notification settings screen for the current app.
 */
fun openAppNotificationSettings(context: Context) {
    val intent = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
        Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS).apply {
            putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName)
        }
    } else {
        Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS).apply {
            data = Uri.fromParts("package", context.packageName, null)
        }
    }.apply {
        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    }
    try {
        context.startActivity(intent)
    } catch (_: ActivityNotFoundException) {
        // Ignore gracefully if system settings cannot be opened
    }
}
