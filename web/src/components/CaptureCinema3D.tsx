import React, { useEffect, useRef, useState } from 'react';
import * as THREE from 'three';
import { createProceduralPbrPack, createStudioEnvironment } from '../three/pbrAssets';
import { buildWeaponModel } from '../three/weaponModels';
import { WEAPON_BY_ID, type ResolvedWeaponId } from '../three/weaponTypes';

export interface CaptureCinemaEvent {
  id: number;
  weapon: ResolvedWeaponId;
  fromNormX: number; // -1..1 (board-space normalized)
  fromNormY: number; // -1..1
  toNormX: number;   // -1..1
  toNormY: number;   // -1..1
  attackerColor: string;
  victimColor: string;
  victimCount: number;
}

interface CaptureCinema3DProps {
  event: CaptureCinemaEvent | null;
  onComplete: (eventId: number) => void;
}

function easeOutCubic(t: number): number {
  const c = Math.max(0, Math.min(1, t));
  return 1 - Math.pow(1 - c, 3);
}

function easeInOutCubic(t: number): number {
  const c = Math.max(0, Math.min(1, t));
  return c < 0.5 ? 4 * c * c * c : 1 - Math.pow(-2 * c + 2, 3) / 2;
}

function createLightningLine(
  start: THREE.Vector3,
  end: THREE.Vector3,
  colorHex: number,
  segments = 14
): { line: THREE.Line; update: (jitter: number) => void } {
  const pts = new Float32Array((segments + 1) * 3);
  const geo = new THREE.BufferGeometry();
  geo.setAttribute('position', new THREE.BufferAttribute(pts, 3));
  const mat = new THREE.LineBasicMaterial({
    color: colorHex,
    transparent: true,
    opacity: 0.95,
    blending: THREE.AdditiveBlending
  });
  const line = new THREE.Line(geo, mat);
  const update = (jitter: number) => {
    const pos = geo.attributes.position as THREE.BufferAttribute;
    for (let i = 0; i <= segments; i++) {
      const f = i / segments;
      const x = THREE.MathUtils.lerp(start.x, end.x, f);
      const y = THREE.MathUtils.lerp(start.y, end.y, f);
      const z = THREE.MathUtils.lerp(start.z, end.z, f);
      const edgeFade = Math.sin(f * Math.PI);
      pos.setXYZ(
        i,
        x + (Math.random() - 0.5) * jitter * edgeFade,
        y + (Math.random() - 0.5) * jitter * edgeFade,
        z + (Math.random() - 0.5) * jitter * edgeFade
      );
    }
    pos.needsUpdate = true;
  };
  update(0.35);
  return { line, update };
}

export const CaptureCinema3D: React.FC<CaptureCinema3DProps> = ({ event, onComplete }) => {
  const mountRef = useRef<HTMLDivElement | null>(null);
  const onCompleteRef = useRef(onComplete);
  onCompleteRef.current = onComplete;

  const [calloutVisible, setCalloutVisible] = useState(false);
  const [letterboxOn, setLetterboxOn] = useState(false);

  useEffect(() => {
    if (!event) {
      setCalloutVisible(false);
      setLetterboxOn(false);
      return;
    }

    const container = mountRef.current;
    if (!container) return;

    const meta = WEAPON_BY_ID[event.weapon];
    const accent = new THREE.Color(meta.accentHex);
    const secondary = new THREE.Color(meta.secondaryHex);

    let renderer: THREE.WebGLRenderer;
    try {
      renderer = new THREE.WebGLRenderer({
        alpha: true,
        antialias: true,
        powerPreference: 'high-performance'
      });
    } catch {
      // Safe fallback when WebGL isn't available
      const t = window.setTimeout(() => onCompleteRef.current(event.id), 950);
      return () => window.clearTimeout(t);
    }

    renderer.setPixelRatio(Math.min(window.devicePixelRatio || 1, 2));
    renderer.setSize(window.innerWidth, window.innerHeight);
    renderer.toneMapping = THREE.ACESFilmicToneMapping;
    renderer.toneMappingExposure = 1.25;
    renderer.shadowMap.enabled = true;
    renderer.shadowMap.type = THREE.PCFSoftShadowMap;
    container.innerHTML = '';
    container.appendChild(renderer.domElement);

    const scene = new THREE.Scene();
    const env = createStudioEnvironment(renderer);
    scene.environment = env.envMap;

    const camera = new THREE.PerspectiveCamera(42, window.innerWidth / window.innerHeight, 0.1, 100);
    camera.position.set(0, 2.2, 11.5);

    // Studio PBR lighting rig
    const hemi = new THREE.HemisphereLight(0xfff4d6, 0x1e293b, 0.85);
    scene.add(hemi);

    const keyLight = new THREE.DirectionalLight(0xfff2cc, 2.6);
    keyLight.position.set(6, 9, 8);
    keyLight.castShadow = true;
    scene.add(keyLight);

    const rimLight = new THREE.DirectionalLight(accent, 3.0);
    rimLight.position.set(-7, 5, -5);
    scene.add(rimLight);

    const impactLight = new THREE.PointLight(accent, 0, 18, 1.4);
    scene.add(impactLight);

    const pbr = createProceduralPbrPack();

    // Normalized board-space flight vector in 3D arena
    const dx = event.toNormX - event.fromNormX;
    const dy = event.toNormY - event.fromNormY;
    const dist = Math.hypot(dx, dy);
    const dirX = dist > 0.15 ? dx / dist : 1;
    const dirY = dist > 0.15 ? -dy / dist : 0.15;

    const targetPos = new THREE.Vector3(
      THREE.MathUtils.clamp(event.toNormX * 2.2, -1.9, 1.9),
      THREE.MathUtils.clamp(-event.toNormY * 1.15, -0.7, 0.9),
      0
    );
    const launchPos = new THREE.Vector3(
      targetPos.x - dirX * 5.8,
      targetPos.y + Math.max(0.9, dirY * 2.8) + 0.65,
      4.4
    );

    // Target 3D sculpted pawn coin (gets smashed / shattered on impact!)
    const victimGroup = new THREE.Group();
    const vMat = new THREE.MeshStandardMaterial({
      color: new THREE.Color(event.victimColor),
      metalness: 0.58,
      roughness: 0.25,
      bumpMap: pbr.goldBump,
      bumpScale: 0.015
    });
    const rimMat = new THREE.MeshStandardMaterial({
      color: 0xfbe291,
      map: pbr.goldAlbedo,
      metalness: 0.92,
      roughness: 0.2
    });
    const pawnBase = new THREE.Mesh(new THREE.CylinderGeometry(0.58, 0.68, 0.34, 32), vMat);
    pawnBase.castShadow = true;
    victimGroup.add(pawnBase);
    const pawnRim = new THREE.Mesh(new THREE.TorusGeometry(0.58, 0.055, 12, 32), rimMat);
    pawnRim.rotation.x = Math.PI / 2;
    pawnRim.position.y = 0.14;
    victimGroup.add(pawnRim);
    const pawnCrown = new THREE.Mesh(new THREE.ConeGeometry(0.32, 0.42, 8), rimMat);
    pawnCrown.position.y = 0.36;
    victimGroup.add(pawnCrown);
    victimGroup.position.copy(targetPos);
    victimGroup.rotation.x = 0.32;
    scene.add(victimGroup);

    // Build selected 3D weapon
    const built = buildWeaponModel(event.weapon, pbr);
    built.group.scale.setScalar(event.weapon === 'SHADOW_DAGGER' ? 1.25 : 1.05);
    built.group.position.copy(launchPos);
    scene.add(built.group);

    // Energy beam cylinder (used prominently for COSMIC_BEAM & PLASMA_ARROW streak)
    const beamLen = launchPos.distanceTo(targetPos);
    const beamGeo = new THREE.CylinderGeometry(
      event.weapon === 'COSMIC_BEAM' ? 0.32 : 0.06,
      event.weapon === 'COSMIC_BEAM' ? 0.12 : 0.02,
      beamLen,
      20,
      1,
      true
    );
    beamGeo.rotateX(Math.PI / 2);
    const beamMat = new THREE.MeshBasicMaterial({
      color: accent,
      transparent: true,
      opacity: 0,
      blending: THREE.AdditiveBlending,
      side: THREE.DoubleSide
    });
    const beamMesh = new THREE.Mesh(beamGeo, beamMat);
    const beamMid = launchPos.clone().lerp(targetPos, 0.5);
    beamMesh.position.copy(beamMid);
    beamMesh.lookAt(targetPos);
    scene.add(beamMesh);

    // Secondary bright inner beam core
    const innerBeamGeo = new THREE.CylinderGeometry(
      event.weapon === 'COSMIC_BEAM' ? 0.12 : 0.025,
      event.weapon === 'COSMIC_BEAM' ? 0.045 : 0.01,
      beamLen,
      12,
      1,
      true
    );
    innerBeamGeo.rotateX(Math.PI / 2);
    const innerBeamMat = new THREE.MeshBasicMaterial({
      color: 0xffffff,
      transparent: true,
      opacity: 0,
      blending: THREE.AdditiveBlending,
      side: THREE.DoubleSide
    });
    const innerBeam = new THREE.Mesh(innerBeamGeo, innerBeamMat);
    innerBeam.position.copy(beamMid);
    innerBeam.lookAt(targetPos);
    scene.add(innerBeam);

    // Lightning bolts (for STORM_HAMMER, THUNDER_AXE, GOLDEN_TRIDENT)
    const showLightning =
      event.weapon === 'STORM_HAMMER' ||
      event.weapon === 'THUNDER_AXE' ||
      event.weapon === 'GOLDEN_TRIDENT';
    const bolts = showLightning
      ? [
          createLightningLine(launchPos, targetPos, accent.getHex(), 16),
          createLightningLine(launchPos, targetPos, 0xffffff, 14)
        ]
      : [];
    bolts.forEach((b) => scene.add(b.line));

    // Shockwave expanding torus rings at impact point
    const ringMats: THREE.MeshBasicMaterial[] = [];
    const shockRings: THREE.Mesh[] = [];
    for (let i = 0; i < 3; i++) {
      const rMat = new THREE.MeshBasicMaterial({
        color: i % 2 === 0 ? accent : secondary,
        transparent: true,
        opacity: 0,
        blending: THREE.AdditiveBlending,
        side: THREE.DoubleSide
      });
      ringMats.push(rMat);
      const ring = new THREE.Mesh(new THREE.TorusGeometry(0.55, 0.055 - i * 0.012, 12, 48), rMat);
      ring.position.copy(targetPos);
      ring.rotation.x = i === 1 ? Math.PI / 2.6 : i === 2 ? -Math.PI / 3.5 : 0.1;
      scene.add(ring);
      shockRings.push(ring);
    }

    // Impact X-slash blades (extra dramatic for SHADOW_DAGGER & THUNDER_AXE)
    const slashGroup = new THREE.Group();
    slashGroup.position.copy(targetPos);
    const slashMat1 = new THREE.MeshBasicMaterial({
      color: accent,
      transparent: true,
      opacity: 0,
      blending: THREE.AdditiveBlending
    });
    const slashMat2 = new THREE.MeshBasicMaterial({
      color: secondary,
      transparent: true,
      opacity: 0,
      blending: THREE.AdditiveBlending
    });
    const s1 = new THREE.Mesh(new THREE.BoxGeometry(3.4, 0.14, 0.06), slashMat1);
    s1.rotation.z = Math.PI / 4;
    const s2 = new THREE.Mesh(new THREE.BoxGeometry(3.4, 0.14, 0.06), slashMat2);
    s2.rotation.z = -Math.PI / 4;
    slashGroup.add(s1, s2);
    scene.add(slashGroup);

    // 3D Sparks / Debris burst (72 glowing shards!)
    const SPARK_COUNT = 72;
    const sparkPositions = new Float32Array(SPARK_COUNT * 3);
    const sparkVelocities: THREE.Vector3[] = [];
    for (let i = 0; i < SPARK_COUNT; i++) {
      sparkPositions[i * 3] = targetPos.x;
      sparkPositions[i * 3 + 1] = targetPos.y;
      sparkPositions[i * 3 + 2] = targetPos.z;
      const theta = Math.random() * Math.PI * 2;
      const phi = Math.acos(2 * Math.random() - 1);
      const speed = 3.2 + Math.random() * 6.5;
      sparkVelocities.push(
        new THREE.Vector3(
          Math.sin(phi) * Math.cos(theta) * speed,
          Math.cos(phi) * speed + 1.4,
          Math.sin(phi) * Math.sin(theta) * speed
        )
      );
    }
    const sparkGeo = new THREE.BufferGeometry();
    sparkGeo.setAttribute('position', new THREE.BufferAttribute(sparkPositions, 3));
    const sparkMat = new THREE.PointsMaterial({
      color: secondary,
      size: 0.24,
      transparent: true,
      opacity: 0,
      blending: THREE.AdditiveBlending,
      depthWrite: false
    });
    const sparkPoints = new THREE.Points(sparkGeo, sparkMat);
    scene.add(sparkPoints);

    // Impact shatter chunks from defeated pawn
    const chunkMeshes: { mesh: THREE.Mesh; vel: THREE.Vector3; rot: THREE.Vector3 }[] = [];
    const chunkGeo = new THREE.DodecahedronGeometry(0.14, 0);
    for (let i = 0; i < 12; i++) {
      const m = new THREE.Mesh(chunkGeo, i % 3 === 0 ? rimMat : vMat);
      m.position.copy(targetPos);
      m.visible = false;
      scene.add(m);
      const ang = (i / 12) * Math.PI * 2;
      chunkMeshes.push({
        mesh: m,
        vel: new THREE.Vector3(
          Math.cos(ang) * (2.2 + Math.random() * 2.8),
          1.5 + Math.random() * 3.8,
          (Math.random() - 0.3) * 4.5
        ),
        rot: new THREE.Vector3(
          (Math.random() - 0.5) * 14,
          (Math.random() - 0.5) * 14,
          (Math.random() - 0.5) * 14
        )
      });
    }

    // Resize listener
    const handleResize = () => {
      camera.aspect = window.innerWidth / window.innerHeight;
      camera.updateProjectionMatrix();
      renderer.setSize(window.innerWidth, window.innerHeight);
    };
    window.addEventListener('resize', handleResize);

    // Pre-orient weapon flight axis
    const flightDir = targetPos.clone().sub(launchPos).normalize();
    const baseQuat = new THREE.Quaternion().setFromUnitVectors(
      new THREE.Vector3(0, 1, 0),
      flightDir
    );

    const duration = meta.durationMs;
    const startTs = performance.now();
    let rafId = 0;
    let completed = false;
    let calloutTriggered = false;

    setLetterboxOn(true);

    const animate = (now: number) => {
      const elapsed = now - startTs;
      const p = Math.min(1, elapsed / duration);

      // Act boundaries:
      // 0.00 -> 0.40 : Movie zoom-in + weapon launch
      // 0.40 -> 0.72 : Hit-stop impact flash, camera shake, shockwaves, pawn shatter
      // 0.72 -> 1.00 : Smooth cinematic zoom-out & fade
      const impactMoment = 0.40;

      if (p < impactMoment) {
        // ACT 1: ZOOM IN & LAUNCH
        const t = p / impactMoment;
        const flyT = Math.pow(t, 1.35);

        if (event.weapon === 'COSMIC_BEAM') {
          built.group.position.copy(launchPos).lerp(launchPos.clone().lerp(targetPos, 0.25), easeOutCubic(t));
          built.group.rotation.z = t * Math.PI * 3.5;
          beamMat.opacity = Math.min(0.85, t * 1.4);
          innerBeamMat.opacity = Math.min(0.95, t * 1.6);
          beamMesh.scale.set(0.35 + t * 1.4, 0.35 + t * 1.4, 1);
          innerBeam.scale.set(0.3 + t * 1.1, 0.3 + t * 1.1, 1);
        } else {
          const arcLift = Math.sin(t * Math.PI) * 1.1;
          built.group.position.copy(launchPos).lerp(targetPos, flyT);
          built.group.position.y += arcLift;
          built.group.quaternion.copy(baseQuat);

          if (built.spinAxis === 'X') {
            built.group.rotateX(t * Math.PI * 5);
          } else if (built.spinAxis === 'Z') {
            built.group.rotateZ(t * Math.PI * 7);
          } else {
            built.group.rotateY(t * Math.PI * 6);
          }

          if (event.weapon === 'PLASMA_ARROW') {
            beamMat.opacity = 0.55 * t;
            innerBeamMat.opacity = 0.72 * t;
          }
        }

        // Dynamic camera zooms dramatically IN from z=11.8 -> z=5.0 toward mid-flight/target!
        const camZ = THREE.MathUtils.lerp(11.8, 5.1, easeInOutCubic(t));
        const focus = built.group.position.clone().lerp(targetPos, 0.55);
        camera.position.set(
          THREE.MathUtils.lerp(0, targetPos.x * 0.55 + dirX * -0.45, easeInOutCubic(t)),
          THREE.MathUtils.lerp(2.4, targetPos.y + 0.65, easeInOutCubic(t)),
          camZ
        );
        camera.lookAt(focus);

        // Update lightning crackling from weapon to target
        bolts.forEach((b) => {
          b.line.visible = true;
          b.update(0.65 * (1 - t * 0.3));
        });

        // Subtle tension rumble on target pawn
        victimGroup.position.x = targetPos.x + Math.sin(t * 48) * 0.05 * t;
        victimGroup.rotation.y = t * 1.6;
        impactLight.position.copy(targetPos);
        impactLight.intensity = t * 2.4;
      } else {
        // ACT 2 & 3: IMPACT -> SHAKE -> SHATTER -> ZOOM OUT
        if (!calloutTriggered) {
          calloutTriggered = true;
          setCalloutVisible(true);
        }

        const postT = (p - impactMoment) / (1 - impactMoment); // 0..1
        const hitDecay = Math.max(0, 1 - postT * 1.9);
        const zoomOutT = postT > 0.45 ? easeInOutCubic((postT - 0.45) / 0.55) : 0;

        // Shake during peak impact, then smooth cinematic zoom-out!
        const shakeAmt = hitDecay * hitDecay * 0.42;
        const sx = (Math.random() - 0.5) * shakeAmt;
        const sy = (Math.random() - 0.5) * shakeAmt;

        const baseZ = postT < 0.45 ? THREE.MathUtils.lerp(5.1, 4.45, easeOutCubic(postT / 0.45)) : THREE.MathUtils.lerp(4.45, 13.0, zoomOutT);
        camera.position.set(
          THREE.MathUtils.lerp(targetPos.x * 0.55, 0, zoomOutT) + sx,
          THREE.MathUtils.lerp(targetPos.y + 0.65, 2.5, zoomOutT) + sy,
          baseZ
        );
        camera.lookAt(targetPos.x * (1 - zoomOutT), targetPos.y * (1 - zoomOutT), 0);

        // Weapon recoil / linger then fade
        if (event.weapon === 'COSMIC_BEAM') {
          beamMat.opacity = Math.max(0, 0.95 * (1 - postT * 1.8));
          innerBeamMat.opacity = Math.max(0, 1.0 * (1 - postT * 2.0));
          built.group.rotation.z += 0.14;
          built.group.scale.setScalar(1.05 * Math.max(0.01, 1 - zoomOutT * 0.85));
        } else {
          built.group.position.copy(targetPos);
          built.group.position.z = postT * 0.8;
          built.group.scale.setScalar(
            (event.weapon === 'SHADOW_DAGGER' ? 1.25 : 1.05) * Math.max(0.01, 1 - zoomOutT * 0.9)
          );
          if (postT < 0.35) {
            built.group.position.x += (Math.random() - 0.5) * 0.08 * hitDecay;
          }
          beamMat.opacity = Math.max(0, 0.45 * (1 - postT * 2.4));
          innerBeamMat.opacity = Math.max(0, 0.65 * (1 - postT * 2.6));
        }

        // Flash impact light
        impactLight.position.copy(targetPos).add(new THREE.Vector3(0, 0.3, 1.4));
        impactLight.intensity = 14 * Math.pow(Math.max(0, 1 - postT * 1.75), 1.6);

        // Shockwave rings blast outward
        shockRings.forEach((ring, idx) => {
          const rp = Math.max(0, Math.min(1, postT * 1.45 - idx * 0.16));
          ring.scale.setScalar(1 + rp * (5.2 + idx * 1.4));
          ringMats[idx].opacity = rp > 0 ? (1 - rp) * 0.88 : 0;
        });

        // Dramatic X-slash flash
        const slashP = Math.min(1, postT * 2.4);
        const slashAlpha = Math.max(0, 1 - postT * 2.2);
        slashMat1.opacity = slashAlpha;
        slashMat2.opacity = slashAlpha;
        slashGroup.scale.setScalar(0.6 + easeOutCubic(slashP) * 1.55);

        // Lightning bursts fade out
        bolts.forEach((b) => {
          if (postT < 0.42) {
            b.update(0.85 * (1 - postT));
            (b.line.material as THREE.LineBasicMaterial).opacity = Math.max(0, 1 - postT * 2.4);
          } else {
            b.line.visible = false;
          }
        });

        // Defeated pawn flips away and shatters!
        victimGroup.position.set(
          targetPos.x + postT * dirX * 2.6,
          targetPos.y + Math.sin(postT * Math.PI) * 1.5 - postT * postT * 2.8,
          targetPos.z - postT * 3.8
        );
        victimGroup.rotation.x += 0.24;
        victimGroup.rotation.z += 0.32;
        const shrink = Math.max(0, 1 - postT * 2.2);
        victimGroup.scale.setScalar(shrink);
        if (postT > 0.08) victimGroup.visible = false;

        // Shatter debris physics
        chunkMeshes.forEach((c) => {
          c.mesh.visible = true;
          c.mesh.position.set(
            targetPos.x + c.vel.x * postT * 1.15,
            targetPos.y + c.vel.y * postT * 1.15 - 4.8 * postT * postT,
            targetPos.z + c.vel.z * postT * 1.15
          );
          c.mesh.rotation.x += c.rot.x * 0.016;
          c.mesh.rotation.y += c.rot.y * 0.016;
          c.mesh.scale.setScalar(Math.max(0.01, 1 - postT * 1.1));
        });

        // Sparks burst
        const spAttr = sparkGeo.attributes.position as THREE.BufferAttribute;
        for (let i = 0; i < SPARK_COUNT; i++) {
          const v = sparkVelocities[i];
          spAttr.setXYZ(
            i,
            targetPos.x + v.x * postT * 0.95,
            targetPos.y + v.y * postT * 0.95 - 3.6 * postT * postT,
            targetPos.z + v.z * postT * 0.95
          );
        }
        spAttr.needsUpdate = true;
        sparkMat.opacity = Math.max(0, 1 - postT * 1.25);

        if (p > 0.80) {
          setLetterboxOn(false);
          setCalloutVisible(false);
        }
      }

      renderer.render(scene, camera);

      if (p < 1) {
        rafId = requestAnimationFrame(animate);
      } else if (!completed) {
        completed = true;
        onCompleteRef.current(event.id);
      }
    };

    rafId = requestAnimationFrame(animate);

    return () => {
      cancelAnimationFrame(rafId);
      window.removeEventListener('resize', handleResize);
      built.dispose();
      pbr.dispose();
      env.dispose();
      beamGeo.dispose();
      beamMat.dispose();
      innerBeamGeo.dispose();
      innerBeamMat.dispose();
      sparkGeo.dispose();
      sparkMat.dispose();
      chunkGeo.dispose();
      vMat.dispose();
      rimMat.dispose();
      slashMat1.dispose();
      slashMat2.dispose();
      ringMats.forEach((m) => m.dispose());
      bolts.forEach((b) => {
        b.line.geometry.dispose();
        (b.line.material as THREE.Material).dispose();
      });
      renderer.dispose();
      container.innerHTML = '';
    };
  }, [event]);

  if (!event) return null;

  const meta = WEAPON_BY_ID[event.weapon];

  return (
    <div className="cinema-overlay" aria-live="polite">
      <div className={`cinema-letterbox cinema-letterbox-top ${letterboxOn ? 'cinema-bar-active' : ''}`} />
      <div ref={mountRef} className="cinema-webgl-mount" />
      <div className={`cinema-letterbox cinema-letterbox-bottom ${letterboxOn ? 'cinema-bar-active' : ''}`} />

      {calloutVisible && (
        <div
          className="cinema-callout"
          style={{
            borderColor: meta.accentHex,
            boxShadow: `0 0 28px ${meta.accentHex}88`
          }}
        >
          <span className="cinema-callout-icon">{meta.icon}</span>
          <div>
            <div className="cinema-callout-title" style={{ color: meta.secondaryHex }}>
              {meta.callout}
            </div>
            <div className="cinema-callout-sub">
              {event.victimCount > 1 ? `${event.victimCount}× CAPTURE STRIKE!` : 'CAPTURED!'}
            </div>
          </div>
        </div>
      )}
    </div>
  );
};
