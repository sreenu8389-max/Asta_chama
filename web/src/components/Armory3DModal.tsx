import React, { useEffect, useRef, useState } from 'react';
import * as THREE from 'three';
import { OrbitControls } from 'three/examples/jsm/controls/OrbitControls.js';
import { createProceduralPbrPack, createStudioEnvironment } from '../three/pbrAssets';
import { buildWeaponModel } from '../three/weaponModels';
import {
  ALL_WEAPONS,
  WEAPON_BY_ID,
  type CaptureWeaponId,
  type ResolvedWeaponId
} from '../three/weaponTypes';

type LightingPreset = 'ROYAL_STUDIO' | 'STORM_NIGHT' | 'GOLDEN_HOUR';

interface Armory3DModalProps {
  selectedWeapon: CaptureWeaponId;
  onSelectWeapon: (weapon: CaptureWeaponId) => void;
  onPreviewStrike: (weapon: ResolvedWeaponId) => void;
  onClose: () => void;
}

export const Armory3DModal: React.FC<Armory3DModalProps> = ({
  selectedWeapon,
  onSelectWeapon,
  onPreviewStrike,
  onClose
}) => {
  const mountRef = useRef<HTMLDivElement | null>(null);
  const [inspectId, setInspectId] = useState<ResolvedWeaponId>(
    selectedWeapon === 'RANDOM' ? 'STORM_HAMMER' : selectedWeapon
  );
  const [autoRotate, setAutoRotate] = useState(true);
  const [lighting, setLighting] = useState<LightingPreset>('ROYAL_STUDIO');
  const [webglError, setWebglError] = useState(false);

  const autoRotateRef = useRef(autoRotate);
  autoRotateRef.current = autoRotate;

  useEffect(() => {
    const container = mountRef.current;
    if (!container) return;

    let renderer: THREE.WebGLRenderer;
    try {
      renderer = new THREE.WebGLRenderer({ antialias: true, alpha: true });
    } catch {
      setWebglError(true);
      return;
    }

    const width = container.clientWidth || 720;
    const height = container.clientHeight || 420;
    renderer.setPixelRatio(Math.min(window.devicePixelRatio || 1, 2));
    renderer.setSize(width, height);
    renderer.toneMapping = THREE.ACESFilmicToneMapping;
    renderer.toneMappingExposure = 1.2;
    renderer.shadowMap.enabled = true;
    renderer.shadowMap.type = THREE.PCFSoftShadowMap;
    container.innerHTML = '';
    container.appendChild(renderer.domElement);

    const scene = new THREE.Scene();
    const env = createStudioEnvironment(renderer);
    scene.environment = env.envMap;

    const camera = new THREE.PerspectiveCamera(40, width / height, 0.1, 100);
    camera.position.set(0.9, 1.3, 4.6);

    const controls = new OrbitControls(camera, renderer.domElement);
    controls.enableDamping = true;
    controls.dampingFactor = 0.06;
    controls.minDistance = 2.0;
    controls.maxDistance = 8.5;
    controls.target.set(0, 0.1, 0);
    controls.update();

    const pbr = createProceduralPbrPack();
    const meta = WEAPON_BY_ID[inspectId];
    const accent = new THREE.Color(meta.accentHex);

    // Studio lighting preset
    const hemiColors =
      lighting === 'STORM_NIGHT'
        ? [0x93c5fd, 0x0f172a, 0.65]
        : lighting === 'GOLDEN_HOUR'
          ? [0xffedd5, 0x451a03, 0.9]
          : [0xfffbeb, 0x1c1917, 0.8];
    const keyColor =
      lighting === 'STORM_NIGHT' ? 0xdbeafe : lighting === 'GOLDEN_HOUR' ? 0xfdba74 : 0xfff3c4;
    const rimIntensity = lighting === 'STORM_NIGHT' ? 3.8 : 2.6;

    const hemi = new THREE.HemisphereLight(hemiColors[0], hemiColors[1], hemiColors[2]);
    scene.add(hemi);

    const keyLight = new THREE.DirectionalLight(keyColor, 2.5);
    keyLight.position.set(5, 7, 6);
    keyLight.castShadow = true;
    scene.add(keyLight);

    const rimLight = new THREE.DirectionalLight(accent, rimIntensity);
    rimLight.position.set(-6, 3, -5);
    scene.add(rimLight);

    const fillPoint = new THREE.PointLight(accent, 2.2, 12);
    fillPoint.position.set(0, 0.4, 2.0);
    scene.add(fillPoint);

    // Carved marble & gold turntable pedestal
    const pedestalGroup = new THREE.Group();
    const marbleMat = new THREE.MeshStandardMaterial({
      map: pbr.pedestalAlbedo,
      bumpMap: pbr.pedestalBump,
      bumpScale: 0.03,
      roughness: 0.35,
      metalness: 0.35
    });
    const goldMat = new THREE.MeshStandardMaterial({
      map: pbr.goldAlbedo,
      bumpMap: pbr.goldBump,
      bumpScale: 0.02,
      roughness: 0.2,
      metalness: 0.95
    });
    const disc = new THREE.Mesh(new THREE.CylinderGeometry(1.45, 1.65, 0.32, 48), marbleMat);
    disc.position.y = -1.52;
    disc.receiveShadow = true;
    pedestalGroup.add(disc);
    const ring = new THREE.Mesh(new THREE.TorusGeometry(1.46, 0.035, 12, 48), goldMat);
    ring.rotation.x = Math.PI / 2;
    ring.position.y = -1.36;
    pedestalGroup.add(ring);
    const glowRing = new THREE.Mesh(
      new THREE.TorusGeometry(1.05, 0.018, 10, 48),
      new THREE.MeshBasicMaterial({
        color: accent,
        transparent: true,
        opacity: 0.85,
        blending: THREE.AdditiveBlending
      })
    );
    glowRing.rotation.x = Math.PI / 2;
    glowRing.position.y = -1.35;
    pedestalGroup.add(glowRing);
    scene.add(pedestalGroup);

    // Ambient floating dust motes
    const moteCount = 48;
    const motePos = new Float32Array(moteCount * 3);
    for (let i = 0; i < moteCount; i++) {
      motePos[i * 3] = (Math.random() - 0.5) * 6;
      motePos[i * 3 + 1] = (Math.random() - 0.5) * 4;
      motePos[i * 3 + 2] = (Math.random() - 0.5) * 6;
    }
    const moteGeo = new THREE.BufferGeometry();
    moteGeo.setAttribute('position', new THREE.BufferAttribute(motePos, 3));
    const moteMat = new THREE.PointsMaterial({
      color: accent,
      size: 0.06,
      transparent: true,
      opacity: 0.75,
      blending: THREE.AdditiveBlending
    });
    const motes = new THREE.Points(moteGeo, moteMat);
    scene.add(motes);

    // Build showcased weapon
    const built = buildWeaponModel(inspectId, pbr);
    built.group.position.y = 0.08;
    built.group.rotation.z = inspectId === 'COSMIC_BEAM' ? 0 : -0.25;
    scene.add(built.group);

    const resizeObserver = new ResizeObserver(() => {
      if (!container) return;
      const w = container.clientWidth || 720;
      const h = container.clientHeight || 420;
      camera.aspect = w / h;
      camera.updateProjectionMatrix();
      renderer.setSize(w, h);
    });
    resizeObserver.observe(container);

    const clock = new THREE.Clock();
    let rafId = 0;
    const tick = () => {
      const dt = clock.getDelta();
      const t = clock.elapsedTime;
      if (autoRotateRef.current) {
        built.group.rotation.y += dt * 0.7;
      }
      built.group.position.y = 0.08 + Math.sin(t * 2.1) * 0.09;
      motes.rotation.y = t * 0.06;
      controls.update();
      renderer.render(scene, camera);
      rafId = requestAnimationFrame(tick);
    };
    rafId = requestAnimationFrame(tick);

    return () => {
      cancelAnimationFrame(rafId);
      resizeObserver.disconnect();
      controls.dispose();
      built.dispose();
      pbr.dispose();
      env.dispose();
      marbleMat.dispose();
      goldMat.dispose();
      disc.geometry.dispose();
      ring.geometry.dispose();
      glowRing.geometry.dispose();
      (glowRing.material as THREE.Material).dispose();
      moteGeo.dispose();
      moteMat.dispose();
      renderer.dispose();
      container.innerHTML = '';
    };
  }, [inspectId, lighting]);

  const activeMeta = WEAPON_BY_ID[inspectId];

  return (
    <div className="modal-backdrop" role="dialog" aria-modal="true" aria-label="3D Capture Armory">
      <div className={`armory-modal armory-bg-${lighting.toLowerCase()}`}>
        {/* Zero-occlusion minimal top HUD */}
        <div className="armory-hud-top">
          <div>
            <h3>3D Heroic Armory</h3>
            <p className="muted-xs">Drag to orbit · Scroll to zoom · Procedural Studio PBR</p>
          </div>
          <div className="row-inline">
            <button
              type="button"
              className={`chip chip-sm ${autoRotate ? 'chip-active' : ''}`}
              onClick={() => setAutoRotate((v) => !v)}
            >
              {autoRotate ? 'Spin: ON' : 'Spin: OFF'}
            </button>
            <button
              type="button"
              className="chip chip-sm"
              onClick={() =>
                setLighting((cur) =>
                  cur === 'ROYAL_STUDIO'
                    ? 'STORM_NIGHT'
                    : cur === 'STORM_NIGHT'
                      ? 'GOLDEN_HOUR'
                      : 'ROYAL_STUDIO'
                )
              }
            >
              {lighting === 'ROYAL_STUDIO'
                ? 'Studio Light'
                : lighting === 'STORM_NIGHT'
                  ? 'Storm Night'
                  : 'Golden Hour'}
            </button>
            <button type="button" className="chip chip-sm" onClick={onClose}>
              Close
            </button>
          </div>
        </div>

        {/* Unobstructed full-bleed WebGL stage */}
        <div className="armory-stage">
          {webglError ? (
            <div className="armory-fallback">
              <span style={{ fontSize: '3rem' }}>{activeMeta.icon}</span>
              <p>WebGL 3D preview is unavailable in this browser. Weapon strikes still run with sound effects.</p>
            </div>
          ) : (
            <div ref={mountRef} className="armory-canvas" />
          )}

          {/* Lightweight floating weapon caption */}
          <div className="armory-floating-caption">
            <strong style={{ color: activeMeta.secondaryHex }}>
              {activeMeta.icon} {activeMeta.label}
            </strong>
            <span>{activeMeta.tagline}</span>
          </div>
        </div>

        {/* Compact bottom selector + actions */}
        <div className="armory-hud-bottom">
          <div className="row" style={{ marginBottom: 8 }}>
            <button
              type="button"
              className={`chip chip-sm ${selectedWeapon === 'RANDOM' ? 'chip-active' : ''}`}
              onClick={() => onSelectWeapon('RANDOM')}
            >
              🎲 Random All
            </button>
            {ALL_WEAPONS.map((w) => (
              <button
                key={w.id}
                type="button"
                className={`chip chip-sm ${inspectId === w.id ? 'chip-active' : ''}`}
                onClick={() => setInspectId(w.id)}
              >
                {w.icon} {w.shortLabel}
              </button>
            ))}
          </div>
          <div className="row-inline" style={{ justifyContent: 'space-between' }}>
            <button
              type="button"
              className="btn btn-outline btn-sm"
              onClick={() => onPreviewStrike(inspectId)}
            >
              Preview Movie Strike
            </button>
            <button
              type="button"
              className="btn btn-gold btn-sm"
              onClick={() => onSelectWeapon(inspectId)}
            >
              {selectedWeapon === inspectId ? `✓ Equipped: ${activeMeta.shortLabel}` : `Equip ${activeMeta.label}`}
            </button>
          </div>
        </div>
      </div>
    </div>
  );
};
