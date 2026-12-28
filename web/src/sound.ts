let audioCtx: AudioContext | null = null;

function ensureCtx(): AudioContext | null {
  if (typeof window === 'undefined') return null;
  if (!audioCtx) {
    const Ctx = window.AudioContext || (window as unknown as { webkitAudioContext: typeof AudioContext }).webkitAudioContext;
    if (!Ctx) return null;
    audioCtx = new Ctx();
  }
  return audioCtx;
}

function playTone(freq: number, durationMs: number, type: OscillatorType = 'triangle', volume = 0.08) {
  const ctx = ensureCtx();
  if (!ctx) return;
  if (ctx.state === 'suspended') void ctx.resume();
  const osc = ctx.createOscillator();
  const gain = ctx.createGain();
  osc.type = type;
  osc.frequency.value = freq;
  gain.gain.setValueAtTime(volume, ctx.currentTime);
  gain.gain.exponentialRampToValueAtTime(0.001, ctx.currentTime + durationMs / 1000);
  osc.connect(gain);
  gain.connect(ctx.destination);
  osc.start();
  osc.stop(ctx.currentTime + durationMs / 1000);
}

export const soundFx = {
  roll(enabled: boolean) {
    if (!enabled) return;
    playTone(320, 60, 'sine', 0.06);
    setTimeout(() => playTone(460, 70, 'triangle', 0.06), 60);
    setTimeout(() => playTone(560, 90, 'sine', 0.06), 120);
  },
  move(enabled: boolean) {
    if (!enabled) return;
    playTone(440, 80, 'triangle', 0.07);
  },
  capture(enabled: boolean) {
    if (!enabled) return;
    playTone(220, 120, 'sawtooth', 0.08);
    setTimeout(() => playTone(150, 160, 'square', 0.06), 70);
  },
  win(enabled: boolean) {
    if (!enabled) return;
    [523, 659, 784, 1046].forEach((f, idx) => {
      setTimeout(() => playTone(f, 180, 'triangle', 0.09), idx * 120);
    });
  }
};
