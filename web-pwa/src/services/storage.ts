import type {
  AudioPrefs,
  CoachOverride,
  Fixture,
  Player,
  PlayerMatchweekHistoryEntry,
  PrivateLeague,
  UserTeam,
} from '../types';
import { enforceOfficialPrices } from '../data/officialPrices';

const KEYS = {
  team: 'fl1_team_v1',
  players: 'fl1_players_v1',
  fixtures: 'fl1_fixtures_v1',
  leagues: 'fl1_leagues_v1',
  processedEvents: 'fl1_processed_events_v1',
  audio: 'fl1_audio_prefs_v1',
  coachOverrides: 'fl1_coach_overrides_v1',
  playerHistory: 'fl1_player_history_v1',
};

function loadJson<T>(key: string): T | null {
  try {
    const raw = localStorage.getItem(key);
    return raw ? (JSON.parse(raw) as T) : null;
  } catch {
    return null;
  }
}

function saveJson(key: string, value: unknown) {
  try {
    localStorage.setItem(key, JSON.stringify(value));
  } catch {
    // ignore quota errors
  }
}

export const storage = {
  loadTeam: () => loadJson<UserTeam>(KEYS.team),
  saveTeam: (team: UserTeam) => saveJson(KEYS.team, team),

  loadPlayers: () => {
    const saved = loadJson<Player[]>(KEYS.players);
    return saved ? enforceOfficialPrices(saved) : null;
  },
  savePlayers: (players: Player[]) => saveJson(KEYS.players, enforceOfficialPrices(players)),

  loadFixtures: () => loadJson<Fixture[]>(KEYS.fixtures),
  saveFixtures: (fixtures: Fixture[]) => saveJson(KEYS.fixtures, fixtures),

  loadLeagues: () => loadJson<PrivateLeague[]>(KEYS.leagues) || [],
  saveLeagues: (leagues: PrivateLeague[]) => saveJson(KEYS.leagues, leagues),

  loadProcessedEvents: () => new Set<string>(loadJson<string[]>(KEYS.processedEvents) || []),
  saveProcessedEvents: (keys: Set<string>) => saveJson(KEYS.processedEvents, Array.from(keys)),

  loadAudioPrefs: (): AudioPrefs =>
    loadJson<AudioPrefs>(KEYS.audio) || { enabled: true, volumePercent: 65, importedName: null },
  saveAudioPrefs: (prefs: AudioPrefs) => saveJson(KEYS.audio, prefs),

  loadCoachOverrides: (): Record<string, CoachOverride> =>
    loadJson<Record<string, CoachOverride>>(KEYS.coachOverrides) || {},
  saveCoachOverrides: (overrides: Record<string, CoachOverride>) =>
    saveJson(KEYS.coachOverrides, overrides),

  loadPlayerHistory: (): Record<string, PlayerMatchweekHistoryEntry[]> =>
    loadJson<Record<string, PlayerMatchweekHistoryEntry[]>>(KEYS.playerHistory) || {},
  savePlayerHistory: (history: Record<string, PlayerMatchweekHistoryEntry[]>) =>
    saveJson(KEYS.playerHistory, history),
};
