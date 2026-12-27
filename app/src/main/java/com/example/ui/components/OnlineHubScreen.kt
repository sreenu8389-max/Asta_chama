package com.example.ui.components

import android.content.Intent
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Logout
import androidx.compose.material.icons.rounded.Casino
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Group
import androidx.compose.material.icons.rounded.Link
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Public
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.model.DiceMode
import com.example.model.FriendWithPresence
import com.example.model.GameLevel
import com.example.model.MatchMode
import com.example.model.OnlineMatchRoom
import com.example.model.OnlineMatchStatus
import com.example.model.OnlineStatus
import com.example.ui.theme.CenterGoalGreen
import com.example.ui.theme.StatusInGameAmber
import com.example.ui.theme.StatusOfflineGray
import com.example.ui.theme.StatusOnlineGreen
import com.example.viewmodel.OnlineActionUiState
import com.example.viewmodel.OnlineStreamState

@Composable
fun OnlineSignInGateCard(
    isLoading: Boolean,
    authError: String?,
    hasPendingInviteLink: Boolean,
    onSignInClick: () -> Unit,
    onPlayLocalClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        FairPlayBanner()

        Surface(
            shape = RoundedCornerShape(22.dp),
            color = MaterialTheme.colorScheme.surface,
            tonalElevation = 4.dp,
            shadowElevation = 4.dp,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.35f)),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(20.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Icon(
                    imageVector = Icons.Rounded.Public,
                    contentDescription = "Online multiplayer",
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(48.dp)
                )
                Text(
                    text = if (hasPendingInviteLink) "Sign In to Join Match Link" else "Play Asta Chamma Online",
                    style = MaterialTheme.typography.headlineSmall,
                    fontWeight = FontWeight.Bold,
                    textAlign = TextAlign.Center
                )
                Text(
                    text = "Sign in with Google to play 2, 3, 4 or 2×2 online matches, track online statistics & royal rankings, and challenge friends.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center
                )

                if (authError != null) {
                    Surface(
                        color = MaterialTheme.colorScheme.errorContainer,
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = authError,
                            color = MaterialTheme.colorScheme.onErrorContainer,
                            style = MaterialTheme.typography.labelMedium,
                            modifier = Modifier.padding(10.dp)
                        )
                    }
                }

                Button(
                    onClick = onSignInClick,
                    enabled = !isLoading,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(50.dp)
                        .testTag("google_sign_in_button")
                ) {
                    if (isLoading) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(22.dp),
                            color = MaterialTheme.colorScheme.onPrimary,
                            strokeWidth = 2.dp
                        )
                    } else {
                        Text("Sign in with Google", fontWeight = FontWeight.Bold)
                    }
                }

                OutlinedButton(
                    onClick = onPlayLocalClick,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .testTag("switch_to_local_button")
                ) {
                    Text("Play Offline (Local Pass & Play)")
                }
            }
        }
    }
}

@Composable
fun OnlineHubContent(
    currentUserId: String,
    actionState: OnlineActionUiState,
    defaultDiceMode: DiceMode,
    defaultGameLevel: GameLevel = GameLevel.EASY,
    friendsState: OnlineStreamState<List<FriendWithPresence>>,
    matchesState: OnlineStreamState<List<OnlineMatchRoom>>,
    onPlayRandomMatch: (MatchMode, GameLevel, DiceMode, Boolean) -> Unit,
    onCreateInviteLinkRoom: (MatchMode, GameLevel, DiceMode, Boolean) -> Unit,
    onConsumeSharePrompt: () -> Unit,
    onRequestFriendReplay: (FriendWithPresence, MatchMode, GameLevel, DiceMode) -> Unit,
    onJoinByCode: (String, DiceMode) -> Unit,
    onOpenRoom: (String) -> Unit,
    onStartWaitingEarly: (String) -> Unit,
    onCancelWaitingRoom: (String) -> Unit,
    onRemoveFriend: (uid: String) -> Unit,
    onSignOut: () -> Unit,
    isPremiumSubscribed: Boolean = false,
    onOpenHardLevelComingSoon: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    var selectedLevel by remember { mutableStateOf(defaultGameLevel) }
    var selectedMode by remember { mutableStateOf(MatchMode.TWO_PLAYERS) }
    var showFriendsSection by remember { mutableStateOf(false) }
    var inviteCodeInput by remember { mutableStateOf("") }

    val matches = (matchesState as? OnlineStreamState.Success)?.data ?: emptyList()
    val friends = (friendsState as? OnlineStreamState.Success)?.data ?: emptyList()

    val activeWaitingRoom = remember(matches, actionState.activeRoomId) {
        matches.firstOrNull { it.id == actionState.activeRoomId }
            ?: matches.firstOrNull { it.status == OnlineMatchStatus.WAITING || it.status == OnlineMatchStatus.ACTIVE }
    }

    // Auto-launch share sheet when user taps Invite Link
    LaunchedEffect(actionState.sharePromptRoom?.id) {
        val room = actionState.sharePromptRoom ?: return@LaunchedEffect
        val shareText = room.buildShareMessage()
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = "text/plain"
            putExtra(Intent.EXTRA_SUBJECT, "Join my Asta Chamma Match")
            putExtra(Intent.EXTRA_TEXT, shareText)
        }
        context.startActivity(Intent.createChooser(intent, "Share Asta Chamma Invite Link"))
        onConsumeSharePrompt()
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        FairPlayBanner()

        // Feedback / Error messages
        actionState.errorMessage?.let { msg ->
            Surface(
                color = MaterialTheme.colorScheme.errorContainer,
                shape = RoundedCornerShape(10.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(
                    text = msg,
                    color = MaterialTheme.colorScheme.onErrorContainer,
                    style = MaterialTheme.typography.labelMedium,
                    modifier = Modifier.padding(10.dp)
                )
            }
        }
        actionState.feedbackMessage?.let { msg ->
            Surface(
                color = CenterGoalGreen.copy(alpha = 0.14f),
                shape = RoundedCornerShape(10.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(
                    text = msg,
                    color = CenterGoalGreen,
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.SemiBold,
                    modifier = Modifier.padding(10.dp)
                )
            }
        }

        // Active / Waiting Room Card (only shown when user has an open room)
        if (activeWaitingRoom != null) {
            val isHost = activeWaitingRoom.hostUid == currentUserId
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = MaterialTheme.colorScheme.surface,
                tonalElevation = 4.dp,
                border = BorderStroke(1.5.dp, MaterialTheme.colorScheme.primary),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        text = if (activeWaitingRoom.status == OnlineMatchStatus.ACTIVE) {
                            "Active Online Match • ${activeWaitingRoom.gameLevel.shortBadge} • ${activeWaitingRoom.matchMode.title}"
                        } else {
                            "Waiting Room (${activeWaitingRoom.memberUids.size}/${activeWaitingRoom.maxPlayers}) • ${activeWaitingRoom.gameLevel.shortBadge} • Code ${activeWaitingRoom.inviteCode}"
                        },
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.primary
                    )

                    Text(
                        text = "Players: ${activeWaitingRoom.seatNames.values.joinToString(" • ")}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Button(
                            onClick = { onOpenRoom(activeWaitingRoom.id) },
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = 44.dp)
                                .testTag("open_active_room_button")
                        ) {
                            Icon(Icons.Rounded.PlayArrow, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(4.dp))
                            Text(if (activeWaitingRoom.status == OnlineMatchStatus.ACTIVE) "Play Board" else "Open Board")
                        }
                        OutlinedButton(
                            onClick = {
                                val shareText = activeWaitingRoom.buildShareMessage()
                                val intent = Intent(Intent.ACTION_SEND).apply {
                                    type = "text/plain"
                                    putExtra(Intent.EXTRA_SUBJECT, "Join my Asta Chamma Match")
                                    putExtra(Intent.EXTRA_TEXT, shareText)
                                }
                                context.startActivity(Intent.createChooser(intent, "Share Asta Chamma Invite Link"))
                            },
                            modifier = Modifier.heightIn(min = 44.dp)
                        ) {
                            Icon(Icons.Rounded.Share, contentDescription = "Share invite link", modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("Share")
                        }
                    }

                    if (activeWaitingRoom.status == OnlineMatchStatus.WAITING && isHost) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            if (activeWaitingRoom.memberUids.size >= 2) {
                                OutlinedButton(
                                    onClick = { onStartWaitingEarly(activeWaitingRoom.id) },
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Text("Start Now (${activeWaitingRoom.memberUids.size}P)")
                                }
                            }
                            TextButton(
                                onClick = { onCancelWaitingRoom(activeWaitingRoom.id) }
                            ) {
                                Text("Close Room", color = MaterialTheme.colorScheme.error)
                            }
                        }
                    }
                }
            }
        }

        // Streamlined 3-Line Online Lobby Card (NO inline player name chip!)
        Surface(
            shape = RoundedCornerShape(20.dp),
            color = MaterialTheme.colorScheme.surface,
            tonalElevation = 3.dp,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.35f)),
            modifier = Modifier
                .fillMaxWidth()
                .testTag("online_lobby_card")
        ) {
            Column(
                modifier = Modifier.padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                // Level selector (Easy vs Medium)
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(
                        text = "Game Level",
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        listOf(GameLevel.EASY, GameLevel.MEDIUM).forEach { level ->
                            val selected = selectedLevel == level
                            val activeColor = if (level == GameLevel.MEDIUM) Color(0xFFB45309) else CenterGoalGreen
                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = if (selected) activeColor else MaterialTheme.colorScheme.surfaceVariant,
                                border = BorderStroke(
                                    1.25.dp,
                                    if (selected) activeColor else MaterialTheme.colorScheme.outline.copy(alpha = 0.35f)
                                ),
                                modifier = Modifier
                                    .weight(1f)
                                    .heightIn(min = 48.dp)
                                    .clip(RoundedCornerShape(12.dp))
                                    .clickable { selectedLevel = level }
                                    .testTag("online_level_${level.name.lowercase()}")
                            ) {
                                Box(
                                    contentAlignment = Alignment.Center,
                                    modifier = Modifier.padding(horizontal = 8.dp)
                                ) {
                                    Text(
                                        text = if (level == GameLevel.MEDIUM) "Medium" else "Easy",
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.ExtraBold,
                                        color = if (selected) Color.White else MaterialTheme.colorScheme.onSurface,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                        }
                        val hardSelected = selectedLevel == GameLevel.HARD
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = if (hardSelected) Color(0xFFB8860B) else Color(0xFF451A03).copy(alpha = 0.14f),
                            border = BorderStroke(1.25.dp, if (hardSelected) Color(0xFFFFD54F) else Color(0xFFD97706)),
                            modifier = Modifier
                                .weight(1.1f)
                                .heightIn(min = 48.dp)
                                .clip(RoundedCornerShape(12.dp))
                                .clickable {
                                    if (isPremiumSubscribed) selectedLevel = GameLevel.HARD
                                    else onOpenHardLevelComingSoon()
                                }
                                .testTag("online_level_hard")
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.Center,
                                modifier = Modifier.padding(horizontal = 6.dp)
                            ) {
                                if (!isPremiumSubscribed) {
                                    Icon(
                                        imageVector = Icons.Rounded.Lock,
                                        contentDescription = "Hard level Pedda Asta Chamma requires Premium",
                                        tint = Color(0xFFB45309),
                                        modifier = Modifier.size(14.dp)
                                    )
                                    Spacer(Modifier.width(4.dp))
                                }
                                Text(
                                    text = "Hard • PRO",
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.ExtraBold,
                                    color = if (hardSelected) Color.White else Color(0xFFB45309),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }
                }

                // LINE 1: Number of players: 2, 3, 4, 2X2
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(
                        text = "No. of Players",
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    val playerOptions = listOf(
                        MatchMode.TWO_PLAYERS to "2",
                        MatchMode.THREE_PLAYERS to "3",
                        MatchMode.FOUR_PLAYERS to "4",
                        MatchMode.TWO_TEAMS to "2×2"
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        playerOptions.forEach { (mode, label) ->
                            val selected = selectedMode == mode
                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceVariant,
                                border = BorderStroke(
                                    1.25.dp,
                                    if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline.copy(alpha = 0.35f)
                                ),
                                modifier = Modifier
                                    .weight(1f)
                                    .heightIn(min = 48.dp)
                                    .clip(RoundedCornerShape(12.dp))
                                    .clickable { selectedMode = mode }
                                    .testTag("lobby_players_${mode.name.lowercase()}")
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Text(
                                        text = label,
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.ExtraBold,
                                        color = if (selected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface
                                    )
                                }
                            }
                        }
                    }
                }

                // LINE 2: Random, Friends, Invite link
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Button(
                        onClick = { onPlayRandomMatch(selectedMode, selectedLevel, defaultDiceMode, true) },
                        enabled = !actionState.isBusy,
                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 10.dp),
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 48.dp)
                            .testTag("random_match_button")
                    ) {
                        Icon(Icons.Rounded.Casino, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Random", fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }

                    if (showFriendsSection) {
                        Button(
                            onClick = { showFriendsSection = false },
                            enabled = !actionState.isBusy,
                            contentPadding = PaddingValues(horizontal = 8.dp, vertical = 10.dp),
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = 48.dp)
                                .testTag("lobby_friends_button")
                        ) {
                            Icon(Icons.Rounded.Group, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("Friends", fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                    } else {
                        OutlinedButton(
                            onClick = { showFriendsSection = true },
                            enabled = !actionState.isBusy,
                            contentPadding = PaddingValues(horizontal = 8.dp, vertical = 10.dp),
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = 48.dp)
                                .testTag("lobby_friends_button")
                        ) {
                            Icon(Icons.Rounded.Group, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("Friends", fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                    }

                    OutlinedButton(
                        onClick = { onCreateInviteLinkRoom(selectedMode, selectedLevel, defaultDiceMode, true) },
                        enabled = !actionState.isBusy,
                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 10.dp),
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 48.dp)
                            .testTag("create_invite_room_button")
                    ) {
                        Icon(Icons.Rounded.Link, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Invite Link", fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                }

                HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.25f))

                // LINE 3: Enter Invitation code
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    OutlinedTextField(
                        value = inviteCodeInput,
                        onValueChange = { inviteCodeInput = it.uppercase().take(12) },
                        label = { Text("Enter Invitation Code") },
                        singleLine = true,
                        modifier = Modifier
                            .weight(1f)
                            .testTag("invite_code_input")
                    )
                    Button(
                        onClick = { onJoinByCode(inviteCodeInput, defaultDiceMode) },
                        enabled = !actionState.isBusy && inviteCodeInput.trim().length >= 4,
                        modifier = Modifier
                            .height(52.dp)
                            .testTag("join_invite_code_button")
                    ) {
                        Text("Join", fontWeight = FontWeight.Bold)
                    }
                }
            }
        }

        // Saved Friends Panel (shown when Friends is tapped, or if user has saved friends)
        if (showFriendsSection || friends.isNotEmpty()) {
            Surface(
                shape = RoundedCornerShape(18.dp),
                color = MaterialTheme.colorScheme.surface,
                tonalElevation = 2.dp,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.3f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "Friends (${friends.size})",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = "Add friends while playing online",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    when (friendsState) {
                        is OnlineStreamState.Loading -> {
                            CircularProgressIndicator(modifier = Modifier.size(22.dp))
                        }
                        is OnlineStreamState.Error -> {
                            Text(
                                text = friendsState.message,
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.error
                            )
                        }
                        is OnlineStreamState.Success -> {
                            if (friends.isEmpty()) {
                                Text(
                                    text = "No friends saved yet. Tap Add Friend during an active online match to send a 10s friend request!",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            } else {
                                friends.forEach { friend ->
                                    val statusColor = when (friend.liveStatus) {
                                        OnlineStatus.ONLINE -> StatusOnlineGreen
                                        OnlineStatus.IN_GAME -> StatusInGameAmber
                                        OnlineStatus.OFFLINE -> StatusOfflineGray
                                    }
                                    val statusLabel = when (friend.liveStatus) {
                                        OnlineStatus.ONLINE -> "Online"
                                        OnlineStatus.IN_GAME -> "In Game"
                                        OnlineStatus.OFFLINE -> "Offline"
                                    }
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                                            modifier = Modifier.weight(1f)
                                        ) {
                                            Box(
                                                modifier = Modifier
                                                    .size(10.dp)
                                                    .background(statusColor, CircleShape)
                                            )
                                            Column {
                                                Text(
                                                    text = friend.liveDisplayName,
                                                    style = MaterialTheme.typography.bodyMedium,
                                                    fontWeight = FontWeight.SemiBold,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis
                                                )
                                                Text(
                                                    text = statusLabel,
                                                    fontSize = 11.sp,
                                                    color = statusColor,
                                                    fontWeight = FontWeight.Medium
                                                )
                                            }
                                        }
                                        Row(verticalAlignment = Alignment.CenterVertically) {
                                            Button(
                                                onClick = { onRequestFriendReplay(friend, selectedMode, selectedLevel, defaultDiceMode) },
                                                enabled = !actionState.isBusy,
                                                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                                                modifier = Modifier
                                                    .heightIn(min = 38.dp)
                                                    .testTag("friend_replay_${friend.entry.friendUid}")
                                            ) {
                                                Icon(Icons.Rounded.Refresh, contentDescription = null, modifier = Modifier.size(15.dp))
                                                Spacer(Modifier.width(4.dp))
                                                Text("Replay", fontSize = 12.sp, fontWeight = FontWeight.Bold)
                                            }
                                            IconButton(onClick = { onRemoveFriend(friend.entry.friendUid) }) {
                                                Icon(
                                                    imageVector = Icons.Rounded.DeleteOutline,
                                                    contentDescription = "Remove friend",
                                                    tint = MaterialTheme.colorScheme.onSurfaceVariant
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        // Quiet Sign Out footer
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.End
        ) {
            TextButton(
                onClick = onSignOut,
                modifier = Modifier.testTag("sign_out_button")
            ) {
                Icon(Icons.AutoMirrored.Rounded.Logout, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(4.dp))
                Text("Sign Out")
            }
        }
        Spacer(modifier = Modifier.height(8.dp))
    }
}
