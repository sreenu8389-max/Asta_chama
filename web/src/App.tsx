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
  isFirebaseConfigured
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
  computeLegalMoves,
  coordKey,
  createInitialPieces,
  EASY_SAFE_KEYS,
  goalIndexFor,
  gridSizeFor,
  HARD_SAFE_KEYS,
  isBonusScore,
  juvvaPointFor,
  pathFor,
  PLAYER_COLORS,
  PLAYER_LABELS,
  rollDice,
  type Coord,
  type GameLevel,
  type HardBoardFinish,
  type LegalMove,
  type MatchMode,
  type Piece,
  type PlayerId
} from './game/hardEngine';

interface PendingTakeover {
  deviceName: string;
  platform: string;
  user: User;
}

const WINDOWS_DOWNLOAD_URL =
  import.meta.env.VITE_WINDOWS_EXE_DOWNLOAD_URL || '';

const AUTO_ZOOM_KEY = 'asta_chamma_auto_zoom';

export function App() {
  const platform = useMemo(() => detectClientPlatform(), []);
  const sessionIdRef = useRef<string>(getOrCreateDeviceSessionId());
  const sessionClaimedRef = useRef<boolean>(false);
  const unsubSessionRef = useRef<(() => void) | null>(null);

  const [user, setUser] = useState<User | null>(null);
  const [authBusy, setAuthBusy] = useState(false);
  const [authError, setAuthError] = useState<string | null>(null);
  const [pendingTakeover, setPendingTakeover] = useState<PendingTakeover | null>(null);
  const [forcedLogoutMessage, setForcedLogoutMessage] = useState<string | null>(null);
  const [premiumActive, setPremiumActive] = useState<boolean>(false);

  // Game state
  const [level, setLevel] = useState<GameLevel>('HARD');
  const [finish, setFinish] = useState<HardBoardFinish>('GOLD');
  const [mode, setMode] = useState<MatchMode>('TWO_PLAYERS');
  const [pieces, setPieces] = useState<Piece[]>(() => createInitialPieces('TWO_PLAYERS', 'HARD'));
  const [currentTurn, setCurrentTurn] = useState<PlayerId>('ONE');
  const [innerUnlocked, setInnerUnlocked] = useState<Set<PlayerId>>(new Set());
  const [facesUp, setFacesUp] = useState<boolean[]>([]);
  const [rollChoices, setRollChoices] = useState<number[]>([]);
  const [pendingScore, setPendingScore] = useState<number | null>(null);
  const [hadBonusKill, setHadBonusKill] = useState(false);
  const [status, setStatus] = useState<string>('Roll 8 shells to begin — Direct Home start!');
  const [winner, setWinner] = useState<PlayerId | null>(null);
  const [autoZoom, setAutoZoom] = useState<boolean>(() => {
    try {
      const saved = localStorage.getItem(AUTO_ZOOM_KEY);
      return saved === null ? true : saved === 'true';
    } catch {
      return true;
    }
  });

  // Zoom / Pan state
  const [zoom, setZoom] = useState(1);
  const [pan, setPan] = useState({ x: 0, y: 0 });
  const dragRef = useRef<{ active: boolean; x: number; y: number; startX: number; startY: number }>({
    active: false,
    x: 0,
    y: 0,
    startX: 0,
    startY: 0
  });
  const autoZoomTimerRef = useRef<number | null>(null);

  const queryCode = useMemo(() => {
    if (typeof window === 'undefined') return '';
    return new URLSearchParams(window.location.search).get('code') || '';
  }, []);

  const players = useMemo(() => activePlayersFor(mode), [mode]);
  const gridSize = gridSizeFor(level);
  const goalIdx = goalIndexFor(level);
  const safeKeys = level === 'HARD' ? HARD_SAFE_KEYS : EASY_SAFE_KEYS;

  const legalMoves: LegalMove[] = useMemo(() => {
    if (pendingScore === null || winner) return [];
    return computeLegalMoves(pieces, currentTurn, pendingScore, level, mode, innerUnlocked);
  }, [pieces, currentTurn, pendingScore, level, mode, innerUnlocked, winner]);

  const legalTargetKeys = useMemo(
    () => new Set(legalMoves.map((m) => coordKey(m.targetCoord))),
    [legalMoves]
  );

  const legalPieceIds = useMemo(() => {
    const ids = new Set<string>();
    for (const m of legalMoves) for (const id of m.movingIds) ids.add(id);
    return ids;
  }, [legalMoves]);

  const startSessionListener = useCallback((uid: string) => {
    unsubSessionRef.current?.();
    unsubSessionRef.current = observeActiveSession(uid, (remote) => {
      if (!sessionClaimedRef.current || !remote) return;
      setPremiumActive(Boolean(remote.premiumActive));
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
        setPremiumActive(Boolean(existing?.premiumActive));
        startSessionListener(firebaseUser.uid);
      } catch (err) {
        setAuthError(err instanceof Error ? err.message : 'Unable to verify active device session.');
      }
    },
    [startSessionListener]
  );

  useEffect(() => {
    if (!auth) return;
    const unsub = onAuthStateChanged(auth, (firebaseUser) => {
      setUser(firebaseUser);
      if (firebaseUser) {
        void verifyOrClaimSession(firebaseUser);
      } else {
        unsubSessionRef.current?.();
        sessionClaimedRef.current = false;
        setPremiumActive(false);
        setPendingTakeover(null);
      }
    });
    return () => {
      unsub();
      unsubSessionRef.current?.();
    };
  }, [verifyOrClaimSession]);

  const handleSignIn = async () => {
    if (!auth) {
      setAuthError('Firebase environment secrets are not configured for this build yet.');
      return;
    }
    setAuthBusy(true);
    setAuthError(null);
    try {
      await signInWithPopup(auth, googleProvider);
    } catch (err) {
      setAuthError(err instanceof Error ? err.message : 'Sign-in cancelled or failed.');
    } finally {
      setAuthBusy(false);
    }
  };

  const handleSignOut = async () => {
    unsubSessionRef.current?.();
    if (user && sessionClaimedRef.current) {
      await clearActiveSessionIfMatches(user.uid, sessionIdRef.current);
      sessionClaimedRef.current = false;
    }
    if (auth) await signOut(auth);
  };

  const handleConfirmTakeover = async () => {
    if (!pendingTakeover) return;
    const targetUser = pendingTakeover.user;
    setPendingTakeover(null);
    await claimActiveSession(targetUser.uid, sessionIdRef.current);
    sessionClaimedRef.current = true;
    startSessionListener(targetUser.uid);
  };

  const handleCancelTakeover = async () => {
    setPendingTakeover(null);
    if (auth) await signOut(auth);
  };

  const toggleAutoZoom = () => {
    const next = !autoZoom;
    setAutoZoom(next);
    try {
      localStorage.setItem(AUTO_ZOOM_KEY, String(next));
    } catch {
      // ignore storage errors
    }
  };

  const resetZoom = useCallback(() => {
    setZoom(1);
    setPan({ x: 0, y: 0 });
  }, []);

  const triggerAutoZoomToCell = useCallback(
    (coord: Coord) => {
      if (!autoZoom) return;
      const fracX = (coord.c + 0.5) / gridSize;
      const fracY = (coord.r + 0.5) / gridSize;
      const targetScale = level === 'HARD' ? 1.75 : 1.45;
      const offsetX = (0.5 - fracX) * 420 * targetScale;
      const offsetY = (0.5 - fracY) * 420 * targetScale;
      setZoom(targetScale);
      setPan({ x: offsetX, y: offsetY });
      if (autoZoomTimerRef.current) window.clearTimeout(autoZoomTimerRef.current);
      autoZoomTimerRef.current = window.setTimeout(() => {
        setZoom(1);
        setPan({ x: 0, y: 0 });
      }, 950);
    },
    [autoZoom, gridSize, level]
  );

  const resetMatch = (nextLevel = level, nextMode = mode) => {
    setLevel(nextLevel);
    setMode(nextMode);
    setPieces(createInitialPieces(nextMode, nextLevel));
    setCurrentTurn('ONE');
    setInnerUnlocked(new Set());
    setFacesUp([]);
    setRollChoices([]);
    setPendingScore(null);
    setHadBonusKill(false);
    setWinner(null);
    resetZoom();
    setStatus(
      nextLevel === 'HARD'
        ? `${PLAYER_LABELS.ONE} — Roll 8 shells (Direct Home · 4/6/8/11/16 bonus · 7 no kill)`
        : `${PLAYER_LABELS.ONE} — Roll 4 shells to move`
    );
  };

  const advanceTurn = (from: PlayerId) => {
    const idx = players.indexOf(from);
    const next = players[(idx + 1) % players.length];
    setCurrentTurn(next);
    setPendingScore(null);
    setRollChoices([]);
    setHadBonusKill(false);
    setStatus(`${PLAYER_LABELS[next]}'s turn — Roll ${level === 'HARD' ? 8 : 4} shells`);
  };

  const handleSelectScore = (score: number, fromKillBonus = hadBonusKill) => {
    setRollChoices([]);
    if (level === 'HARD' && score === 7 && fromKillBonus) {
      setHadBonusKill(false);
      setStatus(`Score 7 rolled on bonus turn! Pending kill & bonus cancelled — move a coin safely.`);
    } else {
      setStatus(`${PLAYER_LABELS[currentTurn]} rolled ${score}. Select a highlighted pawn.`);
    }
    const moves = computeLegalMoves(pieces, currentTurn, score, level, mode, innerUnlocked);
    if (moves.length === 0) {
      if (isBonusScore(score, level) && !(level === 'HARD' && score === 7)) {
        setPendingScore(null);
        setStatus(`No legal move for ${score}, bonus roll kept — roll again!`);
      } else {
        setTimeout(() => advanceTurn(currentTurn), 600);
      }
      return;
    }
    setPendingScore(score);
  };

  const handleRoll = () => {
    if (winner || pendingScore !== null || rollChoices.length > 0) return;
    const result = rollDice(level);
    setFacesUp(result.facesUp);
    if (result.choices.length > 1) {
      setRollChoices(result.choices);
      setStatus(`1 shell up! Choose ${result.choices.join(' or ')} (11 grants a bonus roll).`);
    } else {
      handleSelectScore(result.rawScore);
    }
  };

  const handleMove = (move: LegalMove) => {
    if (pendingScore === null || winner) return;
    const usedScore = pendingScore;
    const { nextPieces, formedJuvva } = applyMove(pieces, move, currentTurn, level);
    setPieces(nextPieces);
    setPendingScore(null);
    triggerAutoZoomToCell(move.targetCoord);

    const killed = move.capturesIds.length > 0;
    const nextUnlocked = new Set(innerUnlocked);
    if (killed) nextUnlocked.add(currentTurn);
    setInnerUnlocked(nextUnlocked);

    const myFinished = nextPieces.filter((p) => p.owner === currentTurn && p.pathIndex === goalIdx).length;
    const required = level === 'HARD' ? 8 : 4;
    if (myFinished >= required) {
      setWinner(currentTurn);
      setStatus(`${PLAYER_LABELS[currentTurn]} wins!`);
      return;
    }

    const getsBonus = isBonusScore(usedScore, level) || killed;
    if (formedJuvva) {
      setStatus(
        `${PLAYER_LABELS[currentTurn]} formed ${formedJuvva === 'BIG' ? 'Big Juvva (×4)' : 'Chinna Juvva (×2)'}!`
      );
    }
    if (getsBonus) {
      setHadBonusKill(killed);
      setStatus(
        `${PLAYER_LABELS[currentTurn]} earned a bonus roll${killed ? ' (Capture!)' : ''}! Roll again.`
      );
    } else {
      advanceTurn(currentTurn);
    }
  };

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

  const boardImageUrl =
    level === 'HARD'
      ? finish === 'GOLD'
        ? './assets/board_hard_gold.jpg'
        : './assets/board_hard_silver.jpg'
      : './assets/medium_board_wood.jpg';

  const onBoardWheel = (e: React.WheelEvent<HTMLDivElement>) => {
    e.preventDefault();
    const delta = e.deltaY < 0 ? 0.18 : -0.18;
    setZoom((z) => {
      const next = Math.min(2.5, Math.max(1, Number((z + delta).toFixed(2))));
      if (next === 1) setPan({ x: 0, y: 0 });
      return next;
    });
  };

  const onPointerDown = (e: React.PointerEvent<HTMLDivElement>) => {
    if (zoom <= 1.02) return;
    dragRef.current = {
      active: true,
      x: e.clientX,
      y: e.clientY,
      startX: pan.x,
      startY: pan.y
    };
  };

  const onPointerMove = (e: React.PointerEvent<HTMLDivElement>) => {
    if (!dragRef.current.active) return;
    const maxOffset = (zoom - 1) * 260;
    const nx = Math.max(-maxOffset, Math.min(maxOffset, dragRef.current.startX + (e.clientX - dragRef.current.x)));
    const ny = Math.max(-maxOffset, Math.min(maxOffset, dragRef.current.startY + (e.clientY - dragRef.current.y)));
    setPan({ x: nx, y: ny });
  };

  const onPointerUp = () => {
    dragRef.current.active = false;
  };

  return (
    <div className="app-shell">
      <header className="topbar">
        <div className="brand">
          <span className="brand-badge">{platform === 'WINDOWS' ? 'WIN' : 'WEB'}</span>
          <div>
            <h1>Asta Chamma</h1>
            <p className="subtitle">123pdfworld.com • Shared Account &amp; Single-Device Sync</p>
          </div>
        </div>
        <div className="auth-controls">
          {premiumActive && <span className="pro-pill">PRO</span>}
          {WINDOWS_DOWNLOAD_URL && platform === 'WEB' && (
            <a className="btn btn-outline" href={WINDOWS_DOWNLOAD_URL} target="_blank" rel="noreferrer">
              Download .exe
            </a>
          )}
          {user ? (
            <>
              <span className="user-label">{user.displayName || user.email}</span>
              <button className="btn btn-outline" onClick={handleSignOut}>
                Sign Out
              </button>
            </>
          ) : (
            <button className="btn btn-gold" onClick={handleSignIn} disabled={authBusy}>
              {authBusy ? 'Signing in…' : isFirebaseConfigured ? 'Sign in with Google' : 'Play Offline'}
            </button>
          )}
        </div>
      </header>

      {authError && <div className="banner banner-error">{authError}</div>}
      {queryCode && (
        <div className="banner banner-info">
          Match invite code detected: <strong>{queryCode}</strong>. Sign in with the same Google account to sync online rooms.
        </div>
      )}

      <main className="layout">
        <section className="board-panel">
          <div className="zoom-toolbar">
            <button
              className={`chip ${autoZoom ? 'chip-active' : ''}`}
              onClick={toggleAutoZoom}
            >
              Auto-Zoom: {autoZoom ? 'ON' : 'OFF'}
            </button>
            <button className="chip" onClick={() => setZoom((z) => Math.min(2.5, Number((z + 0.3).toFixed(2))))}>
              Zoom +
            </button>
            <button className="chip" onClick={() => setZoom((z) => Math.max(1, Number((z - 0.3).toFixed(2))))}>
              Zoom −
            </button>
            <button className="chip" onClick={resetZoom}>
              Reset ({zoom.toFixed(1)}×)
            </button>
          </div>

          <div
            className="board-viewport"
            onWheel={onBoardWheel}
            onPointerDown={onPointerDown}
            onPointerMove={onPointerMove}
            onPointerUp={onPointerUp}
            onPointerLeave={onPointerUp}
            onDoubleClick={resetZoom}
          >
            <div
              className={`board-frame ${level === 'HARD' ? `board-${finish.toLowerCase()}` : 'board-easy'}`}
              style={{
                transform: `translate(${pan.x}px, ${pan.y}px) scale(${zoom})`,
                backgroundImage: `url(${boardImageUrl})`
              }}
            >
              <div
                className="board-grid"
                style={{
                  gridTemplateColumns: `repeat(${gridSize}, 1fr)`,
                  gridTemplateRows: `repeat(${gridSize}, 1fr)`
                }}
              >
                {Array.from({ length: gridSize * gridSize }).map((_, idx) => {
                  const r = Math.floor(idx / gridSize);
                  const c = idx % gridSize;
                  const key = `${r},${c}`;
                  const isSafe = safeKeys.has(key);
                  const isGoal = r === Math.floor(gridSize / 2) && c === Math.floor(gridSize / 2);
                  const isZuvva = juvvaPointKeys.has(key);
                  const isTarget = legalTargetKeys.has(key);
                  const cellPieces = piecesByCoord.get(key) ?? [];

                  return (
                    <div
                      key={key}
                      className={`cell ${isSafe ? 'cell-safe' : ''} ${isGoal ? 'cell-goal' : ''} ${isTarget ? 'cell-target' : ''}`}
                      onClick={() => {
                        const move = legalMoves.find((m) => coordKey(m.targetCoord) === key);
                        if (move) handleMove(move);
                      }}
                    >
                      {isZuvva && <span className="z-mark">Z</span>}
                      {isGoal && <span className="goal-mark">★</span>}
                      <div className="piece-stack">
                        {cellPieces.map((p) => {
                          const canMove = legalPieceIds.has(p.id);
                          return (
                            <button
                              key={p.id}
                              type="button"
                              title={`${PLAYER_LABELS[p.owner]} ${p.juvvaRank !== 'NONE' ? p.juvvaRank : ''}`}
                              className={`pawn ${canMove ? 'pawn-movable' : ''} ${p.juvvaRank === 'BIG' ? 'pawn-big' : p.juvvaRank === 'SMALL' ? 'pawn-small' : ''}`}
                              style={{ backgroundColor: PLAYER_COLORS[p.owner] }}
                              onClick={(ev) => {
                                ev.stopPropagation();
                                const move = legalMoves.find((m) => m.movingIds.includes(p.id));
                                if (move) handleMove(move);
                              }}
                            >
                              {p.juvvaRank === 'BIG' ? 'J4' : p.juvvaRank === 'SMALL' ? 'J2' : ''}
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
          <p className="hint">Scroll to zoom up to 2.5×, drag to pan when zoomed, double-click to reset.</p>
        </section>

        <aside className="side-panel">
          <div className="card">
            <h2>Game Controls</h2>
            <div className="row">
              <button
                className={`chip ${level === 'EASY' ? 'chip-active' : ''}`}
                onClick={() => resetMatch('EASY', mode)}
              >
                Easy 5×5
              </button>
              <button
                className={`chip ${level === 'HARD' ? 'chip-active' : ''}`}
                onClick={() => resetMatch('HARD', mode)}
              >
                Hard 9×9 PRO
              </button>
            </div>
            {level === 'HARD' && (
              <div className="row">
                <button
                  className={`chip ${finish === 'GOLD' ? 'chip-active' : ''}`}
                  onClick={() => setFinish('GOLD')}
                >
                  Gold Board
                </button>
                <button
                  className={`chip ${finish === 'SILVER' ? 'chip-active' : ''}`}
                  onClick={() => setFinish('SILVER')}
                >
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
                >
                  {m === 'TWO_PLAYERS' ? '2P' : m === 'THREE_PLAYERS' ? '3P' : m === 'FOUR_PLAYERS' ? '4P' : '2×2'}
                </button>
              ))}
            </div>
          </div>

          <div className="card">
            <h2>{PLAYER_LABELS[currentTurn]}</h2>
            <p className="status-text">{status}</p>
            {facesUp.length > 0 && (
              <div className="shells-row">
                {facesUp.map((up, i) => (
                  <span key={i} className={`shell ${up ? 'shell-up' : 'shell-down'}`}>
                    {up ? '●' : '○'}
                  </span>
                ))}
              </div>
            )}
            {rollChoices.length > 1 ? (
              <div className="row">
                {rollChoices.map((choice) => (
                  <button
                    key={choice}
                    className="btn btn-gold"
                    onClick={() => handleSelectScore(choice)}
                  >
                    Use {choice}{choice === 11 ? ' (+Bonus)' : ''}
                  </button>
                ))}
              </div>
            ) : (
              <button
                className="btn btn-gold btn-full"
                onClick={handleRoll}
                disabled={pendingScore !== null || Boolean(winner)}
              >
                {winner ? `${PLAYER_LABELS[winner]} Wins!` : `Roll ${level === 'HARD' ? 8 : 4} Shells`}
              </button>
            )}
            <button className="btn btn-outline btn-full" onClick={() => resetMatch(level, mode)}>
              New Match
            </button>
          </div>

          <div className="card">
            <h2>Scoreboard</h2>
            <ul className="score-list">
              {players.map((pl) => {
                const homeGoal = pieces.filter((p) => p.owner === pl && p.pathIndex === goalIdx).length;
                const unlocked = innerUnlocked.has(pl);
                return (
                  <li key={pl} className={currentTurn === pl ? 'active-row' : ''}>
                    <span className="dot" style={{ backgroundColor: PLAYER_COLORS[pl] }} />
                    <span>{PLAYER_LABELS[pl]}</span>
                    <span className="score-meta">
                      {level === 'HARD' && unlocked ? 'Inner ✓ ' : ''}
                      {homeGoal}/{level === 'HARD' ? 8 : 4}
                    </span>
                  </li>
                );
              })}
            </ul>
          </div>
        </aside>
      </main>

      {pendingTakeover && (
        <div className="modal-backdrop">
          <div className="modal">
            <h3>Log Out Other Device?</h3>
            <p>
              Your account is currently signed in on <strong>{pendingTakeover.deviceName}</strong> ({pendingTakeover.platform}).
              Only 1 active login is allowed at a time. Continue here to log out the other device?
            </p>
            <div className="row">
              <button className="btn btn-outline" onClick={handleCancelTakeover}>
                Cancel &amp; Sign Out
              </button>
              <button className="btn btn-gold" onClick={handleConfirmTakeover}>
                Log Out Other Device
              </button>
            </div>
          </div>
        </div>
      )}

      {forcedLogoutMessage && (
        <div className="modal-backdrop">
          <div className="modal">
            <h3>Signed Out</h3>
            <p>{forcedLogoutMessage}</p>
            <button className="btn btn-gold" onClick={() => setForcedLogoutMessage(null)}>
              OK
            </button>
          </div>
        </div>
      )}
    </div>
  );
}
