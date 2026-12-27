import { initializeApp, type FirebaseApp } from 'firebase/app';
import { getAuth, GoogleAuthProvider, type Auth } from 'firebase/auth';
import { getFirestore, type Firestore } from 'firebase/firestore';

export type ClientPlatform = 'ANDROID' | 'WEB' | 'WINDOWS';

const firebaseConfig = {
  apiKey: import.meta.env.VITE_FIREBASE_API_KEY || '',
  authDomain: import.meta.env.VITE_FIREBASE_AUTH_DOMAIN || '',
  projectId: import.meta.env.VITE_FIREBASE_PROJECT_ID || '',
  storageBucket: import.meta.env.VITE_FIREBASE_STORAGE_BUCKET || '',
  messagingSenderId: import.meta.env.VITE_FIREBASE_MESSAGING_SENDER_ID || '',
  appId: import.meta.env.VITE_FIREBASE_APP_ID || ''
};

export const databaseId =
  import.meta.env.VITE_FIREBASE_DATABASE_ID ||
  'ai-studio-android-jiggy-aec52404-4d50-4a7d-9de9-1262076266b6';

export const isFirebaseConfigured = Boolean(
  firebaseConfig.apiKey && firebaseConfig.projectId && firebaseConfig.appId
);

let app: FirebaseApp | null = null;
let auth: Auth | null = null;
let db: Firestore | null = null;

if (isFirebaseConfigured) {
  app = initializeApp(firebaseConfig);
  auth = getAuth(app);
  db = getFirestore(app, databaseId);
}

export const googleProvider = new GoogleAuthProvider();
export { app, auth, db };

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
