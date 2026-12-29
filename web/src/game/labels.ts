import type { CoinStyle, DiceMode, GameLevel, MatchMode } from './hardEngine';

export function formatLevelLabel(level: GameLevel): string {
  switch (level) {
    case 'EASY':
      return 'Easy 5×5';
    case 'MEDIUM':
      return 'Medium 5×5';
    case 'HARD':
      return 'Hard 9×9';
  }
}

export function formatModeLabel(mode: MatchMode): string {
  switch (mode) {
    case 'TWO_PLAYERS':
      return '2 Players';
    case 'THREE_PLAYERS':
      return '3 Players';
    case 'FOUR_PLAYERS':
      return '4 Players';
    case 'TWO_TEAMS':
      return '2×2 Teams';
  }
}

export function formatModeShort(mode: MatchMode): string {
  switch (mode) {
    case 'TWO_PLAYERS':
      return '2P';
    case 'THREE_PLAYERS':
      return '3P';
    case 'FOUR_PLAYERS':
      return '4P';
    case 'TWO_TEAMS':
      return '2×2';
  }
}

export function formatDiceLabel(diceMode: DiceMode): string {
  switch (diceMode) {
    case 'COWRIE_SHELLS':
      return 'Cowrie Shells';
    case 'TAMARIND_SEEDS':
      return 'Tamarind Seeds';
    case 'RANDOM_SHUFFLE':
      return 'Random Shuffle';
  }
}

export function formatCoinStyleLabel(coinStyle: CoinStyle): string {
  switch (coinStyle) {
    case 'LACQUERED_CROWN':
      return 'Crown';
    case 'ROYAL_LOTUS':
      return 'Lotus';
    case 'SHIELD_CREST':
      return 'Shield';
    case 'MECHA_CAR':
      return 'Classic Gem';
  }
}

export function buildInviteUrl(code: string, matchId?: string): string {
  const base = 'https://123pdfworld.com/astachamma/join';
  const params = new URLSearchParams({ code: code.trim().toUpperCase() });
  if (matchId) params.set('match', matchId);
  return `${base}?${params.toString()}`;
}
