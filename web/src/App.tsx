import React, { useCallback, useEffect, useMemo, useRef, useState } from 'react';
import {
  onAuthStateChanged,
  signInWithPopup,
  signOut,
  type User
} from 'firebase/auth';
import {
  auth,
  detectClientPlatform,
  googleProvider,
  isFirebaseConfigured,
  tryLoadRuntimeFirebaseConfig
} from './firebase';
import {
  claimActiveSession,
  clearActiveSessionIfMatches,
  formatPlatformLabel,
  getActiveSession,
  getOrCreateDeviceSessionId,
  observeActiveSession
} from './sessionManager';
import {
  activePlayersFor,
  applyMove,
  chooseBotMove,
  COIN_GLYPHS,
  computeLegalMoves,
  coordKey,
  createInitialPieces,
  goalIndexFor,
  gridSizeFor,
  isBonusScore,
  isNewYearLaunchPromoActive,
  juvvaPointFor,
  nextPlayer,
  pathFor,
  pawnsPerPlayerFor,
  PLAYER_COLORS,
  PLAYER_DEFAULT_NAMES,
  rollDice,
  safeKeysFor,
  type CoinStyle,
  type DiceMode,
  type GameLevel,
  type HardBoardFinish,
  type LegalMove,
  type MatchMode,
  type Piece,
  type PlayerId,
  type ResolvedDiceTool,
  type TurnHistoryItem
} from './game/hardEngine';
import {
  createOnlineRoom,
  deserializePieces,
  ensurePlayerProfile,
  joinRoomByCode,
  joinRoomById,
  leaveWaitingRoom,
  observeAnnouncements,
  observeChatMessages,
  observeFriends,
  observeIncomingFriendRequests,
  observeLeaderboard,
  observeMatch,
  observeOpenAndMyMatches,
  observeOutgoingFriendRequests,
  observeReactions,
  pushOnlineMoveState,
  recordOnlineMatchOutcome,
  respondToFriendRequest,
  sendChatMessage,
  sendFriendRequest,
  sendReaction,
  serializePieces,
  startMatchEarly,
  updateOnlinePresence,
  type AnnouncementDoc,
  type FriendDoc,
  type FriendRequestDoc,
  type MatchChatMessage,
  type OnlineMatchDoc,
  type OnlineProfile
} from './onlineService';
import {
  buildInviteUrl,
  formatCoinStyleLabel,
  formatDiceLabel,
  formatLevelLabel,
  formatModeLabel,
  formatModeShort
} from './game/labels';
import { soundFx } from './sound';
import {
  FriendsAndAnnouncements,
  LeaderboardCard,
  OnlineStatusBanner,
  RulesAndSetupTab,
  type LocalProfileStats
} from './components/Panels';
import { MatchChatPanel } from './components/MatchChatPanel';
import {
  ForcedLogoutModal,
  LeaveRoomModal,
  TakeoverModal,
  VictoryModal
} from './components/OnlineModals';
import { CaptureCinema3D, type CaptureCinemaEvent } from './components/CaptureCinema3D';
import { Armory3DModal } from './components/Armory3DModal';
import {
  ALL_WEAPONS,
  resolveWeapon,
  type CaptureWeaponId,
  type ResolvedWeaponId
} from './three/weaponTypes';

type ActiveTab = 'PLAY' | 'ONLINE' | 'ACCOUNT' | 'RULES';

interface PendingTakeover {
  deviceName: string;
  platform: string;
  user: User;
}

const WINDOWS_DOWNLOAD_URL = import.meta.env.VITE_WINDOWS_EXE_DOWNLOAD_URL || '';
const LOCAL_PROFILE_KEY = 'asta_chamma_local_profile_v1';
const PLAYER_NAMES_KEY = 'asta_chamma_player_names_v1';
const CAPTURE_WEAPON_KEY = 'asta_chamma_capture_weapon_v1';
const CINEMA_FX_KEY = 'asta_chamma_cinema_fx_v1';
const REACTION_EMOJIS = ['👏', '🔥', '😂', '😮', '🎯', '🙏'];

function loadLocalProfile(): LocalProfileStats {
  try {
    const raw = localStorage.getItem(LOCAL_PROFILE_KEY);
    if (raw) {
      const parsed = JSON.parse(raw) as Partial<LocalProfileStats>;
      return {
        displayName: parsed.displayName?.trim() || 'Guest Player',
        gamesPlayed: Number(parsed.gamesPlayed) || 0,
        gamesWon: Number(parsed.gamesWon) || 0,
        totalCaptures: Number(parsed.totalCaptures) || 0
      };
    }
  } catch {
    // ignore storage errors
  }
  return { displayName: 'Guest Player', gamesPlayed: 0, gamesWon: 0, totalCaptures: 0 };
}

function loadPlayerNames(): {
  players: Record<PlayerId, string>;
  team1: string;
  team2: string;
} {
  try {
    const raw = localStorage.getItem(PLAYER_NAMES_KEY);
    if (raw) {
      const parsed = JSON.parse(raw) as {
        players?: Partial<Record<PlayerId, string>>;
        team1?: string;
        team2?: string;
      };
      return {
        players: {
          ONE: parsed.players?.ONE || PLAYER_DEFAULT_NAMES.ONE,
          TWO: parsed.players?.TWO || PLAYER_DEFAULT_NAMES.TWO,
          THREE: parsed.players?.THREE || PLAYER_DEFAULT_NAMES.THREE,
          FOUR: parsed.players?.FOUR || PLAYER_DEFAULT_NAMES.FOUR
        },
        team1: parsed.team1 || 'Team Surya',
        team2: parsed.team2 || 'Team Chandra'
      };
    }
  } catch {
    // ignore
  }
  return {
    players: { ...PLAYER_DEFAULT_NAMES },
    team1: 'Team Surya',
    team2: 'Team Chandra'
  };
}

function getSafeCrossColor(level: GameLevel, isGoal: boolean): string {
  if (isGoal) return level === 'HARD' ? '#ffe082' : '#00695c';
  return level === 'HARD' ? '#fff4d2' : level === 'MEDIUM' ? '#6d3b14' : '#b45309';
}

export function App() {
  const platform = useMemo(() => detectClientPlatform(), []);
  const sessionIdRef = useRef<string>(getOrCreateDeviceSessionId());
  const sessionClaimedRef = useRef<boolean>(false);
  const unsubSessionRef = useRef<(() => void) | null>(null);
  const botTimerRef = useRef<number | null>(null);

  const [activeTab, setActiveTab] = useState<ActiveTab>('PLAY');
  const [firebaseReadyTick, setFirebaseReadyTick] = useState(0);

  // Auth & Single-device session
  const [user, setUser] = useState<User | null>(null);
  const [authBusy, setAuthBusy] = useState(false);
  const [authError, setAuthError] = useState<string | null>(null);
  const [pendingTakeover, setPendingTakeover] = useState<PendingTakeover | null>(null);
  const [forcedLogoutMessage, setForcedLogoutMessage] = useState<string | null>(null);
  const [remotePremiumActive, setRemotePremiumActive] = useState<boolean>(false);

  // Local offline account simulation
  const [localProfile, setLocalProfile] = useState<LocalProfileStats>(loadLocalProfile);

  // Custom names
  const savedNames = useMemo(() => loadPlayerNames(), []);
  const [playerNames, setPlayerNames] = useState<Record<PlayerId, string>>(savedNames.players);
  const [team1Name, setTeam1Name] = useState(savedNames.team1);
  const [team2Name, setTeam2Name] = useState(savedNames.team2);

  // Online lobby state
  const [leaderboard, setLeaderboard] = useState<OnlineProfile[]>([]);
  const [friends, setFriends] = useState<FriendDoc[]>([]);
  const [incomingRequests, setIncomingRequests] = useState<FriendRequestDoc[]>([]);
  const [outgoingRequestUids, setOutgoingRequestUids] = useState<Set<string>>(new Set());
  const [announcements, setAnnouncements] = useState<AnnouncementDoc[]>([]);
  const [openRooms, setOpenRooms] = useState<OnlineMatchDoc[]>([]);
  const [joinCodeInput, setJoinCodeInput] = useState(() => {
    if (typeof window === 'undefined') return '';
    return (new URLSearchParams(window.location.search).get('code') || '').toUpperCase();
  });
  const [lobbyError, setLobbyError] = useState<string | null>(null);
  const [lobbyBusy, setLobbyBusy] = useState(false);
  const [activeOnlineMatchId, setActiveOnlineMatchId] = useState<string | null>(null);
  const [activeOnlineMatch, setActiveOnlineMatch] = useState<OnlineMatchDoc | null>(null);
  const [reactionToast, setReactionToast] = useState<string | null>(null);
  const [actionToast, setActionToast] = useState<string | null>(null);
  const [chatMessages, setChatMessages] = useState<MatchChatMessage[]>([]);
  const [chatOpen, setChatOpen] = useState(false);
  const [chatSending, setChatSending] = useState(false);
  const [seenChatCount, setSeenChatCount] = useState(0);
  const [leaveConfirmOpen, setLeaveConfirmOpen] = useState(false);
  const [victoryDismissed, setVictoryDismissed] = useState(false);
  const recordedOutcomeRef = useRef<string | null>(null);
  const myOnlineCapturesRef = useRef<number>(0);

  // Game settings (default EASY matching Android)
  const [level, setLevel] = useState<GameLevel>('EASY');
  const [finish, setFinish] = useState<HardBoardFinish>('GOLD');
  const [mode, setMode] = useState<MatchMode>('TWO_PLAYERS');
  const [vsBot, setVsBot] = useState<boolean>(false);
  const [diceMode, setDiceMode] = useState<DiceMode>('COWRIE_SHELLS');
  const [bonusOnSpecial, setBonusOnSpecial] = useState<boolean>(true);
  const [coinStyle, setCoinStyle] = useState<CoinStyle>('LACQUERED_CROWN');
  const [soundEnabled, setSoundEnabled] = useState<boolean>(true);
  const [captureWeapon, setCaptureWeapon] = useState<CaptureWeaponId>(() => {
    try {
      const saved = localStorage.getItem(CAPTURE_WEAPON_KEY) as CaptureWeaponId | null;
      if (saved && (saved === 'RANDOM' || ALL_WEAPONS.some((w) => w.id === saved))) {
        return saved;
      }
    } catch {
      // ignore
    }
    return 'RANDOM';
  });
  const [cinemaFxEnabled, setCinemaFxEnabled] = useState<boolean>(() => {
    try {
      return localStorage.getItem(CINEMA_FX_KEY) !== 'false';
    } catch {
      return true;
    }
  });
  const [cinemaEvent, setCinemaEvent] = useState<CaptureCinemaEvent | null>(null);
  const [armoryOpen, setArmoryOpen] = useState(false);
  const cinemaSeqRef = useRef(0);
  const prevOnlinePiecesRef = useRef<Piece[] | null>(null);

  // Local game state
  const [pieces, setPieces] = useState<Piece[]>(() => createInitialPieces('TWO_PLAYERS', 'EASY'));
  const [currentTurn, setCurrentTurn] = useState<PlayerId>('ONE');
  const [innerUnlocked, setInnerUnlocked] = useState<Set<PlayerId>>(new Set());
  const [facesUp, setFacesUp] = useState<boolean[]>([]);
  const [lastTool, setLastTool] = useState<ResolvedDiceTool>('COWRIE_SHELLS');
  const [rollChoices, setRollChoices] = useState<number[]>([]);
  const [pendingScore, setPendingScore] = useState<number | null>(null);
  const [hadBonusKill, setHadBonusKill] = useState(false);
  const [turnCounter, setTurnCounter] = useState(1);
  const [history, setHistory] = useState<TurnHistoryItem[]>([]);
  const [status, setStatus] = useState<string>('Roll 4 shells to begin — Direct Home start!');
  const [winner, setWinner] = useState<PlayerId | null>(null);

  const launchPromoActive = isNewYearLaunchPromoActive();
  const effectiveProActive = remotePremiumActive || launchPromoActive;
  const firebaseReady = useMemo(
    () => isFirebaseConfigured && Boolean(auth),
    // eslint-disable-next-line react-hooks/exhaustive-deps
    [firebaseReadyTick]
  );

  // Save local profile & names
  useEffect(() => {
    try {
      localStorage.setItem(LOCAL_PROFILE_KEY, JSON.stringify(localProfile));
    } catch {
      // ignore
    }
  }, [localProfile]);

  useEffect(() => {
    try {
      localStorage.setItem(
        PLAYER_NAMES_KEY,
        JSON.stringify({ players: playerNames, team1: team1Name, team2: team2Name })
      );
    } catch {
      // ignore
    }
  }, [playerNames, team1Name, team2Name]);

  useEffect(() => {
    try {
      localStorage.setItem(CAPTURE_WEAPON_KEY, captureWeapon);
      localStorage.setItem(CINEMA_FX_KEY, String(cinemaFxEnabled));
    } catch {
      // ignore
    }
  }, [captureWeapon, cinemaFxEnabled]);

  const triggerCaptureCinema = useCallback(
    (
      attackerOwner: PlayerId,
      victimOwner: PlayerId,
      fromNormX: number,
      fromNormY: number,
      toNormX: number,
      toNormY: number,
      victimCount: number,
      weaponOverride?: ResolvedWeaponId
    ) => {
      const resolved = weaponOverride || resolveWeapon(captureWeapon);
      if (cinemaFxEnabled || weaponOverride) {
        cinemaSeqRef.current += 1;
        setCinemaEvent({
          id: cinemaSeqRef.current,
          weapon: resolved,
          fromNormX,
          fromNormY,
          toNormX,
          toNormY,
          attackerColor: PLAYER_COLORS[attackerOwner],
          victimColor: PLAYER_COLORS[victimOwner],
          victimCount
        });
        soundFx.weaponStrike(soundEnabled, resolved);
      } else {
        soundFx.capture(soundEnabled);
      }
    },
    [captureWeapon, cinemaFxEnabled, soundEnabled]
  );

  // Attempt loading optional runtime ./firebase-config.json
  useEffect(() => {
    void tryLoadRuntimeFirebaseConfig().then((loaded) => {
      if (loaded) setFirebaseReadyTick((v) => v + 1);
    });
  }, []);

  const displayNameForUser = user?.displayName || user?.email?.split('@')[0] || localProfile.displayName;

  const startSessionListener = useCallback((uid: string) => {
    unsubSessionRef.current?.();
    unsubSessionRef.current = observeActiveSession(uid, (remote) => {
      if (!sessionClaimedRef.current || !remote) return;
      setRemotePremiumActive(Boolean(remote.premiumActive));
      if (remote.activeSessionId && remote.activeSessionId !== sessionIdRef.current) {
        sessionClaimedRef.current = false;
        unsubSessionRef.current?.();
        const other = `${remote.deviceName || 'another device'} (${formatPlatformLabel(remote.platform)})`;
        setForcedLogoutMessage(`You were logged out because your account signed in on ${other}.`);
        if (auth) void signOut(auth);
      }
    });
  }, []);

  const verifyOrClaimSession = useCallback(
    async (firebaseUser: User) => {
      try {
        const existing = await getActiveSession(firebaseUser.uid);
        if (existing?.activeSessionId && existing.activeSessionId !== sessionIdRef.current) {
          setPendingTakeover({
            deviceName: existing.deviceName || 'Another device',
            platform: formatPlatformLabel(existing.platform),
            user: firebaseUser
          });
          return;
        }
        await claimActiveSession(firebaseUser.uid, sessionIdRef.current);
        sessionClaimedRef.current = true;
        setRemotePremiumActive(Boolean(existing?.premiumActive));
        await ensurePlayerProfile(
          firebaseUser.uid,
          firebaseUser.displayName || firebaseUser.email?.split('@')[0] || 'Player'
        );
        startSessionListener(firebaseUser.uid);
      } catch (err) {
        setAuthError(err instanceof Error ? err.message : 'Unable to verify active device session.');
      }
    },
    [startSessionListener]
  );

  // Bind Firebase Auth listener once configured
  useEffect(() => {
    if (!firebaseReady || !auth) return;
    const unsub = onAuthStateChanged(auth, (firebaseUser) => {
      setUser(firebaseUser);
      if (firebaseUser) {
        void verifyOrClaimSession(firebaseUser);
      } else {
        unsubSessionRef.current?.();
        sessionClaimedRef.current = false;
        setRemotePremiumActive(false);
        setPendingTakeover(null);
      }
    });
    return () => {
      unsub();
      unsubSessionRef.current?.();
    };
  }, [firebaseReady, verifyOrClaimSession]);

  // Subscribe to public announcements only when viewing Account & Friends tab
  useEffect(() => {
    if (!firebaseReady || activeTab !== 'ACCOUNT') return;
    const unsubAnn = observeAnnouncements(setAnnouncements);
    return () => {
      unsubAnn();
    };
  }, [firebaseReady, activeTab]);

  // Subscribe to Online Lobby streams (leaderboard & open rooms) only when Online tab is active
  useEffect(() => {
    if (!firebaseReady || !user || activeTab !== 'ONLINE') {
      if (!user) {
        setLeaderboard([]);
        setOpenRooms([]);
      }
      return;
    }
    const unsubLb = observeLeaderboard(setLeaderboard);
    const unsubRooms = observeOpenAndMyMatches(user.uid, setOpenRooms);
    return () => {
      unsubLb();
      unsubRooms();
    };
  }, [firebaseReady, user, activeTab]);

  // Subscribe to Friends & Requests only when in Account tab or in an active Online match
  useEffect(() => {
    if (!firebaseReady || !user || (activeTab !== 'ACCOUNT' && !activeOnlineMatchId)) {
      if (!user) {
        setFriends([]);
        setIncomingRequests([]);
        setOutgoingRequestUids(new Set());
      }
      return;
    }
    const unsubFr = observeFriends(user.uid, setFriends);
    const unsubIn = observeIncomingFriendRequests(user.uid, setIncomingRequests);
    const unsubOut = observeOutgoingFriendRequests(user.uid, setOutgoingRequestUids);
    return () => {
      unsubFr();
      unsubIn();
      unsubOut();
    };
  }, [firebaseReady, user, activeTab, activeOnlineMatchId]);

  // Observe active online match, reactions & text chat
  useEffect(() => {
    if (!activeOnlineMatchId || !firebaseReady) {
      setActiveOnlineMatch(null);
      setChatMessages([]);
      setSeenChatCount(0);
      setChatOpen(false);
      return;
    }
    const unsub = observeMatch(activeOnlineMatchId, (room) => {
      setActiveOnlineMatch(room);
      if (!room) return;
      setLevel(room.gameLevel);
      setMode(room.matchMode);
      setDiceMode(room.diceMode);
      setBonusOnSpecial(room.bonusTurnOnSpecial);
      const incomingPieces = deserializePieces(room.pieces);
      const previousPieces = prevOnlinePiecesRef.current;
      prevOnlinePiecesRef.current = incomingPieces;
      if (previousPieces && previousPieces.length === incomingPieces.length) {
        const gSize = gridSizeFor(room.gameLevel);
        const half = (gSize - 1) / 2 || 1;
        const sentHome = incomingPieces.filter((p) => {
          const oldP = previousPieces.find((o) => o.id === p.id);
          return oldP && oldP.pathIndex > 0 && p.pathIndex === 0;
        });
        if (sentHome.length > 0 && room.currentTurn !== myOnlineSeat) {
          const v = sentHome[0];
          const oldV = previousPieces.find((o) => o.id === v.id)!;
          const vCoord = pathFor(v.owner, room.gameLevel)[oldV.pathIndex];
          const tx = (vCoord.c - half) / half;
          const ty = (vCoord.r - half) / half;
          triggerCaptureCinema(
            room.currentTurn,
            v.owner,
            tx > 0 ? -0.8 : 0.8,
            ty > 0 ? -0.6 : 0.6,
            tx,
            ty,
            sentHome.length
          );
        }
      }
      setPieces(incomingPieces);
      setCurrentTurn(room.currentTurn);
      setTurnCounter(room.turnCounter || 1);
      setInnerUnlocked(new Set((room.innerUnlockedSeats || []) as PlayerId[]));
      setFacesUp(room.lastRollFacesUp || []);
      setLastTool(room.lastRollTool || 'COWRIE_SHELLS');
      setPendingScore(room.pendingScores?.length ? room.pendingScores[0] : null);
      setStatus(room.statusMessage || '');
      if (room.winnerId) {
        setWinner(room.winnerId as PlayerId);
      } else {
        setWinner(null);
        setVictoryDismissed(false);
      }
    });
    const unsubReactions = observeReactions(activeOnlineMatchId, (evt) => {
      setReactionToast(`${evt.senderName}: ${evt.emoji}`);
      window.setTimeout(() => setReactionToast(null), 2200);
    });
    const unsubChat = observeChatMessages(activeOnlineMatchId, (msgs) => {
      setChatMessages(msgs);
    });
    return () => {
      unsub();
      unsubReactions();
      unsubChat();
    };
  }, [activeOnlineMatchId, firebaseReady]);

  useEffect(() => {
    if (chatOpen) {
      setSeenChatCount(chatMessages.length);
    }
  }, [chatOpen, chatMessages.length]);

  // Derived board & seat variables
  const players = useMemo(() => activePlayersFor(mode), [mode]);
  const gridSize = gridSizeFor(level);
  const goalIdx = goalIndexFor(level);
  const pawnsPerPlayer = pawnsPerPlayerFor(level);
  const safeKeys = useMemo(() => safeKeysFor(level), [level]);

  const myOnlineSeat: PlayerId | null = useMemo(() => {
    if (!activeOnlineMatch || !user) return null;
    for (const [seat, uid] of Object.entries(activeOnlineMatch.seatUids || {})) {
      if (uid === user.uid) return seat as PlayerId;
    }
    return null;
  }, [activeOnlineMatch, user]);

  const isOnlineMatch = Boolean(activeOnlineMatchId && activeOnlineMatch);
  const isMyOnlineTurn = !isOnlineMatch || (activeOnlineMatch?.status === 'ACTIVE' && currentTurn === myOnlineSeat);

  const labelFor = useCallback(
    (id: PlayerId): string => {
      if (isOnlineMatch && activeOnlineMatch?.seatNames?.[id]) {
        return activeOnlineMatch.seatNames[id];
      }
      if (!isOnlineMatch && vsBot && id !== 'ONE') {
        return `Bot (${id === 'TWO' ? 'P2' : id === 'THREE' ? 'P3' : 'P4'})`;
      }
      return playerNames[id] || PLAYER_DEFAULT_NAMES[id];
    },
    [isOnlineMatch, activeOnlineMatch, vsBot, playerNames]
  );

  const legalMoves: LegalMove[] = useMemo(() => {
    if (pendingScore === null || winner || !isMyOnlineTurn) return [];
    return computeLegalMoves(pieces, currentTurn, pendingScore, level, mode, innerUnlocked);
  }, [pieces, currentTurn, pendingScore, level, mode, innerUnlocked, winner, isMyOnlineTurn]);

  const legalTargetKeys = useMemo(
    () => new Set(legalMoves.map((m) => coordKey(m.targetCoord))),
    [legalMoves]
  );

  const legalPieceIds = useMemo(() => {
    const ids = new Set<string>();
    for (const m of legalMoves) for (const id of m.movingIds) ids.add(id);
    return ids;
  }, [legalMoves]);

  const activePathOwner: PlayerId = useMemo(() => {
    if (mode === 'TWO_TEAMS') {
      return currentTurn === 'ONE' || currentTurn === 'THREE' ? 'ONE' : 'TWO';
    }
    return currentTurn;
  }, [currentTurn, mode]);

  const activePathColor = PLAYER_COLORS[activePathOwner];
  const activePlayerPath = useMemo(
    () => pathFor(activePathOwner, level),
    [activePathOwner, level]
  );
  const activeOuterCount = level === 'HARD' ? 32 : 16;
  const activeInnerUnlocked = level === 'EASY' || innerUnlocked.has(activePathOwner);

  const activePathIndexByKey = useMemo(() => {
    const map = new Map<string, number>();
    activePlayerPath.forEach((coord, i) => map.set(coordKey(coord), i));
    return map;
  }, [activePlayerPath]);

  const legalStepKeys = useMemo(() => {
    const keys = new Set<string>();
    for (const m of legalMoves) {
      const movingPiece = pieces.find((p) => p.id === m.movingIds[0]);
      if (!movingPiece) continue;
      const pPath = pathFor(movingPiece.owner, level);
      if (m.targetIndex > movingPiece.pathIndex) {
        for (let i = movingPiece.pathIndex + 1; i <= m.targetIndex && i < pPath.length; i++) {
          keys.add(coordKey(pPath[i]));
        }
      } else if (level === 'HARD' && movingPiece.pathIndex < 32) {
        const ring = 32;
        const dist = (m.targetIndex - movingPiece.pathIndex + ring) % ring;
        for (let s = 1; s <= dist; s++) {
          keys.add(coordKey(pPath[(movingPiece.pathIndex + s) % ring]));
        }
      }
    }
    return keys;
  }, [legalMoves, pieces, level]);

  const recordHistory = useCallback(
    (player: PlayerId, tool: ResolvedDiceTool, score: number, summary: string) => {
      setHistory((prev) => [
        { id: `${Date.now()}_${Math.random()}`, turn: turnCounter, player, tool, score, summary },
        ...prev.slice(0, 29)
      ]);
    },
    [turnCounter]
  );

  const resetMatch = (nextLevel = level, nextMode = mode) => {
    if (botTimerRef.current) window.clearTimeout(botTimerRef.current);
    setActiveOnlineMatchId(null);
    setActiveOnlineMatch(null);
    setVictoryDismissed(false);
    setLeaveConfirmOpen(false);
    recordedOutcomeRef.current = null;
    myOnlineCapturesRef.current = 0;
    setLevel(nextLevel);
    setMode(nextMode);
    setPieces(createInitialPieces(nextMode, nextLevel));
    setCurrentTurn('ONE');
    setInnerUnlocked(new Set());
    setFacesUp([]);
    setRollChoices([]);
    setPendingScore(null);
    setHadBonusKill(false);
    setTurnCounter(1);
    setHistory([]);
    setWinner(null);
    setStatus(
      nextLevel === 'HARD'
        ? `${labelFor('ONE')} — Roll 8 ${diceMode === 'TAMARIND_SEEDS' ? 'seeds' : 'shells'} (4/6/8/11/16 bonus · 7 no kill)`
        : `${labelFor('ONE')} — Roll 4 ${diceMode === 'TAMARIND_SEEDS' ? 'seeds' : 'shells'} to begin!`
    );
  };

  const advanceTurnLocal = useCallback(
    (from: PlayerId) => {
      const next = nextPlayer(from, mode);
      setCurrentTurn(next);
      setPendingScore(null);
      setRollChoices([]);
      setHadBonusKill(false);
      setTurnCounter((t) => t + 1);
      setStatus(`${labelFor(next)}'s turn — Roll ${level === 'HARD' ? 8 : 4}`);
    },
    [mode, level, labelFor]
  );

  const handleSelectScore = useCallback(
    async (score: number, toolOverride?: ResolvedDiceTool, facesOverride?: boolean[], fromKillBonus = hadBonusKill) => {
      const tool = toolOverride || lastTool;
      const faces = facesOverride || facesUp;
      setRollChoices([]);
      const moves = computeLegalMoves(pieces, currentTurn, score, level, mode, innerUnlocked);

      let nextStatus = `${labelFor(currentTurn)} rolled ${score}. Select a highlighted pawn.`;
      if (level === 'HARD' && score === 7 && fromKillBonus) {
        setHadBonusKill(false);
        nextStatus = `Score 7 on bonus turn! Kill & bonus cancelled — move any coin safely.`;
      }

      if (moves.length === 0) {
        const keepBonus = bonusOnSpecial && isBonusScore(score, level) && !(level === 'HARD' && score === 7);
        recordHistory(
          currentTurn,
          tool,
          score,
          keepBonus ? 'No move — Bonus roll kept' : 'No legal moves — Turn passed'
        );
        if (isOnlineMatch && activeOnlineMatchId) {
          const next = keepBonus ? currentTurn : nextPlayer(currentTurn, mode);
          await pushOnlineMoveState(activeOnlineMatchId, {
            currentTurn: next,
            turnPhase: 'ROLLING',
            pendingScores: [],
            lastRollScore: score,
            lastRollTool: tool,
            lastRollFacesUp: faces,
            statusMessage: keepBonus
              ? `${labelFor(currentTurn)} had no move for ${score}, keeps bonus roll!`
              : `${labelFor(currentTurn)} had no move for ${score}. ${labelFor(next)}'s turn.`
          });
          return;
        }
        if (keepBonus) {
          setPendingScore(null);
          setStatus(`No legal move for ${score}, bonus roll kept — roll again!`);
        } else {
          setStatus(`No legal move for ${score} — passing turn...`);
          window.setTimeout(() => advanceTurnLocal(currentTurn), 650);
        }
        return;
      }

      if (isOnlineMatch && activeOnlineMatchId) {
        await pushOnlineMoveState(activeOnlineMatchId, {
          turnPhase: 'MOVING',
          pendingScores: [score],
          lastRollScore: score,
          lastRollTool: tool,
          lastRollFacesUp: faces,
          statusMessage: nextStatus
        });
      } else {
        setPendingScore(score);
        setStatus(nextStatus);
      }
    },
    [
      lastTool,
      facesUp,
      hadBonusKill,
      pieces,
      currentTurn,
      level,
      mode,
      innerUnlocked,
      labelFor,
      bonusOnSpecial,
      recordHistory,
      isOnlineMatch,
      activeOnlineMatchId,
      advanceTurnLocal
    ]
  );

  const handleRoll = useCallback(() => {
    if (winner || pendingScore !== null || rollChoices.length > 0 || !isMyOnlineTurn) return;
    soundFx.roll(soundEnabled);
    const result = rollDice(level, diceMode);
    setFacesUp(result.facesUp);
    setLastTool(result.tool);
    if (result.choices.length > 1) {
      setRollChoices(result.choices);
      setStatus(`1 ${result.tool === 'TAMARIND_SEEDS' ? 'seed' : 'shell'} up! Choose 1 or 11 (+bonus).`);
    } else {
      void handleSelectScore(result.rawScore, result.tool, result.facesUp);
    }
  }, [winner, pendingScore, rollChoices.length, isMyOnlineTurn, soundEnabled, level, diceMode, handleSelectScore]);

  const handleMove = useCallback(
    async (move: LegalMove) => {
      if (pendingScore === null || winner || !isMyOnlineTurn) return;
      const usedScore = pendingScore;
      const { nextPieces, formedJuvva } = applyMove(pieces, move, currentTurn, level);
      const killed = move.capturesIds.length > 0;
      const nextUnlocked = new Set(innerUnlocked);
      if (killed) {
        nextUnlocked.add(currentTurn);
        if (mode === 'TWO_TEAMS') {
          if (currentTurn === 'ONE' || currentTurn === 'TWO') {
            nextUnlocked.add('ONE');
            nextUnlocked.add('TWO');
          } else {
            nextUnlocked.add('THREE');
            nextUnlocked.add('FOUR');
          }
        }
      }

      if (killed) {
        const gHalf = (gridSizeFor(level) - 1) / 2 || 1;
        const movingPiece = pieces.find((p) => p.id === move.movingIds[0]);
        const fromCoord = movingPiece ? pathFor(movingPiece.owner, level)[movingPiece.pathIndex] : move.targetCoord;
        const firstVictim = pieces.find((p) => move.capturesIds.includes(p.id));
        triggerCaptureCinema(
          currentTurn,
          firstVictim?.owner || nextPlayer(currentTurn, mode),
          (fromCoord.c - gHalf) / gHalf,
          (fromCoord.r - gHalf) / gHalf,
          (move.targetCoord.c - gHalf) / gHalf,
          (move.targetCoord.r - gHalf) / gHalf,
          move.capturesIds.length
        );
      } else {
        soundFx.move(soundEnabled);
      }

      const summaryParts = [
        move.isGoal ? 'Reached Goal ★' : `Moved to (${move.targetCoord.r + 1},${move.targetCoord.c + 1})`,
        ...(killed ? [`Captured ${move.capturesIds.length}!`] : []),
        ...(formedJuvva ? [`Formed ${formedJuvva === 'BIG' ? 'Big Juvva' : 'Chinna Juvva'}!`] : [])
      ];
      recordHistory(currentTurn, lastTool, usedScore, summaryParts.join(' · '));

      if (!isOnlineMatch && killed && currentTurn === 'ONE') {
        setLocalProfile((prev) => ({ ...prev, totalCaptures: prev.totalCaptures + move.capturesIds.length }));
      }
      if (isOnlineMatch && killed && currentTurn === myOnlineSeat) {
        myOnlineCapturesRef.current += move.capturesIds.length;
      }

      const myFinished = nextPieces.filter((p) => p.owner === currentTurn && p.pathIndex === goalIdx).length;
      const teamWon =
        mode === 'TWO_TEAMS'
          ? (() => {
              const mates = currentTurn === 'ONE' || currentTurn === 'TWO' ? ['ONE', 'TWO'] : ['THREE', 'FOUR'];
              return mates.every(
                (m) => nextPieces.filter((p) => p.owner === m && p.pathIndex === goalIdx).length >= pawnsPerPlayer
              );
            })()
          : myFinished >= pawnsPerPlayer;

      const getsBonus = (bonusOnSpecial && isBonusScore(usedScore, level)) || killed;

      if (teamWon) {
        soundFx.win(soundEnabled);
        const winLabel =
          mode === 'TWO_TEAMS'
            ? currentTurn === 'ONE' || currentTurn === 'TWO'
              ? team1Name
              : team2Name
            : labelFor(currentTurn);
        if (isOnlineMatch && activeOnlineMatchId) {
          await pushOnlineMoveState(activeOnlineMatchId, {
            pieces: serializePieces(nextPieces),
            innerUnlockedSeats: Array.from(nextUnlocked),
            pendingScores: [],
            turnPhase: 'ROLLING',
            status: 'FINISHED',
            winnerId: currentTurn,
            winnerName: winLabel,
            statusMessage: `${winLabel} wins the match!`.slice(0, 200)
          });
          return;
        }
        setPieces(nextPieces);
        setInnerUnlocked(nextUnlocked);
        setPendingScore(null);
        setWinner(currentTurn);
        setVictoryDismissed(false);
        setStatus(`${winLabel} wins!`);
        setLocalProfile((prev) => ({
          ...prev,
          gamesPlayed: prev.gamesPlayed + 1,
          gamesWon: prev.gamesWon + (currentTurn === 'ONE' || (mode === 'TWO_TEAMS' && currentTurn === 'TWO') ? 1 : 0)
        }));
        return;
      }

      const nextTurn = getsBonus ? currentTurn : nextPlayer(currentTurn, mode);
      const msg = getsBonus
        ? `${labelFor(currentTurn)} earned a bonus roll${killed ? ' (Capture!)' : ''}${formedJuvva ? ` · ${formedJuvva === 'BIG' ? 'Big' : 'Chinna'} Juvva!` : ''}`
        : `${labelFor(nextTurn)}'s turn — Roll ${level === 'HARD' ? 8 : 4}`;

      if (isOnlineMatch && activeOnlineMatchId) {
        await pushOnlineMoveState(activeOnlineMatchId, {
          pieces: serializePieces(nextPieces),
          innerUnlockedSeats: Array.from(nextUnlocked),
          currentTurn: nextTurn,
          turnPhase: 'ROLLING',
          pendingScores: [],
          turnCounter: turnCounter + (getsBonus ? 0 : 1),
          statusMessage: msg
        });
        return;
      }

      setPieces(nextPieces);
      setInnerUnlocked(nextUnlocked);
      setPendingScore(null);
      if (getsBonus) {
        setHadBonusKill(killed);
        setStatus(msg);
      } else {
        setCurrentTurn(nextTurn);
        setHadBonusKill(false);
        setTurnCounter((t) => t + 1);
        setStatus(msg);
      }
    },
    [
      pendingScore,
      winner,
      isMyOnlineTurn,
      pieces,
      currentTurn,
      level,
      innerUnlocked,
      soundEnabled,
      recordHistory,
      lastTool,
      isOnlineMatch,
      goalIdx,
      mode,
      pawnsPerPlayer,
      bonusOnSpecial,
      team1Name,
      team2Name,
      labelFor,
      activeOnlineMatchId,
      turnCounter,
      myOnlineSeat,
      triggerCaptureCinema
    ]
  );

  // Record finished online match stats once per match per signed-in player
  useEffect(() => {
    if (!isOnlineMatch || !activeOnlineMatch || !user || !myOnlineSeat) return;
    if (activeOnlineMatch.status !== 'FINISHED' || !activeOnlineMatch.winnerId) return;
    if (recordedOutcomeRef.current === activeOnlineMatch.id) return;
    recordedOutcomeRef.current = activeOnlineMatch.id;
    const wSeat = activeOnlineMatch.winnerId as PlayerId;
    const iWon =
      mode === 'TWO_TEAMS'
        ? (wSeat === 'ONE' || wSeat === 'TWO') === (myOnlineSeat === 'ONE' || myOnlineSeat === 'TWO')
        : wSeat === myOnlineSeat;
    void recordOnlineMatchOutcome(user.uid, iWon, myOnlineCapturesRef.current);
  }, [isOnlineMatch, activeOnlineMatch, user, myOnlineSeat, mode]);

  // Fair Bot AI auto-turn in local mode
  useEffect(() => {
    if (isOnlineMatch || !vsBot || winner || currentTurn === 'ONE') return;
    if (botTimerRef.current) window.clearTimeout(botTimerRef.current);

    if (rollChoices.length > 1) {
      botTimerRef.current = window.setTimeout(() => {
        const pick = rollChoices.includes(11) ? 11 : rollChoices[0];
        void handleSelectScore(pick);
      }, 650);
    } else if (pendingScore === null) {
      botTimerRef.current = window.setTimeout(() => handleRoll(), 700);
    } else if (legalMoves.length > 0) {
      botTimerRef.current = window.setTimeout(() => {
        void handleMove(chooseBotMove(legalMoves, level));
      }, 650);
    }

    return () => {
      if (botTimerRef.current) window.clearTimeout(botTimerRef.current);
    };
  }, [isOnlineMatch, vsBot, winner, currentTurn, rollChoices, pendingScore, legalMoves, level, handleRoll, handleMove, handleSelectScore]);

  // Auth actions
  const handleSignIn = async () => {
    if (!auth) {
      setActiveTab('ONLINE');
      return;
    }
    setAuthBusy(true);
    setAuthError(null);
    try {
      await signInWithPopup(auth, googleProvider);
    } catch (err) {
      const code = typeof err === 'object' && err !== null && 'code' in err ? String((err as { code: unknown }).code) : '';
      if (code === 'auth/unauthorized-domain') {
        const host = typeof window !== 'undefined' ? window.location.hostname : 'this domain';
        setAuthError(`Google Sign-In needs "${host}" added under Firebase Console → Authentication → Settings → Authorized domains.`);
      } else if (code === 'auth/popup-blocked') {
        setAuthError('Your browser blocked the Google Sign-In popup. Please allow popups and try again.');
      } else if (code === 'auth/popup-closed-by-user' || code === 'auth/cancelled-popup-request') {
        setAuthError(null);
      } else {
        setAuthError(err instanceof Error ? err.message : 'Sign-in cancelled or failed.');
      }
    } finally {
      setAuthBusy(false);
    }
  };

  const handleSignOut = async () => {
    unsubSessionRef.current?.();
    if (user && sessionClaimedRef.current) {
      await updateOnlinePresence(user.uid, 'OFFLINE');
      await clearActiveSessionIfMatches(user.uid, sessionIdRef.current);
      sessionClaimedRef.current = false;
    }
    setActiveOnlineMatchId(null);
    if (auth) await signOut(auth);
  };

  const handleConfirmTakeover = async () => {
    if (!pendingTakeover) return;
    const targetUser = pendingTakeover.user;
    setPendingTakeover(null);
    await claimActiveSession(targetUser.uid, sessionIdRef.current);
    sessionClaimedRef.current = true;
    await ensurePlayerProfile(
      targetUser.uid,
      targetUser.displayName || targetUser.email?.split('@')[0] || 'Player'
    );
    startSessionListener(targetUser.uid);
  };

  const handleCancelTakeover = async () => {
    setPendingTakeover(null);
    if (auth) await signOut(auth);
  };

  // Online room actions
  const handleCreateRoom = async (randomPublic: boolean) => {
    if (!user) {
      setLobbyError('Sign in with Google first to create an online room.');
      return;
    }
    setLobbyBusy(true);
    setLobbyError(null);
    try {
      const created = await createOnlineRoom({
        uid: user.uid,
        displayName: displayNameForUser,
        matchMode: mode,
        gameLevel: level,
        diceMode,
        bonusTurnOnSpecial: bonusOnSpecial,
        randomPublic
      });
      await updateOnlinePresence(user.uid, 'IN_GAME');
      setActiveOnlineMatchId(created.id);
      setActiveTab('PLAY');
    } catch (err) {
      setLobbyError(err instanceof Error ? err.message : 'Could not create online room.');
    } finally {
      setLobbyBusy(false);
    }
  };

  const handleJoinByCode = async () => {
    if (!user || !joinCodeInput.trim()) return;
    setLobbyBusy(true);
    setLobbyError(null);
    try {
      const id = await joinRoomByCode(user.uid, displayNameForUser, joinCodeInput);
      await updateOnlinePresence(user.uid, 'IN_GAME');
      setActiveOnlineMatchId(id);
      setActiveTab('PLAY');
    } catch (err) {
      setLobbyError(err instanceof Error ? err.message : 'Invalid or full invite code.');
    } finally {
      setLobbyBusy(false);
    }
  };

  const handleJoinById = async (roomId: string) => {
    if (!user) return;
    setLobbyBusy(true);
    setLobbyError(null);
    try {
      await joinRoomById(user.uid, displayNameForUser, roomId);
      await updateOnlinePresence(user.uid, 'IN_GAME');
      setActiveOnlineMatchId(roomId);
      setActiveTab('PLAY');
    } catch (err) {
      setLobbyError(err instanceof Error ? err.message : 'Unable to join room.');
    } finally {
      setLobbyBusy(false);
    }
  };

  const showToast = useCallback((msg: string) => {
    setActionToast(msg);
    window.setTimeout(() => setActionToast((cur) => (cur === msg ? null : cur)), 2400);
  }, []);

  const handleReaction = async (emoji: string) => {
    if (!activeOnlineMatchId || !user || !myOnlineSeat) return;
    await sendReaction(activeOnlineMatchId, user.uid, myOnlineSeat, displayNameForUser, emoji);
  };

  const handleSendChat = async (text: string) => {
    if (!activeOnlineMatchId || !user || !myOnlineSeat) return;
    setChatSending(true);
    try {
      await sendChatMessage(activeOnlineMatchId, user.uid, myOnlineSeat, displayNameForUser, text);
    } finally {
      setChatSending(false);
    }
  };

  const handleCopyInvite = async () => {
    if (!activeOnlineMatch) return;
    const link = buildInviteUrl(activeOnlineMatch.inviteCode, activeOnlineMatch.id);
    try {
      await navigator.clipboard.writeText(link);
      showToast(`Invite link copied! Code: ${activeOnlineMatch.inviteCode}`);
    } catch {
      showToast(`Share code: ${activeOnlineMatch.inviteCode}`);
    }
  };

  const handleStartEarly = async () => {
    if (!activeOnlineMatch) return;
    await startMatchEarly(activeOnlineMatch.id, activeOnlineMatch.seatNames || {});
    showToast('Match started!');
  };

  const handleConfirmLeaveRoom = async () => {
    setLeaveConfirmOpen(false);
    const match = activeOnlineMatch;
    if (match && user && match.status === 'WAITING' && match.hostUid !== user.uid) {
      try {
        await leaveWaitingRoom(match.id, user.uid);
      } catch {
        // Non-fatal
      }
    }
    if (user) {
      await updateOnlinePresence(user.uid, 'ONLINE');
    }
    setActiveOnlineMatchId(null);
    setActiveOnlineMatch(null);
    setChatMessages([]);
    setSeenChatCount(0);
    setChatOpen(false);
  };

  const handleAddFriendInMatch = async (recipientUid: string, recipientName: string) => {
    if (!activeOnlineMatch || !user) return;
    try {
      await sendFriendRequest({
        senderUid: user.uid,
        senderName: displayNameForUser,
        recipientUid,
        recipientName,
        matchId: activeOnlineMatch.id
      });
      setOutgoingRequestUids((prev) => new Set([...prev, recipientUid]));
      showToast(`Friend request sent to ${recipientName}!`);
    } catch (err) {
      showToast(err instanceof Error ? err.message : 'Unable to send friend request.');
    }
  };

  const handleRespondFriendRequest = async (req: FriendRequestDoc, accept: boolean) => {
    if (!user) return;
    try {
      await respondToFriendRequest({
        request: req,
        accept,
        myUid: user.uid,
        myName: displayNameForUser
      });
      showToast(accept ? `${req.senderName} added to your friends!` : 'Friend request declined.');
    } catch {
      showToast('Could not update friend request.');
    }
  };

  const friendUidSet = useMemo(() => new Set(friends.map((f) => f.friendUid)), [friends]);
  const unreadChatCount = Math.max(0, chatMessages.length - seenChatCount);

  // Board piece lookup
  const piecesByCoord = useMemo(() => {
    const map = new Map<string, Piece[]>();
    for (const p of pieces) {
      if (p.pathIndex >= goalIdx) continue;
      const coord = pathFor(p.owner, level)[p.pathIndex];
      const key = coordKey(coord);
      const list = map.get(key) ?? [];
      list.push(p);
      map.set(key, list);
    }
    return map;
  }, [pieces, level, goalIdx]);

  const juvvaPointKeys = useMemo(() => {
    if (level !== 'HARD') return new Set<string>();
    return new Set(players.map((pl) => coordKey(juvvaPointFor(pl))));
  }, [level, players]);

  const homeOwnerByKey = useMemo(() => {
    const map = new Map<string, PlayerId>();
    for (const pl of players) {
      map.set(coordKey(pathFor(pl, level)[0]), pl);
    }
    return map;
  }, [players, level]);

  const boardImageUrl =
    level === 'HARD'
      ? finish === 'GOLD'
        ? './assets/board_hard_gold.jpg'
        : './assets/board_hard_silver.jpg'
      : level === 'MEDIUM'
        ? './assets/medium_board_wood.jpg'
        : '';

  const gridClass = level === 'HARD' ? 'grid-hard' : level === 'MEDIUM' ? 'grid-medium' : 'grid-easy';

  return (
    <div className="app-shell">
      <header className="topbar">
        <div className="brand">
          <span className="brand-badge">{platform === 'WINDOWS' ? 'WIN' : 'WEB'}</span>
          <div>
            <h1>Asta Chamma</h1>
            <p className="subtitle">123pdfworld.com • Easy · Medium · Hard 9×9 • Cross-Platform Sync</p>
          </div>
        </div>
        <div className="auth-controls">
          <button
            type="button"
            className="btn btn-outline btn-sm"
            onClick={() => setArmoryOpen(true)}
          >
            3D Armory
          </button>
          {effectiveProActive && (
            <span className="pro-pill">{launchPromoActive && !remotePremiumActive ? 'PRO FREE OFFER' : 'PRO'}</span>
          )}
          {WINDOWS_DOWNLOAD_URL && platform === 'WEB' && (
            <a className="btn btn-outline" href={WINDOWS_DOWNLOAD_URL} target="_blank" rel="noreferrer">
              Download .exe
            </a>
          )}
          {user ? (
            <>
              <span className="user-label">{displayNameForUser}</span>
              <button className="btn btn-outline" onClick={handleSignOut}>
                Sign Out
              </button>
            </>
          ) : firebaseReady ? (
            <button className="btn btn-gold" onClick={handleSignIn} disabled={authBusy}>
              {authBusy ? 'Signing in…' : 'Sign in with Google'}
            </button>
          ) : (
            <span className="offline-pill">Local Play</span>
          )}
        </div>
      </header>

      {launchPromoActive && (
        <div className="banner banner-promo">
          <strong>Launch &amp; New Year Offer — 1 Month Free PRO for Everyone!</strong> All Gold &amp; Silver 9×9 Pedda Asta Chamma boards and PRO features are unlocked free through January 31, 2027. No card required and no auto-renewal.
        </div>
      )}

      {authError && <div className="banner banner-error">{authError}</div>}
      {joinCodeInput && activeTab !== 'ONLINE' && !isOnlineMatch && (
        <div className="banner banner-info" style={{ display: 'flex', flexWrap: 'wrap', alignItems: 'center', justifyContent: 'space-between', gap: 10 }}>
          <span>
            Invite code detected: <strong>{joinCodeInput}</strong>. Open the <strong>Online Lobby</strong> tab or launch the installed Android app directly!
          </span>
          {typeof navigator !== 'undefined' && /Android/i.test(navigator.userAgent) && (
            <a
              className="btn btn-gold"
              style={{ textDecoration: 'none' }}
              href={`intent://join?code=${encodeURIComponent(joinCodeInput)}${
                typeof window !== 'undefined' && new URLSearchParams(window.location.search).get('match')
                  ? `&match=${encodeURIComponent(new URLSearchParams(window.location.search).get('match') || '')}`
                  : ''
              }#Intent;scheme=astachamma;package=com.aistudio.jiggyboard.svsiwn;S.browser_fallback_url=${encodeURIComponent('https://play.google.com/store/apps/details?id=com.aistudio.jiggyboard.svsiwn')};end`}
            >
              Open in Asta Chamma App
            </a>
          )}
        </div>
      )}

      <nav className="tab-bar" role="tablist">
        {(['PLAY', 'ONLINE', 'ACCOUNT', 'RULES'] as ActiveTab[]).map((t) => (
          <button
            key={t}
            type="button"
            role="tab"
            aria-selected={activeTab === t}
            className={`tab-btn ${activeTab === t ? 'tab-btn-active' : ''}`}
            onClick={() => setActiveTab(t)}
          >
            {t === 'PLAY' ? 'Play Board' : t === 'ONLINE' ? 'Online Lobby' : t === 'ACCOUNT' ? 'Account & Friends' : 'Rules & Setup'}
          </button>
        ))}
      </nav>

      {activeTab === 'PLAY' && (
        <main className="layout">
          <section className="board-panel">
            {isOnlineMatch && activeOnlineMatch && (
              <div className="online-strip">
                <div className="row-inline">
                  <span className="invite-code-pill">Room {activeOnlineMatch.inviteCode}</span>
                  <button type="button" className="chip chip-sm" onClick={() => void handleCopyInvite()}>
                    Copy Invite
                  </button>
                  {activeOnlineMatch.status === 'WAITING' &&
                    user &&
                    activeOnlineMatch.hostUid === user.uid &&
                    activeOnlineMatch.memberUids.length >= 2 && (
                      <button type="button" className="btn btn-gold btn-sm" onClick={() => void handleStartEarly()}>
                        Start Now ({activeOnlineMatch.memberUids.length}/{activeOnlineMatch.maxPlayers})
                      </button>
                    )}
                </div>
                <div className="row-inline">
                  {REACTION_EMOJIS.map((em) => (
                    <button key={em} type="button" className="emoji-btn" onClick={() => void handleReaction(em)}>
                      {em}
                    </button>
                  ))}
                  {myOnlineSeat && (
                    <button
                      type="button"
                      className="chip chip-friend"
                      onClick={() => {
                        setChatOpen(true);
                        setSeenChatCount(chatMessages.length);
                      }}
                    >
                      Chat
                      {unreadChatCount > 0 && <span className="chat-badge">{unreadChatCount}</span>}
                    </button>
                  )}
                  <button
                    type="button"
                    className="chip chip-sm"
                    onClick={() => setLeaveConfirmOpen(true)}
                  >
                    Leave
                  </button>
                </div>
              </div>
            )}
            {actionToast && <div className="toast-inline">{actionToast}</div>}
            {reactionToast && <div className="reaction-toast">{reactionToast}</div>}

            <div className="board-stage">
              <div
                className={`board-canvas ${level === 'EASY' ? 'board-bg-easy' : level === 'MEDIUM' ? 'board-bg-medium' : `board-bg-${finish.toLowerCase()}`}`}
                style={boardImageUrl ? { backgroundImage: `url(${boardImageUrl})` } : undefined}
              >
                <div
                  className={`board-grid ${gridClass}`}
                  style={{
                    gridTemplateColumns: `repeat(${gridSize}, minmax(0, 1fr))`,
                    gridTemplateRows: `repeat(${gridSize}, minmax(0, 1fr))`
                  }}
                >
                  <svg
                    className="path-ribbon-svg"
                    viewBox={`0 0 ${gridSize * 100} ${gridSize * 100}`}
                    preserveAspectRatio="none"
                    aria-hidden="true"
                  >
                    {activePlayerPath.length > 1 && (
                      <>
                        <polyline
                          fill="none"
                          stroke={activePathColor}
                          strokeOpacity={0.34}
                          strokeWidth={level === 'HARD' ? 11 : 9}
                          strokeLinecap="round"
                          strokeLinejoin="round"
                          points={[
                            ...activePlayerPath.slice(0, activeOuterCount),
                            ...(!activeInnerUnlocked ? [activePlayerPath[0]] : [])
                          ]
                            .map((pt) => `${pt.c * 100 + 50},${pt.r * 100 + 50}`)
                            .join(' ')}
                        />
                        {activeOuterCount < activePlayerPath.length && (
                          <polyline
                            fill="none"
                            stroke={activePathColor}
                            strokeOpacity={activeInnerUnlocked ? 0.36 : 0.12}
                            strokeWidth={level === 'HARD' ? 11 : 9}
                            strokeLinecap="round"
                            strokeLinejoin="round"
                            points={activePlayerPath
                              .slice(activeOuterCount - 1)
                              .map((pt) => `${pt.c * 100 + 50},${pt.r * 100 + 50}`)
                              .join(' ')}
                          />
                        )}
                      </>
                    )}
                  </svg>
                  {Array.from({ length: gridSize * gridSize }).map((_, idx) => {
                    const r = Math.floor(idx / gridSize);
                    const c = idx % gridSize;
                    const key = `${r},${c}`;
                    const isSafe = safeKeys.has(key);
                    const isGoal = r === Math.floor(gridSize / 2) && c === Math.floor(gridSize / 2);
                    const isZuvva = juvvaPointKeys.has(key);
                    const isTarget = legalTargetKeys.has(key);
                    const isStepCell = legalStepKeys.has(key) && !isTarget;
                    const pathIdx = activePathIndexByKey.get(key);
                    const isLockedInner = pathIdx !== undefined && pathIdx >= activeOuterCount && !activeInnerUnlocked;
                    const homeOwner = homeOwnerByKey.get(key);
                    const cellPieces = piecesByCoord.get(key) ?? [];

                    const easyTileClass =
                      level === 'EASY'
                        ? isGoal
                          ? 'easy-tile-goal'
                          : (r + c) % 2 === 0
                            ? 'easy-tile-even'
                            : 'easy-tile-odd'
                        : '';

                    const pathTintHex = isTarget
                      ? `${activePathColor}44`
                      : isStepCell
                        ? `${activePathColor}4A`
                        : isLockedInner
                          ? `${activePathColor}12`
                          : `${activePathColor}26`;

                    return (
                      <div
                        key={key}
                        className={`cell ${easyTileClass} ${level !== 'EASY' ? 'cell-overlay' : ''} ${isSafe ? 'cell-safe' : ''} ${isGoal ? 'cell-goal' : ''} ${isTarget ? 'cell-target' : ''}`}
                        style={{
                          backgroundColor:
                            level === 'EASY' && homeOwner
                              ? `${PLAYER_COLORS[homeOwner]}33`
                              : pathTintHex,
                          boxShadow: isTarget
                            ? `inset 0 0 0 3px ${activePathColor}`
                            : isStepCell
                              ? `inset 0 0 0 1.5px ${activePathColor}99`
                              : `inset 0 0 0 1px ${activePathColor}${isLockedInner ? '18' : '38'}`
                        }}
                        onClick={() => {
                          const move = legalMoves.find((m) => coordKey(m.targetCoord) === key);
                          if (move) void handleMove(move);
                        }}
                      >
                        {level === 'EASY' && isSafe && (
                          <svg className="safe-cross-svg" viewBox="0 0 100 100" aria-hidden="true">
                            <line
                              x1="12"
                              y1="12"
                              x2="88"
                              y2="88"
                              stroke={getSafeCrossColor(level, isGoal)}
                              strokeWidth={isGoal ? 6 : 5}
                              strokeOpacity={0.62}
                            />
                            <line
                              x1="88"
                              y1="12"
                              x2="12"
                              y2="88"
                              stroke={getSafeCrossColor(level, isGoal)}
                              strokeWidth={isGoal ? 6 : 5}
                              strokeOpacity={0.62}
                            />
                          </svg>
                        )}
                        {isZuvva && <span className="z-mark">Z</span>}
                        {isGoal && <span className="goal-mark">★</span>}
                        <div className={`piece-stack ${cellPieces.length >= 4 ? 'piece-stack-dense' : ''}`}>
                          {cellPieces.map((p) => {
                            const canMove = legalPieceIds.has(p.id);
                            return (
                              <button
                                key={p.id}
                                type="button"
                                title={`${labelFor(p.owner)}${p.juvvaRank !== 'NONE' ? ` • ${p.juvvaRank} Juvva` : ''}`}
                                className={`pawn ${level === 'HARD' ? 'pawn-hard' : ''} ${canMove ? 'pawn-movable' : ''} ${p.juvvaRank === 'BIG' ? 'pawn-big' : p.juvvaRank === 'SMALL' ? 'pawn-small' : ''}`}
                                style={{ backgroundColor: PLAYER_COLORS[p.owner] }}
                                onClick={(ev) => {
                                  ev.stopPropagation();
                                  const move = legalMoves.find((m) => m.movingIds.includes(p.id));
                                  if (move) void handleMove(move);
                                }}
                              >
                                {p.juvvaRank === 'BIG' ? 'J4' : p.juvvaRank === 'SMALL' ? 'J2' : COIN_GLYPHS[coinStyle]}
                              </button>
                            );
                          })}
                        </div>
                      </div>
                    );
                  })}
                </div>
              </div>
            </div>
          </section>

          <aside className="side-panel">
            <div className="card">
              <h2>Board &amp; Mode</h2>
              <div className="row">
                <button className={`chip ${level === 'EASY' ? 'chip-active' : ''}`} onClick={() => resetMatch('EASY', mode)}>
                  Easy 5×5
                </button>
                <button className={`chip ${level === 'MEDIUM' ? 'chip-active' : ''}`} onClick={() => resetMatch('MEDIUM', mode)}>
                  Medium 5×5
                </button>
                <button className={`chip ${level === 'HARD' ? 'chip-active' : ''}`} onClick={() => resetMatch('HARD', mode)}>
                  Hard 9×9
                </button>
              </div>
              {level === 'HARD' && (
                <div className="row">
                  <button className={`chip ${finish === 'GOLD' ? 'chip-active' : ''}`} onClick={() => setFinish('GOLD')}>
                    Gold Board
                  </button>
                  <button className={`chip ${finish === 'SILVER' ? 'chip-active' : ''}`} onClick={() => setFinish('SILVER')}>
                    Silver Board
                  </button>
                </div>
              )}
              <div className="row">
                {(['TWO_PLAYERS', 'THREE_PLAYERS', 'FOUR_PLAYERS', 'TWO_TEAMS'] as MatchMode[]).map((m) => (
                  <button
                    key={m}
                    className={`chip ${mode === m ? 'chip-active' : ''}`}
                    onClick={() => resetMatch(level, m)}
                    disabled={isOnlineMatch}
                  >
                    {formatModeShort(m)}
                  </button>
                ))}
              </div>
              {!isOnlineMatch && (
                <div className="row">
                  <button className={`chip ${vsBot ? 'chip-active' : ''}`} onClick={() => setVsBot((v) => !v)}>
                    {vsBot ? 'Vs Fair Bot: ON' : 'Local Pass & Play'}
                  </button>
                  <button className={`chip ${bonusOnSpecial ? 'chip-active' : ''}`} onClick={() => setBonusOnSpecial((v) => !v)}>
                    Bonus Rolls: {bonusOnSpecial ? 'ON' : 'OFF'}
                  </button>
                  <button className={`chip ${soundEnabled ? 'chip-active' : ''}`} onClick={() => setSoundEnabled((v) => !v)}>
                    Sound: {soundEnabled ? 'ON' : 'OFF'}
                  </button>
                </div>
              )}
              <div className="row">
                {(['COWRIE_SHELLS', 'TAMARIND_SEEDS', 'RANDOM_SHUFFLE'] as DiceMode[]).map((dm) => (
                  <button key={dm} className={`chip ${diceMode === dm ? 'chip-active' : ''}`} onClick={() => setDiceMode(dm)}>
                    {dm === 'COWRIE_SHELLS' ? 'Shells' : dm === 'TAMARIND_SEEDS' ? 'Seeds' : 'Shuffle'}
                  </button>
                ))}
              </div>
              <div className="row">
                {(['LACQUERED_CROWN', 'ROYAL_LOTUS', 'SHIELD_CREST', 'MECHA_CAR'] as CoinStyle[]).map((cs) => (
                  <button
                    key={cs}
                    title={formatCoinStyleLabel(cs)}
                    className={`chip ${coinStyle === cs ? 'chip-active' : ''}`}
                    onClick={() => setCoinStyle(cs)}
                  >
                    {COIN_GLYPHS[cs]} {formatCoinStyleLabel(cs)}
                  </button>
                ))}
              </div>
              <div className="strike-fx-box">
                <div className="card-header-row" style={{ marginBottom: 6 }}>
                  <span className="muted-xs" style={{ fontWeight: 700, color: 'var(--gold-bright)' }}>
                    3D Movie Strike FX
                  </span>
                  <div className="row-inline">
                    <button
                      type="button"
                      className={`chip chip-sm ${cinemaFxEnabled ? 'chip-active' : ''}`}
                      onClick={() => setCinemaFxEnabled((v) => !v)}
                    >
                      FX: {cinemaFxEnabled ? 'ON' : 'OFF'}
                    </button>
                    <button
                      type="button"
                      className="chip chip-sm chip-friend"
                      onClick={() => setArmoryOpen(true)}
                    >
                      Inspect 3D
                    </button>
                  </div>
                </div>
                <div className="row">
                  <button
                    type="button"
                    className={`chip chip-sm ${captureWeapon === 'RANDOM' ? 'chip-active' : ''}`}
                    onClick={() => setCaptureWeapon('RANDOM')}
                  >
                    🎲 Random
                  </button>
                  {ALL_WEAPONS.map((w) => (
                    <button
                      key={w.id}
                      type="button"
                      className={`chip chip-sm ${captureWeapon === w.id ? 'chip-active' : ''}`}
                      onClick={() => setCaptureWeapon(w.id)}
                    >
                      {w.icon} {w.shortLabel}
                    </button>
                  ))}
                </div>
              </div>
            </div>

            <div className="card">
              <div className="card-header-row">
                <h2>{labelFor(currentTurn)}</h2>
                <span className="turn-pill">Turn {turnCounter}</span>
              </div>
              <p className="status-text">{status}</p>
              {facesUp.length > 0 && (
                <div className="shells-row">
                  {facesUp.map((up, i) => (
                    <span
                      key={i}
                      className={`shell ${lastTool === 'TAMARIND_SEEDS' ? 'shell-seed' : ''} ${up ? 'shell-up' : 'shell-down'}`}
                    >
                      {up ? (lastTool === 'TAMARIND_SEEDS' ? '◐' : '●') : '○'}
                    </span>
                  ))}
                </div>
              )}
              {rollChoices.length > 1 ? (
                <div className="row">
                  {rollChoices.map((choice) => (
                    <button key={choice} className="btn btn-gold" onClick={() => void handleSelectScore(choice)}>
                      Use {choice}{choice === 11 ? ' (+Bonus)' : ''}
                    </button>
                  ))}
                </div>
              ) : (
                <button
                  className="btn btn-gold btn-full"
                  onClick={handleRoll}
                  disabled={pendingScore !== null || Boolean(winner) || !isMyOnlineTurn}
                >
                  {winner
                    ? `${labelFor(winner)} Wins!`
                    : !isMyOnlineTurn
                      ? `Waiting for ${labelFor(currentTurn)}...`
                      : `Roll ${level === 'HARD' ? 8 : 4} ${diceMode === 'TAMARIND_SEEDS' ? 'Seeds' : diceMode === 'RANDOM_SHUFFLE' ? 'Dice' : 'Shells'}`}
                </button>
              )}
              {!isOnlineMatch && (
                <button className="btn btn-outline btn-full" onClick={() => resetMatch(level, mode)}>
                  New Match
                </button>
              )}
            </div>

            <div className="card">
              <h2>Scoreboard</h2>
              <ul className="score-list">
                {players.map((pl) => {
                  const homeGoal = pieces.filter((p) => p.owner === pl && p.pathIndex === goalIdx).length;
                  const unlocked = innerUnlocked.has(pl);
                  const seatUid = activeOnlineMatch?.seatUids?.[pl];
                  const canAddFriend =
                    isOnlineMatch &&
                    activeOnlineMatch?.status === 'ACTIVE' &&
                    user &&
                    seatUid &&
                    seatUid !== user.uid &&
                    !friendUidSet.has(seatUid);
                  const requestSent = Boolean(seatUid && outgoingRequestUids.has(seatUid));
                  return (
                    <li key={pl} className={currentTurn === pl ? 'active-row' : ''}>
                      <span className="dot" style={{ backgroundColor: PLAYER_COLORS[pl] }} />
                      <span>{labelFor(pl)}</span>
                      {canAddFriend && seatUid && (
                        <button
                          type="button"
                          className="chip chip-friend"
                          disabled={requestSent}
                          title={requestSent ? 'Friend request sent' : `Add ${labelFor(pl)} as friend`}
                          onClick={() => void handleAddFriendInMatch(seatUid, labelFor(pl))}
                        >
                          {requestSent ? 'Sent' : '+ Add'}
                        </button>
                      )}
                      <span className="score-meta">
                        <span className={`unlock-pill ${unlocked ? 'unlock-yes' : 'unlock-no'}`}>
                          {unlocked ? 'Inner ✓' : 'Outer'}
                        </span>
                        {homeGoal}/{pawnsPerPlayer}
                      </span>
                    </li>
                  );
                })}
              </ul>
              {mode === 'TWO_TEAMS' && (
                <div className="team-totals">
                  <span>
                    {team1Name}:{' '}
                    {pieces.filter((p) => (p.owner === 'ONE' || p.owner === 'TWO') && p.pathIndex === goalIdx).length}/{pawnsPerPlayer * 2}
                  </span>
                  <span>
                    {team2Name}:{' '}
                    {pieces.filter((p) => (p.owner === 'THREE' || p.owner === 'FOUR') && p.pathIndex === goalIdx).length}/{pawnsPerPlayer * 2}
                  </span>
                </div>
              )}
            </div>

            <div className="card">
              <h2>Turn History</h2>
              {history.length === 0 ? (
                <p className="muted-sm">No moves yet. Roll to start the match.</p>
              ) : (
                <ul className="history-list">
                  {history.slice(0, 8).map((h) => (
                    <li key={h.id}>
                      <span className="dot" style={{ backgroundColor: PLAYER_COLORS[h.player] }} />
                      <span className="hist-text">
                        <strong>{labelFor(h.player)}</strong> ({h.score}): {h.summary}
                      </span>
                    </li>
                  ))}
                </ul>
              )}
            </div>
          </aside>
        </main>
      )}

      {activeTab === 'ONLINE' && (
        <div className="stack-gap">
          <OnlineStatusBanner configured={firebaseReady} onPlayLocal={() => setActiveTab('PLAY')} />

          {firebaseReady && (
            <div className="two-col-cards">
              <div className="card">
                <h2>Create or Join Match</h2>
                {!user ? (
                  <div>
                    <p className="muted-sm">Sign in with your Google account to create rooms, invite friends, or play cross-platform with Android and Windows PC.</p>
                    <button className="btn btn-gold" onClick={handleSignIn} disabled={authBusy}>
                      {authBusy ? 'Signing in…' : 'Sign in with Google'}
                    </button>
                  </div>
                ) : (
                  <div className="stack-gap-sm">
                    <p className="muted-sm">
                      Uses your selected settings: <strong>{formatLevelLabel(level)}</strong> · <strong>{formatModeLabel(mode)}</strong> · <strong>{formatDiceLabel(diceMode)}</strong>
                    </p>
                    <div className="row">
                      <button className="btn btn-gold" disabled={lobbyBusy} onClick={() => void handleCreateRoom(true)}>
                        Create Public Room
                      </button>
                      <button className="btn btn-outline" disabled={lobbyBusy} onClick={() => void handleCreateRoom(false)}>
                        Create Private Room
                      </button>
                    </div>
                    <div className="join-row">
                      <input
                        maxLength={8}
                        value={joinCodeInput}
                        onChange={(e) => setJoinCodeInput(e.target.value.toUpperCase())}
                        placeholder="INVITE CODE"
                      />
                      <button className="btn btn-gold" disabled={lobbyBusy || !joinCodeInput.trim()} onClick={() => void handleJoinByCode()}>
                        Join by Code
                      </button>
                    </div>
                    {lobbyError && <p className="inline-error">{lobbyError}</p>}
                  </div>
                )}
              </div>

              <div className="card">
                <h2>Open &amp; Active Rooms</h2>
                {!user ? (
                  <p className="muted-sm">Sign in to browse open multiplayer rooms.</p>
                ) : openRooms.length === 0 ? (
                  <p className="muted-sm">No open rooms right now. Create one and share the invite code!</p>
                ) : (
                  <ul className="score-list">
                    {openRooms.map((r) => (
                      <li key={r.id}>
                        <div>
                          <strong>{r.inviteCode}</strong> · {formatLevelLabel(r.gameLevel)} · {r.memberUids.length}/{r.maxPlayers}
                          <div className="muted-xs">
                            {r.status === 'WAITING' ? 'Waiting' : 'In Progress'} · Host: {r.seatNames?.ONE || 'Player'}
                          </div>
                        </div>
                        <button
                          className="btn btn-gold btn-sm score-meta"
                          onClick={() => void handleJoinById(r.id)}
                        >
                          {r.memberUids.includes(user.uid) ? 'Resume' : 'Join'}
                        </button>
                      </li>
                    ))}
                  </ul>
                )}
              </div>
            </div>
          )}

          <LeaderboardCard
            rows={leaderboard}
            configured={firebaseReady}
            signedIn={Boolean(user)}
            currentUid={user?.uid}
            currentUserName={displayNameForUser}
          />
        </div>
      )}

      {activeTab === 'ACCOUNT' && (
        <div className="stack-gap">
          <div className="two-col-cards">
            <div className="card">
              <h2>{user ? 'Synced Account' : 'Local Profile'}</h2>
              {user ? (
                <div className="stack-gap-sm">
                  <div className="profile-header">
                    <span className="avatar-lg">{displayNameForUser.slice(0, 1).toUpperCase()}</span>
                    <div>
                      <strong>{displayNameForUser}</strong>
                      <div className="muted-sm">{user.email}</div>
                      <div className="muted-xs">Single-device lock active on {formatPlatformLabel(platform)}</div>
                    </div>
                  </div>
                  <button className="btn btn-outline" onClick={handleSignOut}>
                    Sign Out
                  </button>
                </div>
              ) : (
                <div className="stack-gap-sm">
                  <div className="profile-header">
                    <span className="avatar-lg">{localProfile.displayName.slice(0, 1).toUpperCase()}</span>
                    <label style={{ flex: 1 }}>
                      <span>Player Display Name</span>
                      <input
                        maxLength={24}
                        value={localProfile.displayName}
                        onChange={(e) => setLocalProfile((p) => ({ ...p, displayName: e.target.value }))}
                      />
                    </label>
                  </div>
                  <div className="stats-row">
                    <div className="stat-box"><strong>{localProfile.gamesPlayed}</strong><span>Games</span></div>
                    <div className="stat-box"><strong>{localProfile.gamesWon}</strong><span>Wins</span></div>
                    <div className="stat-box"><strong>{localProfile.totalCaptures}</strong><span>Captures</span></div>
                  </div>
                  <p className="muted-sm">
                    {firebaseReady
                      ? 'Saved locally on this device. Sign in with Google to sync stats across Android, Web, and Windows PC.'
                      : 'Your local games, wins, and captures are saved right on this device.'}
                  </p>
                  {firebaseReady && (
                    <button className="btn btn-gold" onClick={handleSignIn} disabled={authBusy}>
                      {authBusy ? 'Signing in…' : 'Sign in with Google'}
                    </button>
                  )}
                </div>
              )}
            </div>

            <div className="card">
              <h2>Subscription &amp; PRO Status</h2>
              <p className="pro-status-title">
                {effectiveProActive ? 'PRO Active' : 'Free Plan'}
              </p>
              <p className="muted-sm">
                {launchPromoActive
                  ? 'Enjoy 1 Month Free PRO for everyone as our Launching & New Year Offer (through January 31, 2027). No payment card required and no auto-renewal.'
                  : remotePremiumActive
                    ? 'Your Google Play PRO subscription is synced to this account.'
                    : 'Upgrade in the Android app to unlock PRO features across all devices.'}
              </p>
              {WINDOWS_DOWNLOAD_URL && platform === 'WEB' && (
                <a className="btn btn-outline btn-full" href={WINDOWS_DOWNLOAD_URL} target="_blank" rel="noreferrer">
                  Download Windows Desktop (.exe)
                </a>
              )}
            </div>
          </div>

          <FriendsAndAnnouncements
            friends={friends}
            incomingRequests={incomingRequests}
            announcements={announcements}
            signedIn={Boolean(user)}
            onRespondRequest={(req, accept) => void handleRespondFriendRequest(req, accept)}
          />
        </div>
      )}

      {activeTab === 'RULES' && (
        <RulesAndSetupTab
          playerNames={playerNames}
          team1Name={team1Name}
          team2Name={team2Name}
          onChangePlayerName={(id, name) => setPlayerNames((prev) => ({ ...prev, [id]: name }))}
          onChangeTeamName={(team, name) => (team === 1 ? setTeam1Name(name) : setTeam2Name(name))}
          onResetNames={() => {
            setPlayerNames({ ...PLAYER_DEFAULT_NAMES });
            setTeam1Name('Team Surya');
            setTeam2Name('Team Chandra');
          }}
        />
      )}

      {chatOpen && isOnlineMatch && user && myOnlineSeat && (
        <MatchChatPanel
          messages={chatMessages}
          myUid={user.uid}
          proActive={effectiveProActive}
          sending={chatSending}
          onSend={handleSendChat}
          onClose={() => setChatOpen(false)}
        />
      )}

      {winner && !victoryDismissed && (
        <VictoryModal
          winnerId={winner}
          winnerName={
            activeOnlineMatch?.winnerName ||
            (mode === 'TWO_TEAMS'
              ? winner === 'ONE' || winner === 'TWO'
                ? team1Name
                : team2Name
              : labelFor(winner))
          }
          isOnline={isOnlineMatch}
          onPlayAgain={() => resetMatch(level, mode)}
          onBackToLobby={() => {
            setVictoryDismissed(true);
            void handleConfirmLeaveRoom();
            setActiveTab('ONLINE');
          }}
          onClose={() => setVictoryDismissed(true)}
        />
      )}

      {leaveConfirmOpen && activeOnlineMatch && (
        <LeaveRoomModal
          inviteCode={activeOnlineMatch.inviteCode}
          onConfirm={() => void handleConfirmLeaveRoom()}
          onCancel={() => setLeaveConfirmOpen(false)}
        />
      )}

      {pendingTakeover && (
        <TakeoverModal
          deviceName={pendingTakeover.deviceName}
          platform={pendingTakeover.platform}
          onCancel={() => void handleCancelTakeover()}
          onConfirm={() => void handleConfirmTakeover()}
        />
      )}

      {forcedLogoutMessage && (
        <ForcedLogoutModal
          message={forcedLogoutMessage}
          onDismiss={() => setForcedLogoutMessage(null)}
        />
      )}

      {armoryOpen && (
        <Armory3DModal
          selectedWeapon={captureWeapon}
          onSelectWeapon={(w) => {
            setCaptureWeapon(w);
            showToast(w === 'RANDOM' ? 'Random Heroic Strikes equipped!' : `Equipped ${ALL_WEAPONS.find((x) => x.id === w)?.label || w}!`);
          }}
          onPreviewStrike={(weaponId) => {
            setArmoryOpen(false);
            window.setTimeout(() => {
              triggerCaptureCinema('ONE', 'TWO', -0.78, 0.48, 0.12, -0.08, 1, weaponId);
            }, 90);
          }}
          onClose={() => setArmoryOpen(false)}
        />
      )}

      <CaptureCinema3D
        event={cinemaEvent}
        onComplete={(completedId) => {
          setCinemaEvent((cur) => (cur?.id === completedId ? null : cur));
        }}
      />
    </div>
  );
}
