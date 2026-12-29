package com.example.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.BorderStroke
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.LockOpen
import androidx.compose.material.icons.rounded.PersonAdd
import androidx.compose.material.icons.rounded.SmartToy
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.engine.JiggyEngine
import com.example.model.CoinStyle
import com.example.model.GameLevel
import com.example.model.GamePiece
import com.example.model.LegalMove
import com.example.model.MatchMode
import com.example.model.PieceType
import com.example.model.PlayerId
import com.example.model.PlayerStats
import com.example.model.paletteForPlayer
import com.example.model.paletteForSeat
import com.example.ui.theme.CenterGoalGreen

@Composable
fun PlayersMatchupHud(
    matchMode: MatchMode,
    activePlayers: List<PlayerId>,
    pieces: List<GamePiece>,
    currentTurn: PlayerId,
    startedPlayers: Set<PlayerId>,
    legalMoves: List<LegalMove>,
    selectedPieceId: String?,
    statsByPlayer: Map<PlayerId, PlayerStats>,
    team1Name: String,
    team2Name: String,
    localControlledSeat: PlayerId?,
    gameLevel: GameLevel = GameLevel.EASY,
    innerUnlockedPlayers: Set<PlayerId> = emptySet(),
    botPlayers: Set<PlayerId> = emptySet(),
    coinStyle: CoinStyle = CoinStyle.LACQUERED_CROWN,
    isOnlineMatchActive: Boolean = false,
    onlineSeatUids: Map<PlayerId, String> = emptyMap(),
    localUserUid: String? = null,
    existingFriendUids: Set<String> = emptySet(),
    sentFriendRequestUids: Set<String> = emptySet(),
    onSendFriendRequest: ((uid: String, name: String) -> Unit)? = null,
    onPieceClick: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val movableIds = legalMoves.flatMap { it.allMovingPieceIds }.toSet()
    val selectedPieceIds = selectedPieceId?.let { sel ->
        legalMoves.firstOrNull { sel in it.allMovingPieceIds }?.allMovingPieceIds?.toSet() ?: setOf(sel)
    } ?: emptySet()
    val rows = activePlayers.chunked(2)

    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        if (matchMode == MatchMode.TWO_TEAMS) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                TeamProgressBadge(
                    teamName = "$team1Name (P1 & P3)",
                    progress = JiggyEngine.teamProgressPercentage(pieces, 1, gameLevel),
                    accent = paletteForPlayer(PlayerId.ONE).main,
                    modifier = Modifier.weight(1f)
                )
                TeamProgressBadge(
                    teamName = "$team2Name (P2 & P4)",
                    progress = JiggyEngine.teamProgressPercentage(pieces, 2, gameLevel),
                    accent = paletteForPlayer(PlayerId.TWO).main,
                    modifier = Modifier.weight(1f)
                )
            }
        }

        rows.forEach { rowPlayers ->
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                rowPlayers.forEach { playerId ->
                    val stats = statsByPlayer[playerId]
                        ?: PlayerStats(playerId, playerId.defaultName, playerId.seatTitle)
                    val controlledOwner = JiggyEngine.controlledPieceOwner(playerId, matchMode)
                    val isBotSeat = playerId in botPlayers
                    val hasUnlockedInner = (gameLevel != GameLevel.MEDIUM && gameLevel != GameLevel.HARD) ||
                        controlledOwner in innerUnlockedPlayers
                    val seatUid = onlineSeatUids[playerId]
                    val canAddFriend = isOnlineMatchActive &&
                        !isBotSeat &&
                        onSendFriendRequest != null &&
                        !seatUid.isNullOrBlank() &&
                        seatUid != localUserUid &&
                        seatUid !in existingFriendUids
                    PlayerStatusCard(
                        playerId = playerId,
                        controlledOwner = controlledOwner,
                        matchMode = matchMode,
                        gameLevel = gameLevel,
                        hasUnlockedInner = hasUnlockedInner,
                        stats = stats,
                        pieces = pieces.filter { it.owner == controlledOwner },
                        hasStarted = playerId in startedPlayers,
                        isActiveTurn = currentTurn == playerId,
                        isYou = localControlledSeat == playerId,
                        isBot = isBotSeat,
                        coinStyle = coinStyle,
                        canAddFriend = canAddFriend,
                        friendRequestSent = seatUid != null && seatUid in sentFriendRequestUids,
                        addFriendUid = seatUid,
                        onAddFriendClick = if (canAddFriend && seatUid != null && onSendFriendRequest != null) {
                            { onSendFriendRequest(seatUid, stats.displayName) }
                        } else null,
                        movableIds = if (currentTurn == playerId && !isBotSeat) movableIds else emptySet(),
                        selectedPieceIds = if (currentTurn == playerId) selectedPieceIds else emptySet(),
                        onPieceClick = onPieceClick,
                        modifier = Modifier.weight(1f)
                    )
                }
                if (rowPlayers.size == 1) {
                    Spacer(modifier = Modifier.weight(1f))
                }
            }
        }
    }
}

@Composable
private fun TeamProgressBadge(
    teamName: String,
    progress: Float,
    accent: Color,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(10.dp),
        color = accent.copy(alpha = 0.08f)
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 5.dp),
            verticalArrangement = Arrangement.spacedBy(3.dp)
        ) {
            Text(
                text = teamName,
                style = MaterialTheme.typography.labelSmall,
                fontWeight = FontWeight.Bold,
                color = accent,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            LinearProgressIndicator(
                progress = { progress },
                color = accent,
                trackColor = accent.copy(alpha = 0.16f),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(4.dp)
                    .clip(RoundedCornerShape(999.dp))
            )
        }
    }
}

@Composable
private fun PlayerStatusCard(
    playerId: PlayerId,
    controlledOwner: PlayerId,
    matchMode: MatchMode,
    gameLevel: GameLevel,
    hasUnlockedInner: Boolean,
    stats: PlayerStats,
    pieces: List<GamePiece>,
    hasStarted: Boolean,
    isActiveTurn: Boolean,
    isYou: Boolean,
    isBot: Boolean = false,
    coinStyle: CoinStyle = CoinStyle.LACQUERED_CROWN,
    canAddFriend: Boolean = false,
    friendRequestSent: Boolean = false,
    addFriendUid: String? = null,
    onAddFriendClick: (() -> Unit)? = null,
    movableIds: Set<String>,
    selectedPieceIds: Set<String>,
    onPieceClick: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val accentColor = paletteForSeat(playerId, matchMode).main
    val borderColor by animateColorAsState(
        targetValue = if (isActiveTurn) accentColor else MaterialTheme.colorScheme.outline.copy(alpha = 0.45f),
        label = "player_card_border"
    )
    val totalPawns = JiggyEngine.pawnsPerPlayerFor(gameLevel)
    val finishedCount = pieces.count { it.isFinished }
    val allInYard = gameLevel != GameLevel.EASY && pieces.isNotEmpty() && pieces.all { it.isInStagingYard }
    val progress = JiggyEngine.progressPercentage(pieces, controlledOwner, gameLevel)

    Surface(
        modifier = modifier.testTag("player_card_${playerId.name.lowercase()}"),
        shape = RoundedCornerShape(12.dp),
        color = MaterialTheme.colorScheme.surface,
        tonalElevation = if (isActiveTurn) 4.dp else 1.dp,
        shadowElevation = if (isActiveTurn) 3.dp else 0.dp,
        border = BorderStroke(if (isActiveTurn) 2.dp else 1.dp, borderColor)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 7.dp, vertical = 5.dp),
            verticalArrangement = Arrangement.spacedBy(3.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    modifier = Modifier.weight(1f),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    val nameDisplay = if (isYou) "${stats.displayName} (You)" else stats.displayName
                    Text(
                        text = nameDisplay,
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.Bold,
                        color = if (isActiveTurn) accentColor else MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false)
                    )
                    if (isBot) {
                        Icon(
                            imageVector = Icons.Rounded.SmartToy,
                            contentDescription = "Fair Bot",
                            tint = accentColor,
                            modifier = Modifier.size(12.dp)
                        )
                    }
                    if (canAddFriend && onAddFriendClick != null) {
                        val badgeColor = if (friendRequestSent) CenterGoalGreen else MaterialTheme.colorScheme.primary
                        Box(
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .clip(RoundedCornerShape(999.dp))
                                .clickable(
                                    enabled = !friendRequestSent,
                                    role = Role.Button,
                                    onClick = onAddFriendClick
                                )
                                .semantics {
                                    contentDescription = if (friendRequestSent) {
                                        "Friend request sent to ${stats.displayName}"
                                    } else {
                                        "Send friend request to ${stats.displayName}"
                                    }
                                }
                                .testTag("hud_add_friend_${addFriendUid ?: playerId.name.lowercase()}"),
                            contentAlignment = Alignment.Center
                        ) {
                            Surface(
                                shape = RoundedCornerShape(999.dp),
                                color = badgeColor.copy(alpha = 0.14f),
                                border = BorderStroke(1.dp, badgeColor.copy(alpha = 0.65f))
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 5.dp, vertical = 2.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(2.dp)
                                ) {
                                    Icon(
                                        imageVector = if (friendRequestSent) Icons.Rounded.Check else Icons.Rounded.PersonAdd,
                                        contentDescription = null,
                                        tint = badgeColor,
                                        modifier = Modifier.size(12.dp)
                                    )
                                    if (!friendRequestSent) {
                                        Icon(
                                            imageVector = Icons.Rounded.Add,
                                            contentDescription = null,
                                            tint = badgeColor,
                                            modifier = Modifier.size(11.dp)
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(3.dp)
                ) {
                    if (gameLevel == GameLevel.MEDIUM || gameLevel == GameLevel.HARD) {
                        val gateColor = if (hasUnlockedInner) CenterGoalGreen else Color(0xFFB76E00)
                        Surface(
                            color = gateColor.copy(alpha = 0.14f),
                            shape = RoundedCornerShape(999.dp)
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 4.dp, vertical = 1.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(2.dp)
                            ) {
                                Icon(
                                    imageVector = if (hasUnlockedInner) Icons.Rounded.LockOpen else Icons.Rounded.Lock,
                                    contentDescription = if (hasUnlockedInner) {
                                        "Inner circles unlocked"
                                    } else if (gameLevel == GameLevel.HARD) {
                                        "Make 1 kill to unlock inner circles"
                                    } else {
                                        "Capture 1 pawn to unlock inner squares"
                                    },
                                    tint = gateColor,
                                    modifier = Modifier.size(9.dp)
                                )
                                Text(
                                    text = if (hasUnlockedInner) "In" else "Lock",
                                    fontSize = 7.5.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = gateColor,
                                    maxLines = 1
                                )
                            }
                        }
                    }
                    val teamPrefix = if (matchMode == MatchMode.TWO_TEAMS) {
                        "T${JiggyEngine.teamOf(playerId, matchMode)}•"
                    } else ""
                    Text(
                        text = "${teamPrefix}$finishedCount/$totalPawns",
                        fontSize = 10.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1
                    )
                    if (isActiveTurn) {
                        Surface(
                            color = accentColor,
                            shape = RoundedCornerShape(999.dp)
                        ) {
                            val badgeText = when {
                                isBot -> "BOT"
                                gameLevel == GameLevel.HARD && allInYard -> "PRO"
                                gameLevel == GameLevel.MEDIUM && allInYard -> "4/8"
                                gameLevel == GameLevel.EASY && !hasStarted -> "4/8"
                                else -> "TURN"
                            }
                            Text(
                                text = badgeText,
                                color = Color.White,
                                fontSize = 8.5.sp,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 1.dp)
                            )
                        }
                    }
                }
            }

            LinearProgressIndicator(
                progress = { progress },
                color = accentColor,
                trackColor = accentColor.copy(alpha = 0.14f),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(3.dp)
                    .clip(RoundedCornerShape(999.dp))
            )

            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(2.dp)
            ) {
            pieces.chunked(4).forEach { rowPieces ->
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(2.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                rowPieces.forEach { piece ->
                    val isMovable = piece.id in movableIds
                    val isSelected = piece.id in selectedPieceIds
                    val isWaitingAtGate = gameLevel == GameLevel.MEDIUM &&
                        JiggyEngine.isWaitingInInnerGateQueue(piece, pieces, hasUnlockedInner)
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Center,
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = if (isMovable) 48.dp else 34.dp)
                            .clip(RoundedCornerShape(6.dp))
                            .then(
                                if (isMovable) {
                                    Modifier.clickable { onPieceClick(piece.id) }
                                } else Modifier
                            )
                            .padding(horizontal = 1.dp, vertical = 1.dp)
                            .testTag("tray_piece_${playerId.name.lowercase()}_${piece.id}")
                            .semantics {
                                val stateDesc = when {
                                    piece.isFinished -> "finished at center"
                                    piece.isInStagingYard && isMovable -> "in yard, tap to enter Home"
                                    piece.isInStagingYard -> "off board in yard, needs 4 or 8 to enter"
                                    piece.isCapturedWaiting && isMovable -> "captured, tap to re-enter Home"
                                    piece.isCapturedWaiting -> "captured, needs 4 to re-enter"
                                    isWaitingAtGate -> "waiting at inner gate until a capture is made"
                                    isMovable -> "on step ${piece.pathIndex}, tap to select"
                                    else -> "on step ${piece.pathIndex}"
                                }
                                contentDescription = "${stats.displayName} ${piece.label}, $stateDesc"
                            }
                    ) {
                        Box(
                            modifier = Modifier.size(19.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            if (piece.isFinished) {
                                Icon(
                                    imageVector = Icons.Rounded.CheckCircle,
                                    contentDescription = "${piece.label} finished",
                                    tint = CenterGoalGreen,
                                    modifier = Modifier.size(17.dp)
                                )
                            } else {
                                PieceTokenCanvas(
                                    owner = piece.owner,
                                    type = piece.type,
                                    coinStyle = coinStyle,
                                    isMovable = isMovable,
                                    isSelected = isSelected,
                                    dimmed = when {
                                        isMovable -> false
                                        piece.isInStagingYard -> true
                                        piece.isCapturedWaiting -> true
                                        gameLevel == GameLevel.EASY && !hasStarted -> true
                                        else -> false
                                    },
                                    modifier = Modifier.size(17.dp)
                                )
                            }
                        }
                        Text(
                            text = when {
                                piece.isFinished -> "Goal"
                                piece.isInStagingYard -> if (isMovable) "Enter" else "Yard"
                                piece.isCapturedWaiting -> if (gameLevel == GameLevel.HARD) "Hit" else "Hit•4"
                                isWaitingAtGate -> "Wait"
                                piece.juvvaRank != com.example.model.JuvvaRank.SINGLE -> piece.juvvaRank.shortLabel
                                piece.pathIndex == 0 -> "Home"
                                else -> "${piece.pathIndex}"
                            },
                            fontSize = 8.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Clip,
                            fontWeight = if (isSelected || isMovable || isWaitingAtGate) FontWeight.Bold else FontWeight.Medium,
                            color = when {
                                isMovable -> accentColor
                                piece.isCapturedWaiting -> Color(0xFFC62828)
                                isWaitingAtGate -> Color(0xFFB76E00)
                                else -> MaterialTheme.colorScheme.onSurfaceVariant
                            }
                        )
                    }
                }
            }
            }
            }
        }
    }
}
