import { initializeApp, getApps, type FirebaseApp } from 'firebase/app';
import { getAuth, GoogleAuthProvider, type Auth } from 'firebase/auth';
import { getFirestore, type Firestore } from 'firebase/firestore';

export type ClientPlatform = 'ANDROID' | 'WEB' | 'WINDOWS';

export interface FirebaseWebConfig {
  apiKey: string;
  authDomain: string;
  projectId: string;
  storageBucket: string;
  messagingSenderId: string;
  appId: string;
  databaseId: string;
}

export const DEFAULT_DATABASE_ID =
  'ai-studio-android-jiggy-aec52404-4d50-4a7d-9de9-1262076266b6';

const CUSTOM_CONFIG_KEY = 'asta_chamma_firebase_web_config';

function readEnvConfig(): FirebaseWebConfig | null {
  const apiKey = import.meta.env.VITE_FIREBASE_API_KEY || '';
  const projectId = import.meta.env.VITE_FIREBASE_PROJECT_ID || '';
  const appId = import.meta.env.VITE_FIREBASE_APP_ID || '';
  if (!apiKey || !projectId || !appId) return null;
  return {
    apiKey,
    authDomain: import.meta.env.VITE_FIREBASE_AUTH_DOMAIN || `${projectId}.firebaseapp.com`,
    projectId,
    storageBucket: import.meta.env.VITE_FIREBASE_STORAGE_BUCKET || `${projectId}.firebasestorage.app`,
    messagingSenderId: import.meta.env.VITE_FIREBASE_MESSAGING_SENDER_ID || '',
    appId,
    databaseId: import.meta.env.VITE_FIREBASE_DATABASE_ID || DEFAULT_DATABASE_ID
  };
}

function readStoredConfig(): FirebaseWebConfig | null {
  try {
    const raw = localStorage.getItem(CUSTOM_CONFIG_KEY);
    if (!raw) return null;
    const parsed = JSON.parse(raw) as Partial<FirebaseWebConfig>;
    if (!parsed.apiKey || !parsed.projectId || !parsed.appId) return null;
    return {
      apiKey: parsed.apiKey.trim(),
      authDomain: (parsed.authDomain || `${parsed.projectId}.firebaseapp.com`).trim(),
      projectId: parsed.projectId.trim(),
      storageBucket: (parsed.storageBucket || `${parsed.projectId}.firebasestorage.app`).trim(),
      messagingSenderId: (parsed.messagingSenderId || '').trim(),
      appId: parsed.appId.trim(),
      databaseId: (parsed.databaseId || DEFAULT_DATABASE_ID).trim()
    };
  } catch {
    return null;
  }
}

export let activeConfig: FirebaseWebConfig | null = readEnvConfig() || readStoredConfig();
export let isFirebaseConfigured = Boolean(activeConfig);
export let databaseId = activeConfig?.databaseId || DEFAULT_DATABASE_ID;

export let app: FirebaseApp | null = null;
export let auth: Auth | null = null;
export let db: Firestore | null = null;

function initWithConfig(cfg: FirebaseWebConfig) {
  activeConfig = cfg;
  databaseId = cfg.databaseId || DEFAULT_DATABASE_ID;
  app = getApps().length > 0 ? getApps()[0] : initializeApp({
    apiKey: cfg.apiKey,
    authDomain: cfg.authDomain,
    projectId: cfg.projectId,
    storageBucket: cfg.storageBucket,
    messagingSenderId: cfg.messagingSenderId,
    appId: cfg.appId
  });
  auth = getAuth(app);
  db = getFirestore(app, databaseId);
  isFirebaseConfigured = true;
}

if (activeConfig) {
  initWithConfig(activeConfig);
}

/**
 * Loads optional `./firebase-config.json` served alongside web/dist on 123pdfworld.com
 * so Firebase can be connected even when GitHub Secrets were not provided at build time.
 */
export async function tryLoadRuntimeFirebaseConfig(): Promise<boolean> {
  if (isFirebaseConfigured) return true;
  try {
    const res = await fetch('./firebase-config.json', { cache: 'no-store' });
    if (!res.ok) return false;
    const cfg = (await res.json()) as Partial<FirebaseWebConfig>;
    if (!cfg.apiKey || !cfg.projectId || !cfg.appId) return false;
    initWithConfig({
      apiKey: cfg.apiKey,
      authDomain: cfg.authDomain || `${cfg.projectId}.firebaseapp.com`,
      projectId: cfg.projectId,
      storageBucket: cfg.storageBucket || `${cfg.projectId}.firebasestorage.app`,
      messagingSenderId: cfg.messagingSenderId || '',
      appId: cfg.appId,
      databaseId: cfg.databaseId || DEFAULT_DATABASE_ID
    });
    return true;
  } catch {
    return false;
  }
}

export function saveCustomFirebaseConfig(cfg: FirebaseWebConfig): void {
  localStorage.setItem(CUSTOM_CONFIG_KEY, JSON.stringify(cfg));
  window.location.reload();
}

export function clearCustomFirebaseConfig(): void {
  localStorage.removeItem(CUSTOM_CONFIG_KEY);
  window.location.reload();
}

export const googleProvider = new GoogleAuthProvider();

export function detectClientPlatform(): ClientPlatform {
  if (typeof window !== 'undefined' && window.astaDesktop?.platform === 'WINDOWS') {
    return 'WINDOWS';
  }
  return 'WEB';
}

export function detectDeviceName(): string {
  if (typeof window !== 'undefined' && window.astaDesktop?.deviceName) {
    return window.astaDesktop.deviceName.slice(0, 60);
  }
  if (typeof navigator !== 'undefined') {
    const ua = navigator.userAgent;
    if (ua.includes('Edg/')) return 'Edge Browser';
    if (ua.includes('Chrome/')) return 'Chrome Browser';
    if (ua.includes('Firefox/')) return 'Firefox Browser';
    if (ua.includes('Safari/')) return 'Safari Browser';
  }
  return 'Web Browser';
}
