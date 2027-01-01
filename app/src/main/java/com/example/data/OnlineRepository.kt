package com.example.data

import android.content.Context
import com.example.R
import com.example.engine.JiggyEngine
import com.example.model.ActiveDeviceSession
import com.example.model.DiceMode
import com.example.model.FriendEntry
import com.example.model.FriendInviteStatus
import com.example.model.FriendMatchInvite
import com.example.model.FriendRequestEntry
import com.example.model.FriendRequestStatus
import com.example.model.GameLevel
import com.example.model.GamePiece
import com.example.model.MatchChatMessage
import com.example.model.MatchMode
import com.example.model.MatchReaction
import com.example.model.OnlineMatchRoom
import com.example.model.OnlineMatchStatus
import com.example.model.OnlineStatus
import com.example.model.PieceType
import com.example.model.PlayerId
import com.example.model.PlayerProfile
import com.example.model.PlayerStats
import com.example.model.ResolvedDiceTool
import com.example.model.RollResult
import com.example.model.TurnHistoryEntry
import com.example.model.TurnPhase
import com.example.model.UtcPeriodKeys
import com.example.model.VoiceAudioPacket
import com.example.model.VoiceParticipantState
import com.example.notifications.AppAnnouncement
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.Query
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await
import kotlin.random.Random

class OnlineRepository(
    private val db: FirebaseFirestore,
    private val auth: FirebaseAuth = Firebase.auth
) {
    constructor(context: Context) : this(
        FirebaseFirestore.getInstance(
            context.applicationContext.getString(R.string.firestore_database_id)
        )
    )

    private fun requireUserId(): String {
        return auth.currentUser?.uid
            ?: throw IllegalStateException("User must be signed in with Google before accessing online Asta Chamma.")
    }

    sealed interface FriendRequestOutcome {
        data class Sent(val requestId: String) : FriendRequestOutcome
        data class MutualAccepted(val friendName: String) : FriendRequestOutcome
    }

    sealed interface ReplayRequestOutcome {
        data class InviteSent(val inviteId: String, val room: OnlineMatchRoom) : ReplayRequestOutcome
        data class MutualStarted(val room: OnlineMatchRoom) : ReplayRequestOutcome
    }

    // --- 1. Player Profile, Online Stats, Rankings & Online Presence ---

    suspend fun ensureProfileAndPresence(
        displayName: String,
        status: OnlineStatus = OnlineStatus.ONLINE,
        currentMatchId: String? = null,
        preserveExistingName: Boolean = true
    ): Result<PlayerProfile?> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Not signed in"))
        val path = "playerProfiles/$uid"
        val cleanName = displayName.trim().ifEmpty { "Asta Chamma Player" }.take(30)
        val keys = UtcPeriodKeys.current()
        return try {
            val docRef = db.collection("playerProfiles").document(uid)
            val snap = docRef.get().await()
            if (!snap.exists()) {
                val payload = mapOf(
                    "userId" to uid,
                    "displayName" to cleanName,
                    "onlineStatus" to status.name,
                    "currentMatchId" to currentMatchId,
                    "hasConfirmedName" to false,
                    "publicLeaderboard" to true,
                    "gamesPlayed" to 0,
                    "gamesWon" to 0,
                    "totalFours" to 0,
                    "totalEights" to 0,
                    "totalCaptures" to 0,
                    "dayKey" to keys.dayKey,
                    "dayWins" to 0,
                    "weekKey" to keys.weekKey,
                    "weekWins" to 0,
                    "monthKey" to keys.monthKey,
                    "monthWins" to 0,
                    "yearKey" to keys.yearKey,
                    "yearWins" to 0,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp(),
                    "lastSeenAt" to FieldValue.serverTimestamp()
                ).filterValues { it != null } as Map<String, Any>
                docRef.set(payload).await()
            } else {
                val existingName = snap.getString("displayName")?.takeIf { it.isNotBlank() }
                val finalName = if (preserveExistingName && existingName != null) existingName else cleanName
                val updateMap = mutableMapOf<String, Any>(
                    "displayName" to finalName,
                    "onlineStatus" to status.name,
                    "publicLeaderboard" to true,
                    "updatedAt" to FieldValue.serverTimestamp(),
                    "lastSeenAt" to FieldValue.serverTimestamp()
                )
                if (currentMatchId != null) {
                    updateMap["currentMatchId"] = currentMatchId
                } else if (snap.contains("currentMatchId")) {
                    updateMap["currentMatchId"] = FieldValue.delete()
                }
                docRef.update(updateMap).await()
                val existing = snap.toObject(PlayerProfile::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                return Result.success(
                    existing?.copy(
                        displayName = finalName,
                        onlineStatus = status.name,
                        currentMatchId = currentMatchId
                    )
                )
            }
            val created = PlayerProfile(
                id = uid,
                userId = uid,
                displayName = cleanName,
                onlineStatus = status.name,
                currentMatchId = currentMatchId,
                hasConfirmedName = false
            )
            Result.success(created)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    suspend fun saveConfirmedDisplayName(
        displayName: String,
        currentMatchId: String? = null
    ): Result<Unit> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Not signed in"))
        val cleanName = displayName.trim().take(30)
        if (cleanName.isEmpty()) return Result.failure(IllegalArgumentException("Name cannot be empty"))
        val path = "playerProfiles/$uid"
        val keys = UtcPeriodKeys.current()
        return try {
            val docRef = db.collection("playerProfiles").document(uid)
            val snap = docRef.get().await()
            if (!snap.exists()) {
                val payload = mapOf(
                    "userId" to uid,
                    "displayName" to cleanName,
                    "onlineStatus" to OnlineStatus.ONLINE.name,
                    "currentMatchId" to currentMatchId,
                    "hasConfirmedName" to true,
                    "publicLeaderboard" to true,
                    "gamesPlayed" to 0,
                    "gamesWon" to 0,
                    "totalFours" to 0,
                    "totalEights" to 0,
                    "totalCaptures" to 0,
                    "dayKey" to keys.dayKey,
                    "dayWins" to 0,
                    "weekKey" to keys.weekKey,
                    "weekWins" to 0,
                    "monthKey" to keys.monthKey,
                    "monthWins" to 0,
                    "yearKey" to keys.yearKey,
                    "yearWins" to 0,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp(),
                    "lastSeenAt" to FieldValue.serverTimestamp()
                ).filterValues { it != null } as Map<String, Any>
                docRef.set(payload).await()
            } else {
                docRef.update(
                    mapOf(
                        "displayName" to cleanName,
                        "hasConfirmedName" to true,
                        "publicLeaderboard" to true,
                        "updatedAt" to FieldValue.serverTimestamp(),
                        "lastSeenAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    suspend fun recordOnlineMatchStats(
        won: Boolean,
        foursRolled: Int,
        eightsRolled: Int,
        captures: Int
    ): Result<Unit> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Not signed in"))
        val path = "playerProfiles/$uid"
        val keys = UtcPeriodKeys.current()
        val safeFours = foursRolled.coerceAtLeast(0)
        val safeEights = eightsRolled.coerceAtLeast(0)
        val safeCaptures = captures.coerceAtLeast(0)
        return try {
            val docRef = db.collection("playerProfiles").document(uid)
            db.runTransaction { tx ->
                val snap = tx.get(docRef)
                if (!snap.exists()) {
                    val payload = mapOf(
                        "userId" to uid,
                        "displayName" to (auth.currentUser?.displayName?.trim()?.take(30)?.ifBlank { "Player" } ?: "Player"),
                        "onlineStatus" to OnlineStatus.ONLINE.name,
                        "hasConfirmedName" to false,
                        "publicLeaderboard" to true,
                        "gamesPlayed" to 1,
                        "gamesWon" to if (won) 1 else 0,
                        "totalFours" to safeFours,
                        "totalEights" to safeEights,
                        "totalCaptures" to safeCaptures,
                        "dayKey" to keys.dayKey,
                        "dayWins" to if (won) 1 else 0,
                        "weekKey" to keys.weekKey,
                        "weekWins" to if (won) 1 else 0,
                        "monthKey" to keys.monthKey,
                        "monthWins" to if (won) 1 else 0,
                        "yearKey" to keys.yearKey,
                        "yearWins" to if (won) 1 else 0,
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp(),
                        "lastSeenAt" to FieldValue.serverTimestamp()
                    )
                    tx.set(docRef, payload)
                } else {
                    val prevPlayed = (snap.get("gamesPlayed") as? Number)?.toInt() ?: 0
                    val prevWon = (snap.get("gamesWon") as? Number)?.toInt() ?: 0
                    val prevFours = (snap.get("totalFours") as? Number)?.toInt() ?: 0
                    val prevEights = (snap.get("totalEights") as? Number)?.toInt() ?: 0
                    val prevCaptures = (snap.get("totalCaptures") as? Number)?.toInt() ?: 0

                    val prevDayKey = snap.getString("dayKey") ?: ""
                    val prevDayWins = if (prevDayKey == keys.dayKey) ((snap.get("dayWins") as? Number)?.toInt() ?: 0) else 0
                    val prevWeekKey = snap.getString("weekKey") ?: ""
                    val prevWeekWins = if (prevWeekKey == keys.weekKey) ((snap.get("weekWins") as? Number)?.toInt() ?: 0) else 0
                    val prevMonthKey = snap.getString("monthKey") ?: ""
                    val prevMonthWins = if (prevMonthKey == keys.monthKey) ((snap.get("monthWins") as? Number)?.toInt() ?: 0) else 0
                    val prevYearKey = snap.getString("yearKey") ?: ""
                    val prevYearWins = if (prevYearKey == keys.yearKey) ((snap.get("yearWins") as? Number)?.toInt() ?: 0) else 0

                    val winDelta = if (won) 1 else 0
                    tx.update(
                        docRef,
                        mapOf(
                            "publicLeaderboard" to true,
                            "gamesPlayed" to (prevPlayed + 1),
                            "gamesWon" to (prevWon + winDelta),
                            "totalFours" to (prevFours + safeFours),
                            "totalEights" to (prevEights + safeEights),
                            "totalCaptures" to (prevCaptures + safeCaptures),
                            "dayKey" to keys.dayKey,
                            "dayWins" to (prevDayWins + winDelta),
                            "weekKey" to keys.weekKey,
                            "weekWins" to (prevWeekWins + winDelta),
                            "monthKey" to keys.monthKey,
                            "monthWins" to (prevMonthWins + winDelta),
                            "yearKey" to keys.yearKey,
                            "yearWins" to (prevYearWins + winDelta),
                            "updatedAt" to FieldValue.serverTimestamp(),
                            "lastSeenAt" to FieldValue.serverTimestamp()
                        )
                    )
                }
            }.await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    fun observeLeaderboardProfiles(): Flow<List<PlayerProfile>> {
        val path = "playerProfiles"
        return db.collection(path)
            .whereEqualTo("publicLeaderboard", true)
            .limit(25)
            .snapshots()
            .map { snapshot ->
                snapshot.toObjects(PlayerProfile::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
            }
            .catch { error ->
                val unwrapped = unwrapFirestoreError(error)
                if (auth.currentUser?.uid != null) {
                    handleFirestoreError(unwrapped, OperationType.LIST, path)
                }
                throw error
            }
    }

    suspend fun updatePresence(status: OnlineStatus, currentMatchId: String? = null): Result<Unit> {
        val uid = auth.currentUser?.uid ?: return Result.success(Unit)
        val path = "playerProfiles/$uid"
        return try {
            val docRef = db.collection("playerProfiles").document(uid)
            val snap = docRef.get().await()
            if (!snap.exists()) return Result.success(Unit)
            val updateMap = mutableMapOf<String, Any>(
                "onlineStatus" to status.name,
                "publicLeaderboard" to true,
                "updatedAt" to FieldValue.serverTimestamp(),
                "lastSeenAt" to FieldValue.serverTimestamp()
            )
            if (currentMatchId != null) {
                updateMap["currentMatchId"] = currentMatchId
            } else if (snap.contains("currentMatchId")) {
                updateMap["currentMatchId"] = FieldValue.delete()
            }
            docRef.update(updateMap).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    fun observeProfile(userId: String): Flow<PlayerProfile?> {
        if (userId.isBlank()) return flowOf(null)
        val path = "playerProfiles/$userId"
        return db.collection("playerProfiles").document(userId)
            .snapshots()
            .map { snap ->
                if (snap.exists()) {
                    snap.toObject(PlayerProfile::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                } else null
            }
            .catch { error ->
                val unwrapped = unwrapFirestoreError(error)
                if (auth.currentUser?.uid != null) {
                    handleFirestoreError(unwrapped, OperationType.GET, path)
                }
                throw error
            }
    }

    // --- 2. Friends & Live Friend Online Status ---

    @OptIn(ExperimentalCoroutinesApi::class)
    fun observeFriendsWithPresence(userId: String): Flow<List<FriendEntry>> {
        if (userId.isBlank()) return flowOf(emptyList())
        val path = "users/$userId/friends"
        return db.collection("users").document(userId).collection("friends")
            .snapshots()
            .map { snapshot ->
                snapshot.toObjects(FriendEntry::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    .sortedBy { it.displayName.lowercase() }
            }
            .catch { error ->
                val unwrapped = unwrapFirestoreError(error)
                if (auth.currentUser?.uid == userId) {
                    handleFirestoreError(unwrapped, OperationType.LIST, path)
                }
                throw error
            }
    }

    @OptIn(ExperimentalCoroutinesApi::class)
    fun observeFriendProfiles(friendEntries: List<FriendEntry>): Flow<Map<String, PlayerProfile>> {
        val uids = friendEntries.map { it.friendUid }.distinct().take(20)
        if (uids.isEmpty()) return flowOf(emptyMap())
        val profileFlows = uids.map { friendUid ->
            observeProfile(friendUid).catch { emit(null) }.map { profile -> friendUid to profile }
        }
        return combine(profileFlows) { pairs ->
            pairs.mapNotNull { (uid, profile) -> profile?.let { uid to it } }.toMap()
        }
    }

    suspend fun addFriend(
        friendUid: String,
        friendDisplayName: String,
        fromMatchId: String? = null
    ): Result<Unit> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Sign in required"))
        if (friendUid == uid || friendUid.isBlank()) {
            return Result.failure(IllegalArgumentException("Cannot add yourself as a friend"))
        }
        val path = "users/$uid/friends/$friendUid"
        return try {
            val docRef = db.collection("users").document(uid).collection("friends").document(friendUid)
            val existing = docRef.get().await()
            val cleanName = friendDisplayName.trim().ifEmpty { "Player" }.take(30)
            if (existing.exists()) {
                val updateMap = mutableMapOf<String, Any>(
                    "displayName" to cleanName,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                if (!fromMatchId.isNullOrBlank()) {
                    updateMap["addedFromMatchId"] = fromMatchId
                }
                docRef.update(updateMap).await()
            } else {
                val payload = mapOf(
                    "friendUid" to friendUid,
                    "displayName" to cleanName,
                    "addedFromMatchId" to fromMatchId?.takeIf { it.isNotBlank() },
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                ).filterValues { it != null } as Map<String, Any>
                docRef.set(payload).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    suspend fun removeFriend(friendUid: String): Result<Unit> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Sign in required"))
        val path = "users/$uid/friends/$friendUid"
        return try {
            db.collection("users").document(uid).collection("friends").document(friendUid).delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    // --- 2b. In-Game Friend Requests (Active Online Matches Only, 10s Timer + Mutual Acceptance) ---

    fun observeIncomingFriendRequests(userId: String): Flow<List<FriendRequestEntry>> {
        if (userId.isBlank()) return flowOf(emptyList())
        val path = "friendRequests"
        return db.collection(path)
            .whereEqualTo("recipientUid", userId)
            .whereEqualTo("status", FriendRequestStatus.PENDING.name)
            .snapshots()
            .map { snapshot ->
                snapshot.toObjects(FriendRequestEntry::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    .sortedByDescending { it.createdAt?.seconds ?: 0L }
            }
            .catch { error ->
                val unwrapped = unwrapFirestoreError(error)
                if (auth.currentUser?.uid == userId) {
                    handleFirestoreError(unwrapped, OperationType.LIST, path)
                }
                throw error
            }
    }

    fun observeOutgoingFriendRequests(userId: String): Flow<List<FriendRequestEntry>> {
        if (userId.isBlank()) return flowOf(emptyList())
        val path = "friendRequests"
        return db.collection(path)
            .whereEqualTo("senderUid", userId)
            .snapshots()
            .map { snapshot ->
                snapshot.toObjects(FriendRequestEntry::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    .sortedByDescending { it.updatedAt?.seconds ?: 0L }
            }
            .catch { error ->
                val unwrapped = unwrapFirestoreError(error)
                if (auth.currentUser?.uid == userId) {
                    handleFirestoreError(unwrapped, OperationType.LIST, path)
                }
                throw error
            }
    }

    suspend fun sendFriendRequestWithMutualCheck(
        senderName: String,
        recipientUid: String,
        recipientName: String,
        matchId: String
    ): Result<FriendRequestOutcome> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Sign in required"))
        if (recipientUid == uid || recipientUid.isBlank()) {
            return Result.failure(IllegalArgumentException("Cannot send a friend request to yourself"))
        }
        val path = "friendRequests"
        val nowMs = System.currentTimeMillis()
        return try {
            // Check if the other player already sent us a PENDING friend request -> Mutual Acceptance!
            val incomingSnap = db.collection(path)
                .whereEqualTo("recipientUid", uid)
                .whereEqualTo("status", FriendRequestStatus.PENDING.name)
                .get()
                .await()
            val mutualPending = incomingSnap
                .toObjects(FriendRequestEntry::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                .firstOrNull { req ->
                    req.senderUid == recipientUid &&
                        (nowMs - (req.createdAt?.toDate()?.time ?: nowMs)) <= 20_000L
                }

            if (mutualPending != null) {
                db.collection(path).document(mutualPending.id).update(
                    mapOf(
                        "status" to FriendRequestStatus.ACCEPTED.name,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
                addFriend(recipientUid, recipientName, matchId)
                return Result.success(FriendRequestOutcome.MutualAccepted(recipientName))
            }

            val docRef = db.collection(path).document()
            val payload = mapOf(
                "senderUid" to uid,
                "senderName" to senderName.trim().ifEmpty { "Player" }.take(30),
                "recipientUid" to recipientUid,
                "recipientName" to recipientName.trim().ifEmpty { "Opponent" }.take(30),
                "matchId" to matchId,
                "status" to FriendRequestStatus.PENDING.name,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            docRef.set(payload).await()
            Result.success(FriendRequestOutcome.Sent(docRef.id))
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun respondToFriendRequest(
        request: FriendRequestEntry,
        status: FriendRequestStatus
    ): Result<Unit> {
        requireUserId()
        val path = "friendRequests/${request.id}"
        return try {
            db.collection("friendRequests").document(request.id).update(
                mapOf(
                    "status" to status.name,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            if (status == FriendRequestStatus.ACCEPTED) {
                addFriend(request.senderUid, request.senderName, request.matchId)
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    // --- 3. Friend Replay Invites (10s Timer + Mutual Acceptance) ---

    fun observeIncomingFriendInvites(userId: String): Flow<List<FriendMatchInvite>> {
        if (userId.isBlank()) return flowOf(emptyList())
        val path = "friendInvites"
        return db.collection(path)
            .whereEqualTo("recipientUid", userId)
            .whereEqualTo("status", FriendInviteStatus.PENDING.name)
            .snapshots()
            .map { snapshot ->
                snapshot.toObjects(FriendMatchInvite::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    .sortedByDescending { it.createdAt?.seconds ?: 0L }
            }
            .catch { error ->
                val unwrapped = unwrapFirestoreError(error)
                if (auth.currentUser?.uid == userId) {
                    handleFirestoreError(unwrapped, OperationType.LIST, path)
                }
                throw error
            }
    }

    fun observeOutgoingFriendInvites(userId: String): Flow<List<FriendMatchInvite>> {
        if (userId.isBlank()) return flowOf(emptyList())
        val path = "friendInvites"
        return db.collection(path)
            .whereEqualTo("senderUid", userId)
            .snapshots()
            .map { snapshot ->
                snapshot.toObjects(FriendMatchInvite::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    .sortedByDescending { it.updatedAt?.seconds ?: 0L }
            }
            .catch { error ->
                val unwrapped = unwrapFirestoreError(error)
                if (auth.currentUser?.uid == userId) {
                    handleFirestoreError(unwrapped, OperationType.LIST, path)
                }
                throw error
            }
    }

    suspend fun sendFriendInvite(
        senderName: String,
        recipientUid: String,
        matchRoom: OnlineMatchRoom,
        sourceMatchId: String? = null
    ): Result<String> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Sign in required"))
        val docRef = db.collection("friendInvites").document()
        val path = docRef.path
        return try {
            val payload = mapOf(
                "senderUid" to uid,
                "senderName" to senderName.trim().ifEmpty { "Friend" }.take(30),
                "recipientUid" to recipientUid,
                "matchId" to matchRoom.id,
                "inviteCode" to matchRoom.inviteCode,
                "matchMode" to matchRoom.matchMode.name,
                "gameLevel" to matchRoom.gameLevel.name,
                "sourceMatchId" to sourceMatchId?.takeIf { it.isNotBlank() },
                "status" to FriendInviteStatus.PENDING.name,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            ).filterValues { it != null } as Map<String, Any>
            docRef.set(payload).await()
            Result.success(docRef.id)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun requestReplayWithMutualCheck(
        senderName: String,
        recipientUid: String,
        matchMode: MatchMode,
        gameLevel: GameLevel = GameLevel.EASY,
        diceMode: DiceMode,
        bonusTurnOnSpecial: Boolean,
        sourceMatchId: String? = null
    ): Result<ReplayRequestOutcome> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Sign in required"))
        val nowMs = System.currentTimeMillis()
        return try {
            // Check if opponent already sent us a PENDING replay invite -> Mutual Acceptance!
            val incomingSnap = db.collection("friendInvites")
                .whereEqualTo("recipientUid", uid)
                .whereEqualTo("status", FriendInviteStatus.PENDING.name)
                .get()
                .await()
            val mutualInvite = incomingSnap
                .toObjects(FriendMatchInvite::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                .firstOrNull { inv ->
                    inv.senderUid == recipientUid &&
                        (nowMs - (inv.createdAt?.toDate()?.time ?: nowMs)) <= 20_000L
                }

            if (mutualInvite != null) {
                respondToFriendInvite(mutualInvite.id, FriendInviteStatus.ACCEPTED)
                val joined = joinMatchById(mutualInvite.matchId, senderName, diceMode)
                return joined.fold(
                    onSuccess = { room -> Result.success(ReplayRequestOutcome.MutualStarted(room)) },
                    onFailure = { err -> Result.failure(err) }
                )
            }

            val createdRoom = createOnlineMatch(
                hostName = senderName,
                matchMode = matchMode,
                gameLevel = gameLevel,
                diceMode = diceMode,
                bonusTurnOnSpecial = bonusTurnOnSpecial,
                randomPublic = false
            ).getOrElse { return Result.failure(it) }

            val inviteId = sendFriendInvite(
                senderName = senderName,
                recipientUid = recipientUid,
                matchRoom = createdRoom,
                sourceMatchId = sourceMatchId
            ).getOrElse { return Result.failure(it) }

            Result.success(ReplayRequestOutcome.InviteSent(inviteId, createdRoom))
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, "friendInvites")
            Result.failure(e)
        }
    }

    suspend fun respondToFriendInvite(
        inviteId: String,
        status: FriendInviteStatus
    ): Result<Unit> {
        requireUserId()
        val path = "friendInvites/$inviteId"
        return try {
            db.collection("friendInvites").document(inviteId).update(
                mapOf(
                    "status" to status.name,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun respondToFriendInvite(inviteId: String, accept: Boolean): Result<Unit> =
        respondToFriendInvite(inviteId, if (accept) FriendInviteStatus.ACCEPTED else FriendInviteStatus.DECLINED)

    // --- 4. Online Matchmaking, Invite Rooms & Live Sync ---

    fun observeMyMatches(userId: String): Flow<List<OnlineMatchRoom>> {
        if (userId.isBlank()) return flowOf(emptyList())
        val path = "matches"
        return db.collection(path)
            .whereArrayContains("memberUids", userId)
            .limit(25)
            .snapshots()
            .map { snapshot ->
                snapshot.documents.mapNotNull { parseMatchRoom(it) }
                    .filter { isAstaChammaRoom(it) }
                    .sortedByDescending { it.updatedAt?.seconds ?: 0L }
            }
            .catch { error ->
                val unwrapped = unwrapFirestoreError(error)
                if (auth.currentUser?.uid == userId) {
                    handleFirestoreError(unwrapped, OperationType.LIST, path)
                }
                throw error
            }
    }

    fun observeMatch(matchId: String): Flow<OnlineMatchRoom?> {
        if (matchId.isBlank()) return flowOf(null)
        val path = "matches/$matchId"
        return db.collection("matches").document(matchId)
            .snapshots()
            .map { snap -> if (snap.exists()) parseMatchRoom(snap) else null }
            .catch { error ->
                val unwrapped = unwrapFirestoreError(error)
                if (auth.currentUser?.uid != null) {
                    handleFirestoreError(unwrapped, OperationType.GET, path)
                }
                throw error
            }
    }

    suspend fun createOnlineMatch(
        hostName: String,
        matchMode: MatchMode,
        gameLevel: GameLevel = GameLevel.EASY,
        diceMode: DiceMode,
        bonusTurnOnSpecial: Boolean,
        randomPublic: Boolean,
        team1Name: String = "Team Surya",
        team2Name: String = "Team Chandra"
    ): Result<OnlineMatchRoom> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Sign in required"))
        val docRef = db.collection("matches").document()
        val path = docRef.path
        val cleanHost = hostName.trim().ifEmpty { "Player 1" }.take(30)
        val inviteCode = generateInviteCode()
        val initialTool = if (diceMode == DiceMode.TAMARIND_SEEDS) {
            ResolvedDiceTool.TAMARIND_SEEDS
        } else {
            ResolvedDiceTool.COWRIE_SHELLS
        }
        val initialPieces = JiggyEngine.createInitialPieces(matchMode, gameLevel)
        val activeSeats = JiggyEngine.activePlayersFor(matchMode)
        val seatNames = activeSeats.associate { seat ->
            seat.name to if (seat == PlayerId.ONE) cleanHost else "Waiting (${seat.seatTitle})…"
        }
        val seatDiceModes = activeSeats.associate { seat ->
            seat.name to diceMode.name
        }
        val statsMap = activeSeats.associate { seat ->
            seat.name to mapOf(
                "displayName" to (if (seat == PlayerId.ONE) cleanHost else seat.defaultName),
                "totalRolls" to 0,
                "totalStepsMoved" to 0,
                "captures" to 0,
                "specialRolls" to 0,
                "foursRolled" to 0,
                "eightsRolled" to 0
            )
        }
        val payload = mapOf(
            "hostUid" to uid,
            "inviteCode" to inviteCode,
            "randomPublic" to randomPublic,
            "matchMode" to matchMode.name,
            "gameLevel" to gameLevel.name,
            "maxPlayers" to matchMode.playerCount,
            "diceMode" to diceMode.name,
            "seatDiceModes" to seatDiceModes,
            "bonusTurnOnSpecial" to bonusTurnOnSpecial,
            "status" to OnlineMatchStatus.WAITING.name,
            "memberUids" to listOf(uid),
            "seatUids" to mapOf(PlayerId.ONE.name to uid),
            "seatNames" to seatNames,
            "team1Name" to team1Name.trim().ifEmpty { "Team Surya" }.take(30),
            "team2Name" to team2Name.trim().ifEmpty { "Team Chandra" }.take(30),
            "currentTurn" to PlayerId.ONE.name,
            "turnPhase" to TurnPhase.ROLLING.name,
            "turnCounter" to 1,
            "pendingScores" to emptyList<Int>(),
            "selectedScoreIndex" to 0,
            "pendingCaptureBonusRolls" to 0,
            "turnHadBonusTrigger" to false,
            "activeToolForTurn" to initialTool.name,
            "lastRollScore" to 0,
            "lastRollTool" to initialTool.name,
            "lastRollFacesUp" to if (gameLevel == GameLevel.HARD) List(8) { it % 2 == 0 } else listOf(true, false, true, false),
            "pieces" to initialPieces.map { pieceToMap(it) },
            "startedSeats" to emptyList<String>(),
            "innerUnlockedSeats" to emptyList<String>(),
            "statsMap" to statsMap,
            "turnHistory" to emptyList<Map<String, Any>>(),
            "statusMessage" to "${gameLevel.shortBadge} • Code $inviteCode • Waiting (${1}/${matchMode.playerCount})",
            "seatHeartbeats" to mapOf(PlayerId.ONE.name to System.currentTimeMillis()),
            "disconnectedSeats" to emptyMap<String, Long>(),
            "abandonedSeats" to emptyList<String>(),
            "botControlledSeats" to emptyMap<String, String>(),
            "createdAt" to FieldValue.serverTimestamp(),
            "updatedAt" to FieldValue.serverTimestamp()
        )
        return try {
            docRef.set(payload).await()
            val snap = docRef.get().await()
            val room = parseMatchRoom(snap)
                ?: return Result.failure(IllegalStateException("Created match could not be parsed"))
            updatePresence(OnlineStatus.IN_GAME, room.id)
            Result.success(room)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun findOrCreateRandomMatch(
        playerName: String,
        matchMode: MatchMode,
        gameLevel: GameLevel = GameLevel.EASY,
        diceMode: DiceMode,
        bonusTurnOnSpecial: Boolean
    ): Result<OnlineMatchRoom> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Sign in required"))
        return try {
            val querySnap = db.collection("matches")
                .whereEqualTo("status", OnlineMatchStatus.WAITING.name)
                .whereEqualTo("randomPublic", true)
                .whereEqualTo("matchMode", matchMode.name)
                .limit(20)
                .get()
                .await()

            val candidate = querySnap.documents
                .mapNotNull { parseMatchRoom(it) }
                .firstOrNull { room ->
                    isAstaChammaRoom(room) &&
                        room.gameLevel == gameLevel &&
                        uid !in room.memberUids &&
                        room.memberUids.size < room.maxPlayers
                }

            if (candidate != null) {
                joinMatchById(candidate.id, playerName, diceMode)
            } else {
                createOnlineMatch(
                    hostName = playerName,
                    matchMode = matchMode,
                    gameLevel = gameLevel,
                    diceMode = diceMode,
                    bonusTurnOnSpecial = bonusTurnOnSpecial,
                    randomPublic = true
                )
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.LIST, "matches")
            Result.failure(e)
        }
    }

    suspend fun joinMatchByInviteCode(
        rawCode: String,
        playerName: String,
        preferredDiceMode: DiceMode = DiceMode.COWRIE_SHELLS
    ): Result<OnlineMatchRoom> {
        requireUserId()
        val code = rawCode.trim().uppercase().replace("[^A-Z0-9]".toRegex(), "")
        if (code.length < 4) {
            return Result.failure(IllegalArgumentException("Enter a valid invite code."))
        }
        return try {
            val snap = db.collection("matches")
                .whereEqualTo("status", OnlineMatchStatus.WAITING.name)
                .whereEqualTo("inviteCode", code)
                .limit(1)
                .get()
                .await()
            val doc = snap.documents.firstOrNull()
                ?: return Result.failure(IllegalStateException("No open match found for code $code"))
            joinMatchById(doc.id, playerName, preferredDiceMode)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.LIST, "matches")
            Result.failure(e)
        }
    }

    suspend fun joinMatchById(
        matchId: String,
        playerName: String,
        preferredDiceMode: DiceMode = DiceMode.COWRIE_SHELLS
    ): Result<OnlineMatchRoom> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Sign in required"))
        val cleanId = matchId.trim()
        if (cleanId.isBlank()) return Result.failure(IllegalArgumentException("Invalid match link"))
        val path = "matches/$cleanId"
        val cleanName = playerName.trim().ifEmpty { "Player" }.take(30)

        return try {
            val docRef = db.collection("matches").document(cleanId)
            val joinedRoom = db.runTransaction { tx ->
                val snap = tx.get(docRef)
                if (!snap.exists()) {
                    throw IllegalStateException("Match room does not exist or expired.")
                }
                val room = parseMatchRoom(snap)
                    ?: throw IllegalStateException("Invalid match data.")
                if (!isAstaChammaRoom(room)) {
                    throw IllegalStateException("This room uses an older board format. Please create a new Asta Chamma match.")
                }

                if (uid in room.memberUids) {
                    return@runTransaction room
                }
                if (room.status != OnlineMatchStatus.WAITING) {
                    throw IllegalStateException("This match has already started.")
                }
                val seatsOrder = JiggyEngine.activePlayersFor(room.matchMode)
                val openSeat = seatsOrder.firstOrNull { it !in room.seatUids }
                    ?: throw IllegalStateException("Match room is already full.")

                val nextMembers = room.memberUids + uid
                val nextSeatUids = room.seatUids + (openSeat to uid)
                val nextSeatNames = room.seatNames + (openSeat to cleanName)
                val nextSeatDiceModes = room.seatDiceModes + (openSeat to preferredDiceMode)
                val nextStats = room.statsByPlayer.toMutableMap().apply {
                    put(openSeat, PlayerStats(openSeat, cleanName, openSeat.seatTitle))
                }
                val isNowFull = nextMembers.size >= room.maxPlayers
                val nextStatus = if (isNowFull) OnlineMatchStatus.ACTIVE else OnlineMatchStatus.WAITING
                val nextStatusMsg = if (isNowFull) {
                    "${nextSeatNames[PlayerId.ONE] ?: "Player 1"}'s turn — Roll to begin!"
                } else {
                    "Invite Code ${room.inviteCode} • ${nextMembers.size}/${room.maxPlayers} joined"
                }

                tx.update(
                    docRef,
                    mapOf(
                        "memberUids" to nextMembers,
                        "seatUids" to nextSeatUids.mapKeys { it.key.name },
                        "seatNames" to nextSeatNames.mapKeys { it.key.name },
                        "seatDiceModes" to nextSeatDiceModes.mapKeys { it.key.name }.mapValues { it.value.name },
                        "status" to nextStatus.name,
                        "currentTurn" to PlayerId.ONE.name,
                        "pieces" to room.pieces.map { pieceToMap(it) },
                        "statsMap" to nextStats.map { (seat, st) -> seat.name to statsToMap(st) }.toMap(),
                        "statusMessage" to nextStatusMsg,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
                room.copy(
                    memberUids = nextMembers,
                    seatUids = nextSeatUids,
                    seatNames = nextSeatNames,
                    seatDiceModes = nextSeatDiceModes,
                    status = nextStatus,
                    statusMessage = nextStatusMsg
                )
            }.await()
            updatePresence(OnlineStatus.IN_GAME, joinedRoom.id)
            Result.success(joinedRoom)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun startMatchEarlyIfHost(matchId: String): Result<Unit> {
        val uid = requireUserId()
        val path = "matches/$matchId"
        return try {
            val docRef = db.collection("matches").document(matchId)
            val snap = docRef.get().await()
            val room = parseMatchRoom(snap) ?: return Result.failure(IllegalStateException("Match not found"))
            if (room.hostUid != uid) return Result.failure(IllegalStateException("Only host can start"))
            if (room.memberUids.size < 2) return Result.failure(IllegalStateException("Need at least 2 players"))
            docRef.update(
                mapOf(
                    "status" to OnlineMatchStatus.ACTIVE.name,
                    "statusMessage" to "${room.seatNames[PlayerId.ONE] ?: "Player 1"}'s turn — Roll to begin!",
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun syncMatchStateUpdate(
        matchId: String,
        status: OnlineMatchStatus,
        diceMode: DiceMode,
        seatDiceModes: Map<PlayerId, DiceMode>,
        bonusTurnOnSpecial: Boolean,
        currentTurn: PlayerId,
        turnPhase: TurnPhase,
        turnCounter: Int,
        pendingScores: List<Int>,
        selectedScoreIndex: Int,
        pendingCaptureBonusRolls: Int,
        turnHadBonusTrigger: Boolean,
        activeToolForTurn: ResolvedDiceTool,
        lastRollScore: Int,
        lastRollTool: ResolvedDiceTool,
        lastRollFacesUp: List<Boolean>,
        pieces: List<GamePiece>,
        startedSeats: Set<PlayerId>,
        innerUnlockedSeats: Set<PlayerId> = emptySet(),
        statsByPlayer: Map<PlayerId, PlayerStats>,
        turnHistory: List<TurnHistoryEntry>,
        winnerId: String?,
        winnerName: String?,
        statusMessage: String,
        highlightCaptureMessage: String?,
        highlightInvalidTurnMessage: String?
    ): Result<Unit> {
        requireUserId()
        val path = "matches/$matchId"
        return try {
            val docRef = db.collection("matches").document(matchId)
            val updateMap = mutableMapOf<String, Any>(
                "status" to status.name,
                "diceMode" to diceMode.name,
                "seatDiceModes" to seatDiceModes.mapKeys { it.key.name }.mapValues { it.value.name },
                "bonusTurnOnSpecial" to bonusTurnOnSpecial,
                "currentTurn" to currentTurn.name,
                "turnPhase" to turnPhase.name,
                "turnCounter" to turnCounter,
                "pendingScores" to pendingScores.take(20),
                "selectedScoreIndex" to selectedScoreIndex,
                "pendingCaptureBonusRolls" to pendingCaptureBonusRolls,
                "turnHadBonusTrigger" to turnHadBonusTrigger,
                "activeToolForTurn" to activeToolForTurn.name,
                "lastRollScore" to lastRollScore.coerceIn(0, 16),
                "lastRollTool" to lastRollTool.name,
                "lastRollFacesUp" to lastRollFacesUp.let { list ->
                    when (list.size) {
                        8, 4 -> list
                        else -> listOf(true, false, true, false)
                    }
                },
                "pieces" to pieces.map { pieceToMap(it) },
                "startedSeats" to startedSeats.map { it.name },
                "innerUnlockedSeats" to innerUnlockedSeats.map { it.name },
                "statsMap" to statsByPlayer.map { (seat, st) -> seat.name to statsToMap(st) }.toMap(),
                "turnHistory" to turnHistory.take(40).map { historyToMap(it) },
                "statusMessage" to statusMessage.take(200),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            if (winnerId != null) {
                updateMap["winnerId"] = winnerId.take(20)
            }
            if (winnerName != null) {
                updateMap["winnerName"] = winnerName.take(40)
            }
            if (highlightCaptureMessage != null) {
                updateMap["highlightCaptureMessage"] = highlightCaptureMessage.take(200)
            } else {
                updateMap["highlightCaptureMessage"] = FieldValue.delete()
            }
            if (highlightInvalidTurnMessage != null) {
                updateMap["highlightInvalidTurnMessage"] = highlightInvalidTurnMessage.take(200)
            } else {
                updateMap["highlightInvalidTurnMessage"] = FieldValue.delete()
            }

            docRef.update(updateMap).await()
            if (status == OnlineMatchStatus.FINISHED) {
                updatePresence(OnlineStatus.ONLINE, null)
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun deleteWaitingMatch(matchId: String): Result<Unit> {
        requireUserId()
        val path = "matches/$matchId"
        return try {
            db.collection("matches").document(matchId).delete().await()
            updatePresence(OnlineStatus.ONLINE, null)
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    // --- 4b. Mid-Match Disconnect Grace Period (60s), Smart Continuation & 2x2 Bot Takeover ---

    suspend fun sendMatchHeartbeat(
        matchId: String,
        seat: PlayerId,
        clearOwnDisconnect: Boolean = true
    ): Result<Unit> {
        val uid = auth.currentUser?.uid ?: return Result.success(Unit)
        if (matchId.isBlank()) return Result.success(Unit)
        val path = "matches/$matchId"
        return try {
            val docRef = db.collection("matches").document(matchId)
            val nowMs = System.currentTimeMillis()
            db.runTransaction { tx ->
                val snap = tx.get(docRef)
                val room = parseMatchRoom(snap) ?: return@runTransaction
                if (room.status != OnlineMatchStatus.ACTIVE || uid !in room.memberUids) return@runTransaction
                if (seat in room.abandonedSeats) return@runTransaction

                val nextHeartbeats = room.seatHeartbeats.toMutableMap().apply { put(seat, nowMs) }
                val update = mutableMapOf<String, Any>(
                    "seatHeartbeats" to nextHeartbeats.mapKeys { it.key.name },
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                if (clearOwnDisconnect && seat in room.disconnectedSeats) {
                    val nextDisconnected = room.disconnectedSeats.toMutableMap().apply { remove(seat) }
                    update["disconnectedSeats"] = nextDisconnected.mapKeys { it.key.name }
                    val playerName = room.seatNames[seat] ?: seat.defaultName
                    update["statusMessage"] = "$playerName rejoined! Match resumed."
                }
                tx.update(docRef, update)
            }.await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun markSeatDisconnected(
        matchId: String,
        seat: PlayerId,
        disconnectedAtMs: Long = System.currentTimeMillis()
    ): Result<Unit> {
        val uid = auth.currentUser?.uid ?: return Result.success(Unit)
        if (matchId.isBlank()) return Result.success(Unit)
        val path = "matches/$matchId"
        return try {
            val docRef = db.collection("matches").document(matchId)
            db.runTransaction { tx ->
                val snap = tx.get(docRef)
                val room = parseMatchRoom(snap) ?: return@runTransaction
                if (room.status != OnlineMatchStatus.ACTIVE || uid !in room.memberUids) return@runTransaction
                if (seat in room.abandonedSeats || seat in room.botControlledSeats) return@runTransaction
                if (seat in room.disconnectedSeats) return@runTransaction

                val nextDisconnected = room.disconnectedSeats.toMutableMap().apply {
                    put(seat, disconnectedAtMs)
                }
                val playerName = room.seatNames[seat] ?: seat.defaultName
                tx.update(
                    docRef,
                    mapOf(
                        "disconnectedSeats" to nextDisconnected.mapKeys { it.key.name },
                        "statusMessage" to "$playerName left mid-match. Waiting 60s for return…",
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
            }.await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    /**
     * Resolves a seat whose 60-second grace period has expired.
     * - In 2P/3P/4P: marks seat abandoned; if 2+ active seats remain, continues match (advancing turn if needed);
     *   if only 1 active seat remains, declares that remaining player the Winner.
     * - In 2x2 Teams: if BOTH teammates are abandoned/timed-out, declares the opposing team Winner.
     *   If one teammate is still active, leaves the seat awaiting that teammate's Bot Takeover choice.
     */
    suspend fun resolveTimedOutDisconnectedSeat(
        matchId: String,
        seat: PlayerId,
        gracePeriodMs: Long = 60_000L
    ): Result<Unit> {
        val uid = auth.currentUser?.uid ?: return Result.success(Unit)
        if (matchId.isBlank()) return Result.success(Unit)
        val path = "matches/$matchId"
        return try {
            val docRef = db.collection("matches").document(matchId)
            val nowMs = System.currentTimeMillis()
            db.runTransaction { tx ->
                val snap = tx.get(docRef)
                val room = parseMatchRoom(snap) ?: return@runTransaction
                if (room.status != OnlineMatchStatus.ACTIVE || uid !in room.memberUids) return@runTransaction
                if (seat in room.abandonedSeats || seat in room.botControlledSeats) return@runTransaction
                val disconnectedAt = room.disconnectedSeats[seat] ?: return@runTransaction
                if (nowMs - disconnectedAt < gracePeriodMs) return@runTransaction

                val seatName = room.seatNames[seat] ?: seat.defaultName
                val activeOrder = JiggyEngine.activePlayersFor(room.matchMode)

                if (room.matchMode == MatchMode.TWO_TEAMS) {
                    val teammate = JiggyEngine.teammateOf(seat, room.matchMode)
                    val teammateGone = teammate == null ||
                        teammate in room.abandonedSeats ||
                        (room.disconnectedSeats[teammate]?.let { nowMs - it >= gracePeriodMs } == true)
                    if (!teammateGone) {
                        // Teammate is active; wait for teammate to accept or decline Fair Bot takeover.
                        return@runTransaction
                    }
                    // Both members of this team are gone -> opposing team wins.
                    val departingTeam = JiggyEngine.teamOf(seat, room.matchMode)
                    val winningTeam = if (departingTeam == 1) 2 else 1
                    val winningTeamName = if (winningTeam == 1) room.team1Name else room.team2Name
                    val nextAbandoned = (room.abandonedSeats + setOfNotNull(seat, teammate))
                    val nextDisconnected = room.disconnectedSeats.toMutableMap().apply {
                        remove(seat)
                        if (teammate != null) remove(teammate)
                    }
                    tx.update(
                        docRef,
                        mapOf(
                            "status" to OnlineMatchStatus.FINISHED.name,
                            "abandonedSeats" to nextAbandoned.map { it.name },
                            "disconnectedSeats" to nextDisconnected.mapKeys { it.key.name },
                            "winnerId" to "TEAM_$winningTeam",
                            "winnerName" to winningTeamName.take(40),
                            "statusMessage" to "$winningTeamName wins! Opposing team did not return.",
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    )
                    return@runTransaction
                }

                // Individual modes (2P / 3P / 4P)
                val nextAbandoned = room.abandonedSeats + seat
                val nextDisconnected = room.disconnectedSeats.toMutableMap().apply { remove(seat) }
                val remainingSeats = activeOrder.filter { it !in nextAbandoned }

                if (remainingSeats.size <= 1) {
                    val winnerSeat = remainingSeats.firstOrNull() ?: activeOrder.first()
                    val winnerName = room.seatNames[winnerSeat] ?: winnerSeat.defaultName
                    tx.update(
                        docRef,
                        mapOf(
                            "status" to OnlineMatchStatus.FINISHED.name,
                            "abandonedSeats" to nextAbandoned.map { it.name },
                            "disconnectedSeats" to nextDisconnected.mapKeys { it.key.name },
                            "winnerId" to winnerSeat.name,
                            "winnerName" to winnerName.take(40),
                            "statusMessage" to "$winnerName wins! $seatName did not return within 60s.",
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    )
                } else {
                    val nextTurn = if (room.currentTurn == seat) {
                        JiggyEngine.nextTurnPlayer(seat, room.matchMode, nextAbandoned)
                    } else {
                        room.currentTurn
                    }
                    val turnChanged = nextTurn != room.currentTurn
                    val update = mutableMapOf<String, Any>(
                        "abandonedSeats" to nextAbandoned.map { it.name },
                        "disconnectedSeats" to nextDisconnected.mapKeys { it.key.name },
                        "statusMessage" to "$seatName did not return. Match continues with ${remainingSeats.size} players!",
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                    if (turnChanged) {
                        val nextDiceMode = room.seatDiceModes[nextTurn] ?: room.diceMode
                        val nextTool = when (nextDiceMode) {
                            DiceMode.COWRIE_SHELLS -> ResolvedDiceTool.COWRIE_SHELLS
                            DiceMode.TAMARIND_SEEDS -> ResolvedDiceTool.TAMARIND_SEEDS
                            DiceMode.RANDOM_SHUFFLE -> if (Random.nextBoolean()) ResolvedDiceTool.COWRIE_SHELLS else ResolvedDiceTool.TAMARIND_SEEDS
                        }
                        update["currentTurn"] = nextTurn.name
                        update["turnPhase"] = TurnPhase.ROLLING.name
                        update["turnCounter"] = room.turnCounter + 1
                        update["pendingScores"] = emptyList<Int>()
                        update["selectedScoreIndex"] = 0
                        update["pendingCaptureBonusRolls"] = 0
                        update["turnHadBonusTrigger"] = false
                        update["activeToolForTurn"] = nextTool.name
                    }
                    tx.update(docRef, update)
                }
            }.await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    /**
     * In a 2x2 team match, after a teammate fails to return within 60s, the remaining teammate chooses
     * whether to continue with a Fair Bot taking over the departed seat, or forfeit to the opposing team.
     */
    suspend fun respondToTeammateBotOffer(
        matchId: String,
        departedSeat: PlayerId,
        acceptBot: Boolean
    ): Result<Unit> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Sign in required"))
        if (matchId.isBlank()) return Result.failure(IllegalArgumentException("Invalid match ID"))
        val path = "matches/$matchId"
        return try {
            val docRef = db.collection("matches").document(matchId)
            db.runTransaction { tx ->
                val snap = tx.get(docRef)
                val room = parseMatchRoom(snap) ?: return@runTransaction
                if (room.status != OnlineMatchStatus.ACTIVE || room.matchMode != MatchMode.TWO_TEAMS) return@runTransaction
                if (uid !in room.memberUids) return@runTransaction
                if (departedSeat in room.botControlledSeats || departedSeat in room.abandonedSeats) return@runTransaction

                val mySeat = room.seatForUid(uid) ?: return@runTransaction
                val expectedTeammate = JiggyEngine.teammateOf(departedSeat, room.matchMode)
                if (mySeat != expectedTeammate) return@runTransaction

                val nextDisconnected = room.disconnectedSeats.toMutableMap().apply { remove(departedSeat) }
                if (acceptBot) {
                    val baseName = (room.seatNames[departedSeat] ?: departedSeat.defaultName)
                        .removeSuffix(" (Bot)").trim().take(24)
                    val botLabel = "$baseName (Bot)"
                    val nextSeatNames = room.seatNames.toMutableMap().apply { put(departedSeat, botLabel) }
                    val nextBotControlled = room.botControlledSeats.toMutableMap().apply { put(departedSeat, uid) }
                    tx.update(
                        docRef,
                        mapOf(
                            "disconnectedSeats" to nextDisconnected.mapKeys { it.key.name },
                            "botControlledSeats" to nextBotControlled.mapKeys { it.key.name },
                            "seatNames" to nextSeatNames.mapKeys { it.key.name },
                            "statusMessage" to "$botLabel joined as Fair Bot teammate! Match continues.",
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    )
                } else {
                    val departingTeam = JiggyEngine.teamOf(departedSeat, room.matchMode)
                    val winningTeam = if (departingTeam == 1) 2 else 1
                    val winningTeamName = if (winningTeam == 1) room.team1Name else room.team2Name
                    val nextAbandoned = room.abandonedSeats + departedSeat
                    tx.update(
                        docRef,
                        mapOf(
                            "status" to OnlineMatchStatus.FINISHED.name,
                            "abandonedSeats" to nextAbandoned.map { it.name },
                            "disconnectedSeats" to nextDisconnected.mapKeys { it.key.name },
                            "winnerId" to "TEAM_$winningTeam",
                            "winnerName" to winningTeamName.take(40),
                            "statusMessage" to "$winningTeamName wins! Teammate declined Bot replacement.",
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    )
                }
            }.await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    // --- 5. Online Emoji Reactions & Voice Chat ---

    fun observeReactions(matchId: String): Flow<List<MatchReaction>> {
        if (matchId.isBlank()) return flowOf(emptyList())
        val path = "matches/$matchId/reactions"
        return db.collection("matches").document(matchId).collection("reactions")
            .orderBy("createdAt", Query.Direction.ASCENDING)
            .limitToLast(24)
            .snapshots()
            .map { snap ->
                snap.toObjects(MatchReaction::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
            }
            .catch { error ->
                val unwrapped = unwrapFirestoreError(error)
                if (auth.currentUser?.uid != null) {
                    handleFirestoreError(unwrapped, OperationType.LIST, path)
                }
                emit(emptyList())
            }
    }

    suspend fun sendReaction(
        matchId: String,
        senderSeat: PlayerId,
        senderName: String,
        emoji: String
    ): Result<Unit> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Sign in required"))
        val cleanEmoji = emoji.trim().take(16)
        if (cleanEmoji.isEmpty() || matchId.isBlank()) return Result.success(Unit)
        val docRef = db.collection("matches").document(matchId).collection("reactions").document()
        val path = docRef.path
        return try {
            docRef.set(
                mapOf(
                    "senderUid" to uid,
                    "senderSeat" to senderSeat.name,
                    "senderName" to senderName.trim().ifEmpty { senderSeat.defaultName }.take(30),
                    "emoji" to cleanEmoji,
                    "createdAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    fun observeChatMessages(matchId: String): Flow<List<MatchChatMessage>> {
        if (matchId.isBlank()) return flowOf(emptyList())
        val path = "matches/$matchId/chatMessages"
        return db.collection("matches").document(matchId).collection("chatMessages")
            .orderBy("createdAt", Query.Direction.ASCENDING)
            .limitToLast(60)
            .snapshots()
            .map { snap ->
                snap.toObjects(MatchChatMessage::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
            }
            .catch { error ->
                val unwrapped = unwrapFirestoreError(error)
                if (auth.currentUser?.uid != null) {
                    handleFirestoreError(unwrapped, OperationType.LIST, path)
                }
                emit(emptyList())
            }
    }

    suspend fun sendChatMessage(
        matchId: String,
        senderSeat: PlayerId,
        senderName: String,
        message: String
    ): Result<Unit> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Sign in required"))
        val cleanMsg = message.trim().take(200)
        if (cleanMsg.isEmpty() || matchId.isBlank()) return Result.success(Unit)
        val docRef = db.collection("matches").document(matchId).collection("chatMessages").document()
        val path = docRef.path
        return try {
            docRef.set(
                mapOf(
                    "senderUid" to uid,
                    "senderSeat" to senderSeat.name,
                    "senderName" to senderName.trim().ifEmpty { senderSeat.defaultName }.take(30),
                    "message" to cleanMsg,
                    "createdAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    fun observeVoiceStates(matchId: String): Flow<List<VoiceParticipantState>> {
        if (matchId.isBlank()) return flowOf(emptyList())
        val path = "matches/$matchId/voiceStates"
        return db.collection("matches").document(matchId).collection("voiceStates")
            .snapshots()
            .map { snap ->
                snap.documents.mapNotNull { doc ->
                    val data = doc.data ?: return@mapNotNull null
                    VoiceParticipantState(
                        id = doc.id,
                        userId = (data["userId"] as? String) ?: doc.id,
                        seatId = (data["seatId"] as? String) ?: PlayerId.ONE.name,
                        displayName = (data["displayName"] as? String) ?: "",
                        isMicMuted = (data["isMicMuted"] as? Boolean) ?: true,
                        isSpeakerMuted = (data["isSpeakerMuted"] as? Boolean) ?: false,
                        isSpeaking = (data["isSpeaking"] as? Boolean) ?: false,
                        updatedAt = doc.getTimestamp("updatedAt", DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    )
                }
            }
            .catch { error ->
                val unwrapped = unwrapFirestoreError(error)
                if (auth.currentUser?.uid != null) {
                    handleFirestoreError(unwrapped, OperationType.LIST, path)
                }
                emit(emptyList())
            }
    }

    suspend fun updateVoiceState(
        matchId: String,
        seatId: PlayerId,
        displayName: String,
        isMicMuted: Boolean,
        isSpeakerMuted: Boolean,
        isSpeaking: Boolean
    ): Result<Unit> {
        val uid = auth.currentUser?.uid ?: return Result.success(Unit)
        if (matchId.isBlank()) return Result.success(Unit)
        val docRef = db.collection("matches").document(matchId).collection("voiceStates").document(uid)
        val path = docRef.path
        return try {
            docRef.set(
                mapOf(
                    "userId" to uid,
                    "seatId" to seatId.name,
                    "displayName" to displayName.trim().ifEmpty { seatId.defaultName }.take(30),
                    "isMicMuted" to isMicMuted,
                    "isSpeakerMuted" to isSpeakerMuted,
                    "isSpeaking" to isSpeaking,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    suspend fun clearVoiceState(matchId: String) {
        val uid = auth.currentUser?.uid ?: return
        if (matchId.isBlank()) return
        try {
            db.collection("matches").document(matchId)
                .collection("voiceStates").document(uid).delete().await()
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
        }
    }

    fun observeVoicePackets(matchId: String): Flow<List<VoiceAudioPacket>> {
        if (matchId.isBlank()) return flowOf(emptyList())
        val path = "matches/$matchId/voicePackets"
        return db.collection("matches").document(matchId).collection("voicePackets")
            .orderBy("createdAt", Query.Direction.ASCENDING)
            .limitToLast(8)
            .snapshots()
            .map { snap ->
                snap.documents.mapNotNull { doc ->
                    val data = doc.data ?: return@mapNotNull null
                    val audioB64 = data["audioB64"] as? String ?: return@mapNotNull null
                    VoiceAudioPacket(
                        id = doc.id,
                        senderUid = (data["senderUid"] as? String) ?: "",
                        senderSeat = (data["senderSeat"] as? String) ?: PlayerId.ONE.name,
                        seq = (data["seq"] as? Number)?.toLong() ?: 0L,
                        audioB64 = audioB64,
                        sampleRate = (data["sampleRate"] as? Number)?.toInt() ?: 8000,
                        createdAt = doc.getTimestamp("createdAt", DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    )
                }
            }
            .catch { error ->
                val unwrapped = unwrapFirestoreError(error)
                if (auth.currentUser?.uid != null) {
                    handleFirestoreError(unwrapped, OperationType.LIST, path)
                }
                emit(emptyList())
            }
    }

    suspend fun sendVoicePacket(
        matchId: String,
        senderSeat: PlayerId,
        seq: Long,
        audioB64: String,
        sampleRate: Int = 8000
    ): Result<Unit> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Sign in required"))
        if (matchId.isBlank() || audioB64.isEmpty()) return Result.success(Unit)
        val docRef = db.collection("matches").document(matchId).collection("voicePackets").document()
        val path = docRef.path
        return try {
            docRef.set(
                mapOf(
                    "senderUid" to uid,
                    "senderSeat" to senderSeat.name,
                    "seq" to seq,
                    "audioB64" to audioB64.take(16384),
                    "sampleRate" to sampleRate,
                    "createdAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    // --- Serialization Helpers (Native Firestore Maps & Lists, safe Number casting) ---

    private fun generateInviteCode(): String {
        val chars = "ABCDEFGHJKLMNPQRSTUVWXYZ23456789"
        return (1..6).map { chars[Random.nextInt(chars.length)] }.joinToString("")
    }

    private fun pieceToMap(piece: GamePiece): Map<String, Any> = buildMap {
        put("id", piece.id)
        put("owner", piece.owner.name)
        put("type", piece.type.name)
        put("label", piece.label)
        put("pathIndex", piece.pathIndex)
        put("needsReEntry", piece.needsReEntry)
        put("isFinished", piece.isFinished)
        if (piece.juvvaGroupId != null) {
            put("juvvaGroupId", piece.juvvaGroupId)
        }
        if (piece.juvvaRank != com.example.model.JuvvaRank.SINGLE) {
            put("juvvaRank", piece.juvvaRank.name)
        }
    }

    private fun statsToMap(stats: PlayerStats): Map<String, Any> = mapOf(
        "displayName" to stats.displayName.take(30),
        "totalRolls" to stats.totalRolls,
        "totalStepsMoved" to stats.totalStepsMoved,
        "captures" to stats.captures,
        "specialRolls" to stats.specialRolls,
        "foursRolled" to stats.foursRolled,
        "eightsRolled" to stats.eightsRolled
    )

    private fun historyToMap(entry: TurnHistoryEntry): Map<String, Any> = mapOf(
        "turnNumber" to entry.turnNumber,
        "playerId" to entry.playerId.name,
        "playerName" to entry.playerName.take(30),
        "tool" to entry.roll.tool.name,
        "score" to entry.roll.score,
        "allSameSide" to entry.roll.allSameSide,
        "facesUp" to entry.roll.faces.map { it.isFaceUp },
        "movedPieceLabel" to (entry.movedPieceLabel ?: ""),
        "movedPieceType" to (entry.movedPieceType?.name ?: ""),
        "actionSummary" to entry.actionSummary.take(160),
        "capturedCount" to entry.capturedCount,
        "grantedBonusRoll" to entry.grantedBonusRoll,
        "wasInvalidated" to entry.wasInvalidated
    )

    @Suppress("UNCHECKED_CAST")
    private fun parseMatchRoom(doc: DocumentSnapshot): OnlineMatchRoom? {
        val data = doc.data ?: return null
        val matchMode = enumValues<MatchMode>().firstOrNull { it.name == data["matchMode"] as? String }
            ?: MatchMode.TWO_PLAYERS
        val gameLevel = enumValues<GameLevel>().firstOrNull { it.name == data["gameLevel"] as? String }
            ?: GameLevel.EASY
        val diceMode = enumValues<DiceMode>().firstOrNull { it.name == data["diceMode"] as? String }
            ?: DiceMode.COWRIE_SHELLS
        val status = enumValues<OnlineMatchStatus>().firstOrNull { it.name == data["status"] as? String }
            ?: OnlineMatchStatus.WAITING
        val currentTurn = enumValues<PlayerId>().firstOrNull { it.name == data["currentTurn"] as? String }
            ?: PlayerId.ONE
        val turnPhase = enumValues<TurnPhase>().firstOrNull { it.name == data["turnPhase"] as? String }
            ?: TurnPhase.ROLLING
        val activeTool = enumValues<ResolvedDiceTool>().firstOrNull { it.name == data["activeToolForTurn"] as? String }
            ?: ResolvedDiceTool.COWRIE_SHELLS
        val lastRollTool = enumValues<ResolvedDiceTool>().firstOrNull { it.name == data["lastRollTool"] as? String }
            ?: activeTool

        val memberUids = (data["memberUids"] as? List<*>)?.mapNotNull { it as? String } ?: emptyList()

        val seatUidsRaw = data["seatUids"] as? Map<*, *> ?: emptyMap<String, String>()
        val seatUids = seatUidsRaw.entries.mapNotNull { (k, v) ->
            val seat = enumValues<PlayerId>().firstOrNull { it.name == k as? String }
            val uid = v as? String
            if (seat != null && uid != null) seat to uid else null
        }.toMap()

        val seatNamesRaw = data["seatNames"] as? Map<*, *> ?: emptyMap<String, String>()
        val seatNames = seatNamesRaw.entries.mapNotNull { (k, v) ->
            val seat = enumValues<PlayerId>().firstOrNull { it.name == k as? String }
            val name = v as? String
            if (seat != null && name != null) seat to name else null
        }.toMap()

        val seatDiceRaw = data["seatDiceModes"] as? Map<*, *> ?: emptyMap<String, String>()
        val seatDiceModes = seatDiceRaw.entries.mapNotNull { (k, v) ->
            val seat = enumValues<PlayerId>().firstOrNull { it.name == k as? String }
            val mode = enumValues<DiceMode>().firstOrNull { it.name == v as? String }
            if (seat != null && mode != null) seat to mode else null
        }.toMap()

        val pendingScores = (data["pendingScores"] as? List<*>)?.mapNotNull { (it as? Number)?.toInt() } ?: emptyList()
        val lastRollFacesUp = (data["lastRollFacesUp"] as? List<*>)?.map { it as? Boolean ?: false }
            ?.takeIf { it.size == 4 || it.size == 8 } ?: listOf(true, false, true, false)

        val pieces = (data["pieces"] as? List<*>)?.mapNotNull { raw ->
            val m = raw as? Map<*, *> ?: return@mapNotNull null
            val id = m["id"] as? String ?: return@mapNotNull null
            val owner = enumValues<PlayerId>().firstOrNull { it.name == m["owner"] as? String } ?: return@mapNotNull null
            val type = enumValues<PieceType>().firstOrNull { it.name == m["type"] as? String } ?: PieceType.PAWN
            val label = m["label"] as? String ?: type.name
            val pathIndex = (m["pathIndex"] as? Number)?.toInt() ?: 0
            val needsReEntry = m["needsReEntry"] as? Boolean ?: false
            val isFinished = m["isFinished"] as? Boolean ?: false
            val juvvaGroupId = m["juvvaGroupId"] as? String
            val juvvaRank = enumValues<com.example.model.JuvvaRank>()
                .firstOrNull { it.name == m["juvvaRank"] as? String }
                ?: com.example.model.JuvvaRank.SINGLE
            GamePiece(
                id = id,
                owner = owner,
                type = type,
                label = label,
                pathIndex = pathIndex,
                needsReEntry = needsReEntry,
                isFinished = isFinished,
                juvvaGroupId = juvvaGroupId,
                juvvaRank = juvvaRank
            )
        } ?: emptyList()

        val startedSeats = (data["startedSeats"] as? List<*>)?.mapNotNull { raw ->
            enumValues<PlayerId>().firstOrNull { it.name == raw as? String }
        }?.toSet() ?: emptySet()

        val innerUnlockedSeats = (data["innerUnlockedSeats"] as? List<*>)?.mapNotNull { raw ->
            enumValues<PlayerId>().firstOrNull { it.name == raw as? String }
        }?.toSet() ?: emptySet()

        val statsRaw = data["statsMap"] as? Map<*, *> ?: emptyMap<String, Any>()
        val statsMap = statsRaw.entries.mapNotNull { (k, v) ->
            val seat = enumValues<PlayerId>().firstOrNull { it.name == k as? String } ?: return@mapNotNull null
            val m = v as? Map<*, *> ?: return@mapNotNull null
            seat to PlayerStats(
                playerId = seat,
                displayName = m["displayName"] as? String ?: seatNames[seat] ?: seat.defaultName,
                rosterSubtitle = seat.seatTitle,
                totalRolls = (m["totalRolls"] as? Number)?.toInt() ?: 0,
                totalStepsMoved = (m["totalStepsMoved"] as? Number)?.toInt() ?: 0,
                captures = (m["captures"] as? Number)?.toInt() ?: 0,
                specialRolls = (m["specialRolls"] as? Number)?.toInt() ?: 0,
                foursRolled = (m["foursRolled"] as? Number)?.toInt() ?: 0,
                eightsRolled = (m["eightsRolled"] as? Number)?.toInt() ?: 0
            )
        }.toMap()

        val history = (data["turnHistory"] as? List<*>)?.mapNotNull { raw ->
            val m = raw as? Map<*, *> ?: return@mapNotNull null
            val seat = enumValues<PlayerId>().firstOrNull { it.name == m["playerId"] as? String } ?: PlayerId.ONE
            val tool = enumValues<ResolvedDiceTool>().firstOrNull { it.name == m["tool"] as? String } ?: ResolvedDiceTool.COWRIE_SHELLS
            val score = (m["score"] as? Number)?.toInt() ?: 1
            val allSame = m["allSameSide"] as? Boolean ?: (score == 4 || score == 8)
            val facesBool = (m["facesUp"] as? List<*>)?.map { it as? Boolean ?: false } ?: listOf(true, false, true, false)
            val pieceLabel = (m["movedPieceLabel"] as? String)?.takeIf { it.isNotBlank() }
            val pieceType = enumValues<PieceType>().firstOrNull { it.name == m["movedPieceType"] as? String }
            TurnHistoryEntry(
                turnNumber = (m["turnNumber"] as? Number)?.toInt() ?: 1,
                playerId = seat,
                playerName = m["playerName"] as? String ?: seat.defaultName,
                roll = RollResult(
                    tool = tool,
                    faces = JiggyEngine.facesFromBoolList(tool, facesBool),
                    score = score,
                    allSameSide = allSame
                ),
                movedPieceLabel = pieceLabel,
                movedPieceType = pieceType,
                actionSummary = m["actionSummary"] as? String ?: "",
                capturedCount = (m["capturedCount"] as? Number)?.toInt() ?: 0,
                grantedBonusRoll = m["grantedBonusRoll"] as? Boolean ?: false,
                wasInvalidated = m["wasInvalidated"] as? Boolean ?: false
            )
        } ?: emptyList()

        val seatHeartbeatsRaw = data["seatHeartbeats"] as? Map<*, *> ?: emptyMap<String, Any>()
        val seatHeartbeats = seatHeartbeatsRaw.entries.mapNotNull { (k, v) ->
            val seat = enumValues<PlayerId>().firstOrNull { it.name == k as? String }
            val ts = (v as? Number)?.toLong()
            if (seat != null && ts != null) seat to ts else null
        }.toMap()

        val disconnectedRaw = data["disconnectedSeats"] as? Map<*, *> ?: emptyMap<String, Any>()
        val disconnectedSeats = disconnectedRaw.entries.mapNotNull { (k, v) ->
            val seat = enumValues<PlayerId>().firstOrNull { it.name == k as? String }
            val ts = (v as? Number)?.toLong()
            if (seat != null && ts != null) seat to ts else null
        }.toMap()

        val abandonedSeats = (data["abandonedSeats"] as? List<*>)?.mapNotNull { raw ->
            enumValues<PlayerId>().firstOrNull { it.name == raw as? String }
        }?.toSet() ?: emptySet()

        val botControlledRaw = data["botControlledSeats"] as? Map<*, *> ?: emptyMap<String, Any>()
        val botControlledSeats = botControlledRaw.entries.mapNotNull { (k, v) ->
            val seat = enumValues<PlayerId>().firstOrNull { it.name == k as? String }
            val controllerUid = v as? String
            if (seat != null && !controllerUid.isNullOrBlank()) seat to controllerUid else null
        }.toMap()

        return OnlineMatchRoom(
            id = doc.id,
            hostUid = data["hostUid"] as? String ?: "",
            inviteCode = data["inviteCode"] as? String ?: "",
            randomPublic = data["randomPublic"] as? Boolean ?: false,
            matchMode = matchMode,
            gameLevel = gameLevel,
            maxPlayers = (data["maxPlayers"] as? Number)?.toInt() ?: matchMode.playerCount,
            diceMode = diceMode,
            seatDiceModes = seatDiceModes,
            bonusTurnOnSpecial = data["bonusTurnOnSpecial"] as? Boolean ?: true,
            status = status,
            memberUids = memberUids,
            seatUids = seatUids,
            seatNames = seatNames,
            team1Name = data["team1Name"] as? String ?: "Team Surya",
            team2Name = data["team2Name"] as? String ?: "Team Chandra",
            currentTurn = currentTurn,
            turnPhase = turnPhase,
            turnCounter = (data["turnCounter"] as? Number)?.toInt() ?: 1,
            pendingScores = pendingScores,
            selectedScoreIndex = (data["selectedScoreIndex"] as? Number)?.toInt() ?: 0,
            pendingCaptureBonusRolls = (data["pendingCaptureBonusRolls"] as? Number)?.toInt() ?: 0,
            turnHadBonusTrigger = data["turnHadBonusTrigger"] as? Boolean ?: false,
            activeToolForTurn = activeTool,
            lastRollScore = (data["lastRollScore"] as? Number)?.toInt() ?: 0,
            lastRollTool = lastRollTool,
            lastRollFacesUp = lastRollFacesUp,
            pieces = pieces,
            startedSeats = startedSeats,
            innerUnlockedSeats = innerUnlockedSeats,
            statsByPlayer = statsMap,
            turnHistory = history,
            winnerId = data["winnerId"] as? String,
            winnerName = data["winnerName"] as? String,
            statusMessage = data["statusMessage"] as? String ?: "",
            highlightCaptureMessage = data["highlightCaptureMessage"] as? String,
            highlightInvalidTurnMessage = data["highlightInvalidTurnMessage"] as? String,
            seatHeartbeats = seatHeartbeats,
            disconnectedSeats = disconnectedSeats,
            abandonedSeats = abandonedSeats,
            botControlledSeats = botControlledSeats,
            createdAt = doc.getTimestamp("createdAt", DocumentSnapshot.ServerTimestampBehavior.ESTIMATE),
            updatedAt = doc.getTimestamp("updatedAt", DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
        )
    }

    // --- Push Notifications: Admin Announcements & FCM Device Tokens ---

    fun observeAnnouncements(limitCount: Long = 10): Flow<List<AppAnnouncement>> {
        return db.collection("announcements")
            .orderBy("createdAt", Query.Direction.DESCENDING)
            .limit(limitCount)
            .snapshots()
            .map { snapshot ->
                snapshot.documents.mapNotNull { doc ->
                    doc.toObject(AppAnnouncement::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                }
            }
            .catch { emit(emptyList()) }
    }

    suspend fun fetchAnnouncementsOnce(limitCount: Long = 10): List<AppAnnouncement> {
        return try {
            db.collection("announcements")
                .orderBy("createdAt", Query.Direction.DESCENDING)
                .limit(limitCount)
                .get()
                .await()
                .documents
                .mapNotNull { doc ->
                    doc.toObject(AppAnnouncement::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                }
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            emptyList()
        }
    }

    suspend fun saveFcmToken(deviceId: String, token: String): Result<Unit> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Not signed in"))
        val cleanToken = token.trim()
        if (cleanToken.length < 10) return Result.failure(IllegalArgumentException("Invalid FCM token"))
        val path = "users/$uid/devices/$deviceId"
        return try {
            db.collection("users")
                .document(uid)
                .collection("devices")
                .document(deviceId)
                .set(
                    mapOf(
                        "token" to cleanToken,
                        "platform" to "ANDROID",
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
                .await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    // --- Single Active Device Session & Cross-Platform Entitlement Mirror ---

    suspend fun getActiveSession(uid: String): Result<ActiveDeviceSession?> {
        if (uid.isBlank()) return Result.success(null)
        val path = "userSessions/$uid"
        return try {
            val snap = db.collection("userSessions").document(uid).get().await()
            val session = if (snap.exists()) {
                snap.toObject(ActiveDeviceSession::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
            } else null
            Result.success(session)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.GET, path)
            Result.failure(e)
        }
    }

    fun observeActiveSession(uid: String): Flow<ActiveDeviceSession?> {
        if (uid.isBlank()) return flowOf(null)
        return db.collection("userSessions").document(uid)
            .snapshots()
            .map { snap ->
                if (snap.exists()) {
                    snap.toObject(ActiveDeviceSession::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                } else null
            }
            .catch { /* keep quiet on transient offline errors or permission shutdown during sign-out */ }
    }

    suspend fun claimActiveSession(
        uid: String,
        sessionId: String,
        deviceName: String,
        platform: String = "ANDROID",
        premiumActive: Boolean? = null,
        premiumPlanId: String? = null
    ): Result<Unit> {
        if (uid.isBlank() || sessionId.length < 8) {
            return Result.failure(IllegalArgumentException("Invalid session parameters"))
        }
        val cleanDevice = deviceName.trim().ifEmpty { "Android Device" }.take(60)
        val cleanPlatform = platform.takeIf { it in setOf("ANDROID", "WEB", "WINDOWS") } ?: "ANDROID"
        val cleanPlan = premiumPlanId?.trim()?.takeIf { it.isNotEmpty() }?.take(64)
        val path = "userSessions/$uid"
        return try {
            val payload = mutableMapOf<String, Any>(
                "activeSessionId" to sessionId.take(64),
                "platform" to cleanPlatform,
                "deviceName" to cleanDevice,
                "updatedAt" to FieldValue.serverTimestamp()
            )
            if (premiumActive != null) {
                payload["premiumActive"] = premiumActive
            }
            if (cleanPlan != null) {
                payload["premiumPlanId"] = cleanPlan
            }
            db.collection("userSessions").document(uid).set(payload).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    suspend fun syncPremiumMirror(
        uid: String,
        sessionId: String,
        premiumActive: Boolean,
        premiumPlanId: String?
    ): Result<Unit> {
        if (uid.isBlank() || sessionId.length < 8) return Result.success(Unit)
        val cleanPlan = premiumPlanId?.trim()?.takeIf { it.isNotEmpty() }?.take(64)
        val path = "userSessions/$uid"
        return try {
            val docRef = db.collection("userSessions").document(uid)
            db.runTransaction { tx ->
                val snap = tx.get(docRef)
                if (!snap.exists()) return@runTransaction
                val remoteId = snap.getString("activeSessionId") ?: ""
                if (remoteId != sessionId) return@runTransaction
                val existingActive = snap.getBoolean("premiumActive")
                val existingPlan = snap.getString("premiumPlanId")
                if (existingActive == premiumActive && existingPlan == cleanPlan) {
                    return@runTransaction
                }
                val updates = mutableMapOf<String, Any>(
                    "premiumActive" to premiumActive,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                if (cleanPlan != null) {
                    updates["premiumPlanId"] = cleanPlan
                } else if (snap.contains("premiumPlanId")) {
                    updates["premiumPlanId"] = FieldValue.delete()
                }
                tx.update(docRef, updates)
            }.await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun clearActiveSessionIfMatches(uid: String, sessionId: String): Result<Unit> {
        if (uid.isBlank() || sessionId.isBlank()) return Result.success(Unit)
        val path = "userSessions/$uid"
        return try {
            val docRef = db.collection("userSessions").document(uid)
            db.runTransaction { tx ->
                val snap = tx.get(docRef)
                if (snap.exists() && snap.getString("activeSessionId") == sessionId) {
                    tx.delete(docRef)
                }
            }.await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    private fun isAstaChammaRoom(room: OnlineMatchRoom): Boolean {
        return room.pieces.size >= 8 && room.pieces.none { it.type == PieceType.KING }
    }
}
