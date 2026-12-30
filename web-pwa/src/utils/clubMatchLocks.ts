import type { Fixture, Formation, Player, TeamMember, UserTeam } from '../types';
import { normalizeFormation, reconcileFormationLineup } from './formations';
import { FORMATION_COUNTS } from './format';

/** Verrouillage automatique 6 heures avant le coup d'envoi de chaque club. */
export const LOCK_LEAD_TIME_MS = 6 * 60 * 60 * 1000;

export const ALL_CLUB_CODES = [
  'EST',
  'CA',
  'ESS',
  'OB',
  'CAB',
  'ST',
  'CSS',
  'JSO',
  'USMO',
  'USBG',
  'ESZ',
  'ESM',
  'ASM',
  'CSHL',
  'ESHS',
  'PSSE',
] as const;

export interface RemoteClubLockConfig {
  /** Map UPPERCASE_CLUB_CODE -> epoch millis lockAt */
  lockAtMillisByClub: Record<string, number>;
  /** Map UPPERCASE_CLUB_CODE -> epoch millis kickoffAt */
  kickoffAtMillisByClub: Record<string, number>;
  updatedAtMillis?: number;
}

export interface ClubMatchLockInfo {
  clubCode: string;
  normalizedClubCode: string;
  fixtureId: string | null;
  opponentCode: string | null;
  matchweekNumber: number | null;
  kickoffAtMillis: number | null;
  lockAtMillis: number | null;
  isLive: boolean;
  isLocked: boolean;
  source: 'schedule' | 'server';
  kickoffTimeLabel: string | null;
  lockTimeLabel: string | null;
  reasonFr: string | null;
}

export type FormationLockCheck =
  | { allowed: true; updatedTeam: UserTeam }
  | { allowed: false; blockedClubs: ClubMatchLockInfo[]; messageFr: string };

const MONTH_MAP: Record<string, number> = {
  janv: 1,
  jan: 1,
  janvier: 1,
  fev: 2,
  'fév': 2,
  fevr: 2,
  'févr': 2,
  fevrier: 2,
  'février': 2,
  mars: 3,
  mar: 3,
  avr: 4,
  avril: 4,
  mai: 5,
  juin: 6,
  juil: 7,
  juillet: 7,
  aout: 8,
  'août': 8,
  sept: 9,
  sep: 9,
  septembre: 9,
  oct: 10,
  octobre: 10,
  nov: 11,
  novembre: 11,
  dec: 12,
  'déc': 12,
  decembre: 12,
  'décembre': 12,
};

const FULL_DATE_TIME_REGEX =
  /(\d{1,2})\s+([a-zéûôàîç.]+)\s+(\d{4}).*?(\d{1,2})\s*[h:]\s*(\d{2})/i;

export function normalizeClubCode(raw: string): string {
  return raw.trim().toUpperCase();
}

/**
 * Formate une heure en fuseau officiel Africa/Tunis (UTC+1, sans heure d'été).
 */
export function formatTunisHour(epochMillis: number): string {
  const tunisDate = new Date(epochMillis + 60 * 60 * 1000);
  const hh = String(tunisDate.getUTCHours()).padStart(2, '0');
  const mm = String(tunisDate.getUTCMinutes()).padStart(2, '0');
  return `${hh}h${mm}`;
}

/**
 * Parse un libellé français comme "sam. 2 janv. 2027 • 14h00" en epoch millis (UTC+1 Africa/Tunis).
 */
export function parseKickoffLabelMillis(kickoffLabel: string): number | null {
  if (!kickoffLabel) return null;
  const lower = kickoffLabel.toLowerCase();
  if (lower.includes('à confirmer') || lower.includes('a confirmer')) return null;

  const match = FULL_DATE_TIME_REGEX.exec(lower);
  if (!match) return null;
  const day = Number(match[1]);
  const rawMonth = match[2].replace(/\.+$/, '');
  const month = MONTH_MAP[rawMonth];
  const year = Number(match[3]);
  const hour = Number(match[4]);
  const minute = Number(match[5]);

  if (!month || !Number.isInteger(day) || !Number.isInteger(year)) return null;
  if (hour < 0 || hour > 23 || minute < 0 || minute > 59) return null;

  // Africa/Tunis = UTC+1 toute l'année
  return Date.UTC(year, month - 1, day, hour - 1, minute, 0, 0);
}

function isLiveFixture(fx: Fixture): boolean {
  const s = (fx.statusLabel || '').trim().toUpperCase();
  return s.includes('LIVE') || s.includes('EN DIRECT') || s.includes('MI-TEMPS');
}

function isFinishedFixture(fx: Fixture): boolean {
  const s = (fx.statusLabel || '').trim().toUpperCase();
  return s.includes('TERMIN') || s.includes('FINI') || s === 'FT' || s === 'AET' || s === 'PEN';
}

export function buildLockedMessage(
  clubCode: string,
  kickoffTimeLabel: string | null,
  lockTimeLabel: string | null,
  isLive: boolean
): string {
  if (isLive) {
    return `${clubCode} verrouillé : match en cours. Les autres clubs restent modifiables.`;
  }
  if (kickoffTimeLabel && lockTimeLabel) {
    return `${clubCode} verrouillé (match à ${kickoffTimeLabel}, limite dépassée à ${lockTimeLabel}). Les autres clubs restent modifiables.`;
  }
  if (lockTimeLabel) {
    return `${clubCode} verrouillé depuis ${lockTimeLabel} (6h avant le match). Les autres clubs restent modifiables.`;
  }
  return `${clubCode} verrouillé (6h avant le coup d'envoi). Les autres clubs restent modifiables.`;
}

/**
 * Évalue le statut de verrouillage indépendant de chacun des 16 clubs.
 * Priorité : configuration serveur Firestore (`/app_config/club_locks`) si disponible pour ce club,
 * sinon prochain match du calendrier officiel.
 */
export function evaluateAllClubLocks(
  fixtures: Fixture[],
  nowMillis: number,
  remoteConfig?: RemoteClubLockConfig | null
): Record<string, ClubMatchLockInfo> {
  const displayCodeByNorm: Record<string, string> = {};
  for (const code of ALL_CLUB_CODES) {
    displayCodeByNorm[code] = code === 'USMO' ? 'USMo' : code;
  }
  for (const fx of fixtures) {
    const h = normalizeClubCode(fx.homeCode);
    const a = normalizeClubCode(fx.awayCode);
    if (!displayCodeByNorm[h]) displayCodeByNorm[h] = fx.homeCode;
    if (!displayCodeByNorm[a]) displayCodeByNorm[a] = fx.awayCode;
  }

  const liveByClub: Record<string, Fixture> = {};
  const nextScheduledByClub: Record<string, { fx: Fixture; kickoffMs: number }> = {};

  for (const fx of fixtures) {
    const homeNorm = normalizeClubCode(fx.homeCode);
    const awayNorm = normalizeClubCode(fx.awayCode);
    if (isLiveFixture(fx)) {
      if (!liveByClub[homeNorm]) liveByClub[homeNorm] = fx;
      if (!liveByClub[awayNorm]) liveByClub[awayNorm] = fx;
      continue;
    }
    if (isFinishedFixture(fx)) continue;

    const kickoffMs = parseKickoffLabelMillis(fx.kickoffLabel);
    if (kickoffMs === null) continue;
    if (kickoffMs < nowMillis - 3 * 60 * 60 * 1000) continue;

    for (const norm of [homeNorm, awayNorm]) {
      const prev = nextScheduledByClub[norm];
      if (!prev || kickoffMs < prev.kickoffMs) {
        nextScheduledByClub[norm] = { fx, kickoffMs };
      }
    }
  }

  const result: Record<string, ClubMatchLockInfo> = {};

  for (const [normCode, displayCode] of Object.entries(displayCodeByNorm)) {
    const remoteLockMs = remoteConfig?.lockAtMillisByClub?.[normCode];
    const remoteKickoffMs = remoteConfig?.kickoffAtMillisByClub?.[normCode];
    const liveFx = liveByClub[normCode];
    const scheduled = nextScheduledByClub[normCode];

    if (typeof remoteLockMs === 'number' || typeof remoteKickoffMs === 'number') {
      const effectiveKickoffMs =
        typeof remoteKickoffMs === 'number'
          ? remoteKickoffMs
          : (remoteLockMs as number) + LOCK_LEAD_TIME_MS;
      const effectiveLockMs =
        typeof remoteLockMs === 'number'
          ? remoteLockMs
          : effectiveKickoffMs - LOCK_LEAD_TIME_MS;
      const isLocked = nowMillis >= effectiveLockMs;
      const kickoffTimeLabel = formatTunisHour(effectiveKickoffMs);
      const lockTimeLabel = formatTunisHour(effectiveLockMs);
      const opponentCode = scheduled
        ? normalizeClubCode(scheduled.fx.homeCode) === normCode
          ? scheduled.fx.awayCode
          : scheduled.fx.homeCode
        : null;

      result[normCode] = {
        clubCode: displayCode,
        normalizedClubCode: normCode,
        fixtureId: scheduled?.fx.id ?? null,
        opponentCode,
        matchweekNumber: scheduled?.fx.matchweekNumber ?? null,
        kickoffAtMillis: effectiveKickoffMs,
        lockAtMillis: effectiveLockMs,
        isLive: Boolean(liveFx),
        isLocked,
        source: 'server',
        kickoffTimeLabel,
        lockTimeLabel,
        reasonFr: isLocked
          ? buildLockedMessage(displayCode, kickoffTimeLabel, lockTimeLabel, Boolean(liveFx))
          : null,
      };
    } else if (liveFx) {
      const opponentCode =
        normalizeClubCode(liveFx.homeCode) === normCode ? liveFx.awayCode : liveFx.homeCode;
      result[normCode] = {
        clubCode: displayCode,
        normalizedClubCode: normCode,
        fixtureId: liveFx.id,
        opponentCode,
        matchweekNumber: liveFx.matchweekNumber,
        kickoffAtMillis: null,
        lockAtMillis: null,
        isLive: true,
        isLocked: true,
        source: 'schedule',
        kickoffTimeLabel: null,
        lockTimeLabel: null,
        reasonFr: buildLockedMessage(displayCode, null, null, true),
      };
    } else if (scheduled) {
      const { fx, kickoffMs } = scheduled;
      const lockMs = kickoffMs - LOCK_LEAD_TIME_MS;
      const isLocked = nowMillis >= lockMs;
      const kickoffTimeLabel = formatTunisHour(kickoffMs);
      const lockTimeLabel = formatTunisHour(lockMs);
      const opponentCode =
        normalizeClubCode(fx.homeCode) === normCode ? fx.awayCode : fx.homeCode;

      result[normCode] = {
        clubCode: displayCode,
        normalizedClubCode: normCode,
        fixtureId: fx.id,
        opponentCode,
        matchweekNumber: fx.matchweekNumber,
        kickoffAtMillis: kickoffMs,
        lockAtMillis: lockMs,
        isLive: false,
        isLocked,
        source: 'schedule',
        kickoffTimeLabel,
        lockTimeLabel,
        reasonFr: isLocked
          ? buildLockedMessage(displayCode, kickoffTimeLabel, lockTimeLabel, false)
          : null,
      };
    } else {
      result[normCode] = {
        clubCode: displayCode,
        normalizedClubCode: normCode,
        fixtureId: null,
        opponentCode: null,
        matchweekNumber: null,
        kickoffAtMillis: null,
        lockAtMillis: null,
        isLive: false,
        isLocked: false,
        source: 'schedule',
        kickoffTimeLabel: null,
        lockTimeLabel: null,
        reasonFr: null,
      };
    }
  }

  return result;
}

export function getClubLockInfo(
  clubLocks: Record<string, ClubMatchLockInfo>,
  clubCode: string
): ClubMatchLockInfo | undefined {
  return clubLocks[normalizeClubCode(clubCode)];
}

export function isClubLocked(
  clubLocks: Record<string, ClubMatchLockInfo>,
  clubCode: string
): boolean {
  return Boolean(getClubLockInfo(clubLocks, clubCode)?.isLocked);
}

/**
 * Reconstruit une nouvelle formation sans jamais déplacer un joueur appartenant
 * à un club verrouillé entre titulaires et remplaçants.
 */
export function resolveFormationWithLocks(
  targetFormation: Formation,
  team: UserTeam,
  playersById: Map<string, Player>,
  clubLocks: Record<string, ClubMatchLockInfo>
): FormationLockCheck {
  const normalized = normalizeFormation(targetFormation);
  if (team.members.length !== 15) {
    return { allowed: true, updatedTeam: { ...team, formation: normalized } };
  }

  const lockedStarterIds = new Set<string>();
  const lockedBenchIds = new Set<string>();
  const lockedClubsInSquad = new Map<string, ClubMatchLockInfo>();

  for (const m of team.members) {
    const p = playersById.get(m.playerId);
    if (!p) continue;
    const info = getClubLockInfo(clubLocks, p.clubCode);
    if (info?.isLocked) {
      lockedClubsInSquad.set(info.normalizedClubCode, info);
      if (m.isStarter) lockedStarterIds.add(m.playerId);
      else lockedBenchIds.add(m.playerId);
    }
  }

  if (lockedStarterIds.size === 0 && lockedBenchIds.size === 0) {
    return {
      allowed: true,
      updatedTeam: reconcileFormationLineup(normalized, team, playersById),
    };
  }

  const slots = FORMATION_COUNTS[normalized];
  const requiredByPos: Record<'GK' | 'DEF' | 'MID' | 'FWD', number> = {
    GK: 1,
    DEF: slots.DEF,
    MID: slots.MID,
    FWD: slots.FWD,
  };

  const ordered = [...team.members].sort((a, b) => {
    if (a.isStarter !== b.isStarter) return a.isStarter ? -1 : 1;
    return a.slotOrder - b.slotOrder || a.playerId.localeCompare(b.playerId);
  });

  const newStarterIds = new Set<string>();
  const blockingClubs = new Map<string, ClubMatchLockInfo>();

  for (const pos of ['GK', 'DEF', 'MID', 'FWD'] as const) {
    const required = requiredByPos[pos];
    const posMembers = ordered.filter((m) => playersById.get(m.playerId)?.position === pos);
    const lockedStarters = posMembers.filter((m) => lockedStarterIds.has(m.playerId));
    const lockedBench = posMembers.filter((m) => lockedBenchIds.has(m.playerId));
    const unlockedStarters = posMembers.filter(
      (m) => m.isStarter && !lockedStarterIds.has(m.playerId)
    );
    const unlockedBench = posMembers.filter(
      (m) => !m.isStarter && !lockedBenchIds.has(m.playerId)
    );

    if (lockedStarters.length > required) {
      for (const m of lockedStarters) {
        const p = playersById.get(m.playerId);
        const info = p ? getClubLockInfo(clubLocks, p.clubCode) : undefined;
        if (info) blockingClubs.set(info.normalizedClubCode, info);
      }
      continue;
    }

    for (const m of lockedStarters) newStarterIds.add(m.playerId);
    const needed = required - lockedStarters.length;
    const availableUnlocked = [...unlockedStarters, ...unlockedBench];
    if (availableUnlocked.length < needed) {
      for (const m of lockedBench) {
        const p = playersById.get(m.playerId);
        const info = p ? getClubLockInfo(clubLocks, p.clubCode) : undefined;
        if (info) blockingClubs.set(info.normalizedClubCode, info);
      }
      continue;
    }

    for (const m of availableUnlocked.slice(0, needed)) {
      newStarterIds.add(m.playerId);
    }
  }

  if (blockingClubs.size > 0 || newStarterIds.size !== 11) {
    const clubs =
      blockingClubs.size > 0
        ? Array.from(blockingClubs.values())
        : Array.from(lockedClubsInSquad.values());
    const labels = clubs
      .map((c) => (c.lockTimeLabel ? `${c.clubCode} (${c.lockTimeLabel})` : c.clubCode))
      .join(', ');
    return {
      allowed: false,
      blockedClubs: clubs,
      messageFr: `Formation ${normalized} impossible : joueur(s) verrouillé(s) pour ${labels}. Les autres clubs restent modifiables.`,
    };
  }

  const posOrder: Record<string, number> = { GK: 0, DEF: 1, MID: 2, FWD: 3 };
  const starters: TeamMember[] = ordered
    .filter((m) => newStarterIds.has(m.playerId))
    .sort((a, b) => {
      const pa = playersById.get(a.playerId)?.position ?? 'MID';
      const pb = playersById.get(b.playerId)?.position ?? 'MID';
      return (posOrder[pa] ?? 9) - (posOrder[pb] ?? 9) || a.slotOrder - b.slotOrder;
    })
    .map((m, idx) => ({ ...m, isStarter: true, slotOrder: idx }));

  const bench: TeamMember[] = ordered
    .filter((m) => !newStarterIds.has(m.playerId))
    .sort((a, b) => {
      const al = lockedBenchIds.has(a.playerId) ? 0 : 1;
      const bl = lockedBenchIds.has(b.playerId) ? 0 : 1;
      return al - bl || a.slotOrder - b.slotOrder;
    })
    .map((m, idx) => ({ ...m, isStarter: false, slotOrder: idx }));

  return {
    allowed: true,
    updatedTeam: {
      ...team,
      formation: normalized,
      members: [...starters, ...bench],
    },
  };
}

/**
 * Map canonique par club utilisée côté serveur Firestore pour empêcher toute modification
 * d'un club verrouillé en une seule lecture `get(/app_config/club_locks)`.
 */
export function buildMembersByClub(
  members: TeamMember[],
  playersById: Map<string, Player>
): Record<string, string[]> {
  const grouped: Record<string, string[]> = {};
  for (const m of members) {
    const p = playersById.get(m.playerId);
    if (!p) continue;
    const key = normalizeClubCode(p.clubCode);
    if (!grouped[key]) grouped[key] = [];
    grouped[key].push(`${m.playerId}:${m.isStarter ? 1 : 0}`);
  }
  const sorted: Record<string, string[]> = {};
  for (const key of Object.keys(grouped).sort()) {
    sorted[key] = grouped[key].sort();
  }
  return sorted;
}
