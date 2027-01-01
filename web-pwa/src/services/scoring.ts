import type { ApiFixtureEvent, ApiFixtureLineup, Player, Position } from '../types';
import { normalizeText } from '../utils/format';

export const FANTASY_START_MATCHWEEK = 13;
export const GOAL_POINTS = 6;
export const ASSIST_POINTS = 4;
export const OWN_GOAL_POINTS = -2;
export const YELLOW_CARD_POINTS = -2;
export const RED_CARD_POINTS = -4;
export const TEAM_WIN_POINTS = 5;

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

export function buildLogicalMatchKey(
  matchweekNumber: number | null | undefined,
  homeCode: string,
  awayCode: string
): string {
  const mw = matchweekNumber && matchweekNumber > 0 ? matchweekNumber : 0;
  return `mw_${mw}|${homeCode.trim().toUpperCase()}|${awayCode.trim().toUpperCase()}`;
}

export function buildEventKey(
  apiFixtureId: number,
  ev: ApiFixtureEvent,
  logicalMatchKey?: string
): string {
  const prefix = logicalMatchKey || `fx_${apiFixtureId}`;
  return [
    prefix,
    normalizeText(ev.type),
    normalizeText(ev.detail),
    (ev.teamCode || '').toUpperCase(),
    ev.minute ?? -1,
    ev.extraMinute ?? 0,
    normalizeText(ev.playerName || ''),
    normalizeText(ev.assistName || ''),
  ].join('|');
}

export function buildCleanSheetKey(
  apiFixtureId: number,
  clubCode: string,
  logicalMatchKey?: string,
  playerId?: string
): string {
  const prefix = logicalMatchKey || `fx_${apiFixtureId}`;
  const clubUpper = clubCode.trim().toUpperCase();
  return playerId ? `${prefix}|clean_sheet|${clubUpper}|${playerId}` : `${prefix}|clean_sheet|${clubUpper}`;
}

export function buildTeamWinKey(
  logicalMatchKey: string,
  winnerClubCode: string,
  playerId: string
): string {
  return `${logicalMatchKey}|team_win|${winnerClubCode.trim().toUpperCase()}|${playerId}`;
}

export interface PlayerDelta {
  playerId: string;
  goalsDelta: number;
  assistsDelta: number;
  yellowCardsDelta: number;
  redCardsDelta: number;
  cleanSheetsDelta: number;
  teamWinBonusDelta: number;
  pointsDelta: number;
}

export function findMatchingPlayer(roster: Player[], apiName: string | null): Player | null {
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

function emptyDelta(id: string): PlayerDelta {
  return {
    playerId: id,
    goalsDelta: 0,
    assistsDelta: 0,
    yellowCardsDelta: 0,
    redCardsDelta: 0,
    cleanSheetsDelta: 0,
    teamWinBonusDelta: 0,
    pointsDelta: 0,
  };
}

/**
 * Extrait les joueurs dont la participation réelle au match est confirmée par une feuille de match fiable.
 * - Si aucune feuille de match exploitable (`startXI` vide), retourne un Set vide : aucun bonus +5 estimé !
 * - Les titulaires (`startXI`) sont confirmés.
 * - Les remplaçants listés sur la feuille ne sont confirmés QUE s'ils sont entrés en jeu (événement `subst`, `goal` ou `card`).
 */
export function extractConfirmedParticipants(
  lineups: ApiFixtureLineup[],
  events: ApiFixtureEvent[],
  clubCode: string
): Set<string> {
  const clubUpper = clubCode.trim().toUpperCase();
  const lineup = lineups.find((l) => l.teamCode.trim().toUpperCase() === clubUpper);
  if (!lineup || lineup.startXI.length < 7) {
    return new Set();
  }

  const benchSet = new Set(lineup.substitutes.map((n) => normalizeText(n)).filter(Boolean));
  const confirmed = new Set<string>(lineup.startXI.map((n) => normalizeText(n)).filter(Boolean));

  for (const ev of events) {
    if ((ev.teamCode || '').trim().toUpperCase() !== clubUpper) continue;
    const type = ev.type.toLowerCase();
    if (type === 'subst') {
      // Dans API-Football v3, assist.name est le joueur entrant et player.name le joueur sortant
      const entering = normalizeText(ev.assistName || '');
      const leaving = normalizeText(ev.playerName || '');
      if (entering && (benchSet.size === 0 || benchSet.has(entering))) confirmed.add(entering);
      if (leaving) confirmed.add(leaving);
    } else if (type === 'goal' || type === 'card') {
      const p = normalizeText(ev.playerName || '');
      const a = normalizeText(ev.assistName || '');
      if (p) confirmed.add(p);
      if (a && type === 'goal') confirmed.add(a);
    }
  }

  return confirmed;
}

/**
 * Calcule le bonus victoire (+5) uniquement pour les joueurs confirmés sur la feuille de match.
 * En l'absence de confirmation, aucun bonus estimé n'est attribué.
 */
export function computeTeamWinUpdates(
  players: Player[],
  winnerClubCode: string,
  confirmedParticipantNames: Set<string>,
  logicalMatchKey: string,
  processedKeys: Set<string>
): Array<{ delta: PlayerDelta; eventKey: string }> {
  if (confirmedParticipantNames.size === 0) return [];
  const clubUpper = winnerClubCode.trim().toUpperCase();
  const roster = players.filter((p) => p.clubCode.trim().toUpperCase() === clubUpper);
  const matchedIds = new Set<string>();
  const out: Array<{ delta: PlayerDelta; eventKey: string }> = [];

  for (const normName of confirmedParticipantNames) {
    const matched = findMatchingPlayer(roster, normName);
    if (!matched || matchedIds.has(matched.id)) continue;
    matchedIds.add(matched.id);
    const eventKey = buildTeamWinKey(logicalMatchKey, clubUpper, matched.id);
    if (processedKeys.has(eventKey)) continue;
    const delta = emptyDelta(matched.id);
    delta.teamWinBonusDelta = 1;
    delta.pointsDelta = TEAM_WIN_POINTS;
    out.push({ delta, eventKey });
  }
  return out;
}

/**
 * Calcule le bonus clean sheet (GK/DEF +4, MID +1, FWD 0) UNIQUEMENT pour les joueurs
 * confirmés sur la feuille de match (titulaires ou remplaçants réellement entrés en jeu).
 * En l'absence de feuille de match exploitable (`startXI.length < 7`), aucun bonus estimé n'est attribué.
 */
export function computeCleanSheetUpdates(
  players: Player[],
  cleanSheetClubCode: string,
  confirmedParticipantNames: Set<string>,
  apiFixtureId: number,
  logicalMatchKey: string,
  processedKeys: Set<string>
): Array<{ delta: PlayerDelta; eventKey: string }> {
  if (confirmedParticipantNames.size === 0) return [];
  const clubUpper = cleanSheetClubCode.trim().toUpperCase();
  const roster = players.filter((p) => p.clubCode.trim().toUpperCase() === clubUpper);
  const matchedIds = new Set<string>();
  const out: Array<{ delta: PlayerDelta; eventKey: string }> = [];

  for (const normName of confirmedParticipantNames) {
    const matched = findMatchingPlayer(roster, normName);
    if (!matched || matchedIds.has(matched.id)) continue;
    matchedIds.add(matched.id);
    const csPts = cleanSheetPointsFor(matched.position);
    if (csPts <= 0) continue;
    const eventKey = buildCleanSheetKey(apiFixtureId, clubUpper, logicalMatchKey, matched.id);
    if (processedKeys.has(eventKey)) continue;
    const delta = emptyDelta(matched.id);
    delta.cleanSheetsDelta = 1;
    delta.pointsDelta = csPts;
    out.push({ delta, eventKey });
  }
  return out;
}

export interface EventProcessingOptions {
  /** Si true, ce joueur a déjà reçu un carton jaune dans ce match qui mène à un rouge (évite double pénalité incohérente). */
  alreadySentOffViaSecondYellow?: boolean;
  /** Nombre de cartons jaunes déjà comptés dans ce match pour ce joueur avant cet événement. */
  priorYellowPenaltyCount?: number;
}

export function computeSingleEventUpdates(
  players: Player[],
  ev: ApiFixtureEvent,
  options?: EventProcessingOptions
): PlayerDelta[] {
  if (!ev.teamCode) return [];
  const roster = players.filter((p) => p.clubCode === ev.teamCode);
  const byId = new Map<string, PlayerDelta>();
  const ensure = (id: string) => {
    let d = byId.get(id);
    if (!d) {
      d = emptyDelta(id);
      byId.set(id, d);
    }
    return d;
  };

  const type = ev.type.toLowerCase();
  const detail = ev.detail.toLowerCase();

  if (type === 'goal' && detail !== 'own goal') {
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
  } else if (type === 'goal' && detail === 'own goal') {
    const player = findMatchingPlayer(roster, ev.playerName);
    if (player) {
      ensure(player.id).pointsDelta += OWN_GOAL_POINTS;
    }
  } else if (type === 'card') {
    const player = findMatchingPlayer(roster, ev.playerName);
    if (player) {
      const d = ensure(player.id);
      const isSecondYellow = detail.includes('second yellow');
      const isDirectRed = detail.includes('red') && !isSecondYellow;
      if (isSecondYellow) {
        // Règle cohérente : 1er jaune (-2) + 2e jaune menant au rouge => total match plafonné à -4 (carton rouge).
        const priorYellows = options?.priorYellowPenaltyCount ?? 0;
        d.redCardsDelta += 1;
        d.pointsDelta += priorYellows > 0 ? RED_CARD_POINTS - YELLOW_CARD_POINTS : RED_CARD_POINTS;
      } else if (isDirectRed) {
        if (!options?.alreadySentOffViaSecondYellow) {
          d.redCardsDelta += 1;
          d.pointsDelta += RED_CARD_POINTS;
        }
      } else if (detail.includes('yellow')) {
        const priorYellows = options?.priorYellowPenaltyCount ?? 0;
        if (priorYellows === 0) {
          d.yellowCardsDelta += 1;
          d.pointsDelta += YELLOW_CARD_POINTS;
        }
        // Si un 2e jaune brut est suivi d'un "Red Card", le "Red Card" ajustera à -4 total sans double pénalité -6/-8.
      }
    }
  }

  return Array.from(byId.values());
}

/**
 * Traite un lot d'événements d'un match en évitant tout doublon et toute double pénalité
 * incohérente (ex : jaune + 2e jaune -> rouge = -4 total, jamais -6 ni -8).
 */
export function computeFixtureEventsWithDedupe(
  players: Player[],
  events: ApiFixtureEvent[],
  apiFixtureId: number,
  logicalMatchKey: string,
  existingProcessedKeys: Set<string>
): { deltas: PlayerDelta[]; newEventKeys: string[]; newGoalEvents: ApiFixtureEvent[] } {
  const newEventKeys: string[] = [];
  const newGoalEvents: ApiFixtureEvent[] = [];
  const deltas: PlayerDelta[] = [];

  // Suivi intra-match des cartons déjà comptabilisés par joueur
  const yellowPenaltyCountByPlayer = new Map<string, number>();
  const sentOffBySecondYellow = new Set<string>();

  for (const ev of events) {
    const type = ev.type.toLowerCase();
    const detail = ev.detail.toLowerCase();
    const key = buildEventKey(apiFixtureId, ev, logicalMatchKey);
    const roster = ev.teamCode ? players.filter((p) => p.clubCode === ev.teamCode) : [];
    const matched = type === 'card' ? findMatchingPlayer(roster, ev.playerName) : null;

    if (existingProcessedKeys.has(key)) {
      if (matched) {
        if (detail.includes('second yellow')) {
          sentOffBySecondYellow.add(matched.id);
        } else if (detail.includes('yellow')) {
          yellowPenaltyCountByPlayer.set(
            matched.id,
            (yellowPenaltyCountByPlayer.get(matched.id) ?? 0) + 1
          );
        }
      }
      continue;
    }

    existingProcessedKeys.add(key);
    newEventKeys.push(key);

    if (type === 'goal') {
      newGoalEvents.push(ev);
    }

    const priorYellows = matched ? yellowPenaltyCountByPlayer.get(matched.id) ?? 0 : 0;
    const alreadySecondYellowRed = matched ? sentOffBySecondYellow.has(matched.id) : false;

    const evDeltas = computeSingleEventUpdates(players, ev, {
      priorYellowPenaltyCount: priorYellows,
      alreadySentOffViaSecondYellow: alreadySecondYellowRed,
    });
    for (const d of evDeltas) {
      deltas.push(d);
      if (matched && d.playerId === matched.id) {
        if (detail.includes('second yellow')) {
          sentOffBySecondYellow.add(matched.id);
        } else if (detail.includes('yellow') && !detail.includes('red') && d.yellowCardsDelta > 0) {
          yellowPenaltyCountByPlayer.set(matched.id, priorYellows + 1);
        }
      }
    }
  }

  return { deltas, newEventKeys, newGoalEvents };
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
