export type CaptureWeaponId =
  | 'RANDOM'
  | 'STORM_HAMMER'
  | 'THUNDER_AXE'
  | 'GOLDEN_TRIDENT'
  | 'SHADOW_DAGGER'
  | 'PLASMA_ARROW'
  | 'COSMIC_BEAM';

export type ResolvedWeaponId = Exclude<CaptureWeaponId, 'RANDOM'>;

export interface WeaponMeta {
  id: ResolvedWeaponId;
  label: string;
  shortLabel: string;
  callout: string;
  icon: string;
  tagline: string;
  accentHex: string;
  secondaryHex: string;
  durationMs: number;
}

export const ALL_WEAPONS: readonly WeaponMeta[] = [
  {
    id: 'STORM_HAMMER',
    label: 'Storm Hammer',
    shortLabel: 'Hammer',
    callout: 'STORM HAMMER!',
    icon: '🔨',
    tagline: 'Forged thunder hammer that hurls through lightning arcs and shatters the target tile.',
    accentHex: '#60c8ff',
    secondaryHex: '#f5d061',
    durationMs: 2250
  },
  {
    id: 'THUNDER_AXE',
    label: 'Thunder Axe',
    shortLabel: 'Axe',
    callout: 'THUNDER AXE!',
    icon: '🪓',
    tagline: 'Spinning twin-crescent storm axe with high-energy cleave shockwave.',
    accentHex: '#38f9d7',
    secondaryHex: '#ffd166',
    durationMs: 2200
  },
  {
    id: 'GOLDEN_TRIDENT',
    label: 'Golden Trident',
    shortLabel: 'Trident',
    callout: 'GOLDEN TRIDENT!',
    icon: '🔱',
    tagline: 'Regal three-pronged gilded trident surging with tidal emerald-gold energy.',
    accentHex: '#f7c948',
    secondaryHex: '#2dd4bf',
    durationMs: 2200
  },
  {
    id: 'SHADOW_DAGGER',
    label: 'Shadow Dagger',
    shortLabel: 'Daggers',
    callout: 'SHADOW DAGGERS!',
    icon: '🗡️',
    tagline: 'Twin obsidian throwing blades slicing in a razor-fast crimson X-strike.',
    accentHex: '#ff4d6d',
    secondaryHex: '#ffb703',
    durationMs: 2000
  },
  {
    id: 'PLASMA_ARROW',
    label: 'Plasma Arrow',
    shortLabel: 'Arrow',
    callout: 'PLASMA ARROW!',
    icon: '🏹',
    tagline: 'High-velocity radiant energy arrow fired with a supersonic shock ring.',
    accentHex: '#a78bfa',
    secondaryHex: '#22d3ee',
    durationMs: 2050
  },
  {
    id: 'COSMIC_BEAM',
    label: 'Cosmic Beam',
    shortLabel: 'Beam',
    callout: 'COSMIC BEAM!',
    icon: '💥',
    tagline: 'Solar-core gauntlet emitter unleashing a blinding orbital energy blast.',
    accentHex: '#fb923c',
    secondaryHex: '#fef08a',
    durationMs: 2300
  }
] as const;

export const WEAPON_BY_ID: Record<ResolvedWeaponId, WeaponMeta> = ALL_WEAPONS.reduce(
  (acc, item) => {
    acc[item.id] = item;
    return acc;
  },
  {} as Record<ResolvedWeaponId, WeaponMeta>
);

let rrCounter = 0;

export function resolveWeapon(preferred: CaptureWeaponId): ResolvedWeaponId {
  if (preferred !== 'RANDOM') return preferred;
  const pick = ALL_WEAPONS[rrCounter % ALL_WEAPONS.length];
  rrCounter += 1;
  return pick.id;
}
