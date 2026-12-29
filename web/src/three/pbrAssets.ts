import * as THREE from 'three';
import { RoomEnvironment } from 'three/examples/jsm/environments/RoomEnvironment.js';

export interface ProceduralPbrPack {
  steelAlbedo: THREE.CanvasTexture;
  steelBump: THREE.CanvasTexture;
  goldAlbedo: THREE.CanvasTexture;
  goldBump: THREE.CanvasTexture;
  leatherAlbedo: THREE.CanvasTexture;
  leatherBump: THREE.CanvasTexture;
  obsidianAlbedo: THREE.CanvasTexture;
  runeEmissive: THREE.CanvasTexture;
  pedestalAlbedo: THREE.CanvasTexture;
  pedestalBump: THREE.CanvasTexture;
  dispose: () => void;
}

function makeCanvas(size = 256): [HTMLCanvasElement, CanvasRenderingContext2D] {
  const canvas = document.createElement('canvas');
  canvas.width = size;
  canvas.height = size;
  const ctx = canvas.getContext('2d')!;
  return [canvas, ctx];
}

function toTex(
  canvas: HTMLCanvasElement,
  isColor: boolean,
  repeatX = 1,
  repeatY = 1
): THREE.CanvasTexture {
  const tex = new THREE.CanvasTexture(canvas);
  tex.wrapS = THREE.RepeatWrapping;
  tex.wrapT = THREE.RepeatWrapping;
  tex.repeat.set(repeatX, repeatY);
  tex.anisotropy = 4;
  if (isColor) {
    tex.colorSpace = THREE.SRGBColorSpace;
  }
  tex.needsUpdate = true;
  return tex;
}

function seededRand(seed: number): () => number {
  let s = seed % 2147483647;
  if (s <= 0) s += 2147483646;
  return () => {
    s = (s * 16807) % 2147483647;
    return (s - 1) / 2147483646;
  };
}

export function createProceduralPbrPack(): ProceduralPbrPack {
  // Brushed forged steel albedo + bump
  const [steelC, sCtx] = makeCanvas(256);
  const [steelBumpC, sbCtx] = makeCanvas(256);
  const r1 = seededRand(11);
  sCtx.fillStyle = '#aeb6c2';
  sCtx.fillRect(0, 0, 256, 256);
  sbCtx.fillStyle = '#808080';
  sbCtx.fillRect(0, 0, 256, 256);
  for (let i = 0; i < 520; i++) {
    const y = Math.floor(r1() * 256);
    const shade = Math.floor(148 + r1() * 68);
    sCtx.fillStyle = `rgba(${shade}, ${shade + 6}, ${shade + 14}, 0.25)`;
    sCtx.fillRect(0, y, 256, 1 + (i % 2));
    const bVal = Math.floor(90 + r1() * 110);
    sbCtx.fillStyle = `rgba(${bVal}, ${bVal}, ${bVal}, 0.35)`;
    sbCtx.fillRect(0, y, 256, 1);
  }
  for (let i = 0; i < 70; i++) {
    const x = r1() * 256;
    const y = r1() * 256;
    const rad = 4 + r1() * 14;
    const g = sbCtx.createRadialGradient(x, y, 0, x, y, rad);
    g.addColorStop(0, 'rgba(65,65,65,0.22)');
    g.addColorStop(1, 'rgba(128,128,128,0)');
    sbCtx.fillStyle = g;
    sbCtx.fillRect(x - rad, y - rad, rad * 2, rad * 2);
  }

  // Hammered royal gold albedo + bump
  const [goldC, gCtx] = makeCanvas(256);
  const [goldBumpC, gbCtx] = makeCanvas(256);
  const r2 = seededRand(29);
  const gGrad = gCtx.createLinearGradient(0, 0, 256, 256);
  gGrad.addColorStop(0, '#f3d26b');
  gGrad.addColorStop(0.5, '#d59d2a');
  gGrad.addColorStop(1, '#f7e08e');
  gCtx.fillStyle = gGrad;
  gCtx.fillRect(0, 0, 256, 256);
  gbCtx.fillStyle = '#888888';
  gbCtx.fillRect(0, 0, 256, 256);
  for (let i = 0; i < 360; i++) {
    const x = r2() * 256;
    const y = r2() * 256;
    const rad = 2 + r2() * 8;
    const gg = gCtx.createRadialGradient(x, y, 0, x, y, rad);
    gg.addColorStop(0, i % 2 === 0 ? 'rgba(255,244,190,0.2)' : 'rgba(145,94,10,0.22)');
    gg.addColorStop(1, 'rgba(212,166,58,0)');
    gCtx.fillStyle = gg;
    gCtx.fillRect(x - rad, y - rad, rad * 2, rad * 2);

    const bgg = gbCtx.createRadialGradient(x, y, 0, x, y, rad);
    bgg.addColorStop(0, i % 2 === 0 ? 'rgba(195,195,195,0.28)' : 'rgba(65,65,65,0.28)');
    bgg.addColorStop(1, 'rgba(128,128,128,0)');
    gbCtx.fillStyle = bgg;
    gbCtx.fillRect(x - rad, y - rad, rad * 2, rad * 2);
  }

  // Wrapped dark leather handle albedo + bump
  const [leatherC, lCtx] = makeCanvas(256);
  const [leatherBumpC, lbCtx] = makeCanvas(256);
  lCtx.fillStyle = '#4a2c16';
  lCtx.fillRect(0, 0, 256, 256);
  lbCtx.fillStyle = '#606060';
  lbCtx.fillRect(0, 0, 256, 256);
  for (let row = 0; row < 12; row++) {
    const y = (row / 12) * 256;
    lCtx.fillStyle = row % 2 === 0 ? '#5c361a' : '#3a200e';
    lCtx.fillRect(0, y, 256, 18);
    lCtx.fillStyle = '#241207';
    lCtx.fillRect(0, y + 18, 256, 4);

    lbCtx.fillStyle = '#d4d4d4';
    lbCtx.fillRect(0, y + 2, 256, 14);
    lbCtx.fillStyle = '#222222';
    lbCtx.fillRect(0, y + 17, 256, 5);
  }

  // Obsidian blade albedo
  const [obsC, oCtx] = makeCanvas(256);
  const oGrad = oCtx.createLinearGradient(0, 0, 256, 256);
  oGrad.addColorStop(0, '#14151c');
  oGrad.addColorStop(0.45, '#2b2038');
  oGrad.addColorStop(1, '#111827');
  oCtx.fillStyle = oGrad;
  oCtx.fillRect(0, 0, 256, 256);
  const r3 = seededRand(47);
  for (let i = 0; i < 40; i++) {
    oCtx.strokeStyle = `rgba(255, 77, 109, ${0.06 + r3() * 0.14})`;
    oCtx.lineWidth = 1.5;
    oCtx.beginPath();
    oCtx.moveTo(r3() * 256, r3() * 256);
    oCtx.lineTo(r3() * 256, r3() * 256);
    oCtx.stroke();
  }

  // Glowing geometric rune map for weapon inlays
  const [runeC, rnCtx] = makeCanvas(256);
  rnCtx.fillStyle = '#000000';
  rnCtx.fillRect(0, 0, 256, 256);
  rnCtx.strokeStyle = '#ffffff';
  rnCtx.lineWidth = 5;
  rnCtx.shadowColor = '#ffffff';
  rnCtx.shadowBlur = 10;
  rnCtx.strokeRect(26, 26, 204, 204);
  rnCtx.beginPath();
  rnCtx.moveTo(128, 42);
  rnCtx.lineTo(188, 128);
  rnCtx.lineTo(128, 214);
  rnCtx.lineTo(68, 128);
  rnCtx.closePath();
  rnCtx.stroke();
  rnCtx.beginPath();
  rnCtx.arc(128, 128, 34, 0, Math.PI * 2);
  rnCtx.stroke();

  // Carved dark marble pedestal
  const [pedC, pCtx] = makeCanvas(256);
  const [pedBumpC, pbCtx] = makeCanvas(256);
  const r4 = seededRand(83);
  pCtx.fillStyle = '#201a16';
  pCtx.fillRect(0, 0, 256, 256);
  pbCtx.fillStyle = '#808080';
  pbCtx.fillRect(0, 0, 256, 256);
  for (let i = 0; i < 18; i++) {
    pCtx.strokeStyle = i % 3 === 0 ? 'rgba(218, 174, 72, 0.25)' : 'rgba(255, 255, 255, 0.08)';
    pCtx.lineWidth = 1 + r4() * 2.5;
    pCtx.beginPath();
    let px = r4() * 256;
    let py = 0;
    pCtx.moveTo(px, py);
    for (let s = 0; s < 6; s++) {
      px += (r4() - 0.5) * 60;
      py += 44;
      pCtx.lineTo(px, py);
    }
    pCtx.stroke();

    pbCtx.strokeStyle = 'rgba(40,40,40,0.4)';
    pbCtx.lineWidth = 1.5;
    pbCtx.stroke();
  }

  const steelAlbedo = toTex(steelC, true, 1, 1);
  const steelBump = toTex(steelBumpC, false, 1, 1);
  const goldAlbedo = toTex(goldC, true, 1, 1);
  const goldBump = toTex(goldBumpC, false, 1, 1);
  const leatherAlbedo = toTex(leatherC, true, 1, 2);
  const leatherBump = toTex(leatherBumpC, false, 1, 2);
  const obsidianAlbedo = toTex(obsC, true, 1, 1);
  const runeEmissive = toTex(runeC, false, 1, 1);
  const pedestalAlbedo = toTex(pedC, true, 2, 1);
  const pedestalBump = toTex(pedBumpC, false, 2, 1);

  return {
    steelAlbedo,
    steelBump,
    goldAlbedo,
    goldBump,
    leatherAlbedo,
    leatherBump,
    obsidianAlbedo,
    runeEmissive,
    pedestalAlbedo,
    pedestalBump,
    dispose() {
      [
        steelAlbedo,
        steelBump,
        goldAlbedo,
        goldBump,
        leatherAlbedo,
        leatherBump,
        obsidianAlbedo,
        runeEmissive,
        pedestalAlbedo,
        pedestalBump
      ].forEach((t) => t.dispose());
    }
  };
}

export function createStudioEnvironment(renderer: THREE.WebGLRenderer): {
  envMap: THREE.Texture;
  dispose: () => void;
} {
  const pmrem = new THREE.PMREMGenerator(renderer);
  const room = new RoomEnvironment();
  const rt = pmrem.fromScene(room, 0.04);
  room.dispose();
  pmrem.dispose();
  return {
    envMap: rt.texture,
    dispose() {
      rt.dispose();
    }
  };
}
