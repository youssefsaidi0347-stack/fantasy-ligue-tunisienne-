import { useCallback, useEffect, useMemo, useRef, useState } from 'react';
import type { User } from 'firebase/auth';
import {
  Calendar,
  CheckCircle2,
  Download,
  Home,
  Newspaper,
  Play,
  Shield,
  Trophy,
  Users,
  Music,
} from 'lucide-react';
import rawData from './data/leagueData.json';
import type {
  AudioPlaybackStatus,
  AudioPrefs,
  Club,
  Fixture,
  Formation,
  LiveSyncState,
  Matchweek,
  Player,
  PrivateLeague,
  TabId,
  UserTeam,
} from './types';
import {
  MAX_CLUB_ERROR_MESSAGE,
  TOTAL_BUDGET_TND,
  wouldExceedClubLimit,
} from './utils/format';
import {
  matchesFormation,
  normalizeFormation,
  reconcileFormationLineup,
} from './utils/formations';
import {
  enforceOfficialPrices,
  getOfficialPlayerPrice,
  mergeRemoteOfficialPriceOverride,
  setRemoteOfficialPriceOverrides,
} from './data/officialPrices';
import { storage } from './services/storage';
import {
  handleRedirectSignInResult,
  saveLeagueToCloud,
  saveTeamToCloud,
  saveTransferToCloud,
  signOutFromGoogle,
  subscribeAuth,
  subscribeClubLocks,
  syncUserOnLogin,
} from './services/firebase';
import {
  buildLockedMessage,
  evaluateAllClubLocks,
  getClubLockInfo,
  resolveFormationWithLocks,
  type RemoteClubLockConfig,
} from './utils/clubMatchLocks';
import { stadiumAudio } from './services/audio';
import {
  fetchFixtureEvents,
  fetchSeasonFixtures,
  fetchTheSportsDbScores,
  isApiFootballConfigured,
} from './services/liveApi';
import {
  buildCleanSheetKey,
  buildEventKey,
  cleanSheetPointsFor,
  computeSingleEventUpdates,
  formatEventsSummary,
  formatMinuteLabel,
} from './services/scoring';
import { HomePage } from './pages/HomePage';
import { MyTeamPage } from './pages/MyTeamPage';
import { PlayersPage } from './pages/PlayersPage';
import { MatchweeksPage } from './pages/MatchweeksPage';
import { TransfersPage } from './pages/TransfersPage';
import { LeaderboardAndLeaguesPage } from './pages/LeaderboardAndLeaguesPage';
import { NewsPage } from './pages/NewsPage';
import { fetchNews, notifyImportantNewsWeb } from './services/newsService';
import { SettingsModal } from './components/SettingsModal';
import { AuthGate } from './components/AuthGate';
import {
  MandatoryUpdateScreen,
  VersionCheckGateScreen,
} from './components/MandatoryUpdateScreen';
import { AdminVersionModal } from './components/AdminVersionModal';
import { AdminPlayersModal } from './components/AdminPlayersModal';
import {
  applyPlayerOverrides,
  subscribePlayerOverrides,
  type PlayerOverride,
} from './services/playerOverridesService';
import { InstallAppModal } from './components/InstallAppModal';
import { getInstallSubtitle, usePwaInstall } from './services/installPrompt';
import {
  evaluateVersionGate,
  fetchVersionFromServer,
  isAdminEmail,
  subscribeVersionConfig,
  type AppVersionConfig,
  type VersionGateState,
} from './services/versionManager';

const clubs: Club[] = rawData.clubs as Club[];
const matchweeks: Matchweek[] = rawData.matchweeks as Matchweek[];
const initialPlayers: Player[] = rawData.players as Player[];
const initialFixtures: Fixture[] = rawData.fixtures as Fixture[];
const defaultTeam: UserTeam = rawData.defaultTeam as UserTeam;

function mergeCatalogUpdates(saved: Player[] | null, catalog: Player[]): Player[] {
  if (!saved || saved.length === 0) return enforceOfficialPrices(catalog);
  const catalogById = new Map(catalog.map((p) => [p.id, p]));
  const existingIds = new Set(saved.map((p) => p.id));
  const merged = saved.map((p) => {
    const latest = catalogById.get(p.id);
    if (!latest) return p;
    return {
      ...p,
      club: latest.club,
      clubCode: latest.clubCode,
      clubColor: latest.clubColor,
      position: latest.position,
      verificationStatus: latest.verificationStatus,
      verificationNote: latest.verificationNote,
    };
  });
  for (const latest of catalog) {
    if (!existingIds.has(latest.id)) {
      merged.push(latest);
    }
  }
  return enforceOfficialPrices(merged);
}

export default function App() {
  const [tab, setTab] = useState<TabId>(() => {
    const t = new URLSearchParams(window.location.search).get('tab');
    if (t === 'team' || t === 'players' || t === 'matchweeks' || t === 'leaderboard' || t === 'news') return t;
    return 'home';
  });
  const [players, setPlayers] = useState<Player[]>(() =>
    mergeCatalogUpdates(storage.loadPlayers(), initialPlayers)
  );
  const [fixtures, setFixtures] = useState<Fixture[]>(() => storage.loadFixtures() || initialFixtures);
  const [team, setTeam] = useState<UserTeam>(() => storage.loadTeam() || defaultTeam);
  const [leagues, setLeagues] = useState<PrivateLeague[]>(() => storage.loadLeagues());
  const [selectedMw, setSelectedMw] = useState<number>(12);
  const [transferOutId, setTransferOutId] = useState<string | null>(null);
  const [showSettings, setShowSettings] = useState(false);
  const [toast, setToast] = useState<string | null>(null);
  const [audioPrefs, setAudioPrefs] = useState<AudioPrefs>(() => storage.loadAudioPrefs());
  const [audioStatus, setAudioStatus] = useState<AudioPlaybackStatus>(stadiumAudio.getStatus());
  const {
    platform: installPlatform,
    isInstalled,
    isPrompting: isPromptingInstall,
    canPromptNative,
    unavailableReason: installUnavailableReason,
    promptNativeInstall,
    refreshInstallState,
  } = usePwaInstall();
  const [showInstallModal, setShowInstallModal] = useState(false);
  const [liveSync, setLiveSync] = useState<LiveSyncState>({
    status: isApiFootballConfigured() ? 'idle' : 'unconfigured',
    messageFr: isApiFootballConfigured()
      ? 'Prêt à synchroniser API-Football v3.'
      : 'Données indisponibles — configurez VITE_API_FOOTBALL_KEY pour le direct.',
    liveMatchesCount: 0,
    lastUpdatedAt: null,
    sourceName: isApiFootballConfigured() ? 'API-Football v3' : 'TheSportsDB',
  });

  const processedKeysRef = useRef<Set<string>>(storage.loadProcessedEvents());
  const playersRef = useRef(players);
  const fixturesRef = useRef(fixtures);
  const teamRef = useRef(team);
  const leaguesRef = useRef(leagues);
  const cloudSyncedUidRef = useRef<string | null>(null);
  playersRef.current = players;
  fixturesRef.current = fixtures;
  teamRef.current = team;
  leaguesRef.current = leagues;

  const [authUser, setAuthUser] = useState<User | null>(null);
  const [authChecking, setAuthChecking] = useState(true);
  const [cloudSyncing, setCloudSyncing] = useState(false);
  const [cloudSyncStatus, setCloudSyncStatus] = useState<string | null>(null);
  const [versionGate, setVersionGate] = useState<VersionGateState>({ status: 'checking' });
  const [checkingVersion, setCheckingVersion] = useState(true);
  const [showAdminVersionModal, setShowAdminVersionModal] = useState(false);
  const [showAdminPlayersModal, setShowAdminPlayersModal] = useState(false);
  const [nowMillis, setNowMillis] = useState(() => Date.now());
  const [remoteClubLocks, setRemoteClubLocks] = useState<RemoteClubLockConfig | null>(null);

  const versionConfig: AppVersionConfig | null =
    versionGate.status === 'update-required' || versionGate.status === 'up-to-date'
      ? versionGate.config
      : null;

  const recheckVersion = useCallback(async (showSpinner = false) => {
    if (showSpinner) {
      setVersionGate({ status: 'checking' });
    }
    setCheckingVersion(true);
    try {
      const fetchResult = await fetchVersionFromServer();
      const evaluated = evaluateVersionGate(fetchResult);
      setVersionGate((prev) =>
        evaluated.status === 'error' && prev.status === 'update-required' ? prev : evaluated
      );
    } finally {
      setCheckingVersion(false);
    }
  }, []);

  // Mandatory server-only version check BEFORE any Google Sign-In or game UI
  useEffect(() => {
    void recheckVersion(true);
    const unsub = subscribeVersionConfig((fetchResult) => {
      if (fetchResult.ok) {
        setVersionGate(evaluateVersionGate(fetchResult));
        setCheckingVersion(false);
      } else {
        setVersionGate((prev) =>
          prev.status === 'checking' ? evaluateVersionGate(fetchResult) : prev
        );
        setCheckingVersion(false);
      }
    });
    const onVisibility = () => {
      if (document.visibilityState === 'visible') {
        void recheckVersion(false);
      }
    };
    const onOnline = () => {
      void recheckVersion(false);
    };
    document.addEventListener('visibilitychange', onVisibility);
    window.addEventListener('online', onOnline);
    return () => {
      unsub();
      document.removeEventListener('visibilitychange', onVisibility);
      window.removeEventListener('online', onOnline);
    };
  }, [recheckVersion]);

  const showToast = useCallback((msg: string) => {
    setToast(msg);
    window.setTimeout(() => setToast((cur) => (cur === msg ? null : cur)), 3200);
  }, []);

  const computePointsForTeam = useCallback((target: UserTeam) => {
    const map = new Map(playersRef.current.map((p) => [p.id, p]));
    let weeklyPoints = 0;
    let totalPoints = 0;
    for (const m of target.members) {
      if (!m.isStarter) continue;
      const p = map.get(m.playerId);
      if (!p) continue;
      const mult = p.id === target.captainPlayerId ? 2 : 1;
      weeklyPoints += (p.lastWeekPoints ?? 0) * mult;
      totalPoints += (p.fantasyPoints ?? 0) * mult;
    }
    return { weeklyPoints, totalPoints };
  }, []);

  const pushTeamUpdate = useCallback(
    (updatedTeam: UserTeam) => {
      const uid = authUser?.uid;
      if (!uid || cloudSyncedUidRef.current !== uid) return;
      const pts = computePointsForTeam(updatedTeam);
      const map = new Map(playersRef.current.map((p) => [p.id, p]));
      void saveTeamToCloud(uid, updatedTeam, pts.weeklyPoints, pts.totalPoints, map).then((res) => {
        if (res.ok) {
          setCloudSyncStatus('Sauvegardé dans le cloud');
        } else if (res.permissionDenied) {
          setCloudSyncStatus('Refusé par le serveur (match verrouillé)');
          showToast('Action bloquée par le serveur : le match d’un club modifié est verrouillé.');
        } else {
          setCloudSyncStatus('Sauvegarde locale • Sync cloud en attente');
        }
      });
    },
    [authUser?.uid, computePointsForTeam, showToast]
  );

  // Per-club 6h match lock real-time ticker & Firestore override subscription
  useEffect(() => {
    const id = window.setInterval(() => setNowMillis(Date.now()), 30_000);
    return () => window.clearInterval(id);
  }, []);

  useEffect(() => {
    if (versionGate.status !== 'up-to-date') return;
    return subscribeClubLocks(setRemoteClubLocks);
  }, [versionGate.status]);

  useEffect(() => {
    if (versionGate.status !== 'up-to-date') return;
    return subscribePlayerOverrides((overrides) => {
      const priceMap = new Map<string, number>();
      overrides.forEach((ov, id) => priceMap.set(id, ov.priceTnd));
      setRemoteOfficialPriceOverrides(priceMap);
      setPlayers((prev) => applyPlayerOverrides(prev, overrides));
    });
  }, [versionGate.status]);

  // Firebase Auth listener ONLY starts after server version check passes (no pre-check login!)
  useEffect(() => {
    if (versionGate.status !== 'up-to-date') return;
    void handleRedirectSignInResult();
    const unsub = subscribeAuth((user) => {
      setAuthUser(user);
      setAuthChecking(false);
      if (!user) {
        cloudSyncedUidRef.current = null;
        setCloudSyncStatus(null);
        return;
      }
      if (cloudSyncedUidRef.current === user.uid) return;
      setCloudSyncing(true);
      setCloudSyncStatus('Synchronisation avec le cloud…');
      const playersMap = new Map(playersRef.current.map((p) => [p.id, p]));
      const localTeamSnapshot = storage.loadTeam() || teamRef.current;
      const localLeaguesSnapshot = storage.loadLeagues();
      void syncUserOnLogin(
        user,
        localTeamSnapshot,
        defaultTeam,
        localLeaguesSnapshot,
        playersMap,
        computePointsForTeam
      )
        .then((res) => {
          if (res.source === 'cloud' && res.team) {
            const safeFormation = normalizeFormation(res.team.formation);
            const normalizedCloudTeam: UserTeam = { ...res.team, formation: safeFormation };
            const reconciledCloudTeam =
              normalizedCloudTeam.members.length >= 11 &&
              !matchesFormation(safeFormation, normalizedCloudTeam.members, playersMap)
                ? reconcileFormationLineup(safeFormation, normalizedCloudTeam, playersMap)
                : normalizedCloudTeam;
            setTeam(reconciledCloudTeam);
            storage.saveTeam(reconciledCloudTeam);
            if (res.leagues) {
              setLeagues(res.leagues);
              storage.saveLeagues(res.leagues);
            }
            cloudSyncedUidRef.current = user.uid;
            setCloudSyncStatus('Synchronisé • Compte restauré');
            showToast(`Équipe « ${reconciledCloudTeam.teamName} » restaurée depuis le cloud.`);
          } else if (res.source === 'migrated-local' || res.source === 'initialized-default') {
            if (res.team) {
              const safeFormation = normalizeFormation(res.team.formation);
              const normalizedLocal: UserTeam = { ...res.team, formation: safeFormation };
              const reconciledLocal =
                normalizedLocal.members.length >= 11 &&
                !matchesFormation(safeFormation, normalizedLocal.members, playersMap)
                  ? reconcileFormationLineup(safeFormation, normalizedLocal, playersMap)
                  : normalizedLocal;
              setTeam(reconciledLocal);
              storage.saveTeam(reconciledLocal);
            }
            cloudSyncedUidRef.current = user.uid;
            setCloudSyncStatus('Synchronisé • Sauvegarde active');
            showToast(
              res.source === 'migrated-local'
                ? 'Données locales migrées vers votre compte Google.'
                : 'Compte cloud initialisé.'
            );
          } else {
            setCloudSyncStatus('Mode hors ligne • Données locales conservées');
            if (res.errorMessage) showToast(res.errorMessage);
          }
        })
        .finally(() => setCloudSyncing(false));
    });
    return unsub;
  }, [versionGate.status, computePointsForTeam, showToast]);

  // Audio controller init (runs once — never restarts when navigating tabs)
  useEffect(() => {
    const unsub = stadiumAudio.subscribe(setAudioStatus);
    void stadiumAudio.checkBundledAndStart(storage.loadAudioPrefs());
    return unsub;
  }, []);

  // Periodic background news check for web notifications (when opted in)
  useEffect(() => {
    void fetchNews(false).then((res) => notifyImportantNewsWeb(res.articles));
  }, []);

  const handleToggleMusic = useCallback((enabled: boolean) => {
    const next = { ...audioPrefs, enabled };
    setAudioPrefs(next);
    if (enabled) {
      if (stadiumAudio.hasSource()) void stadiumAudio.playWithFade();
      else void stadiumAudio.checkBundledAndStart(next);
    } else {
      stadiumAudio.pauseWithFade(true);
    }
  }, [audioPrefs]);

  // Persist user state
  useEffect(() => { storage.saveTeam(team); }, [team]);
  useEffect(() => { storage.savePlayers(players); }, [players]);
  useEffect(() => { storage.saveFixtures(fixtures); }, [fixtures]);
  useEffect(() => { storage.saveLeagues(leagues); }, [leagues]);
  useEffect(() => { storage.saveAudioPrefs(audioPrefs); }, [audioPrefs]);

  // Real live sync (API-Football v3 primary, TheSportsDB keyless final-scores fallback)
  const refreshLive = useCallback(async (manual = false) => {
    setLiveSync((prev) => ({ ...prev, status: 'syncing' }));
    if (isApiFootballConfigured()) {
      const outcome = await fetchSeasonFixtures();
      if (!outcome.ok) {
        setLiveSync({
          status: outcome.isUnconfigured ? 'unconfigured' : 'error',
          messageFr: outcome.reasonFr,
          liveMatchesCount: 0,
          lastUpdatedAt: Date.now(),
          sourceName: 'API-Football v3',
        });
        if (manual) showToast(outcome.reasonFr);
        return;
      }

      const nextFixtures = [...fixturesRef.current];
      const nextPlayers = [...playersRef.current];
      const playerIdxById = new Map(nextPlayers.map((p, i) => [p.id, i]));
      let liveCount = 0;
      let updatedCount = 0;
      let playersChanged = false;
      let keysChanged = false;

      for (const snap of outcome.data) {
        const idx = nextFixtures.findIndex(
          (f) => f.homeCode === snap.homeCode && f.awayCode === snap.awayCode
        );
        if (idx === -1) continue;
        const old = nextFixtures[idx];
        const isLive = snap.statusLabel.startsWith('LIVE');
        if (isLive) liveCount += 1;

        const scoreChanged =
          old.homeScore !== snap.homeScore || old.awayScore !== snap.awayScore;
        const statusChanged = old.statusLabel !== snap.statusLabel;

        let summary = old.performancesSummary;
        if (isLive || scoreChanged || (snap.statusLabel === 'Terminé' && snap.homeScore !== null)) {
          const events = await fetchFixtureEvents(snap.apiFixtureId);
          const formatted = formatEventsSummary(events);
          if (formatted) summary = formatted;

          for (const ev of events) {
            const key = buildEventKey(snap.apiFixtureId, ev);
            if (processedKeysRef.current.has(key)) continue;
            processedKeysRef.current.add(key);
            keysChanged = true;

            const deltas = computeSingleEventUpdates(nextPlayers, ev);
            for (const d of deltas) {
              const pIdx = playerIdxById.get(d.playerId);
              if (pIdx === undefined) continue;
              const p = nextPlayers[pIdx];
              nextPlayers[pIdx] = {
                ...p,
                goals: (p.goals ?? 0) + d.goalsDelta,
                assists: (p.assists ?? 0) + d.assistsDelta,
                yellowCards: (p.yellowCards ?? 0) + d.yellowCardsDelta,
                fantasyPoints: (p.fantasyPoints ?? 0) + d.pointsDelta,
                lastWeekPoints: (p.lastWeekPoints ?? 0) + d.pointsDelta,
                verificationStatus: 'LIVE vérifié',
              };
              playersChanged = true;
            }

            if (ev.type.toLowerCase() === 'goal' && isLive) {
              const min = formatMinuteLabel(ev) || '';
              const assistTxt = ev.assistName ? ` • Passe : ${ev.assistName}` : '';
              showToast(`BUT ${ev.teamCode || ''} ${min} — ${ev.playerName || ''}${assistTxt}`);
            }
          }

          // Clean sheets once finished (deduplicated)
          if (snap.statusLabel === 'Terminé' && snap.homeScore !== null && snap.awayScore !== null) {
            const cleanClubs: string[] = [];
            if (snap.awayScore === 0) cleanClubs.push(snap.homeCode);
            if (snap.homeScore === 0) cleanClubs.push(snap.awayCode);
            for (const cc of cleanClubs) {
              const csKey = buildCleanSheetKey(snap.apiFixtureId, cc);
              if (processedKeysRef.current.has(csKey)) continue;
              processedKeysRef.current.add(csKey);
              keysChanged = true;
              for (let i = 0; i < nextPlayers.length; i += 1) {
                const p = nextPlayers[i];
                if (p.clubCode !== cc) continue;
                const csPts = cleanSheetPointsFor(p.position);
                if (csPts > 0) {
                  nextPlayers[i] = {
                    ...p,
                    cleanSheets: (p.cleanSheets ?? 0) + 1,
                    fantasyPoints: (p.fantasyPoints ?? 0) + csPts,
                    lastWeekPoints: (p.lastWeekPoints ?? 0) + csPts,
                  };
                  playersChanged = true;
                }
              }
            }
          }
        }

        if (scoreChanged || statusChanged || summary !== old.performancesSummary) {
          nextFixtures[idx] = {
            ...old,
            homeScore: snap.homeScore,
            awayScore: snap.awayScore,
            statusLabel: snap.statusLabel,
            stadiumName: snap.stadiumName || old.stadiumName,
            performancesSummary: summary,
          };
          updatedCount += 1;
        }
      }

      if (updatedCount > 0) setFixtures(nextFixtures);
      if (playersChanged) setPlayers(nextPlayers);
      if (keysChanged) storage.saveProcessedEvents(processedKeysRef.current);

      setLiveSync({
        status: liveCount > 0 ? 'live' : 'ok',
        messageFr:
          liveCount > 0
            ? `${liveCount} match(s) en direct • actualisation auto 20s`
            : `Synchronisé • ${updatedCount} mise(s) à jour`,
        liveMatchesCount: liveCount,
        lastUpdatedAt: Date.now(),
        sourceName: 'API-Football v3',
      });
      if (manual) showToast(updatedCount > 0 ? `${updatedCount} match(s) mis à jour.` : 'Scores à jour.');
      return;
    }

    // Fallback: TheSportsDB (scores finaux uniquement, pas de direct minute par minute)
    const fallback = await fetchTheSportsDbScores();
    if (!fallback.ok) {
      setLiveSync({
        status: 'unconfigured',
        messageFr: 'Données indisponibles — configurez VITE_API_FOOTBALL_KEY pour le direct.',
        liveMatchesCount: 0,
        lastUpdatedAt: Date.now(),
        sourceName: 'TheSportsDB',
      });
      if (manual) showToast('Données en direct indisponibles.');
      return;
    }

    const nextFixtures = [...fixturesRef.current];
    let updatedCount = 0;
    for (const snap of fallback.data) {
      if (snap.statusLabel !== 'Terminé') continue;
      const idx = nextFixtures.findIndex(
        (f) => f.homeCode === snap.homeCode && f.awayCode === snap.awayCode
      );
      if (idx === -1) continue;
      const old = nextFixtures[idx];
      if (old.homeScore !== snap.homeScore || old.awayScore !== snap.awayScore) {
        nextFixtures[idx] = {
          ...old,
          homeScore: snap.homeScore,
          awayScore: snap.awayScore,
          statusLabel: 'Terminé',
        };
        updatedCount += 1;
      }
    }
    if (updatedCount > 0) setFixtures(nextFixtures);
    setLiveSync({
      status: 'unconfigured',
      messageFr: 'Scores finaux via TheSportsDB. Direct indisponible sans clé API-Football.',
      liveMatchesCount: 0,
      lastUpdatedAt: Date.now(),
      sourceName: 'TheSportsDB',
    });
    if (manual) showToast(updatedCount > 0 ? `${updatedCount} score(s) finalisés.` : 'Calendrier à jour (mode sans clé).');
  }, [showToast]);

  useEffect(() => {
    void refreshLive(false);
    const intervalMs = liveSync.liveMatchesCount > 0 ? 20_000 : 60_000;
    const id = window.setInterval(() => void refreshLive(false), intervalMs);
    return () => window.clearInterval(id);
  }, [refreshLive, liveSync.liveMatchesCount]);

  const playersById = useMemo(() => new Map(players.map((p) => [p.id, p])), [players]);
  const teamIds = useMemo(() => new Set(team.members.map((m) => m.playerId)), [team.members]);
  const clubLocks = useMemo(
    () => evaluateAllClubLocks(fixtures, nowMillis, remoteClubLocks),
    [fixtures, nowMillis, remoteClubLocks]
  );

  const squadCost = useMemo(
    () =>
      team.members.reduce(
        (sum, m) => sum + getOfficialPlayerPrice(m.playerId, playersById.get(m.playerId)?.priceTnd || 0),
        0
      ),
    [team.members, playersById]
  );
  const remainingBudget = TOTAL_BUDGET_TND - squadCost;

  const userTotalPoints = useMemo(
    () =>
      team.members
        .filter((m) => m.isStarter)
        .reduce((sum, m) => {
          const p = playersById.get(m.playerId);
          if (!p) return sum;
          const mult = p.id === team.captainPlayerId ? 2 : 1;
          return sum + (p.fantasyPoints ?? 0) * mult;
        }, 0),
    [team.members, team.captainPlayerId, playersById]
  );

  const handleInstall = useCallback(async () => {
    if (isInstalled) {
      showToast('Fantasy Ligue Tunisienne est déjà installée sur cet appareil.');
      return;
    }
    const readyNow = canPromptNative || refreshInstallState();
    if (readyNow) {
      const outcome = await promptNativeInstall();
      if (outcome === 'accepted') {
        setShowInstallModal(false);
        showToast('Application installée ! Retrouvez-la sur votre écran d’accueil.');
      } else if (outcome === 'dismissed') {
        showToast('Installation annulée. Vous pouvez réessayer à tout moment.');
      } else {
        setShowInstallModal(true);
      }
      return;
    }
    setShowInstallModal(true);
  }, [isInstalled, canPromptNative, refreshInstallState, promptNativeInstall, showToast]);

  const handleRetryInstallCheck = useCallback(async () => {
    if (isInstalled) return;
    const readyNow = refreshInstallState();
    if (readyNow) {
      const outcome = await promptNativeInstall();
      if (outcome === 'accepted') {
        setShowInstallModal(false);
        showToast('Application installée ! Retrouvez-la sur votre écran d’accueil.');
      } else if (outcome === 'dismissed') {
        showToast('Installation annulée. Vous pouvez réessayer à tout moment.');
      }
    } else {
      showToast('La fenêtre native Chrome n’est pas encore disponible.');
    }
  }, [isInstalled, refreshInstallState, promptNativeInstall, showToast]);

  const handleChangeFormation = (formation: Formation) => {
    const resolution = resolveFormationWithLocks(formation, team, playersById, clubLocks);
    if (!resolution.allowed) {
      showToast(resolution.messageFr);
      return;
    }
    const updated = resolution.updatedTeam;
    const starterCount = updated.members.filter((m) => m.isStarter).length;
    const benchCount = updated.members.filter((m) => !m.isStarter).length;
    setTeam(updated);
    pushTeamUpdate(updated);
    showToast(`Formation ${formation} appliquée (${starterCount} titulaires, ${benchCount} remplaçants).`);
  };

  const handleSetCaptain = (id: string) => {
    const incoming = playersById.get(id);
    if (!incoming) return;
    const incomingLock = getClubLockInfo(clubLocks, incoming.clubCode);
    if (incomingLock?.isLocked) {
      showToast(incomingLock.reasonFr || buildLockedMessage(incoming.clubCode, null, null, false));
      return;
    }
    const prevCap = team.captainPlayerId ? playersById.get(team.captainPlayerId) : undefined;
    if (prevCap && prevCap.id !== id) {
      const prevLock = getClubLockInfo(clubLocks, prevCap.clubCode);
      if (prevLock?.isLocked) {
        showToast(
          `Impossible de retirer le brassard de ${prevCap.shortName} : ${prevLock.reasonFr || `${prevCap.clubCode} verrouillé.`}`
        );
        return;
      }
    }
    const nextVice =
      team.viceCaptainPlayerId === id
        ? team.captainPlayerId !== id
          ? team.captainPlayerId
          : team.members.find((m) => m.isStarter && m.playerId !== id)?.playerId ?? id
        : team.viceCaptainPlayerId;
    const updated = { ...team, captainPlayerId: id, viceCaptainPlayerId: nextVice };
    setTeam(updated);
    pushTeamUpdate(updated);
    showToast(`${incoming.shortName} est maintenant capitaine (×2).`);
  };

  const handleSetViceCaptain = (id: string) => {
    const incoming = playersById.get(id);
    if (!incoming) return;
    if (id === team.captainPlayerId) {
      showToast('Ce joueur est déjà capitaine.');
      return;
    }
    const incomingLock = getClubLockInfo(clubLocks, incoming.clubCode);
    if (incomingLock?.isLocked) {
      showToast(incomingLock.reasonFr || buildLockedMessage(incoming.clubCode, null, null, false));
      return;
    }
    const prevVice = team.viceCaptainPlayerId ? playersById.get(team.viceCaptainPlayerId) : undefined;
    if (prevVice && prevVice.id !== id) {
      const prevLock = getClubLockInfo(clubLocks, prevVice.clubCode);
      if (prevLock?.isLocked) {
        showToast(
          `Impossible de retirer le vice-capitanat de ${prevVice.shortName} : ${prevLock.reasonFr || `${prevVice.clubCode} verrouillé.`}`
        );
        return;
      }
    }
    const updated = { ...team, viceCaptainPlayerId: id };
    setTeam(updated);
    pushTeamUpdate(updated);
    showToast(`${incoming.shortName} est maintenant vice-capitaine.`);
  };

  const handleSwapPlayers = (idA: string, idB: string) => {
    const pA = playersById.get(idA);
    const pB = playersById.get(idB);
    if (!pA || !pB) return;
    if (pA.position !== pB.position) {
      showToast('Échangez deux joueurs du même poste.');
      return;
    }
    const lockA = getClubLockInfo(clubLocks, pA.clubCode);
    if (lockA?.isLocked) {
      showToast(lockA.reasonFr || buildLockedMessage(pA.clubCode, null, null, false));
      return;
    }
    const lockB = getClubLockInfo(clubLocks, pB.clubCode);
    if (lockB?.isLocked) {
      showToast(lockB.reasonFr || buildLockedMessage(pB.clubCode, null, null, false));
      return;
    }
    const members = team.members.map((m) => {
      if (m.playerId === idA) {
        const other = team.members.find((x) => x.playerId === idB)!;
        return { ...m, isStarter: other.isStarter, slotOrder: other.slotOrder };
      }
      if (m.playerId === idB) {
        const other = team.members.find((x) => x.playerId === idA)!;
        return { ...m, isStarter: other.isStarter, slotOrder: other.slotOrder };
      }
      return m;
    });
    const mA = members.find((m) => m.playerId === idA);
    const mB = members.find((m) => m.playerId === idB);
    let captainPlayerId = team.captainPlayerId;
    if (captainPlayerId === idA && mA && !mA.isStarter) captainPlayerId = idB;
    else if (captainPlayerId === idB && mB && !mB.isStarter) captainPlayerId = idA;
    let viceCaptainPlayerId = team.viceCaptainPlayerId;
    if (viceCaptainPlayerId === idA && mA && !mA.isStarter) viceCaptainPlayerId = idB;
    else if (viceCaptainPlayerId === idB && mB && !mB.isStarter) viceCaptainPlayerId = idA;
    if (viceCaptainPlayerId === captainPlayerId) {
      viceCaptainPlayerId =
        members.find((m) => m.isStarter && m.playerId !== captainPlayerId)?.playerId ??
        captainPlayerId;
    }
    const updated: UserTeam = { ...team, captainPlayerId, viceCaptainPlayerId, members };
    setTeam(updated);
    pushTeamUpdate(updated);
    showToast(`${pA.shortName} ↔ ${pB.shortName}`);
  };

  const handleTransfer = (outId: string, inId: string): boolean => {
    if (outId === inId) {
      showToast('Veuillez choisir un joueur différent.');
      return false;
    }
    const pOut = playersById.get(outId);
    const pIn = playersById.get(inId);
    if (!pOut || !pIn) return false;
    const isOutInSquad = team.members.some((m) => m.playerId === outId);
    if (!isOutInSquad) {
      showToast("Le joueur sortant n'est pas dans votre équipe.");
      return false;
    }
    if (team.members.some((m) => m.playerId === inId)) {
      showToast('Ce joueur est déjà dans votre équipe (doublon interdit).');
      return false;
    }
    if (pOut.position !== pIn.position) {
      showToast('Le remplaçant doit occuper le même poste.');
      return false;
    }
    const outLock = getClubLockInfo(clubLocks, pOut.clubCode);
    if (outLock?.isLocked) {
      showToast(outLock.reasonFr || buildLockedMessage(pOut.clubCode, null, null, false));
      return false;
    }
    const inLock = getClubLockInfo(clubLocks, pIn.clubCode);
    if (inLock?.isLocked) {
      showToast(inLock.reasonFr || buildLockedMessage(pIn.clubCode, null, null, false));
      return false;
    }
    if (wouldExceedClubLimit(team.members, playersById, pIn, outId)) {
      showToast(MAX_CLUB_ERROR_MESSAGE);
      return false;
    }
    const currentSpent = team.members.reduce(
      (sum, m) => sum + getOfficialPlayerPrice(m.playerId, playersById.get(m.playerId)?.priceTnd || 0),
      0
    );
    const outPrice = getOfficialPlayerPrice(outId, pOut.priceTnd);
    const inPrice = getOfficialPlayerPrice(inId, pIn.priceTnd);
    const newSpent = currentSpent - outPrice + inPrice;
    if (newSpent > TOTAL_BUDGET_TND) {
      showToast('Budget insuffisant : le budget total ne peut pas être dépassé.');
      return false;
    }
    const nextMembers = team.members.map((m) =>
      m.playerId === outId ? { ...m, playerId: inId } : m
    );
    if (new Set(nextMembers.map((m) => m.playerId)).size !== nextMembers.length) {
      showToast('Doublon interdit dans l’effectif.');
      return false;
    }
    const updatedTeam: UserTeam = {
      ...team,
      captainPlayerId: team.captainPlayerId === outId ? inId : team.captainPlayerId,
      viceCaptainPlayerId: team.viceCaptainPlayerId === outId ? inId : team.viceCaptainPlayerId,
      freeTransfersRemaining: Math.max(0, team.freeTransfersRemaining - 1),
      members: nextMembers,
    };
    setTeam(updatedTeam);
    storage.saveTeam(updatedTeam);
    pushTeamUpdate(updatedTeam);
    if (authUser && cloudSyncedUidRef.current === authUser.uid) {
      void saveTransferToCloud(authUser.uid, {
        outPlayerId: outId,
        outPlayerName: pOut.name,
        outClubCode: pOut.clubCode,
        inPlayerId: inId,
        inPlayerName: pIn.name,
        inClubCode: pIn.clubCode,
        priceDeltaTnd: inPrice - outPrice,
        matchweekNumber: selectedMw,
      });
    }
    setTransferOutId(null);
    showToast(`Transfert validé : ${pOut.shortName} → ${pIn.shortName}`);
    return true;
  };

  const handleOpenReplacePlayer = (playerId: string) => {
    setTransferOutId(playerId);
    setTab('transfers');
  };

  const handleCreateLeague = (name: string) => {
    const code = `TN-${Math.floor(1000 + Math.random() * 9000)}`;
    const newLeague: PrivateLeague = {
      id: String(Date.now()),
      name,
      inviteCode: code,
      adminName: team.managerName,
      createdAt: Date.now(),
      members: [
        {
          managerName: team.managerName,
          teamName: team.teamName,
          weeklyPoints: 0,
          totalPoints: userTotalPoints,
          isCurrentUser: true,
        },
      ],
    };
    setLeagues((prev) => [newLeague, ...prev]);
    if (authUser && cloudSyncedUidRef.current === authUser.uid) {
      void saveLeagueToCloud(authUser.uid, newLeague);
    }
    showToast(`Ligue créée • Code : ${code}`);
  };

  const handleJoinLeague = (code: string) => {
    const found = leagues.find((l) => l.inviteCode.toUpperCase() === code.toUpperCase());
    if (!found) {
      showToast('Code introuvable en local.');
      return;
    }
    showToast(`Déjà membre de ${found.name}.`);
  };

  const base = import.meta.env.BASE_URL;

  const navItems: Array<{ id: TabId; label: string; icon: JSX.Element }> = [
    { id: 'home', label: 'Accueil', icon: <Home size={19} /> },
    { id: 'team', label: 'Équipe', icon: <Shield size={19} /> },
    { id: 'players', label: 'Joueurs', icon: <Users size={19} /> },
    { id: 'leaderboard', label: 'Class.', icon: <Trophy size={19} /> },
    { id: 'matchweeks', label: 'Journées', icon: <Calendar size={19} /> },
  ];

  if (versionGate.status === 'checking') {
    return (
      <VersionCheckGateScreen
        errorMessage={null}
        isChecking={true}
        onRetry={() => void recheckVersion(true)}
      />
    );
  }

  if (versionGate.status === 'error') {
    return (
      <VersionCheckGateScreen
        errorMessage={versionGate.messageFr}
        isChecking={checkingVersion}
        onRetry={() => void recheckVersion(true)}
      />
    );
  }

  if (versionGate.status === 'update-required') {
    return (
      <MandatoryUpdateScreen
        config={versionGate.config}
        isChecking={checkingVersion}
        onRecheck={() => void recheckVersion(false)}
      />
    );
  }

  if (authChecking || !authUser) {
    return (
      <>
        <AuthGate
          isCheckingAuth={authChecking}
          showInstallButton={true}
          isInstalled={isInstalled}
          isPromptingInstall={isPromptingInstall}
          onInstallClick={() => void handleInstall()}
        />
        {showInstallModal && (
          <InstallAppModal
            platform={installPlatform}
            isInstalled={isInstalled}
            canPromptNative={canPromptNative}
            isPrompting={isPromptingInstall}
            unavailableReason={installUnavailableReason}
            onTriggerNativeInstall={() => void handleInstall()}
            onRetryCheck={() => void handleRetryInstallCheck()}
            onClose={() => setShowInstallModal(false)}
          />
        )}
      </>
    );
  }

  return (
    <div className="app-shell">
      {/* Desktop Navigation Rail */}
      <aside className="desktop-rail" aria-label="Navigation bureau">
        <div className="rail-brand">
          <img
            src={`${base}logos/ligue1_logo.png`}
            alt="Ligue 1"
            style={{ width: 34, height: 42, objectFit: 'contain' }}
          />
          <div>
            <div className="font-display" style={{ fontWeight: 900, fontSize: '1.25rem', lineHeight: 1 }}>
              FANTASY <span style={{ color: 'var(--gold)' }}>L1</span>
            </div>
            <div style={{ fontSize: '0.68rem', color: 'var(--text-muted)' }}>Tunisie 2026–2027</div>
          </div>
        </div>

        {navItems.map((item) => {
          const active =
            tab === item.id ||
            (item.id === 'team' && tab === 'transfers') ||
            (item.id === 'leaderboard' && tab === 'friends');
          return (
            <button
              key={item.id}
              className={`rail-item ${active ? 'active' : ''}`}
              onClick={() => setTab(item.id)}
            >
              {item.icon}
              <span>{item.label}</span>
            </button>
          );
        })}

        <button
          className={`rail-item ${tab === 'news' ? 'active' : ''}`}
          onClick={() => setTab('news')}
        >
          <Newspaper size={19} />
          <span>Actualités</span>
        </button>

        <div style={{ flex: 1 }} />

        {isInstalled ? (
          <div
            className="rail-item"
            role="status"
            style={{
              color: 'var(--success)',
              borderColor: 'rgba(45,212,127,0.42)',
              cursor: 'default',
            }}
          >
            <CheckCircle2 size={19} color="var(--success)" />
            <span>APP INSTALLÉE</span>
          </div>
        ) : (
          <button
            className="rail-item"
            disabled={isPromptingInstall}
            onClick={() => void handleInstall()}
            style={{ color: 'var(--gold-soft)', borderColor: 'rgba(242,201,76,0.4)' }}
          >
            <Download size={19} color="var(--gold)" />
            <span>{isPromptingInstall ? 'OUVERTURE…' : 'INSTALL APP'}</span>
          </button>
        )}

        <button className="rail-item" onClick={() => setShowSettings(true)}>
          <Music size={19} />
          <span>Audio & Paramètres</span>
        </button>
      </aside>

      <main className="app-main">
        {/* Autoplay blocked banner for Chrome Android */}
        {audioPrefs.enabled && audioStatus === 'blocked' && (
          <div
            className="card"
            style={{
              marginBottom: 14,
              borderColor: 'var(--gold)',
              background: 'linear-gradient(95deg, rgba(240,194,75,0.2), rgba(20,38,68,0.95))',
              display: 'flex',
              alignItems: 'center',
              justifyContent: 'space-between',
              gap: 10,
              padding: '10px 14px',
            }}
          >
            <div style={{ display: 'flex', alignItems: 'center', gap: 8, fontSize: '0.82rem', fontWeight: 700 }}>
              <Music size={18} color="var(--gold)" />
              Musique en attente
            </div>
            <button
              className="btn btn-gold"
              style={{ minHeight: 36, padding: '6px 12px', fontSize: '0.78rem' }}
              onClick={() => void stadiumAudio.playWithFade()}
            >
              <Play size={14} /> Activer la musique
            </button>
          </div>
        )}

        <div key={tab} className="page-enter">
          {tab === 'home' && (
            <HomePage
              team={team}
              remainingBudget={remainingBudget}
              userTotalPoints={userTotalPoints}
              liveSync={liveSync}
              isInstalled={isInstalled}
              isPrompting={isPromptingInstall}
              installSubtitle={getInstallSubtitle(installPlatform, canPromptNative, isInstalled)}
              musicEnabled={audioPrefs.enabled}
              onToggleMusic={() => handleToggleMusic(!audioPrefs.enabled)}
              onInstall={() => void handleInstall()}
              onNavigate={setTab}
              onOpenSettings={() => setShowSettings(true)}
            />
          )}

          {tab === 'team' && (
            <MyTeamPage
              team={team}
              playersById={playersById}
              clubLocks={clubLocks}
              remainingBudget={remainingBudget}
              userTotalPoints={userTotalPoints}
              onChangeFormation={handleChangeFormation}
              onSetCaptain={handleSetCaptain}
              onSetViceCaptain={handleSetViceCaptain}
              onSwapPlayers={handleSwapPlayers}
              onRenameTeam={(name) => {
                const updated = { ...team, teamName: name };
                setTeam(updated);
                pushTeamUpdate(updated);
                if (authUser && cloudSyncedUidRef.current === authUser.uid) {
                  leaguesRef.current.forEach((lg) => {
                    const updatedLg: PrivateLeague = {
                      ...lg,
                      members: lg.members.map((m) =>
                        m.isCurrentUser ? { ...m, teamName: name } : m
                      ),
                    };
                    void saveLeagueToCloud(authUser.uid, updatedLg);
                  });
                }
                showToast('Nom d’équipe enregistré.');
              }}
              onResetTeam={() => {
                setTeam(defaultTeam);
                pushTeamUpdate(defaultTeam);
                showToast('Équipe réinitialisée.');
              }}
              onOpenTransfers={() => {
                setTransferOutId(null);
                setTab('transfers');
              }}
              onReplacePlayer={handleOpenReplacePlayer}
            />
          )}

          {tab === 'players' && (
            <PlayersPage
              clubs={clubs}
              players={players}
              team={team}
              playersById={playersById}
              teamIds={teamIds}
              onReplacePlayer={handleOpenReplacePlayer}
            />
          )}

          {tab === 'matchweeks' && (
            <MatchweeksPage
              clubs={clubs}
              matchweeks={matchweeks}
              fixtures={fixtures}
              selectedMw={selectedMw}
              liveSync={liveSync}
              onSelectMw={setSelectedMw}
              onRefreshLive={() => void refreshLive(true)}
            />
          )}

          {tab === 'transfers' && (
            <TransfersPage
              team={team}
              clubs={clubs}
              players={players}
              clubLocks={clubLocks}
              remainingBudget={remainingBudget}
              selectedOutId={transferOutId}
              onSelectOutId={setTransferOutId}
              onExecuteTransfer={handleTransfer}
            />
          )}

          {(tab === 'leaderboard' || tab === 'friends') && (
            <LeaderboardAndLeaguesPage
              mode={tab}
              authUser={authUser}
              team={team}
              userTotalPoints={userTotalPoints}
              leagues={leagues}
              onCreateLeague={handleCreateLeague}
              onJoinLeague={handleJoinLeague}
              onToast={showToast}
            />
          )}

          {tab === 'news' && (
            <NewsPage userEmail={authUser.email} onToast={showToast} />
          )}
        </div>
      </main>

      <nav className="bottom-nav" aria-label="Navigation principale">
        <div className="bottom-nav-inner">
          {navItems.map((item) => {
            const active =
              tab === item.id ||
              (item.id === 'team' && tab === 'transfers') ||
              (item.id === 'leaderboard' && tab === 'friends');
            return (
              <button
                key={item.id}
                className={`nav-item ${active ? 'active' : ''}`}
                onClick={() => setTab(item.id)}
              >
                <span className="nav-pill">{item.icon}</span>
                <span>{item.label}</span>
              </button>
            );
          })}
        </div>
      </nav>

      {showSettings && (
        <SettingsModal
          prefs={audioPrefs}
          status={audioStatus}
          userDisplayName={authUser.displayName}
          userEmail={authUser.email}
          cloudSyncStatus={cloudSyncing ? 'Synchronisation…' : cloudSyncStatus}
          isAdmin={isAdminEmail(authUser.email)}
          isInstalled={isInstalled}
          isPromptingInstall={isPromptingInstall}
          onOpenVersionAdmin={() => setShowAdminVersionModal(true)}
          onOpenPlayersAdmin={() => setShowAdminPlayersModal(true)}
          onInstallClick={() => void handleInstall()}
          onSignOut={() => void signOutFromGoogle()}
          onClose={() => setShowSettings(false)}
          onToggle={handleToggleMusic}
          onVolume={(volumePercent) => {
            setAudioPrefs({ ...audioPrefs, volumePercent });
            stadiumAudio.setVolume(volumePercent);
          }}
          onActivateClick={() => void stadiumAudio.playWithFade()}
          onImportFile={(file) => {
            const next = { ...audioPrefs, enabled: true, importedName: file.name };
            setAudioPrefs(next);
            stadiumAudio.loadImportedFile(file, next);
            showToast(`Musique importée : ${file.name}`);
          }}
        />
      )}

      {showAdminVersionModal && isAdminEmail(authUser.email) && (
        <AdminVersionModal
          currentConfig={versionConfig}
          onSaved={(saved) => {
            setVersionGate(evaluateVersionGate({ ok: true, config: saved }));
            showToast('Configuration de mise à jour publiée.');
          }}
          onClose={() => setShowAdminVersionModal(false)}
        />
      )}

      {showAdminPlayersModal && isAdminEmail(authUser.email) && (
        <AdminPlayersModal
          players={players}
          onSaved={(saved: PlayerOverride) => {
            const single = new Map<string, PlayerOverride>([[saved.playerId, saved]]);
            mergeRemoteOfficialPriceOverride(saved.playerId, saved.priceTnd);
            setPlayers((prev) => applyPlayerOverrides(prev, single));
            showToast(`Joueur mis à jour : ${saved.name}`);
          }}
          onClose={() => setShowAdminPlayersModal(false)}
        />
      )}

      {showInstallModal && (
        <InstallAppModal
          platform={installPlatform}
          isInstalled={isInstalled}
          canPromptNative={canPromptNative}
          isPrompting={isPromptingInstall}
          unavailableReason={installUnavailableReason}
          onTriggerNativeInstall={() => void handleInstall()}
          onRetryCheck={() => void handleRetryInstallCheck()}
          onClose={() => setShowInstallModal(false)}
        />
      )}

      {toast && <div className="toast">{toast}</div>}
    </div>
  );
}
