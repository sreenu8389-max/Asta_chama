import type { ResolvedWeaponId } from './three/weaponTypes';

let audioCtx: AudioContext | null = null;
let noiseBuffer: AudioBuffer | null = null;

function ensureCtx(): AudioContext | null {
  if (typeof window === 'undefined') return null;
  if (!audioCtx) {
    const Ctx =
      window.AudioContext ||
      (window as unknown as { webkitAudioContext: typeof AudioContext }).webkitAudioContext;
    if (!Ctx) return null;
    audioCtx = new Ctx();
  }
  if (audioCtx.state === 'suspended') void audioCtx.resume();
  return audioCtx;
}

function getNoiseBuffer(ctx: AudioContext): AudioBuffer {
  if (noiseBuffer && noiseBuffer.sampleRate === ctx.sampleRate) return noiseBuffer;
  const len = Math.floor(ctx.sampleRate * 1.4);
  const buf = ctx.createBuffer(1, len, ctx.sampleRate);
  const data = buf.getChannelData(0);
  for (let i = 0; i < len; i++) {
    data[i] = Math.random() * 2 - 1;
  }
  noiseBuffer = buf;
  return buf;
}

function playTone(
  freq: number,
  durationMs: number,
  type: OscillatorType = 'triangle',
  volume = 0.08,
  endFreq?: number,
  delayMs = 0
) {
  const ctx = ensureCtx();
  if (!ctx) return;
  const start = ctx.currentTime + delayMs / 1000;
  const end = start + durationMs / 1000;
  const osc = ctx.createOscillator();
  const gain = ctx.createGain();
  osc.type = type;
  osc.frequency.setValueAtTime(freq, start);
  if (endFreq !== undefined) {
    osc.frequency.exponentialRampToValueAtTime(Math.max(20, endFreq), end);
  }
  gain.gain.setValueAtTime(0.0001, start);
  gain.gain.linearRampToValueAtTime(volume, start + Math.min(0.015, durationMs / 4000));
  gain.gain.exponentialRampToValueAtTime(0.0008, end);
  osc.connect(gain);
  gain.connect(ctx.destination);
  osc.start(start);
  osc.stop(end + 0.02);
}

function playFilteredNoise(
  delayMs: number,
  durationMs: number,
  startFreq: number,
  endFreq: number,
  volume: number,
  q = 2.0,
  filterType: BiquadFilterType = 'bandpass'
) {
  const ctx = ensureCtx();
  if (!ctx) return;
  const start = ctx.currentTime + delayMs / 1000;
  const end = start + durationMs / 1000;
  const src = ctx.createBufferSource();
  src.buffer = getNoiseBuffer(ctx);
  const filter = ctx.createBiquadFilter();
  filter.type = filterType;
  filter.frequency.setValueAtTime(startFreq, start);
  filter.frequency.exponentialRampToValueAtTime(Math.max(60, endFreq), end);
  filter.Q.value = q;
  const gain = ctx.createGain();
  gain.gain.setValueAtTime(0.0001, start);
  gain.gain.linearRampToValueAtTime(volume, start + Math.min(0.06, durationMs / 3500));
  gain.gain.exponentialRampToValueAtTime(0.0008, end);
  src.connect(filter);
  filter.connect(gain);
  gain.connect(ctx.destination);
  src.start(start);
  src.stop(end + 0.04);
}

export const soundFx = {
  roll(enabled: boolean) {
    if (!enabled) return;
    playTone(320, 60, 'sine', 0.06);
    playTone(460, 70, 'triangle', 0.06, undefined, 60);
    playTone(560, 90, 'sine', 0.06, undefined, 120);
  },
  move(enabled: boolean) {
    if (!enabled) return;
    playTone(440, 80, 'triangle', 0.07);
  },
  capture(enabled: boolean) {
    if (!enabled) return;
    playTone(220, 120, 'sawtooth', 0.08, 65);
    playTone(150, 160, 'square', 0.06, 52, 70);
  },
  /**
   * Movie-grade layered sound effect synchronized to the 3-act 3D capture camera timeline:
   * - Act 1 (0..~880ms): zoom-in whoosh + weapon launch / charge
   * - Act 2 (~880ms): signature weapon impact + sub-bass boom
   * - Act 3 (~1350ms): zoom-out airy settle whoosh
   */
  weaponStrike(enabled: boolean, weapon: ResolvedWeaponId) {
    if (!enabled) return;
    const impactMs = weapon === 'SHADOW_DAGGER' ? 790 : weapon === 'PLASMA_ARROW' ? 810 : 880;

    // 1. Cinematic camera zoom-in whoosh
    playFilteredNoise(0, impactMs, 220, 1850, 0.14, 1.8);

    // 2. Weapon-specific flight/charge & impact layers
    switch (weapon) {
      case 'STORM_HAMMER':
        // Spinning low hum + crackling thunder strike + resonant anvil ring
        playTone(110, 820, 'sawtooth', 0.06, 260, 40);
        playFilteredNoise(impactMs - 20, 420, 3200, 180, 0.24, 0.9, 'lowpass');
        playTone(165, 620, 'triangle', 0.18, 42, impactMs);
        playTone(740, 520, 'sine', 0.1, 310, impactMs + 15);
        playTone(1180, 420, 'triangle', 0.06, 580, impactMs + 25);
        break;

      case 'THUNDER_AXE':
        // Pulsing blade whirr + electric cleave
        for (let i = 0; i < 4; i++) {
          playFilteredNoise(120 + i * 165, 130, 620 + i * 140, 1900, 0.11, 3.2);
        }
        playFilteredNoise(impactMs, 290, 2600, 260, 0.22, 1.0, 'lowpass');
        playTone(190, 460, 'sawtooth', 0.14, 48, impactMs);
        playTone(540, 260, 'square', 0.07, 140, impactMs + 20);
        break;

      case 'GOLDEN_TRIDENT':
        // Harmonic water-gold shimmer + piercing chime impact
        playTone(392, 700, 'sine', 0.06, 784, 50);
        playFilteredNoise(150, 650, 420, 2400, 0.11, 2.5);
        playTone(210, 520, 'triangle', 0.16, 58, impactMs);
        playTone(1046, 580, 'sine', 0.09, 659, impactMs + 10);
        playTone(1568, 460, 'triangle', 0.05, 988, impactMs + 35);
        break;

      case 'SHADOW_DAGGER':
        // Double sharp knife zip + metallic X-slice
        playFilteredNoise(140, 220, 1600, 5200, 0.13, 4.0);
        playFilteredNoise(360, 220, 1800, 5600, 0.13, 4.0);
        playTone(1450, 190, 'sawtooth', 0.08, 320, impactMs - 60);
        playTone(1680, 190, 'sawtooth', 0.08, 340, impactMs + 30);
        playTone(160, 320, 'triangle', 0.16, 48, impactMs);
        break;

      case 'PLASMA_ARROW':
        // Bowstring twang + supersonic plasma streak + pop
        playTone(170, 240, 'triangle', 0.12, 85, 80);
        playTone(1240, 560, 'sine', 0.08, 320, 180);
        playFilteredNoise(190, 540, 2800, 720, 0.13, 3.0);
        playTone(240, 360, 'sawtooth', 0.14, 54, impactMs);
        playTone(880, 280, 'sine', 0.08, 220, impactMs + 15);
        break;

      case 'COSMIC_BEAM':
        // Sci-fi rising capacitor charge + blazing solar blast
        playTone(160, 820, 'sawtooth', 0.08, 1260, 0);
        playTone(240, 820, 'sine', 0.07, 1680, 0);
        playFilteredNoise(impactMs - 30, 620, 4200, 220, 0.24, 0.8, 'lowpass');
        playTone(145, 760, 'sawtooth', 0.18, 36, impactMs);
        playTone(320, 540, 'square', 0.09, 64, impactMs + 10);
        break;
    }

    // 3. Movie sub-bass boom + zoom-out whoosh
    playTone(92, 520, 'sine', 0.24, 28, impactMs);
    playFilteredNoise(impactMs + 520, 560, 1400, 220, 0.11, 1.5);
  },
  win(enabled: boolean) {
    if (!enabled) return;
    [523, 659, 784, 1046].forEach((f, idx) => {
      playTone(f, 180, 'triangle', 0.09, undefined, idx * 120);
    });
  }
};
