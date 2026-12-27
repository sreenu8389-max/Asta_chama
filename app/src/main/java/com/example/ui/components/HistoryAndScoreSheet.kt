package com.example.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.Stars
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.engine.JiggyEngine
import com.example.model.GameLevel
import com.example.model.GamePiece
import com.example.model.MatchMode
import com.example.model.PieceType
import com.example.model.PlayerId
import com.example.model.PlayerStats
import com.example.model.TurnHistoryEntry
import com.example.model.paletteForSeat
import com.example.ui.theme.BurnishedGold
import com.example.ui.theme.CenterGoalGreen
import kotlin.math.roundToInt

@Composable
fun LatestTurnStrip(
    matchMode: MatchMode,
    latestTurn: TurnHistoryEntry?,
    totalTurns: Int,
    onOpenFullHistory: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .clickable(onClick = onOpenFullHistory)
            .testTag("latest_turn_strip"),
        shape = RoundedCornerShape(14.dp),
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.72f),
        tonalElevation = 2.dp
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            if (latestTurn == null) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.History,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(18.dp)
                    )
                    Text(
                        text = "Visual turn log & digital scoreboard ready",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            } else {
                val accent = paletteForSeat(latestTurn.playerId, matchMode).main
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Box(
                        modifier = Modifier
                            .size(10.dp)
                            .background(accent, CircleShape)
                    )
                    MiniDiceRow(roll = latestTurn.roll, itemSize = 16.dp)
                    Surface(
                        color = accent.copy(alpha = 0.14f),
                        shape = RoundedCornerShape(6.dp)
                    ) {
                        Text(
                            text = "${latestTurn.roll.score}",
                            color = accent,
                            fontWeight = FontWeight.Bold,
                            fontSize = 11.sp,
                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                        )
                    }
                    Text(
                        text = "${latestTurn.playerName}: ${latestTurn.actionSummary}",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            Spacer(modifier = Modifier.width(8.dp))
            Text(
                text = if (totalTurns > 0) "Log ($totalTurns)" else "History",
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.primary,
                fontWeight = FontWeight.Bold
            )
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HistoryAndScoreModalSheet(
    matchMode: MatchMode,
    activePlayers: List<PlayerId>,
    pieces: List<GamePiece>,
    statsByPlayer: Map<PlayerId, PlayerStats>,
    turnHistory: List<TurnHistoryEntry>,
    gameLevel: GameLevel = GameLevel.EASY,
    onDismiss: () -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.surface
    ) {
        HistoryAndScoreContent(
            matchMode = matchMode,
            activePlayers = activePlayers,
            pieces = pieces,
            statsByPlayer = statsByPlayer,
            turnHistory = turnHistory,
            gameLevel = gameLevel,
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(max = 580.dp)
                .padding(horizontal = 16.dp)
        )
        Spacer(modifier = Modifier.height(16.dp))
    }
}

@Composable
fun HistoryAndScoreContent(
    matchMode: MatchMode,
    activePlayers: List<PlayerId>,
    pieces: List<GamePiece>,
    statsByPlayer: Map<PlayerId, PlayerStats>,
    turnHistory: List<TurnHistoryEntry>,
    gameLevel: GameLevel = GameLevel.EASY,
    modifier: Modifier = Modifier
) {
    var filterPlayer by remember { mutableStateOf<PlayerId?>(null) }

    val filteredHistory = remember(turnHistory, filterPlayer) {
        if (filterPlayer == null) turnHistory else turnHistory.filter { it.playerId == filterPlayer }
    }

    Column(
        modifier = modifier,
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Text(
            text = "Digital Scoreboard & Turn History",
            style = MaterialTheme.typography.titleLarge,
            color = MaterialTheme.colorScheme.onSurface
        )

        // Multi-player Digital Scoreboard Grid (2 per row)
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            activePlayers.chunked(2).forEach { rowPlayers ->
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    rowPlayers.forEach { seat ->
                        val stats = statsByPlayer[seat]
                            ?: PlayerStats(seat, seat.defaultName, seat.seatTitle)
                        val coinOwner = JiggyEngine.controlledPieceOwner(seat, matchMode)
                        DigitalScoreCard(
                            coinOwner = coinOwner,
                            stats = stats,
                            pieces = pieces.filter { it.owner == coinOwner },
                            gameLevel = gameLevel,
                            accentColor = paletteForSeat(seat, matchMode).main,
                            modifier = Modifier.weight(1f)
                        )
                    }
                    if (rowPlayers.size == 1) {
                        Spacer(modifier = Modifier.weight(1f))
                    }
                }
            }
        }

        HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.35f))

        // Filter Chips for Turn History
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "Turn Log",
                style = MaterialTheme.typography.titleSmall
            )
            HistoryFilterPill(
                label = "All",
                selected = filterPlayer == null,
                onClick = { filterPlayer = null }
            )
            activePlayers.forEach { seat ->
                val name = statsByPlayer[seat]?.displayName ?: seat.defaultName
                HistoryFilterPill(
                    label = name,
                    selected = filterPlayer == seat,
                    onClick = { filterPlayer = seat }
                )
            }
        }

        if (filteredHistory.isEmpty()) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 24.dp),
                contentAlignment = Alignment.Center
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Icon(
                        imageVector = Icons.Rounded.History,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.55f),
                        modifier = Modifier.size(36.dp)
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = "Roll the shells or tamarind seeds to record the first turn.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        } else {
            LazyColumn(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f, fill = false),
                contentPadding = PaddingValues(bottom = 12.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                itemsIndexed(
                    items = filteredHistory,
                    key = { index, entry -> "${index}_${entry.turnNumber}_${entry.playerId}" }
                ) { _, entry ->
                    TurnHistoryRow(entry = entry, matchMode = matchMode)
                }
            }
        }
    }
}

@Composable
private fun DigitalScoreCard(
    coinOwner: PlayerId,
    stats: PlayerStats,
    pieces: List<GamePiece>,
    accentColor: Color,
    gameLevel: GameLevel = GameLevel.EASY,
    modifier: Modifier = Modifier
) {
    val totalPawns = JiggyEngine.pawnsPerPlayerFor(gameLevel)
    val pct = (JiggyEngine.progressPercentage(pieces, coinOwner, gameLevel) * 100f).roundToInt()
    val finished = pieces.count { it.isFinished }

    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(12.dp),
        color = accentColor.copy(alpha = 0.08f),
        tonalElevation = 1.dp
    ) {
        Column(
            modifier = Modifier.padding(9.dp),
            verticalArrangement = Arrangement.spacedBy(3.dp)
        ) {
            Text(
                text = stats.displayName,
                style = MaterialTheme.typography.titleSmall,
                color = accentColor,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = "$pct% Progress • $finished/$totalPawns Goal",
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurface
            )
            Text(
                text = "Steps: ${stats.totalStepsMoved} • Hits: ${stats.captures} • Rolls: ${stats.totalRolls}",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun HistoryFilterPill(
    label: String,
    selected: Boolean,
    onClick: () -> Unit
) {
    Surface(
        modifier = Modifier
            .clip(RoundedCornerShape(999.dp))
            .clickable(onClick = onClick),
        shape = RoundedCornerShape(999.dp),
        color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceVariant
    ) {
        Text(
            text = label,
            fontSize = 11.sp,
            fontWeight = FontWeight.SemiBold,
            color = if (selected) Color.White else MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
        )
    }
}

@Composable
private fun TurnHistoryRow(entry: TurnHistoryEntry, matchMode: MatchMode) {
    val accent = paletteForSeat(entry.playerId, matchMode).main

    Surface(
        shape = RoundedCornerShape(12.dp),
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.52f)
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
                    .size(28.dp)
                    .background(accent.copy(alpha = 0.14f), CircleShape)
                    .border(1.dp, accent.copy(alpha = 0.45f), CircleShape),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = "#${entry.turnNumber}",
                    fontSize = 10.sp,
                    fontWeight = FontWeight.Bold,
                    color = accent
                )
            }

            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(3.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text(
                        text = entry.playerName,
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.Bold,
                        color = accent
                    )
                    MiniDiceRow(roll = entry.roll, itemSize = 15.dp)
                    Surface(
                        color = when {
                            entry.wasInvalidated -> Color(0xFFD32F2F)
                            entry.roll.allSameSide -> CenterGoalGreen
                            else -> MaterialTheme.colorScheme.surface
                        },
                        shape = RoundedCornerShape(6.dp)
                    ) {
                        Text(
                            text = if (entry.wasInvalidated) "=${entry.roll.score} BUST" else "=${entry.roll.score}",
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Bold,
                            color = if (entry.wasInvalidated || entry.roll.allSameSide) Color.White else MaterialTheme.colorScheme.onSurface,
                            modifier = Modifier.padding(horizontal = 5.dp, vertical = 1.dp)
                        )
                    }
                    if (entry.grantedBonusRoll) {
                        Icon(
                            imageVector = Icons.Rounded.Stars,
                            contentDescription = "Bonus roll",
                            tint = BurnishedGold,
                            modifier = Modifier.size(14.dp)
                        )
                    }
                }

                Text(
                    text = entry.actionSummary,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurface
                )
            }

            if (entry.movedPieceType != null) {
                PieceTokenCanvas(
                    owner = JiggyEngine.controlledPieceOwner(entry.playerId, matchMode),
                    type = entry.movedPieceType,
                    modifier = Modifier.size(if (entry.movedPieceType == PieceType.KING) 26.dp else 22.dp)
                )
            }
        }
    }
}
