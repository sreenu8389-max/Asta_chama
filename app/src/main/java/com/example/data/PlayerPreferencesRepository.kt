package com.example.data

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.core.stringSetPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.billing.PremiumBillingState
import com.example.model.BoardStyle
import com.example.model.CoinStyle
import com.example.model.DiceMode
import com.example.model.GameLevel
import com.example.model.HardBoardFinish
import com.example.model.JiggyAppTheme
import com.example.model.MatchMode
import com.example.model.PlayerId
import com.example.model.ThemeModePreference
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.jiggyDataStore: DataStore<Preferences> by preferencesDataStore(name = "jiggy_player_prefs")

data class RememberedPreferences(
    val playerNames: Map<PlayerId, String> = mapOf(
        PlayerId.ONE to "Player 1",
        PlayerId.TWO to "Player 2",
        PlayerId.THREE to "Player 3",
        PlayerId.FOUR to "Player 4"
    ),
    val diceModeByPlayer: Map<PlayerId, DiceMode> = mapOf(
        PlayerId.ONE to DiceMode.COWRIE_SHELLS,
        PlayerId.TWO to DiceMode.COWRIE_SHELLS,
        PlayerId.THREE to DiceMode.COWRIE_SHELLS,
        PlayerId.FOUR to DiceMode.COWRIE_SHELLS
    ),
    val team1Name: String = "Team Surya",
    val team2Name: String = "Team Chandra",
    val onlineDisplayName: String = "",
    val onlineNameConfirmed: Boolean = false,
    val lastFcmToken: String = "",
    val lastMatchMode: MatchMode = MatchMode.TWO_PLAYERS,
    val lastGameLevel: GameLevel = GameLevel.EASY,
    val lastDiceMode: DiceMode = DiceMode.COWRIE_SHELLS,
    val bonusTurnOnSpecial: Boolean = true,
    val botPlayers: Set<PlayerId> = emptySet(),
    val soundEnabled: Boolean = true,
    val preferredGuideLanguage: String = "ENGLISH",
    val appTheme: JiggyAppTheme = JiggyAppTheme.EMERALD_PALACE,
    val themeMode: ThemeModePreference = ThemeModePreference.SYSTEM,
    val boardStyle: BoardStyle = BoardStyle.GREEN_MARBLE_BRASS,
    val coinStyle: CoinStyle = CoinStyle.LACQUERED_CROWN,
    val hardBoardFinish: HardBoardFinish = HardBoardFinish.GOLD,
    val deviceSessionId: String = "",
    val recordedOnlineMatchIds: Set<String> = emptySet(),
    val isPremiumSubscribed: Boolean = false,
    val premiumPlanId: String? = null,
    val isPlaySubscriptionActive: Boolean = false,
    val isDiscountBypassActive: Boolean = false,
    val appliedDiscountCode: String? = null,
    val notificationsEnabled: Boolean = true,
    val notifyUpdates: Boolean = true,
    val notifyFriendRequests: Boolean = true,
    val notifyChallenges: Boolean = true,
    val notifyAnnouncements: Boolean = true,
    val readNotificationIds: Set<String> = emptySet()
)

class PlayerPreferencesRepository(private val context: Context) {

    private object Keys {
        val PLAYER_1_NAME = stringPreferencesKey("player_1_name")
        val PLAYER_2_NAME = stringPreferencesKey("player_2_name")
        val PLAYER_3_NAME = stringPreferencesKey("player_3_name")
        val PLAYER_4_NAME = stringPreferencesKey("player_4_name")
        val PLAYER_1_DICE_MODE = stringPreferencesKey("player_1_dice_mode")
        val PLAYER_2_DICE_MODE = stringPreferencesKey("player_2_dice_mode")
        val PLAYER_3_DICE_MODE = stringPreferencesKey("player_3_dice_mode")
        val PLAYER_4_DICE_MODE = stringPreferencesKey("player_4_dice_mode")
        val TEAM_1_NAME = stringPreferencesKey("team_1_name")
        val TEAM_2_NAME = stringPreferencesKey("team_2_name")
        val ONLINE_DISPLAY_NAME = stringPreferencesKey("online_display_name")
        val ONLINE_NAME_CONFIRMED = booleanPreferencesKey("online_name_confirmed")
        val LAST_FCM_TOKEN = stringPreferencesKey("last_fcm_token")
        val LAST_MATCH_MODE = stringPreferencesKey("last_match_mode")
        val LAST_GAME_LEVEL = stringPreferencesKey("last_game_level")
        val LAST_DICE_MODE = stringPreferencesKey("last_dice_mode")
        val BONUS_TURN_ON_SPECIAL = booleanPreferencesKey("bonus_turn_on_special")
        val BOT_PLAYERS = stringPreferencesKey("bot_players")
        val SOUND_ENABLED = booleanPreferencesKey("sound_enabled")
        val PREFERRED_GUIDE_LANGUAGE = stringPreferencesKey("preferred_guide_language")
        val APP_THEME = stringPreferencesKey("app_theme")
        val THEME_MODE = stringPreferencesKey("theme_mode")
        val BOARD_STYLE = stringPreferencesKey("board_style")
        val COIN_STYLE = stringPreferencesKey("coin_style")
        val HARD_BOARD_FINISH = stringPreferencesKey("hard_board_finish")
        val DEVICE_SESSION_ID = stringPreferencesKey("device_session_id")
        val RECORDED_ONLINE_MATCH_IDS = stringSetPreferencesKey("recorded_online_match_ids")
        val IS_PREMIUM_SUBSCRIBED = booleanPreferencesKey("is_premium_subscribed")
        val PREMIUM_PLAN_ID = stringPreferencesKey("premium_plan_id")
        val IS_DISCOUNT_BYPASS_ACTIVE = booleanPreferencesKey("is_discount_bypass_active")
        val APPLIED_DISCOUNT_CODE = stringPreferencesKey("applied_discount_code")
        val NOTIFICATIONS_ENABLED = booleanPreferencesKey("notifications_enabled")
        val NOTIFY_UPDATES = booleanPreferencesKey("notify_updates")
        val NOTIFY_FRIEND_REQUESTS = booleanPreferencesKey("notify_friend_requests")
        val NOTIFY_CHALLENGES = booleanPreferencesKey("notify_challenges")
        val NOTIFY_ANNOUNCEMENTS = booleanPreferencesKey("notify_announcements")
        val READ_NOTIFICATION_IDS = stringSetPreferencesKey("read_notification_ids")
    }

    private fun parseDiceMode(raw: String?, fallback: DiceMode): DiceMode =
        enumValues<DiceMode>().firstOrNull { it.name == raw } ?: fallback

    val preferencesFlow: Flow<RememberedPreferences> = context.applicationContext.jiggyDataStore.data.map { prefs ->
        val fallbackDice = parseDiceMode(prefs[Keys.LAST_DICE_MODE], DiceMode.COWRIE_SHELLS)
        RememberedPreferences(
            playerNames = mapOf(
                PlayerId.ONE to (prefs[Keys.PLAYER_1_NAME]?.takeIf { it.isNotBlank() } ?: "Player 1"),
                PlayerId.TWO to (prefs[Keys.PLAYER_2_NAME]?.takeIf { it.isNotBlank() } ?: "Player 2"),
                PlayerId.THREE to (prefs[Keys.PLAYER_3_NAME]?.takeIf { it.isNotBlank() } ?: "Player 3"),
                PlayerId.FOUR to (prefs[Keys.PLAYER_4_NAME]?.takeIf { it.isNotBlank() } ?: "Player 4")
            ),
            diceModeByPlayer = mapOf(
                PlayerId.ONE to parseDiceMode(prefs[Keys.PLAYER_1_DICE_MODE], fallbackDice),
                PlayerId.TWO to parseDiceMode(prefs[Keys.PLAYER_2_DICE_MODE], fallbackDice),
                PlayerId.THREE to parseDiceMode(prefs[Keys.PLAYER_3_DICE_MODE], fallbackDice),
                PlayerId.FOUR to parseDiceMode(prefs[Keys.PLAYER_4_DICE_MODE], fallbackDice)
            ),
            team1Name = prefs[Keys.TEAM_1_NAME]?.takeIf { it.isNotBlank() } ?: "Team Surya",
            team2Name = prefs[Keys.TEAM_2_NAME]?.takeIf { it.isNotBlank() } ?: "Team Chandra",
            onlineDisplayName = prefs[Keys.ONLINE_DISPLAY_NAME] ?: "",
            onlineNameConfirmed = prefs[Keys.ONLINE_NAME_CONFIRMED] ?: false,
            lastFcmToken = prefs[Keys.LAST_FCM_TOKEN] ?: "",
            lastMatchMode = enumValues<MatchMode>().firstOrNull { it.name == prefs[Keys.LAST_MATCH_MODE] }
                ?: MatchMode.TWO_PLAYERS,
            lastGameLevel = enumValues<GameLevel>().firstOrNull { it.name == prefs[Keys.LAST_GAME_LEVEL] }
                ?: GameLevel.EASY,
            lastDiceMode = fallbackDice,
            bonusTurnOnSpecial = prefs[Keys.BONUS_TURN_ON_SPECIAL] ?: true,
            botPlayers = prefs[Keys.BOT_PLAYERS]
                ?.split(",")
                ?.mapNotNull { token -> enumValues<PlayerId>().firstOrNull { it.name == token.trim() } }
                ?.toSet()
                ?: emptySet(),
            soundEnabled = prefs[Keys.SOUND_ENABLED] ?: true,
            preferredGuideLanguage = prefs[Keys.PREFERRED_GUIDE_LANGUAGE]?.takeIf { it.isNotBlank() } ?: "ENGLISH",
            appTheme = enumValues<JiggyAppTheme>().firstOrNull { it.name == prefs[Keys.APP_THEME] }
                ?: JiggyAppTheme.EMERALD_PALACE,
            themeMode = enumValues<ThemeModePreference>().firstOrNull { it.name == prefs[Keys.THEME_MODE] }
                ?: ThemeModePreference.SYSTEM,
            boardStyle = enumValues<BoardStyle>().firstOrNull { it.name == prefs[Keys.BOARD_STYLE] }
                ?: BoardStyle.GREEN_MARBLE_BRASS,
            coinStyle = enumValues<CoinStyle>().firstOrNull { it.name == prefs[Keys.COIN_STYLE] }
                ?: CoinStyle.LACQUERED_CROWN,
            hardBoardFinish = enumValues<HardBoardFinish>().firstOrNull { it.name == prefs[Keys.HARD_BOARD_FINISH] }
                ?: HardBoardFinish.GOLD,
            deviceSessionId = prefs[Keys.DEVICE_SESSION_ID] ?: "",
            recordedOnlineMatchIds = prefs[Keys.RECORDED_ONLINE_MATCH_IDS] ?: emptySet(),
            isPlaySubscriptionActive = prefs[Keys.IS_PREMIUM_SUBSCRIBED] ?: false,
            isDiscountBypassActive = prefs[Keys.IS_DISCOUNT_BYPASS_ACTIVE] ?: false,
            appliedDiscountCode = prefs[Keys.APPLIED_DISCOUNT_CODE]?.takeIf { it.isNotBlank() },
            isPremiumSubscribed = (prefs[Keys.IS_PREMIUM_SUBSCRIBED] ?: false) ||
                (prefs[Keys.IS_DISCOUNT_BYPASS_ACTIVE] ?: false) ||
                PremiumBillingState.isNewYearLaunchPromoActive(),
            premiumPlanId = prefs[Keys.PREMIUM_PLAN_ID]?.takeIf { it.isNotBlank() },
            notificationsEnabled = prefs[Keys.NOTIFICATIONS_ENABLED] ?: true,
            notifyUpdates = prefs[Keys.NOTIFY_UPDATES] ?: true,
            notifyFriendRequests = prefs[Keys.NOTIFY_FRIEND_REQUESTS] ?: true,
            notifyChallenges = prefs[Keys.NOTIFY_CHALLENGES] ?: true,
            notifyAnnouncements = prefs[Keys.NOTIFY_ANNOUNCEMENTS] ?: true,
            readNotificationIds = prefs[Keys.READ_NOTIFICATION_IDS] ?: emptySet()
        )
    }

    suspend fun saveLocalMatchSetup(
        matchMode: MatchMode,
        gameLevel: GameLevel = GameLevel.EASY,
        playerNames: Map<PlayerId, String>,
        team1Name: String,
        team2Name: String,
        diceMode: DiceMode,
        bonusTurnOnSpecial: Boolean,
        botPlayers: Set<PlayerId> = emptySet(),
        diceModeByPlayer: Map<PlayerId, DiceMode> = emptyMap()
    ) {
        context.applicationContext.jiggyDataStore.edit { prefs ->
            prefs[Keys.LAST_MATCH_MODE] = matchMode.name
            prefs[Keys.LAST_GAME_LEVEL] = gameLevel.name
            prefs[Keys.LAST_DICE_MODE] = diceMode.name
            prefs[Keys.BONUS_TURN_ON_SPECIAL] = bonusTurnOnSpecial
            prefs[Keys.BOT_PLAYERS] = botPlayers.joinToString(",") { it.name }
            playerNames[PlayerId.ONE]?.trim()?.takeIf { it.isNotEmpty() }?.let { prefs[Keys.PLAYER_1_NAME] = it }
            playerNames[PlayerId.TWO]?.trim()?.takeIf { it.isNotEmpty() }?.let { prefs[Keys.PLAYER_2_NAME] = it }
            playerNames[PlayerId.THREE]?.trim()?.takeIf { it.isNotEmpty() }?.let { prefs[Keys.PLAYER_3_NAME] = it }
            playerNames[PlayerId.FOUR]?.trim()?.takeIf { it.isNotEmpty() }?.let { prefs[Keys.PLAYER_4_NAME] = it }
            diceModeByPlayer[PlayerId.ONE]?.let { prefs[Keys.PLAYER_1_DICE_MODE] = it.name }
            diceModeByPlayer[PlayerId.TWO]?.let { prefs[Keys.PLAYER_2_DICE_MODE] = it.name }
            diceModeByPlayer[PlayerId.THREE]?.let { prefs[Keys.PLAYER_3_DICE_MODE] = it.name }
            diceModeByPlayer[PlayerId.FOUR]?.let { prefs[Keys.PLAYER_4_DICE_MODE] = it.name }
            team1Name.trim().takeIf { it.isNotEmpty() }?.let { prefs[Keys.TEAM_1_NAME] = it }
            team2Name.trim().takeIf { it.isNotEmpty() }?.let { prefs[Keys.TEAM_2_NAME] = it }
        }
    }

    suspend fun savePlayerDiceMode(playerId: PlayerId, diceMode: DiceMode) {
        context.applicationContext.jiggyDataStore.edit { prefs ->
            val key = when (playerId) {
                PlayerId.ONE -> Keys.PLAYER_1_DICE_MODE
                PlayerId.TWO -> Keys.PLAYER_2_DICE_MODE
                PlayerId.THREE -> Keys.PLAYER_3_DICE_MODE
                PlayerId.FOUR -> Keys.PLAYER_4_DICE_MODE
            }
            prefs[key] = diceMode.name
        }
    }

    suspend fun markOnlineMatchStatsRecorded(matchId: String) {
        if (matchId.isBlank()) return
        context.applicationContext.jiggyDataStore.edit { prefs ->
            val current = prefs[Keys.RECORDED_ONLINE_MATCH_IDS] ?: emptySet()
            prefs[Keys.RECORDED_ONLINE_MATCH_IDS] = (current + matchId).toList().takeLast(100).toSet()
        }
    }

    suspend fun saveOnlineDisplayName(name: String, confirmed: Boolean? = null) {
        val clean = name.trim().take(30)
        if (clean.isEmpty()) return
        context.applicationContext.jiggyDataStore.edit { prefs ->
            prefs[Keys.ONLINE_DISPLAY_NAME] = clean
            if (confirmed != null) {
                prefs[Keys.ONLINE_NAME_CONFIRMED] = confirmed
            }
        }
    }

    suspend fun saveLastFcmToken(token: String) {
        val clean = token.trim()
        if (clean.isEmpty()) return
        context.applicationContext.jiggyDataStore.edit { prefs ->
            prefs[Keys.LAST_FCM_TOKEN] = clean
        }
    }

    suspend fun saveSoundEnabled(enabled: Boolean) {
        context.applicationContext.jiggyDataStore.edit { prefs ->
            prefs[Keys.SOUND_ENABLED] = enabled
        }
    }

    suspend fun savePreferredGuideLanguage(languageName: String) {
        context.applicationContext.jiggyDataStore.edit { prefs ->
            prefs[Keys.PREFERRED_GUIDE_LANGUAGE] = languageName
        }
    }

    suspend fun saveAppTheme(theme: JiggyAppTheme) {
        context.applicationContext.jiggyDataStore.edit { prefs ->
            prefs[Keys.APP_THEME] = theme.name
        }
    }

    suspend fun saveThemeMode(mode: ThemeModePreference) {
        context.applicationContext.jiggyDataStore.edit { prefs ->
            prefs[Keys.THEME_MODE] = mode.name
        }
    }

    suspend fun saveBoardStyle(style: BoardStyle) {
        context.applicationContext.jiggyDataStore.edit { prefs ->
            prefs[Keys.BOARD_STYLE] = style.name
        }
    }

    suspend fun saveCoinStyle(style: CoinStyle) {
        context.applicationContext.jiggyDataStore.edit { prefs ->
            prefs[Keys.COIN_STYLE] = style.name
        }
    }

    suspend fun saveHardBoardFinish(finish: HardBoardFinish) {
        context.applicationContext.jiggyDataStore.edit { prefs ->
            prefs[Keys.HARD_BOARD_FINISH] = finish.name
        }
    }

    suspend fun getOrCreateDeviceSessionId(): String {
        var resolved = ""
        context.applicationContext.jiggyDataStore.edit { prefs ->
            val existing = prefs[Keys.DEVICE_SESSION_ID]
            if (!existing.isNullOrBlank()) {
                resolved = existing
            } else {
                val created = "dev_${java.util.UUID.randomUUID().toString().replace("-", "")}"
                prefs[Keys.DEVICE_SESSION_ID] = created
                resolved = created
            }
        }
        return resolved
    }

    suspend fun savePremiumSubscription(isSubscribed: Boolean, planId: String?) {
        context.applicationContext.jiggyDataStore.edit { prefs ->
            prefs[Keys.IS_PREMIUM_SUBSCRIBED] = isSubscribed
            if (isSubscribed && !planId.isNullOrBlank()) {
                prefs[Keys.PREMIUM_PLAN_ID] = planId
            } else {
                prefs.remove(Keys.PREMIUM_PLAN_ID)
            }
        }
    }

    suspend fun savePremiumDiscountBypass(active: Boolean, discountCode: String?) {
        context.applicationContext.jiggyDataStore.edit { prefs ->
            prefs[Keys.IS_DISCOUNT_BYPASS_ACTIVE] = active
            if (active && !discountCode.isNullOrBlank()) {
                prefs[Keys.APPLIED_DISCOUNT_CODE] = discountCode.trim()
            } else {
                prefs.remove(Keys.APPLIED_DISCOUNT_CODE)
            }
        }
    }

    suspend fun saveNotificationPreference(
        masterEnabled: Boolean? = null,
        updates: Boolean? = null,
        friendRequests: Boolean? = null,
        challenges: Boolean? = null,
        announcements: Boolean? = null
    ) {
        context.applicationContext.jiggyDataStore.edit { prefs ->
            masterEnabled?.let { prefs[Keys.NOTIFICATIONS_ENABLED] = it }
            updates?.let { prefs[Keys.NOTIFY_UPDATES] = it }
            friendRequests?.let { prefs[Keys.NOTIFY_FRIEND_REQUESTS] = it }
            challenges?.let { prefs[Keys.NOTIFY_CHALLENGES] = it }
            announcements?.let { prefs[Keys.NOTIFY_ANNOUNCEMENTS] = it }
        }
    }

    suspend fun markNotificationsRead(ids: Collection<String>) {
        if (ids.isEmpty()) return
        context.applicationContext.jiggyDataStore.edit { prefs ->
            val current = prefs[Keys.READ_NOTIFICATION_IDS] ?: emptySet()
            prefs[Keys.READ_NOTIFICATION_IDS] = (current + ids).toList().takeLast(200).toSet()
        }
    }
}
