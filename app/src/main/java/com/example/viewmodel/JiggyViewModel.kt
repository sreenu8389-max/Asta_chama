package com.example.viewmodel

import android.content.Context
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.audio.OnlineVoiceChatManager
import com.example.audio.SoundEffectsEngine
import com.example.billing.PremiumBillingState
import com.example.data.OnlineRepository
import com.example.data.PlayerPreferencesRepository
import com.example.data.unwrapFirestoreError
import com.example.engine.JiggyBotAI
import com.example.engine.JiggyEngine
import com.example.guide.GuideLanguage
import com.example.model.ActiveEmojiReaction
import com.example.model.BoardCoord
import com.example.model.BoardMoveAnimation
import com.example.ui.components.CaptureWeaponType
import com.example.model.BoardStyle
import com.example.model.CapturedVictimAnim
import com.example.model.CoinStyle
import com.example.model.DiceMode
import com.example.model.GameLevel
import com.example.model.GameMilestone
import com.example.model.GamePiece
import com.example.model.HardBoardFinish
import com.example.model.JiggyAppTheme
import com.example.model.JiggyUiState
import com.example.model.LegalMove
import com.example.model.MatchMode
import com.example.model.MatchSetupRequest
import com.example.model.MatchWinner
import com.example.model.OnlineMatchRoom
import com.example.model.OnlineMatchStatus
import com.example.model.PieceType
import com.example.model.PlayerId
import com.example.model.PlayerStats
import com.example.model.PushpaGoalCelebration
import com.example.model.ResolvedDiceTool
import com.example.model.RollResult
import com.example.model.ThemeModePreference
import com.example.model.TurnHistoryEntry
import com.example.model.TurnPhase
import com.example.model.TurnSnapshot
import com.example.model.moveAnimKindForScore
import com.example.ui.components.PUSHPA_GOAL_CELEBRATION_MS
import com.example.ui.components.computeMoveAnimationTiming
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import java.util.UUID
import kotlin.random.Random

class JiggyViewModel(
    private val prefsRepository: PlayerPreferencesRepository? = null,
    private val onlineRepository: OnlineRepository? = null,
    private val soundEngine: SoundEffectsEngine = SoundEffectsEngine(),
    appContext: Context? = null
) : ViewModel() {

    private val voiceChatManager: OnlineVoiceChatManager? =
        onlineRepository?.let {
            OnlineVoiceChatManager(
                onlineRepository = it,
                appContext = appContext,
                onRecordingError = { message ->
                    _uiState.update { st ->
                        st.copy(isMicMuted = true, statusMessage = message)
                    }
                }
            )
        }

    private var rollJob: Job? = null
    private var botTurnJob: Job? = null
    private var moveAnimJob: Job? = null
    private var goalCelebrationJob: Job? = null
    private var milestoneJob: Job? = null
    private var onlineObserveJob: Job? = null
    private var reactionsObserveJob: Job? = null
    private var chatMessagesObserveJob: Job? = null
    private var voiceStatesObserveJob: Job? = null
    private var voicePacketsObserveJob: Job? = null
    private var heartbeatJob: Job? = null
    private var disconnectTickerJob: Job? = null
    private var lastObservedOnlineRoom: OnlineMatchRoom? = null
    private val timeoutResolveInFlight = mutableSetOf<PlayerId>()
    private var pendingRolls: List<RollResult> = emptyList()
    private data class HardKillCancelState(
        val attackerId: String,
        val attackerFromPathIndex: Int,
        val victimsBefore: List<com.example.model.GamePiece>,
        val unlockedInnerByThisKill: Boolean,
        val innerUnlockedBefore: Set<PlayerId>,
        val statsBefore: Map<PlayerId, PlayerStats>,
        val killedLabels: String
    )
    private var hardPendingKillCancel: HardKillCancelState? = null
    private var localHasInitializedPrefs = false
    private val seenRemoteReactionIds = LinkedHashSet<String>()
    private val seenChatMessageIds = LinkedHashSet<String>()
    private val recordedStatsMatchIds = LinkedHashSet<String>()
    private var reactionsSeededForMatch = false
    private var chatSeededForMatch = false
    @Volatile
    private var isAdShowing: Boolean = false
    @Volatile
    private var isDecisionPopupShowing: Boolean = false

    private val _milestoneEvents = MutableSharedFlow<GameMilestone>(extraBufferCapacity = 4)
    val milestoneEvents: SharedFlow<GameMilestone> = _milestoneEvents.asSharedFlow()

    private val _uiState = MutableStateFlow(createInitialState())
    val uiState: StateFlow<JiggyUiState> = _uiState.asStateFlow()

    fun setAdShowing(showing: Boolean) {
        isAdShowing = showing
        if (showing) {
            soundEngine.stopWinnerMusic()
        }
    }

    fun setDecisionPopupShowing(showing: Boolean) {
        isDecisionPopupShowing = showing
    }

    private fun scheduleMilestone(milestone: GameMilestone, delayMs: Long) {
        milestoneJob?.cancel()
        milestoneJob = viewModelScope.launch {
            if (delayMs > 0L) delay(delayMs)
            _milestoneEvents.tryEmit(milestone)
        }
    }

    init {
        if (prefsRepository != null) {
            viewModelScope.launch {
                val remembered = prefsRepository.preferencesFlow.first()
                soundEngine.isSoundEnabled = remembered.soundEnabled
                val guideLang = enumValues<GuideLanguage>()
                    .firstOrNull { it.name == remembered.preferredGuideLanguage } ?: GuideLanguage.ENGLISH
                val isPremium = _uiState.value.isPremiumSubscribed ||
                    remembered.isPremiumSubscribed ||
                    PremiumBillingState.isNewYearLaunchPromoActive()
                val safeBoardStyle = if (remembered.boardStyle.isPremium && !isPremium) {
                    BoardStyle.GREEN_MARBLE_BRASS
                } else {
                    remembered.boardStyle
                }
                val safeCoinStyle = if (remembered.coinStyle.isPremium && !isPremium) {
                    CoinStyle.LACQUERED_CROWN
                } else {
                    remembered.coinStyle
                }
                val safeGameLevel = if (remembered.lastGameLevel == GameLevel.HARD && !isPremium) {
                    GameLevel.EASY
                } else {
                    remembered.lastGameLevel
                }
                if (!localHasInitializedPrefs && !_uiState.value.isOnlineMatch) {
                    localHasInitializedPrefs = true
                    _uiState.value = createInitialState(
                        matchMode = remembered.lastMatchMode,
                        gameLevel = safeGameLevel,
                        playerNames = remembered.playerNames,
                        team1Name = remembered.team1Name,
                        team2Name = remembered.team2Name,
                        diceMode = remembered.lastDiceMode,
                        diceModeByPlayer = remembered.diceModeByPlayer,
                        bonusTurnOnSpecial = remembered.bonusTurnOnSpecial,
                        botPlayers = remembered.botPlayers,
                        soundEnabled = remembered.soundEnabled,
                        preferredGuideLanguage = guideLang,
                        appTheme = remembered.appTheme,
                        themeMode = remembered.themeMode,
                        boardStyle = safeBoardStyle,
                        coinStyle = safeCoinStyle,
                        hardBoardFinish = remembered.hardBoardFinish,
                        isPremiumSubscribed = isPremium
                    )
                } else {
                    _uiState.update {
                        it.copy(
                            soundEnabled = remembered.soundEnabled,
                            preferredGuideLanguage = guideLang,
                            appTheme = remembered.appTheme,
                            themeMode = remembered.themeMode,
                            boardStyle = safeBoardStyle,
                            coinStyle = safeCoinStyle,
                            hardBoardFinish = remembered.hardBoardFinish,
                            isPremiumSubscribed = isPremium
                        )
                    }
                }
            }
        }
    }

    private fun createInitialState(
        matchMode: MatchMode = MatchMode.TWO_PLAYERS,
        gameLevel: GameLevel = GameLevel.EASY,
        playerNames: Map<PlayerId, String> = mapOf(
            PlayerId.ONE to "Player 1",
            PlayerId.TWO to "Player 2",
            PlayerId.THREE to "Player 3",
            PlayerId.FOUR to "Player 4"
        ),
        team1Name: String = "Team Surya",
        team2Name: String = "Team Chandra",
        diceMode: DiceMode = DiceMode.COWRIE_SHELLS,
        diceModeByPlayer: Map<PlayerId, DiceMode> = emptyMap(),
        bonusTurnOnSpecial: Boolean = true,
        botPlayers: Set<PlayerId> = emptySet(),
        soundEnabled: Boolean = true,
        preferredGuideLanguage: GuideLanguage = GuideLanguage.ENGLISH,
        appTheme: JiggyAppTheme = JiggyAppTheme.EMERALD_PALACE,
        themeMode: ThemeModePreference = ThemeModePreference.SYSTEM,
        boardStyle: BoardStyle = BoardStyle.GREEN_MARBLE_BRASS,
        coinStyle: CoinStyle = CoinStyle.LACQUERED_CROWN,
        hardBoardFinish: HardBoardFinish = HardBoardFinish.GOLD,
        isPremiumSubscribed: Boolean = PremiumBillingState.isNewYearLaunchPromoActive()
    ): JiggyUiState {
        pendingRolls = emptyList()
        val activePlayers = JiggyEngine.activePlayersFor(matchMode)
        val sanitizedBots = (botPlayers intersect activePlayers.toSet()) - PlayerId.ONE
        val resolvedDiceByPlayer = PlayerId.entries.associateWith { seat ->
            diceModeByPlayer[seat] ?: diceMode
        }
        val firstSeat = activePlayers.first()
        val initialTool = resolveToolForTurn(resolvedDiceByPlayer[firstSeat] ?: diceMode)
        val statsMap = activePlayers.associateWith { seat ->
            val rawName = playerNames[seat] ?: seat.defaultName
            val name = if (seat in sanitizedBots && rawName == seat.defaultName) {
                if (matchMode == MatchMode.TWO_PLAYERS) "Asta Chamma Bot" else "Bot ${seat.homeLabel}"
            } else {
                rawName
            }
            val sub = if (matchMode == MatchMode.TWO_TEAMS) {
                val teamLabel = if (JiggyEngine.teamOf(seat, matchMode) == 1) team1Name else team2Name
                "$teamLabel • ${seat.homeLabel}"
            } else {
                seat.seatTitle
            }
            PlayerStats(seat, name, sub)
        }
        val firstName = playerNames[PlayerId.ONE] ?: "Player 1"
        val toolLabel = if (initialTool == ResolvedDiceTool.COWRIE_SHELLS) "cowrie shells" else "tamarind seeds"
        val openingStatus = when (gameLevel) {
            GameLevel.HARD -> "$firstName's turn — Roll 8 $toolLabel (Direct Home · 4/6/8/11/16 bonus · 7 no kill)"
            GameLevel.MEDIUM -> "$firstName's turn — Roll $toolLabel (4 enters 2 pawns · 8 enters all 4)"
            GameLevel.EASY -> "$firstName's turn — Roll $toolLabel (need initial 4 or 8 to start)"
        }
        return JiggyUiState(
            matchMode = matchMode,
            gameLevel = gameLevel,
            activePlayers = activePlayers,
            playerNames = playerNames,
            team1Name = team1Name,
            team2Name = team2Name,
            preferredDiceMode = resolvedDiceByPlayer[firstSeat] ?: diceMode,
            diceModeByPlayer = resolvedDiceByPlayer,
            bonusTurnOnSpecial = bonusTurnOnSpecial,
            pieces = JiggyEngine.createInitialPieces(matchMode, gameLevel),
            startedPlayers = emptySet(),
            innerUnlockedPlayers = emptySet(),
            currentTurn = firstSeat,
            turnPhase = TurnPhase.ROLLING,
            turnCounter = 1,
            pendingScores = emptyList(),
            selectedScoreIndex = 0,
            pendingCaptureBonusRolls = 0,
            turnHadBonusTrigger = false,
            turnSnapshot = null,
            activeToolForTurn = initialTool,
            previewFaces = JiggyEngine.createIdleFaces(initialTool, gameLevel),
            statsByPlayer = statsMap,
            botPlayers = sanitizedBots,
            statusMessage = openingStatus,
            soundEnabled = soundEnabled,
            preferredGuideLanguage = preferredGuideLanguage,
            appTheme = appTheme,
            themeMode = themeMode,
            boardStyle = boardStyle,
            coinStyle = coinStyle,
            hardBoardFinish = hardBoardFinish,
            pendingRollChoiceOptions = emptyList(),
            isPremiumSubscribed = isPremiumSubscribed
        )
    }

    fun bindOnlineMatch(matchId: String, localUid: String) {
        val repo = onlineRepository ?: return
        onlineObserveJob?.cancel()
        reactionsObserveJob?.cancel()
        chatMessagesObserveJob?.cancel()
        voiceStatesObserveJob?.cancel()
        voicePacketsObserveJob?.cancel()
        heartbeatJob?.cancel()
        disconnectTickerJob?.cancel()
        rollJob?.cancel()
        botTurnJob?.cancel()
        moveAnimJob?.cancel()
        goalCelebrationJob?.cancel()
        milestoneJob?.cancel()
        pendingRolls = emptyList()
        seenRemoteReactionIds.clear()
        seenChatMessageIds.clear()
        timeoutResolveInFlight.clear()
        lastObservedOnlineRoom = null
        reactionsSeededForMatch = false
        chatSeededForMatch = false
        voiceChatManager?.unbind()
        _uiState.update {
            it.copy(
                isMicMuted = true,
                chatMessages = emptyList(),
                unreadChatCount = 0,
                showChatSheet = false
            )
        }

        onlineObserveJob = viewModelScope.launch {
            repo.observeMatch(matchId)
                .catch { error ->
                    val unwrapped = unwrapFirestoreError(error)
                    _uiState.update {
                        it.copy(statusMessage = unwrapped.message ?: "Lost sync with online match")
                    }
                }
                .collect { room ->
                    if (room == null) return@collect
                    lastObservedOnlineRoom = room
                    applyOnlineRoomToUi(room, localUid)
                }
        }

        // Send periodic heartbeats (every 12s) and clear own disconnect flag when returning
        heartbeatJob = viewModelScope.launch {
            while (isActive) {
                val room = lastObservedOnlineRoom
                val mySeat = room?.seatForUid(localUid)
                if (room != null &&
                    room.id == matchId &&
                    room.status == OnlineMatchStatus.ACTIVE &&
                    mySeat != null &&
                    mySeat !in room.abandonedSeats
                ) {
                    repo.sendMatchHeartbeat(matchId, mySeat, clearOwnDisconnect = true)
                }
                delay(ONLINE_HEARTBEAT_INTERVAL_MS)
            }
        }

        // 1-second countdown ticker for disconnected players + stale heartbeat detection + 60s resolution
        disconnectTickerJob = viewModelScope.launch {
            while (isActive) {
                delay(1_000L)
                val room = lastObservedOnlineRoom ?: continue
                if (room.id != matchId || room.status != OnlineMatchStatus.ACTIVE) {
                    _uiState.update {
                        if (it.disconnectCountdownSecondsBySeat.isNotEmpty() || it.pendingTeammateBotOfferSeat != null) {
                            it.copy(disconnectCountdownSecondsBySeat = emptyMap(), pendingTeammateBotOfferSeat = null)
                        } else it
                    }
                    continue
                }
                val nowMs = System.currentTimeMillis()
                val mySeat = room.seatForUid(localUid)

                // Detect peers who dropped silently (app force-closed / network lost) via stale heartbeat
                if (mySeat != null && mySeat !in room.abandonedSeats && mySeat !in room.disconnectedSeats) {
                    for ((seat, lastBeat) in room.seatHeartbeats) {
                        if (seat == mySeat ||
                            seat in room.abandonedSeats ||
                            seat in room.botControlledSeats ||
                            seat in room.disconnectedSeats
                        ) continue
                        if (nowMs - lastBeat >= STALE_HEARTBEAT_THRESHOLD_MS) {
                            repo.markSeatDisconnected(matchId, seat, disconnectedAtMs = nowMs)
                        }
                    }
                }

                // Compute live 60s countdowns & trigger 60s resolution / 2x2 teammate bot offer
                val countdowns = mutableMapOf<PlayerId, Int>()
                var offerSeatForLocal: PlayerId? = null
                for ((seat, discAt) in room.disconnectedSeats) {
                    if (seat in room.abandonedSeats || seat in room.botControlledSeats) continue
                    val elapsedMs = (nowMs - discAt).coerceAtLeast(0L)
                    val remainingSec = ((DISCONNECT_GRACE_PERIOD_MS - elapsedMs + 999L) / 1000L).toInt().coerceAtLeast(0)
                    countdowns[seat] = remainingSec

                    if (elapsedMs >= DISCONNECT_GRACE_PERIOD_MS) {
                        if (room.matchMode == MatchMode.TWO_TEAMS) {
                            val teammate = JiggyEngine.teammateOf(seat, room.matchMode)
                            val teammateGone = teammate == null ||
                                teammate in room.abandonedSeats ||
                                (room.disconnectedSeats[teammate]?.let { nowMs - it >= DISCONNECT_GRACE_PERIOD_MS } == true)
                            if (teammateGone) {
                                if (timeoutResolveInFlight.add(seat)) {
                                    viewModelScope.launch {
                                        try {
                                            repo.resolveTimedOutDisconnectedSeat(matchId, seat, DISCONNECT_GRACE_PERIOD_MS)
                                        } finally {
                                            timeoutResolveInFlight.remove(seat)
                                        }
                                    }
                                }
                            } else if (mySeat == teammate) {
                                offerSeatForLocal = seat
                            }
                        } else {
                            if (timeoutResolveInFlight.add(seat)) {
                                viewModelScope.launch {
                                    try {
                                        repo.resolveTimedOutDisconnectedSeat(matchId, seat, DISCONNECT_GRACE_PERIOD_MS)
                                    } finally {
                                        timeoutResolveInFlight.remove(seat)
                                    }
                                }
                            }
                        }
                    }
                }

                _uiState.update {
                    it.copy(
                        disconnectCountdownSecondsBySeat = countdowns,
                        pendingTeammateBotOfferSeat = offerSeatForLocal
                    )
                }
            }
        }

        reactionsObserveJob = viewModelScope.launch {
            repo.observeReactions(matchId).collect { list ->
                if (!reactionsSeededForMatch) {
                    reactionsSeededForMatch = true
                    val now = System.currentTimeMillis()
                    list.forEach { r ->
                        val ageMs = now - (r.createdAt?.toDate()?.time ?: 0L)
                        if (ageMs > 5_000L) {
                            seenRemoteReactionIds.add(r.id)
                        }
                    }
                }
                list.forEach { reaction ->
                    if (reaction.id.isNotBlank() && seenRemoteReactionIds.add(reaction.id)) {
                        if (reaction.senderUid != localUid) {
                            soundEngine.playEmojiPop()
                        }
                        emitFloatingReaction(
                            senderSeat = reaction.resolvedSeat(),
                            senderName = reaction.senderName,
                            emoji = reaction.emoji,
                            id = reaction.id
                        )
                    }
                }
            }
        }

        chatMessagesObserveJob = viewModelScope.launch {
            repo.observeChatMessages(matchId).collect { list ->
                if (!chatSeededForMatch) {
                    chatSeededForMatch = true
                    list.forEach { msg ->
                        if (msg.id.isNotBlank()) seenChatMessageIds.add(msg.id)
                    }
                    _uiState.update { it.copy(chatMessages = list) }
                } else {
                    var newlyAddedFromOthers = 0
                    list.forEach { msg ->
                        if (msg.id.isNotBlank() && seenChatMessageIds.add(msg.id) && msg.senderUid != localUid) {
                            newlyAddedFromOthers++
                        }
                    }
                    _uiState.update { st ->
                        val nextUnread = if (st.showChatSheet) 0 else st.unreadChatCount + newlyAddedFromOthers
                        st.copy(chatMessages = list, unreadChatCount = nextUnread)
                    }
                }
            }
        }

        voiceStatesObserveJob = viewModelScope.launch {
            repo.observeVoiceStates(matchId).collect { states ->
                _uiState.update { it.copy(voiceParticipants = states) }
            }
        }

        voicePacketsObserveJob = viewModelScope.launch {
            repo.observeVoicePackets(matchId).collect { packets ->
                if (_uiState.value.isPremiumSubscribed) {
                    voiceChatManager?.onIncomingPackets(packets, localUid)
                }
            }
        }
    }

    fun onAppBackgroundedDuringOnlineMatch() {
        voiceChatManager?.onAppBackgrounded()
        if (!_uiState.value.isMicMuted) {
            _uiState.update { it.copy(isMicMuted = true) }
        }
        val state = _uiState.value
        val matchId = state.onlineMatchId ?: return
        val seat = state.localControlledSeat ?: return
        if (!state.isOnlineMatch || state.onlineMatchStatus != OnlineMatchStatus.ACTIVE || state.matchWinner != null) return
        if (seat in state.onlineAbandonedSeats) return
        viewModelScope.launch {
            onlineRepository?.markSeatDisconnected(matchId, seat)
        }
    }

    fun onAppForegroundedDuringOnlineMatch() {
        val state = _uiState.value
        val matchId = state.onlineMatchId ?: return
        val seat = state.localControlledSeat ?: return
        if (!state.isOnlineMatch || state.onlineMatchStatus != OnlineMatchStatus.ACTIVE || state.matchWinner != null) return
        if (seat in state.onlineAbandonedSeats) return
        viewModelScope.launch {
            onlineRepository?.sendMatchHeartbeat(matchId, seat, clearOwnDisconnect = true)
        }
    }

    fun leaveActiveOnlineMatchWithGracePeriod() {
        val state = _uiState.value
        val matchId = state.onlineMatchId
        val seat = state.localControlledSeat
        if (state.isOnlineMatch &&
            state.onlineMatchStatus == OnlineMatchStatus.ACTIVE &&
            state.matchWinner == null &&
            !matchId.isNullOrBlank() &&
            seat != null &&
            seat !in state.onlineAbandonedSeats
        ) {
            viewModelScope.launch {
                onlineRepository?.markSeatDisconnected(matchId, seat)
            }
        }
        leaveOnlineMatchBoard()
    }

    fun respondToTeammateBotOffer(acceptBot: Boolean) {
        val state = _uiState.value
        val matchId = state.onlineMatchId ?: return
        val departedSeat = state.pendingTeammateBotOfferSeat ?: return
        _uiState.update { it.copy(pendingTeammateBotOfferSeat = null) }
        viewModelScope.launch {
            onlineRepository?.respondToTeammateBotOffer(
                matchId = matchId,
                departedSeat = departedSeat,
                acceptBot = acceptBot
            )
        }
    }

    fun leaveOnlineMatchBoard() {
        onlineObserveJob?.cancel()
        onlineObserveJob = null
        reactionsObserveJob?.cancel()
        reactionsObserveJob = null
        chatMessagesObserveJob?.cancel()
        chatMessagesObserveJob = null
        voiceStatesObserveJob?.cancel()
        voiceStatesObserveJob = null
        voicePacketsObserveJob?.cancel()
        voicePacketsObserveJob = null
        heartbeatJob?.cancel()
        heartbeatJob = null
        disconnectTickerJob?.cancel()
        disconnectTickerJob = null
        lastObservedOnlineRoom = null
        timeoutResolveInFlight.clear()
        voiceChatManager?.unbind()
        soundEngine.stopWinnerMusic()
        rollJob?.cancel()
        botTurnJob?.cancel()
        moveAnimJob?.cancel()
        goalCelebrationJob?.cancel()
        milestoneJob?.cancel()
        pendingRolls = emptyList()
        viewModelScope.launch {
            val remembered = prefsRepository?.preferencesFlow?.first()
            val currentPremium = _uiState.value.isPremiumSubscribed ||
                (remembered?.isPremiumSubscribed == true) ||
                PremiumBillingState.isNewYearLaunchPromoActive()
            if (remembered != null) {
                soundEngine.isSoundEnabled = remembered.soundEnabled
                val guideLang = enumValues<GuideLanguage>()
                    .firstOrNull { it.name == remembered.preferredGuideLanguage } ?: GuideLanguage.ENGLISH
                val safeBoard = if (remembered.boardStyle.isPremium && !currentPremium) BoardStyle.GREEN_MARBLE_BRASS else remembered.boardStyle
                val safeCoin = if (remembered.coinStyle.isPremium && !currentPremium) CoinStyle.LACQUERED_CROWN else remembered.coinStyle
                val safeLevel = if (remembered.lastGameLevel == GameLevel.HARD && !currentPremium) GameLevel.EASY else remembered.lastGameLevel
                _uiState.value = createInitialState(
                    matchMode = remembered.lastMatchMode,
                    gameLevel = safeLevel,
                    playerNames = remembered.playerNames,
                    team1Name = remembered.team1Name,
                    team2Name = remembered.team2Name,
                    diceMode = remembered.lastDiceMode,
                    diceModeByPlayer = remembered.diceModeByPlayer,
                    bonusTurnOnSpecial = remembered.bonusTurnOnSpecial,
                    botPlayers = remembered.botPlayers,
                    soundEnabled = remembered.soundEnabled,
                    preferredGuideLanguage = guideLang,
                    appTheme = remembered.appTheme,
                    themeMode = remembered.themeMode,
                    boardStyle = safeBoard,
                    coinStyle = safeCoin,
                    hardBoardFinish = remembered.hardBoardFinish,
                    isPremiumSubscribed = currentPremium
                )
            } else {
                val cur = _uiState.value
                _uiState.value = createInitialState(
                    gameLevel = if (cur.gameLevel == GameLevel.HARD && !currentPremium) GameLevel.EASY else cur.gameLevel,
                    soundEnabled = cur.soundEnabled,
                    preferredGuideLanguage = cur.preferredGuideLanguage,
                    appTheme = cur.appTheme,
                    themeMode = cur.themeMode,
                    boardStyle = cur.boardStyle,
                    coinStyle = cur.coinStyle,
                    hardBoardFinish = cur.hardBoardFinish,
                    isPremiumSubscribed = currentPremium
                )
            }
        }
    }

    private fun applyOnlineRoomToUi(room: OnlineMatchRoom, localUid: String) {
        val prevState = _uiState.value
        val activePlayers = JiggyEngine.activePlayersFor(room.matchMode)
        val localSeat = room.seatForUid(localUid)
        val currentRollObj = if (room.lastRollScore > 0) {
            RollResult(
                tool = room.lastRollTool,
                faces = JiggyEngine.facesFromBoolList(room.lastRollTool, room.lastRollFacesUp),
                score = room.lastRollScore,
                allSameSide = JiggyEngine.isBonusScore(room.lastRollScore, room.gameLevel)
            )
        } else null

        val winner = when {
            room.winnerId == "DRAW" -> MatchWinner(
                winningTeam = null,
                winningPlayer = null,
                displayTitle = room.winnerName ?: "Match Drawn",
                isDraw = true,
                drawReason = "All pawns lined up behind their inner-square entry gates with zero captures, blocking inner entry for every side."
            )
            room.winnerId == "TEAM_1" -> MatchWinner(1, PlayerId.ONE, room.winnerName ?: room.team1Name)
            room.winnerId == "TEAM_2" -> MatchWinner(2, PlayerId.TWO, room.winnerName ?: room.team2Name)
            room.winnerId != null -> {
                val seat = enumValues<PlayerId>().firstOrNull { it.name == room.winnerId }
                seat?.let { MatchWinner(null, it, room.winnerName ?: (room.seatNames[it] ?: it.defaultName)) }
            }
            else -> null
        }

        val isMyMovingTurn = localSeat == room.currentTurn && room.turnPhase == TurnPhase.MOVING && room.status == OnlineMatchStatus.ACTIVE
        val safeSelectedIdx = room.selectedScoreIndex.coerceIn(0, (room.pendingScores.size - 1).coerceAtLeast(0))
        val currentOwner = JiggyEngine.controlledPieceOwner(room.currentTurn, room.matchMode)
        val currentHasUnlockedInner = (room.gameLevel != GameLevel.MEDIUM && room.gameLevel != GameLevel.HARD) ||
            currentOwner in room.innerUnlockedSeats
        val playableIndices = if (isMyMovingTurn && room.pendingScores.isNotEmpty()) {
            JiggyEngine.computePlayableScoreIndices(
                pieces = room.pieces,
                currentTurn = room.currentTurn,
                remainingScores = room.pendingScores,
                playerHasStarted = room.currentTurn in room.startedSeats,
                matchMode = room.matchMode,
                gameLevel = room.gameLevel,
                hasUnlockedInner = currentHasUnlockedInner
            )
        } else emptySet()
        val effectiveSelectedIdx = if (safeSelectedIdx in playableIndices) {
            safeSelectedIdx
        } else {
            playableIndices.firstOrNull() ?: safeSelectedIdx
        }
        val legalMoves = if (isMyMovingTurn && room.pendingScores.isNotEmpty()) {
            JiggyEngine.computeValidatedMovesForScore(
                pieces = room.pieces,
                currentTurn = room.currentTurn,
                scoreToPlay = room.pendingScores[effectiveSelectedIdx],
                remainingScores = room.pendingScores,
                playerHasStarted = room.currentTurn in room.startedSeats,
                matchMode = room.matchMode,
                gameLevel = room.gameLevel,
                hasUnlockedInner = currentHasUnlockedInner
            )
        } else emptyList()

        val preservedSnapshot = if (prevState.isOnlineMatch &&
            prevState.onlineMatchId == room.id &&
            prevState.currentTurn == room.currentTurn &&
            prevState.turnCounter == room.turnCounter &&
            prevState.turnSnapshot != null
        ) {
            prevState.turnSnapshot
        } else {
            null
        }

        // Reconstruct pendingRolls length if we are mid-turn locally
        if (room.pendingScores.isEmpty()) {
            pendingRolls = emptyList()
        } else if (pendingRolls.size != room.pendingScores.size && currentRollObj != null) {
            val expectedCount = JiggyEngine.diceCountFor(room.gameLevel)
            pendingRolls = room.pendingScores.map { score ->
                RollResult(
                    tool = room.lastRollTool,
                    faces = JiggyEngine.facesFromBoolList(
                        room.lastRollTool,
                        if (expectedCount == 8) {
                            val faceUpCount = when (score) {
                                16 -> 0
                                11 -> 1
                                12 -> 2
                                else -> score.coerceIn(0, 8)
                            }
                            List(8) { idx -> idx < faceUpCount }
                        } else {
                            when (score) {
                                8 -> listOf(false, false, false, false)
                                4 -> listOf(true, true, true, true)
                                else -> List(4) { idx -> idx < score }
                            }
                        }
                    ),
                    score = score,
                    allSameSide = JiggyEngine.isBonusScore(score, room.gameLevel)
                )
            }
        }

        val statsMerged = activePlayers.associateWith { seat ->
            val st = room.statsByPlayer[seat]
            val name = room.seatNames[seat] ?: seat.defaultName
            val sub = if (room.matchMode == MatchMode.TWO_TEAMS) {
                val teamLabel = if (JiggyEngine.teamOf(seat, room.matchMode) == 1) room.team1Name else room.team2Name
                "$teamLabel • ${seat.homeLabel}"
            } else seat.seatTitle
            st?.copy(displayName = name, rosterSubtitle = sub) ?: PlayerStats(seat, name, sub)
        }

        val sameRoom = prevState.isOnlineMatch && prevState.onlineMatchId == room.id
        val detectedRemoteAnim = if (sameRoom && prevState.activeMoveAnimation == null) {
            detectRemoteMoveAnimation(prevState.pieces, room.pieces, room.lastRollScore, room.gameLevel)
        } else null

        val mergedSeatDice = PlayerId.entries.associateWith { seat ->
            room.seatDiceModes[seat] ?: room.diceMode
        }

        val updatedUiState = prevState.copy(
            matchMode = room.matchMode,
            gameLevel = room.gameLevel,
            activePlayers = activePlayers,
            playerNames = room.seatNames,
            team1Name = room.team1Name,
            team2Name = room.team2Name,
            preferredDiceMode = mergedSeatDice[localSeat ?: room.currentTurn] ?: room.diceMode,
            diceModeByPlayer = mergedSeatDice,
            bonusTurnOnSpecial = room.bonusTurnOnSpecial,
            pieces = room.pieces,
            startedPlayers = room.startedSeats,
            innerUnlockedPlayers = room.innerUnlockedSeats,
            currentTurn = room.currentTurn,
            turnPhase = room.turnPhase,
            turnCounter = room.turnCounter,
            pendingScores = room.pendingScores,
            selectedScoreIndex = effectiveSelectedIdx,
            pendingCaptureBonusRolls = room.pendingCaptureBonusRolls,
            turnHadBonusTrigger = room.turnHadBonusTrigger,
            turnSnapshot = preservedSnapshot,
            activeToolForTurn = room.activeToolForTurn,
            isRolling = false,
            previewFaces = currentRollObj?.faces ?: JiggyEngine.createIdleFaces(room.activeToolForTurn, room.gameLevel),
            currentRoll = currentRollObj,
            pendingRollChoiceOptions = emptyList(),
            legalMoves = legalMoves,
            playableScoreIndices = playableIndices,
            selectedPieceId = if (legalMoves.size == 1) legalMoves.first().pieceId else null,
            turnHistory = room.turnHistory,
            statsByPlayer = statsMerged,
            matchWinner = winner,
            botPlayers = emptySet(),
            statusMessage = room.statusMessage,
            highlightCaptureMessage = room.highlightCaptureMessage,
            highlightInvalidTurnMessage = room.highlightInvalidTurnMessage,
            isOnlineMatch = true,
            onlineMatchId = room.id,
            onlineMatchStatus = room.status,
            onlineHostUid = room.hostUid,
            onlineMaxPlayers = room.maxPlayers,
            localControlledSeat = localSeat,
            localUserUid = localUid,
            onlineSeatUids = room.seatUids,
            inviteCode = room.inviteCode,
            onlineDisconnectedSeats = room.disconnectedSeats,
            onlineAbandonedSeats = room.abandonedSeats,
            onlineBotControlledSeats = room.botControlledSeats,
            isMicMuted = if (prevState.onlineMatchId != room.id) true else prevState.isMicMuted,
            isSpeakerMuted = if (prevState.onlineMatchId != room.id) false else prevState.isSpeakerMuted,
            isLoudspeakerEnabled = if (prevState.onlineMatchId != room.id) true else prevState.isLoudspeakerEnabled,
            activeMoveAnimation = if (sameRoom) (detectedRemoteAnim ?: prevState.activeMoveAnimation) else null,
            activeGoalCelebration = if (sameRoom) prevState.activeGoalCelebration else null
        )
        _uiState.value = updatedUiState

        if (localSeat != null &&
            room.status == OnlineMatchStatus.ACTIVE &&
            localSeat in room.disconnectedSeats &&
            localSeat !in room.abandonedSeats
        ) {
            viewModelScope.launch {
                onlineRepository?.sendMatchHeartbeat(room.id, localSeat, clearOwnDisconnect = true)
            }
        }

        // If this user controls an online 2x2 Bot teammate seat whose turn just arrived, run Fair Bot!
        if (updatedUiState.isLocalControlledBotTurn && winner == null) {
            scheduleBotTurnIfNeeded()
        }

        if (winner != null && room.status == OnlineMatchStatus.FINISHED) {
            recordOnlineStatsOnceIfNeeded(updatedUiState)
        }

        if (detectedRemoteAnim != null) {
            val moverName = room.turnHistory.firstOrNull()?.playerName
                ?: (room.seatNames[detectedRemoteAnim.owner] ?: detectedRemoteAnim.owner.defaultName)
            scheduleMoveAnimationCleanup(detectedRemoteAnim, moverName)
        }

        if (localSeat != null && prevState.onlineMatchId != room.id) {
            voiceChatManager?.bindSession(
                matchId = room.id,
                localUid = localUid,
                localSeat = localSeat,
                displayName = room.seatNames[localSeat] ?: localSeat.defaultName,
                defaultLoudspeaker = true
            )
            if (!updatedUiState.isPremiumSubscribed) {
                voiceChatManager?.setSpeakerMuted(true)
            }
        }

        // Play audio feedback when remote updates arrive
        if (prevState.isOnlineMatch && prevState.onlineMatchId == room.id) {
            if (prevState.matchWinner == null && winner != null) {
                soundEngine.playWinnerMusic()
                val animDelay = detectedRemoteAnim?.let { computeMoveAnimationTiming(it).totalMs } ?: 0L
                val goalDelay = if (detectedRemoteAnim?.reachesGoal == true) PUSHPA_GOAL_CELEBRATION_MS else 0L
                scheduleMilestone(GameMilestone.MATCH_WON, animDelay + goalDelay + 550L)
            } else if (room.currentTurn != localSeat) {
                val newestHistory = room.turnHistory.firstOrNull()
                val prevNewest = prevState.turnHistory.firstOrNull()
                if (newestHistory != null && newestHistory != prevNewest) {
                    when {
                        newestHistory.capturedCount > 0 -> {
                            val weaponSeed = detectedRemoteAnim?.id ?: newestHistory.hashCode().toString()
                            soundEngine.playWeaponCapture(CaptureWeaponType.forSeed(weaponSeed))
                        }
                        newestHistory.actionSummary.contains("Goal", ignoreCase = true) -> soundEngine.playGoalReached()
                        newestHistory.roll.score == 4 || newestHistory.roll.score == 8 || newestHistory.roll.allSameSide -> soundEngine.playSpecialScore(newestHistory.roll.score)
                        else -> soundEngine.playMoveStep()
                    }
                } else if (room.pendingScores.size > prevState.pendingScores.size && room.lastRollScore > 0) {
                    if (JiggyEngine.isBonusScore(room.lastRollScore, room.gameLevel)) {
                        soundEngine.playSpecialScore(room.lastRollScore)
                    } else {
                        soundEngine.playNormalRoll(room.lastRollScore)
                    }
                } else if (room.currentTurn != prevState.currentTurn) {
                    soundEngine.playTurnSwitch()
                }
            }
        } else if (prevState.matchWinner == null && winner != null) {
            soundEngine.playWinnerMusic()
        }
    }

    private fun resolveToolForTurn(mode: DiceMode): ResolvedDiceTool = when (mode) {
        DiceMode.COWRIE_SHELLS -> ResolvedDiceTool.COWRIE_SHELLS
        DiceMode.TAMARIND_SEEDS -> ResolvedDiceTool.TAMARIND_SEEDS
        DiceMode.RANDOM_SHUFFLE -> if (Random.nextBoolean()) {
            ResolvedDiceTool.COWRIE_SHELLS
        } else {
            ResolvedDiceTool.TAMARIND_SEEDS
        }
    }

    fun selectDiceMode(mode: DiceMode) {
        val state = _uiState.value
        if (state.isRolling || state.matchWinner != null || isDecisionPopupShowing) return
        val targetSeat = if (state.isOnlineMatch) {
            state.localControlledSeat ?: return
        } else {
            if (!state.isLocalPlayersTurn) return
            state.currentTurn
        }
        selectDiceModeForPlayer(targetSeat, mode)
    }

    fun selectDiceModeForPlayer(playerId: PlayerId, mode: DiceMode) {
        val state = _uiState.value
        if (state.isRolling || state.matchWinner != null || isDecisionPopupShowing) return
        if (state.isOnlineMatch && state.localControlledSeat != playerId) return
        val updatedDiceMap = state.diceModeByPlayer + (playerId to mode)
        val shouldUpdateActiveBowl = playerId == state.currentTurn && state.turnPhase == TurnPhase.ROLLING
        val resolved = if (shouldUpdateActiveBowl) resolveToolForTurn(mode) else state.activeToolForTurn
        val nextState = state.copy(
            preferredDiceMode = if (playerId == state.currentTurn || playerId == state.localControlledSeat) mode else state.preferredDiceMode,
            diceModeByPlayer = updatedDiceMap,
            activeToolForTurn = resolved,
            previewFaces = if (shouldUpdateActiveBowl) JiggyEngine.createIdleFaces(resolved, state.gameLevel) else state.previewFaces,
            statusMessage = if (shouldUpdateActiveBowl) {
                buildPromptForWaitingRoll(
                    playerName = state.effectivePlayerName(state.currentTurn),
                    tool = resolved,
                    hasStarted = state.hasStarted(state.currentTurn),
                    pendingScores = state.pendingScores,
                    isCaptureBonus = state.pendingCaptureBonusRolls > 0,
                    isBot = state.isBot(state.currentTurn),
                    gameLevel = state.gameLevel,
                    allInStagingYard = isAllInStagingYard(state.pieces, state.currentTurn, state.matchMode)
                )
            } else {
                state.statusMessage
            }
        )
        _uiState.value = nextState
        if (!state.isOnlineMatch) {
            viewModelScope.launch {
                prefsRepository?.savePlayerDiceMode(playerId, mode)
            }
        } else {
            pushOnlineSyncIfNeeded(nextState)
        }
    }

    fun selectPendingScore(index: Int) {
        val state = _uiState.value
        if (state.isRolling || state.activeMoveAnimation != null || state.matchWinner != null || isDecisionPopupShowing) return
        if (state.turnPhase != TurnPhase.MOVING || index !in state.pendingScores.indices) return
        if (!state.isLocalPlayersTurn) return
        val score = state.pendingScores[index]
        val validatedMoves = JiggyEngine.computeValidatedMovesForScore(
            pieces = state.pieces,
            currentTurn = state.currentTurn,
            scoreToPlay = score,
            remainingScores = state.pendingScores,
            playerHasStarted = state.hasStarted(state.currentTurn),
            matchMode = state.matchMode,
            gameLevel = state.gameLevel,
            hasUnlockedInner = state.hasUnlockedInner(state.currentTurn)
        )
        if (validatedMoves.isEmpty()) {
            _uiState.update {
                it.copy(
                    statusMessage = "Cannot play $score first — choose another highlighted score so all scores can complete"
                )
            }
            return
        }

        val preselectedId = if (validatedMoves.size == 1) validatedMoves.first().pieceId else null
        _uiState.update {
            it.copy(
                selectedScoreIndex = index,
                legalMoves = validatedMoves,
                selectedPieceId = preselectedId,
                statusMessage = buildMovingPrompt(score, validatedMoves, it.pieces)
            )
        }
    }

    fun rollDice() {
        val state = _uiState.value
        if (state.isRolling || state.activeMoveAnimation != null || state.turnPhase != TurnPhase.ROLLING || state.matchWinner != null || isDecisionPopupShowing) return
        if (!state.isLocalPlayersTurn) return

        rollJob?.cancel()
        rollJob = viewModelScope.launch {
            executeRollSequence()
            scheduleBotTurnIfNeeded()
        }
    }

    private suspend fun executeRollSequence() {
        val state = _uiState.value
        if (state.isRolling || state.turnPhase != TurnPhase.ROLLING || state.matchWinner != null) return

        val playerDiceMode = state.diceModeFor(state.currentTurn)
        val tool = if (playerDiceMode == DiceMode.RANDOM_SHUFFLE) {
            resolveToolForTurn(DiceMode.RANDOM_SHUFFLE)
        } else {
            resolveToolForTurn(playerDiceMode)
        }

        val snapshotForTurn = state.turnSnapshot ?: TurnSnapshot(
            pieces = state.pieces,
            startedPlayers = state.startedPlayers,
            innerUnlockedPlayers = state.innerUnlockedPlayers,
            statsByPlayer = state.statsByPlayer
        )

        val rollerName = state.effectivePlayerName(state.currentTurn)
        _uiState.update {
            it.copy(
                isRolling = true,
                turnSnapshot = snapshotForTurn,
                activeToolForTurn = tool,
                selectedPieceId = null,
                highlightCaptureMessage = null,
                highlightInvalidTurnMessage = null,
                statusMessage = "$rollerName shuffling ${if (tool == ResolvedDiceTool.COWRIE_SHELLS) "cowrie shells" else "tamarind seeds"}…"
            )
        }

        soundEngine.playRollShake()
        repeat(5) {
            val frame = JiggyEngine.generateRoll(tool, gameLevel = state.gameLevel)
            _uiState.update { it.copy(previewFaces = frame.faces) }
            delay(85L)
        }

        val rawFinalRoll = JiggyEngine.generateRoll(tool, gameLevel = state.gameLevel)
        if (rawFinalRoll.requiresScoreChoice) {
            val current = _uiState.value
            val activeName = current.effectivePlayerName(current.currentTurn)
            if (current.isBot(current.currentTurn)) {
                val chosen = JiggyBotAI.chooseBestRollChoice(
                    pieces = current.pieces,
                    botPlayerId = current.currentTurn,
                    choices = rawFinalRoll.scoreChoices,
                    pendingScores = current.pendingScores,
                    playerHasStarted = current.hasStarted(current.currentTurn),
                    matchMode = current.matchMode,
                    gameLevel = current.gameLevel,
                    hasUnlockedInner = current.hasUnlockedInner(current.currentTurn)
                )
                val resolvedRoll = rawFinalRoll.copy(
                    score = chosen,
                    allSameSide = JiggyEngine.isBonusScore(chosen, current.gameLevel),
                    scoreChoices = listOf(chosen)
                )
                finalizeChosenRoll(resolvedRoll)
                return
            }

            soundEngine.playNormalRoll(rawFinalRoll.score)
            val promptOptions = rawFinalRoll.scoreChoices.joinToString(" or ")
            _uiState.update {
                it.copy(
                    isRolling = false,
                    previewFaces = rawFinalRoll.faces,
                    currentRoll = rawFinalRoll,
                    pendingRollChoiceOptions = rawFinalRoll.scoreChoices,
                    statusMessage = "$activeName rolled ${rawFinalRoll.faces.count { f -> f.isFaceUp }} up — Choose $promptOptions!"
                )
            }
            return
        }

        finalizeChosenRoll(rawFinalRoll)
    }

    fun onSelectRollChoice(chosenScore: Int) {
        val state = _uiState.value
        if (state.isRolling || state.matchWinner != null || isDecisionPopupShowing) return
        if (!state.isLocalPlayersTurn) return
        val options = state.pendingRollChoiceOptions
        if (options.isEmpty() || chosenScore !in options) return
        val roll = state.currentRoll ?: return
        val resolvedRoll = roll.copy(
            score = chosenScore,
            allSameSide = JiggyEngine.isBonusScore(chosenScore, state.gameLevel),
            scoreChoices = listOf(chosenScore)
        )
        _uiState.update { it.copy(pendingRollChoiceOptions = emptyList()) }
        viewModelScope.launch {
            finalizeChosenRoll(resolvedRoll)
            scheduleBotTurnIfNeeded()
        }
    }

    private suspend fun finalizeChosenRoll(finalRoll: RollResult) {
        if (finalRoll.allSameSide) {
            soundEngine.playSpecialScore(finalRoll.score)
        } else {
            soundEngine.playNormalRoll(finalRoll.score)
        }
        val current = _uiState.value
        val activeName = current.effectivePlayerName(current.currentTurn)

        // Rule 10 (Hard Level): Rolling 7 on a bonus turn cancels the pending kill & bonus roll!
        // The player can still use the rolled 7 for any valid non-kill move.
        val isHardSevenCancel = current.gameLevel == GameLevel.HARD &&
            finalRoll.score == 7 &&
            (current.turnHadBonusTrigger || current.pendingCaptureBonusRolls > 0)
        var effectivePieces = current.pieces
        var effectiveInnerUnlocked = current.innerUnlockedPlayers
        var effectiveStatsBase = current.statsByPlayer
        var sevenCancelBanner: String? = null
        if (isHardSevenCancel) {
            val killSnap = hardPendingKillCancel
            if (killSnap != null) {
                val victimsById = killSnap.victimsBefore.associateBy { it.id }
                effectivePieces = effectivePieces.map { piece ->
                    when {
                        piece.id in victimsById -> victimsById.getValue(piece.id)
                        piece.id == killSnap.attackerId &&
                            victimsById.values.any { v ->
                                JiggyEngine.coordForPiece(v, GameLevel.HARD) ==
                                    JiggyEngine.coordForPiece(piece, GameLevel.HARD)
                            } -> piece.copy(pathIndex = killSnap.attackerFromPathIndex, isFinished = false)
                        else -> piece
                    }
                }
                if (killSnap.unlockedInnerByThisKill) {
                    effectiveInnerUnlocked = killSnap.innerUnlockedBefore
                }
                effectiveStatsBase = killSnap.statsBefore
                sevenCancelBanner = "Rolled 7 on bonus turn! Kill of ${killSnap.killedLabels} & bonus roll canceled — play 7 on a valid non-kill move."
                hardPendingKillCancel = null
            } else {
                sevenCancelBanner = "Rolled 7 on bonus turn! Bonus roll canceled — play 7 on a valid non-kill move."
            }
        }

        val updatedRolls = pendingRolls + finalRoll
        pendingRolls = updatedRolls
        val updatedScores = current.pendingScores + finalRoll.score
        val hadBonus = if (isHardSevenCancel) false else (current.turnHadBonusTrigger || finalRoll.allSameSide)
        val remainingCaptureRolls = if (isHardSevenCancel) 0 else (current.pendingCaptureBonusRolls - 1).coerceAtLeast(0)

        val updatedStatsMap = effectiveStatsBase.toMutableMap()
        val curStats = updatedStatsMap[current.currentTurn] ?: current.statsFor(current.currentTurn)
        updatedStatsMap[current.currentTurn] = curStats.copy(
            totalRolls = curStats.totalRolls + 1,
            specialRolls = curStats.specialRolls + if (finalRoll.allSameSide) 1 else 0,
            foursRolled = curStats.foursRolled + if (finalRoll.score == 4) 1 else 0,
            eightsRolled = curStats.eightsRolled + if (finalRoll.score == 8 || finalRoll.score == 16) 1 else 0
        )

        if (!isHardSevenCancel && finalRoll.allSameSide && current.bonusTurnOnSpecial) {
            val nextTool = resolveToolForTurn(current.diceModeFor(current.currentTurn))
            val bonusState = current.copy(
                isRolling = false,
                turnPhase = TurnPhase.ROLLING,
                pendingScores = updatedScores,
                pendingCaptureBonusRolls = remainingCaptureRolls,
                turnHadBonusTrigger = true,
                activeToolForTurn = nextTool,
                previewFaces = finalRoll.faces,
                currentRoll = finalRoll,
                pendingRollChoiceOptions = emptyList(),
                legalMoves = emptyList(),
                playableScoreIndices = emptySet(),
                statsByPlayer = updatedStatsMap,
                statusMessage = "$activeName rolled ${finalRoll.score}! Roll follow-up (${updatedScores.joinToString(" + ")})"
            )
            _uiState.value = bonusState
            pushOnlineSyncIfNeeded(bonusState)
            return
        }

        if (isHardSevenCancel) {
            _uiState.update {
                it.copy(
                    pieces = effectivePieces,
                    innerUnlockedPlayers = effectiveInnerUnlocked,
                    statsByPlayer = updatedStatsMap,
                    pendingCaptureBonusRolls = 0,
                    turnHadBonusTrigger = false,
                    highlightInvalidTurnMessage = sevenCancelBanner
                )
            }
        }

        val playerStarted = current.hasStarted(current.currentTurn)
        val playerUnlockedInner = if (current.gameLevel == GameLevel.MEDIUM || current.gameLevel == GameLevel.HARD) {
            JiggyEngine.controlledPieceOwner(current.currentTurn, current.matchMode) in effectiveInnerUnlocked
        } else true
        val canComplete = JiggyEngine.canCompleteAllScores(
            pieces = effectivePieces,
            currentTurn = current.currentTurn,
            remainingScores = updatedScores,
            playerHasStarted = playerStarted,
            matchMode = current.matchMode,
            gameLevel = current.gameLevel,
            hasUnlockedInner = playerUnlockedInner
        )

        if (!canComplete) {
            val snap = current.turnSnapshot
            val scoreChainText = updatedScores.joinToString(" + ")

            if (hadBonus && snap != null) {
                val invalidatedEntry = TurnHistoryEntry(
                    turnNumber = current.turnCounter,
                    playerId = current.currentTurn,
                    playerName = activeName,
                    roll = finalRoll,
                    movedPieceLabel = null,
                    movedPieceType = null,
                    actionSummary = "Scores [$scoreChainText] invalid — all turn moves reverted!",
                    capturedCount = 0,
                    grantedBonusRoll = false,
                    wasInvalidated = true
                )

                pendingRolls = emptyList()
                val revertedState = current.copy(
                    isRolling = false,
                    pieces = snap.pieces,
                    startedPlayers = snap.startedPlayers,
                    innerUnlockedPlayers = snap.innerUnlockedPlayers,
                    statsByPlayer = snap.statsByPlayer,
                    pendingScores = emptyList(),
                    pendingCaptureBonusRolls = 0,
                    previewFaces = finalRoll.faces,
                    currentRoll = finalRoll,
                    legalMoves = emptyList(),
                    playableScoreIndices = emptySet(),
                    turnHistory = listOf(invalidatedEntry) + current.turnHistory,
                    highlightInvalidTurnMessage = "$activeName's turn [$scoreChainText] has no valid completion — whole turn invalidated!",
                    statusMessage = "Invalid turn [$scoreChainText]! Reverted to turn start."
                )
                _uiState.value = revertedState
                delay(1400L)
                advanceTurnInternal()
            } else {
                val allInYard = current.gameLevel == GameLevel.MEDIUM &&
                    isAllInStagingYard(effectivePieces, current.currentTurn, current.matchMode)
                val reason = when {
                    isHardSevenCancel -> "No valid non-kill move for 7 — bonus & kill canceled"
                    allInYard -> "Need 4 (2 pawns) or 8 (4 pawns) to enter the board"
                    current.gameLevel == GameLevel.EASY && !playerStarted -> "Need initial 4 or 8 to start moving"
                    current.gameLevel == GameLevel.HARD && finalRoll.score == 7 ->
                        "No valid non-kill move for 7 (7 cannot be used to kill)"
                    current.gameLevel == GameLevel.HARD && !playerUnlockedInner ->
                        "No legal move for ${finalRoll.score} (pawns circle outer ring until 1 kill)"
                    current.gameLevel == GameLevel.MEDIUM && !playerUnlockedInner ->
                        "No legal move for ${finalRoll.score} (capture 1 pawn to unlock inner ring)"
                    else -> "No legal move available for ${finalRoll.score}"
                }
                val noMoveEntry = TurnHistoryEntry(
                    turnNumber = current.turnCounter,
                    playerId = current.currentTurn,
                    playerName = activeName,
                    roll = finalRoll,
                    movedPieceLabel = null,
                    movedPieceType = null,
                    actionSummary = "Rolled ${finalRoll.score} — $reason",
                    capturedCount = 0,
                    grantedBonusRoll = false
                )

                pendingRolls = emptyList()
                _uiState.value = current.copy(
                    isRolling = false,
                    pieces = effectivePieces,
                    innerUnlockedPlayers = effectiveInnerUnlocked,
                    pendingScores = emptyList(),
                    pendingCaptureBonusRolls = 0,
                    turnHadBonusTrigger = false,
                    previewFaces = finalRoll.faces,
                    currentRoll = finalRoll,
                    legalMoves = emptyList(),
                    playableScoreIndices = emptySet(),
                    statsByPlayer = updatedStatsMap,
                    turnHistory = listOf(noMoveEntry) + current.turnHistory,
                    highlightInvalidTurnMessage = sevenCancelBanner ?: current.highlightInvalidTurnMessage,
                    statusMessage = "$activeName rolled ${finalRoll.score} ($reason)"
                )
                delay(1100L)
                advanceTurnInternal()
            }
        } else {
            val playableIndices = JiggyEngine.computePlayableScoreIndices(
                pieces = effectivePieces,
                currentTurn = current.currentTurn,
                remainingScores = updatedScores,
                playerHasStarted = playerStarted,
                matchMode = current.matchMode,
                gameLevel = current.gameLevel,
                hasUnlockedInner = playerUnlockedInner
            )
            val (bestIndex, validatedMoves) = findFirstPlayableScore(
                pieces = effectivePieces,
                currentTurn = current.currentTurn,
                scores = updatedScores,
                playerHasStarted = playerStarted,
                matchMode = current.matchMode,
                gameLevel = current.gameLevel,
                hasUnlockedInner = playerUnlockedInner
            )
            val chosenScore = updatedScores[bestIndex]
            val preselectedId = if (validatedMoves.size == 1) validatedMoves.first().pieceId else null

            val movingState = current.copy(
                isRolling = false,
                pieces = effectivePieces,
                innerUnlockedPlayers = effectiveInnerUnlocked,
                turnPhase = TurnPhase.MOVING,
                pendingScores = updatedScores,
                selectedScoreIndex = bestIndex,
                pendingCaptureBonusRolls = remainingCaptureRolls,
                turnHadBonusTrigger = hadBonus,
                previewFaces = finalRoll.faces,
                currentRoll = finalRoll,
                legalMoves = validatedMoves,
                playableScoreIndices = playableIndices,
                selectedPieceId = preselectedId,
                statsByPlayer = updatedStatsMap,
                highlightInvalidTurnMessage = sevenCancelBanner ?: current.highlightInvalidTurnMessage,
                statusMessage = when {
                    sevenCancelBanner != null -> sevenCancelBanner
                    current.isBot(current.currentTurn) ->
                        "$activeName rolled ${updatedScores.joinToString(" + ")} — thinking…"
                    else -> buildMovingPrompt(chosenScore, validatedMoves, effectivePieces)
                }
            )
            _uiState.value = movingState
            pushOnlineSyncIfNeeded(movingState)
        }
    }

    private fun shouldRunBotLoopFor(state: JiggyUiState): Boolean {
        if (state.matchWinner != null) return false
        if (state.isCurrentTurnWaitingForDisconnectedPlayer || state.pendingTeammateBotOfferSeat != null) return false
        return if (state.isOnlineMatch) {
            state.isLocalControlledBotTurn
        } else {
            state.isBotTurn
        }
    }

    private fun scheduleBotTurnIfNeeded() {
        val state = _uiState.value
        if (!shouldRunBotLoopFor(state)) return
        if (botTurnJob?.isActive == true) return

        botTurnJob = viewModelScope.launch {
            while (isActive) {
                val cur = _uiState.value
                if (!shouldRunBotLoopFor(cur)) {
                    break
                }
                if (cur.isRolling || cur.activeMoveAnimation != null || cur.activeGoalCelebration != null || isAdShowing || isDecisionPopupShowing) {
                    delay(120L)
                    continue
                }
                when (cur.turnPhase) {
                    TurnPhase.ROLLING -> {
                        delay(560L)
                        val ready = _uiState.value
                        if (shouldRunBotLoopFor(ready) &&
                            ready.turnPhase == TurnPhase.ROLLING &&
                            !ready.isRolling &&
                            ready.pendingRollChoiceOptions.isEmpty()
                        ) {
                            executeRollSequence()
                        }
                    }
                    TurnPhase.MOVING -> {
                        delay(520L)
                        val ready = _uiState.value
                        if (!shouldRunBotLoopFor(ready) ||
                            ready.turnPhase != TurnPhase.MOVING
                        ) {
                            continue
                        }
                        val botUnlockedInner = ready.hasUnlockedInner(ready.currentTurn)
                        val choice = JiggyBotAI.chooseBestMove(
                            pieces = ready.pieces,
                            botPlayerId = ready.currentTurn,
                            pendingScores = ready.pendingScores,
                            playerHasStarted = ready.hasStarted(ready.currentTurn),
                            matchMode = ready.matchMode,
                            gameLevel = ready.gameLevel,
                            hasUnlockedInner = botUnlockedInner
                        )
                        if (choice == null) {
                            advanceTurnInternal()
                            break
                        }

                        val chosenScore = ready.pendingScores[choice.scoreIndex]
                        val movesForChosen = JiggyEngine.computeValidatedMovesForScore(
                            pieces = ready.pieces,
                            currentTurn = ready.currentTurn,
                            scoreToPlay = chosenScore,
                            remainingScores = ready.pendingScores,
                            playerHasStarted = ready.hasStarted(ready.currentTurn),
                            matchMode = ready.matchMode,
                            gameLevel = ready.gameLevel,
                            hasUnlockedInner = botUnlockedInner
                        )
                        val botName = ready.effectivePlayerName(ready.currentTurn)
                        val pieceLabel = ready.pieces.firstOrNull { it.id == choice.move.pieceId }?.label ?: "Piece"
                        val actionDesc = when {
                            choice.move.isYardEntry -> "enters ${choice.move.allMovingPieceIds.size} pawn(s) onto Home"
                            choice.move.isReEntry -> "re-enters Home"
                            else -> "moves $pieceLabel"
                        }
                        _uiState.update {
                            it.copy(
                                selectedScoreIndex = choice.scoreIndex,
                                legalMoves = movesForChosen,
                                selectedPieceId = choice.move.pieceId,
                                statusMessage = "$botName uses $chosenScore → $actionDesc"
                            )
                        }
                        delay(380L)

                        val confirm = _uiState.value
                        if (shouldRunBotLoopFor(confirm) &&
                            confirm.turnPhase == TurnPhase.MOVING
                        ) {
                            executeMoveInternal(choice.move)
                        }
                    }
                }
            }
        }
    }

    private fun findFirstPlayableScore(
        pieces: List<GamePiece>,
        currentTurn: PlayerId,
        scores: List<Int>,
        playerHasStarted: Boolean,
        matchMode: MatchMode,
        gameLevel: GameLevel = GameLevel.EASY,
        hasUnlockedInner: Boolean = true
    ): Pair<Int, List<LegalMove>> {
        for (idx in scores.indices) {
            val moves = JiggyEngine.computeValidatedMovesForScore(
                pieces = pieces,
                currentTurn = currentTurn,
                scoreToPlay = scores[idx],
                remainingScores = scores,
                playerHasStarted = playerHasStarted,
                matchMode = matchMode,
                gameLevel = gameLevel,
                hasUnlockedInner = hasUnlockedInner
            )
            if (moves.isNotEmpty()) {
                return idx to moves
            }
        }
        return 0 to emptyList()
    }

    private fun buildMovingPrompt(
        score: Int,
        validatedMoves: List<LegalMove>,
        pieces: List<GamePiece>
    ): String {
        val multiHint = if (_uiState.value.pendingScores.size > 1) " (or tap any score chip)" else ""
        return if (validatedMoves.size == 1) {
            val m = validatedMoves.first()
            val p = pieces.first { it.id == m.pieceId }
            when {
                m.isYardEntry -> {
                    val count = m.allMovingPieceIds.size
                    val remNote = if (m.producedScores.isNotEmpty()) " (${m.producedScores.joinToString("+")} left)" else ""
                    val noun = if (count == 1) "1 pawn" else "$count pawns"
                    "Using ${m.scoreUsed}: Tap Home or a waiting pawn to enter $noun$remNote$multiHint"
                }
                m.isReEntry -> {
                    val label = if (m.consumedScores.size == 2) "4+4 = 8" else "${m.scoreUsed}"
                    val remNote = if (m.producedScores.isNotEmpty()) " (${m.producedScores.joinToString("+")} left)" else ""
                    "Using $label: Tap Home or ${p.label} to re-enter Home$remNote$multiHint"
                }
                else -> {
                    val steps = m.stepPath.size
                    val unitLabel = if (m.isJuvvaMove) p.juvvaRank.displayLabel else p.label
                    val scoreLabel = if (m.consumedScores.size == 2) "${m.consumedScores.joinToString("+")} = ${m.scoreUsed}" else "$score"
                    "Using $scoreLabel: Tap highlighted cell to move $unitLabel +$steps$multiHint"
                }
            }
        } else {
            "Using $score: Choose a highlighted piece$multiHint"
        }
    }

    private fun advanceTurnInternal() {
        pendingRolls = emptyList()
        hardPendingKillCancel = null
        val state = _uiState.value
        if (state.matchWinner != null) return
        val nextPlayer = JiggyEngine.nextTurnPlayer(
            current = state.currentTurn,
            matchMode = state.matchMode,
            abandonedSeats = state.onlineAbandonedSeats
        )
        val nextTool = resolveToolForTurn(state.diceModeFor(nextPlayer))
        val nextState = state.copy(
            currentTurn = nextPlayer,
            turnPhase = TurnPhase.ROLLING,
            turnCounter = state.turnCounter + 1,
            pendingScores = emptyList(),
            selectedScoreIndex = 0,
            pendingCaptureBonusRolls = 0,
            turnHadBonusTrigger = false,
            turnSnapshot = null,
            activeToolForTurn = nextTool,
            previewFaces = JiggyEngine.createIdleFaces(nextTool, state.gameLevel),
            currentRoll = null,
            pendingRollChoiceOptions = emptyList(),
            legalMoves = emptyList(),
            playableScoreIndices = emptySet(),
            selectedPieceId = null,
            statusMessage = buildPromptForWaitingRoll(
                playerName = state.effectivePlayerName(nextPlayer),
                tool = nextTool,
                hasStarted = state.hasStarted(nextPlayer),
                pendingScores = emptyList(),
                isCaptureBonus = false,
                isBot = state.isBot(nextPlayer),
                gameLevel = state.gameLevel,
                allInStagingYard = isAllInStagingYard(state.pieces, nextPlayer, state.matchMode)
            )
        )
        _uiState.value = nextState
        soundEngine.playTurnSwitch()
        pushOnlineSyncIfNeeded(nextState)
    }

    fun onPieceTapped(pieceId: String) {
        val state = _uiState.value
        if (state.isRolling || state.activeMoveAnimation != null || state.turnPhase != TurnPhase.MOVING || state.matchWinner != null || isDecisionPopupShowing) return
        if (!state.isLocalPlayersTurn) return

        val move = state.legalMoves.firstOrNull { pieceId in it.allMovingPieceIds } ?: return
        val alreadySelected = state.selectedPieceId != null && state.selectedPieceId in move.allMovingPieceIds
        if (alreadySelected) {
            executeMove(move)
        } else {
            val piece = state.pieces.first { it.id == pieceId }
            val hint = when {
                move.isYardEntry -> {
                    val count = move.allMovingPieceIds.size
                    val noun = if (count == 1) "1 pawn" else "$count pawns"
                    val remNote = if (move.producedScores.isNotEmpty()) " (${move.producedScores.joinToString("+")} left)" else ""
                    "Tap Home cell (or pawn again) to enter $noun with ${move.scoreUsed}$remNote!"
                }
                move.isReEntry -> {
                    val usedText = if (move.consumedScores.size == 2) "4+4 = 8" else "${move.scoreUsed}"
                    val remNote = if (move.producedScores.isNotEmpty()) " (${move.producedScores.joinToString("+")} left)" else ""
                    "Tap Home cell (or ${piece.label} again) to re-enter with $usedText$remNote!"
                }
                else -> {
                    val steps = move.stepPath.size
                    val unitLabel = if (move.isJuvvaMove) piece.juvvaRank.displayLabel else piece.label
                    val captureNote = if (move.capturedPieceIds.isNotEmpty()) " • CAPTURES opponent!" else ""
                    "Tap destination cell to move $unitLabel +$steps$captureNote"
                }
            }
            _uiState.update {
                it.copy(
                    selectedPieceId = move.pieceId,
                    statusMessage = hint
                )
            }
        }
    }

    fun onBoardCellTapped(coord: BoardCoord) {
        val state = _uiState.value
        if (state.isRolling || state.activeMoveAnimation != null || state.turnPhase != TurnPhase.MOVING || state.matchWinner != null || isDecisionPopupShowing) return
        if (!state.isLocalPlayersTurn) return

        val selectedMove = state.selectedPieceId?.let { selId ->
            state.legalMoves.firstOrNull { selId in it.allMovingPieceIds && it.targetCoord == coord }
        }
        if (selectedMove != null) {
            executeMove(selectedMove)
            return
        }

        val movesToCell = state.legalMoves.filter { it.targetCoord == coord }
        if (movesToCell.size == 1) {
            executeMove(movesToCell.first())
            return
        }
        val activeOwner = JiggyEngine.controlledPieceOwner(state.currentTurn, state.matchMode)
        if (movesToCell.size > 1) {
            val movableAtOrigin = state.pieces.firstOrNull { p ->
                p.owner == activeOwner && movesToCell.any { p.id in it.allMovingPieceIds }
            }
            if (movableAtOrigin != null) {
                executeMove(movesToCell.first { movableAtOrigin.id in it.allMovingPieceIds })
            }
            return
        }

        val movablePieceAtCell = state.pieces.firstOrNull { piece ->
            piece.owner == activeOwner &&
                JiggyEngine.coordForPiece(piece, state.gameLevel) == coord &&
                state.legalMoves.any { piece.id in it.allMovingPieceIds }
        }
        if (movablePieceAtCell != null) {
            onPieceTapped(movablePieceAtCell.id)
        }
    }

    private fun executeMove(move: LegalMove) {
        executeMoveInternal(move)
        scheduleBotTurnIfNeeded()
    }

    private fun executeMoveInternal(move: LegalMove) {
        val state = _uiState.value
        val scoreIdx = state.selectedScoreIndex.coerceIn(0, (state.pendingScores.size - 1).coerceAtLeast(0))
        val spentRoll = pendingRolls.getOrNull(scoreIdx) ?: state.currentRoll ?: return
        val movingPiece = state.pieces.first { it.id == move.pieceId }
        val capturedPieces = state.pieces.filter { it.id in move.capturedPieceIds }
        val updatedPieces = JiggyEngine.applyMove(state.pieces, move, state.gameLevel)
        val juvvaFormedMsg = if (state.gameLevel == GameLevel.HARD) {
            JiggyEngine.hardJuvvaFormationSummary(
                before = state.pieces,
                after = updatedPieces,
                owner = JiggyEngine.controlledPieceOwner(state.currentTurn, state.matchMode)
            )
        } else null
        val effectivePlayerNames = state.activePlayers.associateWith { state.effectivePlayerName(it) }
        val stepsMoved = if (move.isReEntry) 0 else move.stepPath.size
        val newStartedPlayers = if (move.consumedScores.any { JiggyEngine.isEntryScore(it, state.gameLevel) }) {
            state.startedPlayers + state.currentTurn
        } else {
            state.startedPlayers
        }

        val remainingScoresMutable = state.pendingScores.toMutableList()
        val remainingRollsMutable = pendingRolls.toMutableList()
        if (scoreIdx in remainingScoresMutable.indices) {
            remainingScoresMutable.removeAt(scoreIdx)
            if (scoreIdx in remainingRollsMutable.indices) remainingRollsMutable.removeAt(scoreIdx)
        }
        if (move.consumedScores.size > 1) {
            for (extraScore in move.consumedScores.drop(1)) {
                val extraIdx = remainingScoresMutable.indexOf(extraScore)
                if (extraIdx >= 0) {
                    remainingScoresMutable.removeAt(extraIdx)
                    if (extraIdx in remainingRollsMutable.indices) remainingRollsMutable.removeAt(extraIdx)
                }
            }
        }
        if (move.producedScores.isNotEmpty()) {
            val insertAt = scoreIdx.coerceIn(0, remainingScoresMutable.size)
            move.producedScores.forEachIndexed { offset, produced ->
                val targetPos = (insertAt + offset).coerceIn(0, remainingScoresMutable.size)
                remainingScoresMutable.add(targetPos, produced)
                if (targetPos <= remainingRollsMutable.size) {
                    remainingRollsMutable.add(targetPos, spentRoll)
                } else {
                    remainingRollsMutable.add(spentRoll)
                }
            }
        }
        val remainingScores = remainingScoresMutable.toList()
        pendingRolls = remainingRollsMutable.toList()

        val moverOwner = JiggyEngine.controlledPieceOwner(state.currentTurn, state.matchMode)
        val unlocksInnerLevel = state.gameLevel == GameLevel.MEDIUM || state.gameLevel == GameLevel.HARD
        val unlockedInnerNow = unlocksInnerLevel &&
            capturedPieces.isNotEmpty() &&
            moverOwner !in state.innerUnlockedPlayers
        val newInnerUnlockedPlayers = if (unlocksInnerLevel && capturedPieces.isNotEmpty()) {
            state.innerUnlockedPlayers + moverOwner
        } else {
            state.innerUnlockedPlayers
        }

        if (state.gameLevel == GameLevel.HARD && capturedPieces.isNotEmpty()) {
            hardPendingKillCancel = HardKillCancelState(
                attackerId = movingPiece.id,
                attackerFromPathIndex = move.fromPathIndex,
                victimsBefore = capturedPieces,
                unlockedInnerByThisKill = unlockedInnerNow,
                innerUnlockedBefore = state.innerUnlockedPlayers,
                statsBefore = state.statsByPlayer,
                killedLabels = capturedPieces.joinToString(", ") { it.label }
            )
        }

        val earnedCaptureBonus = state.bonusTurnOnSpecial && capturedPieces.isNotEmpty()
        val newCaptureBonusCount = state.pendingCaptureBonusRolls + if (earnedCaptureBonus) 1 else 0
        val newTurnHadBonus = state.turnHadBonusTrigger || earnedCaptureBonus

        val matchWinner = if (remainingScores.isEmpty() && newCaptureBonusCount == 0) {
            JiggyEngine.checkMatchWinner(
                pieces = updatedPieces,
                matchMode = state.matchMode,
                playerNames = effectivePlayerNames,
                team1Name = state.team1Name,
                team2Name = state.team2Name,
                gameLevel = state.gameLevel,
                innerUnlockedPlayers = newInnerUnlockedPlayers
            )
        } else null

        val activeName = state.effectivePlayerName(state.currentTurn)
        val actionSummary = buildString {
            val unitLabel = if (move.isJuvvaMove) movingPiece.juvvaRank.displayLabel else movingPiece.label
            when {
                move.isYardEntry -> {
                    val count = move.allMovingPieceIds.size
                    val noun = if (count == 1) "1 pawn" else "$count pawns"
                    if (move.producedScores.isNotEmpty()) {
                        append("$noun entered Home using 4 of 8 (${move.producedScores.joinToString("+")} left)")
                    } else {
                        append("$noun entered Home from Yard (${move.scoreUsed})")
                    }
                }
                move.isReEntry && move.consumedScores.size == 2 -> append("${movingPiece.label} re-entered Home (4+4 = 8)")
                move.isReEntry && move.producedScores.isNotEmpty() -> append(
                    "${movingPiece.label} re-entered Home using 4 of 8 (${move.producedScores.joinToString("+")} left)"
                )
                move.isReEntry -> append("${movingPiece.label} re-entered Home (${move.scoreUsed})")
                move.reachesGoal -> append("$unitLabel reached Center Goal!")
                move.fromPathIndex == 0 -> append("$unitLabel started from Home +$stepsMoved")
                move.consumedScores.size == 2 -> append("Moved $unitLabel +$stepsMoved (6+6 = 12)")
                else -> append("Moved $unitLabel +$stepsMoved")
            }
            if (juvvaFormedMsg != null) {
                append(" • $juvvaFormedMsg")
            }
            if (capturedPieces.isNotEmpty()) {
                val capNames = capturedPieces.joinToString(", ") { it.label }
                append(" • Captured $capNames!")
                if (unlockedInnerNow) {
                    append(" Inner ring unlocked!")
                }
            }
        }

        val entry = TurnHistoryEntry(
            turnNumber = state.turnCounter,
            playerId = state.currentTurn,
            playerName = activeName,
            roll = spentRoll,
            movedPieceLabel = movingPiece.label,
            movedPieceType = movingPiece.type,
            actionSummary = actionSummary,
            capturedCount = capturedPieces.size,
            grantedBonusRoll = earnedCaptureBonus
        )

        val updatedStatsMap = state.statsByPlayer.toMutableMap()
        val curStats = state.statsFor(state.currentTurn)
        updatedStatsMap[state.currentTurn] = curStats.copy(
            totalStepsMoved = curStats.totalStepsMoved + stepsMoved,
            captures = curStats.captures + capturedPieces.size
        )

        val fromCoord = if (move.isReEntry) {
            JiggyEngine.homeCoordFor(movingPiece.owner, state.gameLevel)
        } else {
            JiggyEngine.coordForPiece(movingPiece, state.gameLevel) ?: JiggyEngine.homeCoordFor(movingPiece.owner, state.gameLevel)
        }
        val moveAnim = BoardMoveAnimation(
            id = UUID.randomUUID().toString(),
            pieceId = movingPiece.id,
            owner = movingPiece.owner,
            type = movingPiece.type,
            scoreUsed = move.scoreUsed,
            kind = moveAnimKindForScore(move.scoreUsed, move.isReEntry),
            waypoints = if (move.isReEntry) listOf(move.targetCoord) else listOf(fromCoord) + move.stepPath,
            capturedVictims = capturedPieces.mapNotNull { victim ->
                val victimCoord = JiggyEngine.coordForPiece(victim, state.gameLevel) ?: return@mapNotNull null
                CapturedVictimAnim(
                    pieceId = victim.id,
                    owner = victim.owner,
                    type = victim.type,
                    coord = victimCoord
                )
            },
            reachesGoal = move.reachesGoal
        )

        val captureBanner = if (capturedPieces.isNotEmpty()) {
            val victim = capturedPieces.first()
            val victimName = state.effectivePlayerName(victim.owner)
            val unlockSuffix = if (unlockedInnerNow) {
                if (state.gameLevel == GameLevel.HARD) " • Inner circles UNLOCKED via diagonal jump!"
                else " • Inner squares UNLOCKED for all 4 pawns!"
            } else ""
            val reEntryHint = if (state.gameLevel == GameLevel.HARD) "Needs 4/6/8/11/16 to re-enter" else "Needs 4 to re-enter"
            "$activeName captured $victimName's ${victim.label}! ($reEntryHint)$unlockSuffix"
        } else null

        val animTiming = computeMoveAnimationTiming(moveAnim)

        if (matchWinner != null) {
            if (matchWinner.isDraw) {
                soundEngine.playTurnSwitch()
            } else {
                soundEngine.playWinnerMusic()
            }
            pendingRolls = emptyList()
            val wonState = state.copy(
                pieces = updatedPieces,
                startedPlayers = newStartedPlayers,
                innerUnlockedPlayers = newInnerUnlockedPlayers,
                pendingScores = emptyList(),
                pendingCaptureBonusRolls = 0,
                currentRoll = null,
                legalMoves = emptyList(),
                playableScoreIndices = emptySet(),
                selectedPieceId = null,
                turnSnapshot = null,
                turnHadBonusTrigger = false,
                turnHistory = listOf(entry) + state.turnHistory,
                statsByPlayer = updatedStatsMap,
                matchWinner = matchWinner,
                highlightCaptureMessage = captureBanner,
                statusMessage = if (matchWinner.isDraw) {
                    "Match Drawn — All pawns blocked at inner gate with zero captures!"
                } else {
                    "${matchWinner.displayTitle} wins Asta Chamma!"
                },
                activeMoveAnimation = moveAnim
            )
            _uiState.value = wonState
            scheduleMoveAnimationCleanup(moveAnim, activeName)
            val winDelayMs = animTiming.totalMs +
                (if (move.reachesGoal) PUSHPA_GOAL_CELEBRATION_MS else 0L) +
                600L
            scheduleMilestone(GameMilestone.MATCH_WON, winDelayMs)
            pushOnlineSyncIfNeeded(wonState)
            recordOnlineStatsOnceIfNeeded(wonState)
            return
        }

        when {
            capturedPieces.isNotEmpty() -> soundEngine.playWeaponCapture(CaptureWeaponType.forSeed(moveAnim.id))
            move.reachesGoal -> soundEngine.playGoalReached()
            else -> soundEngine.playMoveStep()
        }

        val isHumanTurn = !state.isBot(state.currentTurn) &&
            (!state.isOnlineMatch || state.localControlledSeat == state.currentTurn)
        when {
            move.reachesGoal -> scheduleMilestone(
                GameMilestone.REACHED_GOAL,
                animTiming.moveMs + PUSHPA_GOAL_CELEBRATION_MS + 250L
            )
            capturedPieces.isNotEmpty() -> scheduleMilestone(
                GameMilestone.CAPTURED_CROWN,
                animTiming.totalMs + 280L
            )
            isHumanTurn && move.consumedScores.any { it == 4 || it == 8 } -> scheduleMilestone(
                GameMilestone.PLACED_FOUR_OR_EIGHT,
                animTiming.totalMs + 240L
            )
        }

        if (remainingScores.isNotEmpty()) {
            val currentHasStarted = state.currentTurn in newStartedPlayers
            val currentUnlockedInner = (state.gameLevel != GameLevel.MEDIUM && state.gameLevel != GameLevel.HARD) ||
                moverOwner in newInnerUnlockedPlayers
            val nextPlayableIndices = JiggyEngine.computePlayableScoreIndices(
                pieces = updatedPieces,
                currentTurn = state.currentTurn,
                remainingScores = remainingScores,
                playerHasStarted = currentHasStarted,
                matchMode = state.matchMode,
                gameLevel = state.gameLevel,
                hasUnlockedInner = currentUnlockedInner
            )
            val (nextIdx, nextMoves) = findFirstPlayableScore(
                pieces = updatedPieces,
                currentTurn = state.currentTurn,
                scores = remainingScores,
                playerHasStarted = currentHasStarted,
                matchMode = state.matchMode,
                gameLevel = state.gameLevel,
                hasUnlockedInner = currentUnlockedInner
            )
            val preselectedId = if (nextMoves.size == 1) nextMoves.first().pieceId else null
            val nextState = state.copy(
                pieces = updatedPieces,
                startedPlayers = newStartedPlayers,
                innerUnlockedPlayers = newInnerUnlockedPlayers,
                turnPhase = TurnPhase.MOVING,
                pendingScores = remainingScores,
                selectedScoreIndex = nextIdx,
                pendingCaptureBonusRolls = newCaptureBonusCount,
                turnHadBonusTrigger = newTurnHadBonus,
                legalMoves = nextMoves,
                playableScoreIndices = nextPlayableIndices,
                selectedPieceId = preselectedId,
                turnHistory = listOf(entry) + state.turnHistory,
                statsByPlayer = updatedStatsMap,
                highlightCaptureMessage = captureBanner,
                statusMessage = if (state.isBot(state.currentTurn)) {
                    "$activeName continues turn (${remainingScores.joinToString(" + ")})…"
                } else {
                    buildMovingPrompt(remainingScores[nextIdx], nextMoves, updatedPieces)
                },
                activeMoveAnimation = moveAnim
            )
            _uiState.value = nextState
            scheduleMoveAnimationCleanup(moveAnim, activeName)
            pushOnlineSyncIfNeeded(nextState)
            return
        }

        if (newCaptureBonusCount > 0) {
            val nextTool = resolveToolForTurn(state.diceModeFor(state.currentTurn))
            val bonusRollState = state.copy(
                pieces = updatedPieces,
                startedPlayers = newStartedPlayers,
                innerUnlockedPlayers = newInnerUnlockedPlayers,
                turnPhase = TurnPhase.ROLLING,
                pendingScores = emptyList(),
                selectedScoreIndex = 0,
                pendingCaptureBonusRolls = newCaptureBonusCount,
                turnHadBonusTrigger = true,
                activeToolForTurn = nextTool,
                previewFaces = JiggyEngine.createIdleFaces(nextTool, state.gameLevel),
                currentRoll = null,
                pendingRollChoiceOptions = emptyList(),
                legalMoves = emptyList(),
                playableScoreIndices = emptySet(),
                selectedPieceId = null,
                turnHistory = listOf(entry) + state.turnHistory,
                statsByPlayer = updatedStatsMap,
                highlightCaptureMessage = captureBanner,
                statusMessage = "Capture bonus! $activeName rolls again (must finish validly)",
                activeMoveAnimation = moveAnim
            )
            _uiState.value = bonusRollState
            scheduleMoveAnimationCleanup(moveAnim, activeName)
            pushOnlineSyncIfNeeded(bonusRollState)
            return
        }

        pendingRolls = emptyList()
        val nextPlayer = JiggyEngine.nextTurnPlayer(
            current = state.currentTurn,
            matchMode = state.matchMode,
            abandonedSeats = state.onlineAbandonedSeats
        )
        val nextTool = resolveToolForTurn(state.diceModeFor(nextPlayer))
        val nextStarted = nextPlayer in newStartedPlayers
        val passedState = state.copy(
            pieces = updatedPieces,
            startedPlayers = newStartedPlayers,
            innerUnlockedPlayers = newInnerUnlockedPlayers,
            currentTurn = nextPlayer,
            turnPhase = TurnPhase.ROLLING,
            turnCounter = state.turnCounter + 1,
            pendingScores = emptyList(),
            selectedScoreIndex = 0,
            pendingCaptureBonusRolls = 0,
            turnHadBonusTrigger = false,
            turnSnapshot = null,
            activeToolForTurn = nextTool,
            previewFaces = JiggyEngine.createIdleFaces(nextTool, state.gameLevel),
            currentRoll = null,
            pendingRollChoiceOptions = emptyList(),
            legalMoves = emptyList(),
            playableScoreIndices = emptySet(),
            selectedPieceId = null,
            turnHistory = listOf(entry) + state.turnHistory,
            statsByPlayer = updatedStatsMap,
            highlightCaptureMessage = captureBanner,
            highlightInvalidTurnMessage = null,
            statusMessage = buildPromptForWaitingRoll(
                playerName = state.effectivePlayerName(nextPlayer),
                tool = nextTool,
                hasStarted = nextStarted,
                pendingScores = emptyList(),
                isCaptureBonus = false,
                isBot = state.isBot(nextPlayer),
                gameLevel = state.gameLevel,
                allInStagingYard = isAllInStagingYard(updatedPieces, nextPlayer, state.matchMode)
            ),
            activeMoveAnimation = moveAnim
        )
        _uiState.value = passedState
        scheduleMoveAnimationCleanup(moveAnim, activeName)
        soundEngine.playTurnSwitch()
        pushOnlineSyncIfNeeded(passedState)
    }

    private fun scheduleMoveAnimationCleanup(anim: BoardMoveAnimation, moverName: String) {
        val timing = computeMoveAnimationTiming(anim)
        moveAnimJob?.cancel()
        moveAnimJob = viewModelScope.launch {
            delay(timing.totalMs + 40L)
            _uiState.update { st ->
                if (st.activeMoveAnimation?.id == anim.id) st.copy(activeMoveAnimation = null) else st
            }
        }

        if (anim.reachesGoal) {
            goalCelebrationJob?.cancel()
            val celebration = PushpaGoalCelebration(
                id = UUID.randomUUID().toString(),
                owner = anim.owner,
                playerName = moverName
            )
            goalCelebrationJob = viewModelScope.launch {
                delay(timing.moveMs)
                _uiState.update { it.copy(activeGoalCelebration = celebration) }
                delay(PUSHPA_GOAL_CELEBRATION_MS + 40L)
                _uiState.update { st ->
                    if (st.activeGoalCelebration?.id == celebration.id) {
                        st.copy(activeGoalCelebration = null)
                    } else st
                }
            }
        }
    }

    private fun detectRemoteMoveAnimation(
        prevPieces: List<GamePiece>,
        newPieces: List<GamePiece>,
        lastRollScore: Int,
        gameLevel: GameLevel = GameLevel.EASY
    ): BoardMoveAnimation? {
        if (prevPieces.isEmpty() || newPieces.isEmpty() || prevPieces == newPieces) return null
        val prevById = prevPieces.associateBy { it.id }
        val movedEntry = newPieces.firstOrNull { after ->
            val before = prevById[after.id] ?: return@firstOrNull false
            after.pathIndex > before.pathIndex
        } ?: return null
        val before = prevById[movedEntry.id] ?: return null
        val isReEntry = before.pathIndex == -1 && movedEntry.pathIndex == 0
        val path = JiggyEngine.pathFor(movedEntry.owner, gameLevel)
        val waypoints = if (isReEntry) {
            listOf(JiggyEngine.homeCoordFor(movedEntry.owner, gameLevel))
        } else {
            val fromIdx = before.pathIndex.coerceIn(0, path.lastIndex)
            val toIdx = movedEntry.pathIndex.coerceIn(fromIdx, path.lastIndex)
            (fromIdx..toIdx).map { path[it] }
        }
        val stepCount = if (isReEntry) 0 else (movedEntry.pathIndex - before.pathIndex)
        val inferredScore = when {
            isReEntry -> if (lastRollScore > 0) lastRollScore else 4
            stepCount >= 8 -> stepCount
            stepCount == 6 -> 6
            stepCount == 4 -> 4
            else -> stepCount.coerceIn(1, 3)
        }
        val victims = prevPieces.mapNotNull { prevP ->
            val afterP = newPieces.firstOrNull { it.id == prevP.id } ?: return@mapNotNull null
            if (prevP.pathIndex >= 0 && afterP.needsReEntry && afterP.pathIndex == -1) {
                val prevCoord = JiggyEngine.coordForPiece(prevP, gameLevel) ?: return@mapNotNull null
                CapturedVictimAnim(
                    pieceId = prevP.id,
                    owner = prevP.owner,
                    type = prevP.type,
                    coord = prevCoord
                )
            } else null
        }
        return BoardMoveAnimation(
            id = UUID.randomUUID().toString(),
            pieceId = movedEntry.id,
            owner = movedEntry.owner,
            type = movedEntry.type,
            scoreUsed = inferredScore,
            kind = moveAnimKindForScore(inferredScore, isReEntry),
            waypoints = waypoints,
            capturedVictims = victims,
            reachesGoal = movedEntry.isFinished && !before.isFinished
        )
    }

    private fun pushOnlineSyncIfNeeded(state: JiggyUiState) {
        val repo = onlineRepository ?: return
        val matchId = state.onlineMatchId ?: return
        if (!state.isOnlineMatch) return

        val winnerId = state.matchWinner?.let { w ->
            when {
                w.isDraw -> "DRAW"
                w.winningTeam == 1 -> "TEAM_1"
                w.winningTeam == 2 -> "TEAM_2"
                else -> w.winningPlayer?.name
            }
        }
        val status = if (state.matchWinner != null) OnlineMatchStatus.FINISHED else OnlineMatchStatus.ACTIVE
        val expectedDice = JiggyEngine.diceCountFor(state.gameLevel)
        val facesUp = (state.currentRoll?.faces ?: state.previewFaces)
            .take(expectedDice)
            .map { it.isFaceUp }
            .let {
                if (it.size == expectedDice) it
                else if (expectedDice == 8) List(8) { idx -> idx % 2 == 0 }
                else listOf(true, false, true, false)
            }

        viewModelScope.launch {
            repo.syncMatchStateUpdate(
                matchId = matchId,
                status = status,
                diceMode = state.preferredDiceMode,
                seatDiceModes = state.diceModeByPlayer,
                bonusTurnOnSpecial = state.bonusTurnOnSpecial,
                currentTurn = state.currentTurn,
                turnPhase = state.turnPhase,
                turnCounter = state.turnCounter,
                pendingScores = state.pendingScores,
                selectedScoreIndex = state.selectedScoreIndex,
                pendingCaptureBonusRolls = state.pendingCaptureBonusRolls,
                turnHadBonusTrigger = state.turnHadBonusTrigger,
                activeToolForTurn = state.activeToolForTurn,
                lastRollScore = state.currentRoll?.score ?: 0,
                lastRollTool = state.currentRoll?.tool ?: state.activeToolForTurn,
                lastRollFacesUp = facesUp,
                pieces = state.pieces,
                startedSeats = state.startedPlayers,
                innerUnlockedSeats = state.innerUnlockedPlayers,
                statsByPlayer = state.statsByPlayer,
                turnHistory = state.turnHistory,
                winnerId = winnerId,
                winnerName = state.matchWinner?.displayTitle,
                statusMessage = state.statusMessage,
                highlightCaptureMessage = state.highlightCaptureMessage,
                highlightInvalidTurnMessage = state.highlightInvalidTurnMessage
            )
        }
    }

    private fun recordOnlineStatsOnceIfNeeded(state: JiggyUiState) {
        val repo = onlineRepository ?: return
        val matchId = state.onlineMatchId ?: return
        val winner = state.matchWinner ?: return
        val localSeat = state.localControlledSeat ?: return
        if (!state.isOnlineMatch) return
        if (!recordedStatsMatchIds.add(matchId)) return

        val didWin = when {
            winner.isDraw -> false
            state.matchMode == MatchMode.TWO_TEAMS && winner.winningTeam != null ->
                JiggyEngine.teamOf(localSeat, state.matchMode) == winner.winningTeam
            else -> winner.winningPlayer == localSeat
        }
        val localStats = state.statsFor(localSeat)
        viewModelScope.launch {
            val persisted = prefsRepository?.preferencesFlow?.first()?.recordedOnlineMatchIds ?: emptySet()
            if (matchId in persisted) return@launch
            val res = repo.recordOnlineMatchStats(
                won = didWin,
                foursRolled = localStats.foursRolled,
                eightsRolled = localStats.eightsRolled,
                captures = localStats.captures
            )
            if (res.isSuccess) {
                prefsRepository?.markOnlineMatchStatsRecorded(matchId)
            } else {
                recordedStatsMatchIds.remove(matchId)
            }
        }
    }

    private fun isAllInStagingYard(
        pieces: List<GamePiece>,
        playerId: PlayerId,
        matchMode: MatchMode
    ): Boolean {
        val owner = JiggyEngine.controlledPieceOwner(playerId, matchMode)
        val owned = pieces.filter { it.owner == owner }
        return owned.isNotEmpty() && owned.all { it.isInStagingYard }
    }

    private fun buildPromptForWaitingRoll(
        playerName: String,
        tool: ResolvedDiceTool,
        hasStarted: Boolean,
        pendingScores: List<Int>,
        isCaptureBonus: Boolean,
        isBot: Boolean = false,
        gameLevel: GameLevel = GameLevel.EASY,
        allInStagingYard: Boolean = false
    ): String {
        val toolName = if (tool == ResolvedDiceTool.COWRIE_SHELLS) "cowrie shells" else "tamarind seeds"
        val rollVerb = if (isBot) "Fair Bot rolling $toolName" else "Roll $toolName"
        return when {
            pendingScores.isNotEmpty() -> "$playerName: $rollVerb follow-up (${pendingScores.joinToString(" + ")})"
            isCaptureBonus -> "$playerName's capture bonus — $rollVerb"
            gameLevel == GameLevel.HARD ->
                "$playerName's turn — $rollVerb (8 dice · Direct Home · 4/6/8/11/16 bonus · 7 no kill)"
            gameLevel == GameLevel.MEDIUM && allInStagingYard ->
                "$playerName's turn — $rollVerb (4 enters 2 pawns · 8 enters all 4)"
            gameLevel == GameLevel.EASY && !hasStarted ->
                "$playerName's turn — $rollVerb (need initial 4 or 8 to start)"
            isBot -> "$playerName's turn — Fair Bot casting $toolName…"
            else -> "$playerName's turn — Tap Roll to cast $toolName"
        }
    }

    fun startNewMatch(request: MatchSetupRequest) {
        rollJob?.cancel()
        botTurnJob?.cancel()
        moveAnimJob?.cancel()
        goalCelebrationJob?.cancel()
        milestoneJob?.cancel()
        onlineObserveJob?.cancel()
        onlineObserveJob = null
        hardPendingKillCancel = null
        soundEngine.stopWinnerMusic()

        val cleanedNames = PlayerId.entries.associateWith { seat ->
            request.playerNames[seat]?.trim()?.takeIf { it.isNotEmpty() } ?: seat.defaultName
        }
        val cleanTeam1 = request.team1Name.trim().ifEmpty { "Team Surya" }
        val cleanTeam2 = request.team2Name.trim().ifEmpty { "Team Chandra" }
        val sanitizedBots = (request.botPlayers intersect JiggyEngine.activePlayersFor(request.matchMode).toSet()) - PlayerId.ONE

        val resolvedDiceByPlayer = PlayerId.entries.associateWith { seat ->
            request.diceModeByPlayer[seat] ?: request.diceMode
        }

        viewModelScope.launch {
            prefsRepository?.saveLocalMatchSetup(
                matchMode = request.matchMode,
                gameLevel = request.gameLevel,
                playerNames = cleanedNames,
                team1Name = cleanTeam1,
                team2Name = cleanTeam2,
                diceMode = request.diceMode,
                bonusTurnOnSpecial = request.bonusTurnOnSpecial,
                botPlayers = sanitizedBots,
                diceModeByPlayer = resolvedDiceByPlayer
            )
        }

        val cur = _uiState.value
        _uiState.value = createInitialState(
            matchMode = request.matchMode,
            gameLevel = request.gameLevel,
            playerNames = cleanedNames,
            team1Name = cleanTeam1,
            team2Name = cleanTeam2,
            diceMode = request.diceMode,
            diceModeByPlayer = resolvedDiceByPlayer,
            bonusTurnOnSpecial = request.bonusTurnOnSpecial,
            botPlayers = sanitizedBots,
            soundEnabled = cur.soundEnabled,
            preferredGuideLanguage = cur.preferredGuideLanguage,
            appTheme = cur.appTheme,
            themeMode = cur.themeMode,
            boardStyle = cur.boardStyle,
            coinStyle = cur.coinStyle,
            hardBoardFinish = cur.hardBoardFinish,
            isPremiumSubscribed = cur.isPremiumSubscribed
        )
        scheduleBotTurnIfNeeded()
    }

    fun resetCurrentMatch() {
        val s = _uiState.value
        if (s.isOnlineMatch) return
        startNewMatch(
            MatchSetupRequest(
                matchMode = s.matchMode,
                gameLevel = s.gameLevel,
                playerNames = s.playerNames,
                team1Name = s.team1Name,
                team2Name = s.team2Name,
                diceMode = s.preferredDiceMode,
                bonusTurnOnSpecial = s.bonusTurnOnSpecial,
                botPlayers = s.botPlayers,
                diceModeByPlayer = s.diceModeByPlayer
            )
        )
    }

    fun toggleVsBot() {
        val s = _uiState.value
        if (s.isOnlineMatch) return
        val nextBots = if (s.botPlayers.isEmpty()) {
            (JiggyEngine.activePlayersFor(s.matchMode) - PlayerId.ONE).toSet()
        } else {
            emptySet()
        }
        startNewMatch(
            MatchSetupRequest(
                matchMode = s.matchMode,
                gameLevel = s.gameLevel,
                playerNames = s.playerNames,
                team1Name = s.team1Name,
                team2Name = s.team2Name,
                diceMode = s.preferredDiceMode,
                bonusTurnOnSpecial = s.bonusTurnOnSpecial,
                botPlayers = nextBots,
                diceModeByPlayer = s.diceModeByPlayer
            )
        )
    }

    fun switchLocalMatchMode(mode: MatchMode) {
        val s = _uiState.value
        if (s.isOnlineMatch || s.matchMode == mode) return
        val nextBots = if (s.botPlayers.isNotEmpty()) {
            (JiggyEngine.activePlayersFor(mode) - PlayerId.ONE).toSet()
        } else {
            emptySet()
        }
        startNewMatch(
            MatchSetupRequest(
                matchMode = mode,
                gameLevel = s.gameLevel,
                playerNames = s.playerNames,
                team1Name = s.team1Name,
                team2Name = s.team2Name,
                diceMode = s.preferredDiceMode,
                bonusTurnOnSpecial = s.bonusTurnOnSpecial,
                botPlayers = nextBots,
                diceModeByPlayer = s.diceModeByPlayer
            )
        )
    }

    fun switchLocalGameLevel(level: GameLevel) {
        val s = _uiState.value
        if (s.isOnlineMatch || s.gameLevel == level) return
        if (level == GameLevel.HARD && !s.isPremiumSubscribed) {
            _uiState.update { it.copy(showHardLevelComingSoonDialog = true) }
            return
        }
        startNewMatch(
            MatchSetupRequest(
                matchMode = s.matchMode,
                gameLevel = level,
                playerNames = s.playerNames,
                team1Name = s.team1Name,
                team2Name = s.team2Name,
                diceMode = s.preferredDiceMode,
                bonusTurnOnSpecial = s.bonusTurnOnSpecial,
                botPlayers = s.botPlayers,
                diceModeByPlayer = s.diceModeByPlayer
            )
        )
    }

    fun setHardBoardFinish(finish: HardBoardFinish) {
        _uiState.update { it.copy(hardBoardFinish = finish) }
        viewModelScope.launch {
            prefsRepository?.saveHardBoardFinish(finish)
        }
    }

    fun setShowSetupDialog(show: Boolean) {
        _uiState.update { it.copy(showSetupDialog = show) }
    }

    fun setShowRulesDialog(show: Boolean) {
        _uiState.update { it.copy(showRulesDialog = show) }
    }

    fun setShowHistorySheet(show: Boolean) {
        _uiState.update { it.copy(showHistorySheet = show) }
    }

    fun toggleSoundEnabled() {
        val next = !_uiState.value.soundEnabled
        soundEngine.isSoundEnabled = next
        _uiState.update { it.copy(soundEnabled = next) }
        viewModelScope.launch {
            prefsRepository?.saveSoundEnabled(next)
        }
    }

    fun setGuideLanguage(language: GuideLanguage) {
        _uiState.update { it.copy(preferredGuideLanguage = language) }
        viewModelScope.launch {
            prefsRepository?.savePreferredGuideLanguage(language.name)
        }
    }

    fun setShowAppearanceDialog(show: Boolean) {
        _uiState.update { it.copy(showAppearanceDialog = show) }
    }

    fun setAppTheme(theme: JiggyAppTheme) {
        _uiState.update { it.copy(appTheme = theme) }
        viewModelScope.launch {
            prefsRepository?.saveAppTheme(theme)
        }
    }

    fun setThemeMode(mode: ThemeModePreference) {
        _uiState.update { it.copy(themeMode = mode) }
        viewModelScope.launch {
            prefsRepository?.saveThemeMode(mode)
        }
    }

    fun setShowPremiumDialog(show: Boolean) {
        _uiState.update { it.copy(showPremiumDialog = show) }
    }

    fun setShowHardLevelComingSoonDialog(show: Boolean) {
        _uiState.update { it.copy(showHardLevelComingSoonDialog = show) }
    }

    fun updatePremiumEntitlement(isPremium: Boolean) {
        val effectivePremium = isPremium || PremiumBillingState.isNewYearLaunchPromoActive()
        if (!effectivePremium) {
            voiceChatManager?.setMicMuted(true, false)
            voiceChatManager?.setSpeakerMuted(true)
        }
        _uiState.update { cur ->
            val nextBoard = if (!effectivePremium && cur.boardStyle.isPremium) BoardStyle.GREEN_MARBLE_BRASS else cur.boardStyle
            val nextCoin = if (!effectivePremium && cur.coinStyle.isPremium) CoinStyle.LACQUERED_CROWN else cur.coinStyle
            cur.copy(
                isPremiumSubscribed = effectivePremium,
                boardStyle = nextBoard,
                coinStyle = nextCoin,
                isMicMuted = if (!effectivePremium) true else cur.isMicMuted,
                showChatSheet = if (!effectivePremium) false else cur.showChatSheet
            )
        }
    }

    fun setBoardStyle(style: BoardStyle) {
        if (style.isPremium && !_uiState.value.isPremiumSubscribed) {
            _uiState.update { it.copy(showPremiumDialog = true) }
            return
        }
        _uiState.update { it.copy(boardStyle = style) }
        viewModelScope.launch {
            prefsRepository?.saveBoardStyle(style)
        }
    }

    fun setCoinStyle(style: CoinStyle) {
        if (style.isPremium && !_uiState.value.isPremiumSubscribed) {
            _uiState.update { it.copy(showPremiumDialog = true) }
            return
        }
        _uiState.update { it.copy(coinStyle = style) }
        viewModelScope.launch {
            prefsRepository?.saveCoinStyle(style)
        }
    }

    fun sendEmojiReaction(emoji: String) {
        val state = _uiState.value
        val seat = state.localControlledSeat ?: state.currentTurn
        val name = state.effectivePlayerName(seat)
        soundEngine.playEmojiPop()
        if (state.isOnlineMatch && !state.onlineMatchId.isNullOrBlank() && onlineRepository != null) {
            viewModelScope.launch {
                onlineRepository.sendReaction(
                    matchId = state.onlineMatchId,
                    senderSeat = seat,
                    senderName = name,
                    emoji = emoji
                )
            }
        } else {
            emitFloatingReaction(
                senderSeat = seat,
                senderName = name,
                emoji = emoji,
                id = UUID.randomUUID().toString()
            )
        }
    }

    private fun emitFloatingReaction(
        senderSeat: PlayerId,
        senderName: String,
        emoji: String,
        id: String
    ) {
        val reaction = ActiveEmojiReaction(
            id = id,
            senderSeat = senderSeat,
            senderName = senderName,
            emoji = emoji,
            createdAtMs = System.currentTimeMillis()
        )
        _uiState.update { st ->
            st.copy(activeReactions = (st.activeReactions + reaction).takeLast(10))
        }
        viewModelScope.launch {
            delay(3200L)
            _uiState.update { st ->
                st.copy(activeReactions = st.activeReactions.filterNot { it.id == id })
            }
        }
    }

    fun setShowChatSheet(show: Boolean) {
        if (show && !_uiState.value.isPremiumSubscribed) {
            _uiState.update { it.copy(showPremiumDialog = true) }
            return
        }
        _uiState.update {
            it.copy(
                showChatSheet = show,
                unreadChatCount = if (show) 0 else it.unreadChatCount
            )
        }
    }

    fun sendMatchChatMessage(rawMessage: String) {
        val state = _uiState.value
        if (!state.isPremiumSubscribed) {
            _uiState.update { it.copy(showPremiumDialog = true, showChatSheet = false) }
            return
        }
        val clean = rawMessage.trim().take(200)
        if (clean.isEmpty()) return
        val matchId = state.onlineMatchId
        val seat = state.localControlledSeat ?: state.currentTurn
        val name = state.effectivePlayerName(seat)
        if (state.isOnlineMatch && !matchId.isNullOrBlank() && onlineRepository != null) {
            viewModelScope.launch {
                onlineRepository.sendChatMessage(
                    matchId = matchId,
                    senderSeat = seat,
                    senderName = name,
                    message = clean
                )
            }
        }
    }

    fun toggleMicMuted(hasRecordPermission: Boolean) {
        if (!_uiState.value.isPremiumSubscribed) {
            _uiState.update { it.copy(showPremiumDialog = true) }
            return
        }
        val currentMuted = _uiState.value.isMicMuted
        val wantMuted = !currentMuted
        val mgr = voiceChatManager ?: return
        val applied = mgr.setMicMuted(wantMuted, hasRecordPermission)
        if (!wantMuted && !applied) {
            _uiState.update {
                it.copy(
                    isMicMuted = true,
                    statusMessage = "Microphone permission is needed to unmute voice chat"
                )
            }
        } else {
            _uiState.update { it.copy(isMicMuted = wantMuted) }
        }
    }

    fun toggleSpeakerMuted() {
        if (!_uiState.value.isPremiumSubscribed) {
            _uiState.update { it.copy(showPremiumDialog = true) }
            return
        }
        val wantMuted = !_uiState.value.isSpeakerMuted
        voiceChatManager?.setSpeakerMuted(wantMuted)
        _uiState.update { it.copy(isSpeakerMuted = wantMuted) }
    }

    fun toggleLoudspeaker() {
        if (!_uiState.value.isPremiumSubscribed) {
            _uiState.update { it.copy(showPremiumDialog = true) }
            return
        }
        val wantLoudspeaker = !_uiState.value.isLoudspeakerEnabled
        voiceChatManager?.setLoudspeakerEnabled(wantLoudspeaker)
        _uiState.update {
            it.copy(
                isLoudspeakerEnabled = wantLoudspeaker,
                isSpeakerMuted = if (wantLoudspeaker && it.isSpeakerMuted) false else it.isSpeakerMuted
            )
        }
    }

    override fun onCleared() {
        rollJob?.cancel()
        botTurnJob?.cancel()
        moveAnimJob?.cancel()
        goalCelebrationJob?.cancel()
        milestoneJob?.cancel()
        onlineObserveJob?.cancel()
        reactionsObserveJob?.cancel()
        chatMessagesObserveJob?.cancel()
        voiceStatesObserveJob?.cancel()
        voicePacketsObserveJob?.cancel()
        heartbeatJob?.cancel()
        disconnectTickerJob?.cancel()
        voiceChatManager?.release()
        soundEngine.release()
        super.onCleared()
    }

    companion object {
        const val DISCONNECT_GRACE_PERIOD_MS = 60_000L
        const val ONLINE_HEARTBEAT_INTERVAL_MS = 12_000L
        const val STALE_HEARTBEAT_THRESHOLD_MS = 26_000L
    }
}
