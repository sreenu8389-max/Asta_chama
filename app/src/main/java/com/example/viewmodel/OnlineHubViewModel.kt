package com.example.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.OnlineRepository
import com.example.data.PlayerPreferencesRepository
import com.example.data.friendlyFirestoreErrorMessage
import com.example.data.unwrapFirestoreError
import com.example.model.DiceMode
import com.example.model.FriendInviteStatus
import com.example.model.FriendMatchInvite
import com.example.model.FriendRequestEntry
import com.example.model.FriendRequestStatus
import com.example.model.FriendWithPresence
import com.example.model.GameLevel
import com.example.model.MatchMode
import com.example.model.OnlineMatchRoom
import com.example.model.OnlineStatus
import com.example.model.PlayerProfile
import com.example.model.RankedPlayerRow
import com.example.model.RankingPeriod
import com.example.model.UtcPeriodKeys
import com.example.notifications.AppAnnouncement
import com.google.firebase.messaging.FirebaseMessaging
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

sealed interface OnlineStreamState<out T> {
    data object Loading : OnlineStreamState<Nothing>
    data class Success<T>(val data: T) : OnlineStreamState<T>
    data class Error(val message: String) : OnlineStreamState<Nothing>
}

data class PendingOutgoingReplay(
    val inviteId: String,
    val roomId: String,
    val recipientUid: String,
    val recipientName: String,
    val matchMode: MatchMode,
    val gameLevel: GameLevel = GameLevel.EASY,
    val createdAtMs: Long = System.currentTimeMillis()
)

data class PendingOutgoingFriendReq(
    val requestId: String,
    val recipientUid: String,
    val recipientName: String,
    val createdAtMs: Long = System.currentTimeMillis()
)

data class PendingSessionTakeover(
    val deviceName: String,
    val platform: String
)

data class OnlineActionUiState(
    val displayNameInput: String = "",
    val isNameConfirmed: Boolean = false,
    val showPostLoginNamePopup: Boolean = false,
    val isNameFieldLocked: Boolean = false,
    val isBusy: Boolean = false,
    val activeRoomId: String? = null,
    val sharePromptRoom: OnlineMatchRoom? = null,
    val pendingOutgoingReplay: PendingOutgoingReplay? = null,
    val pendingOutgoingFriendRequest: PendingOutgoingFriendReq? = null,
    val activeIncomingReplay: FriendMatchInvite? = null,
    val activeIncomingFriendRequest: FriendRequestEntry? = null,
    val pendingSessionTakeover: PendingSessionTakeover? = null,
    val forcedLogoutMessage: String? = null,
    val cancelSessionSignOutEvent: Long? = null,
    val returnToHomeBoardEvent: Long? = null,
    val feedbackMessage: String? = null,
    val errorMessage: String? = null
)

data class RankingsSnapshot(
    val periodKeys: UtcPeriodKeys = UtcPeriodKeys.current(),
    val rowsByPeriod: Map<RankingPeriod, List<RankedPlayerRow>> = emptyMap(),
    val currentUserRowByPeriod: Map<RankingPeriod, RankedPlayerRow> = emptyMap(),
    val honorsByUid: Map<String, List<RankingPeriod>> = emptyMap()
)

class OnlineHubViewModel(
    private val onlineRepository: OnlineRepository,
    private val prefsRepository: PlayerPreferencesRepository,
    private val currentUserId: String,
    private val initialGoogleName: String?
) : ViewModel() {

    private val _actionState = MutableStateFlow(OnlineActionUiState())
    val actionState: StateFlow<OnlineActionUiState> = _actionState.asStateFlow()

    private val handledInviteIds = LinkedHashSet<String>()
    private val handledFriendRequestIds = LinkedHashSet<String>()
    private val syncedAcceptedOutgoingFriendIds = LinkedHashSet<String>()
    private val sessionStartedAtMs = System.currentTimeMillis()
    private var deviceSessionId: String = ""
    private var sessionClaimed: Boolean = false
    private var sessionBootstrapped: Boolean = false
    private var listenersStarted: Boolean = false
    private var sessionCheckInFlight: Boolean = false
    private var announcementsLoaded: Boolean = false
    private var sessionObserverJob: Job? = null
    private var pendingPremiumActive: Boolean? = null
    private var pendingPremiumPlanId: String? = null
    private var lastSyncedPremiumActive: Boolean? = null
    private var lastSyncedPremiumPlanId: String? = null
    private val deviceDisplayName: String = run {
        val mfg = android.os.Build.MANUFACTURER.orEmpty().trim()
        val model = android.os.Build.MODEL.orEmpty().trim()
        when {
            model.isNotEmpty() && mfg.isNotEmpty() && !model.startsWith(mfg, ignoreCase = true) -> "$mfg $model"
            model.isNotEmpty() -> model
            else -> "Android Device"
        }.take(60)
    }

    val myProfile: StateFlow<OnlineStreamState<PlayerProfile?>> = onlineRepository.observeProfile(currentUserId)
        .map<PlayerProfile?, OnlineStreamState<PlayerProfile?>> { OnlineStreamState.Success(it) }
        .catch { error ->
            val root = unwrapFirestoreError(error)
            emit(OnlineStreamState.Error(friendlyFirestoreErrorMessage(root, "Failed to load profile")))
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), OnlineStreamState.Loading)

    val leaderboardRankings: StateFlow<OnlineStreamState<RankingsSnapshot>> =
        combine(
            onlineRepository.observeLeaderboardProfiles(),
            myProfile
        ) { profiles, profileState ->
            val currentProfile = (profileState as? OnlineStreamState.Success)?.data
            OnlineStreamState.Success(
                buildRankingsSnapshot(
                    profiles = profiles,
                    currentUserId = currentUserId,
                    currentUserProfile = currentProfile
                )
            ) as OnlineStreamState<RankingsSnapshot>
        }
            .catch { error ->
                val root = unwrapFirestoreError(error)
                emit(OnlineStreamState.Error(friendlyFirestoreErrorMessage(root, "Failed to load rankings")))
            }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), OnlineStreamState.Loading)

    @OptIn(ExperimentalCoroutinesApi::class)
    val friends: StateFlow<OnlineStreamState<List<FriendWithPresence>>> =
        onlineRepository.observeFriendsWithPresence(currentUserId)
            .flatMapLatest { entries ->
                onlineRepository.observeFriendProfiles(entries).map { profilesByUid ->
                    entries.map { entry ->
                        val prof = profilesByUid[entry.friendUid]
                        FriendWithPresence(
                            entry = entry,
                            liveStatus = prof?.resolvedStatus() ?: OnlineStatus.OFFLINE,
                            liveDisplayName = prof?.displayName?.takeIf { it.isNotBlank() } ?: entry.displayName,
                            currentMatchId = prof?.currentMatchId
                        )
                    }.sortedWith(
                        compareBy<FriendWithPresence> {
                            when (it.liveStatus) {
                                OnlineStatus.ONLINE -> 0
                                OnlineStatus.IN_GAME -> 1
                                OnlineStatus.OFFLINE -> 2
                            }
                        }.thenBy { it.liveDisplayName.lowercase() }
                    )
                }
            }
            .map<List<FriendWithPresence>, OnlineStreamState<List<FriendWithPresence>>> { OnlineStreamState.Success(it) }
            .catch { error ->
                val root = unwrapFirestoreError(error)
                emit(OnlineStreamState.Error(friendlyFirestoreErrorMessage(root, "Failed to load friends")))
            }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), OnlineStreamState.Loading)

    val myMatches: StateFlow<OnlineStreamState<List<OnlineMatchRoom>>> =
        onlineRepository.observeMyMatches(currentUserId)
            .map<List<OnlineMatchRoom>, OnlineStreamState<List<OnlineMatchRoom>>> { OnlineStreamState.Success(it) }
            .catch { error ->
                val root = unwrapFirestoreError(error)
                emit(OnlineStreamState.Error(friendlyFirestoreErrorMessage(root, "Failed to load matches")))
            }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), OnlineStreamState.Loading)

    val incomingInvites: StateFlow<OnlineStreamState<List<FriendMatchInvite>>> =
        onlineRepository.observeIncomingFriendInvites(currentUserId)
            .map<List<FriendMatchInvite>, OnlineStreamState<List<FriendMatchInvite>>> { OnlineStreamState.Success(it) }
            .catch { error ->
                val root = unwrapFirestoreError(error)
                emit(OnlineStreamState.Error(friendlyFirestoreErrorMessage(root, "Failed to load invites")))
            }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), OnlineStreamState.Loading)

    val incomingFriendRequests: StateFlow<List<FriendRequestEntry>> =
        onlineRepository.observeIncomingFriendRequests(currentUserId)
            .catch { emit(emptyList()) }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    private val _announcements = MutableStateFlow<List<AppAnnouncement>>(emptyList())
    val announcements: StateFlow<List<AppAnnouncement>> = _announcements.asStateFlow()

    init {
        // Hydrate cached display name locally without hitting Firestore until Online features are opened
        viewModelScope.launch {
            val prefs = prefsRepository.preferencesFlow.first()
            val cachedName = prefs.onlineDisplayName.ifBlank {
                initialGoogleName?.trim()?.takeIf { it.isNotBlank() }
                    ?: prefs.playerNames.values.firstOrNull()
                    ?: "Asta Chamma Player"
            }.take(30)
            _actionState.update {
                it.copy(
                    displayNameInput = it.displayNameInput.ifBlank { cachedName },
                    isNameConfirmed = it.isNameConfirmed || prefs.onlineNameConfirmed,
                    isNameFieldLocked = it.isNameFieldLocked || prefs.onlineNameConfirmed
                )
            }
        }
    }

    fun loadAnnouncementsIfNeeded() {
        if (announcementsLoaded) return
        announcementsLoaded = true
        viewModelScope.launch {
            _announcements.value = onlineRepository.fetchAnnouncementsOnce(10)
        }
    }

    fun activateOnlineSession() {
        // 1. Check single-active-device session before bootstrapping profile & presence
        if (!sessionBootstrapped && !sessionCheckInFlight) {
            sessionCheckInFlight = true
            viewModelScope.launch {
                try {
                    deviceSessionId = prefsRepository.getOrCreateDeviceSessionId()
                    val existingRes = onlineRepository.getActiveSession(currentUserId)
                    val existing = existingRes.getOrNull()
                    if (existing != null &&
                        existing.activeSessionId.isNotBlank() &&
                        existing.activeSessionId != deviceSessionId
                    ) {
                        sessionBootstrapped = true
                        val otherDevice = existing.deviceName.ifBlank { "Another device" }
                        val otherPlatform = when (existing.platform.uppercase()) {
                            "WEB" -> "Web Browser"
                            "WINDOWS" -> "Windows PC"
                            else -> "Android"
                        }
                        _actionState.update {
                            it.copy(
                                pendingSessionTakeover = PendingSessionTakeover(
                                    deviceName = otherDevice,
                                    platform = otherPlatform
                                )
                            )
                        }
                    } else if (existingRes.isFailure) {
                        _actionState.update {
                            it.copy(
                                errorMessage = friendlyFirestoreErrorMessage(
                                    existingRes.exceptionOrNull(),
                                    "Could not connect to online server"
                                )
                            )
                        }
                    } else {
                        sessionBootstrapped = true
                        claimSessionAndBootstrap()
                    }
                } finally {
                    sessionCheckInFlight = false
                }
            }
        }

        if (listenersStarted) return
        listenersStarted = true

        // 2. Observe incoming Replay / Match invites (only while online session is active)
        viewModelScope.launch {
            incomingInvites
                .collect { state ->
                    val invites = (state as? OnlineStreamState.Success)?.data ?: return@collect
                    val now = System.currentTimeMillis()
                    val fresh = invites.firstOrNull { inv ->
                        inv.id.isNotBlank() &&
                            inv.id !in handledInviteIds &&
                            inv.resolvedStatus() == FriendInviteStatus.PENDING &&
                            isFreshRequest(inv.createdAt?.toDate()?.time, now)
                    }
                    // If we also have a pending outgoing replay to the same player -> Mutual Acceptance!
                    val outgoing = _actionState.value.pendingOutgoingReplay
                    if (fresh != null && outgoing != null && fresh.senderUid == outgoing.recipientUid) {
                        handledInviteIds.add(fresh.id)
                        handledInviteIds.add(outgoing.inviteId)
                        onlineRepository.respondToFriendInvite(fresh.id, FriendInviteStatus.ACCEPTED)
                        onlineRepository.deleteWaitingMatch(outgoing.roomId)
                        _actionState.update {
                            it.copy(
                                pendingOutgoingReplay = null,
                                activeIncomingReplay = null,
                                feedbackMessage = "Mutual replay accepted! Starting match…"
                            )
                        }
                        joinByMatchId(fresh.matchId)
                    } else if (fresh != null && _actionState.value.activeIncomingReplay?.id != fresh.id) {
                        _actionState.update { it.copy(activeIncomingReplay = fresh) }
                    } else if (fresh == null && _actionState.value.activeIncomingReplay != null) {
                        val curId = _actionState.value.activeIncomingReplay?.id
                        if (invites.none { it.id == curId }) {
                            _actionState.update { it.copy(activeIncomingReplay = null) }
                        }
                    }
                }
        }

        // 3. Observe outgoing Replay invites (handle accepted / declined / expired)
        viewModelScope.launch {
            onlineRepository.observeOutgoingFriendInvites(currentUserId)
                .catch { /* non-fatal */ }
                .collect { outgoingList ->
                    val pending = _actionState.value.pendingOutgoingReplay ?: return@collect
                    val tracked = outgoingList.firstOrNull { it.id == pending.inviteId } ?: return@collect
                    when (tracked.resolvedStatus()) {
                        FriendInviteStatus.ACCEPTED -> {
                            _actionState.update {
                                it.copy(
                                    pendingOutgoingReplay = null,
                                    activeRoomId = pending.roomId,
                                    feedbackMessage = "${pending.recipientName} accepted! Starting game…"
                                )
                            }
                        }
                        FriendInviteStatus.DECLINED, FriendInviteStatus.EXPIRED -> {
                            onlineRepository.deleteWaitingMatch(pending.roomId)
                            _actionState.update {
                                it.copy(
                                    pendingOutgoingReplay = null,
                                    activeRoomId = null,
                                    returnToHomeBoardEvent = System.currentTimeMillis(),
                                    feedbackMessage = if (tracked.resolvedStatus() == FriendInviteStatus.EXPIRED) {
                                        "${pending.recipientName} did not respond in time (replay cancelled)."
                                    } else {
                                        "${pending.recipientName} declined the replay request."
                                    }
                                )
                            }
                        }
                        FriendInviteStatus.PENDING -> Unit
                    }
                }
        }

        // 4. Observe incoming Friend Requests (reuses shared StateFlow — no duplicate listener!)
        viewModelScope.launch {
            incomingFriendRequests
                .collect { requests ->
                    val now = System.currentTimeMillis()
                    val fresh = requests.firstOrNull { req ->
                        req.id.isNotBlank() &&
                            req.id !in handledFriendRequestIds &&
                            req.resolvedStatus() == FriendRequestStatus.PENDING &&
                            isFreshRequest(req.createdAt?.toDate()?.time, now)
                    }
                    // Mutual acceptance check if we also sent one to the same user
                    val outgoing = _actionState.value.pendingOutgoingFriendRequest
                    if (fresh != null && outgoing != null && fresh.senderUid == outgoing.recipientUid) {
                        handledFriendRequestIds.add(fresh.id)
                        handledFriendRequestIds.add(outgoing.requestId)
                        onlineRepository.respondToFriendRequest(fresh, FriendRequestStatus.ACCEPTED)
                        _actionState.update {
                            it.copy(
                                pendingOutgoingFriendRequest = null,
                                activeIncomingFriendRequest = null,
                                feedbackMessage = "Mutual friend request! ${fresh.senderName} added to Friends."
                            )
                        }
                    } else if (fresh != null && _actionState.value.activeIncomingFriendRequest?.id != fresh.id) {
                        _actionState.update { it.copy(activeIncomingFriendRequest = fresh) }
                    } else if (fresh == null && _actionState.value.activeIncomingFriendRequest != null) {
                        val curId = _actionState.value.activeIncomingFriendRequest?.id
                        if (requests.none { it.id == curId }) {
                            _actionState.update { it.copy(activeIncomingFriendRequest = null) }
                        }
                    }
                }
        }

        // 5. Observe outgoing Friend Requests -> auto-add friend on ACCEPTED (incl. mutual acceptance)
        viewModelScope.launch {
            onlineRepository.observeOutgoingFriendRequests(currentUserId)
                .catch { /* non-fatal */ }
                .collect { outgoingList ->
                    outgoingList.forEach { req ->
                        if (req.resolvedStatus() == FriendRequestStatus.ACCEPTED &&
                            req.id.isNotBlank() &&
                            syncedAcceptedOutgoingFriendIds.add(req.id)
                        ) {
                            onlineRepository.addFriend(req.recipientUid, req.recipientName, req.matchId)
                        }
                    }
                    val pending = _actionState.value.pendingOutgoingFriendRequest ?: return@collect
                    val tracked = outgoingList.firstOrNull { it.id == pending.requestId } ?: return@collect
                    when (tracked.resolvedStatus()) {
                        FriendRequestStatus.ACCEPTED -> {
                            _actionState.update {
                                it.copy(
                                    pendingOutgoingFriendRequest = null,
                                    feedbackMessage = "${pending.recipientName} accepted your friend request!"
                                )
                            }
                        }
                        FriendRequestStatus.DECLINED, FriendRequestStatus.EXPIRED -> {
                            _actionState.update {
                                it.copy(
                                    pendingOutgoingFriendRequest = null,
                                    feedbackMessage = if (tracked.resolvedStatus() == FriendRequestStatus.EXPIRED) {
                                        "Friend request to ${pending.recipientName} timed out."
                                    } else {
                                        "${pending.recipientName} declined the friend request."
                                    }
                                )
                            }
                        }
                        FriendRequestStatus.PENDING -> Unit
                    }
                }
        }
    }

    private fun isFreshRequest(createdAtMs: Long?, nowMs: Long): Boolean {
        val ts = createdAtMs ?: return true
        // Accept newly arriving requests and ones within 15s of creation (ignoring stale history)
        return (nowMs - ts) <= 15_000L && ts >= (sessionStartedAtMs - 15_000L)
    }

    // --- Profile Name Popup & Locked/Edit Flow ---

    fun updateDisplayNameInput(name: String) {
        _actionState.update { it.copy(displayNameInput = name.take(30), errorMessage = null) }
    }

    fun unlockNameForEdit() {
        _actionState.update { it.copy(isNameFieldLocked = false, errorMessage = null) }
    }

    fun savePlayerName(closePopupAfterSave: Boolean = false) {
        val clean = _actionState.value.displayNameInput.trim().take(30)
        if (clean.isEmpty()) {
            _actionState.update { it.copy(errorMessage = "Please enter a player profile name.") }
            return
        }
        viewModelScope.launch {
            _actionState.update { it.copy(isBusy = true, errorMessage = null, feedbackMessage = null) }
            prefsRepository.saveOnlineDisplayName(clean)
            val res = onlineRepository.saveConfirmedDisplayName(clean, _actionState.value.activeRoomId)
            if (res.isSuccess) {
                prefsRepository.saveOnlineDisplayName(clean, confirmed = true)
            }
            _actionState.update {
                if (res.isSuccess) {
                    it.copy(
                        isBusy = false,
                        displayNameInput = clean,
                        isNameConfirmed = true,
                        isNameFieldLocked = true,
                        showPostLoginNamePopup = if (closePopupAfterSave) false else it.showPostLoginNamePopup,
                        feedbackMessage = "Profile name saved as \"$clean\""
                    )
                } else {
                    it.copy(
                        isBusy = false,
                        errorMessage = friendlyFirestoreErrorMessage(res.exceptionOrNull(), "Could not save name")
                    )
                }
            }
        }
    }

    fun dismissPostLoginNamePopup() {
        val st = _actionState.value
        if (st.isNameConfirmed || !st.errorMessage.isNullOrBlank()) {
            _actionState.update { it.copy(showPostLoginNamePopup = false) }
        }
    }

    // --- Online Matchmaking, Invite Link & Code Join ---

    fun playRandomMatch(
        matchMode: MatchMode,
        diceMode: DiceMode,
        bonusTurnOnSpecial: Boolean,
        gameLevel: GameLevel = GameLevel.EASY
    ) {
        val playerName = _actionState.value.displayNameInput.trim().ifEmpty { "Player" }
        viewModelScope.launch {
            _actionState.update { it.copy(isBusy = true, errorMessage = null, feedbackMessage = null) }
            prefsRepository.saveOnlineDisplayName(playerName)
            val res = onlineRepository.findOrCreateRandomMatch(
                playerName = playerName,
                matchMode = matchMode,
                gameLevel = gameLevel,
                diceMode = diceMode,
                bonusTurnOnSpecial = bonusTurnOnSpecial
            )
            res.fold(
                onSuccess = { room ->
                    _actionState.update {
                        it.copy(
                            isBusy = false,
                            activeRoomId = room.id,
                            feedbackMessage = if (room.memberUids.size >= room.maxPlayers) {
                                "Matched! Game starting…"
                            } else {
                                "Waiting room open (${room.inviteCode}) — waiting for players"
                            }
                        )
                    }
                },
                onFailure = { err ->
                    _actionState.update {
                        it.copy(isBusy = false, errorMessage = friendlyFirestoreErrorMessage(err, "Matchmaking failed"))
                    }
                }
            )
        }
    }

    fun createInviteLinkRoom(
        matchMode: MatchMode,
        diceMode: DiceMode,
        bonusTurnOnSpecial: Boolean,
        gameLevel: GameLevel = GameLevel.EASY
    ) {
        val playerName = _actionState.value.displayNameInput.trim().ifEmpty { "Player" }
        viewModelScope.launch {
            _actionState.update { it.copy(isBusy = true, errorMessage = null, feedbackMessage = null) }
            prefsRepository.saveOnlineDisplayName(playerName)
            val res = onlineRepository.createOnlineMatch(
                hostName = playerName,
                matchMode = matchMode,
                gameLevel = gameLevel,
                diceMode = diceMode,
                bonusTurnOnSpecial = bonusTurnOnSpecial,
                randomPublic = false
            )
            res.fold(
                onSuccess = { room ->
                    _actionState.update {
                        it.copy(
                            isBusy = false,
                            activeRoomId = room.id,
                            sharePromptRoom = room,
                            feedbackMessage = "Private room created! Share link or code ${room.inviteCode}"
                        )
                    }
                },
                onFailure = { err ->
                    _actionState.update {
                        it.copy(isBusy = false, errorMessage = friendlyFirestoreErrorMessage(err, "Could not create room"))
                    }
                }
            )
        }
    }

    fun consumeSharePromptRoom() {
        _actionState.update { it.copy(sharePromptRoom = null) }
    }

    fun joinByInviteCode(code: String, preferredDiceMode: DiceMode = DiceMode.COWRIE_SHELLS) {
        val playerName = _actionState.value.displayNameInput.trim()
            .ifEmpty { initialGoogleName?.trim().orEmpty() }
            .ifEmpty { "Player" }
            .take(30)
        viewModelScope.launch {
            _actionState.update { it.copy(isBusy = true, errorMessage = null, feedbackMessage = null) }
            val res = onlineRepository.joinMatchByInviteCode(code, playerName, preferredDiceMode)
            res.fold(
                onSuccess = { room ->
                    _actionState.update {
                        it.copy(isBusy = false, activeRoomId = room.id, feedbackMessage = "Joined match ${room.inviteCode}!")
                    }
                },
                onFailure = { err ->
                    _actionState.update {
                        it.copy(isBusy = false, errorMessage = friendlyFirestoreErrorMessage(err, "Could not join code"))
                    }
                }
            )
        }
    }

    fun joinByMatchId(matchId: String, preferredDiceMode: DiceMode = DiceMode.COWRIE_SHELLS) {
        val playerName = _actionState.value.displayNameInput.trim()
            .ifEmpty { initialGoogleName?.trim().orEmpty() }
            .ifEmpty { "Player" }
            .take(30)
        viewModelScope.launch {
            _actionState.update { it.copy(isBusy = true, errorMessage = null, feedbackMessage = null) }
            val res = onlineRepository.joinMatchById(matchId, playerName, preferredDiceMode)
            res.fold(
                onSuccess = { room ->
                    _actionState.update {
                        it.copy(isBusy = false, activeRoomId = room.id, feedbackMessage = "Joined match room!")
                    }
                },
                onFailure = { err ->
                    _actionState.update {
                        it.copy(isBusy = false, errorMessage = friendlyFirestoreErrorMessage(err, "Could not open invite link"))
                    }
                }
            )
        }
    }

    // --- Replay Request Flow (10s Timer + Deemed Rejection + Mutual Acceptance) ---

    fun requestReplayWithPlayer(
        recipientUid: String,
        recipientName: String,
        matchMode: MatchMode,
        diceMode: DiceMode,
        bonusTurnOnSpecial: Boolean,
        sourceMatchId: String? = null,
        gameLevel: GameLevel = GameLevel.EASY
    ) {
        val playerName = _actionState.value.displayNameInput.trim().ifEmpty { "Player" }
        viewModelScope.launch {
            _actionState.update { it.copy(isBusy = true, errorMessage = null, feedbackMessage = null) }
            val res = onlineRepository.requestReplayWithMutualCheck(
                senderName = playerName,
                recipientUid = recipientUid,
                matchMode = matchMode,
                gameLevel = gameLevel,
                diceMode = diceMode,
                bonusTurnOnSpecial = bonusTurnOnSpecial,
                sourceMatchId = sourceMatchId
            )
            res.fold(
                onSuccess = { outcome ->
                    when (outcome) {
                        is OnlineRepository.ReplayRequestOutcome.MutualStarted -> {
                            _actionState.update {
                                it.copy(
                                    isBusy = false,
                                    pendingOutgoingReplay = null,
                                    activeIncomingReplay = null,
                                    activeRoomId = outcome.room.id,
                                    feedbackMessage = "Mutual replay accepted! Starting game…"
                                )
                            }
                        }
                        is OnlineRepository.ReplayRequestOutcome.InviteSent -> {
                            _actionState.update {
                                it.copy(
                                    isBusy = false,
                                    pendingOutgoingReplay = PendingOutgoingReplay(
                                        inviteId = outcome.inviteId,
                                        roomId = outcome.room.id,
                                        recipientUid = recipientUid,
                                        recipientName = recipientName,
                                        matchMode = matchMode,
                                        gameLevel = gameLevel
                                    )
                                )
                            }
                        }
                    }
                },
                onFailure = { err ->
                    _actionState.update {
                        it.copy(isBusy = false, errorMessage = friendlyFirestoreErrorMessage(err, "Could not send replay request"))
                    }
                }
            )
        }
    }

    fun cancelOrExpireOutgoingReplay(timedOut: Boolean) {
        val pending = _actionState.value.pendingOutgoingReplay ?: return
        _actionState.update {
            it.copy(
                pendingOutgoingReplay = null,
                activeRoomId = null,
                returnToHomeBoardEvent = System.currentTimeMillis(),
                feedbackMessage = if (timedOut) {
                    "No response from ${pending.recipientName} within 10s — replay cancelled."
                } else {
                    "Replay request cancelled."
                }
            )
        }
        viewModelScope.launch {
            onlineRepository.respondToFriendInvite(
                pending.inviteId,
                if (timedOut) FriendInviteStatus.EXPIRED else FriendInviteStatus.DECLINED
            )
            onlineRepository.deleteWaitingMatch(pending.roomId)
        }
    }

    fun acceptIncomingReplay(invite: FriendMatchInvite, preferredDiceMode: DiceMode = DiceMode.COWRIE_SHELLS) {
        handledInviteIds.add(invite.id)
        _actionState.update { it.copy(activeIncomingReplay = null) }
        viewModelScope.launch {
            onlineRepository.respondToFriendInvite(invite.id, FriendInviteStatus.ACCEPTED)
            joinByMatchId(invite.matchId, preferredDiceMode)
        }
    }

    fun rejectOrExpireIncomingReplay(invite: FriendMatchInvite, timedOut: Boolean) {
        handledInviteIds.add(invite.id)
        _actionState.update {
            it.copy(
                activeIncomingReplay = null,
                activeRoomId = null,
                returnToHomeBoardEvent = System.currentTimeMillis(),
                feedbackMessage = if (timedOut) {
                    "Replay request from ${invite.senderName} expired."
                } else {
                    "Replay request declined."
                }
            )
        }
        viewModelScope.launch {
            onlineRepository.respondToFriendInvite(
                invite.id,
                if (timedOut) FriendInviteStatus.EXPIRED else FriendInviteStatus.DECLINED
            )
        }
    }

    fun consumeReturnToHomeBoardEvent() {
        _actionState.update { it.copy(returnToHomeBoardEvent = null) }
    }

    // --- In-Game Friend Request Flow (Active Online Match ONLY, 10s Timer + Mutual Acceptance) ---

    fun sendInGameFriendRequest(recipientUid: String, recipientName: String, activeMatchId: String) {
        val playerName = _actionState.value.displayNameInput.trim().ifEmpty { "Player" }
        viewModelScope.launch {
            _actionState.update { it.copy(isBusy = true, errorMessage = null, feedbackMessage = null) }
            val res = onlineRepository.sendFriendRequestWithMutualCheck(
                senderName = playerName,
                recipientUid = recipientUid,
                recipientName = recipientName,
                matchId = activeMatchId
            )
            res.fold(
                onSuccess = { outcome ->
                    when (outcome) {
                        is OnlineRepository.FriendRequestOutcome.MutualAccepted -> {
                            _actionState.update {
                                it.copy(
                                    isBusy = false,
                                    pendingOutgoingFriendRequest = null,
                                    activeIncomingFriendRequest = null,
                                    feedbackMessage = "Mutual friend request! ${outcome.friendName} added to Friends."
                                )
                            }
                        }
                        is OnlineRepository.FriendRequestOutcome.Sent -> {
                            _actionState.update {
                                it.copy(
                                    isBusy = false,
                                    pendingOutgoingFriendRequest = PendingOutgoingFriendReq(
                                        requestId = outcome.requestId,
                                        recipientUid = recipientUid,
                                        recipientName = recipientName
                                    )
                                )
                            }
                        }
                    }
                },
                onFailure = { err ->
                    _actionState.update {
                        it.copy(isBusy = false, errorMessage = friendlyFirestoreErrorMessage(err, "Could not send friend request"))
                    }
                }
            )
        }
    }

    fun cancelOrExpireOutgoingFriendRequest(timedOut: Boolean) {
        val pending = _actionState.value.pendingOutgoingFriendRequest ?: return
        _actionState.update {
            it.copy(
                pendingOutgoingFriendRequest = null,
                feedbackMessage = if (timedOut) {
                    "Friend request to ${pending.recipientName} timed out after 10s."
                } else {
                    "Friend request cancelled."
                }
            )
        }
        viewModelScope.launch {
            onlineRepository.respondToFriendRequest(
                FriendRequestEntry(id = pending.requestId),
                if (timedOut) FriendRequestStatus.EXPIRED else FriendRequestStatus.DECLINED
            )
        }
    }

    fun acceptIncomingFriendRequest(request: FriendRequestEntry) {
        handledFriendRequestIds.add(request.id)
        _actionState.update {
            it.copy(
                activeIncomingFriendRequest = null,
                feedbackMessage = "${request.senderName} added to Friends!"
            )
        }
        viewModelScope.launch {
            onlineRepository.respondToFriendRequest(request, FriendRequestStatus.ACCEPTED)
        }
    }

    fun rejectOrExpireIncomingFriendRequest(request: FriendRequestEntry, timedOut: Boolean) {
        handledFriendRequestIds.add(request.id)
        _actionState.update {
            it.copy(
                activeIncomingFriendRequest = null,
                feedbackMessage = if (timedOut) {
                    "Friend request from ${request.senderName} expired."
                } else {
                    "Friend request declined."
                }
            )
        }
        viewModelScope.launch {
            onlineRepository.respondToFriendRequest(
                request,
                if (timedOut) FriendRequestStatus.EXPIRED else FriendRequestStatus.DECLINED
            )
        }
    }

    fun openExistingRoom(matchId: String) {
        _actionState.update { it.copy(activeRoomId = matchId, errorMessage = null) }
    }

    fun closeActiveRoom() {
        _actionState.update { it.copy(activeRoomId = null) }
        viewModelScope.launch {
            onlineRepository.updatePresence(OnlineStatus.ONLINE, null)
        }
    }

    fun startWaitingMatchEarly(matchId: String) {
        viewModelScope.launch {
            val res = onlineRepository.startMatchEarlyIfHost(matchId)
            if (res.isFailure) {
                _actionState.update {
                    it.copy(errorMessage = friendlyFirestoreErrorMessage(res.exceptionOrNull(), "Need at least 2 players"))
                }
            }
        }
    }

    fun cancelWaitingMatch(matchId: String) {
        viewModelScope.launch {
            onlineRepository.deleteWaitingMatch(matchId)
            _actionState.update { it.copy(activeRoomId = null, feedbackMessage = "Room closed") }
        }
    }

    fun removeFriend(friendUid: String) {
        viewModelScope.launch {
            onlineRepository.removeFriend(friendUid)
        }
    }

    fun clearBanner() {
        _actionState.update { it.copy(feedbackMessage = null, errorMessage = null) }
    }

    fun confirmSessionTakeover() {
        _actionState.update { it.copy(pendingSessionTakeover = null) }
        viewModelScope.launch {
            if (deviceSessionId.isBlank()) {
                deviceSessionId = prefsRepository.getOrCreateDeviceSessionId()
            }
            claimSessionAndBootstrap()
        }
    }

    fun cancelSessionTakeover() {
        _actionState.update {
            it.copy(
                pendingSessionTakeover = null,
                cancelSessionSignOutEvent = System.currentTimeMillis()
            )
        }
    }

    fun syncPremiumStatusToSession(isPremium: Boolean, planId: String?) {
        pendingPremiumActive = isPremium
        pendingPremiumPlanId = planId
        if (!sessionClaimed || deviceSessionId.isBlank()) return
        if (lastSyncedPremiumActive == isPremium && lastSyncedPremiumPlanId == planId) return
        viewModelScope.launch {
            val res = onlineRepository.syncPremiumMirror(
                uid = currentUserId,
                sessionId = deviceSessionId,
                premiumActive = isPremium,
                premiumPlanId = planId
            )
            if (res.isSuccess) {
                lastSyncedPremiumActive = isPremium
                lastSyncedPremiumPlanId = planId
            }
        }
    }

    private suspend fun claimSessionAndBootstrap() {
        if (deviceSessionId.isBlank()) {
            deviceSessionId = prefsRepository.getOrCreateDeviceSessionId()
        }
        val claimRes = onlineRepository.claimActiveSession(
            uid = currentUserId,
            sessionId = deviceSessionId,
            deviceName = deviceDisplayName,
            platform = "ANDROID",
            premiumActive = pendingPremiumActive,
            premiumPlanId = pendingPremiumPlanId
        )
        if (claimRes.isSuccess) {
            sessionClaimed = true
            lastSyncedPremiumActive = pendingPremiumActive
            lastSyncedPremiumPlanId = pendingPremiumPlanId
            startActiveSessionObserver()
        }

        val prefs = prefsRepository.preferencesFlow.first()
        val fallbackName = prefs.onlineDisplayName.ifBlank {
            initialGoogleName?.trim()?.takeIf { it.isNotBlank() }
                ?: prefs.playerNames.values.firstOrNull()
                ?: "Asta Chamma Player"
        }.take(30)
        _actionState.update { it.copy(displayNameInput = fallbackName) }

        val ensureRes = onlineRepository.ensureProfileAndPresence(
            displayName = fallbackName,
            status = OnlineStatus.ONLINE,
            currentMatchId = null,
            preserveExistingName = true
        )
        if (ensureRes.isFailure) {
            // Never trap the player in the PostLoginNamePopup when Firestore is unavailable or quota-limited.
            _actionState.update {
                it.copy(
                    displayNameInput = fallbackName,
                    isNameConfirmed = prefs.onlineNameConfirmed,
                    isNameFieldLocked = prefs.onlineNameConfirmed,
                    showPostLoginNamePopup = false,
                    errorMessage = friendlyFirestoreErrorMessage(
                        ensureRes.exceptionOrNull(),
                        "Could not connect to online server"
                    )
                )
            }
            return
        }
        val profile = ensureRes.getOrNull()
        val resolvedName = profile?.displayName?.takeIf { it.isNotBlank() } ?: fallbackName
        val alreadyConfirmed = (profile?.hasConfirmedName == true) || prefs.onlineNameConfirmed
        prefsRepository.saveOnlineDisplayName(resolvedName, confirmed = alreadyConfirmed)
        _actionState.update {
            it.copy(
                displayNameInput = resolvedName,
                isNameConfirmed = alreadyConfirmed,
                isNameFieldLocked = alreadyConfirmed,
                showPostLoginNamePopup = !alreadyConfirmed
            )
        }
    }

    private fun startActiveSessionObserver() {
        sessionObserverJob?.cancel()
        sessionObserverJob = viewModelScope.launch {
            onlineRepository.observeActiveSession(currentUserId)
                .collect { remote ->
                    if (!sessionClaimed || remote == null) return@collect
                    if (remote.activeSessionId.isNotBlank() && remote.activeSessionId != deviceSessionId) {
                        val otherPlatform = when (remote.platform.uppercase()) {
                            "WEB" -> "Web Browser"
                            "WINDOWS" -> "Windows PC"
                            else -> "Android"
                        }
                        val otherName = remote.deviceName.ifBlank { "another device" }
                        sessionClaimed = false
                        sessionObserverJob?.cancel()
                        _actionState.update {
                            it.copy(
                                forcedLogoutMessage = "You were logged out because your account signed in on $otherName ($otherPlatform)."
                            )
                        }
                    }
                }
        }
    }

    suspend fun prepareSignOutPresence() {
        sessionObserverJob?.cancel()
        if (sessionClaimed && deviceSessionId.isNotBlank()) {
            onlineRepository.clearActiveSessionIfMatches(currentUserId, deviceSessionId)
            sessionClaimed = false
        }
        if (sessionBootstrapped) {
            onlineRepository.updatePresence(OnlineStatus.OFFLINE, null)
        }
    }

    fun registerFcmToken(deviceId: String) {
        try {
            FirebaseMessaging.getInstance().token.addOnSuccessListener { token ->
                val clean = token?.trim().orEmpty()
                if (clean.length < 10) return@addOnSuccessListener
                viewModelScope.launch {
                    val lastSaved = prefsRepository.preferencesFlow.first().lastFcmToken
                    if (lastSaved == clean) return@launch
                    val res = onlineRepository.saveFcmToken(deviceId, clean)
                    if (res.isSuccess) {
                        prefsRepository.saveLastFcmToken(clean)
                    }
                }
            }
        } catch (_: Exception) {
            // Firebase Messaging unavailable in non-GMS/unit-test environments
        }
    }

    companion object {
        const val TOP_LEADERBOARD_LIMIT = 10

        fun buildRankingsSnapshot(
            profiles: List<PlayerProfile>,
            currentUserId: String = "",
            currentUserProfile: PlayerProfile? = null
        ): RankingsSnapshot {
            val keys = UtcPeriodKeys.current()
            val honorsByUid = mutableMapOf<String, MutableList<RankingPeriod>>()

            // First determine #1 leader for each period (requires at least 1 win in that period)
            val sortedByPeriod = RankingPeriod.entries.associateWith { period ->
                profiles.sortedWith(
                    compareByDescending<PlayerProfile> { it.winsForPeriod(period, keys) }
                        .thenByDescending { it.gamesWon }
                        .thenByDescending { it.totalCaptures }
                        .thenByDescending { it.totalEights + it.totalFours }
                        .thenBy { it.displayName.lowercase() }
                )
            }

            RankingPeriod.entries.forEach { period ->
                val leader = sortedByPeriod[period]?.firstOrNull()
                if (leader != null && leader.winsForPeriod(period, keys) > 0 && leader.userId.isNotBlank()) {
                    honorsByUid.getOrPut(leader.userId) { mutableListOf() }.add(period)
                }
            }

            // Keep strictly Top 10 players per category
            val rowsByPeriod = RankingPeriod.entries.associateWith { period ->
                val ordered = sortedByPeriod[period].orEmpty()
                ordered.take(TOP_LEADERBOARD_LIMIT).mapIndexed { idx, prof ->
                    RankedPlayerRow(
                        rank = idx + 1,
                        profile = prof,
                        periodWins = prof.winsForPeriod(period, keys),
                        earnedHonors = honorsByUid[prof.userId].orEmpty()
                    )
                }
            }

            // Track the signed-in player's rank per category (exact rank if present, else rank=0 -> "10+")
            val currentUserRowByPeriod = if (currentUserId.isNotBlank()) {
                RankingPeriod.entries.mapNotNull { period ->
                    val ordered = sortedByPeriod[period].orEmpty()
                    val existingIdx = ordered.indexOfFirst { it.userId == currentUserId }
                    when {
                        existingIdx >= 0 -> {
                            val prof = ordered[existingIdx]
                            period to RankedPlayerRow(
                                rank = existingIdx + 1,
                                profile = prof,
                                periodWins = prof.winsForPeriod(period, keys),
                                earnedHonors = honorsByUid[prof.userId].orEmpty()
                            )
                        }
                        currentUserProfile != null -> {
                            period to RankedPlayerRow(
                                rank = 0,
                                profile = currentUserProfile,
                                periodWins = currentUserProfile.winsForPeriod(period, keys),
                                earnedHonors = honorsByUid[currentUserId].orEmpty()
                            )
                        }
                        else -> null
                    }
                }.toMap()
            } else {
                emptyMap()
            }

            return RankingsSnapshot(
                periodKeys = keys,
                rowsByPeriod = rowsByPeriod,
                currentUserRowByPeriod = currentUserRowByPeriod,
                honorsByUid = honorsByUid
            )
        }
    }
}
