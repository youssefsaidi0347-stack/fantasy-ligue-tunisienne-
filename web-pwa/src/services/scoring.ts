import type { ApiFixtureEvent, Player, Position } from '../types';
import { normalizeText } from '../utils/format';

export const GOAL_POINTS = 6;
export const ASSIST_POINTS = 4;
export const OWN_GOAL_POINTS = -2;
export const YELLOW_CARD_POINTS = -1;
export const RED_CARD_POINTS = -3;

export function cleanSheetPointsFor(pos: Position): number {
  if (pos === 'GK' || pos === 'DEF') return 4;
  if (pos === 'MID') return 1;
  return 0;
}

export function formatMinuteLabel(ev: ApiFixtureEvent): string | null {
  if (ev.minute === null) return null;
  if (ev.extraMinute && ev.extraMinute > 0) return `${ev.minute}+${ev.extraMinute}'`;
  return `${ev.minute}'`;
}

export function buildEventKey(apiFixtureId: number, ev: ApiFixtureEvent): string {
  return [
    apiFixtureId,
    normalizeText(ev.type),
    normalizeText(ev.detail),
    ev.teamCode || '',
    ev.minute ?? -1,
    ev.extraMinute ?? 0,
    normalizeText(ev.playerName || ''),
    normalizeText(ev.assistName || ''),
  ].join('|');
}

export function buildCleanSheetKey(apiFixtureId: number, clubCode: string): string {
  return `${apiFixtureId}|clean_sheet|${clubCode}`;
}

export interface PlayerDelta {
  playerId: string;
  goalsDelta: number;
  assistsDelta: number;
  yellowCardsDelta: number;
  cleanSheetsDelta: number;
  pointsDelta: number;
}

function findMatchingPlayer(roster: Player[], apiName: string | null): Player | null {
  if (!apiName) return null;
  const target = normalizeText(apiName);
  const exact = roster.find((p) => normalizeText(p.name) === target);
  if (exact) return exact;
  const tokens = target.split(/\s+/).filter((t) => t.length >= 3);
  if (!tokens.length) return null;
  const last = tokens[tokens.length - 1];
  const matches = roster.filter((p) =>
    normalizeText(p.name).split(/\s+/).some((tok) => tok === last)
  );
  return matches.length === 1 ? matches[0] : null;
}

export function computeSingleEventUpdates(players: Player[], ev: ApiFixtureEvent): PlayerDelta[] {
  if (!ev.teamCode) return [];
  const roster = players.filter((p) => p.clubCode === ev.teamCode);
  const byId = new Map<string, PlayerDelta>();
  const ensure = (id: string) => {
    let d = byId.get(id);
    if (!d) {
      d = { playerId: id, goalsDelta: 0, assistsDelta: 0, yellowCardsDelta: 0, cleanSheetsDelta: 0, pointsDelta: 0 };
      byId.set(id, d);
    }
    return d;
  };

  if (ev.type.toLowerCase() === 'goal' && ev.detail.toLowerCase() !== 'own goal') {
    const scorer = findMatchingPlayer(roster, ev.playerName);
    if (scorer) {
      const d = ensure(scorer.id);
      d.goalsDelta += 1;
      d.pointsDelta += GOAL_POINTS;
    }
    const assister = findMatchingPlayer(roster, ev.assistName);
    if (assister) {
      const d = ensure(assister.id);
      d.assistsDelta += 1;
      d.pointsDelta += ASSIST_POINTS;
    }
  } else if (ev.type.toLowerCase() === 'goal' && ev.detail.toLowerCase() === 'own goal') {
    const player = findMatchingPlayer(roster, ev.playerName);
    if (player) {
      ensure(player.id).pointsDelta += OWN_GOAL_POINTS;
    }
  } else if (ev.type.toLowerCase() === 'card') {
    const player = findMatchingPlayer(roster, ev.playerName);
    if (player) {
      const d = ensure(player.id);
      if (ev.detail.toLowerCase().includes('red')) {
        d.pointsDelta += RED_CARD_POINTS;
      } else if (ev.detail.toLowerCase().includes('yellow')) {
        d.yellowCardsDelta += 1;
        d.pointsDelta += YELLOW_CARD_POINTS;
      }
    }
  }

  return Array.from(byId.values());
}

export function formatEventsSummary(events: ApiFixtureEvent[]): string | null {
  const goals = events.filter((e) => e.type.toLowerCase() === 'goal');
  if (!goals.length) return null;
  return goals
    .map((g) => {
      const who = g.playerName || 'Buteur à vérifier';
      const min = formatMinuteLabel(g);
      const isOg = g.detail.toLowerCase() === 'own goal';
      const isPen = g.detail.toLowerCase() === 'penalty';
      const suffix = `${min ? ` ${min}` : ''}${isOg ? ' csc' : ''}${isPen ? ' sp' : ''}`;
      const assist = g.assistName && !isOg ? ` (passe : ${g.assistName})` : '';
      return `${g.teamCode || ''} : ${who}${suffix}${assist}`.trim();
    })
    .join(' • ');
}
