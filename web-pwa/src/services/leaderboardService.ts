import type { User } from 'firebase/auth';
import {
  collection,
  doc,
  getCountFromServer,
  getDoc,
  getDocs,
  limit,
  onSnapshot,
  orderBy,
  query,
  serverTimestamp,
  setDoc,
  startAfter,
  updateDoc,
  where,
  type DocumentData,
  type DocumentSnapshot,
  type QueryDocumentSnapshot,
} from 'firebase/firestore';
import { db } from './firebase';

export const MIN_MATCHWEEK = 1;
export const MAX_MATCHWEEK = 30;
export const FANTASY_START_MATCHWEEK = 13;
export const TOP_LIMIT = 500;
export const PAGE_SIZE = 100;
export const MAX_POINTS = 5000;

export interface GlobalLeaderboardEntry {
  userId: string;
  displayName: string;
  photoUrl: string | null;
  matchweekNumber: number;
  points: number;
  validatedByAdmin: boolean;
}

export interface RankedLeaderboardEntry {
  rank: number;
  entry: GlobalLeaderboardEntry;
}

export interface LeaderboardPageResult {
  entries: GlobalLeaderboardEntry[];
  lastDoc: QueryDocumentSnapshot<DocumentData> | null;
  hasMore: boolean;
}

export interface MyRankingResult {
  entry: GlobalLeaderboardEntry | null;
  rank: number | null;
  isOutsideTop500: boolean;
  errorMessage?: string;
}

export function isValidMatchweek(mw: number): boolean {
  return Number.isInteger(mw) && mw >= MIN_MATCHWEEK && mw <= MAX_MATCHWEEK;
}

export function matchweekId(mw: number): string {
  if (!isValidMatchweek(mw)) {
    throw new Error(`Invalid matchweek: ${mw}`);
  }
  return `mw_${mw}`;
}

/**
 * Uses the exact Google displayName and NEVER falls back to an email address.
 */
export function resolveGoogleDisplayName(raw: string | null | undefined): string {
  const cleaned = (raw ?? '').trim().slice(0, 100);
  if (!cleaned) return 'Entraîneur';
  if (cleaned.includes('@')) {
    return cleaned.split('@')[0].trim() || 'Entraîneur';
  }
  return cleaned;
}

export function sanitizeHttpsPhotoUrl(raw: string | null | undefined): string | null {
  const trimmed = (raw ?? '').trim();
  if (!trimmed || trimmed.length > 500) return null;
  return /^https:\/\/[^\s]+$/.test(trimmed) ? trimmed : null;
}

export function rankLeaderboardEntries(entries: GlobalLeaderboardEntry[]): RankedLeaderboardEntry[] {
  return [...entries]
    .sort((a, b) => {
      if (b.points !== a.points) return b.points - a.points;
      return a.userId.localeCompare(b.userId);
    })
    .slice(0, TOP_LIMIT)
    .map((entry, idx) => ({ rank: idx + 1, entry }));
}

function parseEntry(
  snap: DocumentSnapshot<DocumentData>,
  fallbackMw: number
): GlobalLeaderboardEntry | null {
  const data = snap.data();
  if (!data) return null;
  const userId =
    typeof data.userId === 'string' && data.userId.trim() ? data.userId.trim() : snap.id;
  const displayName = resolveGoogleDisplayName(
    typeof data.displayName === 'string' ? data.displayName : null
  );
  const photoUrl = sanitizeHttpsPhotoUrl(
    typeof data.photoUrl === 'string' ? data.photoUrl : null
  );
  const rawPts = typeof data.points === 'number' && Number.isFinite(data.points) ? data.points : 0;
  const points = Math.max(0, Math.min(MAX_POINTS, Math.round(rawPts)));
  const rawMw =
    typeof data.matchweekNumber === 'number' && Number.isFinite(data.matchweekNumber)
      ? Math.round(data.matchweekNumber)
      : fallbackMw;
  const matchweekNumber = Math.max(MIN_MATCHWEEK, Math.min(MAX_MATCHWEEK, rawMw));
  return {
    userId,
    displayName,
    photoUrl,
    matchweekNumber,
    points,
    validatedByAdmin: Boolean(data.validatedByAdmin),
  };
}

/**
 * Syncs email-free public profile with exact Google displayName.
 */
export async function syncPublicProfile(user: User): Promise<void> {
  const ref = doc(db, 'public_profiles', user.uid);
  const displayName = resolveGoogleDisplayName(user.displayName);
  const photoUrl = sanitizeHttpsPhotoUrl(user.photoURL);
  const snap = await getDoc(ref);

  if (snap.exists()) {
    const updates: Record<string, unknown> = {
      displayName,
      updatedAt: serverTimestamp(),
    };
    if (photoUrl) updates.photoUrl = photoUrl;
    await updateDoc(ref, updates);
  } else {
    const payload: Record<string, unknown> = {
      userId: user.uid,
      displayName,
      createdAt: serverTimestamp(),
      updatedAt: serverTimestamp(),
    };
    if (photoUrl) payload.photoUrl = photoUrl;
    await setDoc(ref, payload);
  }
}

/**
 * Registers the user in a matchweek with points = 0 and validatedByAdmin = false
 * if missing. If already present, updates ONLY displayName/photoUrl/updatedAt.
 */
export async function ensureLeaderboardEntry(user: User, mw: number): Promise<void> {
  if (!isValidMatchweek(mw)) return;
  const ref = doc(db, 'leaderboards', matchweekId(mw), 'entries', user.uid);
  const displayName = resolveGoogleDisplayName(user.displayName);
  const photoUrl = sanitizeHttpsPhotoUrl(user.photoURL);
  const snap = await getDoc(ref);

  if (snap.exists()) {
    const d = snap.data();
    const curName = typeof d.displayName === 'string' ? d.displayName.trim() : '';
    const curPhoto = typeof d.photoUrl === 'string' ? d.photoUrl : null;
    if (curName !== displayName || (photoUrl && curPhoto !== photoUrl)) {
      const updates: Record<string, unknown> = {
        displayName,
        updatedAt: serverTimestamp(),
      };
      if (photoUrl) updates.photoUrl = photoUrl;
      await updateDoc(ref, updates);
    }
  } else {
    const payload: Record<string, unknown> = {
      userId: user.uid,
      displayName,
      matchweekNumber: mw,
      points: 0,
      validatedByAdmin: false,
      updatedAt: serverTimestamp(),
    };
    if (photoUrl) payload.photoUrl = photoUrl;
    await setDoc(ref, payload);
  }
}

export function subscribeTopLeaderboard(
  mw: number,
  limitCount: number,
  onData: (res: LeaderboardPageResult) => void,
  onError: (err: unknown) => void
): () => void {
  const safeLimit = Math.max(1, Math.min(TOP_LIMIT, Math.round(limitCount)));
  const colRef = collection(db, 'leaderboards', matchweekId(mw), 'entries');
  const q = query(colRef, orderBy('points', 'desc'), limit(safeLimit));

  return onSnapshot(
    q,
    (snap) => {
      const docs = snap.docs;
      const entries = docs
        .map((d) => parseEntry(d, mw))
        .filter((item): item is GlobalLeaderboardEntry => item !== null);
      const hasMore = docs.length >= safeLimit && docs.length < TOP_LIMIT;
      onData({
        entries,
        lastDoc: docs.length > 0 ? docs[docs.length - 1] : null,
        hasMore,
      });
    },
    (err) => {
      console.error('Leaderboard listener error:', err);
      onError(err);
    }
  );
}

export function subscribeMatchweekValidated(
  mw: number,
  onChange: (validated: boolean) => void
): () => void {
  const ref = doc(db, 'leaderboards', matchweekId(mw));
  return onSnapshot(
    ref,
    (snap) => {
      onChange(snap.exists() && snap.data()?.isValidated === true);
    },
    () => onChange(false)
  );
}

export async function fetchNextLeaderboardPage(
  mw: number,
  lastDoc: QueryDocumentSnapshot<DocumentData> | null,
  currentCount: number,
  pageSize = PAGE_SIZE
): Promise<LeaderboardPageResult> {
  if (!lastDoc || currentCount >= TOP_LIMIT) {
    return { entries: [], lastDoc, hasMore: false };
  }
  const remaining = Math.max(1, TOP_LIMIT - currentCount);
  const fetchLimit = Math.min(pageSize, remaining);
  const colRef = collection(db, 'leaderboards', matchweekId(mw), 'entries');
  const q = query(colRef, orderBy('points', 'desc'), startAfter(lastDoc), limit(fetchLimit));
  const snap = await getDocs(q);
  const docs = snap.docs;
  const entries = docs
    .map((d) => parseEntry(d, mw))
    .filter((item): item is GlobalLeaderboardEntry => item !== null);
  const totalAfter = currentCount + entries.length;
  return {
    entries,
    lastDoc: docs.length > 0 ? docs[docs.length - 1] : lastDoc,
    hasMore: docs.length >= fetchLimit && totalAfter < TOP_LIMIT,
  };
}

/**
 * Fetches current user's exact rank using Firestore server-side count aggregation,
 * so users outside the Top 500 still see their true rank in MY RANKING.
 */
export async function fetchMyRanking(mw: number, uid: string): Promise<MyRankingResult> {
  try {
    const entryRef = doc(db, 'leaderboards', matchweekId(mw), 'entries', uid);
    const snap = await getDoc(entryRef);
    if (!snap.exists()) {
      return { entry: null, rank: null, isOutsideTop500: false };
    }
    const entry = parseEntry(snap, mw);
    if (!entry) {
      return { entry: null, rank: null, isOutsideTop500: false };
    }

    const colRef = collection(db, 'leaderboards', matchweekId(mw), 'entries');
    const higherSnap = await getCountFromServer(query(colRef, where('points', '>', entry.points)));
    const rank = Math.max(1, higherSnap.data().count + 1);
    return {
      entry,
      rank,
      isOutsideTop500: rank > TOP_LIMIT,
    };
  } catch (err) {
    console.error('fetchMyRanking failed:', err);
    return {
      entry: null,
      rank: null,
      isOutsideTop500: false,
      errorMessage: 'Impossible de calculer votre rang actuellement.',
    };
  }
}

/**
 * Verified-admin-only operation (enforced by Firestore Security Rules).
 */
export async function setOfficialPointsAsAdmin(params: {
  matchweek: number;
  targetUid: string;
  targetDisplayName?: string;
  points: number;
  validateMatchweek: boolean;
}): Promise<void> {
  const { matchweek, targetDisplayName, validateMatchweek } = params;
  const cleanUid = params.targetUid.trim();
  if (!isValidMatchweek(matchweek)) {
    throw new Error('Journée invalide (1 à 30).');
  }
  if (!/^[a-zA-Z0-9_-]{1,128}$/.test(cleanUid)) {
    throw new Error('UID Google invalide.');
  }
  const safePoints = Math.max(0, Math.min(MAX_POINTS, Math.round(params.points)));

  const ref = doc(db, 'leaderboards', matchweekId(matchweek), 'entries', cleanUid);
  const existing = await getDoc(ref);

  if (existing.exists()) {
    const updates: Record<string, unknown> = {
      points: safePoints,
      validatedByAdmin: true,
      updatedAt: serverTimestamp(),
    };
    if (targetDisplayName && targetDisplayName.trim()) {
      updates.displayName = resolveGoogleDisplayName(targetDisplayName);
    }
    await updateDoc(ref, updates);
  } else {
    let profileName: string | null = null;
    let profilePhoto: string | null = null;
    try {
      const pub = await getDoc(doc(db, 'public_profiles', cleanUid));
      if (pub.exists()) {
        const pd = pub.data();
        if (typeof pd.displayName === 'string') profileName = pd.displayName;
        if (typeof pd.photoUrl === 'string') profilePhoto = pd.photoUrl;
      }
    } catch {
      // optional lookup
    }
    const payload: Record<string, unknown> = {
      userId: cleanUid,
      displayName: resolveGoogleDisplayName(targetDisplayName?.trim() || profileName),
      matchweekNumber: matchweek,
      points: safePoints,
      validatedByAdmin: true,
      updatedAt: serverTimestamp(),
    };
    const safePhoto = sanitizeHttpsPhotoUrl(profilePhoto);
    if (safePhoto) payload.photoUrl = safePhoto;
    await setDoc(ref, payload);
  }

  if (validateMatchweek) {
    await setDoc(doc(db, 'leaderboards', matchweekId(matchweek)), {
      matchweekNumber: matchweek,
      isValidated: true,
      updatedAt: serverTimestamp(),
    });
  }
}
