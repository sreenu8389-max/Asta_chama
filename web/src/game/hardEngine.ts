export type GameLevel = 'EASY' | 'MEDIUM' | 'HARD';
export type MatchMode = 'TWO_PLAYERS' | 'THREE_PLAYERS' | 'FOUR_PLAYERS' | 'TWO_TEAMS';
export type DiceMode = 'COWRIE_SHELLS' | 'TAMARIND_SEEDS' | 'RANDOM_SHUFFLE';
export type ResolvedDiceTool = 'COWRIE_SHELLS' | 'TAMARIND_SEEDS';
export type PlayerId = 'ONE' | 'TWO' | 'THREE' | 'FOUR';
export type HardBoardFinish = 'GOLD' | 'SILVER';
export type JuvvaRank = 'NONE' | 'SMALL' | 'BIG';
export type CoinStyle = 'LACQUERED_CROWN' | 'ROYAL_LOTUS' | 'SHIELD_CREST' | 'MECHA_CAR';

export interface Coord {
  r: number;
  c: number;
}

export interface Piece {
  id: string;
  owner: PlayerId;
  pathIndex: number; // 0 = Home (direct in-house start), goalIndex = center finished
  juvvaRank: JuvvaRank;
  juvvaGroupId: string | null;
}

export interface LegalMove {
  pieceId: string;
  movingIds: string[];
  targetIndex: number;
  targetCoord: Coord;
  capturesIds: string[];
  isGoal: boolean;
  juvvaRank: JuvvaRank;
}

export interface TurnHistoryItem {
  id: string;
  turn: number;
  player: PlayerId;
  tool: ResolvedDiceTool;
  score: number;
  summary: string;
}

export const HARD_RING0_SIZE = 32;
export const EASY_RING0_SIZE = 16;
export const HARD_JUVVA_POINT_INDEX = 68;
export const HARD_GOAL_INDEX = 80;
export const EASY_GOAL_INDEX = 24;

export const HARD_BONUS_SCORES = new Set([4, 6, 8, 11, 16]);
export const EASY_BONUS_SCORES = new Set([4, 8]);

// 1-Month Free PRO Launching & New Year Offer (valid through Jan 31, 2027 23:59:59 UTC)
export const NEW_YEAR_PROMO_END_MS = Date.UTC(2027, 0, 31, 23, 59, 59, 999);

export function isNewYearLaunchPromoActive(nowMs = Date.now()): boolean {
  return nowMs <= NEW_YEAR_PROMO_END_MS;
}

export const PLAYER_COLORS: Record<PlayerId, string> = {
  ONE: '#d32f2f',
  TWO: '#1565c0',
  THREE: '#2e7d32',
  FOUR: '#ef6c00'
};

export const PLAYER_DEFAULT_NAMES: Record<PlayerId, string> = {
  ONE: 'Player 1',
  TWO: 'Player 2',
  THREE: 'Player 3',
  FOUR: 'Player 4'
};

export const COIN_GLYPHS: Record<CoinStyle, string> = {
  LACQUERED_CROWN: '♛',
  ROYAL_LOTUS: '✿',
  SHIELD_CREST: '⛨',
  MECHA_CAR: '◆'
};

const EASY_P1_PATH: Coord[] = [
  { r: 4, c: 2 }, { r: 4, c: 3 }, { r: 4, c: 4 }, { r: 3, c: 4 }, { r: 2, c: 4 },
  { r: 1, c: 4 }, { r: 0, c: 4 }, { r: 0, c: 3 }, { r: 0, c: 2 }, { r: 0, c: 1 },
  { r: 0, c: 0 }, { r: 1, c: 0 }, { r: 2, c: 0 }, { r: 3, c: 0 }, { r: 4, c: 0 },
  { r: 4, c: 1 }, { r: 3, c: 1 }, { r: 2, c: 1 }, { r: 1, c: 1 }, { r: 1, c: 2 },
  { r: 1, c: 3 }, { r: 2, c: 3 }, { r: 3, c: 3 }, { r: 3, c: 2 }, { r: 2, c: 2 }
];

const HARD_P1_PATH: Coord[] = (() => {
  const list: Coord[] = [];
  // Ring 0 (0..31): bottom-center (8,4) CCW around outer border to (8,3)
  for (let c = 4; c <= 8; c++) list.push({ r: 8, c });
  for (let r = 7; r >= 0; r--) list.push({ r, c: 8 });
  for (let c = 7; c >= 0; c--) list.push({ r: 0, c });
  for (let r = 1; r <= 8; r++) list.push({ r, c: 0 });
  for (let c = 1; c <= 3; c++) list.push({ r: 8, c });
  // Diagonal jump (8,3)->(7,1), Ring 1 (32..55) CW to (7,2)
  for (let r = 7; r >= 1; r--) list.push({ r, c: 1 });
  for (let c = 2; c <= 7; c++) list.push({ r: 1, c });
  for (let r = 2; r <= 7; r++) list.push({ r, c: 7 });
  for (let c = 6; c >= 2; c--) list.push({ r: 7, c });
  // Ring 2 outer (56..68): (6,2) CW to Zuvva Point (6,6)
  for (let r = 6; r >= 2; r--) list.push({ r, c: 2 });
  for (let c = 3; c <= 6; c++) list.push({ r: 2, c });
  for (let r = 3; r <= 6; r++) list.push({ r, c: 6 });
  // Red inner path (69..79) -> Goal (4,4) [80]
  for (let c = 5; c >= 3; c--) list.push({ r: 6, c });
  for (let r = 5; r >= 3; r--) list.push({ r, c: 3 });
  for (let c = 4; c <= 5; c++) list.push({ r: 3, c });
  for (let r = 4; r <= 5; r++) list.push({ r, c: 5 });
  list.push({ r: 5, c: 4 });
  list.push({ r: 4, c: 4 });
  return list;
})();

export const EASY_SAFE_KEYS = new Set(['0,2', '2,0', '2,4', '4,2', '2,2']);
export const MEDIUM_SAFE_KEYS = new Set([
  '0,2', '2,0', '2,4', '4,2',
  '1,1', '1,3', '3,1', '3,3',
  '2,2'
]);
export const HARD_SAFE_KEYS = new Set([
  '0,0', '0,4', '0,8',
  '1,1', '1,3', '1,5', '1,7',
  '2,2', '2,6',
  '3,1', '3,4', '3,7',
  '4,0', '4,3', '4,4', '4,5', '4,8',
  '5,1', '5,4', '5,7',
  '6,2', '6,6',
  '7,1', '7,3', '7,5', '7,7',
  '8,0', '8,4', '8,8'
]);

export function safeKeysFor(level: GameLevel): Set<string> {
  if (level === 'HARD') return HARD_SAFE_KEYS;
  if (level === 'MEDIUM') return MEDIUM_SAFE_KEYS;
  return EASY_SAFE_KEYS;
}

export function coordKey(c: Coord): string {
  return `${c.r},${c.c}`;
}

export function gridSizeFor(level: GameLevel): number {
  return level === 'HARD' ? 9 : 5;
}

export function goalIndexFor(level: GameLevel): number {
  return level === 'HARD' ? HARD_GOAL_INDEX : EASY_GOAL_INDEX;
}

export function pawnsPerPlayerFor(level: GameLevel): number {
  return level === 'HARD' ? 8 : 4;
}

export function pathFor(player: PlayerId, level: GameLevel): Coord[] {
  const base = level === 'HARD' ? HARD_P1_PATH : EASY_P1_PATH;
  const max = level === 'HARD' ? 8 : 4;
  switch (player) {
    case 'ONE':
      return base;
    case 'TWO':
      return base.map(({ r, c }) => ({ r: max - r, c: max - c }));
    case 'THREE':
      return base.map(({ r, c }) => ({ r: max - c, c: r }));
    case 'FOUR':
      return base.map(({ r, c }) => ({ r: c, c: max - r }));
  }
}

export function juvvaPointFor(player: PlayerId): Coord {
  return pathFor(player, 'HARD')[HARD_JUVVA_POINT_INDEX];
}

export function activePlayersFor(mode: MatchMode): PlayerId[] {
  switch (mode) {
    case 'TWO_PLAYERS':
      return ['ONE', 'TWO'];
    case 'THREE_PLAYERS':
      return ['ONE', 'THREE', 'TWO'];
    case 'FOUR_PLAYERS':
      return ['ONE', 'THREE', 'TWO', 'FOUR'];
    case 'TWO_TEAMS':
      return ['ONE', 'TWO', 'THREE', 'FOUR'];
  }
}

export function isFriendly(a: PlayerId, b: PlayerId, mode: MatchMode): boolean {
  if (a === b) return true;
  if (mode !== 'TWO_TEAMS') return false;
  return (a === 'ONE' && b === 'TWO') || (a === 'TWO' && b === 'ONE') ||
    (a === 'THREE' && b === 'FOUR') || (a === 'FOUR' && b === 'THREE');
}

export function createInitialPieces(mode: MatchMode, level: GameLevel): Piece[] {
  const players = activePlayersFor(mode);
  const count = pawnsPerPlayerFor(level);
  const pieces: Piece[] = [];
  for (const owner of players) {
    for (let i = 0; i < count; i++) {
      pieces.push({
        id: `${owner}_${i + 1}`,
        owner,
        pathIndex: 0,
        juvvaRank: 'NONE',
        juvvaGroupId: null
      });
    }
  }
  return pieces;
}

export function resolveDiceTool(diceMode: DiceMode): ResolvedDiceTool {
  if (diceMode === 'RANDOM_SHUFFLE') {
    return Math.random() < 0.5 ? 'COWRIE_SHELLS' : 'TAMARIND_SEEDS';
  }
  return diceMode;
}

export function rollDice(
  level: GameLevel,
  diceMode: DiceMode
): { tool: ResolvedDiceTool; facesUp: boolean[]; rawScore: number; choices: number[] } {
  const tool = resolveDiceTool(diceMode);
  const diceCount = level === 'HARD' ? 8 : 4;
  const facesUp = Array.from({ length: diceCount }, () => Math.random() < 0.5);
  const up = facesUp.filter(Boolean).length;
  if (level === 'HARD') {
    const rawScore = up === 0 ? 16 : up;
    const choices = up === 1 ? [1, 11] : [rawScore];
    return { tool, facesUp, rawScore, choices };
  }
  const rawScore = up === 0 ? 8 : up;
  return { tool, facesUp, rawScore, choices: [rawScore] };
}

export function isBonusScore(score: number, level: GameLevel): boolean {
  return level === 'HARD' ? HARD_BONUS_SCORES.has(score) : EASY_BONUS_SCORES.has(score);
}

function rankStrength(r: JuvvaRank): number {
  return r === 'BIG' ? 2 : r === 'SMALL' ? 1 : 0;
}

export function computeLegalMoves(
  pieces: Piece[],
  owner: PlayerId,
  score: number,
  level: GameLevel,
  mode: MatchMode,
  innerUnlocked: Set<PlayerId>
): LegalMove[] {
  const path = pathFor(owner, level);
  const goalIdx = goalIndexFor(level);
  const safeSet = safeKeysFor(level);
  const myPieces = pieces.filter((p) => p.owner === owner && p.pathIndex < goalIdx);
  const ring0Size = level === 'HARD' ? HARD_RING0_SIZE : EASY_RING0_SIZE;
  const unlocked =
    innerUnlocked.has(owner) ||
    pieces.some((p) => p.owner === owner && p.pathIndex >= ring0Size);

  const bigPieces = myPieces.filter((p) => p.juvvaRank === 'BIG');
  const smallPieces = myPieces.filter((p) => p.juvvaRank === 'SMALL');
  const maxBigIdx = bigPieces.length ? Math.max(...bigPieces.map((p) => p.pathIndex)) : null;
  const maxSmallIdx = smallPieces.length ? Math.max(...smallPieces.map((p) => p.pathIndex)) : null;
  const hasBigFormed = pieces.some((p) => p.owner === owner && p.juvvaRank === 'BIG');
  const hasSmallFormed = pieces.some((p) => p.owner === owner && p.juvvaRank === 'SMALL');

  const moves: LegalMove[] = [];
  const seenGroups = new Set<string>();

  for (const p of myPieces) {
    if (level === 'HARD' && p.juvvaGroupId) {
      if (seenGroups.has(p.juvvaGroupId)) continue;
      seenGroups.add(p.juvvaGroupId);
    }

    const movingMembers =
      level === 'HARD' && p.juvvaGroupId
        ? myPieces.filter((m) => m.juvvaGroupId === p.juvvaGroupId)
        : [p];

    let effectiveSteps = score;
    if (level === 'HARD') {
      if (p.juvvaRank === 'BIG') {
        if (![4, 8, 12, 16].includes(score)) continue;
        effectiveSteps = score / 4;
      } else if (p.juvvaRank === 'SMALL') {
        if (![2, 4, 6, 8, 12, 16].includes(score)) continue;
        effectiveSteps = score / 2;
      }
    }

    let targetIndex = p.pathIndex + effectiveSteps;

    if (level === 'HARD') {
      // Rule 3: Without at least 1 kill, pawns keep circling outer Ring 0 (0..31)
      if (p.pathIndex < HARD_RING0_SIZE && !unlocked) {
        targetIndex = (p.pathIndex + effectiveSteps) % HARD_RING0_SIZE;
      } else if (p.juvvaRank === 'NONE' && p.pathIndex <= HARD_JUVVA_POINT_INDEX) {
        if (!hasBigFormed || !hasSmallFormed) {
          if (p.pathIndex === HARD_JUVVA_POINT_INDEX) continue;
          if (targetIndex > HARD_JUVVA_POINT_INDEX) continue;
        }
      }
    } else {
      // Easy & Medium 5x5: require at least 1 capture before entering inner ring (index >= 16)
      if (!unlocked && targetIndex >= EASY_RING0_SIZE) {
        targetIndex = (p.pathIndex + effectiveSteps) % EASY_RING0_SIZE;
      }
    }

    if (targetIndex > goalIdx) continue;

    // Hard ordering rule: single/small cannot pass Big Juvva; single cannot pass Small Juvva
    if (level === 'HARD' && targetIndex < goalIdx) {
      if (p.juvvaRank !== 'BIG' && maxBigIdx !== null && targetIndex > maxBigIdx) continue;
      if (p.juvvaRank === 'NONE' && maxSmallIdx !== null && targetIndex > maxSmallIdx) continue;
    }

    const targetCoord = path[targetIndex];
    const tKey = coordKey(targetCoord);
    const isSafe = safeSet.has(tKey);
    const isGoal = targetIndex === goalIdx;

    if (level === 'HARD' && !isSafe && !isGoal) {
      const friendlyOnTarget = pieces.filter(
        (other) =>
          other.owner === owner &&
          other.pathIndex < goalIdx &&
          !movingMembers.some((m) => m.id === other.id) &&
          coordKey(path[other.pathIndex]) === tKey
      );
      if (friendlyOnTarget.some((o) => o.juvvaRank !== p.juvvaRank)) continue;
    }

    const capturesIds: string[] = [];
    if (!isSafe && !isGoal) {
      const enemiesOnTarget = pieces.filter(
        (other) =>
          other.pathIndex < goalIdx &&
          !isFriendly(owner, other.owner, mode) &&
          coordKey(pathFor(other.owner, level)[other.pathIndex]) === tKey
      );
      if (enemiesOnTarget.length > 0) {
        if (level === 'HARD' && score === 7) continue;
        const myStrength = rankStrength(p.juvvaRank);
        const strongestEnemy = Math.max(...enemiesOnTarget.map((e) => rankStrength(e.juvvaRank)));
        if (level === 'HARD' && myStrength < strongestEnemy) continue;
        for (const e of enemiesOnTarget) capturesIds.push(e.id);
      }
    }

    moves.push({
      pieceId: p.id,
      movingIds: movingMembers.map((m) => m.id),
      targetIndex,
      targetCoord,
      capturesIds,
      isGoal,
      juvvaRank: p.juvvaRank
    });
  }

  return moves;
}

export function applyMove(
  pieces: Piece[],
  move: LegalMove,
  owner: PlayerId,
  level: GameLevel
): { nextPieces: Piece[]; formedJuvva: JuvvaRank | null } {
  const captureSet = new Set(move.capturesIds);
  const movingSet = new Set(move.movingIds);

  let nextPieces = pieces.map((p) => {
    if (captureSet.has(p.id)) {
      return { ...p, pathIndex: 0, juvvaRank: 'NONE' as JuvvaRank, juvvaGroupId: null };
    }
    if (movingSet.has(p.id)) {
      return { ...p, pathIndex: move.targetIndex };
    }
    return p;
  });

  let formedJuvva: JuvvaRank | null = null;
  if (level === 'HARD' && move.targetIndex === HARD_JUVVA_POINT_INDEX) {
    const hasBig = nextPieces.some((p) => p.owner === owner && p.juvvaRank === 'BIG');
    const hasSmall = nextPieces.some((p) => p.owner === owner && p.juvvaRank === 'SMALL');
    const waitingAtZ = nextPieces.filter(
      (p) => p.owner === owner && p.pathIndex === HARD_JUVVA_POINT_INDEX && p.juvvaRank === 'NONE'
    );
    if (!hasBig && waitingAtZ.length >= 4) {
      const groupIds = new Set(waitingAtZ.slice(0, 4).map((p) => p.id));
      nextPieces = nextPieces.map((p) =>
        groupIds.has(p.id) ? { ...p, juvvaRank: 'BIG', juvvaGroupId: `${owner}_BIG` } : p
      );
      formedJuvva = 'BIG';
    } else if (hasBig && !hasSmall && waitingAtZ.length >= 2) {
      const groupIds = new Set(waitingAtZ.slice(0, 2).map((p) => p.id));
      nextPieces = nextPieces.map((p) =>
        groupIds.has(p.id) ? { ...p, juvvaRank: 'SMALL', juvvaGroupId: `${owner}_SMALL` } : p
      );
      formedJuvva = 'SMALL';
    }
  }

  return { nextPieces, formedJuvva };
}

/** Fair heuristic Bot AI shared by Web & Windows clients. */
export function chooseBotMove(moves: LegalMove[], level: GameLevel): LegalMove {
  const safeSet = safeKeysFor(level);
  return [...moves].sort((a, b) => {
    const score = (m: LegalMove): number => {
      let s = m.targetIndex * 2;
      if (m.isGoal) s += 1000;
      if (m.capturesIds.length > 0) s += 300 + m.capturesIds.length * 100;
      if (safeSet.has(coordKey(m.targetCoord))) s += 45;
      if (level === 'HARD' && m.targetIndex === HARD_JUVVA_POINT_INDEX) s += 140;
      if (m.juvvaRank === 'BIG') s += 35;
      if (m.juvvaRank === 'SMALL') s += 20;
      return s;
    };
    return score(b) - score(a);
  })[0];
}

export function nextPlayer(current: PlayerId, mode: MatchMode): PlayerId {
  const list = activePlayersFor(mode);
  return list[(list.indexOf(current) + 1) % list.length];
}
