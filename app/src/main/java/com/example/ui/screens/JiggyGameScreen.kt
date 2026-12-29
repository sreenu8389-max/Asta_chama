package com.example.ui.screens

import android.content.Intent
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.MenuBook
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.Groups
import androidx.compose.material.icons.rounded.HourglassTop
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.PersonAdd
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.SmartToy
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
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
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.model.BoardCoord
import com.example.model.DiceMode
import com.example.model.GameLevel
import com.example.model.JiggyUiState
import com.example.model.MatchMode
import com.example.model.MatchSetupRequest
import com.example.model.OnlineMatchRoom
import com.example.model.OnlineMatchStatus
import com.example.model.PlayerId
import com.example.R
import com.example.model.paletteForSeat
import com.example.ui.components.Board3DView
import com.example.ui.components.DiceBowlView
import com.example.ui.components.FloatingEmojiOverlay
import com.example.ui.components.HistoryAndScoreContent
import com.example.ui.components.HistoryAndScoreModalSheet
import com.example.ui.components.LatestTurnStrip
import com.example.ui.components.MatchSetupDialog
import com.example.ui.components.OnlineMatchChatSheet
import com.example.ui.components.OnlineVoiceChatBar
import com.example.ui.components.PlayersMatchupHud
import com.example.ui.components.VictoryDialog
import com.example.ui.theme.CenterGoalGreen

@Composable
fun JiggyGameScreen(
    uiState: JiggyUiState,
    localUserUid: String?,
    existingFriendUids: Set<String>,
    onRollDice: () -> Unit,
    onSelectDiceMode: (DiceMode) -> Unit,
    onSelectPendingScore: (Int) -> Unit,
    onSelectRollChoice: (Int) -> Unit = {},
    onSelectHardBoardFinish: (com.example.model.HardBoardFinish) -> Unit = {},
    onBoardCellClick: (BoardCoord) -> Unit,
    onPieceClick: (String) -> Unit,
    onOpenSetup: (Boolean) -> Unit,
    onOpenRules: (Boolean) -> Unit,
    onOpenHistory: (Boolean) -> Unit,
    onStartNewMatch: (MatchSetupRequest) -> Unit,
    onSwitchMatchMode: (MatchMode) -> Unit,
    onSwitchGameLevel: (GameLevel) -> Unit = {},
    onToggleVsBot: () -> Unit = {},
    onResetMatch: () -> Unit,
    onSendInGameFriendRequest: (uid: String, name: String, activeMatchId: String) -> Unit = { _, _, _ -> },
    onRequestOnlineReplay: ((uid: String, name: String) -> Unit)? = null,
    onStartWaitingEarly: (matchId: String) -> Unit,
    onBackToOnlineLobby: () -> Unit,
    onCloseVictoryToHome: () -> Unit = onResetMatch,
    onSendEmoji: (String) -> Unit = {},
    onToggleMic: (Boolean) -> Unit = {},
    onToggleSpeaker: () -> Unit = {},
    onToggleLoudspeaker: () -> Unit = {},
    onOpenChat: (Boolean) -> Unit = {},
    onSendChatMessage: (String) -> Unit = {},
    onRateApp: (() -> Unit)? = null,
    onRespondTeammateBotOffer: (acceptBot: Boolean) -> Unit = {},
    onOpenHardLevelComingSoon: () -> Unit = {},
    onDismissHardLevelComingSoon: () -> Unit = {},
    onOpenPremium: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    if (uiState.isOnlineMatch) {
        BackHandler {
            onBackToOnlineLobby()
        }
    }

    val isPlayInProgress = uiState.turnCounter > 1 ||
        uiState.turnHistory.isNotEmpty() ||
        uiState.pendingScores.isNotEmpty() ||
        uiState.startedPlayers.isNotEmpty() ||
        uiState.isRolling ||
        (uiState.isOnlineMatch && uiState.onlineMatchStatus == OnlineMatchStatus.ACTIVE)

    val isOnlineMatchActive = uiState.isOnlineMatch &&
        uiState.onlineMatchStatus == OnlineMatchStatus.ACTIVE &&
        uiState.matchWinner == null

    var showSidePlayersPanel by remember { mutableStateOf(false) }
    var sentFriendRequestUids by remember(uiState.onlineMatchId) { mutableStateOf(emptySet<String>()) }

    val handleSendFriendRequest: (String, String, String) -> Unit = { uid, name, activeMatchId ->
        sentFriendRequestUids = sentFriendRequestUids + uid
        onSendInGameFriendRequest(uid, name, activeMatchId)
    }

    LaunchedEffect(isPlayInProgress) {
        if (!isPlayInProgress) {
            showSidePlayersPanel = false
        }
    }

    // In online matches, rotate the 5x5 board so the local player's coins start on their bottom side.
    val boardPerspectiveSeat = if (uiState.isOnlineMatch) uiState.localControlledSeat else null

    Box(modifier = modifier.fillMaxSize()) {
    BoxWithConstraints(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 6.dp, vertical = 2.dp)
    ) {
        val isWideLayout = maxWidth >= 720.dp

        if (isWideLayout) {
            Row(
                modifier = Modifier.fillMaxSize(),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = Modifier
                        .weight(1.22f)
                        .fillMaxHeight(),
                    contentAlignment = Alignment.Center
                ) {
                    Board3DView(
                        pieces = uiState.pieces,
                        activePlayers = uiState.activePlayers,
                        matchMode = uiState.matchMode,
                        gameLevel = uiState.gameLevel,
                        hardBoardFinish = uiState.hardBoardFinish,
                        innerUnlockedPlayers = uiState.innerUnlockedPlayers,
                        currentTurn = uiState.currentTurn,
                        legalMoves = uiState.legalMoves,
                        selectedPieceId = uiState.selectedPieceId,
                        boardStyle = uiState.boardStyle,
                        coinStyle = uiState.coinStyle,
                        perspectiveSeat = boardPerspectiveSeat,
                        activeMoveAnimation = uiState.activeMoveAnimation,
                        activeGoalCelebration = uiState.activeGoalCelebration,
                        onCellClick = onBoardCellClick,
                        onPieceClick = onPieceClick,
                        modifier = Modifier
                            .widthIn(max = 620.dp)
                            .padding(4.dp)
                    )
                    FloatingEmojiOverlay(
                        reactions = uiState.activeReactions,
                        matchMode = uiState.matchMode
                    )
                }

                Column(
                    modifier = Modifier
                        .weight(0.78f)
                        .fillMaxHeight()
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    AnimatedVisibility(
                        visible = !isPlayInProgress,
                        enter = fadeIn() + expandVertically(),
                        exit = fadeOut() + shrinkVertically()
                    ) {
                        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            TopHeaderBar(
                                matchMode = uiState.matchMode,
                                gameLevel = uiState.gameLevel,
                                isOnlineMatch = uiState.isOnlineMatch,
                                hasBots = uiState.botPlayers.isNotEmpty(),
                                onOpenRules = { onOpenRules(true) },
                                onOpenSetup = { onOpenSetup(true) }
                            )
                            if (!uiState.isOnlineMatch) {
                                LocalModeSelectorStrip(
                                    selectedLevel = uiState.gameLevel,
                                    selectedMode = uiState.matchMode,
                                    vsBotEnabled = uiState.botPlayers.isNotEmpty(),
                                    isPremiumSubscribed = uiState.isPremiumSubscribed,
                                    hardBoardFinish = uiState.hardBoardFinish,
                                    onSelectHardBoardFinish = onSelectHardBoardFinish,
                                    onSelectLevel = onSwitchGameLevel,
                                    onOpenHardLevelComingSoon = onOpenHardLevelComingSoon,
                                    onToggleVsBot = onToggleVsBot,
                                    onSelectMode = onSwitchMatchMode
                                )
                            } else if (uiState.gameLevel == GameLevel.HARD) {
                                HardBoardFinishToggleRow(
                                    selectedFinish = uiState.hardBoardFinish,
                                    onSelectFinish = onSelectHardBoardFinish
                                )
                            }
                        }
                    }

                    if (uiState.isOnlineMatch) {
                        OnlineMatchBanner(
                            uiState = uiState,
                            localUserUid = localUserUid,
                            existingFriendUids = existingFriendUids,
                            sentFriendRequestUids = sentFriendRequestUids,
                            onSendInGameFriendRequest = handleSendFriendRequest,
                            onStartWaitingEarly = onStartWaitingEarly,
                            onBackToOnlineLobby = onBackToOnlineLobby,
                            onToggleMic = onToggleMic,
                            onToggleSpeaker = onToggleSpeaker,
                            onToggleLoudspeaker = onToggleLoudspeaker,
                            onOpenChat = { onOpenChat(true) },
                            onOpenPremium = onOpenPremium
                        )
                    }

                    AnimatedVisibility(
                        visible = !isPlayInProgress,
                        enter = fadeIn() + expandVertically(),
                        exit = fadeOut() + shrinkVertically()
                    ) {
                        PlayersMatchupHud(
                            matchMode = uiState.matchMode,
                            gameLevel = uiState.gameLevel,
                            innerUnlockedPlayers = uiState.innerUnlockedPlayers,
                            activePlayers = uiState.activePlayers,
                            pieces = uiState.pieces,
                            currentTurn = uiState.currentTurn,
                            startedPlayers = uiState.startedPlayers,
                            legalMoves = uiState.legalMoves,
                            selectedPieceId = uiState.selectedPieceId,
                            statsByPlayer = uiState.statsByPlayer,
                            team1Name = uiState.team1Name,
                            team2Name = uiState.team2Name,
                            localControlledSeat = uiState.localControlledSeat,
                            botPlayers = if (uiState.isOnlineMatch) emptySet() else uiState.botPlayers,
                            coinStyle = uiState.coinStyle,
                            isOnlineMatchActive = isOnlineMatchActive,
                            onlineSeatUids = uiState.onlineSeatUids,
                            localUserUid = localUserUid,
                            existingFriendUids = existingFriendUids,
                            sentFriendRequestUids = sentFriendRequestUids,
                            onSendFriendRequest = uiState.onlineMatchId?.let { activeId ->
                                { uid, name -> handleSendFriendRequest(uid, name, activeId) }
                            },
                            onPieceClick = onPieceClick
                        )
                    }

                    StatusCalloutBar(
                        matchMode = uiState.matchMode,
                        currentTurn = uiState.currentTurn,
                        statusMessage = uiState.statusMessage,
                        captureBanner = uiState.highlightCaptureMessage,
                        invalidTurnBanner = uiState.highlightInvalidTurnMessage
                    )

                    val activeDiceChoiceSeat = if (uiState.isOnlineMatch) {
                        uiState.localControlledSeat ?: uiState.currentTurn
                    } else {
                        uiState.currentTurn
                    }
                    DiceBowlView(
                        matchMode = uiState.matchMode,
                        preferredDiceMode = uiState.diceModeFor(activeDiceChoiceSeat),
                        activeToolForTurn = uiState.activeToolForTurn,
                        faces = uiState.previewFaces,
                        currentRoll = uiState.currentRoll,
                        turnPhase = uiState.turnPhase,
                        pendingScores = uiState.pendingScores,
                        selectedScoreIndex = uiState.selectedScoreIndex,
                        playableScoreIndices = uiState.playableScoreIndices,
                        isRolling = uiState.isRolling,
                        currentTurn = uiState.currentTurn,
                        currentPlayerName = uiState.effectivePlayerName(uiState.currentTurn),
                        isLocalPlayersTurn = uiState.isLocalPlayersTurn,
                        isBotTurn = uiState.isBotTurn,
                        hasWinner = uiState.matchWinner != null,
                        boardStyle = uiState.boardStyle,
                        gameLevel = uiState.gameLevel,
                        hardBoardFinish = uiState.hardBoardFinish,
                        pendingRollChoiceOptions = uiState.pendingRollChoiceOptions,
                        onSelectRollChoice = onSelectRollChoice,
                        canChangeOwnTool = if (uiState.isOnlineMatch) {
                            uiState.localControlledSeat != null
                        } else {
                            uiState.isLocalPlayersTurn
                        },
                        onSelectDiceMode = onSelectDiceMode,
                        onSelectPendingScore = onSelectPendingScore,
                        onRollClick = onRollDice,
                        onSendEmoji = onSendEmoji
                    )

                    if (isPlayInProgress) {
                        PlayersCollapseBottomButton(
                            uiState = uiState,
                            onExpand = { showSidePlayersPanel = true }
                        )
                    }

                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = MaterialTheme.colorScheme.surface,
                        tonalElevation = 2.dp,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        HistoryAndScoreContent(
                            matchMode = uiState.matchMode,
                            activePlayers = uiState.activePlayers,
                            pieces = uiState.pieces,
                            statsByPlayer = uiState.statsByPlayer,
                            turnHistory = uiState.turnHistory,
                            gameLevel = uiState.gameLevel,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(220.dp)
                                .padding(10.dp)
                        )
                    }
                }
            }
        } else {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .widthIn(max = 560.dp)
                    .align(Alignment.Center)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(5.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                AnimatedVisibility(
                    visible = !isPlayInProgress,
                    enter = fadeIn() + expandVertically(),
                    exit = fadeOut() + shrinkVertically()
                ) {
                    Column(
                        verticalArrangement = Arrangement.spacedBy(4.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        TopHeaderBar(
                            matchMode = uiState.matchMode,
                            gameLevel = uiState.gameLevel,
                            isOnlineMatch = uiState.isOnlineMatch,
                            hasBots = uiState.botPlayers.isNotEmpty(),
                            onOpenRules = { onOpenRules(true) },
                            onOpenSetup = { onOpenSetup(true) }
                        )
                        if (!uiState.isOnlineMatch) {
                            LocalModeSelectorStrip(
                                selectedLevel = uiState.gameLevel,
                                selectedMode = uiState.matchMode,
                                vsBotEnabled = uiState.botPlayers.isNotEmpty(),
                                isPremiumSubscribed = uiState.isPremiumSubscribed,
                                hardBoardFinish = uiState.hardBoardFinish,
                                onSelectHardBoardFinish = onSelectHardBoardFinish,
                                onSelectLevel = onSwitchGameLevel,
                                onOpenHardLevelComingSoon = onOpenHardLevelComingSoon,
                                onToggleVsBot = onToggleVsBot,
                                onSelectMode = onSwitchMatchMode
                            )
                        } else if (uiState.gameLevel == GameLevel.HARD) {
                            HardBoardFinishToggleRow(
                                selectedFinish = uiState.hardBoardFinish,
                                onSelectFinish = onSelectHardBoardFinish
                            )
                        }
                    }
                }

                if (uiState.isOnlineMatch) {
                    OnlineMatchBanner(
                        uiState = uiState,
                        localUserUid = localUserUid,
                        existingFriendUids = existingFriendUids,
                        sentFriendRequestUids = sentFriendRequestUids,
                        onSendInGameFriendRequest = handleSendFriendRequest,
                        onStartWaitingEarly = onStartWaitingEarly,
                        onBackToOnlineLobby = onBackToOnlineLobby,
                        onToggleMic = onToggleMic,
                        onToggleSpeaker = onToggleSpeaker,
                        onToggleLoudspeaker = onToggleLoudspeaker,
                        onOpenChat = { onOpenChat(true) },
                        onOpenPremium = onOpenPremium
                    )
                }

                AnimatedVisibility(
                    visible = !isPlayInProgress,
                    enter = fadeIn() + expandVertically(),
                    exit = fadeOut() + shrinkVertically()
                ) {
                    PlayersMatchupHud(
                        matchMode = uiState.matchMode,
                        gameLevel = uiState.gameLevel,
                        innerUnlockedPlayers = uiState.innerUnlockedPlayers,
                        activePlayers = uiState.activePlayers,
                        pieces = uiState.pieces,
                        currentTurn = uiState.currentTurn,
                        startedPlayers = uiState.startedPlayers,
                        legalMoves = uiState.legalMoves,
                        selectedPieceId = uiState.selectedPieceId,
                        statsByPlayer = uiState.statsByPlayer,
                        team1Name = uiState.team1Name,
                        team2Name = uiState.team2Name,
                        localControlledSeat = uiState.localControlledSeat,
                        botPlayers = if (uiState.isOnlineMatch) emptySet() else uiState.botPlayers,
                        coinStyle = uiState.coinStyle,
                        isOnlineMatchActive = isOnlineMatchActive,
                        onlineSeatUids = uiState.onlineSeatUids,
                        localUserUid = localUserUid,
                        existingFriendUids = existingFriendUids,
                        sentFriendRequestUids = sentFriendRequestUids,
                        onSendFriendRequest = uiState.onlineMatchId?.let { activeId ->
                            { uid, name -> handleSendFriendRequest(uid, name, activeId) }
                        },
                        onPieceClick = onPieceClick
                    )
                }

                StatusCalloutBar(
                    matchMode = uiState.matchMode,
                    currentTurn = uiState.currentTurn,
                    statusMessage = uiState.statusMessage,
                    captureBanner = uiState.highlightCaptureMessage,
                    invalidTurnBanner = uiState.highlightInvalidTurnMessage
                )

                // Hero 3D Board at full width with all 4 brand cards built into the outer border
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .widthIn(max = 540.dp)
                        .padding(horizontal = 2.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Board3DView(
                        pieces = uiState.pieces,
                        activePlayers = uiState.activePlayers,
                        matchMode = uiState.matchMode,
                        gameLevel = uiState.gameLevel,
                        hardBoardFinish = uiState.hardBoardFinish,
                        innerUnlockedPlayers = uiState.innerUnlockedPlayers,
                        currentTurn = uiState.currentTurn,
                        legalMoves = uiState.legalMoves,
                        selectedPieceId = uiState.selectedPieceId,
                        boardStyle = uiState.boardStyle,
                        coinStyle = uiState.coinStyle,
                        perspectiveSeat = boardPerspectiveSeat,
                        activeMoveAnimation = uiState.activeMoveAnimation,
                        activeGoalCelebration = uiState.activeGoalCelebration,
                        onCellClick = onBoardCellClick,
                        onPieceClick = onPieceClick,
                        modifier = Modifier.fillMaxWidth()
                    )
                    FloatingEmojiOverlay(
                        reactions = uiState.activeReactions,
                        matchMode = uiState.matchMode
                    )
                }

                val compactDiceChoiceSeat = if (uiState.isOnlineMatch) {
                    uiState.localControlledSeat ?: uiState.currentTurn
                } else {
                    uiState.currentTurn
                }
                DiceBowlView(
                    matchMode = uiState.matchMode,
                    preferredDiceMode = uiState.diceModeFor(compactDiceChoiceSeat),
                    activeToolForTurn = uiState.activeToolForTurn,
                    faces = uiState.previewFaces,
                    currentRoll = uiState.currentRoll,
                    turnPhase = uiState.turnPhase,
                    pendingScores = uiState.pendingScores,
                    selectedScoreIndex = uiState.selectedScoreIndex,
                    playableScoreIndices = uiState.playableScoreIndices,
                    isRolling = uiState.isRolling,
                    currentTurn = uiState.currentTurn,
                    currentPlayerName = uiState.effectivePlayerName(uiState.currentTurn),
                    isLocalPlayersTurn = uiState.isLocalPlayersTurn,
                    isBotTurn = uiState.isBotTurn,
                    hasWinner = uiState.matchWinner != null,
                    boardStyle = uiState.boardStyle,
                    gameLevel = uiState.gameLevel,
                    hardBoardFinish = uiState.hardBoardFinish,
                    pendingRollChoiceOptions = uiState.pendingRollChoiceOptions,
                    onSelectRollChoice = onSelectRollChoice,
                    canChangeOwnTool = if (uiState.isOnlineMatch) {
                        uiState.localControlledSeat != null
                    } else {
                        uiState.isLocalPlayersTurn
                    },
                    onSelectDiceMode = onSelectDiceMode,
                    onSelectPendingScore = onSelectPendingScore,
                    onRollClick = onRollDice,
                    onSendEmoji = onSendEmoji
                )

                // Players collapsible button placed downside below the board & roll controls so it never overlaps any corner shell
                if (isPlayInProgress) {
                    PlayersCollapseBottomButton(
                        uiState = uiState,
                        onExpand = { showSidePlayersPanel = true }
                    )
                }

                if (uiState.turnHistory.isNotEmpty()) {
                    LatestTurnStrip(
                        matchMode = uiState.matchMode,
                        latestTurn = uiState.turnHistory.firstOrNull(),
                        totalTurns = uiState.turnHistory.size,
                        onOpenFullHistory = { onOpenHistory(true) }
                    )
                }

                Spacer(modifier = Modifier.height(2.dp))
            }
        }
    }

    if (uiState.showHistorySheet) {
        HistoryAndScoreModalSheet(
            matchMode = uiState.matchMode,
            activePlayers = uiState.activePlayers,
            pieces = uiState.pieces,
            statsByPlayer = uiState.statsByPlayer,
            turnHistory = uiState.turnHistory,
            gameLevel = uiState.gameLevel,
            onDismiss = { onOpenHistory(false) }
        )
    }

    if (uiState.isOnlineMatch && uiState.showChatSheet) {
        OnlineMatchChatSheet(
            messages = uiState.chatMessages,
            localUserUid = localUserUid,
            matchMode = uiState.matchMode,
            onSendMessage = onSendChatMessage,
            onDismiss = { onOpenChat(false) }
        )
    }

    if (uiState.showSetupDialog && !uiState.isOnlineMatch) {
        MatchSetupDialog(
            currentMode = uiState.matchMode,
            currentGameLevel = uiState.gameLevel,
            currentPlayerNames = uiState.playerNames,
            currentTeam1Name = uiState.team1Name,
            currentTeam2Name = uiState.team2Name,
            currentDiceMode = uiState.preferredDiceMode,
            currentDiceModeByPlayer = uiState.diceModeByPlayer,
            bonusTurnOnSpecial = uiState.bonusTurnOnSpecial,
            currentBotPlayers = uiState.botPlayers,
            isPremiumSubscribed = uiState.isPremiumSubscribed,
            onOpenHardLevelComingSoon = {
                onOpenSetup(false)
                onOpenHardLevelComingSoon()
            },
            onDismiss = { onOpenSetup(false) },
            onStartMatch = onStartNewMatch
        )
    }

    val botOfferSeat = uiState.pendingTeammateBotOfferSeat
    if (uiState.isOnlineMatch && botOfferSeat != null && uiState.matchWinner == null) {
        val departedName = uiState.playerName(botOfferSeat)
        AlertDialog(
            onDismissRequest = { /* Explicit choice required */ },
            title = {
                Text(
                    text = stringResource(R.string.disconnect_teammate_bot_title),
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold
                )
            },
            text = {
                Text(
                    text = stringResource(R.string.disconnect_teammate_bot_body, departedName),
                    style = MaterialTheme.typography.bodyMedium
                )
            },
            confirmButton = {
                Button(
                    onClick = { onRespondTeammateBotOffer(true) },
                    colors = ButtonDefaults.buttonColors(containerColor = CenterGoalGreen, contentColor = Color.White),
                    modifier = Modifier.testTag("teammate_bot_accept_button")
                ) {
                    Icon(Icons.Rounded.SmartToy, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text(stringResource(R.string.disconnect_teammate_bot_accept), fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                OutlinedButton(
                    onClick = { onRespondTeammateBotOffer(false) },
                    modifier = Modifier.testTag("teammate_bot_decline_button")
                ) {
                    Text(stringResource(R.string.disconnect_teammate_bot_decline))
                }
            },
            modifier = Modifier.testTag("teammate_bot_offer_dialog")
        )
    }

    val winner = uiState.matchWinner
    if (winner != null && uiState.activeMoveAnimation == null && uiState.activeGoalCelebration == null) {
        VictoryDialog(
            matchWinner = winner,
            matchMode = uiState.matchMode,
            activePlayers = uiState.activePlayers,
            statsByPlayer = uiState.statsByPlayer,
            isOnlineMatch = uiState.isOnlineMatch,
            onlineSeatUids = uiState.onlineSeatUids,
            localUserUid = localUserUid,
            onRequestOnlineReplay = onRequestOnlineReplay,
            onRateApp = onRateApp,
            onPlayAgain = onResetMatch,
            onOpenSetup = { onOpenSetup(true) },
            onBackToOnlineLobby = onBackToOnlineLobby,
            onCloseToHome = onCloseVictoryToHome
        )
    }

    // Slide-out right-side Players & Coins details drawer (triggered from downside button below board)
    if (isPlayInProgress) {
        // Scrim behind open side drawer
        AnimatedVisibility(
            visible = showSidePlayersPanel,
            enter = fadeIn(),
            exit = fadeOut()
        ) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color.Black.copy(alpha = 0.34f))
                    .clickable { showSidePlayersPanel = false }
            )
        }

        // Slide-out right-side Players & Coins details drawer
        AnimatedVisibility(
            visible = showSidePlayersPanel,
            enter = slideInHorizontally { it } + fadeIn(),
            exit = slideOutHorizontally { it } + fadeOut(),
            modifier = Modifier
                .align(Alignment.CenterEnd)
                .fillMaxHeight(0.86f)
        ) {
            Surface(
                shape = RoundedCornerShape(topStart = 20.dp, bottomStart = 20.dp),
                color = MaterialTheme.colorScheme.surface,
                tonalElevation = 8.dp,
                shadowElevation = 14.dp,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                modifier = Modifier
                    .widthIn(min = 260.dp, max = 330.dp)
                    .fillMaxWidth(0.86f)
                    .testTag("players_side_drawer")
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(horizontal = 10.dp, vertical = 8.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Groups,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(20.dp)
                            )
                            Text(
                                text = "Players & Coins",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold
                            )
                        }
                        IconButton(
                            onClick = { showSidePlayersPanel = false },
                            modifier = Modifier.testTag("players_side_close")
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.ChevronRight,
                                contentDescription = stringResource(R.string.players_panel_collapse)
                            )
                        }
                    }
                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .verticalScroll(rememberScrollState()),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        PlayersMatchupHud(
                            matchMode = uiState.matchMode,
                            gameLevel = uiState.gameLevel,
                            innerUnlockedPlayers = uiState.innerUnlockedPlayers,
                            activePlayers = uiState.activePlayers,
                            pieces = uiState.pieces,
                            currentTurn = uiState.currentTurn,
                            startedPlayers = uiState.startedPlayers,
                            legalMoves = uiState.legalMoves,
                            selectedPieceId = uiState.selectedPieceId,
                            statsByPlayer = uiState.statsByPlayer,
                            team1Name = uiState.team1Name,
                            team2Name = uiState.team2Name,
                            localControlledSeat = uiState.localControlledSeat,
                            botPlayers = if (uiState.isOnlineMatch) emptySet() else uiState.botPlayers,
                            coinStyle = uiState.coinStyle,
                            isOnlineMatchActive = isOnlineMatchActive,
                            onlineSeatUids = uiState.onlineSeatUids,
                            localUserUid = localUserUid,
                            existingFriendUids = existingFriendUids,
                            sentFriendRequestUids = sentFriendRequestUids,
                            onSendFriendRequest = uiState.onlineMatchId?.let { activeId ->
                                { uid, name -> handleSendFriendRequest(uid, name, activeId) }
                            },
                            onPieceClick = { pieceId ->
                                onPieceClick(pieceId)
                                showSidePlayersPanel = false
                            }
                        )
                    }
                }
            }
        }
    }
    }
}

@Composable
private fun PlayersCollapseBottomButton(
    uiState: JiggyUiState,
    onExpand: () -> Unit,
    modifier: Modifier = Modifier
) {
    val activeAccent = paletteForSeat(uiState.currentTurn, uiState.matchMode).main
    val expandCd = stringResource(R.string.players_panel_expand)
    val currentName = uiState.effectivePlayerName(uiState.currentTurn)

    Surface(
        onClick = onExpand,
        shape = RoundedCornerShape(14.dp),
        color = MaterialTheme.colorScheme.surface.copy(alpha = 0.96f),
        border = BorderStroke(1.2.dp, activeAccent.copy(alpha = 0.6f)),
        tonalElevation = 2.dp,
        shadowElevation = 2.dp,
        modifier = modifier
            .fillMaxWidth()
            .heightIn(min = 48.dp)
            .semantics { contentDescription = expandCd }
            .testTag("players_side_toggle")
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 8.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(
                    imageVector = Icons.Rounded.Groups,
                    contentDescription = null,
                    tint = activeAccent,
                    modifier = Modifier.size(20.dp)
                )
                Text(
                    text = "${stringResource(R.string.players_panel_label)} • $currentName",
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(5.dp)
            ) {
                uiState.activePlayers.forEach { seat ->
                    val isTurn = seat == uiState.currentTurn
                    val seatColor = paletteForSeat(seat, uiState.matchMode).main
                    Box(
                        modifier = Modifier
                            .size(if (isTurn) 9.dp else 6.dp)
                            .background(
                                color = if (isTurn) seatColor else seatColor.copy(alpha = 0.42f),
                                shape = CircleShape
                            )
                    )
                }
                Icon(
                    imageVector = Icons.Rounded.ChevronRight,
                    contentDescription = null,
                    tint = activeAccent,
                    modifier = Modifier.size(18.dp)
                )
            }
        }
    }
}

@Composable
private fun OnlineMatchBanner(
    uiState: JiggyUiState,
    localUserUid: String?,
    existingFriendUids: Set<String>,
    sentFriendRequestUids: Set<String>,
    onSendInGameFriendRequest: (uid: String, name: String, activeMatchId: String) -> Unit,
    onStartWaitingEarly: (matchId: String) -> Unit,
    onBackToOnlineLobby: () -> Unit,
    onToggleMic: (Boolean) -> Unit,
    onToggleSpeaker: () -> Unit,
    onToggleLoudspeaker: () -> Unit,
    onOpenChat: () -> Unit,
    onOpenPremium: () -> Unit
) {
    val context = LocalContext.current
    val matchId = uiState.onlineMatchId ?: return
    val inviteCode = uiState.inviteCode ?: ""
    val isWaiting = uiState.onlineMatchStatus == OnlineMatchStatus.WAITING
    val isActivelyPlaying = uiState.onlineMatchStatus == OnlineMatchStatus.ACTIVE && uiState.matchWinner == null
    val isHost = localUserUid != null && uiState.onlineHostUid == localUserUid
    val joinedCount = uiState.onlineSeatUids.size

    val nonFriendCoPlayers = if (isActivelyPlaying && localUserUid != null) {
        uiState.onlineSeatUids.entries.filter { (_, uid) ->
            uid.isNotBlank() && uid != localUserUid && uid !in existingFriendUids
        }
    } else emptyList()

    Surface(
        shape = RoundedCornerShape(12.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.35f)),
        tonalElevation = 1.dp,
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 5.dp),
            verticalArrangement = Arrangement.spacedBy(5.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    modifier = Modifier.weight(1f),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text(
                        text = if (isWaiting) {
                            "Waiting ($joinedCount/${uiState.onlineMaxPlayers}) • ${uiState.gameLevel.shortBadge} • $inviteCode"
                        } else {
                            "${uiState.gameLevel.shortBadge} • Room $inviteCode"
                        },
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.primary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    uiState.localControlledSeat?.let {
                        Text(
                            text = "• Your coins at bottom",
                            fontSize = 10.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }

                Row(
                    horizontalArrangement = Arrangement.spacedBy(2.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    if (isWaiting) {
                        OutlinedButton(
                            onClick = {
                                val shareText = OnlineMatchRoom.buildShareInviteMessage(
                                    matchId = matchId,
                                    inviteCode = inviteCode,
                                    gameLevel = uiState.gameLevel,
                                    matchMode = uiState.matchMode
                                )
                                val intent = Intent(Intent.ACTION_SEND).apply {
                                    type = "text/plain"
                                    putExtra(Intent.EXTRA_SUBJECT, "Join my Asta Chamma Match")
                                    putExtra(Intent.EXTRA_TEXT, shareText)
                                }
                                context.startActivity(Intent.createChooser(intent, "Share Asta Chamma Invite Link"))
                            },
                            contentPadding = PaddingValues(horizontal = 8.dp, vertical = 0.dp),
                            modifier = Modifier.height(30.dp)
                        ) {
                            Icon(Icons.Rounded.Share, contentDescription = "Share invite link", modifier = Modifier.size(13.dp))
                            Spacer(Modifier.width(3.dp))
                            Text("Share", fontSize = 10.5.sp)
                        }
                    }

                    TextButton(
                        onClick = onBackToOnlineLobby,
                        contentPadding = PaddingValues(horizontal = 6.dp, vertical = 0.dp),
                        modifier = Modifier.height(30.dp)
                    ) {
                        Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = null, modifier = Modifier.size(13.dp))
                        Spacer(Modifier.width(2.dp))
                        Text("Lobby", fontSize = 10.5.sp)
                    }
                }
            }

            if (isWaiting && isHost && joinedCount >= 2) {
                Button(
                    onClick = { onStartWaitingEarly(matchId) },
                    colors = ButtonDefaults.buttonColors(containerColor = CenterGoalGreen, contentColor = Color.White),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(36.dp)
                ) {
                    Icon(Icons.Rounded.PlayArrow, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("Start Match Now ($joinedCount Players)", fontSize = 12.sp, fontWeight = FontWeight.Bold)
                }
            }

            // Add Friend with prominent + Friend Request icon while playing with non-friends
            if (isActivelyPlaying && nonFriendCoPlayers.isNotEmpty()) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = Icons.Rounded.PersonAdd,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(15.dp)
                    )
                    Text(
                        text = "Add Friend:",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        fontWeight = FontWeight.Bold
                    )
                    nonFriendCoPlayers.forEach { (seat, uid) ->
                        val name = uiState.playerName(seat)
                        val isSent = uid in sentFriendRequestUids
                        val chipColor = if (isSent) CenterGoalGreen else MaterialTheme.colorScheme.primary
                        val addFriendCd = stringResource(R.string.online_add_friend_cd, name)
                        Box(
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .clip(RoundedCornerShape(999.dp))
                                .clickable(
                                    enabled = !isSent,
                                    role = Role.Button
                                ) { onSendInGameFriendRequest(uid, name, matchId) }
                                .semantics { contentDescription = addFriendCd }
                                .testTag("in_game_add_friend_$uid"),
                            contentAlignment = Alignment.Center
                        ) {
                            Surface(
                                shape = RoundedCornerShape(999.dp),
                                color = chipColor.copy(alpha = 0.13f),
                                border = BorderStroke(1.2.dp, chipColor.copy(alpha = 0.72f))
                            ) {
                                Row(
                                    modifier = Modifier
                                        .height(32.dp)
                                        .padding(horizontal = 9.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    Surface(
                                        shape = CircleShape,
                                        color = chipColor,
                                        modifier = Modifier.size(18.dp)
                                    ) {
                                        Box(contentAlignment = Alignment.Center) {
                                            Icon(
                                                imageVector = if (isSent) Icons.Rounded.Check else Icons.Rounded.Add,
                                                contentDescription = null,
                                                tint = Color.White,
                                                modifier = Modifier.size(13.dp)
                                            )
                                        }
                                    }
                                    Icon(
                                        imageVector = Icons.Rounded.PersonAdd,
                                        contentDescription = null,
                                        tint = chipColor,
                                        modifier = Modifier.size(14.dp)
                                    )
                                    Text(
                                        text = if (isSent) "$name • ${stringResource(R.string.online_add_friend_sent)}" else name,
                                        fontSize = 11.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = chipColor,
                                        maxLines = 1
                                    )
                                }
                            }
                        }
                    }
                }
            }

            if (isActivelyPlaying && uiState.disconnectCountdownSecondsBySeat.isNotEmpty()) {
                Column(
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("online_disconnect_countdown_banner")
                ) {
                    uiState.disconnectCountdownSecondsBySeat.entries.forEach { (seat, remainingSec) ->
                        val seatName = uiState.playerName(seat)
                        Surface(
                            color = Color(0xFFB45309).copy(alpha = 0.16f),
                            border = BorderStroke(1.dp, Color(0xFFD97706)),
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.HourglassTop,
                                    contentDescription = null,
                                    tint = Color(0xFFB45309),
                                    modifier = Modifier.size(16.dp)
                                )
                                Text(
                                    text = stringResource(R.string.disconnect_waiting_banner, seatName, remainingSec),
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = Color(0xFF92400E)
                                )
                            }
                        }
                    }
                }
            }

            OnlineVoiceChatBar(
                isMicMuted = uiState.isMicMuted,
                isSpeakerMuted = uiState.isSpeakerMuted,
                isLoudspeakerEnabled = uiState.isLoudspeakerEnabled,
                isPremiumSubscribed = uiState.isPremiumSubscribed,
                unreadChatCount = uiState.unreadChatCount,
                voiceParticipants = uiState.voiceParticipants,
                matchMode = uiState.matchMode,
                onToggleMic = onToggleMic,
                onToggleSpeaker = onToggleSpeaker,
                onToggleLoudspeaker = onToggleLoudspeaker,
                onOpenChat = onOpenChat,
                onOpenPremium = onOpenPremium
            )
        }
    }
}

@Composable
private fun LocalModeSelectorStrip(
    selectedLevel: GameLevel,
    selectedMode: MatchMode,
    vsBotEnabled: Boolean,
    isPremiumSubscribed: Boolean,
    hardBoardFinish: com.example.model.HardBoardFinish,
    onSelectHardBoardFinish: (com.example.model.HardBoardFinish) -> Unit,
    onSelectLevel: (GameLevel) -> Unit,
    onOpenHardLevelComingSoon: () -> Unit,
    onToggleVsBot: () -> Unit,
    onSelectMode: (MatchMode) -> Unit
) {
    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(2.dp)
    ) {
        // Level selector row: Easy, Medium (Carved Wood Board), Hard (Pedda Asta Chamma 9×9 • PRO)
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(5.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "Level:",
                style = MaterialTheme.typography.labelSmall,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            listOf(GameLevel.EASY, GameLevel.MEDIUM).forEach { level ->
                val selected = selectedLevel == level
                val activeColor = if (level == GameLevel.MEDIUM) Color(0xFFB45309) else CenterGoalGreen
                FilterChip(
                    selected = selected,
                    onClick = { onSelectLevel(level) },
                    label = {
                        Text(
                            text = if (level == GameLevel.MEDIUM) "Medium" else "Easy",
                            fontSize = 11.sp,
                            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    },
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = activeColor,
                        selectedLabelColor = Color.White
                    ),
                    modifier = Modifier
                        .weight(1f)
                        .testTag("level_selector_${level.name.lowercase()}")
                )
            }
            val hardSelected = selectedLevel == GameLevel.HARD
            FilterChip(
                selected = hardSelected,
                onClick = {
                    if (isPremiumSubscribed) onSelectLevel(GameLevel.HARD)
                    else onOpenHardLevelComingSoon()
                },
                leadingIcon = if (!isPremiumSubscribed) {
                    {
                        Icon(
                            imageVector = Icons.Rounded.Lock,
                            contentDescription = "Hard level Pedda Asta Chamma requires Premium",
                            tint = Color(0xFFB45309),
                            modifier = Modifier.size(13.dp)
                        )
                    }
                } else null,
                label = {
                    Text(
                        text = stringResource(R.string.hard_level_chip_label),
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                        color = if (hardSelected) Color.White else Color(0xFFB45309),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                },
                colors = FilterChipDefaults.filterChipColors(
                    selectedContainerColor = Color(0xFFB8860B),
                    selectedLabelColor = Color.White
                ),
                modifier = Modifier
                    .weight(1.18f)
                    .testTag("level_selector_hard")
            )
        }

        if (selectedLevel == GameLevel.HARD) {
            HardBoardFinishToggleRow(
                selectedFinish = hardBoardFinish,
                onSelectFinish = onSelectHardBoardFinish
            )
        }

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(5.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            FilterChip(
                selected = vsBotEnabled,
                onClick = onToggleVsBot,
                label = {
                    Text(
                        text = "Vs Bot",
                        fontSize = 11.5.sp,
                        fontWeight = if (vsBotEnabled) FontWeight.Bold else FontWeight.Medium,
                        maxLines = 1
                    )
                },
                leadingIcon = {
                    Icon(
                        imageVector = Icons.Rounded.SmartToy,
                        contentDescription = "Play single-player vs fair bot",
                        modifier = Modifier.size(14.dp)
                    )
                },
                colors = FilterChipDefaults.filterChipColors(
                    selectedContainerColor = CenterGoalGreen,
                    selectedLabelColor = Color.White,
                    selectedLeadingIconColor = Color.White
                ),
                modifier = Modifier.testTag("vs_bot_chip")
            )
            MatchMode.entries.forEach { mode ->
                val selected = selectedMode == mode
                FilterChip(
                    selected = selected,
                    onClick = { onSelectMode(mode) },
                    label = {
                        Text(
                            text = mode.title,
                            fontSize = 11.5.sp,
                            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                            maxLines = 1
                        )
                    },
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = MaterialTheme.colorScheme.primary,
                        selectedLabelColor = MaterialTheme.colorScheme.onPrimary
                    ),
                    modifier = Modifier.testTag("mode_chip_${mode.name.lowercase()}")
                )
            }
        }
    }
}

@Composable
private fun HardBoardFinishToggleRow(
    selectedFinish: com.example.model.HardBoardFinish,
    onSelectFinish: (com.example.model.HardBoardFinish) -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("hard_board_finish_toggle"),
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = "Finish:",
            style = MaterialTheme.typography.labelSmall,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        com.example.model.HardBoardFinish.entries.forEach { finish ->
            val selected = selectedFinish == finish
            val isGold = finish == com.example.model.HardBoardFinish.GOLD
            val activeBg = if (isGold) Color(0xFFB8860B) else Color(0xFF64748B)
            FilterChip(
                selected = selected,
                onClick = { onSelectFinish(finish) },
                label = {
                    Text(
                        text = if (isGold) "Gold Board" else "Silver Board",
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1
                    )
                },
                colors = FilterChipDefaults.filterChipColors(
                    selectedContainerColor = activeBg,
                    selectedLabelColor = Color.White
                ),
                modifier = Modifier
                    .weight(1f)
                    .heightIn(min = 48.dp)
                    .testTag("hard_finish_${finish.name.lowercase()}")
            )
        }
    }
}

@Composable
private fun TopHeaderBar(
    matchMode: MatchMode,
    gameLevel: GameLevel,
    isOnlineMatch: Boolean,
    hasBots: Boolean = false,
    onOpenRules: () -> Unit,
    onOpenSetup: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 2.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(1.dp)
        ) {
            Text(
                text = "ASTA CHAMMA",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.ExtraBold,
                color = MaterialTheme.colorScheme.primary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                val levelBadgeBg = when (gameLevel) {
                    GameLevel.HARD -> Color(0xFFB8860B)
                    GameLevel.MEDIUM -> Color(0xFFB45309)
                    GameLevel.EASY -> MaterialTheme.colorScheme.primaryContainer
                }
                val levelBadgeFg = if (gameLevel == GameLevel.EASY) MaterialTheme.colorScheme.onPrimaryContainer else Color.White
                Surface(
                    color = levelBadgeBg,
                    shape = RoundedCornerShape(999.dp),
                    onClick = if (!isOnlineMatch) onOpenSetup else ({}),
                    enabled = !isOnlineMatch
                ) {
                    Text(
                        text = gameLevel.shortBadge.uppercase(),
                        fontSize = 9.sp,
                        fontWeight = FontWeight.ExtraBold,
                        color = levelBadgeFg,
                        maxLines = 1,
                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 1.dp)
                    )
                }
                Surface(
                    color = MaterialTheme.colorScheme.tertiaryContainer,
                    shape = RoundedCornerShape(999.dp),
                    onClick = if (!isOnlineMatch) onOpenSetup else ({}),
                    enabled = !isOnlineMatch
                ) {
                    Text(
                        text = matchMode.shortBadge.uppercase(),
                        fontSize = 9.sp,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onTertiaryContainer,
                        maxLines = 1,
                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 1.dp)
                    )
                }
                if (!isOnlineMatch && hasBots) {
                    Surface(
                        color = CenterGoalGreen.copy(alpha = 0.16f),
                        shape = RoundedCornerShape(999.dp),
                        onClick = onOpenSetup
                    ) {
                        Text(
                            text = "BOT",
                            fontSize = 9.sp,
                            fontWeight = FontWeight.Bold,
                            color = CenterGoalGreen,
                            maxLines = 1,
                            modifier = Modifier.padding(horizontal = 5.dp, vertical = 1.dp)
                        )
                    }
                }
                if (isOnlineMatch) {
                    Surface(
                        color = CenterGoalGreen.copy(alpha = 0.16f),
                        shape = RoundedCornerShape(999.dp)
                    ) {
                        Text(
                            text = "ONLINE",
                            fontSize = 9.sp,
                            fontWeight = FontWeight.Bold,
                            color = CenterGoalGreen,
                            maxLines = 1,
                            modifier = Modifier.padding(horizontal = 5.dp, vertical = 1.dp)
                        )
                    }
                }
            }
        }

        FilledTonalButton(
            onClick = onOpenRules,
            colors = ButtonDefaults.filledTonalButtonColors(
                containerColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.14f),
                contentColor = MaterialTheme.colorScheme.primary
            ),
            shape = RoundedCornerShape(999.dp),
            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
            modifier = Modifier
                .heightIn(min = 40.dp)
                .testTag("rules_button")
        ) {
            Icon(
                imageVector = Icons.AutoMirrored.Rounded.MenuBook,
                contentDescription = "How to Play Asta Chamma Guide",
                modifier = Modifier.size(16.dp)
            )
            Spacer(Modifier.width(5.dp))
            Text(
                text = "Guide",
                fontSize = 11.5.sp,
                fontWeight = FontWeight.Bold,
                maxLines = 1
            )
        }
    }
}

@Composable
private fun StatusCalloutBar(
    matchMode: MatchMode,
    currentTurn: PlayerId,
    statusMessage: String,
    captureBanner: String?,
    invalidTurnBanner: String?
) {
    val accent = paletteForSeat(currentTurn, matchMode).main

    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(3.dp)
    ) {
        AnimatedVisibility(
            visible = invalidTurnBanner != null,
            enter = fadeIn(),
            exit = fadeOut()
        ) {
            if (invalidTurnBanner != null) {
                Surface(
                    color = Color(0xFFE65100),
                    shape = RoundedCornerShape(8.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = invalidTurnBanner,
                        color = Color.White,
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                    )
                }
            }
        }

        AnimatedVisibility(
            visible = captureBanner != null,
            enter = fadeIn(),
            exit = fadeOut()
        ) {
            if (captureBanner != null) {
                Surface(
                    color = Color(0xFFD32F2F),
                    shape = RoundedCornerShape(8.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = captureBanner,
                        color = Color.White,
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                    )
                }
            }
        }

        Surface(
            color = accent.copy(alpha = 0.10f),
            shape = RoundedCornerShape(8.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            Text(
                text = statusMessage,
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier
                    .padding(horizontal = 10.dp, vertical = 5.dp)
                    .testTag("status_message")
            )
        }
    }
}
