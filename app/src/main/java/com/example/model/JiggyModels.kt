package com.example.model

import androidx.compose.ui.graphics.Color
import com.example.guide.GuideLanguage
import com.example.ui.theme.PlayerFourTeal
import com.example.ui.theme.PlayerFourTealDark
import com.example.ui.theme.PlayerFourTealLight
import com.example.ui.theme.PlayerOneCrimson
import com.example.ui.theme.PlayerOneCrimsonDark
import com.example.ui.theme.PlayerOneCrimsonLight
import com.example.ui.theme.PlayerThreeAmber
import com.example.ui.theme.PlayerThreeAmberDark
import com.example.ui.theme.PlayerThreeAmberLight
import com.example.ui.theme.PlayerTwoSapphire
import com.example.ui.theme.PlayerTwoSapphireDark
import com.example.ui.theme.PlayerTwoSapphireLight

enum class PlayerId(
    val seatTitle: String,
    val homeLabel: String,
    val defaultName: String
) {
    ONE("Bottom", "P1", "Player 1"),
    TWO("Top", "P2", "Player 2"),
    THREE("Right", "P3", "Player 3"),
    FOUR("Left", "P4", "Player 4");

    fun opponent(): PlayerId = if (this == ONE) TWO else ONE
}

data class PlayerPalette(
    val main: Color,
    val dark: Color,
    val light: Color
)

fun paletteForPlayer(playerId: PlayerId): PlayerPalette = when (playerId) {
    PlayerId.ONE -> PlayerPalette(PlayerOneCrimson, PlayerOneCrimsonDark, PlayerOneCrimsonLight)
    PlayerId.TWO -> PlayerPalette(PlayerTwoSapphire, PlayerTwoSapphireDark, PlayerTwoSapphireLight)
    PlayerId.THREE -> PlayerPalette(PlayerThreeAmber, PlayerThreeAmberDark, PlayerThreeAmberLight)
    PlayerId.FOUR -> PlayerPalette(PlayerFourTeal, PlayerFourTealDark, PlayerFourTealLight)
}

fun paletteForSeat(playerId: PlayerId, matchMode: MatchMode): PlayerPalette =
    if (matchMode == MatchMode.TWO_TEAMS) {
        when (playerId) {
            PlayerId.ONE, PlayerId.THREE -> paletteForPlayer(PlayerId.ONE)
            PlayerId.TWO, PlayerId.FOUR -> paletteForPlayer(PlayerId.TWO)
        }
    } else {
        paletteForPlayer(playerId)
    }

enum class MatchMode(val title: String, val shortBadge: String, val playerCount: Int) {
    TWO_PLAYERS("2 Players", "2P", 2),
    THREE_PLAYERS("3 Players", "3P", 3),
    FOUR_PLAYERS("4 Players", "4P", 4),
    TWO_TEAMS("2 Teams (2v2)", "2v2", 4)
}

enum class GameLevel(
    val title: String,
    val shortBadge: String,
    val subtitle: String
) {
    EASY(
        title = "Easy Level",
        shortBadge = "Easy",
        subtitle = "Classic start at Home · 5 Safe Houses · Open Inner Ring"
    ),
    MEDIUM(
        title = "Medium Level",
        shortBadge = "Medium",
        subtitle = "Ludo entry (4→2, 8→4) · 9 Safe Houses · Capture to unlock inner"
    ),
    HARD(
        title = "Hard Level",
        shortBadge = "Hard • PRO",
        subtitle = "Pedda Asta Chamma · 9×9 Gold & Silver · 8 Pawns · 8 Shells/Seeds"
    );

    companion object {
        fun fromKey(raw: String?): GameLevel =
            entries.firstOrNull { it.name.equals(raw, ignoreCase = true) } ?: EASY
    }
}

enum class HardBoardFinish(val label: String) {
    GOLD("Gold"),
    SILVER("Silver")
}

enum class PieceType {
    PAWN,
    KING
}

enum class JuvvaRank(val size: Int, val shortLabel: String, val displayLabel: String) {
    SINGLE(1, "", "Pawn"),
    SMALL_JUVVA(2, "J2", "Chinna Juvva"),
    BIG_JUVVA(4, "J4", "Big Juvva")
}

enum class DiceMode {
    COWRIE_SHELLS,
    TAMARIND_SEEDS,
    RANDOM_SHUFFLE
}

enum class ResolvedDiceTool {
    COWRIE_SHELLS,
    TAMARIND_SEEDS
}

enum class TurnPhase {
    ROLLING,
    MOVING
}

data class BoardCoord(
    val row: Int,
    val col: Int
)

enum class SafeHouseKind {
    NONE,
    SIDE_SAFE,
    INNER_SAFE,
    CENTER_GOAL
}

data class GamePiece(
    val id: String,
    val owner: PlayerId,
    val type: PieceType,
    val label: String,
    val pathIndex: Int = 0, // -1 = staging yard (needsReEntry=false) or captured waiting (needsReEntry=true); 0 = Home; 1..23/79 = track; 24/80 = Center Goal
    val needsReEntry: Boolean = false,
    val isFinished: Boolean = false,
    val juvvaGroupId: String? = null,
    val juvvaRank: JuvvaRank = JuvvaRank.SINGLE
) {
    val isInStagingYard: Boolean get() = !needsReEntry && pathIndex == -1 && !isFinished
    val isCapturedWaiting: Boolean get() = needsReEntry && pathIndex == -1 && !isFinished
    val isAtHome: Boolean get() = !needsReEntry && pathIndex == 0 && !isFinished
    val isActiveOnBoard: Boolean get() = !needsReEntry && pathIndex >= 0 && !isFinished
}

data class DieFace(
    val index: Int,
    val isFaceUp: Boolean,
    val rotationDeg: Float,
    val offsetXFraction: Float,
    val offsetYFraction: Float
)

data class RollResult(
    val tool: ResolvedDiceTool,
    val faces: List<DieFace>,
    val score: Int,
    val allSameSide: Boolean,
    val scoreChoices: List<Int> = listOf(score)
) {
    val faceUpCount: Int get() = faces.count { it.isFaceUp }
    val faceDownCount: Int get() = faces.count { !it.isFaceUp }
    val requiresScoreChoice: Boolean get() = scoreChoices.size > 1
}

data class LegalMove(
    val pieceId: String,
    val scoreUsed: Int,
    val consumedScores: List<Int> = listOf(scoreUsed),
    val producedScores: List<Int> = emptyList(),
    val isReEntry: Boolean,
    val isYardEntry: Boolean = false,
    val additionalEnteringPieceIds: List<String> = emptyList(),
    val groupMemberIds: List<String> = emptyList(),
    val fromPathIndex: Int,
    val toPathIndex: Int,
    val stepPath: List<BoardCoord>,
    val targetCoord: BoardCoord,
    val capturedPieceIds: List<String>,
    val reachesGoal: Boolean
) {
    val allMovingPieceIds: List<String>
        get() = buildList {
            add(pieceId)
            addAll(additionalEnteringPieceIds)
            addAll(groupMemberIds)
        }.distinct()
    val isJuvvaMove: Boolean get() = groupMemberIds.isNotEmpty()
}

data class TurnHistoryEntry(
    val turnNumber: Int,
    val playerId: PlayerId,
    val playerName: String,
    val roll: RollResult,
    val movedPieceLabel: String?,
    val movedPieceType: PieceType?,
    val actionSummary: String,
    val capturedCount: Int,
    val grantedBonusRoll: Boolean,
    val wasInvalidated: Boolean = false
)

data class PlayerStats(
    val playerId: PlayerId,
    val displayName: String,
    val rosterSubtitle: String,
    val totalRolls: Int = 0,
    val totalStepsMoved: Int = 0,
    val captures: Int = 0,
    val specialRolls: Int = 0,
    val foursRolled: Int = 0,
    val eightsRolled: Int = 0
)

data class MatchWinner(
    val winningTeam: Int? = null, // 1 or 2 for TWO_TEAMS
    val winningPlayer: PlayerId? = null,
    val displayTitle: String,
    val isDraw: Boolean = false,
    val drawReason: String? = null
)

data class TurnSnapshot(
    val pieces: List<GamePiece>,
    val startedPlayers: Set<PlayerId>,
    val innerUnlockedPlayers: Set<PlayerId> = emptySet(),
    val statsByPlayer: Map<PlayerId, PlayerStats>
)

data class MatchSetupRequest(
    val matchMode: MatchMode,
    val gameLevel: GameLevel = GameLevel.EASY,
    val playerNames: Map<PlayerId, String>,
    val team1Name: String,
    val team2Name: String,
    val diceMode: DiceMode,
    val bonusTurnOnSpecial: Boolean,
    val botPlayers: Set<PlayerId> = emptySet(),
    val diceModeByPlayer: Map<PlayerId, DiceMode> = emptyMap()
)

data class JiggyUiState(
    val matchMode: MatchMode = MatchMode.TWO_PLAYERS,
    val gameLevel: GameLevel = GameLevel.EASY,
    val activePlayers: List<PlayerId> = listOf(PlayerId.ONE, PlayerId.TWO),
    val playerNames: Map<PlayerId, String> = mapOf(
        PlayerId.ONE to "Player 1",
        PlayerId.TWO to "Player 2",
        PlayerId.THREE to "Player 3",
        PlayerId.FOUR to "Player 4"
    ),
    val team1Name: String = "Team Surya",
    val team2Name: String = "Team Chandra",
    val preferredDiceMode: DiceMode = DiceMode.COWRIE_SHELLS,
    val diceModeByPlayer: Map<PlayerId, DiceMode> = mapOf(
        PlayerId.ONE to DiceMode.COWRIE_SHELLS,
        PlayerId.TWO to DiceMode.COWRIE_SHELLS,
        PlayerId.THREE to DiceMode.COWRIE_SHELLS,
        PlayerId.FOUR to DiceMode.COWRIE_SHELLS
    ),
    val bonusTurnOnSpecial: Boolean = true,
    val pieces: List<GamePiece> = emptyList(),
    val startedPlayers: Set<PlayerId> = emptySet(),
    val innerUnlockedPlayers: Set<PlayerId> = emptySet(),
    val currentTurn: PlayerId = PlayerId.ONE,
    val turnPhase: TurnPhase = TurnPhase.ROLLING,
    val turnCounter: Int = 1,
    val pendingScores: List<Int> = emptyList(),
    val selectedScoreIndex: Int = 0,
    val pendingCaptureBonusRolls: Int = 0,
    val turnHadBonusTrigger: Boolean = false,
    val turnSnapshot: TurnSnapshot? = null,
    val activeToolForTurn: ResolvedDiceTool = ResolvedDiceTool.COWRIE_SHELLS,
    val isRolling: Boolean = false,
    val previewFaces: List<DieFace> = emptyList(),
    val currentRoll: RollResult? = null,
    val legalMoves: List<LegalMove> = emptyList(),
    val playableScoreIndices: Set<Int> = emptySet(),
    val selectedPieceId: String? = null,
    val turnHistory: List<TurnHistoryEntry> = emptyList(),
    val statsByPlayer: Map<PlayerId, PlayerStats> = emptyMap(),
    val matchWinner: MatchWinner? = null,
    val statusMessage: String = "Roll the cowrie shells to begin!",
    val highlightCaptureMessage: String? = null,
    val highlightInvalidTurnMessage: String? = null,
    val showSetupDialog: Boolean = false,
    val showRulesDialog: Boolean = false,
    val showHistorySheet: Boolean = false,
    val botPlayers: Set<PlayerId> = emptySet(),
    // Online match context (null when playing Local Pass & Play)
    val isOnlineMatch: Boolean = false,
    val onlineMatchId: String? = null,
    val onlineMatchStatus: OnlineMatchStatus? = null,
    val onlineHostUid: String? = null,
    val onlineMaxPlayers: Int = 2,
    val localControlledSeat: PlayerId? = null,
    val localUserUid: String? = null,
    val onlineSeatUids: Map<PlayerId, String> = emptyMap(),
    val inviteCode: String? = null,
    val onlineDisconnectedSeats: Map<PlayerId, Long> = emptyMap(),
    val onlineAbandonedSeats: Set<PlayerId> = emptySet(),
    val onlineBotControlledSeats: Map<PlayerId, String> = emptyMap(),
    val disconnectCountdownSecondsBySeat: Map<PlayerId, Int> = emptyMap(),
    val pendingTeammateBotOfferSeat: PlayerId? = null,
    // Audio, Voice Chat, Emoji Reactions & Guide Language
    val soundEnabled: Boolean = true,
    val isMicMuted: Boolean = true,
    val isSpeakerMuted: Boolean = false,
    val isLoudspeakerEnabled: Boolean = true,
    val voiceParticipants: List<VoiceParticipantState> = emptyList(),
    val chatMessages: List<MatchChatMessage> = emptyList(),
    val unreadChatCount: Int = 0,
    val showChatSheet: Boolean = false,
    val activeReactions: List<ActiveEmojiReaction> = emptyList(),
    val preferredGuideLanguage: GuideLanguage = GuideLanguage.ENGLISH,
    val appTheme: JiggyAppTheme = JiggyAppTheme.EMERALD_PALACE,
    val themeMode: ThemeModePreference = ThemeModePreference.SYSTEM,
    val boardStyle: BoardStyle = BoardStyle.GREEN_MARBLE_BRASS,
    val coinStyle: CoinStyle = CoinStyle.LACQUERED_CROWN,
    val hardBoardFinish: HardBoardFinish = HardBoardFinish.GOLD,
    val pendingRollChoiceOptions: List<Int> = emptyList(),
    val showAppearanceDialog: Boolean = false,
    // Premium Subscription & Hard Level (Pedda Asta Chamma) preview
    val isPremiumSubscribed: Boolean = com.example.billing.PremiumBillingState.isNewYearLaunchPromoActive(),
    val showPremiumDialog: Boolean = false,
    val showHardLevelComingSoonDialog: Boolean = false,
    // Ephemeral UI-only move, stabbing capture, and Pushpa Goal celebration animations
    val activeMoveAnimation: BoardMoveAnimation? = null,
    val activeGoalCelebration: PushpaGoalCelebration? = null
) {
    fun isBot(id: PlayerId): Boolean =
        (!isOnlineMatch && id in botPlayers) || (isOnlineMatch && id in onlineBotControlledSeats)
    val isBotTurn: Boolean get() = isBot(currentTurn)
    val isLocalControlledBotTurn: Boolean
        get() = isOnlineMatch &&
            onlineMatchStatus == OnlineMatchStatus.ACTIVE &&
            localUserUid != null &&
            onlineBotControlledSeats[currentTurn] == localUserUid &&
            currentTurn !in onlineAbandonedSeats
    val isCurrentTurnWaitingForDisconnectedPlayer: Boolean
        get() = isOnlineMatch &&
            onlineMatchStatus == OnlineMatchStatus.ACTIVE &&
            currentTurn in onlineDisconnectedSeats &&
            currentTurn !in onlineBotControlledSeats &&
            currentTurn !in onlineAbandonedSeats
    fun diceModeFor(id: PlayerId): DiceMode = diceModeByPlayer[id] ?: preferredDiceMode
    fun playerName(id: PlayerId): String = playerNames[id] ?: id.defaultName
    fun effectivePlayerName(id: PlayerId): String {
        val raw = playerName(id)
        return if (isBot(id) && raw == id.defaultName) {
            if (matchMode == MatchMode.TWO_PLAYERS) "Asta Chamma Bot" else "Bot ${id.homeLabel}"
        } else {
            raw
        }
    }
    fun teamName(team: Int): String = if (team == 1) team1Name else team2Name
    fun hasStarted(id: PlayerId): Boolean = id in startedPlayers
    fun hasUnlockedInner(id: PlayerId): Boolean {
        if (gameLevel != GameLevel.MEDIUM && gameLevel != GameLevel.HARD) return true
        val owner = if (matchMode == MatchMode.TWO_TEAMS) {
            when (id) {
                PlayerId.ONE, PlayerId.THREE -> PlayerId.ONE
                PlayerId.TWO, PlayerId.FOUR -> PlayerId.TWO
            }
        } else {
            id
        }
        if (owner in innerUnlockedPlayers) return true
        val outerLastIndex = if (gameLevel == GameLevel.HARD) 31 else 15
        return pieces.any { p ->
            p.owner == owner && (p.isFinished || p.pathIndex > outerLastIndex)
        }
    }
    fun statsFor(id: PlayerId): PlayerStats = statsByPlayer[id]
        ?: PlayerStats(id, effectivePlayerName(id), id.seatTitle)
    val winner: PlayerId? get() = matchWinner?.winningPlayer
    val activeScore: Int? get() = pendingScores.getOrNull(selectedScoreIndex)
    val isLocalPlayersTurn: Boolean
        get() = !isBotTurn &&
            !isCurrentTurnWaitingForDisconnectedPlayer &&
            pendingTeammateBotOfferSeat == null &&
            (!isOnlineMatch || (onlineMatchStatus == OnlineMatchStatus.ACTIVE && localControlledSeat == currentTurn))
}

enum class MoveAnimKind {
    WALK,
    RUN,
    JUMP,
    RE_ENTRY
}

fun moveAnimKindForScore(scoreUsed: Int, isReEntry: Boolean): MoveAnimKind = when {
    isReEntry -> MoveAnimKind.RE_ENTRY
    scoreUsed >= 8 -> MoveAnimKind.JUMP
    scoreUsed == 4 || scoreUsed == 6 -> MoveAnimKind.RUN
    else -> MoveAnimKind.WALK
}

data class CapturedVictimAnim(
    val pieceId: String,
    val owner: PlayerId,
    val type: PieceType,
    val coord: BoardCoord
)

data class BoardMoveAnimation(
    val id: String,
    val pieceId: String,
    val owner: PlayerId,
    val type: PieceType,
    val scoreUsed: Int,
    val kind: MoveAnimKind,
    val waypoints: List<BoardCoord>,
    val capturedVictims: List<CapturedVictimAnim> = emptyList(),
    val reachesGoal: Boolean = false
)

data class PushpaGoalCelebration(
    val id: String,
    val owner: PlayerId,
    val playerName: String
)

data class ActiveEmojiReaction(
    val id: String,
    val senderSeat: PlayerId,
    val senderName: String,
    val emoji: String,
    val createdAtMs: Long
)

enum class GameMilestone(val bypassCooldown: Boolean = false) {
    PLACED_FOUR_OR_EIGHT(bypassCooldown = false),
    CAPTURED_CROWN(bypassCooldown = false),
    REACHED_GOAL(bypassCooldown = false),
    MATCH_WON(bypassCooldown = true)
}
