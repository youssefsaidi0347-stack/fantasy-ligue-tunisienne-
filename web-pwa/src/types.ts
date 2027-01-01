export type Position = 'GK' | 'DEF' | 'MID' | 'FWD';
export type Formation = '4-3-3' | '4-4-2' | '3-5-2' | '4-2-3-1' | '3-4-3';
export type TabId = 'home' | 'team' | 'players' | 'leaderboard' | 'matchweeks' | 'transfers' | 'friends' | 'news';

export interface Club {
  id: string;
  name: string;
  code: string;
  primaryColor: string;
  secondaryColor: string;
  isVerified: boolean;
  note: string;
  displayOrder: number;
  logo: string;
}

export interface Player {
  id: string;
  name: string;
  shortName: string;
  club: string;
  clubCode: string;
  clubColor: string;
  position: Position;
  priceTnd: number;
  fantasyPoints: number | null;
  lastWeekPoints: number | null;
  goals: number | null;
  assists: number | null;
  cleanSheets: number | null;
  yellowCards: number | null;
  redCards?: number | null;
  verificationStatus: string;
  verificationNote: string;
}

export type CoachStatus = 'VERIFIED' | 'DEPARTURE_UNCONFIRMED';

export interface Coach {
  id: string;
  clubCode: string;
  clubName: string;
  clubColor: string;
  name: string;
  priceTnd: number;
  wins: number;
  draws: number;
  losses: number;
  leaguePoints: number;
  played: number;
  winRate: number;
  fantasyPoints: number | null;
  status: CoachStatus;
  statusNote: string;
  verifiedAt: string;
  sources: string[];
  updatedAt?: number;
}

export interface CoachOverride {
  coachId: string;
  name: string;
  clubCode: string;
  priceTnd: number;
  wins?: number;
  draws?: number;
  losses?: number;
  statusNote?: string;
  updatedAt: number;
}

export type MatchweekHistoryStatus = 'VERIFIED' | 'UNAVAILABLE';

export interface PlayerMatchweekHistoryEntry {
  playerId: string;
  matchweek: number;
  points: number | null;
  status: MatchweekHistoryStatus;
  goals?: number;
  assists?: number;
  yellowCards?: number;
  redCards?: number;
  cleanSheet?: boolean;
  teamWinBonus?: boolean;
  source?: string;
  updatedAt?: number;
}

export interface ApiFixtureLineup {
  teamCode: string;
  startXI: string[];
  substitutes: string[];
}

export interface Matchweek {
  number: number;
  label: string;
  dateRange: string;
  status: string;
  isCurrent: boolean;
}

export interface Fixture {
  id: string;
  matchweekNumber: number;
  homeClub: string;
  homeCode: string;
  homeColor: string;
  awayClub: string;
  awayCode: string;
  awayColor: string;
  homeScore: number | null;
  awayScore: number | null;
  statusLabel: string;
  kickoffLabel: string;
  stadiumName: string;
  performancesSummary: string;
}

export interface TeamMember {
  playerId: string;
  isStarter: boolean;
  slotOrder: number;
}

export interface UserTeam {
  teamName: string;
  managerName: string;
  budgetTotalTnd: number;
  formation: Formation;
  captainPlayerId: string | null;
  viceCaptainPlayerId: string | null;
  coachId?: string | null;
  freeTransfersRemaining: number;
  members: TeamMember[];
}

export interface PrivateLeague {
  id: string;
  name: string;
  inviteCode: string;
  adminName: string;
  createdAt: number;
  members: Array<{
    managerName: string;
    teamName: string;
    weeklyPoints: number;
    totalPoints: number;
    isCurrentUser: boolean;
  }>;
}

export interface StandingsRow {
  clubCode: string;
  clubName: string;
  logo: string;
  primaryColor: string;
  played: number;
  won: number;
  drawn: number;
  lost: number;
  goalsFor: number;
  goalsAgainst: number;
  goalDiff: number;
  points: number;
}

export interface ApiFixtureEvent {
  minute: number | null;
  extraMinute: number | null;
  teamCode: string | null;
  playerName: string | null;
  assistName: string | null;
  type: string;
  detail: string;
}

export interface ApiFixtureSnapshot {
  apiFixtureId: number;
  matchweekNumber: number | null;
  homeCode: string;
  awayCode: string;
  homeScore: number | null;
  awayScore: number | null;
  statusLabel: string;
  elapsedMinute: number | null;
  stadiumName: string | null;
  kickoffIso: string | null;
}

export type LiveStatus = 'idle' | 'syncing' | 'live' | 'ok' | 'unconfigured' | 'error';

export interface LiveSyncState {
  status: LiveStatus;
  messageFr: string;
  liveMatchesCount: number;
  lastUpdatedAt: number | null;
  sourceName: string;
}

export interface AudioPrefs {
  enabled: boolean;
  volumePercent: number;
  importedName: string | null;
}

export type AudioPlaybackStatus =
  | 'missing'
  | 'disabled'
  | 'blocked'
  | 'playing'
  | 'paused'
  | 'error';

export interface VerifiedGoalItem {
  teamCode: string;
  scorerName: string;
  minuteLabel: string | null;
  assistName: string | null;
}

export type NewsCategory = 'ALL' | 'PLAYERS' | 'CLUBS' | 'TRANSFERS' | 'INJURIES' | 'BREAKING';
export type NewsVerificationStatus = 'CONFIRMED' | 'RUMOR' | 'PRESS';

export interface NewsArticle {
  id: string;
  title: string;
  description: string;
  sourceName: string;
  sourceUrl: string;
  imageUrl: string | null;
  publishedAtMillis: number;
  category: Exclude<NewsCategory, 'ALL'>;
  verificationStatus: NewsVerificationStatus;
  isBreaking: boolean;
  clubCode: string | null;
}

