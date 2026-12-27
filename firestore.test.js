const {
  initializeTestEnvironment,
  assertFails,
  assertSucceeds,
} = require("@firebase/rules-unit-testing");
const { test, before, after, beforeEach } = require("node:test");
const fs = require("node:fs");

let testEnv;
const PROJECT_ID = process.env.GCP_PROJECT || "demo-no-project";
const ALICE_UID = "alice_123";
const BOB_UID = "bob_456";
const CHARLIE_UID = "charlie_789";

const [emulatorHost, emulatorPortStr] = (process.env.FIRESTORE_EMULATOR_HOST || "127.0.0.1:8085").split(":");
const emulatorPort = parseInt(emulatorPortStr, 10);

function validPieceMap(id, owner, idx = 1) {
  return {
    id,
    owner,
    type: "PAWN",
    label: `Pawn ${idx}`,
    pathIndex: 0,
    needsReEntry: false,
    isFinished: false,
  };
}

function validMatchCreatePayload(hostUid, created) {
  return {
    hostUid,
    inviteCode: "ASTA99",
    randomPublic: true,
    matchMode: "TWO_PLAYERS",
    maxPlayers: 2,
    diceMode: "COWRIE_SHELLS",
    seatDiceModes: { ONE: "COWRIE_SHELLS", TWO: "TAMARIND_SEEDS" },
    bonusTurnOnSpecial: true,
    status: "WAITING",
    memberUids: [hostUid],
    seatUids: { ONE: hostUid },
    seatNames: { ONE: "Alice" },
    team1Name: "Team Surya",
    team2Name: "Team Chandra",
    currentTurn: "ONE",
    turnPhase: "ROLLING",
    turnCounter: 1,
    pendingScores: [],
    selectedScoreIndex: 0,
    pendingCaptureBonusRolls: 0,
    turnHadBonusTrigger: false,
    activeToolForTurn: "COWRIE_SHELLS",
    lastRollScore: 0,
    lastRollTool: "COWRIE_SHELLS",
    lastRollFacesUp: [true, false, true, false],
    pieces: [
      validPieceMap("p1_pawn_1", "ONE", 1),
      validPieceMap("p1_pawn_2", "ONE", 2),
      validPieceMap("p1_pawn_3", "ONE", 3),
      validPieceMap("p1_pawn_4", "ONE", 4),
      validPieceMap("p2_pawn_1", "TWO", 1),
      validPieceMap("p2_pawn_2", "TWO", 2),
      validPieceMap("p2_pawn_3", "TWO", 3),
      validPieceMap("p2_pawn_4", "TWO", 4),
    ],
    startedSeats: [],
    statsMap: {
      ONE: { displayName: "Alice", totalRolls: 0, totalStepsMoved: 0, captures: 0, specialRolls: 0, foursRolled: 0, eightsRolled: 0 },
    },
    turnHistory: [],
    statusMessage: "Waiting for opponent to join...",
    createdAt: created,
    updatedAt: created,
  };
}

before(async () => {
  const rules = fs.readFileSync("./firestore.rules", "utf8");
  testEnv = await initializeTestEnvironment({
    projectId: PROJECT_ID,
    firestore: {
      rules,
      host: emulatorHost,
      port: emulatorPort,
    },
  });
});

after(async () => {
  if (testEnv) {
    await testEnv.cleanup();
  }
});

beforeEach(async () => {
  if (testEnv) {
    await testEnv.clearFirestore();
  }
});

test("Unauthenticated requests are denied across all collections", async () => {
  const unauthDb = testEnv.unauthenticatedContext().firestore();
  const now = new Date(Date.now() - 2000);

  await assertFails(unauthDb.collection("playerProfiles").doc(ALICE_UID).get());
  await assertFails(unauthDb.collection("playerProfiles").where("publicLeaderboard", "==", true).get());
  await assertFails(unauthDb.collection("matches").where("status", "==", "WAITING").get());
  await assertFails(unauthDb.collection("users").doc(ALICE_UID).collection("friends").get());
  await assertFails(unauthDb.collection("friendInvites").where("recipientUid", "==", ALICE_UID).get());
  await assertFails(unauthDb.collection("friendRequests").where("recipientUid", "==", ALICE_UID).get());
  await assertFails(
    unauthDb.collection("playerProfiles").doc(ALICE_UID).set({
      userId: ALICE_UID,
      displayName: "Anon",
      onlineStatus: "ONLINE",
      createdAt: now,
      updatedAt: now,
      lastSeenAt: now,
    })
  );
});

test("PlayerProfile: owner create/update/stats & publicLeaderboard list query succeed; unfiltered list, cross-user write, & ghost fields fail", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const created = new Date(Date.now() - 5000);

  await assertSucceeds(
    aliceDb.collection("playerProfiles").doc(ALICE_UID).set({
      userId: ALICE_UID,
      displayName: "Alice",
      onlineStatus: "ONLINE",
      hasConfirmedName: true,
      publicLeaderboard: true,
      gamesPlayed: 5,
      gamesWon: 3,
      totalFours: 12,
      totalEights: 4,
      totalCaptures: 9,
      dayKey: "2026-12-11",
      dayWins: 2,
      weekKey: "2026-W50",
      weekWins: 3,
      monthKey: "2026-12",
      monthWins: 3,
      yearKey: "2026",
      yearWins: 3,
      createdAt: created,
      updatedAt: created,
      lastSeenAt: created,
    })
  );

  // Friend Bob can get Alice's public profile & query ranked leaderboard
  await assertSucceeds(bobDb.collection("playerProfiles").doc(ALICE_UID).get());
  await assertSucceeds(bobDb.collection("playerProfiles").where("publicLeaderboard", "==", true).get());

  // Unfiltered playerProfiles list still fails
  await assertFails(bobDb.collection("playerProfiles").get());

  // Bob cannot overwrite Alice's profile or stats
  await assertFails(
    bobDb.collection("playerProfiles").doc(ALICE_UID).update({
      gamesWon: 99,
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Ghost field & negative stat rejected
  await assertFails(
    aliceDb.collection("playerProfiles").doc(ALICE_UID).update({
      isAdmin: true,
      updatedAt: new Date(Date.now() - 1000),
    })
  );
  await assertFails(
    aliceDb.collection("playerProfiles").doc(ALICE_UID).update({
      gamesWon: -1,
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Valid stats & presence update succeeds
  await assertSucceeds(
    aliceDb.collection("playerProfiles").doc(ALICE_UID).update({
      onlineStatus: "IN_GAME",
      currentMatchId: "match_1",
      gamesPlayed: 6,
      gamesWon: 4,
      dayWins: 3,
      lastSeenAt: new Date(Date.now() - 1000),
      updatedAt: new Date(Date.now() - 1000),
    })
  );
});

test("FriendRequests: allowed ONLY during ACTIVE online matches between members, with accept/expire & terminal lock", async () => {
  const created = new Date(Date.now() - 10000);
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const charlieDb = testEnv.authenticatedContext(CHARLIE_UID).firestore();

  const waitingMatch = validMatchCreatePayload(ALICE_UID, created);
  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    await ctx.firestore().collection("matches").doc("match_wait").set(waitingMatch);
    await ctx.firestore().collection("matches").doc("match_live").set({
      ...waitingMatch,
      status: "ACTIVE",
      memberUids: [ALICE_UID, BOB_UID],
      seatUids: { ONE: ALICE_UID, TWO: BOB_UID },
      seatNames: { ONE: "Alice", TWO: "Bob" },
    });
  });

  // Cannot send friend request during WAITING match
  await assertFails(
    aliceDb.collection("friendRequests").doc("fr_wait").set({
      senderUid: ALICE_UID,
      senderName: "Alice",
      recipientUid: BOB_UID,
      recipientName: "Bob",
      matchId: "match_wait",
      status: "PENDING",
      createdAt: created,
      updatedAt: created,
    })
  );

  // Non-member Charlie cannot send friend request for match_live
  await assertFails(
    charlieDb.collection("friendRequests").doc("fr_charlie").set({
      senderUid: CHARLIE_UID,
      senderName: "Charlie",
      recipientUid: BOB_UID,
      recipientName: "Bob",
      matchId: "match_live",
      status: "PENDING",
      createdAt: created,
      updatedAt: created,
    })
  );

  // Active match member Alice sends friend request to Bob -> succeeds
  await assertSucceeds(
    aliceDb.collection("friendRequests").doc("fr_1").set({
      senderUid: ALICE_UID,
      senderName: "Alice",
      recipientUid: BOB_UID,
      recipientName: "Bob",
      matchId: "match_live",
      status: "PENDING",
      createdAt: created,
      updatedAt: created,
    })
  );

  // Aligned recipient/sender list queries succeed; third party blocked
  await assertSucceeds(
    bobDb.collection("friendRequests").where("recipientUid", "==", BOB_UID).where("status", "==", "PENDING").get()
  );
  await assertSucceeds(
    aliceDb.collection("friendRequests").where("senderUid", "==", ALICE_UID).get()
  );
  await assertFails(charlieDb.collection("friendRequests").doc("fr_1").get());
  await assertFails(bobDb.collection("friendRequests").get());

  // Bob accepts -> succeeds; subsequent mutation rejected (terminal lock)
  await assertSucceeds(
    bobDb.collection("friendRequests").doc("fr_1").update({
      status: "ACCEPTED",
      updatedAt: new Date(Date.now() - 500),
    })
  );
  await assertFails(
    bobDb.collection("friendRequests").doc("fr_1").update({
      status: "DECLINED",
      updatedAt: new Date(Date.now() - 100),
    })
  );
});

test("Friends subcollection: requires existing target profile and enforces strict owner isolation", async () => {
  const created = new Date(Date.now() - 10000);
  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    await ctx.firestore().collection("playerProfiles").doc(BOB_UID).set({
      userId: BOB_UID,
      displayName: "Bob",
      onlineStatus: "ONLINE",
      createdAt: created,
      updatedAt: created,
      lastSeenAt: created,
    });
  });

  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();

  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).collection("friends").doc("ghost_uid").set({
      friendUid: "ghost_uid",
      displayName: "Ghost",
      createdAt: created,
      updatedAt: created,
    })
  );

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("friends").doc(BOB_UID).set({
      friendUid: BOB_UID,
      displayName: "Bob",
      addedFromMatchId: "match_1",
      createdAt: created,
      updatedAt: created,
    })
  );

  await assertSucceeds(aliceDb.collection("users").doc(ALICE_UID).collection("friends").get());
  await assertFails(bobDb.collection("users").doc(ALICE_UID).collection("friends").get());
  await assertFails(bobDb.collection("users").doc(ALICE_UID).collection("friends").doc(BOB_UID).delete());
});

test("Matches: create with seatDiceModes, guest join, per-seat tool update, non-member block, & terminal lock", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const charlieDb = testEnv.authenticatedContext(CHARLIE_UID).firestore();
  const created = new Date(Date.now() - 10000);

  await assertSucceeds(
    aliceDb.collection("matches").doc("match_1").set(validMatchCreatePayload(ALICE_UID, created))
  );

  await assertSucceeds(
    bobDb.collection("matches").where("status", "==", "WAITING").where("randomPublic", "==", true).get()
  );
  await assertSucceeds(
    bobDb.collection("matches").where("status", "==", "WAITING").where("inviteCode", "==", "ASTA99").get()
  );
  await assertFails(bobDb.collection("matches").get());

  // Bob joins match_1 with his own seatDiceModes entry -> ACTIVE
  await assertSucceeds(
    bobDb.collection("matches").doc("match_1").update({
      memberUids: [ALICE_UID, BOB_UID],
      seatUids: { ONE: ALICE_UID, TWO: BOB_UID },
      seatNames: { ONE: "Alice", TWO: "Bob" },
      seatDiceModes: { ONE: "COWRIE_SHELLS", TWO: "TAMARIND_SEEDS" },
      status: "ACTIVE",
      statusMessage: "Alice's turn — Roll cowrie shells!",
      updatedAt: new Date(Date.now() - 2000),
    })
  );

  // Member Bob updates his own seat dice mode independently
  await assertSucceeds(
    bobDb.collection("matches").doc("match_1").update({
      seatDiceModes: { ONE: "COWRIE_SHELLS", TWO: "COWRIE_SHELLS" },
      updatedAt: new Date(Date.now() - 1500),
    })
  );

  // Non-member Charlie blocked
  await assertFails(charlieDb.collection("matches").doc("match_1").get());
  await assertFails(
    charlieDb.collection("matches").doc("match_1").update({
      turnCounter: 2,
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Finish -> Terminal lock
  await assertSucceeds(
    aliceDb.collection("matches").doc("match_1").update({
      status: "FINISHED",
      winnerId: "ONE",
      winnerName: "Alice",
      statusMessage: "Alice wins Asta Chamma!",
      updatedAt: new Date(Date.now() - 500),
    })
  );
  await assertFails(
    bobDb.collection("matches").doc("match_1").update({
      winnerId: "TWO",
      winnerName: "Bob",
      updatedAt: new Date(Date.now() - 100),
    })
  );
});

test("FriendInvites: replay invite supports sourceMatchId, EXPIRED timeout status, & sender query", async () => {
  const created = new Date(Date.now() - 10000);
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const charlieDb = testEnv.authenticatedContext(CHARLIE_UID).firestore();

  await assertSucceeds(
    aliceDb.collection("matches").doc("match_replay").set(validMatchCreatePayload(ALICE_UID, created))
  );

  await assertSucceeds(
    aliceDb.collection("friendInvites").doc("inv_1").set({
      senderUid: ALICE_UID,
      senderName: "Alice",
      recipientUid: BOB_UID,
      matchId: "match_replay",
      inviteCode: "ASTA99",
      matchMode: "TWO_PLAYERS",
      sourceMatchId: "prev_match_1",
      status: "PENDING",
      createdAt: created,
      updatedAt: created,
    })
  );

  await assertSucceeds(
    bobDb.collection("friendInvites").where("recipientUid", "==", BOB_UID).where("status", "==", "PENDING").get()
  );
  await assertSucceeds(
    aliceDb.collection("friendInvites").where("senderUid", "==", ALICE_UID).get()
  );
  await assertFails(charlieDb.collection("friendInvites").doc("inv_1").get());

  // Timeout deemed rejection -> EXPIRED
  await assertSucceeds(
    bobDb.collection("friendInvites").doc("inv_1").update({
      status: "EXPIRED",
      updatedAt: new Date(Date.now() - 500),
    })
  );
});

test("Match reactions, voiceStates, and voicePackets enforce match membership and field bounds", async () => {
  const created = new Date(Date.now() - 10000);
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const charlieDb = testEnv.authenticatedContext(CHARLIE_UID).firestore();

  const matchPayload = validMatchCreatePayload(ALICE_UID, created);
  matchPayload.memberUids = [ALICE_UID, BOB_UID];
  matchPayload.seatUids = { ONE: ALICE_UID, TWO: BOB_UID };
  matchPayload.seatNames = { ONE: "Alice", TWO: "Bob" };
  matchPayload.status = "ACTIVE";

  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    await ctx.firestore().collection("matches").doc("match_voice").set(matchPayload);
  });

  await assertSucceeds(
    aliceDb.collection("matches").doc("match_voice").collection("reactions").doc("r1").set({
      senderUid: ALICE_UID,
      senderSeat: "ONE",
      senderName: "Alice",
      emoji: "🎉",
      createdAt: new Date(Date.now() - 1000),
    })
  );
  await assertSucceeds(bobDb.collection("matches").doc("match_voice").collection("reactions").get());
  await assertFails(charlieDb.collection("matches").doc("match_voice").collection("reactions").get());

  await assertSucceeds(
    bobDb.collection("matches").doc("match_voice").collection("voiceStates").doc(BOB_UID).set({
      userId: BOB_UID,
      seatId: "TWO",
      displayName: "Bob",
      isMicMuted: false,
      isSpeakerMuted: false,
      isSpeaking: true,
      updatedAt: new Date(Date.now() - 1000),
    })
  );
  await assertFails(
    bobDb.collection("matches").doc("match_voice").collection("voiceStates").doc(ALICE_UID).set({
      userId: ALICE_UID,
      seatId: "ONE",
      displayName: "Alice",
      isMicMuted: false,
      isSpeakerMuted: false,
      isSpeaking: true,
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  await assertSucceeds(
    aliceDb.collection("matches").doc("match_voice").collection("voicePackets").doc("p1").set({
      senderUid: ALICE_UID,
      senderSeat: "ONE",
      seq: 1,
      audioB64: "AAAA////",
      sampleRate: 8000,
      createdAt: new Date(Date.now() - 500),
    })
  );
  await assertFails(charlieDb.collection("matches").doc("match_voice").collection("voicePackets").get());
});

test("Medium Level matches: gameLevel creation, immutability, innerUnlockedSeats update, and DRAW finish", async () => {
  const created = new Date(Date.now() - 10000);
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();

  const mediumPayload = {
    ...validMatchCreatePayload(ALICE_UID, created),
    gameLevel: "MEDIUM",
    innerUnlockedSeats: [],
    pieces: validMatchCreatePayload(ALICE_UID, created).pieces.map((p) => ({
      ...p,
      pathIndex: -1,
      needsReEntry: false,
    })),
  };

  await assertSucceeds(
    aliceDb.collection("matches").doc("match_medium").set(mediumPayload)
  );

  // Invalid gameLevel rejected
  await assertFails(
    aliceDb.collection("matches").doc("match_bad_level").set({
      ...mediumPayload,
      gameLevel: "IMPOSSIBLE",
    })
  );

  // Bob joins -> ACTIVE
  await assertSucceeds(
    bobDb.collection("matches").doc("match_medium").update({
      memberUids: [ALICE_UID, BOB_UID],
      seatUids: { ONE: ALICE_UID, TWO: BOB_UID },
      seatNames: { ONE: "Alice", TWO: "Bob" },
      status: "ACTIVE",
      updatedAt: new Date(Date.now() - 3000),
    })
  );

  // Mutating gameLevel after creation is forbidden
  await assertFails(
    aliceDb.collection("matches").doc("match_medium").update({
      gameLevel: "EASY",
      updatedAt: new Date(Date.now() - 2000),
    })
  );

  // Updating innerUnlockedSeats on capture succeeds
  await assertSucceeds(
    aliceDb.collection("matches").doc("match_medium").update({
      innerUnlockedSeats: ["ONE"],
      updatedAt: new Date(Date.now() - 1500),
    })
  );

  // Concluding as DRAW succeeds and locks the match
  await assertSucceeds(
    aliceDb.collection("matches").doc("match_medium").update({
      status: "FINISHED",
      winnerId: "DRAW",
      winnerName: "Match Drawn",
      statusMessage: "Match Drawn — All pawns waiting at inner gate with zero captures.",
      updatedAt: new Date(Date.now() - 500),
    })
  );
});

test("Online mid-game disconnect grace period, abandonedSeats, and 2x2 Fair Bot takeover rules", async () => {
  const created = new Date(Date.now() - 15000);
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const charlieDb = testEnv.authenticatedContext(CHARLIE_UID).firestore();

  const teamPayload = {
    ...validMatchCreatePayload(ALICE_UID, created),
    matchMode: "TWO_TEAMS",
    maxPlayers: 4,
    status: "ACTIVE",
    memberUids: [ALICE_UID, BOB_UID, "p3_uid", "p4_uid"],
    seatUids: { ONE: ALICE_UID, TWO: BOB_UID, THREE: "p3_uid", FOUR: "p4_uid" },
    seatNames: { ONE: "Alice", TWO: "Bob", THREE: "Ravi", FOUR: "Priya" },
    seatHeartbeats: { ONE: Date.now() - 2000, TWO: Date.now() - 2000, THREE: Date.now() - 2000, FOUR: Date.now() - 2000 },
    disconnectedSeats: {},
    abandonedSeats: [],
    botControlledSeats: {},
  };

  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    await ctx.firestore().collection("matches").doc("match_2v2").set(teamPayload);
  });

  // Member Alice records heartbeat & marks teammate seat THREE disconnected
  await assertSucceeds(
    aliceDb.collection("matches").doc("match_2v2").update({
      seatHeartbeats: { ONE: Date.now(), TWO: Date.now() - 2000, THREE: Date.now() - 30000, FOUR: Date.now() - 2000 },
      disconnectedSeats: { THREE: Date.now() - 1000 },
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // After 60s timeout, teammate Alice accepts Fair Bot control for seat THREE
  await assertSucceeds(
    aliceDb.collection("matches").doc("match_2v2").update({
      disconnectedSeats: {},
      botControlledSeats: { THREE: ALICE_UID },
      seatNames: { ONE: "Alice", TWO: "Bob", THREE: "Ravi (Bot)", FOUR: "Priya" },
      statusMessage: "Fair Bot took over for Ravi!",
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Member Bob marks an abandoned seat in non-bot drop
  await assertSucceeds(
    bobDb.collection("matches").doc("match_2v2").update({
      abandonedSeats: ["FOUR"],
      updatedAt: new Date(Date.now() - 300),
    })
  );

  // Non-member Charlie cannot mutate disconnect/bot maps
  await assertFails(
    charlieDb.collection("matches").doc("match_2v2").update({
      disconnectedSeats: { ONE: Date.now() },
      updatedAt: new Date(Date.now() - 100),
    })
  );

  // Invalid type for abandonedSeats (must be list, not string) is rejected
  await assertFails(
    aliceDb.collection("matches").doc("match_2v2").update({
      abandonedSeats: "FOUR",
      updatedAt: new Date(Date.now() - 100),
    })
  );
});


