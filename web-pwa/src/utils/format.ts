import type { Club, Fixture, Formation, Player, Position, StandingsRow, VerifiedGoalItem } from '../types';

export const TOTAL_BUDGET_TND = 100_000_000;
export const MAX_PLAYERS_PER_CLUB = 3;
export const MAX_CLUB_ERROR_MESSAGE = 'Maximum 3 players allowed from the same club.';

export function normalizeClubKey(clubCode: string): string {
  return clubCode.trim().toLowerCase();
}

export function getSquadClubCounts(
  members: Array<{ playerId: string }>,
  playersById: Map<string, Player>,
  excludePlayerId?: string | null
): Map<string, { code: string; count: number }> {
  const counts = new Map<string, { code: string; count: number }>();
  for (const m of members) {
    if (excludePlayerId && m.playerId === excludePlayerId) continue;
    const p = playersById.get(m.playerId);
    if (!p) continue;
    const key = normalizeClubKey(p.clubCode);
    const existing = counts.get(key);
    if (existing) existing.count += 1;
    else counts.set(key, { code: p.clubCode, count: 1 });
  }
  return counts;
}

export function countClubPlayersInSquad(
  members: Array<{ playerId: string }>,
  playersById: Map<string, Player>,
  clubCode: string,
  excludePlayerId?: string | null
): number {
  const key = normalizeClubKey(clubCode);
  return getSquadClubCounts(members, playersById, excludePlayerId).get(key)?.count ?? 0;
}

export function wouldExceedClubLimit(
  members: Array<{ playerId: string }>,
  playersById: Map<string, Player>,
  incomingPlayer: Player,
  outgoingPlayerId?: string | null
): boolean {
  const countWithoutOutgoing = countClubPlayersInSquad(
    members,
    playersById,
    incomingPlayer.clubCode,
    outgoingPlayerId
  );
  return countWithoutOutgoing + 1 > MAX_PLAYERS_PER_CLUB;
}

export const FORMATION_COUNTS: Record<Formation, Record<Position, number>> = {
  '4-3-3': { GK: 1, DEF: 4, MID: 3, FWD: 3 },
  '4-4-2': { GK: 1, DEF: 4, MID: 4, FWD: 2 },
  '3-5-2': { GK: 1, DEF: 3, MID: 5, FWD: 2 },
  '4-2-3-1': { GK: 1, DEF: 4, MID: 5, FWD: 1 },
  '3-4-3': { GK: 1, DEF: 3, MID: 4, FWD: 3 },
};

export const POSITION_LABELS: Record<Position, string> = {
  GK: 'Gardien',
  DEF: 'Défenseur',
  MID: 'Milieu',
  FWD: 'Attaquant',
};

export const POSITION_COLORS: Record<Position, string> = {
  GK: '#F0A93E',
  DEF: '#4CA5F5',
  MID: '#34C77B',
  FWD: '#EF5A5A',
};

export function formatTndShort(amount: number): string {
  const millions = amount / 1_000_000;
  return `${Number.isInteger(millions) ? millions : millions.toFixed(1)}M TND`;
}

export function formatTndFull(amount: number): string {
  return `${amount.toLocaleString('fr-FR')} TND`;
}

export function normalizeText(value: string): string {
  return value
    .trim()
    .toLowerCase()
    .normalize('NFD')
    .replace(/[\u0300-\u036f]/g, '');
}

export function computeStandings(clubs: Club[], fixtures: Fixture[]): StandingsRow[] {
  const map = new Map<string, StandingsRow>();
  for (const c of clubs) {
    map.set(c.code, {
      clubCode: c.code,
      clubName: c.name,
      logo: c.logo,
      primaryColor: c.primaryColor,
      played: 0,
      won: 0,
      drawn: 0,
      lost: 0,
      goalsFor: 0,
      goalsAgainst: 0,
      goalDiff: 0,
      points: 0,
    });
  }

  for (const fx of fixtures) {
    if (fx.statusLabel !== 'Terminé' || fx.homeScore === null || fx.awayScore === null) continue;
    const h = map.get(fx.homeCode);
    const a = map.get(fx.awayCode);
    if (!h || !a) continue;
    h.played += 1;
    a.played += 1;
    h.goalsFor += fx.homeScore;
    h.goalsAgainst += fx.awayScore;
    a.goalsFor += fx.awayScore;
    a.goalsAgainst += fx.homeScore;
    if (fx.homeScore > fx.awayScore) {
      h.won += 1;
      h.points += 3;
      a.lost += 1;
    } else if (fx.homeScore < fx.awayScore) {
      a.won += 1;
      a.points += 3;
      h.lost += 1;
    } else {
      h.drawn += 1;
      a.drawn += 1;
      h.points += 1;
      a.points += 1;
    }
  }

  const rows = Array.from(map.values()).map((r) => ({
    ...r,
    goalDiff: r.goalsFor - r.goalsAgainst,
  }));

  rows.sort(
    (a, b) =>
      b.points - a.points ||
      b.goalDiff - a.goalDiff ||
      b.goalsFor - a.goalsFor ||
      a.clubName.localeCompare(b.clubName, 'fr')
  );
  return rows;
}

export function parseVerifiedGoalItems(summary: string): VerifiedGoalItem[] {
  if (
    !summary ||
    summary.startsWith('Statistiques fantasy') ||
    summary.startsWith('Phase retour')
  ) {
    return [];
  }
  const segments = summary
    .split('•')
    .map((s) => s.trim())
    .filter((s) => s.includes(':') && !s.startsWith('Mi-temps'));
  if (!segments.length) return [];

  const result: VerifiedGoalItem[] = [];
  const assistRegex = /\(\s*passe\s*:\s*([^)]+)\)/i;
  const scorerRegex = /^(.+?)\s+(\d{1,3}(?:\+\d{1,2})?'(?:\s*(?:sp|csc))?)$/i;

  for (const seg of segments) {
    const colonIdx = seg.indexOf(':');
    if (colonIdx === -1) continue;
    const teamCode = seg.slice(0, colonIdx).trim();
    const listPart = seg.slice(colonIdx + 1).trim();
    if (/à confirmer|à vérifier/i.test(listPart)) continue;

    for (const rawEntry of listPart.split(',').map((e) => e.trim()).filter(Boolean)) {
      const assistMatch = rawEntry.match(assistRegex);
      const assistName = assistMatch ? assistMatch[1].trim() || null : null;
      const cleanEntry = assistMatch
        ? rawEntry.replace(assistMatch[0], '').replace(/\s+/g, ' ').trim()
        : rawEntry;
      const match = cleanEntry.match(scorerRegex);
      if (match) {
        result.push({
          teamCode,
          scorerName: match[1].trim(),
          minuteLabel: match[2].trim(),
          assistName,
        });
      } else {
        result.push({
          teamCode,
          scorerName: cleanEntry,
          minuteLabel: null,
          assistName,
        });
      }
    }
  }
  return result;
}
