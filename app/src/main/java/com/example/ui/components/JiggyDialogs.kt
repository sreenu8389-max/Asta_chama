package com.example.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Balance
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Groups
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.Replay
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.SmartToy
import androidx.compose.material.icons.rounded.StarRate
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.engine.JiggyEngine
import com.example.model.DiceMode
import com.example.model.GameLevel
import com.example.model.MatchMode
import com.example.model.MatchSetupRequest
import com.example.model.MatchWinner
import com.example.model.PlayerId
import com.example.model.PlayerStats
import com.example.model.paletteForSeat
import com.example.ui.theme.CenterGoalGreen

@Composable
fun FairPlayBanner(modifier: Modifier = Modifier) {
    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(12.dp),
        color = MaterialTheme.colorScheme.tertiaryContainer.copy(alpha = 0.72f),
        tonalElevation = 1.dp
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                imageVector = Icons.Rounded.Shield,
                contentDescription = "Fair play notice",
                tint = MaterialTheme.colorScheme.tertiary,
                modifier = Modifier.size(18.dp)
            )
            Text(
                text = stringResource(R.string.fair_play_notice),
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onTertiaryContainer,
                fontWeight = FontWeight.Medium
            )
        }
    }
}

@Composable
fun MatchSetupDialog(
    currentMode: MatchMode,
    currentGameLevel: GameLevel = GameLevel.EASY,
    currentPlayerNames: Map<PlayerId, String>,
    currentTeam1Name: String,
    currentTeam2Name: String,
    currentDiceMode: DiceMode,
    currentDiceModeByPlayer: Map<PlayerId, DiceMode> = emptyMap(),
    bonusTurnOnSpecial: Boolean,
    currentBotPlayers: Set<PlayerId> = emptySet(),
    isPremiumSubscribed: Boolean = false,
    onOpenHardLevelComingSoon: () -> Unit = {},
    onDismiss: () -> Unit,
    onStartMatch: (MatchSetupRequest) -> Unit
) {
    var mode by remember { mutableStateOf(currentMode) }
    var gameLevel by remember { mutableStateOf(currentGameLevel) }
    var p1Name by remember { mutableStateOf(currentPlayerNames[PlayerId.ONE] ?: "Player 1") }
    var p2Name by remember { mutableStateOf(currentPlayerNames[PlayerId.TWO] ?: "Player 2") }
    var p3Name by remember { mutableStateOf(currentPlayerNames[PlayerId.THREE] ?: "Player 3") }
    var p4Name by remember { mutableStateOf(currentPlayerNames[PlayerId.FOUR] ?: "Player 4") }
    var team1Name by remember { mutableStateOf(currentTeam1Name) }
    var team2Name by remember { mutableStateOf(currentTeam2Name) }
    var diceModeByPlayer by remember {
        mutableStateOf(
            PlayerId.entries.associateWith { seat ->
                currentDiceModeByPlayer[seat] ?: currentDiceMode
            }
        )
    }
    var bonusTurn by remember { mutableStateOf(bonusTurnOnSpecial) }
    var botSeats by remember { mutableStateOf(currentBotPlayers - PlayerId.ONE) }

    val activeSeats = remember(mode) { JiggyEngine.activePlayersFor(mode) }
    val allOtherSeats = remember(activeSeats) { (activeSeats - PlayerId.ONE).toSet() }
    val vsAllBotsEnabled = allOtherSeats.isNotEmpty() && allOtherSeats.all { it in botSeats }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(
                text = "Local Match Setup",
                style = MaterialTheme.typography.titleLarge
            )
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                FairPlayBanner()

                Text(
                    text = "Game Level",
                    style = MaterialTheme.typography.labelLarge
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    listOf(GameLevel.EASY, GameLevel.MEDIUM).forEach { level ->
                        val selected = gameLevel == level
                        val activeColor = if (level == GameLevel.MEDIUM) Color(0xFFB45309) else CenterGoalGreen
                        FilterChip(
                            selected = selected,
                            onClick = { gameLevel = level },
                            label = { Text(level.title, maxLines = 1) },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = activeColor,
                                selectedLabelColor = Color.White
                            ),
                            modifier = Modifier
                                .weight(1f)
                                .testTag("setup_level_${level.name.lowercase()}")
                        )
                    }
                }
                val isHardSelected = gameLevel == GameLevel.HARD
                FilterChip(
                    selected = isHardSelected,
                    onClick = {
                        if (isPremiumSubscribed) gameLevel = GameLevel.HARD
                        else onOpenHardLevelComingSoon()
                    },
                    leadingIcon = if (!isPremiumSubscribed) {
                        {
                            Icon(
                                imageVector = Icons.Rounded.Lock,
                                contentDescription = "Hard level requires Premium",
                                tint = Color(0xFFB45309),
                                modifier = Modifier.size(16.dp)
                            )
                        }
                    } else null,
                    label = {
                        Text(
                            text = if (isPremiumSubscribed) {
                                "Hard: Pedda Asta Chamma (9×9 Gold & Silver)"
                            } else {
                                "Hard: Pedda Asta Chamma (PRO • 9×9 Gold & Silver)"
                            },
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold,
                            color = if (isHardSelected) Color.White else Color(0xFFB45309),
                            maxLines = 1
                        )
                    },
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = Color(0xFFB8860B),
                        selectedLabelColor = Color.White
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("setup_level_hard")
                )
                Text(
                    text = gameLevel.subtitle,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                Text(
                    text = "Players & Teams (Pass & Play)",
                    style = MaterialTheme.typography.labelLarge
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    FilterChip(
                        selected = mode == MatchMode.TWO_PLAYERS,
                        onClick = { mode = MatchMode.TWO_PLAYERS },
                        label = { Text("2 Players", maxLines = 1) },
                        modifier = Modifier.weight(1f)
                    )
                    FilterChip(
                        selected = mode == MatchMode.THREE_PLAYERS,
                        onClick = { mode = MatchMode.THREE_PLAYERS },
                        label = { Text("3 Players", maxLines = 1) },
                        modifier = Modifier.weight(1f)
                    )
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    FilterChip(
                        selected = mode == MatchMode.FOUR_PLAYERS,
                        onClick = { mode = MatchMode.FOUR_PLAYERS },
                        label = { Text("4 Players", maxLines = 1) },
                        modifier = Modifier.weight(1f)
                    )
                    FilterChip(
                        selected = mode == MatchMode.TWO_TEAMS,
                        onClick = { mode = MatchMode.TWO_TEAMS },
                        label = { Text("2 Teams", maxLines = 1) },
                        leadingIcon = {
                            Icon(Icons.Rounded.Groups, contentDescription = null, modifier = Modifier.size(16.dp))
                        },
                        modifier = Modifier.weight(1f)
                    )
                }

                if (mode == MatchMode.TWO_TEAMS) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        OutlinedTextField(
                            value = team1Name,
                            onValueChange = { team1Name = it.take(30) },
                            label = { Text("Team 1 (P1 & P3)") },
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                        OutlinedTextField(
                            value = team2Name,
                            onValueChange = { team2Name = it.take(30) },
                            label = { Text("Team 2 (P2 & P4)") },
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                    }
                }

                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.55f),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 10.dp, vertical = 8.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            modifier = Modifier.weight(1f),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.SmartToy,
                                contentDescription = "Single player vs fair bot",
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(20.dp)
                            )
                            Column {
                                Text(
                                    text = "Solo vs Fair Bot",
                                    style = MaterialTheme.typography.bodyMedium,
                                    fontWeight = FontWeight.Bold
                                )
                                Text(
                                    text = "App plays other seats fairly with unbiased rolls",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                        Switch(
                            checked = vsAllBotsEnabled,
                            onCheckedChange = { checked ->
                                botSeats = if (checked) allOtherSeats else emptySet()
                            },
                            modifier = Modifier.testTag("setup_vs_bot_switch")
                        )
                    }
                }

                Text(
                    text = "Players, Bot Seats & Shells / Seeds Choice",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                if (PlayerId.ONE in activeSeats) {
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        OutlinedTextField(
                            value = p1Name,
                            onValueChange = { p1Name = it.take(30) },
                            label = {
                                Text(if (mode == MatchMode.TWO_TEAMS) "P1 • You • Team 1 (Crimson)" else "P1 • You • Bottom (Crimson)")
                            },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )
                        PlayerDiceModeRow(
                            seat = PlayerId.ONE,
                            selectedMode = diceModeByPlayer[PlayerId.ONE] ?: currentDiceMode,
                            onSelectMode = { chosen ->
                                diceModeByPlayer = diceModeByPlayer + (PlayerId.ONE to chosen)
                            }
                        )
                    }
                }
                if (PlayerId.TWO in activeSeats && mode == MatchMode.TWO_TEAMS) {
                    SeatNameWithBotAndDiceRow(
                        seat = PlayerId.TWO,
                        name = p2Name,
                        onNameChange = { p2Name = it.take(30) },
                        label = "P2 • Team 2 (Sapphire Coins)",
                        isBot = PlayerId.TWO in botSeats,
                        onToggleBot = { isBot ->
                            botSeats = if (isBot) botSeats + PlayerId.TWO else botSeats - PlayerId.TWO
                        },
                        selectedDiceMode = diceModeByPlayer[PlayerId.TWO] ?: currentDiceMode,
                        onSelectDiceMode = { chosen ->
                            diceModeByPlayer = diceModeByPlayer + (PlayerId.TWO to chosen)
                        }
                    )
                }
                if (PlayerId.THREE in activeSeats) {
                    SeatNameWithBotAndDiceRow(
                        seat = PlayerId.THREE,
                        name = p3Name,
                        onNameChange = { p3Name = it.take(30) },
                        label = if (mode == MatchMode.TWO_TEAMS) "P3 • Team 1 (Crimson Coins)" else "P3 • Right (Amber)",
                        isBot = PlayerId.THREE in botSeats,
                        onToggleBot = { isBot ->
                            botSeats = if (isBot) botSeats + PlayerId.THREE else botSeats - PlayerId.THREE
                        },
                        selectedDiceMode = diceModeByPlayer[PlayerId.THREE] ?: currentDiceMode,
                        onSelectDiceMode = { chosen ->
                            diceModeByPlayer = diceModeByPlayer + (PlayerId.THREE to chosen)
                        }
                    )
                }
                if (PlayerId.TWO in activeSeats && mode != MatchMode.TWO_TEAMS) {
                    SeatNameWithBotAndDiceRow(
                        seat = PlayerId.TWO,
                        name = p2Name,
                        onNameChange = { p2Name = it.take(30) },
                        label = "P2 • Top (Sapphire)",
                        isBot = PlayerId.TWO in botSeats,
                        onToggleBot = { isBot ->
                            botSeats = if (isBot) botSeats + PlayerId.TWO else botSeats - PlayerId.TWO
                        },
                        selectedDiceMode = diceModeByPlayer[PlayerId.TWO] ?: currentDiceMode,
                        onSelectDiceMode = { chosen ->
                            diceModeByPlayer = diceModeByPlayer + (PlayerId.TWO to chosen)
                        }
                    )
                }
                if (PlayerId.FOUR in activeSeats) {
                    SeatNameWithBotAndDiceRow(
                        seat = PlayerId.FOUR,
                        name = p4Name,
                        onNameChange = { p4Name = it.take(30) },
                        label = if (mode == MatchMode.TWO_TEAMS) "P4 • Team 2 (Sapphire Coins)" else "P4 • Left (Teal)",
                        isBot = PlayerId.FOUR in botSeats,
                        onToggleBot = { isBot ->
                            botSeats = if (isBot) botSeats + PlayerId.FOUR else botSeats - PlayerId.FOUR
                        },
                        selectedDiceMode = diceModeByPlayer[PlayerId.FOUR] ?: currentDiceMode,
                        onSelectDiceMode = { chosen ->
                            diceModeByPlayer = diceModeByPlayer + (PlayerId.FOUR to chosen)
                        }
                    )
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("Bonus roll on 4, 8, or Capture", style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold)
                        Text("Final score after bonus must be valid or turn reverts", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    Switch(checked = bonusTurn, onCheckedChange = { bonusTurn = it })
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val primaryDice = diceModeByPlayer[PlayerId.ONE] ?: currentDiceMode
                    onStartMatch(
                        MatchSetupRequest(
                            matchMode = mode,
                            gameLevel = gameLevel,
                            playerNames = mapOf(
                                PlayerId.ONE to p1Name,
                                PlayerId.TWO to p2Name,
                                PlayerId.THREE to p3Name,
                                PlayerId.FOUR to p4Name
                            ),
                            team1Name = team1Name,
                            team2Name = team2Name,
                            diceMode = primaryDice,
                            diceModeByPlayer = diceModeByPlayer,
                            bonusTurnOnSpecial = bonusTurn,
                            botPlayers = botSeats intersect allOtherSeats
                        )
                    )
                },
                modifier = Modifier.testTag("confirm_new_match_button")
            ) {
                Text("Start Match")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel")
            }
        }
    )
}

@Composable
private fun SeatNameWithBotAndDiceRow(
    seat: PlayerId,
    name: String,
    onNameChange: (String) -> Unit,
    label: String,
    isBot: Boolean,
    onToggleBot: (Boolean) -> Unit,
    selectedDiceMode: DiceMode,
    onSelectDiceMode: (DiceMode) -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            OutlinedTextField(
                value = name,
                onValueChange = onNameChange,
                label = { Text(label) },
                singleLine = true,
                modifier = Modifier.weight(1f)
            )
            FilterChip(
                selected = isBot,
                onClick = { onToggleBot(!isBot) },
                label = { Text(if (isBot) "Bot" else "Human") },
                leadingIcon = {
                    Icon(
                        imageVector = if (isBot) Icons.Rounded.SmartToy else Icons.Rounded.Person,
                        contentDescription = if (isBot) "Bot controlled" else "Human controlled",
                        modifier = Modifier.size(16.dp)
                    )
                },
                modifier = Modifier.testTag("seat_bot_chip_${seat.name.lowercase()}")
            )
        }
        PlayerDiceModeRow(
            seat = seat,
            selectedMode = selectedDiceMode,
            onSelectMode = onSelectDiceMode
        )
    }
}

@Composable
private fun PlayerDiceModeRow(
    seat: PlayerId,
    selectedMode: DiceMode,
    onSelectMode: (DiceMode) -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = "Roll with:",
            fontSize = 10.5.sp,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            fontWeight = FontWeight.Medium
        )
        listOf(
            DiceMode.COWRIE_SHELLS to "Shells",
            DiceMode.TAMARIND_SEEDS to "Seeds",
            DiceMode.RANDOM_SHUFFLE to "Shuffle"
        ).forEach { (mode, label) ->
            val selected = selectedMode == mode
            FilterChip(
                selected = selected,
                onClick = { onSelectMode(mode) },
                label = { Text(label, fontSize = 11.sp, maxLines = 1) },
                colors = FilterChipDefaults.filterChipColors(
                    selectedContainerColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.2f),
                    selectedLabelColor = MaterialTheme.colorScheme.primary
                ),
                modifier = Modifier
                    .weight(1f)
                    .testTag("seat_dice_${seat.name.lowercase()}_${mode.name.lowercase()}")
            )
        }
    }
}

@Composable
fun RulesDialog(onDismiss: () -> Unit) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(
                text = "How to Play Asta Chamma",
                style = MaterialTheme.typography.titleLarge
            )
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                FairPlayBanner()

                RuleItem(
                    title = "1. Single Players (2, 3, 4) or 2 Teams (2v2)",
                    body = "Play solo with 2, 3, or 4 players around the board (4 Pawns each), or team up in 2v2 with 2 sets of 4 Pawns: Player 1 & Player 3 move Team 1's 4 Pawns and Player 2 & Player 4 move Team 2's 4 Pawns (alternating turns P1→P2→P3→P4). Each player must still roll their own 4 or 8 to start moving."
                )
                RuleItem(
                    title = "2. Initial Start & Re-Entry",
                    body = "All 4 Pawns start directly on Home (❌) and move on your initial 4 or 8. If captured on a non-safe cell, a Pawn re-enters Home with a 4 or an 8 (using 8 leaves the remaining 4 to move the same Pawn or any other valid Pawn)."
                )
                RuleItem(
                    title = "3. Shells, Seeds & Movement",
                    body = "Each player can pick their own Cowrie Shells or Tamarind Seeds! Count face-up shells/seeds (all face down = 8). Every Pawn moves 1 step per 1 count across all scores (1, 2, 3, 4, and 8)."
                )
                RuleItem(
                    title = "4. Path & Safe Houses (❌)",
                    body = "Move anti-clockwise around the outer ring up to the cell immediately left of your Home, then clockwise inside to the Center Goal. Friendly/teammate Pawns cannot share non-safe cells."
                )
                RuleItem(
                    title = "5. Flexible Score Order & Strict Turn Validity",
                    body = "Rolling 4, 8, or capturing grants a follow-up roll. You may play rolled scores in any order, and ALL scores in the turn must be validly playable or the entire turn reverts—this applies even to your last Pawn reaching Goal (reaching Goal with 4 or 8 leaves no Pawn for the follow-up score, invalidating the turn)."
                )
                RuleItem(
                    title = "6. Fair Solo Bot Mode",
                    body = "Tap Vs Bot on the table (or configure Bot seats in Setup) to play single-player. Bots use the exact same unbiased random shell/seed rolls and follow every rule with zero hidden advantages."
                )
                RuleItem(
                    title = "7. Medium Level (Carved Wood Board)",
                    body = "• Off-Board Start: All 4 pawns start outside the board like Ludo. Rolling 4 enters 2 pawns onto Home; rolling 8 enters all 4 pawns (re-entry after capture still requires 4 per pawn).\n• 4 Extra Inner Safe Houses: The 4 inner corner squares are also safe houses (9 safe squares total).\n• Capture Gate & Draw: You must capture at least 1 opponent pawn once to unlock inner-ring entry for all 4 of your pawns. Without a capture, only 1 pawn waits on the inner-entry cell (left of Home) and the remaining pawns line up one-by-one behind it. If no side captures and all pawns line up behind their gates, the match ends in a Draw."
                )
            }
        },
        confirmButton = {
            Button(onClick = onDismiss) {
                Text("Got It")
            }
        }
    )
}

@Composable
private fun RuleItem(title: String, body: String) {
    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Text(
            text = title,
            style = MaterialTheme.typography.titleSmall,
            color = MaterialTheme.colorScheme.primary,
            fontWeight = FontWeight.Bold
        )
        Text(
            text = body,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurface
        )
    }
}

@Composable
fun VictoryDialog(
    matchWinner: MatchWinner,
    matchMode: MatchMode,
    activePlayers: List<PlayerId>,
    statsByPlayer: Map<PlayerId, PlayerStats>,
    isOnlineMatch: Boolean,
    onlineSeatUids: Map<PlayerId, String>,
    localUserUid: String?,
    onRequestOnlineReplay: ((uid: String, name: String) -> Unit)? = null,
    onRateApp: (() -> Unit)? = null,
    onPlayAgain: () -> Unit,
    onOpenSetup: () -> Unit,
    onBackToOnlineLobby: () -> Unit,
    onCloseToHome: () -> Unit
) {
    val isDraw = matchWinner.isDraw
    val winnerColor = when {
        isDraw -> Color(0xFFB45309)
        matchWinner.winningPlayer != null -> paletteForSeat(matchWinner.winningPlayer, matchMode).main
        else -> CenterGoalGreen
    }

    AlertDialog(
        onDismissRequest = onCloseToHome,
        title = {
            Box(modifier = Modifier.fillMaxWidth()) {
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    if (isDraw) {
                        Surface(
                            shape = CircleShape,
                            color = winnerColor.copy(alpha = 0.16f),
                            modifier = Modifier.size(68.dp)
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    imageVector = Icons.Rounded.Balance,
                                    contentDescription = "Match drawn",
                                    tint = winnerColor,
                                    modifier = Modifier.size(36.dp)
                                )
                            }
                        }
                        Text(
                            text = "Match Drawn!",
                            style = MaterialTheme.typography.headlineMedium,
                            fontWeight = FontWeight.ExtraBold,
                            color = winnerColor
                        )
                    } else {
                        WinnerCelebrationStage(winnerColor = winnerColor)
                        Text(
                            text = "${matchWinner.displayTitle} Wins!",
                            style = MaterialTheme.typography.headlineMedium,
                            fontWeight = FontWeight.ExtraBold,
                            color = winnerColor
                        )
                    }
                }
                IconButton(
                    onClick = onCloseToHome,
                    colors = IconButtonDefaults.filledTonalIconButtonColors(
                        containerColor = MaterialTheme.colorScheme.surface.copy(alpha = 0.88f),
                        contentColor = MaterialTheme.colorScheme.onSurface
                    ),
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .size(48.dp)
                        .testTag("victory_close_button")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Close,
                        contentDescription = "Close match summary and return to home",
                        modifier = Modifier.size(22.dp)
                    )
                }
            }
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text(
                    text = when {
                        isDraw -> matchWinner.drawReason
                            ?: "No player captured an opponent pawn and all pawns reached their inner entry gates — the match ends in a Draw."
                        matchMode == MatchMode.TWO_TEAMS -> "All 4 Pawns of the winning team reached the Central Sanctuary!"
                        else -> "All 4 Pawns reached the Central Sanctuary!"
                    },
                    style = MaterialTheme.typography.bodyMedium
                )
                HorizontalDivider()
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f)
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(10.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        activePlayers.forEach { seat ->
                            val stats = statsByPlayer[seat]
                                ?: PlayerStats(seat, seat.defaultName, seat.seatTitle)
                            SummaryStatLine(stats, paletteForSeat(seat, matchMode).main)
                        }
                    }
                }

                if (isOnlineMatch && localUserUid != null && onRequestOnlineReplay != null) {
                    val opponents = onlineSeatUids.entries
                        .filter { (_, uid) -> uid.isNotBlank() && uid != localUserUid }
                    if (opponents.isNotEmpty()) {
                        Text(
                            text = "Request Replay (10s Confirmation)",
                            style = MaterialTheme.typography.labelLarge
                        )
                        opponents.forEach { (seat, uid) ->
                            val name = statsByPlayer[seat]?.displayName ?: seat.defaultName
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = name,
                                    style = MaterialTheme.typography.bodyMedium,
                                    fontWeight = FontWeight.SemiBold,
                                    modifier = Modifier.weight(1f)
                                )
                                OutlinedButton(
                                    onClick = { onRequestOnlineReplay(uid, name) },
                                    modifier = Modifier.testTag("victory_replay_button_$uid")
                                ) {
                                    Icon(Icons.Rounded.Replay, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Text(" Replay")
                                }
                            }
                        }
                    }
                }

                if (!isDraw && onRateApp != null) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.Center
                    ) {
                        TextButton(
                            onClick = onRateApp,
                            modifier = Modifier.testTag("victory_rate_app_button")
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.StarRate,
                                contentDescription = null,
                                tint = winnerColor,
                                modifier = Modifier.size(18.dp)
                            )
                            Text(
                                text = " ${stringResource(R.string.victory_rate_app)}",
                                color = winnerColor,
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = if (isOnlineMatch) onBackToOnlineLobby else onPlayAgain,
                colors = ButtonDefaults.buttonColors(containerColor = winnerColor, contentColor = Color.White),
                modifier = Modifier.testTag("play_again_button")
            ) {
                Text(if (isOnlineMatch) "Back to Online Hub" else "Play Again")
            }
        },
        dismissButton = {
            if (!isOnlineMatch) {
                OutlinedButton(onClick = onOpenSetup) {
                    Text("Match Setup")
                }
            }
        }
    )
}

@Composable
private fun SummaryStatLine(stats: PlayerStats, color: Color) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = stats.displayName,
            style = MaterialTheme.typography.labelLarge,
            color = color,
            fontWeight = FontWeight.Bold
        )
        Text(
            text = "${stats.captures} hits • ${stats.eightsRolled}×8 • ${stats.foursRolled}×4 • ${stats.totalRolls} rolls",
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}
