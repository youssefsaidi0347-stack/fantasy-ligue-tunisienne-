import type { ApiFixtureEvent, ApiFixtureLineup, ApiFixtureSnapshot } from '../types';
import { normalizeText } from '../utils/format';

const API_FOOTBALL_BASE = 'https://v3.football.api-sports.io';
const THESPORTSDB_URL =
  'https://www.thesportsdb.com/api/v1/json/3/eventsseason.php?id=4828&s=2026-2027';
const LEAGUE_ID = 202;
const SEASON_YEAR = 2026;

export function getApiFootballKey(): string {
  const envKey = (import.meta.env.VITE_API_FOOTBALL_KEY as string | undefined) || '';
  return envKey.trim();
}

export function isApiFootballConfigured(): boolean {
  const key = getApiFootballKey();
  return key.length > 0 && key !== 'API_FOOTBALL_KEY_DEFAULT_VALUE';
}

export function mapStatusLabel(shortCode: string, elapsed: number | null): string {
  switch (shortCode.toUpperCase()) {
    case 'FT':
    case 'AET':
    case 'PEN':
    case 'AWD':
    case 'WO':
      return 'Terminé';
    case '1H':
    case '2H':
    case 'ET':
    case 'P':
    case 'LIVE':
      return elapsed && elapsed > 0 ? `LIVE • ${elapsed}'` : 'LIVE';
    case 'HT':
      return 'LIVE • Mi-temps';
    case 'BT':
      return 'LIVE • Prol.';
    case 'PST':
    case 'SUSP':
    case 'INT':
    case 'CANC':
    case 'ABD':
      return 'À confirmer';
    default:
      return 'À venir';
  }
}

export function mapApiTeamToClubCode(rawName: string): string | null {
  const n = normalizeText(rawName);
  if (n.includes('esperance') || n === 'est' || n.includes('es tunis')) return 'EST';
  if (n.includes('club africain') || n === 'ca') return 'CA';
  if (n.includes('etoile') || n.includes('es sahel') || n === 'ess') return 'ESS';
  if (n.includes('beja') || n === 'ob') return 'OB';
  if (n.includes('bizertin') || n.includes('bizerte') || n === 'cab') return 'CAB';
  if (n.includes('stade tunisien') || n === 'st') return 'ST';
  if (n.includes('sfaxien') || n === 'css' || n.includes('cs sfax')) return 'CSS';
  if (n.includes('omrane') || n === 'jso') return 'JSO';
  if (n.includes('monastir') || n === 'usmo') return 'USMo';
  if (n.includes('ben guerdane') || n.includes('benguerdane') || n === 'usbg') return 'USBG';
  if (n.includes('zarzis') || n === 'esz') return 'ESZ';
  if (n.includes('metlaoui') || n === 'esm') return 'ESM';
  if (n.includes('marsa') || n === 'asm') return 'ASM';
  if (n.includes('hammam-lif') || n.includes('hammam lif') || n === 'cshl') return 'CSHL';
  if (n.includes('hammam-sousse') || n.includes('hammam sousse') || n === 'eshs') return 'ESHS';
  if (n.includes('sakiet') || n.includes('eddaier') || n === 'psse' || n === 'pss') return 'PSSE';
  return null;
}

export type LiveFetchOutcome<T> =
  | { ok: true; data: T; sourceName: string }
  | { ok: false; reasonFr: string; isUnconfigured?: boolean };

export async function fetchSeasonFixtures(): Promise<LiveFetchOutcome<ApiFixtureSnapshot[]>> {
  const key = getApiFootballKey();
  if (!isApiFootballConfigured()) {
    return {
      ok: false,
      isUnconfigured: true,
      reasonFr: 'Données indisponibles — configurez VITE_API_FOOTBALL_KEY pour le direct.',
    };
  }

  try {
    const res = await fetch(
      `${API_FOOTBALL_BASE}/fixtures?league=${LEAGUE_ID}&season=${SEASON_YEAR}`,
      { headers: { 'x-apisports-key': key, Accept: 'application/json' } }
    );
    if (!res.ok) {
      return { ok: false, reasonFr: 'Données indisponibles — API-Football inaccessible.' };
    }
    const json = await res.json();
    if (json.errors && Object.keys(json.errors).length > 0) {
      return { ok: false, reasonFr: 'Données indisponibles — clé refusée ou quota dépassé.' };
    }
    const list: ApiFixtureSnapshot[] = [];
    for (const item of json.response || []) {
      const fx = item.fixture;
      const homeCode = mapApiTeamToClubCode(item.teams?.home?.name || '');
      const awayCode = mapApiTeamToClubCode(item.teams?.away?.name || '');
      if (!fx || !homeCode || !awayCode) continue;
      const shortStatus = fx.status?.short || '';
      const elapsed = typeof fx.status?.elapsed === 'number' ? fx.status.elapsed : null;
      const roundText: string = item.league?.round || '';
      const mwMatch = roundText.match(/(\d+)/);
      list.push({
        apiFixtureId: fx.id,
        matchweekNumber: mwMatch ? Number(mwMatch[1]) : null,
        homeCode,
        awayCode,
        homeScore: typeof item.goals?.home === 'number' ? item.goals.home : null,
        awayScore: typeof item.goals?.away === 'number' ? item.goals.away : null,
        statusLabel: mapStatusLabel(shortStatus, elapsed),
        elapsedMinute: elapsed,
        stadiumName: fx.venue?.name || null,
        kickoffIso: fx.date || null,
      });
    }
    return { ok: true, data: list, sourceName: 'API-Football v3' };
  } catch {
    return { ok: false, reasonFr: 'Données indisponibles — erreur réseau ou CORS.' };
  }
}

export async function fetchFixtureEvents(apiFixtureId: number): Promise<ApiFixtureEvent[]> {
  if (!isApiFootballConfigured()) return [];
  try {
    const res = await fetch(`${API_FOOTBALL_BASE}/fixtures/events?fixture=${apiFixtureId}`, {
      headers: { 'x-apisports-key': getApiFootballKey(), Accept: 'application/json' },
    });
    if (!res.ok) return [];
    const json = await res.json();
    const out: ApiFixtureEvent[] = [];
    for (const ev of json.response || []) {
      out.push({
        minute: typeof ev.time?.elapsed === 'number' ? ev.time.elapsed : null,
        extraMinute: typeof ev.time?.extra === 'number' ? ev.time.extra : null,
        teamCode: mapApiTeamToClubCode(ev.team?.name || ''),
        playerName: ev.player?.name || null,
        assistName: ev.assist?.name || null,
        type: ev.type || '',
        detail: ev.detail || '',
      });
    }
    return out;
  } catch {
    return [];
  }
}

export async function fetchFixtureLineups(apiFixtureId: number): Promise<ApiFixtureLineup[]> {
  if (!isApiFootballConfigured() || apiFixtureId <= 0) return [];
  try {
    const res = await fetch(`${API_FOOTBALL_BASE}/fixtures/lineups?fixture=${apiFixtureId}`, {
      headers: { 'x-apisports-key': getApiFootballKey(), Accept: 'application/json' },
    });
    if (!res.ok) return [];
    const json = await res.json();
    const out: ApiFixtureLineup[] = [];
    for (const item of json.response || []) {
      const teamCode = mapApiTeamToClubCode(item.team?.name || '');
      if (!teamCode) continue;
      const startXI = Array.isArray(item.startXI)
        ? item.startXI
            .map((e: { player?: { name?: string } }) => e?.player?.name?.trim() || '')
            .filter((n: string) => n.length > 0)
        : [];
      const substitutes = Array.isArray(item.substitutes)
        ? item.substitutes
            .map((e: { player?: { name?: string } }) => e?.player?.name?.trim() || '')
            .filter((n: string) => n.length > 0)
        : [];
      if (startXI.length >= 7) {
        out.push({ teamCode, startXI, substitutes });
      }
    }
    return out;
  } catch {
    return [];
  }
}

export async function fetchTheSportsDbScores(): Promise<LiveFetchOutcome<ApiFixtureSnapshot[]>> {
  try {
    const res = await fetch(THESPORTSDB_URL, { headers: { Accept: 'application/json' } });
    if (!res.ok) return { ok: false, reasonFr: 'TheSportsDB indisponible.' };
    const json = await res.json();
    const out: ApiFixtureSnapshot[] = [];
    for (const ev of json.events || []) {
      const homeCode = mapApiTeamToClubCode(ev.strHomeTeam || '');
      const awayCode = mapApiTeamToClubCode(ev.strAwayTeam || '');
      if (!homeCode || !awayCode) continue;
      const hs = ev.intHomeScore !== null && ev.intHomeScore !== '' ? Number(ev.intHomeScore) : null;
      const as = ev.intAwayScore !== null && ev.intAwayScore !== '' ? Number(ev.intAwayScore) : null;
      const finished = hs !== null && as !== null;
      out.push({
        apiFixtureId: Number(ev.idEvent) || 0,
        matchweekNumber: ev.intRound ? Number(ev.intRound) : null,
        homeCode,
        awayCode,
        homeScore: hs,
        awayScore: as,
        statusLabel: finished ? 'Terminé' : 'À venir',
        elapsedMinute: null,
        stadiumName: ev.strVenue || null,
        kickoffIso: ev.strTimestamp || null,
      });
    }
    return { ok: true, data: out, sourceName: 'TheSportsDB' };
  } catch {
    return { ok: false, reasonFr: 'Données indisponibles — hors-ligne.' };
  }
}
