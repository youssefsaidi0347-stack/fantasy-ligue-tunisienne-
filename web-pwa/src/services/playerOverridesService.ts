import {
  collection,
  doc,
  onSnapshot,
  serverTimestamp,
  setDoc,
  type Unsubscribe,
} from 'firebase/firestore';
import { auth, db } from './firebase';
import { ADMIN_EMAIL } from './versionManager';
import type { Player } from '../types';

export const PLAYER_OVERRIDES_COLLECTION = 'player_overrides';
export const MIN_OFFICIAL_PRICE_TND = 2_000_000;
export const MAX_OFFICIAL_PRICE_TND = 12_000_000;
export const OFFICIAL_PRICE_STEP_TND = 500_000;

const PLAYER_ID_REGEX = /^[a-z]{2,5}_(gk|def|mid|fwd)_[0-9]{2}$/;
const COMPOUND_PREFIXES = new Set(['ben', 'el', 'aït', 'ait', 'abdel', 'dia']);

export interface PlayerOverride {
  playerId: string;
  name: string;
  shortName: string;
  priceTnd: number;
  updatedBy: string;
}

export function isValidPlayerOverrideId(playerId: string): boolean {
  return playerId.length >= 8 && playerId.length <= 40 && PLAYER_ID_REGEX.test(playerId);
}

export function deriveShortName(fullName: string): string {
  const parts = fullName.trim().split(/\s+/).filter(Boolean);
  if (parts.length === 0) return '';
  let raw: string;
  if (parts.length === 1) {
    raw = parts[0];
  } else if (parts.length >= 3 && COMPOUND_PREFIXES.has(parts[parts.length - 2].toLowerCase())) {
    raw = `${parts[parts.length - 2]} ${parts[parts.length - 1]}`;
  } else {
    raw = parts[parts.length - 1];
  }
  return raw.slice(0, 40);
}

export function parseMillionsToTnd(rawInput: string): number | null {
  const normalized = rawInput.trim().replace(',', '.');
  if (!normalized) return null;
  const num = Number(normalized);
  if (!Number.isFinite(num)) return null;
  return Math.round(num * 1_000_000);
}

export function validatePlayerOverride(
  playerId: string,
  name: string,
  shortName: string,
  priceTnd: number
): string | null {
  if (!isValidPlayerOverrideId(playerId)) {
    return `Identifiant joueur invalide : ${playerId}`;
  }
  const cleanName = name.trim();
  if (cleanName.length < 2 || cleanName.length > 80) {
    return 'Le nom complet doit contenir entre 2 et 80 caractères.';
  }
  const cleanShort = shortName.trim();
  if (cleanShort.length < 1 || cleanShort.length > 40) {
    return 'Le nom court doit contenir entre 1 et 40 caractères.';
  }
  if (
    !Number.isInteger(priceTnd) ||
    priceTnd < MIN_OFFICIAL_PRICE_TND ||
    priceTnd > MAX_OFFICIAL_PRICE_TND
  ) {
    return 'Le prix doit être compris entre 2,0 M et 12,0 M TND.';
  }
  if (priceTnd % OFFICIAL_PRICE_STEP_TND !== 0) {
    return 'Le prix doit être un multiple de 0,5 M TND.';
  }
  return null;
}

/**
 * Applies verified Firestore overrides strictly to name, shortName, and priceTnd.
 * Preserves ID, club, clubCode, clubColor, position, stats, points, and roster size.
 */
export function applyPlayerOverrides(
  players: Player[],
  overrides: ReadonlyMap<string, PlayerOverride>
): Player[] {
  if (overrides.size === 0) return players;
  let changed = false;
  const next = players.map((p) => {
    const ov = overrides.get(p.id);
    if (!ov) return p;
    if (p.name === ov.name && p.shortName === ov.shortName && p.priceTnd === ov.priceTnd) {
      return p;
    }
    changed = true;
    return {
      ...p,
      name: ov.name,
      shortName: ov.shortName,
      priceTnd: ov.priceTnd,
    };
  });
  return changed ? next : players;
}

export function subscribePlayerOverrides(
  onUpdate: (overrides: Map<string, PlayerOverride>) => void,
  onError?: (err: unknown) => void
): Unsubscribe {
  return onSnapshot(
    collection(db, PLAYER_OVERRIDES_COLLECTION),
    (snapshot) => {
      const map = new Map<string, PlayerOverride>();
      for (const d of snapshot.docs) {
        const data = d.data();
        const name = typeof data.name === 'string' ? data.name.trim() : '';
        const shortName = typeof data.shortName === 'string' ? data.shortName.trim() : '';
        const priceTnd = typeof data.priceTnd === 'number' ? data.priceTnd : NaN;
        const updatedBy = typeof data.updatedBy === 'string' ? data.updatedBy : '';
        if (validatePlayerOverride(d.id, name, shortName, priceTnd) === null) {
          map.set(d.id, { playerId: d.id, name, shortName, priceTnd, updatedBy });
        }
      }
      onUpdate(map);
    },
    (err) => {
      console.warn('player_overrides subscription error:', err);
      onError?.(err);
    }
  );
}

export async function savePlayerOverrideAsAdmin(
  playerId: string,
  name: string,
  shortName: string,
  priceTnd: number
): Promise<PlayerOverride> {
  const user = auth.currentUser;
  if (!user) {
    throw new Error('Vous devez être connecté avec le compte administrateur.');
  }
  const email = (user.email ?? '').trim().toLowerCase();
  if (email !== ADMIN_EMAIL || !user.emailVerified) {
    throw new Error(
      `Accès refusé : seul le compte administrateur vérifié (${ADMIN_EMAIL}) peut modifier un joueur.`
    );
  }

  const cleanName = name.trim();
  const cleanShort = shortName.trim() || deriveShortName(cleanName);
  const validationError = validatePlayerOverride(playerId, cleanName, cleanShort, priceTnd);
  if (validationError) {
    throw new Error(validationError);
  }

  await setDoc(
    doc(db, PLAYER_OVERRIDES_COLLECTION, playerId),
    {
      name: cleanName,
      shortName: cleanShort,
      priceTnd,
      updatedAt: serverTimestamp(),
      updatedBy: user.uid,
    },
    { merge: true }
  );

  return {
    playerId,
    name: cleanName,
    shortName: cleanShort,
    priceTnd,
    updatedBy: user.uid,
  };
}
