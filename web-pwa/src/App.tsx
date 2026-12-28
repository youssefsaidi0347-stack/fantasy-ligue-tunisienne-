import { useCallback, useEffect, useMemo, useRef, useState } from 'react';
import {
  Calendar,
  Home,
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
import { FORMATION_COUNTS, TOTAL_BUDGET_TND } from './utils/format';
import { storage } from './services/storage';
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
import { SettingsModal } from './components/SettingsModal';

interface BeforeInstallPromptEvent extends Event {
  prompt: () => Promise<void>;
  userChoice: Promise<{ outcome: 'accepted' | 'dismissed' }>;
}

const clubs: Club[] = rawData.clubs as Club[];
const matchweeks: Matchweek[] = rawData.matchweeks as Matchweek[];
const initialPlayers: Player[] = rawData.players as Player[];
const initialFixtures: Fixture[] = rawData.fixtures as Fixture[];
const defaultTeam: UserTeam = rawData.defaultTeam as UserTeam;

export default function App() {
  const [tab, setTab] = useState<TabId>(() => {
    const t = new URLSearchParams(window.location.search).get('tab');
    if (t === 'team' || t === 'players' || t === 'matchweeks' || t === 'leaderboard') return t;
    return 'home';
  });
  const [players, setPlayers] = useState<Player[]>(() => storage.loadPlayers() || initialPlayers);
  const [fixtures, setFixtures] = useState<Fixture[]>(() => storage.loadFixtures() || initialFixtures);
  const [team, setTeam] = useState<UserTeam>(() => storage.loadTeam() || defaultTeam);
  const [leagues, setLeagues] = useState<PrivateLeague[]>(() => storage.loadLeagues());
  const [selectedMw, setSelectedMw] = useState<number>(12);
  const [showSettings, setShowSettings] = useState(false);
  const [toast, setToast] = useState<string | null>(null);
  const [audioPrefs, setAudioPrefs] = useState<AudioPrefs>(() => storage.loadAudioPrefs());
  const [audioStatus, setAudioStatus] = useState<AudioPlaybackStatus>(stadiumAudio.getStatus());
  const [installPrompt, setInstallPrompt] = useState<BeforeInstallPromptEvent | null>(null);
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
  playersRef.current = players;
  fixturesRef.current = fixtures;

  const showToast = useCallback((msg: string) => {
    setToast(msg);
    window.setTimeout(() => setToast((cur) => (cur === msg ? null : cur)), 3200);
  }, []);

  // Capture Chrome install prompt
  useEffect(() => {
    const handler = (e: Event) => {
      e.preventDefault();
      setInstallPrompt(e as BeforeInstallPromptEvent);
    };
    window.addEventListener('beforeinstallprompt', handler);
    return () => window.removeEventListener('beforeinstallprompt', handler);
  }, []);

  // Audio controller init (runs once — never restarts when navigating tabs)
  useEffect(() => {
    const unsub = stadiumAudio.subscribe(setAudioStatus);
    void stadiumAudio.checkBundledAndStart(storage.loadAudioPrefs());
    return unsub;
  }, []);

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

  const squadCost = useMemo(
    () => team.members.reduce((sum, m) => sum + (playersById.get(m.playerId)?.priceTnd || 0), 0),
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

  const handleInstall = async () => {
    if (!installPrompt) return;
    await installPrompt.prompt();
    const choice = await installPrompt.userChoice;
    if (choice.outcome === 'accepted') {
      setInstallPrompt(null);
      showToast('Application installée !');
    }
  };

  const handleChangeFormation = (formation: Formation) => {
    const need = FORMATION_COUNTS[formation];
    const squad = team.members
      .map((m) => playersById.get(m.playerId))
      .filter((p): p is Player => Boolean(p));
    const newMembers = [] as UserTeam['members'];
    const used = new Set<string>();
    let slot = 0;

    (['GK', 'DEF', 'MID', 'FWD'] as const).forEach((pos) => {
      const candidates = squad
        .filter((p) => p.position === pos)
        .sort((a, b) => b.priceTnd - a.priceTnd)
        .slice(0, need[pos]);
      for (const p of candidates) {
        used.add(p.id);
        newMembers.push({ playerId: p.id, isStarter: true, slotOrder: slot++ });
      }
    });
    for (const p of squad) {
      if (!used.has(p.id)) {
        newMembers.push({ playerId: p.id, isStarter: false, slotOrder: slot++ });
      }
    }
    setTeam({ ...team, formation, members: newMembers });
    showToast(`Formation ${formation} appliquée.`);
  };

  const handleSwapPlayers = (idA: string, idB: string) => {
    const pA = playersById.get(idA);
    const pB = playersById.get(idB);
    if (!pA || !pB) return;
    if (pA.position !== pB.position) {
      showToast('Échangez deux joueurs du même poste.');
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
    setTeam({ ...team, members });
    showToast(`${pA.shortName} ↔ ${pB.shortName}`);
  };

  const handleTransfer = (outId: string, inId: string) => {
    const pOut = playersById.get(outId);
    const pIn = playersById.get(inId);
    if (!pOut || !pIn) return;
    const newRemaining = remainingBudget + pOut.priceTnd - pIn.priceTnd;
    if (newRemaining < 0) {
      showToast('Budget insuffisant.');
      return;
    }
    setTeam({
      ...team,
      captainPlayerId: team.captainPlayerId === outId ? inId : team.captainPlayerId,
      viceCaptainPlayerId: team.viceCaptainPlayerId === outId ? inId : team.viceCaptainPlayerId,
      freeTransfersRemaining: Math.max(0, team.freeTransfersRemaining - 1),
      members: team.members.map((m) => (m.playerId === outId ? { ...m, playerId: inId } : m)),
    });
    showToast(`Transfert validé : ${pOut.shortName} → ${pIn.shortName}`);
  };

  const handleUpdatePrice = (playerId: string, newPriceTnd: number) => {
    setPlayers((prev) => prev.map((p) => (p.id === playerId ? { ...p, priceTnd: newPriceTnd } : p)));
    showToast('Prix mis à jour.');
  };

  const handleCreateLeague = (name: string) => {
    const code = `TN-${Math.floor(1000 + Math.random() * 9000)}`;
    setLeagues((prev) => [
      {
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
      },
      ...prev,
    ]);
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

        <div style={{ flex: 1 }} />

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
              canInstall={Boolean(installPrompt)}
              onInstall={() => void handleInstall()}
              onNavigate={setTab}
              onOpenSettings={() => setShowSettings(true)}
            />
          )}

          {tab === 'team' && (
            <MyTeamPage
              team={team}
              playersById={playersById}
              remainingBudget={remainingBudget}
              userTotalPoints={userTotalPoints}
              onChangeFormation={handleChangeFormation}
              onSetCaptain={(id) => {
                setTeam({ ...team, captainPlayerId: id });
                showToast('Capitaine (x2) mis à jour.');
              }}
              onSwapPlayers={handleSwapPlayers}
              onRenameTeam={(name) => {
                setTeam({ ...team, teamName: name });
                showToast('Nom d’équipe enregistré.');
              }}
              onResetTeam={() => {
                setTeam(defaultTeam);
                showToast('Équipe réinitialisée.');
              }}
              onOpenTransfers={() => setTab('transfers')}
            />
          )}

          {tab === 'players' && (
            <PlayersPage
              clubs={clubs}
              players={players}
              teamIds={teamIds}
              onUpdatePrice={handleUpdatePrice}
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
              players={players}
              remainingBudget={remainingBudget}
              onExecuteTransfer={handleTransfer}
            />
          )}

          {(tab === 'leaderboard' || tab === 'friends') && (
            <LeaderboardAndLeaguesPage
              mode={tab}
              team={team}
              userTotalPoints={userTotalPoints}
              leagues={leagues}
              onCreateLeague={handleCreateLeague}
              onJoinLeague={handleJoinLeague}
              onToast={showToast}
            />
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
          onClose={() => setShowSettings(false)}
          onToggle={(enabled) => {
            const next = { ...audioPrefs, enabled };
            setAudioPrefs(next);
            if (enabled) void stadiumAudio.playWithFade();
            else stadiumAudio.pauseWithFade(true);
          }}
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

      {toast && <div className="toast">{toast}</div>}
    </div>
  );
}
