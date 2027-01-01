package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.EmojiEvents
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Person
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
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.model.PlayerProfile
import com.example.model.RankedPlayerRow
import com.example.model.RankingPeriod
import com.example.viewmodel.OnlineStreamState
import com.example.viewmodel.RankingsSnapshot
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

@Composable
fun PostLoginNamePopup(
    displayNameInput: String,
    isNameLocked: Boolean,
    isNameConfirmed: Boolean,
    isBusy: Boolean,
    errorMessage: String?,
    onNameChange: (String) -> Unit,
    onSaveName: () -> Unit,
    onUnlockEdit: () -> Unit,
    onContinue: () -> Unit
) {
    val canDismiss = isNameConfirmed || !errorMessage.isNullOrBlank()
    Dialog(
        onDismissRequest = {
            if (canDismiss) onContinue()
        },
        properties = DialogProperties(
            dismissOnBackPress = canDismiss,
            dismissOnClickOutside = false
        )
    ) {
        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .testTag("post_login_name_popup"),
            shape = RoundedCornerShape(24.dp),
            color = MaterialTheme.colorScheme.surface,
            tonalElevation = 8.dp,
            border = BorderStroke(1.5.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.35f))
        ) {
            Column(
                modifier = Modifier.padding(20.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Surface(
                    shape = CircleShape,
                    color = MaterialTheme.colorScheme.primaryContainer,
                    modifier = Modifier.size(54.dp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = if (isNameLocked) Icons.Rounded.Lock else Icons.Rounded.Person,
                            contentDescription = "Player profile name",
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(28.dp)
                        )
                    }
                }

                Text(
                    text = if (isNameLocked) "Profile Name Saved" else "Set Your Online Profile Name",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface,
                    textAlign = TextAlign.Center
                )
                Text(
                    text = if (isNameLocked) {
                        "Your name is locked for online matches and rankings. Tap Edit anytime or manage it under Menu → Profile."
                    } else {
                        "Enter the name other players will see on the online board and leaderboards."
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center
                )

                OutlinedTextField(
                    value = displayNameInput,
                    onValueChange = onNameChange,
                    enabled = !isNameLocked && !isBusy,
                    readOnly = isNameLocked,
                    singleLine = true,
                    label = { Text("Player Profile Name") },
                    trailingIcon = {
                        if (isNameLocked) {
                            IconButton(
                                onClick = onUnlockEdit,
                                modifier = Modifier.testTag("popup_edit_name_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Edit,
                                    contentDescription = "Edit player name",
                                    tint = MaterialTheme.colorScheme.primary
                                )
                            }
                        }
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("popup_player_name_input")
                )

                if (!errorMessage.isNullOrBlank()) {
                    Text(
                        text = errorMessage,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.error,
                        modifier = Modifier.fillMaxWidth()
                    )
                }

                if (!isNameLocked) {
                    Button(
                        onClick = onSaveName,
                        enabled = !isBusy && displayNameInput.trim().isNotEmpty(),
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 48.dp)
                            .testTag("popup_save_name_button")
                    ) {
                        if (isBusy) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(18.dp),
                                strokeWidth = 2.dp,
                                color = MaterialTheme.colorScheme.onPrimary
                            )
                        } else {
                            Icon(Icons.Rounded.Check, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Save & Lock Name", fontWeight = FontWeight.Bold)
                        }
                    }
                    if (!errorMessage.isNullOrBlank()) {
                        OutlinedButton(
                            onClick = onContinue,
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 48.dp)
                                .testTag("popup_continue_offline_button")
                        ) {
                            Text("Continue Offline for Now", fontWeight = FontWeight.SemiBold)
                        }
                    }
                } else {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        OutlinedButton(
                            onClick = onUnlockEdit,
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = 48.dp)
                                .testTag("popup_edit_name_outline_button")
                        ) {
                            Icon(Icons.Rounded.Edit, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("Edit")
                        }
                        Button(
                            onClick = onContinue,
                            modifier = Modifier
                                .weight(1.3f)
                                .heightIn(min = 48.dp)
                                .testTag("popup_continue_lobby_button")
                        ) {
                            Text("Continue", fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun ProfileAndRankingsDialog(
    isSignedIn: Boolean,
    currentUserId: String?,
    profileState: OnlineStreamState<PlayerProfile?>?,
    rankingsState: OnlineStreamState<RankingsSnapshot>?,
    displayNameInput: String,
    isNameLocked: Boolean,
    isBusy: Boolean,
    errorMessage: String?,
    onNameChange: (String) -> Unit,
    onSaveName: () -> Unit,
    onUnlockEdit: () -> Unit,
    onRequestSignIn: () -> Unit,
    onDismiss: () -> Unit
) {
    var selectedPeriod by remember { mutableStateOf(RankingPeriod.LIFETIME) }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            modifier = Modifier
                .fillMaxWidth(0.95f)
                .heightIn(max = 680.dp)
                .testTag("profile_rankings_dialog"),
            shape = RoundedCornerShape(24.dp),
            color = MaterialTheme.colorScheme.surface,
            tonalElevation = 6.dp,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.45f))
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                // Header
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.EmojiEvents,
                            contentDescription = "Profile and Rankings",
                            tint = MaterialTheme.colorScheme.primary
                        )
                        Column {
                            Text(
                                text = "Online Profile & Rankings",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = "Online play statistics & royal recognitions",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                    IconButton(
                        onClick = onDismiss,
                        modifier = Modifier.testTag("close_profile_dialog_button")
                    ) {
                        Icon(Icons.Rounded.Close, contentDescription = "Close profile")
                    }
                }

                if (!isSignedIn) {
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.65f),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(18.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Text(
                                text = "Sign in to view your Online Profile, Stats & Rankings",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold,
                                textAlign = TextAlign.Center
                            )
                            Text(
                                text = "Statistics and royal honors (Throne, Crown, Scepter, Crest & Medal) are tracked exclusively for online matches.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                textAlign = TextAlign.Center
                            )
                            Button(
                                onClick = onRequestSignIn,
                                modifier = Modifier
                                    .heightIn(min = 48.dp)
                                    .testTag("profile_signin_button")
                            ) {
                                Text("Sign In with Google", fontWeight = FontWeight.Bold)
                            }
                        }
                    }
                    return@Column
                }

                val profile = (profileState as? OnlineStreamState.Success)?.data
                val rankings = (rankingsState as? OnlineStreamState.Success)?.data
                val myHonors = currentUserId?.let { rankings?.honorsByUid?.get(it) }.orEmpty()

                Column(
                    modifier = Modifier
                        .weight(1f, fill = false)
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    // 1. Locked / Editable Online Player Name
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.35f)),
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
                                    text = "Player Profile Name",
                                    style = MaterialTheme.typography.labelLarge,
                                    fontWeight = FontWeight.Bold
                                )
                                if (isNameLocked) {
                                    Surface(
                                        shape = RoundedCornerShape(999.dp),
                                        color = MaterialTheme.colorScheme.primaryContainer
                                    ) {
                                        Row(
                                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                                        ) {
                                            Icon(
                                                imageVector = Icons.Rounded.Lock,
                                                contentDescription = "Locked",
                                                tint = MaterialTheme.colorScheme.primary,
                                                modifier = Modifier.size(12.dp)
                                            )
                                            Text(
                                                text = "Locked",
                                                style = MaterialTheme.typography.labelSmall,
                                                fontWeight = FontWeight.SemiBold,
                                                color = MaterialTheme.colorScheme.onPrimaryContainer
                                            )
                                        }
                                    }
                                }
                            }

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                OutlinedTextField(
                                    value = displayNameInput,
                                    onValueChange = onNameChange,
                                    enabled = !isNameLocked && !isBusy,
                                    readOnly = isNameLocked,
                                    singleLine = true,
                                    modifier = Modifier
                                        .weight(1f)
                                        .testTag("profile_name_field")
                                )
                                if (isNameLocked) {
                                    OutlinedButton(
                                        onClick = onUnlockEdit,
                                        modifier = Modifier
                                            .heightIn(min = 48.dp)
                                            .testTag("profile_edit_name_button")
                                    ) {
                                        Icon(Icons.Rounded.Edit, contentDescription = "Edit name", modifier = Modifier.size(16.dp))
                                        Spacer(modifier = Modifier.width(4.dp))
                                        Text("Edit")
                                    }
                                } else {
                                    Button(
                                        onClick = onSaveName,
                                        enabled = !isBusy && displayNameInput.trim().isNotEmpty(),
                                        modifier = Modifier
                                            .heightIn(min = 48.dp)
                                            .testTag("profile_save_name_button")
                                    ) {
                                        Text("Save")
                                    }
                                }
                            }
                            if (!errorMessage.isNullOrBlank()) {
                                Text(
                                    text = errorMessage,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.error
                                )
                            }

                            if (myHonors.isNotEmpty()) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .horizontalScroll(rememberScrollState()),
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    myHonors.forEach { period ->
                                        HonorChip(period = period)
                                    }
                                }
                            }
                        }
                    }

                    // 2. Online-Only Statistics Grid
                    val played = profile?.gamesPlayed ?: 0
                    val won = profile?.gamesWon ?: 0
                    val winRate = if (played > 0) (won * 100) / played else 0
                    val eights = profile?.totalEights ?: 0
                    val fours = profile?.totalFours ?: 0
                    val captures = profile?.totalCaptures ?: 0

                    Text(
                        text = "Online Match Statistics",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold
                    )
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            StatTile("Games Played", "$played", Modifier.weight(1f))
                            StatTile("Games Won", "$won", Modifier.weight(1f), highlight = true)
                            StatTile("Win Rate", "$winRate%", Modifier.weight(1f))
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            StatTile("8s Rolled", "$eights", Modifier.weight(1f))
                            StatTile("4s Rolled", "$fours", Modifier.weight(1f))
                            StatTile("Coins Captured", "$captures", Modifier.weight(1f))
                        }
                    }

                    HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.25f))

                    // 3. Rankings & Royal Recognitions (Lifetime / Year / Month / Week / Day)
                    val myPeriodRankRow = (rankingsState as? OnlineStreamState.Success)
                        ?.data?.currentUserRowByPeriod?.get(selectedPeriod)
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "Live Top 10 Rankings",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold
                        )
                        if (myPeriodRankRow != null) {
                            Surface(
                                shape = RoundedCornerShape(999.dp),
                                color = MaterialTheme.colorScheme.primaryContainer,
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.45f))
                            ) {
                                Text(
                                    text = if (myPeriodRankRow.rank > 0) {
                                        "Your Rank: #${myPeriodRankRow.rank}"
                                    } else {
                                        "Your Rank: #10+"
                                    },
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.ExtraBold,
                                    color = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                                )
                            }
                        }
                    }

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        RankingPeriod.entries.forEach { period ->
                            val selected = period == selectedPeriod
                            Surface(
                                shape = RoundedCornerShape(999.dp),
                                color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceVariant,
                                border = BorderStroke(
                                    1.dp,
                                    if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline.copy(alpha = 0.35f)
                                ),
                                modifier = Modifier
                                    .heightIn(min = 38.dp)
                                    .clip(RoundedCornerShape(999.dp))
                                    .clickable { selectedPeriod = period }
                                    .testTag("ranking_tab_${period.name.lowercase()}")
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    RecognitionEmblemCanvas(
                                        period = period,
                                        size = 16.dp
                                    )
                                    Text(
                                        text = period.shortLabel,
                                        style = MaterialTheme.typography.labelMedium,
                                        fontWeight = FontWeight.Bold,
                                        color = if (selected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface
                                    )
                                }
                            }
                        }
                    }

                    // Active Recognition Spotlight Card
                    RecognitionBanner(period = selectedPeriod)

                    // Leaderboard Rows
                    when (rankingsState) {
                        is OnlineStreamState.Loading, null -> {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(16.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                CircularProgressIndicator(modifier = Modifier.size(24.dp))
                            }
                        }
                        is OnlineStreamState.Error -> {
                            Text(
                                text = rankingsState.message,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.error
                            )
                        }
                        is OnlineStreamState.Success -> {
                            val rows = rankingsState.data.rowsByPeriod[selectedPeriod].orEmpty().take(10)
                            val myRow = rankingsState.data.currentUserRowByPeriod[selectedPeriod]
                            val currentUserInTopTen = rows.any { it.profile.userId == currentUserId }
                            if (rows.isEmpty()) {
                                Text(
                                    text = "Complete an online match to claim the ${selectedPeriod.honorName}!",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.padding(vertical = 8.dp)
                                )
                            } else {
                                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                    rows.forEach { row ->
                                        RankingRowCard(
                                            row = row,
                                            period = selectedPeriod,
                                            isCurrentUser = row.profile.userId == currentUserId
                                        )
                                    }
                                    if (!currentUserInTopTen && myRow != null) {
                                        Spacer(modifier = Modifier.height(4.dp))
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                                        ) {
                                            HorizontalDivider(
                                                modifier = Modifier.weight(1f),
                                                color = MaterialTheme.colorScheme.outline.copy(alpha = 0.25f)
                                            )
                                            Text(
                                                text = "Your Rank",
                                                style = MaterialTheme.typography.labelSmall,
                                                fontWeight = FontWeight.Bold,
                                                color = MaterialTheme.colorScheme.primary
                                            )
                                            HorizontalDivider(
                                                modifier = Modifier.weight(1f),
                                                color = MaterialTheme.colorScheme.outline.copy(alpha = 0.25f)
                                            )
                                        }
                                        RankingRowCard(
                                            row = myRow,
                                            period = selectedPeriod,
                                            isCurrentUser = true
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

@Composable
private fun StatTile(
    label: String,
    value: String,
    modifier: Modifier = Modifier,
    highlight: Boolean = false
) {
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(14.dp),
        color = if (highlight) {
            MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.72f)
        } else {
            MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f)
        },
        border = BorderStroke(
            1.dp,
            if (highlight) MaterialTheme.colorScheme.primary.copy(alpha = 0.4f) else MaterialTheme.colorScheme.outline.copy(alpha = 0.25f)
        )
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 10.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            Text(
                text = value,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.ExtraBold,
                color = if (highlight) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                textAlign = TextAlign.Center
            )
        }
    }
}

@Composable
private fun RecognitionBanner(period: RankingPeriod) {
    val accent = honorAccentColor(period)
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = accent.copy(alpha = 0.13f),
        border = BorderStroke(1.dp, accent.copy(alpha = 0.45f)),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 9.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            RecognitionEmblemCanvas(period = period, size = 30.dp)
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "${period.honorName} • ${period.title}",
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Text(
                    text = "Awarded to the #1 player with the most online wins (${period.honorSubtitle})",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

@Composable
private fun RankingRowCard(
    row: RankedPlayerRow,
    period: RankingPeriod,
    isCurrentUser: Boolean
) {
    val isLeader = row.rank == 1 && row.periodWins > 0
    val accent = honorAccentColor(period)
    Surface(
        shape = RoundedCornerShape(12.dp),
        color = when {
            isLeader -> accent.copy(alpha = 0.14f)
            isCurrentUser -> MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.42f)
            else -> MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.35f)
        },
        border = BorderStroke(
            if (isLeader || isCurrentUser) 1.25.dp else 0.75.dp,
            when {
                isLeader -> accent.copy(alpha = 0.65f)
                isCurrentUser -> MaterialTheme.colorScheme.primary.copy(alpha = 0.5f)
                else -> MaterialTheme.colorScheme.outline.copy(alpha = 0.25f)
            }
        ),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 10.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(30.dp)
                    .clip(CircleShape)
                    .background(if (isLeader) accent else MaterialTheme.colorScheme.surface),
                contentAlignment = Alignment.Center
            ) {
                if (isLeader) {
                    RecognitionEmblemCanvas(period = period, size = 20.dp)
                } else {
                    Text(
                        text = if (row.rank > 0) "#${row.rank}" else "10+",
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }
            }

            Column(modifier = Modifier.weight(1f)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(5.dp)
                ) {
                    Text(
                        text = if (isCurrentUser) "${row.profile.displayName} (You)" else row.profile.displayName,
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false)
                    )
                    if (isLeader) {
                        Surface(
                            shape = RoundedCornerShape(999.dp),
                            color = accent
                        ) {
                            Text(
                                text = period.honorName,
                                fontSize = 9.sp,
                                fontWeight = FontWeight.Bold,
                                color = Color.White,
                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 1.dp)
                            )
                        }
                    }
                }
                Text(
                    text = "${row.profile.gamesPlayed} played • ${row.profile.totalEights}×8 • ${row.profile.totalFours}×4 • ${row.profile.totalCaptures} captures",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }

            Column(horizontalAlignment = Alignment.End) {
                Text(
                    text = "${row.periodWins}",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.ExtraBold,
                    color = if (isLeader) accent else MaterialTheme.colorScheme.primary
                )
                Text(
                    text = if (row.periodWins == 1) "win" else "wins",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

@Composable
fun HonorChip(period: RankingPeriod, modifier: Modifier = Modifier) {
    val accent = honorAccentColor(period)
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(999.dp),
        color = accent.copy(alpha = 0.16f),
        border = BorderStroke(1.dp, accent.copy(alpha = 0.55f))
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(5.dp)
        ) {
            RecognitionEmblemCanvas(period = period, size = 14.dp)
            Text(
                text = period.honorName,
                style = MaterialTheme.typography.labelSmall,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSurface
            )
        }
    }
}

fun honorAccentColor(period: RankingPeriod): Color = when (period) {
    RankingPeriod.LIFETIME -> Color(0xFFB8860B) // Antique Royal Gold (Throne)
    RankingPeriod.YEAR -> Color(0xFF0E7A58)     // Imperial Emerald (Crown)
    RankingPeriod.MONTH -> Color(0xFF2B52A8)    // Sovereign Sapphire (Scepter)
    RankingPeriod.WEEK -> Color(0xFFB3323B)     // Crimson Shield (Crest)
    RankingPeriod.DAY -> Color(0xFFD97706)      // Radiant Amber (Medal)
}

/**
 * Distinct non-cap royal board-game recognition emblems:
 * - LIFETIME: Royal Throne
 * - YEAR: Imperial Crown
 * - MONTH: Sovereign Scepter
 * - WEEK: Golden Crest (Shield)
 * - DAY: Radiant Medal
 */
@Composable
fun RecognitionEmblemCanvas(
    period: RankingPeriod,
    size: Dp,
    modifier: Modifier = Modifier
) {
    val primary = honorAccentColor(period)
    val gold = Color(0xFFF6D27A)
    Canvas(
        modifier = modifier
            .size(size)
            .semantics { contentDescription = period.honorName }
    ) {
        val w = this.size.width
        val h = this.size.height
        val cx = w / 2f
        val cy = h / 2f

        when (period) {
            RankingPeriod.LIFETIME -> {
                // Royal Throne silhouette
                drawRoundRect(
                    brush = Brush.verticalGradient(listOf(gold, primary)),
                    topLeft = Offset(w * 0.24f, h * 0.14f),
                    size = Size(w * 0.52f, h * 0.52f),
                    cornerRadius = CornerRadius(w * 0.14f, w * 0.14f)
                )
                // Throne armrests & seat base
                drawRoundRect(
                    color = primary,
                    topLeft = Offset(w * 0.14f, h * 0.52f),
                    size = Size(w * 0.72f, h * 0.24f),
                    cornerRadius = CornerRadius(w * 0.08f, w * 0.08f)
                )
                drawLine(
                    color = gold,
                    start = Offset(w * 0.22f, h * 0.76f),
                    end = Offset(w * 0.22f, h * 0.90f),
                    strokeWidth = w * 0.10f,
                    cap = StrokeCap.Round
                )
                drawLine(
                    color = gold,
                    start = Offset(w * 0.78f, h * 0.76f),
                    end = Offset(w * 0.78f, h * 0.90f),
                    strokeWidth = w * 0.10f,
                    cap = StrokeCap.Round
                )
                drawCircle(color = Color.White.copy(alpha = 0.9f), radius = w * 0.08f, center = Offset(cx, h * 0.34f))
            }

            RankingPeriod.YEAR -> {
                // Imperial Crown
                val crownPath = Path().apply {
                    moveTo(w * 0.12f, h * 0.74f)
                    lineTo(w * 0.16f, h * 0.28f)
                    lineTo(w * 0.36f, h * 0.50f)
                    lineTo(cx, h * 0.18f)
                    lineTo(w * 0.64f, h * 0.50f)
                    lineTo(w * 0.84f, h * 0.28f)
                    lineTo(w * 0.88f, h * 0.74f)
                    close()
                }
                drawPath(crownPath, brush = Brush.verticalGradient(listOf(gold, primary)))
                drawRoundRect(
                    color = primary,
                    topLeft = Offset(w * 0.12f, h * 0.74f),
                    size = Size(w * 0.76f, h * 0.14f),
                    cornerRadius = CornerRadius(w * 0.06f, w * 0.06f)
                )
                drawCircle(color = gold, radius = w * 0.06f, center = Offset(cx, h * 0.16f))
            }

            RankingPeriod.MONTH -> {
                // Sovereign Scepter
                drawLine(
                    color = gold,
                    start = Offset(w * 0.20f, h * 0.84f),
                    end = Offset(w * 0.74f, h * 0.26f),
                    strokeWidth = w * 0.12f,
                    cap = StrokeCap.Round
                )
                drawCircle(
                    brush = Brush.radialGradient(listOf(Color.White, gold, primary)),
                    radius = w * 0.21f,
                    center = Offset(w * 0.72f, h * 0.28f)
                )
                drawCircle(
                    color = primary,
                    radius = w * 0.21f,
                    center = Offset(w * 0.72f, h * 0.28f),
                    style = Stroke(width = w * 0.05f)
                )
            }

            RankingPeriod.WEEK -> {
                // Golden Crest (Heraldic Shield)
                val shieldPath = Path().apply {
                    moveTo(cx, h * 0.10f)
                    lineTo(w * 0.84f, h * 0.24f)
                    lineTo(w * 0.78f, h * 0.64f)
                    lineTo(cx, h * 0.90f)
                    lineTo(w * 0.22f, h * 0.64f)
                    lineTo(w * 0.16f, h * 0.24f)
                    close()
                }
                drawPath(shieldPath, brush = Brush.verticalGradient(listOf(gold, primary)))
                drawPath(shieldPath, color = Color.White.copy(alpha = 0.75f), style = Stroke(width = w * 0.06f))
                drawCircle(color = Color.White.copy(alpha = 0.9f), radius = w * 0.11f, center = Offset(cx, h * 0.48f))
            }

            RankingPeriod.DAY -> {
                // Radiant Medal (Sunburst medallion + ribbon)
                val ribbonLeft = Path().apply {
                    moveTo(w * 0.30f, h * 0.60f)
                    lineTo(w * 0.22f, h * 0.92f)
                    lineTo(w * 0.40f, h * 0.84f)
                    lineTo(w * 0.46f, h * 0.62f)
                    close()
                }
                val ribbonRight = Path().apply {
                    moveTo(w * 0.70f, h * 0.60f)
                    lineTo(w * 0.78f, h * 0.92f)
                    lineTo(w * 0.60f, h * 0.84f)
                    lineTo(w * 0.54f, h * 0.62f)
                    close()
                }
                drawPath(ribbonLeft, color = primary)
                drawPath(ribbonRight, color = primary)
                drawCircle(
                    brush = Brush.radialGradient(listOf(Color.White, gold, primary)),
                    radius = w * 0.30f,
                    center = Offset(cx, h * 0.42f)
                )
                for (i in 0 until 8) {
                    val angle = (i * 45.0) * PI / 180.0
                    val inner = w * 0.31f
                    val outer = w * 0.38f
                    drawLine(
                        color = gold,
                        start = Offset(cx + (cos(angle) * inner).toFloat(), h * 0.42f + (sin(angle) * inner).toFloat()),
                        end = Offset(cx + (cos(angle) * outer).toFloat(), h * 0.42f + (sin(angle) * outer).toFloat()),
                        strokeWidth = w * 0.05f,
                        cap = StrokeCap.Round
                    )
                }
            }
        }
    }
}
