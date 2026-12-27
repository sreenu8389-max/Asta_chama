import {
  deleteDoc,
  doc,
  getDoc,
  onSnapshot,
  runTransaction,
  serverTimestamp,
  setDoc,
  type Unsubscribe
} from 'firebase/firestore';
import { db, detectClientPlatform, detectDeviceName, type ClientPlatform } from './firebase';

export interface ActiveDeviceSession {
  activeSessionId: string;
  platform: ClientPlatform;
  deviceName: string;
  premiumActive?: boolean;
  premiumPlanId?: string;
}

const SESSION_KEY = 'asta_chamma_device_session_id';

export function getOrCreateDeviceSessionId(): string {
  try {
    const existing = localStorage.getItem(SESSION_KEY);
    if (existing && existing.length >= 8 && existing.length <= 64) {
      return existing;
    }
    const raw =
      typeof crypto !== 'undefined' && 'randomUUID' in crypto
        ? crypto.randomUUID().replace(/-/g, '')
        : `${Date.now()}${Math.random().toString(36).slice(2, 14)}`;
    const next = `dev_${raw}`.slice(0, 60);
    localStorage.setItem(SESSION_KEY, next);
    return next;
  } catch {
    return `dev_${Date.now()}_${Math.random().toString(36).slice(2, 12)}`.slice(0, 60);
  }
}

export async function getActiveSession(uid: string): Promise<ActiveDeviceSession | null> {
  if (!db || !uid) return null;
  const snap = await getDoc(doc(db, 'userSessions', uid));
  if (!snap.exists()) return null;
  return snap.data() as ActiveDeviceSession;
}

export async function claimActiveSession(
  uid: string,
  sessionId: string
): Promise<void> {
  if (!db || !uid) return;
  const ref = doc(db, 'userSessions', uid);
  const existing = await getDoc(ref);
  const preserved: Partial<ActiveDeviceSession> = existing.exists()
    ? {
        ...(typeof existing.data().premiumActive === 'boolean'
          ? { premiumActive: existing.data().premiumActive as boolean }
          : {}),
        ...(typeof existing.data().premiumPlanId === 'string'
          ? { premiumPlanId: existing.data().premiumPlanId as string }
          : {})
      }
    : {};

  await setDoc(ref, {
    activeSessionId: sessionId.slice(0, 64),
    platform: detectClientPlatform(),
    deviceName: detectDeviceName(),
    updatedAt: serverTimestamp(),
    ...preserved
  });
}

export function observeActiveSession(
  uid: string,
  onChange: (session: ActiveDeviceSession | null) => void
): Unsubscribe {
  if (!db || !uid) return () => {};
  return onSnapshot(
    doc(db, 'userSessions', uid),
    (snap) => {
      onChange(snap.exists() ? (snap.data() as ActiveDeviceSession) : null);
    },
    () => {
      // Ignore transient listener errors or permission teardown during sign-out
    }
  );
}

export async function clearActiveSessionIfMatches(
  uid: string,
  sessionId: string
): Promise<void> {
  if (!db || !uid || !sessionId) return;
  const ref = doc(db, 'userSessions', uid);
  try {
    await runTransaction(db, async (tx) => {
      const snap = await tx.get(ref);
      if (snap.exists() && snap.data().activeSessionId === sessionId) {
        tx.delete(ref);
      }
    });
  } catch {
    try {
      await deleteDoc(ref);
    } catch {
      // Safe no-op if already signed out
    }
  }
}

export function formatPlatformLabel(platform: string): string {
  switch (platform.toUpperCase()) {
    case 'WINDOWS':
      return 'Windows PC';
    case 'WEB':
      return 'Web Browser';
    default:
      return 'Android';
  }
}
