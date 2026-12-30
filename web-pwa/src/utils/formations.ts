import type { Formation, Player, Position, TeamMember, UserTeam } from '../types';
import { FORMATION_COUNTS } from './format';

export const FORMATIONS: Formation[] = ['4-3-3', '4-4-2', '3-5-2', '4-2-3-1', '3-4-3'];
export const REQUIRED_STARTERS_SIZE = 11;
export const REQUIRED_SQUAD_SIZE = 15;
export const REQUIRED_BENCH_SIZE = 4;

const POSITION_ORDER: Position[] = ['GK', 'DEF', 'MID', 'FWD'];

export function normalizeFormation(raw: unknown): Formation {
  const s = typeof raw === 'string' ? raw.trim() : '4-3-3';
  if (s === '4-3-3' || s === '4-4-2' || s === '3-5-2' || s === '4-2-3-1' || s === '3-4-3') {
    return s;
  }
  return '4-3-3';
}

export function matchesFormation(
  formation: Formation,
  members: TeamMember[],
  playersById: Map<string, Player>
): boolean {
  const need = FORMATION_COUNTS[formation];
  const starters = members
    .filter((m) => m.isStarter)
    .map((m) => playersById.get(m.playerId))
    .filter((p): p is Player => Boolean(p));

  if (starters.length !== REQUIRED_STARTERS_SIZE) return false;
  return POSITION_ORDER.every(
    (pos) => starters.filter((p) => p.position === pos).length === need[pos]
  );
}

/**
 * Reconciles a squad strictly to the target formation while preserving:
 * - all squad players (zero deletions, zero duplicates)
 * - 11 starters matching exact position quotas
 * - 4 substitutes on the bench (for a 15-player squad)
 * - existing starters first, then fantasyPoints, then priceTnd, then name
 * - captain & vice-captain whenever still eligible among starters
 */
export function reconcileFormationLineup(
  formation: Formation,
  team: UserTeam,
  playersById: Map<string, Player>
): UserTeam {
  const need = FORMATION_COUNTS[formation];
  const seen = new Set<string>();
  const uniqueMembers: Array<{ member: TeamMember; player: Player }> = [];

  for (const m of team.members) {
    if (seen.has(m.playerId)) continue;
    const player = playersById.get(m.playerId);
    if (!player) continue;
    seen.add(m.playerId);
    uniqueMembers.push({ member: m, player });
  }

  const compareEntries = (
    a: { member: TeamMember; player: Player },
    b: { member: TeamMember; player: Player }
  ) => {
    if (a.member.isStarter !== b.member.isStarter) return a.member.isStarter ? -1 : 1;
    const ptsDiff = (b.player.fantasyPoints ?? -1) - (a.player.fantasyPoints ?? -1);
    if (ptsDiff !== 0) return ptsDiff;
    const priceDiff = (b.player.priceTnd ?? 0) - (a.player.priceTnd ?? 0);
    if (priceDiff !== 0) return priceDiff;
    return a.player.name.localeCompare(b.player.name, 'fr');
  };

  const starters: Array<{ member: TeamMember; player: Player }> = [];
  const bench: Array<{ member: TeamMember; player: Player }> = [];

  for (const pos of POSITION_ORDER) {
    const pool = uniqueMembers
      .filter((entry) => entry.player.position === pos)
      .sort(compareEntries);
    const takeCount = need[pos];
    starters.push(...pool.slice(0, takeCount));
    bench.push(...pool.slice(takeCount));
  }

  // Guarantee exactly min(11, uniqueMembers.length) starters (e.g. legacy squad with <3 FWDs)
  const targetStarters = Math.min(REQUIRED_STARTERS_SIZE, uniqueMembers.length);
  if (starters.length < targetStarters) {
    const fillOrder: Record<Position, number> = { FWD: 0, MID: 1, DEF: 2, GK: 3 };
    const candidates = [...bench].sort((a, b) => {
      const gkDiff = (a.player.position === 'GK' ? 1 : 0) - (b.player.position === 'GK' ? 1 : 0);
      if (gkDiff !== 0) return gkDiff;
      if (a.member.isStarter !== b.member.isStarter) return a.member.isStarter ? -1 : 1;
      const fillDiff = fillOrder[a.player.position] - fillOrder[b.player.position];
      if (fillDiff !== 0) return fillDiff;
      const ptsDiff = (b.player.fantasyPoints ?? -1) - (a.player.fantasyPoints ?? -1);
      if (ptsDiff !== 0) return ptsDiff;
      const priceDiff = (b.player.priceTnd ?? 0) - (a.player.priceTnd ?? 0);
      if (priceDiff !== 0) return priceDiff;
      return a.player.name.localeCompare(b.player.name, 'fr');
    });
    const toPromote = candidates.slice(0, targetStarters - starters.length);
    const promoteIds = new Set(toPromote.map((e) => e.player.id));
    starters.push(...toPromote);
    const remainingBench = bench.filter((e) => !promoteIds.has(e.player.id));
    bench.length = 0;
    bench.push(...remainingBench);
  }

  const nextMembers: TeamMember[] = [
    ...starters.map((entry, idx) => ({
      playerId: entry.player.id,
      isStarter: true,
      slotOrder: idx,
    })),
    ...bench.map((entry, idx) => ({
      playerId: entry.player.id,
      isStarter: false,
      slotOrder: starters.length + idx,
    })),
  ];

  const starterIds = new Set(starters.map((entry) => entry.player.id));
  const fallbackStarters = [...starters].sort((a, b) => {
    const ptsDiff = (b.player.fantasyPoints ?? -1) - (a.player.fantasyPoints ?? -1);
    if (ptsDiff !== 0) return ptsDiff;
    const priceDiff = (b.player.priceTnd ?? 0) - (a.player.priceTnd ?? 0);
    if (priceDiff !== 0) return priceDiff;
    return a.player.name.localeCompare(b.player.name, 'fr');
  });

  const prevCap = team.captainPlayerId;
  const prevVice = team.viceCaptainPlayerId;

  const captainPlayerId =
    prevCap && starterIds.has(prevCap)
      ? prevCap
      : prevVice && starterIds.has(prevVice)
        ? prevVice
        : fallbackStarters[0]?.player.id ?? prevCap;

  const viceCaptainPlayerId =
    prevVice && starterIds.has(prevVice) && prevVice !== captainPlayerId
      ? prevVice
      : prevCap && starterIds.has(prevCap) && prevCap !== captainPlayerId
        ? prevCap
        : fallbackStarters.find((entry) => entry.player.id !== captainPlayerId)?.player.id ??
          captainPlayerId;

  return {
    ...team,
    formation,
    captainPlayerId,
    viceCaptainPlayerId,
    members: nextMembers,
  };
}

export interface PitchRow {
  label: string;
  list: Player[];
}

/**
 * Builds tactical pitch rows from top (attackers) to bottom (goalkeeper).
 * Never silently drops any starter from the rendered pitch rows.
 * For 4-2-3-1, splits midfielders into 3 attacking mids (MO) and remaining defensive mids (MD).
 */
export function buildPitchRows(
  formation: Formation,
  startersWithOrder: Array<{ player: Player; slotOrder: number }>
): PitchRow[] {
  const sorted = [...startersWithOrder].sort((a, b) => a.slotOrder - b.slotOrder);

  const fwds = sorted.filter((x) => x.player.position === 'FWD').map((x) => x.player);
  const mids = sorted.filter((x) => x.player.position === 'MID').map((x) => x.player);
  const defs = sorted.filter((x) => x.player.position === 'DEF').map((x) => x.player);
  const gks = sorted.filter((x) => x.player.position === 'GK').map((x) => x.player);

  if (formation === '4-2-3-1') {
    return [
      { label: 'FWD', list: fwds },
      { label: 'MO', list: mids.slice(0, 3) },
      { label: 'MD', list: mids.slice(3) },
      { label: 'DEF', list: defs },
      { label: 'GK', list: gks },
    ].filter((row) => row.list.length > 0);
  }

  return [
    { label: 'FWD', list: fwds },
    { label: 'MID', list: mids },
    { label: 'DEF', list: defs },
    { label: 'GK', list: gks },
  ].filter((row) => row.list.length > 0);
}
