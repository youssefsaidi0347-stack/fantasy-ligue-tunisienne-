import { initializeApp, getApps, getApp } from 'firebase/app';
import {
  GoogleAuthProvider,
  getAuth,
  getRedirectResult,
  onAuthStateChanged,
  signInWithPopup,
  signInWithRedirect,
  signOut,
  type User,
} from 'firebase/auth';
import {
  collection,
  doc,
  getDoc,
  getDocs,
  getFirestore,
  onSnapshot,
  serverTimestamp,
  setDoc,
  updateDoc,
  Timestamp,
} from 'firebase/firestore';
import type { Player, PrivateLeague, TeamMember, UserTeam } from '../types';
import { TOTAL_BUDGET_TND, normalizeClubKey, MAX_PLAYERS_PER_CLUB } from '../utils/format';
import { normalizeFormation } from '../utils/formations';
import {
  buildMembersByClub,
  normalizeClubCode,
  type RemoteClubLockConfig,
} from '../utils/clubMatchLocks';

const FIRESTORE_DATABASE_ID =
  import.meta.env.VITE_FIREBASE_DATABASE_ID ||
  'ai-studio-android-fantasyl-a2eb025f-23bc-4d82-bf35-b2bc5fa3305d';

const firebaseConfig = {
  apiKey: import.meta.env.VITE_FIREBASE_API_KEY || 'AIzaSyDLe0v7ysSldSjFzxpErjgaPUJMdsU6Ddk',
  authDomain: import.meta.env.VITE_FIREBASE_AUTH_DOMAIN || 'gen-lang-client-0125344119.firebaseapp.com',
  projectId: import.meta.env.VITE_FIREBASE_PROJECT_ID || 'gen-lang-client-0125344119',
  storageBucket:
    import.meta.env.VITE_FIREBASE_STORAGE_BUCKET || 'gen-lang-client-0125344119.firebasestorage.app',
  messagingSenderId: import.meta.env.VITE_FIREBASE_MESSAGING_SENDER_ID || '158309118212',
};

const app = getApps().length > 0 ? getApp() : initializeApp(firebaseConfig);
export const auth = getAuth(app);
export const db = getFirestore(app, FIRESTORE_DATABASE_ID);

const googleProvider = new GoogleAuthProvider();
googleProvider.setCustomParameters({ prompt: 'select_account' });

const SCHEMA_VERSION = 1;

function sanitizeId(raw: string, fallback: string): string {
  const cleaned = raw.replace(/[^a-zA-Z0-9_-]/g, '_').slice(0, 120);
  return cleaned.length > 0 ? cleaned : fallback;
}

function logFirestoreError(operation: string, path: string, err: unknown) {
  console.error(
    JSON.stringify({
      error: err instanceof Error ? err.message : String(err),
      operationType: operation,
      path,
      userId: auth.currentUser?.uid ?? null,
    })
  );
}

export function subscribeAuth(callback: (user: User | null) => void) {
  return onAuthStateChanged(auth, callback);
}

export async function handleRedirectSignInResult(): Promise<User | null> {
  try {
    const result = await getRedirectResult(auth);
    return result?.user ?? null;
  } catch (err) {
    console.warn('Redirect sign-in check failed:', err);
    return null;
  }
}

export async function signInWithGoogle(): Promise<User | null> {
  try {
    const result = await signInWithPopup(auth, googleProvider);
    return result.user;
  } catch (err: unknown) {
    const code = (err as { code?: string })?.code ?? '';
    if (
      code === 'auth/popup-blocked' ||
      code === 'auth/operation-not-supported-in-this-environment'
    ) {
      await signInWithRedirect(auth, googleProvider);
      return null;
    }
    throw err;
  }
}

export async function signOutFromGoogle(): Promise<void> {
  await signOut(auth);
}

export interface SyncOnLoginResult {
  source: 'cloud' | 'migrated-local' | 'initialized-default' | 'error';
  team?: UserTeam;
  leagues?: PrivateLeague[];
  errorMessage?: string;
}

export function subscribeClubLocks(
  onUpdate: (config: RemoteClubLockConfig | null) => void
): () => void {
  const ref = doc(db, 'app_config', 'club_locks');
  return onSnapshot(
    ref,
    (snap) => {
      if (!snap.exists()) {
        onUpdate(null);
        return;
      }
      const data = snap.data() as Record<string, unknown>;
      const lockAtMillisByClub: Record<string, number> = {};
      const kickoffAtMillisByClub: Record<string, number> = {};

      const toMillis = (v: unknown): number | null => {
        if (v instanceof Timestamp) return v.toMillis();
        if (typeof v === 'number' && Number.isFinite(v)) return v;
        return null;
      };

      if (data.locks && typeof data.locks === 'object') {
        for (const [k, v] of Object.entries(data.locks as Record<string, unknown>)) {
          const ms = toMillis(v);
          if (ms !== null) lockAtMillisByClub[normalizeClubCode(k)] = ms;
        }
      }
      if (data.kickoffs && typeof data.kickoffs === 'object') {
        for (const [k, v] of Object.entries(data.kickoffs as Record<string, unknown>)) {
          const ms = toMillis(v);
          if (ms !== null) kickoffAtMillisByClub[normalizeClubCode(k)] = ms;
        }
      }
      const updatedMs = toMillis(data.updatedAt) ?? 0;
      onUpdate({
        lockAtMillisByClub,
        kickoffAtMillisByClub,
        updatedAtMillis: updatedMs,
      });
    },
    (err) => {
      console.warn('Unable to observe app_config/club_locks:', err);
    }
  );
}


function buildValidMembers(
  rawMembers: unknown,
  playersById: Map<string, Player>
): TeamMember[] {
  if (!Array.isArray(rawMembers)) return [];
  const seen = new Set<string>();
  const clubCounts = new Map<string, number>();
  const result: TeamMember[] = [];

  rawMembers.forEach((item, idx) => {
    if (!item || typeof item !== 'object') return;
    const obj = item as Record<string, unknown>;
    const playerId = typeof obj.playerId === 'string' ? obj.playerId.trim() : '';
    if (!playerId || seen.has(playerId)) return;
    const player = playersById.get(playerId);
    if (!player) return;
    const clubKey = normalizeClubKey(player.clubCode);
    const count = clubCounts.get(clubKey) ?? 0;
    if (count >= MAX_PLAYERS_PER_CLUB) return;
    clubCounts.set(clubKey, count + 1);
    seen.add(playerId);
    result.push({
      playerId,
      isStarter: Boolean(obj.isStarter),
      slotOrder: typeof obj.slotOrder === 'number' ? obj.slotOrder : idx,
    });
  });

  return result;
}

async function upsertUserProfile(user: User) {
  const ref = doc(db, 'users', user.uid);
  const displayName = (user.displayName || user.email?.split('@')[0] || 'Entraîneur')
    .trim()
    .slice(0, 100) || 'Entraîneur';

  try {
    const existing = await getDoc(ref);
    if (existing.exists()) {
      const updates: Record<string, unknown> = {
        displayName,
        updatedAt: serverTimestamp(),
      };
      if (user.email) updates.email = user.email.slice(0, 200);
      if (user.photoURL) updates.photoUrl = user.photoURL.slice(0, 500);
      await updateDoc(ref, updates);
    } else {
      const data: Record<string, unknown> = {
        userId: user.uid,
        displayName,
        createdAt: serverTimestamp(),
        updatedAt: serverTimestamp(),
      };
      if (user.email) data.email = user.email.slice(0, 200);
      if (user.photoURL) data.photoUrl = user.photoURL.slice(0, 500);
      await setDoc(ref, data);
    }
  } catch (err) {
    logFirestoreError('WRITE', `users/${user.uid}`, err);
  }

  // Sync public manager profile (NO email/PII) and initial matchweek entry (points=0 if new)
  const googleName = (user.displayName ?? '').trim().slice(0, 100);
  const publicDisplayName =
    googleName.length > 0 && !googleName.includes('@')
      ? googleName
      : googleName.includes('@')
      ? googleName.split('@')[0].trim() || 'Entraîneur'
      : 'Entraîneur';
  const safePhoto =
    user.photoURL && user.photoURL.length <= 500 && /^https:\/\/[^\s]+$/.test(user.photoURL.trim())
      ? user.photoURL.trim()
      : null;

  try {
    const pubRef = doc(db, 'public_profiles', user.uid);
    const pubSnap = await getDoc(pubRef);
    if (pubSnap.exists()) {
      const updates: Record<string, unknown> = {
        displayName: publicDisplayName,
        updatedAt: serverTimestamp(),
      };
      if (safePhoto) updates.photoUrl = safePhoto;
      await updateDoc(pubRef, updates);
    } else {
      const data: Record<string, unknown> = {
        userId: user.uid,
        displayName: publicDisplayName,
        createdAt: serverTimestamp(),
        updatedAt: serverTimestamp(),
      };
      if (safePhoto) data.photoUrl = safePhoto;
      await setDoc(pubRef, data);
    }
  } catch (err) {
    logFirestoreError('WRITE', `public_profiles/${user.uid}`, err);
  }

  try {
    const entryRef = doc(db, 'leaderboards', 'mw_1', 'entries', user.uid);
    const entrySnap = await getDoc(entryRef);
    if (!entrySnap.exists()) {
      const payload: Record<string, unknown> = {
        userId: user.uid,
        displayName: publicDisplayName,
        matchweekNumber: 1,
        points: 0,
        validatedByAdmin: false,
        updatedAt: serverTimestamp(),
      };
      if (safePhoto) payload.photoUrl = safePhoto;
      await setDoc(entryRef, payload);
    }
  } catch (err) {
    logFirestoreError('WRITE', `leaderboards/mw_1/entries/${user.uid}`, err);
  }
}

/**
 * Non-destructive login sync:
 * 1. Always read `/users/{uid}/fantasy/team` FIRST.
 * 2. If cloud doc EXISTS -> restore cloud team & leagues (NEVER overwrite cloud!).
 * 3. If cloud doc DOES NOT exist -> safely migrate existing local team (if valid) or default team.
 */
export async function syncUserOnLogin(
  user: User,
  localTeam: UserTeam | null,
  defaultTeam: UserTeam,
  localLeagues: PrivateLeague[],
  playersById: Map<string, Player>,
  computeStarterPoints: (team: UserTeam) => { weeklyPoints: number; totalPoints: number }
): Promise<SyncOnLoginResult> {
  const uid = user.uid;
  await upsertUserProfile(user);

  const teamRef = doc(db, 'users', uid, 'fantasy', 'team');
  let teamSnap;
  try {
    teamSnap = await getDoc(teamRef);
  } catch (err) {
    logFirestoreError('GET', `users/${uid}/fantasy/team`, err);
    return {
      source: 'error',
      errorMessage: 'Impossible de contacter le cloud. Vos données locales restent intactes.',
    };
  }

  if (teamSnap.exists()) {
    try {
      const d = teamSnap.data();
      const restoredMembers = buildValidMembers(d.members, playersById);
      const validMembers = restoredMembers.length >= 11 ? restoredMembers : defaultTeam.members;
      const captainRaw = typeof d.captainPlayerId === 'string' ? d.captainPlayerId : '';
      const captainId = validMembers.some((m) => m.playerId === captainRaw)
        ? captainRaw
        : validMembers.find((m) => m.isStarter)?.playerId ?? validMembers[0]?.playerId ?? null;
      const viceRaw = typeof d.viceCaptainPlayerId === 'string' ? d.viceCaptainPlayerId : '';
      const viceId = validMembers.some((m) => m.playerId === viceRaw)
        ? viceRaw
        : validMembers.find((m) => m.isStarter && m.playerId !== captainId)?.playerId ?? captainId;

      const restoredTeam: UserTeam = {
        teamName:
          typeof d.teamName === 'string' && d.teamName.trim().length > 0
            ? d.teamName.trim().slice(0, 60)
            : defaultTeam.teamName,
        managerName:
          typeof d.managerName === 'string' && d.managerName.trim().length > 0
            ? d.managerName.trim().slice(0, 60)
            : defaultTeam.managerName,
        budgetTotalTnd:
          typeof d.budgetTotalTnd === 'number' && d.budgetTotalTnd >= 1_000_000
            ? Math.min(d.budgetTotalTnd, 200_000_000)
            : TOTAL_BUDGET_TND,
        formation: normalizeFormation(d.formation),
        captainPlayerId: captainId,
        viceCaptainPlayerId: viceId,
        freeTransfersRemaining:
          typeof d.freeTransfersRemaining === 'number'
            ? Math.max(0, Math.min(30, d.freeTransfersRemaining))
            : 2,
        members: validMembers,
      };

      // Restore private leagues from cloud if present
      let restoredLeagues: PrivateLeague[] | undefined;
      try {
        const leaguesSnap = await getDocs(collection(db, 'users', uid, 'leagues'));
        if (!leaguesSnap.empty) {
          restoredLeagues = leaguesSnap.docs.map((docSnap) => {
            const ld = docSnap.data();
            const members = Array.isArray(ld.members)
              ? (ld.members as Array<Record<string, unknown>>).map((m) => ({
                  managerName: typeof m.managerName === 'string' ? m.managerName : 'Entraîneur',
                  teamName: typeof m.teamName === 'string' ? m.teamName : 'Équipe',
                  weeklyPoints: typeof m.weeklyPoints === 'number' ? m.weeklyPoints : 0,
                  totalPoints: typeof m.totalPoints === 'number' ? m.totalPoints : 0,
                  isCurrentUser: Boolean(m.isCurrentUser),
                }))
              : [];
            return {
              id: docSnap.id,
              name: typeof ld.name === 'string' ? ld.name : 'Ma Ligue Privée',
              inviteCode: typeof ld.inviteCode === 'string' ? ld.inviteCode : 'TUN2026',
              adminName: typeof ld.adminName === 'string' ? ld.adminName : 'Entraîneur',
              createdAt: Date.now(),
              members,
            };
          });
        }
      } catch (err) {
        logFirestoreError('LIST', `users/${uid}/leagues`, err);
      }

      return { source: 'cloud', team: restoredTeam, leagues: restoredLeagues };
    } catch (err) {
      logFirestoreError('GET', `users/${uid}/fantasy/team`, err);
      return {
        source: 'error',
        errorMessage: 'Erreur lors de la restauration de votre compte cloud.',
      };
    }
  }

  // No cloud document yet -> migrate existing local team safely (never overwriting cloud)
  const hasLocalSquad = Boolean(localTeam && localTeam.members && localTeam.members.length >= 11);
  const teamToUpload = hasLocalSquad && localTeam ? localTeam : defaultTeam;
  const pts = computeStarterPoints(teamToUpload);
  const captainId =
    teamToUpload.captainPlayerId ||
    teamToUpload.members.find((m) => m.isStarter)?.playerId ||
    teamToUpload.members[0]?.playerId ||
    'unknown';
  const formation = normalizeFormation(teamToUpload.formation);
  const safeBudget = Math.max(
    1_000_000,
    Math.min(200_000_000, Math.round(teamToUpload.budgetTotalTnd || TOTAL_BUDGET_TND))
  );

  try {
    const membersSlice = teamToUpload.members.slice(0, 15);
    const membersByClub = buildMembersByClub(membersSlice, playersById);
    const captainClubCode = playersById.get(captainId)?.clubCode
      ? normalizeClubCode(playersById.get(captainId)!.clubCode)
      : undefined;
    const viceClubCode =
      teamToUpload.viceCaptainPlayerId && playersById.get(teamToUpload.viceCaptainPlayerId)?.clubCode
        ? normalizeClubCode(playersById.get(teamToUpload.viceCaptainPlayerId)!.clubCode)
        : undefined;

    const payload: Record<string, unknown> = {
      userId: uid,
      teamName: (teamToUpload.teamName || defaultTeam.teamName).trim().slice(0, 60) || 'Mon Équipe',
      managerName:
        (teamToUpload.managerName || user.displayName || 'Entraîneur').trim().slice(0, 60) ||
        'Entraîneur',
      formation,
      budgetTotalTnd: safeBudget,
      freeTransfersRemaining: Math.max(0, Math.min(30, Math.round(teamToUpload.freeTransfersRemaining))),
      captainPlayerId: captainId.slice(0, 128),
      weeklyPoints: Math.max(0, Math.min(5000, Math.round(pts.weeklyPoints))),
      totalPoints: Math.max(0, Math.min(50000, Math.round(pts.totalPoints))),
      members: membersSlice.map((m) => ({
        playerId: m.playerId,
        isStarter: Boolean(m.isStarter),
        slotOrder: Math.round(m.slotOrder),
      })),
      membersByClub,
      migratedFromLocal: hasLocalSquad,
      schemaVersion: SCHEMA_VERSION,
      createdAt: serverTimestamp(),
      updatedAt: serverTimestamp(),
    };
    if (captainClubCode) payload.captainClubCode = captainClubCode;
    if (teamToUpload.viceCaptainPlayerId) {
      payload.viceCaptainPlayerId = teamToUpload.viceCaptainPlayerId.slice(0, 128);
    }
    if (viceClubCode) payload.viceCaptainClubCode = viceClubCode;
    await setDoc(teamRef, payload);

    for (const lg of localLeagues) {
      await saveLeagueToCloud(uid, lg);
    }

    return {
      source: hasLocalSquad ? 'migrated-local' : 'initialized-default',
      team: teamToUpload,
      leagues: localLeagues,
    };
  } catch (err) {
    logFirestoreError('CREATE', `users/${uid}/fantasy/team`, err);
    return {
      source: 'error',
      errorMessage: 'Échec de la sauvegarde initiale dans le cloud.',
    };
  }
}

export interface SaveTeamResult {
  ok: boolean;
  permissionDenied?: boolean;
}

export async function saveTeamToCloud(
  uid: string,
  team: UserTeam,
  weeklyPoints: number,
  totalPoints: number,
  playersById?: Map<string, Player>
): Promise<SaveTeamResult> {
  const teamRef = doc(db, 'users', uid, 'fantasy', 'team');
  const formation = normalizeFormation(team.formation);
  const captainId =
    team.captainPlayerId ||
    team.members.find((m) => m.isStarter)?.playerId ||
    team.members[0]?.playerId ||
    'unknown';
  const membersSlice = team.members.slice(0, 15);
  const membersPayload = membersSlice.map((m) => ({
    playerId: m.playerId,
    isStarter: Boolean(m.isStarter),
    slotOrder: Math.round(m.slotOrder),
  }));
  const membersByClub = playersById ? buildMembersByClub(membersSlice, playersById) : undefined;
  const captainClubCode =
    playersById && playersById.get(captainId)?.clubCode
      ? normalizeClubCode(playersById.get(captainId)!.clubCode)
      : undefined;
  const viceClubCode =
    playersById &&
    team.viceCaptainPlayerId &&
    playersById.get(team.viceCaptainPlayerId)?.clubCode
      ? normalizeClubCode(playersById.get(team.viceCaptainPlayerId)!.clubCode)
      : undefined;

  try {
    const existing = await getDoc(teamRef);
    if (existing.exists()) {
      const updates: Record<string, unknown> = {
        teamName: (team.teamName || 'Mon Équipe').trim().slice(0, 60) || 'Mon Équipe',
        managerName: (team.managerName || 'Entraîneur').trim().slice(0, 60) || 'Entraîneur',
        formation,
        freeTransfersRemaining: Math.max(0, Math.min(30, Math.round(team.freeTransfersRemaining))),
        captainPlayerId: captainId.slice(0, 128),
        weeklyPoints: Math.max(0, Math.min(5000, Math.round(weeklyPoints))),
        totalPoints: Math.max(0, Math.min(50000, Math.round(totalPoints))),
        members: membersPayload,
        schemaVersion: SCHEMA_VERSION,
        updatedAt: serverTimestamp(),
      };
      if (membersByClub) updates.membersByClub = membersByClub;
      if (captainClubCode) updates.captainClubCode = captainClubCode;
      if (team.viceCaptainPlayerId) {
        updates.viceCaptainPlayerId = team.viceCaptainPlayerId.slice(0, 128);
      }
      if (viceClubCode) updates.viceCaptainClubCode = viceClubCode;
      await updateDoc(teamRef, updates);
    } else {
      const createData: Record<string, unknown> = {
        userId: uid,
        teamName: (team.teamName || 'Mon Équipe').trim().slice(0, 60) || 'Mon Équipe',
        managerName: (team.managerName || 'Entraîneur').trim().slice(0, 60) || 'Entraîneur',
        formation,
        budgetTotalTnd: Math.max(
          1_000_000,
          Math.min(200_000_000, Math.round(team.budgetTotalTnd || TOTAL_BUDGET_TND))
        ),
        freeTransfersRemaining: Math.max(0, Math.min(30, Math.round(team.freeTransfersRemaining))),
        captainPlayerId: captainId.slice(0, 128),
        weeklyPoints: Math.max(0, Math.min(5000, Math.round(weeklyPoints))),
        totalPoints: Math.max(0, Math.min(50000, Math.round(totalPoints))),
        members: membersPayload,
        migratedFromLocal: false,
        schemaVersion: SCHEMA_VERSION,
        createdAt: serverTimestamp(),
        updatedAt: serverTimestamp(),
      };
      if (membersByClub) createData.membersByClub = membersByClub;
      if (captainClubCode) createData.captainClubCode = captainClubCode;
      if (team.viceCaptainPlayerId) {
        createData.viceCaptainPlayerId = team.viceCaptainPlayerId.slice(0, 128);
      }
      if (viceClubCode) createData.viceCaptainClubCode = viceClubCode;
      await setDoc(teamRef, createData);
    }
    return { ok: true };
  } catch (err) {
    logFirestoreError('UPDATE', `users/${uid}/fantasy/team`, err);
    const code = (err as { code?: string })?.code ?? '';
    return { ok: false, permissionDenied: code === 'permission-denied' };
  }
}

export async function saveTransferToCloud(
  uid: string,
  transfer: {
    outPlayerId: string;
    outPlayerName: string;
    outClubCode?: string;
    inPlayerId: string;
    inPlayerName: string;
    inClubCode?: string;
    priceDeltaTnd?: number | null;
    matchweekNumber: number;
  }
): Promise<boolean> {
  if (transfer.outPlayerId === transfer.inPlayerId) return true;
  const now = Date.now();
  const docId = sanitizeId(`tr_${now}_${transfer.outPlayerId}_${transfer.inPlayerId}`, `tr_${now}`);
  const ref = doc(db, 'users', uid, 'transfers', docId);
  try {
    const payload: Record<string, unknown> = {
      userId: uid,
      outPlayerId: transfer.outPlayerId.slice(0, 128),
      outPlayerName: (transfer.outPlayerName || 'Joueur').trim().slice(0, 100),
      inPlayerId: transfer.inPlayerId.slice(0, 128),
      inPlayerName: (transfer.inPlayerName || 'Joueur').trim().slice(0, 100),
      matchweekNumber: Math.max(1, Math.min(38, Math.round(transfer.matchweekNumber))),
      timestampMillis: now,
      createdAt: serverTimestamp(),
    };
    if (transfer.outClubCode) payload.outClubCode = normalizeClubCode(transfer.outClubCode);
    if (transfer.inClubCode) payload.inClubCode = normalizeClubCode(transfer.inClubCode);
    if (typeof transfer.priceDeltaTnd === 'number') {
      payload.priceDeltaTnd = Math.round(transfer.priceDeltaTnd);
    }
    await setDoc(ref, payload);
    return true;
  } catch (err) {
    logFirestoreError('CREATE', `users/${uid}/transfers/${docId}`, err);
    return false;
  }
}

export async function saveLeagueToCloud(uid: string, league: PrivateLeague): Promise<boolean> {
  const docId = sanitizeId(`lg_${league.inviteCode.toUpperCase()}`, `lg_${league.id}`);
  const ref = doc(db, 'users', uid, 'leagues', docId);
  try {
    const existing = await getDoc(ref);
    const membersPayload = league.members.slice(0, 50).map((m) => ({
      managerName: (m.managerName || 'Entraîneur').trim().slice(0, 60),
      teamName: (m.teamName || 'Équipe').trim().slice(0, 60),
      weeklyPoints: Math.round(m.weeklyPoints || 0),
      totalPoints: Math.round(m.totalPoints || 0),
      isCurrentUser: Boolean(m.isCurrentUser),
    }));
    if (existing.exists()) {
      await updateDoc(ref, {
        name: (league.name || 'Ma Ligue Privée').trim().slice(0, 80),
        adminName: (league.adminName || 'Entraîneur').trim().slice(0, 60),
        members: membersPayload,
        updatedAt: serverTimestamp(),
      });
    } else {
      await setDoc(ref, {
        userId: uid,
        name: (league.name || 'Ma Ligue Privée').trim().slice(0, 80),
        inviteCode: (league.inviteCode || 'TUN2026').trim().slice(0, 20),
        adminName: (league.adminName || 'Entraîneur').trim().slice(0, 60),
        members: membersPayload,
        createdAt: serverTimestamp(),
        updatedAt: serverTimestamp(),
      });
    }
    return true;
  } catch (err) {
    logFirestoreError('WRITE', `users/${uid}/leagues/${docId}`, err);
    return false;
  }
}
