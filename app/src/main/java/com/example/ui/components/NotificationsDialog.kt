package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Campaign
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.DoneAll
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material.icons.filled.NotificationsOff
import androidx.compose.material.icons.filled.PersonAdd
import androidx.compose.material.icons.filled.SportsEsports
import androidx.compose.material.icons.filled.SystemUpdate
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.R
import com.example.data.RememberedPreferences
import com.example.notifications.NotificationCategory
import com.example.notifications.NotificationFeedItem
import com.example.ui.theme.BrightGold
import com.example.ui.theme.BurnishedGold
import com.example.ui.theme.CarvedTeak
import com.example.ui.theme.CenterGoalGreen
import java.text.DateFormat
import java.util.Date

private enum class NotificationsDialogTab {
    INBOX,
    SETTINGS
}

@Composable
fun NotificationsDialog(
    feedItems: List<NotificationFeedItem>,
    preferences: RememberedPreferences,
    hasOsPermission: Boolean,
    permissionDeniedPreviously: Boolean,
    onRequestPermission: () -> Unit,
    onOpenAppSettings: () -> Unit,
    onMarkAllRead: () -> Unit,
    onClickItem: (NotificationFeedItem) -> Unit,
    onToggleMaster: (Boolean) -> Unit,
    onToggleCategory: (NotificationCategory, Boolean) -> Unit,
    onDismiss: () -> Unit
) {
    var activeTab by remember { mutableStateOf(NotificationsDialogTab.INBOX) }
    val unreadCount = remember(feedItems) { feedItems.count { it.isUnread } }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            modifier = Modifier
                .fillMaxWidth(0.94f)
                .padding(vertical = 12.dp)
                .testTag("notifications_dialog"),
            shape = RoundedCornerShape(24.dp),
            color = MaterialTheme.colorScheme.surface,
            tonalElevation = 8.dp,
            border = BorderStroke(1.5.dp, BurnishedGold.copy(alpha = 0.65f))
        ) {
            Column(modifier = Modifier.fillMaxWidth()) {
                // Header
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(
                            Brush.linearGradient(
                                colors = listOf(
                                    Color(0xFF13221C),
                                    Color(0xFF213A2F),
                                    Color(0xFF332612)
                                )
                            )
                        )
                        .padding(horizontal = 18.dp, vertical = 14.dp)
                ) {
                    IconButton(
                        onClick = onDismiss,
                        modifier = Modifier
                            .align(Alignment.TopEnd)
                            .testTag("notifications_close_button")
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Close,
                            contentDescription = stringResource(R.string.cd_close_dialog),
                            tint = Color(0xFFFFE5A3)
                        )
                    }

                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(end = 40.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(
                                imageVector = if (hasOsPermission && preferences.notificationsEnabled) {
                                    Icons.Filled.NotificationsActive
                                } else {
                                    Icons.Filled.NotificationsOff
                                },
                                contentDescription = null,
                                tint = BrightGold,
                                modifier = Modifier.size(20.dp)
                            )
                            Text(
                                text = stringResource(R.string.notifications_dialog_title),
                                color = Color.White,
                                fontWeight = FontWeight.ExtraBold,
                                fontSize = 18.sp
                            )
                            if (unreadCount > 0) {
                                Surface(
                                    shape = RoundedCornerShape(999.dp),
                                    color = BrightGold
                                ) {
                                    Text(
                                        text = "$unreadCount",
                                        color = CarvedTeak,
                                        fontWeight = FontWeight.ExtraBold,
                                        fontSize = 11.sp,
                                        modifier = Modifier.padding(horizontal = 7.dp, vertical = 1.dp)
                                    )
                                }
                            }
                        }
                        Text(
                            text = stringResource(R.string.notifications_dialog_subtitle),
                            color = Color(0xFFD6E2DA),
                            fontSize = 11.5.sp
                        )
                    }
                }

                TabRow(
                    selectedTabIndex = activeTab.ordinal,
                    containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f)
                ) {
                    Tab(
                        selected = activeTab == NotificationsDialogTab.INBOX,
                        onClick = { activeTab = NotificationsDialogTab.INBOX },
                        text = {
                            Text(
                                text = if (unreadCount > 0) {
                                    "${stringResource(R.string.notifications_tab_inbox)} ($unreadCount)"
                                } else {
                                    stringResource(R.string.notifications_tab_inbox)
                                },
                                fontWeight = FontWeight.Bold,
                                fontSize = 12.5.sp
                            )
                        },
                        modifier = Modifier.testTag("notifications_tab_inbox")
                    )
                    Tab(
                        selected = activeTab == NotificationsDialogTab.SETTINGS,
                        onClick = { activeTab = NotificationsDialogTab.SETTINGS },
                        text = {
                            Text(
                                text = stringResource(R.string.notifications_tab_settings),
                                fontWeight = FontWeight.Bold,
                                fontSize = 12.5.sp
                            )
                        },
                        modifier = Modifier.testTag("notifications_tab_settings")
                    )
                }

                // OS Permission Banner if not granted
                if (!hasOsPermission) {
                    Surface(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 14.dp, vertical = 10.dp),
                        shape = RoundedCornerShape(14.dp),
                        color = BurnishedGold.copy(alpha = 0.14f),
                        border = BorderStroke(1.dp, BurnishedGold.copy(alpha = 0.55f))
                    ) {
                        Column(
                            modifier = Modifier.padding(12.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Text(
                                text = stringResource(R.string.notifications_enable_title),
                                fontWeight = FontWeight.ExtraBold,
                                fontSize = 13.sp,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = stringResource(R.string.notifications_enable_body),
                                fontSize = 11.5.sp,
                                lineHeight = 16.sp,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                Button(
                                    onClick = if (permissionDeniedPreviously) onOpenAppSettings else onRequestPermission,
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = BurnishedGold,
                                        contentColor = CarvedTeak
                                    ),
                                    shape = RoundedCornerShape(10.dp),
                                    modifier = Modifier
                                        .height(48.dp)
                                        .testTag("notifications_enable_button")
                                ) {
                                    Text(
                                        text = if (permissionDeniedPreviously) {
                                            stringResource(R.string.notifications_open_settings_cta)
                                        } else {
                                            stringResource(R.string.notifications_enable_cta)
                                        },
                                        fontWeight = FontWeight.ExtraBold,
                                        fontSize = 12.5.sp
                                    )
                                }
                            }
                        }
                    }
                }

                if (activeTab == NotificationsDialogTab.INBOX) {
                    if (feedItems.isNotEmpty() && unreadCount > 0) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 14.dp, vertical = 4.dp),
                            horizontalArrangement = Arrangement.End
                        ) {
                            TextButton(
                                onClick = onMarkAllRead,
                                modifier = Modifier.testTag("notifications_mark_all_read_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.DoneAll,
                                    contentDescription = null,
                                    modifier = Modifier.size(16.dp)
                                )
                                Spacer(Modifier.width(4.dp))
                                Text(
                                    text = stringResource(R.string.notifications_mark_all_read),
                                    fontWeight = FontWeight.SemiBold,
                                    fontSize = 12.sp
                                )
                            }
                        }
                    }

                    if (feedItems.isEmpty()) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 24.dp, vertical = 32.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(56.dp)
                                    .clip(CircleShape)
                                    .background(MaterialTheme.colorScheme.surfaceVariant),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.Notifications,
                                    contentDescription = null,
                                    tint = BurnishedGold,
                                    modifier = Modifier.size(28.dp)
                                )
                            }
                            Text(
                                text = stringResource(R.string.notifications_empty_title),
                                fontWeight = FontWeight.Bold,
                                fontSize = 14.5.sp,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = stringResource(R.string.notifications_empty_body),
                                fontSize = 12.sp,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                lineHeight = 17.sp
                            )
                        }
                    } else {
                        LazyColumn(
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(max = 360.dp)
                                .padding(horizontal = 14.dp, vertical = 6.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            items(feedItems, key = { it.id }) { item ->
                                NotificationItemCard(
                                    item = item,
                                    onClick = { onClickItem(item) }
                                )
                            }
                        }
                    }
                } else {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(max = 390.dp)
                            .verticalScroll(rememberScrollState())
                            .padding(horizontal = 16.dp, vertical = 12.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        NotificationToggleRow(
                            icon = Icons.Filled.NotificationsActive,
                            title = stringResource(R.string.notifications_master_label),
                            description = stringResource(R.string.notifications_master_desc),
                            checked = preferences.notificationsEnabled,
                            enabled = true,
                            onCheckedChange = onToggleMaster,
                            tag = "toggle_notifications_master"
                        )
                        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f))
                        NotificationToggleRow(
                            icon = Icons.Filled.SystemUpdate,
                            title = NotificationCategory.UPDATES.title,
                            description = NotificationCategory.UPDATES.description,
                            checked = preferences.notifyUpdates,
                            enabled = preferences.notificationsEnabled,
                            onCheckedChange = { onToggleCategory(NotificationCategory.UPDATES, it) },
                            tag = "toggle_notifications_updates"
                        )
                        NotificationToggleRow(
                            icon = Icons.Filled.PersonAdd,
                            title = NotificationCategory.FRIEND_REQUESTS.title,
                            description = NotificationCategory.FRIEND_REQUESTS.description,
                            checked = preferences.notifyFriendRequests,
                            enabled = preferences.notificationsEnabled,
                            onCheckedChange = { onToggleCategory(NotificationCategory.FRIEND_REQUESTS, it) },
                            tag = "toggle_notifications_friends"
                        )
                        NotificationToggleRow(
                            icon = Icons.Filled.SportsEsports,
                            title = NotificationCategory.CHALLENGES.title,
                            description = NotificationCategory.CHALLENGES.description,
                            checked = preferences.notifyChallenges,
                            enabled = preferences.notificationsEnabled,
                            onCheckedChange = { onToggleCategory(NotificationCategory.CHALLENGES, it) },
                            tag = "toggle_notifications_challenges"
                        )
                        NotificationToggleRow(
                            icon = Icons.Filled.Campaign,
                            title = NotificationCategory.ANNOUNCEMENTS.title,
                            description = NotificationCategory.ANNOUNCEMENTS.description,
                            checked = preferences.notifyAnnouncements,
                            enabled = preferences.notificationsEnabled,
                            onCheckedChange = { onToggleCategory(NotificationCategory.ANNOUNCEMENTS, it) },
                            tag = "toggle_notifications_announcements"
                        )
                    }
                }

                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 12.dp)
                ) {
                    OutlinedButton(
                        onClick = onDismiss,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .testTag("notifications_done_button"),
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        Text(
                            text = stringResource(R.string.hard_level_got_it),
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun NotificationItemCard(
    item: NotificationFeedItem,
    onClick: () -> Unit
) {
    val icon = categoryIcon(item.category)
    val accent = categoryColor(item.category)
    val formattedDate = remember(item.timestampMs) {
        if (item.timestampMs > 0L) {
            DateFormat.getDateTimeInstance(DateFormat.SHORT, DateFormat.SHORT).format(Date(item.timestampMs))
        } else {
            ""
        }
    }

    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .clickable(onClick = onClick)
            .testTag("notification_item_${item.id}"),
        shape = RoundedCornerShape(14.dp),
        color = if (item.isUnread) {
            accent.copy(alpha = 0.11f)
        } else {
            MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.4f)
        },
        border = BorderStroke(
            width = if (item.isUnread) 1.2.dp else 1.dp,
            color = if (item.isUnread) accent.copy(alpha = 0.55f) else MaterialTheme.colorScheme.outlineVariant
        )
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(12.dp),
            verticalAlignment = Alignment.Top,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(36.dp)
                    .clip(CircleShape)
                    .background(accent.copy(alpha = 0.18f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = accent,
                    modifier = Modifier.size(19.dp)
                )
            }
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(3.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Surface(
                        shape = RoundedCornerShape(6.dp),
                        color = accent.copy(alpha = 0.18f)
                    ) {
                        Text(
                            text = item.category.shortLabel,
                            color = accent,
                            fontWeight = FontWeight.ExtraBold,
                            fontSize = 10.sp,
                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                        )
                    }
                    if (formattedDate.isNotEmpty()) {
                        Text(
                            text = formattedDate,
                            fontSize = 10.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
                Text(
                    text = item.title,
                    fontWeight = if (item.isUnread) FontWeight.ExtraBold else FontWeight.Bold,
                    fontSize = 13.sp,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = item.body,
                    fontSize = 11.5.sp,
                    lineHeight = 16.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            if (item.isUnread) {
                Box(
                    modifier = Modifier
                        .padding(top = 4.dp)
                        .size(8.dp)
                        .clip(CircleShape)
                        .background(accent)
                )
            }
        }
    }
}

@Composable
private fun NotificationToggleRow(
    icon: ImageVector,
    title: String,
    description: String,
    checked: Boolean,
    enabled: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    tag: String
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 2.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Box(
            modifier = Modifier
                .size(34.dp)
                .clip(CircleShape)
                .background(MaterialTheme.colorScheme.primary.copy(alpha = if (enabled) 0.14f else 0.06f)),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = if (enabled) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.5f),
                modifier = Modifier.size(18.dp)
            )
        }
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                fontWeight = FontWeight.Bold,
                fontSize = 13.sp,
                color = MaterialTheme.colorScheme.onSurface.copy(alpha = if (enabled) 1f else 0.55f)
            )
            Text(
                text = description,
                fontSize = 11.sp,
                lineHeight = 15.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = if (enabled) 1f else 0.55f)
            )
        }
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            enabled = enabled,
            modifier = Modifier.testTag(tag)
        )
    }
}

private fun categoryIcon(category: NotificationCategory): ImageVector = when (category) {
    NotificationCategory.UPDATES -> Icons.Filled.SystemUpdate
    NotificationCategory.FRIEND_REQUESTS -> Icons.Filled.PersonAdd
    NotificationCategory.CHALLENGES -> Icons.Filled.SportsEsports
    NotificationCategory.ANNOUNCEMENTS -> Icons.Filled.Campaign
}

private fun categoryColor(category: NotificationCategory): Color = when (category) {
    NotificationCategory.UPDATES -> Color(0xFF2D7DD2)
    NotificationCategory.FRIEND_REQUESTS -> CenterGoalGreen
    NotificationCategory.CHALLENGES -> Color(0xFFD96B27)
    NotificationCategory.ANNOUNCEMENTS -> BurnishedGold
}
