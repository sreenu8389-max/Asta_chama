import * as THREE from 'three';
import type { ProceduralPbrPack } from './pbrAssets';
import type { ResolvedWeaponId } from './weaponTypes';

export interface BuiltWeapon {
  group: THREE.Group;
  glowMaterials: THREE.MeshStandardMaterial[];
  spinAxis: 'Z' | 'Y' | 'X';
  forwardTipOffset: THREE.Vector3;
  dispose: () => void;
}

function trackCleanup(root: THREE.Object3D): () => void {
  const geometries = new Set<THREE.BufferGeometry>();
  const materials = new Set<THREE.Material>();
  root.traverse((obj) => {
    if (obj instanceof THREE.Mesh || obj instanceof THREE.Line || obj instanceof THREE.Points) {
      if (obj.geometry) geometries.add(obj.geometry);
      const mats = Array.isArray(obj.material) ? obj.material : [obj.material];
      mats.forEach((m) => m && materials.add(m));
    }
  });
  return () => {
    geometries.forEach((g) => g.dispose());
    materials.forEach((m) => m.dispose());
  };
}

function makeSteelMat(pbr: ProceduralPbrPack, tint = 0xdbe3ee) {
  return new THREE.MeshStandardMaterial({
    color: tint,
    map: pbr.steelAlbedo,
    bumpMap: pbr.steelBump,
    bumpScale: 0.025,
    metalness: 0.94,
    roughness: 0.22
  });
}

function makeGoldMat(pbr: ProceduralPbrPack) {
  return new THREE.MeshStandardMaterial({
    color: 0xf7d36f,
    map: pbr.goldAlbedo,
    bumpMap: pbr.goldBump,
    bumpScale: 0.02,
    metalness: 0.96,
    roughness: 0.18
  });
}

function makeLeatherMat(pbr: ProceduralPbrPack) {
  return new THREE.MeshStandardMaterial({
    color: 0x6b4020,
    map: pbr.leatherAlbedo,
    bumpMap: pbr.leatherBump,
    bumpScale: 0.04,
    metalness: 0.08,
    roughness: 0.72
  });
}

function makeGlowMat(colorHex: number, intensity = 2.6, pbr?: ProceduralPbrPack) {
  return new THREE.MeshStandardMaterial({
    color: colorHex,
    emissive: colorHex,
    emissiveMap: pbr?.runeEmissive,
    emissiveIntensity: intensity,
    metalness: 0.25,
    roughness: 0.15
  });
}

/**
 * 1. Storm Hammer — beveled mythic thunder hammer with runic plates, collar, leather grip & pommel loop.
 */
function buildStormHammer(pbr: ProceduralPbrPack): BuiltWeapon {
  const g = new THREE.Group();
  const steel = makeSteelMat(pbr, 0xbecad9);
  const darkSteel = makeSteelMat(pbr, 0x5c697a);
  const gold = makeGoldMat(pbr);
  const leather = makeLeatherMat(pbr);
  const glow = makeGlowMat(0x52c7ff, 2.8, pbr);
  const coreGlow = new THREE.MeshStandardMaterial({
    color: 0xbceeff,
    emissive: 0x38bdf8,
    emissiveIntensity: 3.2,
    metalness: 0.1,
    roughness: 0.1
  });

  // Main forged head with beveled octagon profile
  const headShape = new THREE.Shape();
  headShape.moveTo(-0.48, -0.34);
  headShape.lineTo(0.48, -0.34);
  headShape.lineTo(0.58, -0.24);
  headShape.lineTo(0.58, 0.24);
  headShape.lineTo(0.48, 0.34);
  headShape.lineTo(-0.48, 0.34);
  headShape.lineTo(-0.58, 0.24);
  headShape.lineTo(-0.58, -0.24);
  headShape.closePath();

  const headGeo = new THREE.ExtrudeGeometry(headShape, {
    depth: 0.62,
    bevelEnabled: true,
    bevelSegments: 3,
    steps: 1,
    bevelSize: 0.055,
    bevelThickness: 0.055
  });
  headGeo.center();
  const head = new THREE.Mesh(headGeo, steel);
  head.position.set(0, 0.72, 0);
  head.castShadow = true;
  g.add(head);

  // Decorative gold collar bands
  const collar = new THREE.Mesh(new THREE.CylinderGeometry(0.14, 0.16, 0.24, 16), gold);
  collar.position.set(0, 0.32, 0);
  collar.castShadow = true;
  g.add(collar);

  // Runic inlay plates on front and back faces
  const runeGeo = new THREE.PlaneGeometry(0.76, 0.44);
  const frontRune = new THREE.Mesh(runeGeo, glow);
  frontRune.position.set(0, 0.72, 0.369);
  g.add(frontRune);
  const backRune = new THREE.Mesh(runeGeo, glow);
  backRune.position.set(0, 0.72, -0.369);
  backRune.rotation.y = Math.PI;
  g.add(backRune);

  // Side electric impact caps
  [-0.635, 0.635].forEach((xPos) => {
    const ring = new THREE.Mesh(new THREE.TorusGeometry(0.24, 0.032, 12, 24), coreGlow);
    ring.rotation.y = Math.PI / 2;
    ring.position.set(xPos, 0.72, 0);
    g.add(ring);

    const cap = new THREE.Mesh(new THREE.CylinderGeometry(0.22, 0.26, 0.05, 8), darkSteel);
    cap.rotation.z = Math.PI / 2;
    cap.position.set(xPos * 0.96, 0.72, 0);
    g.add(cap);
  });

  // Top spire bolt
  const spire = new THREE.Mesh(new THREE.ConeGeometry(0.08, 0.16, 8), gold);
  spire.position.set(0, 1.18, 0);
  g.add(spire);

  // Leather wrapped handle
  const handle = new THREE.Mesh(new THREE.CylinderGeometry(0.085, 0.10, 1.25, 16), leather);
  handle.position.set(0, -0.34, 0);
  handle.castShadow = true;
  g.add(handle);

  // Gold grip rings
  [-0.08, -0.58].forEach((yPos) => {
    const band = new THREE.Mesh(new THREE.TorusGeometry(0.098, 0.018, 10, 20), gold);
    band.rotation.x = Math.PI / 2;
    band.position.set(0, yPos, 0);
    g.add(band);
  });

  // Weighted pommel + lanyard ring
  const pommel = new THREE.Mesh(new THREE.CylinderGeometry(0.11, 0.09, 0.16, 12), darkSteel);
  pommel.position.set(0, -1.0, 0);
  g.add(pommel);

  const loop = new THREE.Mesh(new THREE.TorusGeometry(0.11, 0.02, 10, 24), gold);
  loop.position.set(0, -1.16, 0);
  g.add(loop);

  return {
    group: g,
    glowMaterials: [glow, coreGlow],
    spinAxis: 'X',
    forwardTipOffset: new THREE.Vector3(0, 0.72, 0),
    dispose: trackCleanup(g)
  };
}

/**
 * 2. Thunder Axe — heroic double-crescent storm battle axe with glowing plasma core.
 */
function buildThunderAxe(pbr: ProceduralPbrPack): BuiltWeapon {
  const g = new THREE.Group();
  const steel = makeSteelMat(pbr, 0xc9d7e6);
  const gold = makeGoldMat(pbr);
  const wood = makeLeatherMat(pbr);
  const glow = new THREE.MeshStandardMaterial({
    color: 0x7efce5,
    emissive: 0x14f1c6,
    emissiveIntensity: 3.1,
    metalness: 0.2,
    roughness: 0.12
  });

  // Curved haft
  const shaft = new THREE.Mesh(new THREE.CylinderGeometry(0.055, 0.07, 2.35, 16), wood);
  shaft.position.set(0, -0.1, 0);
  shaft.castShadow = true;
  g.add(shaft);

  // Brass spiral wraps
  for (let i = -2; i <= 2; i++) {
    const ring = new THREE.Mesh(new THREE.TorusGeometry(0.068, 0.012, 8, 18), gold);
    ring.rotation.x = Math.PI / 2;
    ring.position.set(0, -0.2 + i * 0.24, 0);
    g.add(ring);
  }

  // Twin curved crescent axe blades
  const bladeShape = new THREE.Shape();
  bladeShape.moveTo(0.06, -0.24);
  bladeShape.quadraticCurveTo(0.45, -0.26, 0.85, -0.62);
  bladeShape.quadraticCurveTo(1.06, 0, 0.85, 0.62);
  bladeShape.quadraticCurveTo(0.45, 0.26, 0.06, 0.24);
  bladeShape.closePath();

  const bladeGeo = new THREE.ExtrudeGeometry(bladeShape, {
    depth: 0.08,
    bevelEnabled: true,
    bevelSegments: 3,
    bevelSize: 0.025,
    bevelThickness: 0.025
  });
  bladeGeo.translate(0, 0, -0.04);

  const rightBlade = new THREE.Mesh(bladeGeo, steel);
  rightBlade.position.set(0.06, 0.62, 0);
  rightBlade.castShadow = true;
  g.add(rightBlade);

  const leftBlade = new THREE.Mesh(bladeGeo, steel);
  leftBlade.position.set(-0.06, 0.62, 0);
  leftBlade.rotation.y = Math.PI;
  leftBlade.castShadow = true;
  g.add(leftBlade);

  // Glowing plasma energy arcs hugging both blade edges
  [-1, 1].forEach((side) => {
    const arc = new THREE.Mesh(new THREE.TorusGeometry(0.68, 0.022, 8, 28, Math.PI * 0.58), glow);
    arc.position.set(side * 0.28, 0.62, 0);
    arc.rotation.z = side > 0 ? -Math.PI * 0.29 : Math.PI * 0.71;
    g.add(arc);
  });

  // Central energy core + spear tip
  const socket = new THREE.Mesh(new THREE.OctahedronGeometry(0.22, 0), gold);
  socket.position.set(0, 0.62, 0);
  socket.scale.set(0.95, 1.35, 0.75);
  g.add(socket);

  const core = new THREE.Mesh(new THREE.SphereGeometry(0.11, 16, 16), glow);
  core.position.set(0, 0.62, 0.14);
  g.add(core);
  const coreBack = core.clone();
  coreBack.position.z = -0.14;
  g.add(coreBack);

  const topSpike = new THREE.Mesh(new THREE.ConeGeometry(0.075, 0.42, 6), steel);
  topSpike.position.set(0, 1.15, 0);
  g.add(topSpike);

  const endCap = new THREE.Mesh(new THREE.ConeGeometry(0.08, 0.26, 8), gold);
  endCap.rotation.x = Math.PI;
  endCap.position.set(0, -1.36, 0);
  g.add(endCap);

  return {
    group: g,
    glowMaterials: [glow],
    spinAxis: 'Z',
    forwardTipOffset: new THREE.Vector3(0, 0.85, 0),
    dispose: trackCleanup(g)
  };
}

/**
 * 3. Golden Trident — regal three-pronged royal trident with sculpted crossguard & tidal gems.
 */
function buildGoldenTrident(pbr: ProceduralPbrPack): BuiltWeapon {
  const g = new THREE.Group();
  const gold = makeGoldMat(pbr);
  const steel = makeSteelMat(pbr, 0xfef3c7);
  const glow = new THREE.MeshStandardMaterial({
    color: 0x5eead4,
    emissive: 0x14b8a6,
    emissiveIntensity: 3.0,
    metalness: 0.2,
    roughness: 0.1
  });

  // Fluted golden shaft
  const shaft = new THREE.Mesh(new THREE.CylinderGeometry(0.045, 0.052, 2.35, 12), gold);
  shaft.position.set(0, -0.35, 0);
  shaft.castShadow = true;
  g.add(shaft);

  // Decorative grip bands
  [-0.9, -0.35, 0.35].forEach((y) => {
    const collar = new THREE.Mesh(new THREE.TorusGeometry(0.068, 0.016, 10, 20), steel);
    collar.rotation.x = Math.PI / 2;
    collar.position.set(0, y, 0);
    g.add(collar);
  });

  // Crossbar cradle curved gracefully
  const cradleCurve = new THREE.CatmullRomCurve3([
    new THREE.Vector3(-0.46, 0.96, 0),
    new THREE.Vector3(-0.32, 0.56, 0),
    new THREE.Vector3(0, 0.48, 0),
    new THREE.Vector3(0.32, 0.56, 0),
    new THREE.Vector3(0.46, 0.96, 0)
  ]);
  const cradle = new THREE.Mesh(new THREE.TubeGeometry(cradleCurve, 28, 0.048, 12, false), gold);
  cradle.castShadow = true;
  g.add(cradle);

  // Center long prong
  const centerProng = new THREE.Mesh(new THREE.ConeGeometry(0.075, 0.95, 4), gold);
  centerProng.position.set(0, 0.98, 0);
  centerProng.rotation.y = Math.PI / 4;
  centerProng.castShadow = true;
  g.add(centerProng);

  // Side prongs with inward barbed tips
  [-1, 1].forEach((s) => {
    const prong = new THREE.Mesh(new THREE.ConeGeometry(0.056, 0.56, 4), steel);
    prong.position.set(s * 0.46, 1.18, 0);
    prong.rotation.z = s * -0.14;
    prong.rotation.y = Math.PI / 4;
    prong.castShadow = true;
    g.add(prong);

    const gem = new THREE.Mesh(new THREE.OctahedronGeometry(0.065, 0), glow);
    gem.position.set(s * 0.34, 0.58, 0);
    g.add(gem);
  });

  // Heart gem + halo
  const heart = new THREE.Mesh(new THREE.OctahedronGeometry(0.11, 1), glow);
  heart.position.set(0, 0.52, 0);
  g.add(heart);

  const halo = new THREE.Mesh(new THREE.TorusGeometry(0.17, 0.015, 10, 28), glow);
  halo.position.set(0, 0.52, 0);
  g.add(halo);

  return {
    group: g,
    glowMaterials: [glow],
    spinAxis: 'Y',
    forwardTipOffset: new THREE.Vector3(0, 1.35, 0),
    dispose: trackCleanup(g)
  };
}

/**
 * 4. Shadow Dagger — pair of sleek crossed obsidian & crimson throwing knives.
 */
function buildSingleDagger(pbr: ProceduralPbrPack): {
  group: THREE.Group;
  glow: THREE.MeshStandardMaterial;
} {
  const g = new THREE.Group();
  const obsMat = new THREE.MeshStandardMaterial({
    color: 0x262635,
    map: pbr.obsidianAlbedo,
    metalness: 0.85,
    roughness: 0.16
  });
  const gold = makeGoldMat(pbr);
  const glow = new THREE.MeshStandardMaterial({
    color: 0xff4d6d,
    emissive: 0xff1e4d,
    emissiveIntensity: 3.0,
    metalness: 0.25,
    roughness: 0.1
  });

  // Swept double-edged throwing blade
  const bShape = new THREE.Shape();
  bShape.moveTo(0, -0.05);
  bShape.lineTo(0.12, 0.15);
  bShape.quadraticCurveTo(0.16, 0.55, 0, 1.15);
  bShape.quadraticCurveTo(-0.16, 0.55, -0.12, 0.15);
  bShape.closePath();

  const bGeo = new THREE.ExtrudeGeometry(bShape, {
    depth: 0.032,
    bevelEnabled: true,
    bevelSegments: 2,
    bevelSize: 0.014,
    bevelThickness: 0.014
  });
  bGeo.translate(0, 0, -0.016);
  const blade = new THREE.Mesh(bGeo, obsMat);
  blade.castShadow = true;
  g.add(blade);

  // Crimson energy fuller edge
  const edge = new THREE.Mesh(new THREE.BoxGeometry(0.024, 0.88, 0.068), glow);
  edge.position.set(0, 0.48, 0);
  g.add(edge);

  // Guard wings
  const guard = new THREE.Mesh(new THREE.BoxGeometry(0.42, 0.06, 0.11), gold);
  guard.position.set(0, -0.06, 0);
  g.add(guard);

  // Grip
  const grip = new THREE.Mesh(new THREE.CylinderGeometry(0.042, 0.048, 0.42, 10), makeLeatherMat(pbr));
  grip.position.set(0, -0.30, 0);
  g.add(grip);

  // Ring pommel
  const ring = new THREE.Mesh(new THREE.TorusGeometry(0.11, 0.02, 10, 22), glow);
  ring.position.set(0, -0.58, 0);
  g.add(ring);

  return { group: g, glow };
}

function buildShadowDaggers(pbr: ProceduralPbrPack): BuiltWeapon {
  const g = new THREE.Group();
  const d1 = buildSingleDagger(pbr);
  d1.group.position.set(-0.22, -0.08, 0.08);
  d1.group.rotation.z = -0.36;
  g.add(d1.group);

  const d2 = buildSingleDagger(pbr);
  d2.group.position.set(0.22, -0.08, -0.08);
  d2.group.rotation.z = 0.36;
  g.add(d2.group);

  return {
    group: g,
    glowMaterials: [d1.glow, d2.glow],
    spinAxis: 'Z',
    forwardTipOffset: new THREE.Vector3(0, 1.0, 0),
    dispose: trackCleanup(g)
  };
}

/**
 * 5. Plasma Arrow — sleek glowing energy arrow with metallic broadhead & holographic fletching.
 */
function buildPlasmaArrow(pbr: ProceduralPbrPack): BuiltWeapon {
  const g = new THREE.Group();
  const steel = makeSteelMat(pbr, 0xe0e7ff);
  const gold = makeGoldMat(pbr);
  const glow = new THREE.MeshStandardMaterial({
    color: 0xc4b5fd,
    emissive: 0x7c3aed,
    emissiveIntensity: 3.4,
    metalness: 0.15,
    roughness: 0.08
  });
  const cyanGlow = new THREE.MeshStandardMaterial({
    color: 0x67e8f9,
    emissive: 0x06b6d4,
    emissiveIntensity: 3.0,
    metalness: 0.1,
    roughness: 0.1,
    transparent: true,
    opacity: 0.9
  });

  // Arrow shaft
  const shaft = new THREE.Mesh(new THREE.CylinderGeometry(0.032, 0.032, 2.35, 12), steel);
  shaft.castShadow = true;
  g.add(shaft);

  // Energy sleeve rings along shaft
  [-0.5, 0.0, 0.5, 0.85].forEach((y) => {
    const r = new THREE.Mesh(new THREE.TorusGeometry(0.056, 0.012, 8, 20), cyanGlow);
    r.rotation.x = Math.PI / 2;
    r.position.set(0, y, 0);
    g.add(r);
  });

  // Broadhead razor arrowhead
  const tipShape = new THREE.Shape();
  tipShape.moveTo(0, 0.56);
  tipShape.lineTo(0.22, -0.05);
  tipShape.lineTo(0.06, 0.02);
  tipShape.lineTo(0, -0.18);
  tipShape.lineTo(-0.06, 0.02);
  tipShape.lineTo(-0.22, -0.05);
  tipShape.closePath();

  const tipGeo = new THREE.ExtrudeGeometry(tipShape, {
    depth: 0.03,
    bevelEnabled: true,
    bevelSegments: 2,
    bevelSize: 0.012,
    bevelThickness: 0.012
  });
  tipGeo.translate(0, 0, -0.015);
  const head = new THREE.Mesh(tipGeo, glow);
  head.position.set(0, 1.05, 0);
  g.add(head);

  // Secondary cross-vane tip
  const head2 = head.clone();
  head2.rotation.y = Math.PI / 2;
  g.add(head2);

  // 3 holographic fletching vanes
  const vaneGeo = new THREE.BoxGeometry(0.014, 0.48, 0.19);
  for (let i = 0; i < 3; i++) {
    const ang = (i * Math.PI * 2) / 3;
    const pivot = new THREE.Group();
    pivot.rotation.y = ang;
    const vane = new THREE.Mesh(vaneGeo, cyanGlow);
    vane.position.set(0, -0.92, 0.105);
    pivot.add(vane);
    g.add(pivot);
  }

  // Nock cap
  const nock = new THREE.Mesh(new THREE.CylinderGeometry(0.046, 0.034, 0.14, 10), gold);
  nock.position.set(0, -1.2, 0);
  g.add(nock);

  return {
    group: g,
    glowMaterials: [glow, cyanGlow],
    spinAxis: 'Y',
    forwardTipOffset: new THREE.Vector3(0, 1.55, 0),
    dispose: trackCleanup(g)
  };
}

/**
 * 6. Cosmic Beam Emitter — armored solar-core ring relic projecting radiant plasma energy.
 */
function buildCosmicBeamCore(pbr: ProceduralPbrPack): BuiltWeapon {
  const g = new THREE.Group();
  const gold = makeGoldMat(pbr);
  const steel = makeSteelMat(pbr, 0x99a6b8);
  const glow = new THREE.MeshStandardMaterial({
    color: 0xfef08a,
    emissive: 0xf97316,
    emissiveIntensity: 3.6,
    metalness: 0.1,
    roughness: 0.08
  });
  const whiteCore = new THREE.MeshStandardMaterial({
    color: 0xffffff,
    emissive: 0xfef9c3,
    emissiveIntensity: 4.0,
    metalness: 0,
    roughness: 0.05
  });

  // Outer armored housing ring
  const outer = new THREE.Mesh(new THREE.TorusGeometry(0.68, 0.09, 18, 40), steel);
  outer.castShadow = true;
  g.add(outer);

  const goldTrim = new THREE.Mesh(new THREE.TorusGeometry(0.56, 0.038, 12, 36), gold);
  g.add(goldTrim);

  // Orbiting stabilizer fins
  for (let i = 0; i < 6; i++) {
    const a = (i * Math.PI * 2) / 6;
    const fin = new THREE.Mesh(new THREE.BoxGeometry(0.11, 0.28, 0.14), gold);
    fin.position.set(Math.cos(a) * 0.72, Math.sin(a) * 0.72, 0);
    fin.rotation.z = a - Math.PI / 2;
    g.add(fin);
  }

  // Inner radiant plasma ring + blinding core
  const innerRing = new THREE.Mesh(new THREE.TorusGeometry(0.42, 0.04, 14, 36), glow);
  g.add(innerRing);

  const core = new THREE.Mesh(new THREE.IcosahedronGeometry(0.28, 2), whiteCore);
  g.add(core);

  // Gyroscopic energy ring angled in 3D
  const gyro = new THREE.Mesh(new THREE.TorusGeometry(0.50, 0.018, 10, 36), glow);
  gyro.rotation.x = Math.PI / 3;
  gyro.rotation.y = Math.PI / 5;
  g.add(gyro);

  // Energy lens cap dome
  const lens = new THREE.Mesh(new THREE.SphereGeometry(0.36, 20, 20), glow);
  lens.scale.set(1, 1, 0.35);
  lens.position.set(0, 0, 0.08);
  g.add(lens);

  return {
    group: g,
    glowMaterials: [glow, whiteCore],
    spinAxis: 'Z',
    forwardTipOffset: new THREE.Vector3(0, 0, 0.5),
    dispose: trackCleanup(g)
  };
}

export function buildWeaponModel(id: ResolvedWeaponId, pbr: ProceduralPbrPack): BuiltWeapon {
  switch (id) {
    case 'STORM_HAMMER':
      return buildStormHammer(pbr);
    case 'THUNDER_AXE':
      return buildThunderAxe(pbr);
    case 'GOLDEN_TRIDENT':
      return buildGoldenTrident(pbr);
    case 'SHADOW_DAGGER':
      return buildShadowDaggers(pbr);
    case 'PLASMA_ARROW':
      return buildPlasmaArrow(pbr);
    case 'COSMIC_BEAM':
      return buildCosmicBeamCore(pbr);
  }
}
