package com.example.model

import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.PropertyName
import com.google.firebase.firestore.ServerTimestamp
import java.util.Calendar
import java.util.Locale
import java.util.TimeZone

enum class OnlineStatus {
    ONLINE,
    IN_GAME,
    OFFLINE
}

enum class OnlineMatchStatus {
    WAITING,
    ACTIVE,
    FINISHED
}

enum class FriendInviteStatus {
    PENDING,
    ACCEPTED,
    DECLINED,
    EXPIRED
}

enum class FriendRequestStatus {
    PENDING,
    ACCEPTED,
    DECLINED,
    EXPIRED
}

enum class RankingPeriod(
    val shortLabel: String,
    val title: String,
    val honorName: String,
    val honorSubtitle: String
) {
    LIFETIME("Lifetime", "Lifetime Legend", "Royal Throne", "All-Time Win Leader"),
    YEAR("Year", "Player of the Year", "Imperial Crown", "Yearly Win Leader"),
    MONTH("Month", "Player of the Month", "Sovereign Scepter", "Monthly Win Leader"),
    WEEK("Week", "Player of the Week", "Golden Crest", "Weekly Win Leader"),
    DAY("Day", "Player of the Day", "Radiant Medal", "Daily Win Leader")
}

data class UtcPeriodKeys(
    val dayKey: String,
    val weekKey: String,
    val monthKey: String,
    val yearKey: String
) {
    companion object {
        fun current(): UtcPeriodKeys {
            val cal = Calendar.getInstance(TimeZone.getTimeZone("UTC")).apply {
                firstDayOfWeek = Calendar.MONDAY
                minimalDaysInFirstWeek = 4
            }
            val year = cal.get(Calendar.YEAR)
            val month = cal.get(Calendar.MONTH) + 1
            val day = cal.get(Calendar.DAY_OF_MONTH)
            val week = cal.get(Calendar.WEEK_OF_YEAR)
            val weekYear = if (month == 1 && week >= 52) year - 1 else if (month == 12 && week == 1) year + 1 else year
            return UtcPeriodKeys(
                dayKey = String.format(Locale.US, "%04d-%02d-%02d", year, month, day),
                weekKey = String.format(Locale.US, "%04d-W%02d", weekYear, week),
                monthKey = String.format(Locale.US, "%04d-%02d", year, month),
                yearKey = String.format(Locale.US, "%04d", year)
            )
        }
    }
}

@Keep
@IgnoreExtraProperties
data class PlayerProfile(
    @DocumentId val id: String = "",
    val userId: String = "",
    val displayName: String = "",
    val onlineStatus: String = OnlineStatus.ONLINE.name,
    val currentMatchId: String? = null,
    val hasConfirmedName: Boolean = false,
    val publicLeaderboard: Boolean = true,
    val gamesPlayed: Int = 0,
    val gamesWon: Int = 0,
    val totalFours: Int = 0,
    val totalEights: Int = 0,
    val totalCaptures: Int = 0,
    val dayKey: String = "",
    val dayWins: Int = 0,
    val weekKey: String = "",
    val weekWins: Int = 0,
    val monthKey: String = "",
    val monthWins: Int = 0,
    val yearKey: String = "",
    val yearWins: Int = 0,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
    @ServerTimestamp val lastSeenAt: Timestamp? = null
) {
    fun resolvedStatus(): OnlineStatus =
        enumValues<OnlineStatus>().firstOrNull { it.name == onlineStatus } ?: OnlineStatus.OFFLINE

    fun winsForPeriod(period: RankingPeriod, keys: UtcPeriodKeys = UtcPeriodKeys.current()): Int = when (period) {
        RankingPeriod.LIFETIME -> gamesWon
        RankingPeriod.YEAR -> if (yearKey == keys.yearKey) yearWins else 0
        RankingPeriod.MONTH -> if (monthKey == keys.monthKey) monthWins else 0
        RankingPeriod.WEEK -> if (weekKey == keys.weekKey) weekWins else 0
        RankingPeriod.DAY -> if (dayKey == keys.dayKey) dayWins else 0
    }
}

data class RankedPlayerRow(
    val rank: Int,
    val profile: PlayerProfile,
    val periodWins: Int,
    val earnedHonors: List<RankingPeriod>
)

@Keep
@IgnoreExtraProperties
data class FriendEntry(
    @DocumentId val id: String = "",
    val friendUid: String = "",
    val displayName: String = "",
    val addedFromMatchId: String? = null,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

data class FriendWithPresence(
    val entry: FriendEntry,
    val liveStatus: OnlineStatus,
    val liveDisplayName: String,
    val currentMatchId: String?
)

@Keep
@IgnoreExtraProperties
data class FriendRequestEntry(
    @DocumentId val id: String = "",
    val senderUid: String = "",
    val senderName: String = "",
    val recipientUid: String = "",
    val recipientName: String = "",
    val matchId: String = "",
    val status: String = FriendRequestStatus.PENDING.name,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    fun resolvedStatus(): FriendRequestStatus =
        enumValues<FriendRequestStatus>().firstOrNull { it.name == status } ?: FriendRequestStatus.PENDING
}

@Keep
@IgnoreExtraProperties
data class FriendMatchInvite(
    @DocumentId val id: String = "",
    val senderUid: String = "",
    val senderName: String = "",
    val recipientUid: String = "",
    val matchId: String = "",
    val inviteCode: String = "",
    val matchMode: String = MatchMode.TWO_PLAYERS.name,
    val gameLevel: String = GameLevel.EASY.name,
    val sourceMatchId: String? = null,
    val status: String = FriendInviteStatus.PENDING.name,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    fun resolvedMode(): MatchMode =
        enumValues<MatchMode>().firstOrNull { it.name == matchMode } ?: MatchMode.TWO_PLAYERS

    fun resolvedGameLevel(): GameLevel =
        enumValues<GameLevel>().firstOrNull { it.name == gameLevel } ?: GameLevel.EASY

    fun resolvedStatus(): FriendInviteStatus =
        enumValues<FriendInviteStatus>().firstOrNull { it.name == status } ?: FriendInviteStatus.PENDING
}

/**
 * Owner-only single-active-device session stored in `userSessions/{uid}`.
 * Shared by Android, Web (123pdfworld.com), and Windows (.exe) clients using the same Firebase Auth account.
 */
data class ActiveDeviceSession(
    val activeSessionId: String = "",
    val platform: String = "ANDROID",
    val deviceName: String = "Android Device",
    val premiumActive: Boolean? = null,
    val premiumPlanId: String? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

data class OnlineMatchRoom(
    val id: String = "",
    val hostUid: String = "",
    val inviteCode: String = "",
    val randomPublic: Boolean = false,
    val matchMode: MatchMode = MatchMode.TWO_PLAYERS,
    val gameLevel: GameLevel = GameLevel.EASY,
    val maxPlayers: Int = 2,
    val diceMode: DiceMode = DiceMode.COWRIE_SHELLS,
    val seatDiceModes: Map<PlayerId, DiceMode> = emptyMap(),
    val bonusTurnOnSpecial: Boolean = true,
    val status: OnlineMatchStatus = OnlineMatchStatus.WAITING,
    val memberUids: List<String> = emptyList(),
    val seatUids: Map<PlayerId, String> = emptyMap(),
    val seatNames: Map<PlayerId, String> = emptyMap(),
    val team1Name: String = "Team Surya",
    val team2Name: String = "Team Chandra",
    val currentTurn: PlayerId = PlayerId.ONE,
    val turnPhase: TurnPhase = TurnPhase.ROLLING,
    val turnCounter: Int = 1,
    val pendingScores: List<Int> = emptyList(),
    val selectedScoreIndex: Int = 0,
    val pendingCaptureBonusRolls: Int = 0,
    val turnHadBonusTrigger: Boolean = false,
    val activeToolForTurn: ResolvedDiceTool = ResolvedDiceTool.COWRIE_SHELLS,
    val lastRollScore: Int = 0,
    val lastRollTool: ResolvedDiceTool = ResolvedDiceTool.COWRIE_SHELLS,
    val lastRollFacesUp: List<Boolean> = listOf(true, false, true, false),
    val pieces: List<GamePiece> = emptyList(),
    val startedSeats: Set<PlayerId> = emptySet(),
    val innerUnlockedSeats: Set<PlayerId> = emptySet(),
    val statsByPlayer: Map<PlayerId, PlayerStats> = emptyMap(),
    val turnHistory: List<TurnHistoryEntry> = emptyList(),
    val winnerId: String? = null,
    val winnerName: String? = null,
    val statusMessage: String = "",
    val highlightCaptureMessage: String? = null,
    val highlightInvalidTurnMessage: String? = null,
    val seatHeartbeats: Map<PlayerId, Long> = emptyMap(),
    val disconnectedSeats: Map<PlayerId, Long> = emptyMap(),
    val abandonedSeats: Set<PlayerId> = emptySet(),
    val botControlledSeats: Map<PlayerId, String> = emptyMap(),
    val createdAt: Timestamp? = null,
    val updatedAt: Timestamp? = null
) {
    fun seatForUid(uid: String): PlayerId? =
        seatUids.entries.firstOrNull { it.value == uid }?.key

    fun clickableInviteUrl(): String = buildClickableInviteUrl(matchId = id, inviteCode = inviteCode)
    fun shareInviteUri(): String = clickableInviteUrl()
    fun deepLinkUri(): String = "astachamma://join/$id"

    fun buildShareMessage(): String = buildShareInviteMessage(
        matchId = id,
        inviteCode = inviteCode,
        gameLevel = gameLevel,
        matchMode = matchMode
    )

    companion object {
        const val INVITE_WEB_HOST = "123pdfworld.com"
        const val INVITE_WEB_PATH = "/astachamma/join"
        const val PLAY_STORE_URL = "https://play.google.com/store/apps/details?id=com.aistudio.jiggyboard.svsiwn"

        private val VALID_MATCH_ID_REGEX = Regex("^[a-zA-Z0-9_-]{1,128}$")
        private val VALID_INVITE_CODE_REGEX = Regex("^[A-Z0-9]{4,16}$")

        fun buildClickableInviteUrl(matchId: String?, inviteCode: String?): String {
            val cleanCode = inviteCode?.trim()?.uppercase()?.filter { it.isLetterOrDigit() }.orEmpty()
            val cleanMatch = matchId?.trim().orEmpty()
            val params = buildList {
                if (cleanCode.matches(VALID_INVITE_CODE_REGEX)) add("code=$cleanCode")
                if (cleanMatch.matches(VALID_MATCH_ID_REGEX)) add("match=$cleanMatch")
            }
            return if (params.isEmpty()) {
                "https://$INVITE_WEB_HOST$INVITE_WEB_PATH"
            } else {
                "https://$INVITE_WEB_HOST$INVITE_WEB_PATH?${params.joinToString("&")}"
            }
        }

        fun buildShareInviteMessage(
            matchId: String?,
            inviteCode: String?,
            gameLevel: GameLevel = GameLevel.EASY,
            matchMode: MatchMode = MatchMode.TWO_PLAYERS
        ): String {
            val link = buildClickableInviteUrl(matchId, inviteCode)
            val cleanCode = inviteCode?.trim()?.uppercase().orEmpty()
            val codeLine = if (cleanCode.isNotEmpty()) "\nInvite Code: $cleanCode" else ""
            return "Join my Asta Chamma (${matchMode.shortBadge} · ${gameLevel.shortBadge}) match!$codeLine\nTap to join directly:\n$link\n\nDon't have Asta Chamma yet? Get it on Google Play:\n$PLAY_STORE_URL"
        }

        fun parseInviteLink(
            scheme: String?,
            host: String?,
            path: String?,
            matchQueryParam: String?,
            codeQueryParam: String?
        ): ParsedInviteLink? {
            val normalizedScheme = scheme?.lowercase(Locale.US) ?: return null
            val normalizedHost = host?.lowercase(Locale.US) ?: return null

            val candidateMatch: String?
            val candidateCode: String?

            when {
                normalizedScheme == "astachamma" && normalizedHost == "join" -> {
                    val pathSegment = path?.trim('/')?.substringBefore('/')?.takeIf { it.isNotBlank() }
                    candidateMatch = matchQueryParam?.trim()?.takeIf { it.isNotBlank() } ?: pathSegment
                    candidateCode = codeQueryParam?.trim()?.uppercase()?.takeIf { it.isNotBlank() }
                }
                (normalizedScheme == "https" || normalizedScheme == "http") &&
                    (normalizedHost == INVITE_WEB_HOST || normalizedHost == "www.$INVITE_WEB_HOST") &&
                    (path?.startsWith(INVITE_WEB_PATH) == true || path?.startsWith("/astachamma") == true) -> {
                    val trailingSegment = if (path.startsWith(INVITE_WEB_PATH)) {
                        path.removePrefix(INVITE_WEB_PATH)
                            .trim('/')
                            .substringBefore('/')
                            .takeIf { it.isNotBlank() }
                    } else null
                    candidateMatch = matchQueryParam?.trim()?.takeIf { it.isNotBlank() } ?: trailingSegment
                    candidateCode = codeQueryParam?.trim()?.uppercase()?.takeIf { it.isNotBlank() }
                }
                else -> return null
            }

            val validMatch = candidateMatch?.takeIf { VALID_MATCH_ID_REGEX.matches(it) }
            val validCode = candidateCode?.takeIf { VALID_INVITE_CODE_REGEX.matches(it) }
            if (validMatch == null && validCode == null) return null
            return ParsedInviteLink(matchId = validMatch, inviteCode = validCode)
        }
    }
}

data class ParsedInviteLink(
    val matchId: String? = null,
    val inviteCode: String? = null
)

@Keep
@IgnoreExtraProperties
data class MatchReaction(
    @DocumentId val id: String = "",
    val senderUid: String = "",
    val senderSeat: String = PlayerId.ONE.name,
    val senderName: String = "",
    val emoji: String = "👏",
    @ServerTimestamp val createdAt: Timestamp? = null
) {
    fun resolvedSeat(): PlayerId =
        enumValues<PlayerId>().firstOrNull { it.name == senderSeat } ?: PlayerId.ONE
}

@Keep
@IgnoreExtraProperties
data class VoiceParticipantState(
    @DocumentId val id: String = "",
    val userId: String = "",
    val seatId: String = PlayerId.ONE.name,
    val displayName: String = "",
    @get:PropertyName("isMicMuted")
    @PropertyName("isMicMuted")
    val isMicMuted: Boolean = true,
    @get:PropertyName("isSpeakerMuted")
    @PropertyName("isSpeakerMuted")
    val isSpeakerMuted: Boolean = false,
    @get:PropertyName("isSpeaking")
    @PropertyName("isSpeaking")
    val isSpeaking: Boolean = false,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    fun resolvedSeat(): PlayerId =
        enumValues<PlayerId>().firstOrNull { it.name == seatId } ?: PlayerId.ONE
}

@Keep
@IgnoreExtraProperties
data class VoiceAudioPacket(
    @DocumentId val id: String = "",
    val senderUid: String = "",
    val senderSeat: String = PlayerId.ONE.name,
    val seq: Long = 0L,
    val audioB64: String = "",
    val sampleRate: Int = 8000,
    @ServerTimestamp val createdAt: Timestamp? = null
) {
    fun resolvedSeat(): PlayerId =
        enumValues<PlayerId>().firstOrNull { it.name == senderSeat } ?: PlayerId.ONE
}

@Keep
@IgnoreExtraProperties
data class MatchChatMessage(
    @DocumentId val id: String = "",
    val senderUid: String = "",
    val senderSeat: String = PlayerId.ONE.name,
    val senderName: String = "",
    val message: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null
) {
    fun resolvedSeat(): PlayerId =
        enumValues<PlayerId>().firstOrNull { it.name == senderSeat } ?: PlayerId.ONE
}
