import {
  addDoc,
  collection,
  doc,
  getDoc,
  getDocs,
  limit,
  onSnapshot,
  orderBy,
  query,
  serverTimestamp,
  setDoc,
  updateDoc,
  where,
  type Unsubscribe
} from 'firebase/firestore';
import { db } from './firebase';
import {
  activePlayersFor,
  createInitialPieces,
  type DiceMode,
  type GameLevel,
  type JuvvaRank,
  type MatchMode,
  type Piece,
  type PlayerId,
  type ResolvedDiceTool
} from './game/hardEngine';

export interface OnlineProfile {
  userId: string;
  displayName: string;
  onlineStatus: 'ONLINE' | 'IN_GAME' | 'OFFLINE';
  gamesPlayed?: number;
  gamesWon?: number;
  totalCaptures?: number;
  publicLeaderboard?: boolean;
}

export interface OnlineMatchDoc {
  id: string;
  hostUid: string;
  inviteCode: string;
  randomPublic: boolean;
  matchMode: MatchMode;
  gameLevel: GameLevel;
  maxPlayers: number;
  diceMode: DiceMode;
  bonusTurnOnSpecial: boolean;
  status: 'WAITING' | 'ACTIVE' | 'FINISHED';
  memberUids: string[];
  seatUids: Record<string, string>;
  seatNames: Record<string, string>;
  currentTurn: PlayerId;
  turnPhase: 'ROLLING' | 'MOVING';
  turnCounter: number;
  pendingScores: number[];
  selectedScoreIndex: number;
  pendingCaptureBonusRolls: number;
  turnHadBonusTrigger: boolean;
  activeToolForTurn: ResolvedDiceTool;
  lastRollScore: number;
  lastRollTool: ResolvedDiceTool;
  lastRollFacesUp: boolean[];
  pieces: Array<{
    id: string;
    owner: string;
    type: string;
    pathIndex: number;
    row?: number;
    col?: number;
    juvvaGroupId?: string;
    juvvaRank?: string;
  }>;
  startedSeats: string[];
  innerUnlockedSeats: string[];
  statusMessage: string;
  winnerId?: string;
  winnerName?: string;
}

export interface FriendDoc {
  friendUid: string;
  displayName: string;
}

export interface AnnouncementDoc {
  id: string;
  title: string;
  body: string;
  category?: string;
}

function generateInviteCode(): string {
  const chars = 'ABCDEFGHJKLMNPQRSTUVWXYZ23456789';
  let out = '';
  for (let i = 0; i < 6; i++) {
    out += chars[Math.floor(Math.random() * chars.length)];
  }
  return out;
}

export function serializePieces(pieces: Piece[]) {
  return pieces.map((p) => ({
    id: p.id,
    owner: p.owner,
    type: 'PAWN',
    pathIndex: p.pathIndex,
    ...(p.juvvaGroupId ? { juvvaGroupId: p.juvvaGroupId } : {}),
    juvvaRank: p.juvvaRank
  }));
}

export function deserializePieces(raw: OnlineMatchDoc['pieces']): Piece[] {
  return (raw || []).map((p) => ({
    id: p.id,
    owner: (['ONE', 'TWO', 'THREE', 'FOUR'].includes(p.owner) ? p.owner : 'ONE') as PlayerId,
    pathIndex: Number(p.pathIndex) || 0,
    juvvaRank: (['BIG', 'SMALL', 'NONE'].includes(p.juvvaRank || '') ? p.juvvaRank : 'NONE') as JuvvaRank,
    juvvaGroupId: p.juvvaGroupId || null
  }));
}

export async function ensurePlayerProfile(uid: string, displayName: string): Promise<void> {
  if (!db || !uid) return;
  const cleanName = displayName.trim().slice(0, 30) || 'Asta Chamma Player';
  const ref = doc(db, 'playerProfiles', uid);
  const snap = await getDoc(ref);
  if (!snap.exists()) {
    await setDoc(ref, {
      userId: uid,
      displayName: cleanName,
      onlineStatus: 'ONLINE',
      hasConfirmedName: true,
      publicLeaderboard: true,
      gamesPlayed: 0,
      gamesWon: 0,
      totalFours: 0,
      totalEights: 0,
      totalCaptures: 0,
      createdAt: serverTimestamp(),
      updatedAt: serverTimestamp(),
      lastSeenAt: serverTimestamp()
    });
  } else {
    await updateDoc(ref, {
      displayName: cleanName,
      onlineStatus: 'ONLINE',
      updatedAt: serverTimestamp(),
      lastSeenAt: serverTimestamp()
    });
  }
}

export async function updateOnlinePresence(
  uid: string,
  onlineStatus: 'ONLINE' | 'IN_GAME' | 'OFFLINE'
): Promise<void> {
  if (!db || !uid) return;
  try {
    await updateDoc(doc(db, 'playerProfiles', uid), {
      onlineStatus,
      updatedAt: serverTimestamp(),
      lastSeenAt: serverTimestamp()
    });
  } catch {
    // Non-fatal
  }
}

export function observeLeaderboard(cb: (rows: OnlineProfile[]) => void): Unsubscribe {
  if (!db) return () => {};
  const q = query(
    collection(db, 'playerProfiles'),
    where('publicLeaderboard', '==', true),
    limit(25)
  );
  return onSnapshot(
    q,
    (snap) => {
      const list = snap.docs
        .map((d) => d.data() as OnlineProfile)
        .sort((a, b) => (b.gamesWon || 0) - (a.gamesWon || 0));
      cb(list);
    },
    () => cb([])
  );
}

export function observeFriends(uid: string, cb: (rows: FriendDoc[]) => void): Unsubscribe {
  if (!db || !uid) return () => {};
  return onSnapshot(
    collection(db, 'users', uid, 'friends'),
    (snap) => {
      cb(snap.docs.map((d) => d.data() as FriendDoc));
    },
    () => cb([])
  );
}

export function observeAnnouncements(cb: (rows: AnnouncementDoc[]) => void): Unsubscribe {
  if (!db) return () => {};
  const q = query(collection(db, 'announcements'), orderBy('createdAt', 'desc'), limit(10));
  return onSnapshot(
    q,
    (snap) => {
      cb(
        snap.docs.map((d) => ({
          id: d.id,
          ...(d.data() as Omit<AnnouncementDoc, 'id'>)
        }))
      );
    },
    () => cb([])
  );
}

export function observeOpenAndMyMatches(
  uid: string,
  cb: (rooms: OnlineMatchDoc[]) => void
): Unsubscribe {
  if (!db || !uid) return () => {};
  const q = query(
    collection(db, 'matches'),
    where('status', 'in', ['WAITING', 'ACTIVE']),
    limit(30)
  );
  return onSnapshot(
    q,
    (snap) => {
      const rooms = snap.docs
        .map((d) => ({ id: d.id, ...(d.data() as Omit<OnlineMatchDoc, 'id'>) }))
        .filter((r) => r.status === 'WAITING' || r.memberUids?.includes(uid));
      cb(rooms);
    },
    () => cb([])
  );
}

export function observeMatch(
  matchId: string,
  cb: (room: OnlineMatchDoc | null) => void
): Unsubscribe {
  if (!db || !matchId) return () => {};
  return onSnapshot(
    doc(db, 'matches', matchId),
    (snap) => {
      cb(snap.exists() ? ({ id: snap.id, ...(snap.data() as Omit<OnlineMatchDoc, 'id'>) }) : null);
    },
    () => cb(null)
  );
}

export async function createOnlineRoom(params: {
  uid: string;
  displayName: string;
  matchMode: MatchMode;
  gameLevel: GameLevel;
  diceMode: DiceMode;
  bonusTurnOnSpecial: boolean;
  randomPublic: boolean;
}): Promise<OnlineMatchDoc> {
  if (!db) throw new Error('Firebase is not connected.');
  const maxPlayers = params.matchMode === 'TWO_PLAYERS' ? 2 : params.matchMode === 'THREE_PLAYERS' ? 3 : 4;
  const inviteCode = generateInviteCode();
  const pieces = createInitialPieces(params.matchMode, params.gameLevel);
  const diceCount = params.gameLevel === 'HARD' ? 8 : 4;
  const matchRef = doc(collection(db, 'matches'));
  const payload = {
    hostUid: params.uid,
    inviteCode,
    randomPublic: params.randomPublic,
    matchMode: params.matchMode,
    gameLevel: params.gameLevel,
    maxPlayers,
    diceMode: params.diceMode,
    bonusTurnOnSpecial: params.bonusTurnOnSpecial,
    status: 'WAITING',
    memberUids: [params.uid],
    seatUids: { ONE: params.uid },
    seatNames: { ONE: params.displayName.slice(0, 30) || 'Host' },
    team1Name: 'Team Surya',
    team2Name: 'Team Chandra',
    currentTurn: 'ONE',
    turnPhase: 'ROLLING',
    turnCounter: 1,
    pendingScores: [],
    selectedScoreIndex: 0,
    pendingCaptureBonusRolls: 0,
    turnHadBonusTrigger: false,
    activeToolForTurn: params.diceMode === 'TAMARIND_SEEDS' ? 'TAMARIND_SEEDS' : 'COWRIE_SHELLS',
    lastRollScore: 0,
    lastRollTool: params.diceMode === 'TAMARIND_SEEDS' ? 'TAMARIND_SEEDS' : 'COWRIE_SHELLS',
    lastRollFacesUp: Array.from({ length: diceCount }, (_, i) => i % 2 === 0),
    pieces: serializePieces(pieces),
    startedSeats: [],
    innerUnlockedSeats: [],
    statsMap: {},
    turnHistory: [],
    statusMessage: `Waiting for players — Share code ${inviteCode}`,
    createdAt: serverTimestamp(),
    updatedAt: serverTimestamp()
  };
  await setDoc(matchRef, payload);
  return { id: matchRef.id, ...(payload as unknown as Omit<OnlineMatchDoc, 'id'>) };
}

export async function joinRoomByCode(
  uid: string,
  displayName: string,
  code: string
): Promise<string> {
  if (!db) throw new Error('Firebase is not connected.');
  const cleanCode = code.trim().toUpperCase();
  const q = query(collection(db, 'matches'), where('inviteCode', '==', cleanCode), limit(1));
  const snap = await getDocs(q);
  if (snap.empty) throw new Error(`No open room found for code ${cleanCode}.`);
  const roomDoc = snap.docs[0];
  await joinRoomById(uid, displayName, roomDoc.id);
  return roomDoc.id;
}

export async function joinRoomById(
  uid: string,
  displayName: string,
  matchId: string
): Promise<void> {
  if (!db) throw new Error('Firebase is not connected.');
  const ref = doc(db, 'matches', matchId);
  const snap = await getDoc(ref);
  if (!snap.exists()) throw new Error('Match room not found.');
  const data = snap.data() as Omit<OnlineMatchDoc, 'id'>;
  if (data.memberUids.includes(uid)) return;
  if (data.status !== 'WAITING') throw new Error('This room has already started.');
  const seats = activePlayersFor(data.matchMode);
  const openSeat = seats.find((s) => !data.seatUids?.[s]);
  if (!openSeat) throw new Error('This room is already full.');
  const nextMembers = [...data.memberUids, uid];
  const nextSeatUids = { ...data.seatUids, [openSeat]: uid };
  const nextSeatNames = { ...data.seatNames, [openSeat]: displayName.slice(0, 30) || openSeat };
  const startNow = nextMembers.length >= data.maxPlayers;
  await updateDoc(ref, {
    memberUids: nextMembers,
    seatUids: nextSeatUids,
    seatNames: nextSeatNames,
    status: startNow ? 'ACTIVE' : 'WAITING',
    statusMessage: startNow ? `Match started! ${nextSeatNames.ONE}'s turn.` : `${displayName} joined!`,
    updatedAt: serverTimestamp()
  });
}

export async function pushOnlineMoveState(
  matchId: string,
  updates: Partial<OnlineMatchDoc>
): Promise<void> {
  if (!db || !matchId) return;
  await updateDoc(doc(db, 'matches', matchId), {
    ...updates,
    updatedAt: serverTimestamp()
  });
}

export async function sendReaction(
  matchId: string,
  senderUid: string,
  senderSeat: PlayerId,
  senderName: string,
  emoji: string
): Promise<void> {
  if (!db || !matchId) return;
  await addDoc(collection(db, 'matches', matchId, 'reactions'), {
    senderUid,
    senderSeat,
    senderName: senderName.slice(0, 30),
    emoji: emoji.slice(0, 16),
    createdAt: serverTimestamp()
  });
}
