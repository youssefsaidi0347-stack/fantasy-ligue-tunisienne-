import { useMemo, useState } from 'react';
import { RefreshCw, Radio, Trophy } from 'lucide-react';
import type { Club, Fixture, LiveSyncState, Matchweek } from '../types';
import { computeStandings, parseVerifiedGoalItems } from '../utils/format';
import { ClubLogo } from '../components/ClubLogo';

interface MatchweeksPageProps {
  clubs: Club[];
  matchweeks: Matchweek[];
  fixtures: Fixture[];
  selectedMw: number;
  liveSync: LiveSyncState;
  onSelectMw: (mw: number) => void;
  onRefreshLive: () => void;
}

type MwTab = 'calendar' | 'live' | 'standings';

export function MatchweeksPage({
  clubs,
  matchweeks,
  fixtures,
  selectedMw,
  liveSync,
  onSelectMw,
  onRefreshLive,
}: MatchweeksPageProps) {
  const [tab, setTab] = useState<MwTab>('calendar');

  const currentMwObj = matchweeks.find((m) => m.number === selectedMw);
  const mwFixtures = useMemo(
    () => fixtures.filter((f) => f.matchweekNumber === selectedMw),
    [fixtures, selectedMw]
  );
  const liveFixtures = useMemo(
    () => fixtures.filter((f) => f.statusLabel.startsWith('LIVE') || f.statusLabel.startsWith('En direct')),
    [fixtures]
  );
  const standings = useMemo(() => computeStandings(clubs, fixtures), [clubs, fixtures]);

  const renderFixtureCard = (fx: Fixture) => {
    const isLive = fx.statusLabel.startsWith('LIVE') || fx.statusLabel.startsWith('En direct');
    const isFinished = fx.statusLabel === 'Terminé' && fx.homeScore !== null && fx.awayScore !== null;
    const hasScore = (isLive || isFinished) && fx.homeScore !== null && fx.awayScore !== null;
    const goals = parseVerifiedGoalItems(fx.performancesSummary);
    const color = isLive ? 'var(--error)' : isFinished ? 'var(--success)' : 'var(--gold)';

    return (
      <div
        key={fx.id}
        className="card"
        style={{
          borderColor: isLive ? 'rgba(239,90,90,0.8)' : undefined,
          display: 'flex',
          flexDirection: 'column',
          gap: 10,
        }}
      >
        <div style={{ display: 'flex', justifyContent: 'space-between', alignItems: 'center', gap: 8 }}>
          <span style={{ fontSize: '0.72rem', color: 'var(--text-muted)', overflow: 'hidden', textOverflow: 'ellipsis', whiteSpace: 'nowrap' }}>
            J{fx.matchweekNumber} • {fx.stadiumName}
          </span>
          <span className="status-pill" style={{ color }}>
            {isLive && <span className="pulse-dot" />}
            {fx.statusLabel}
          </span>
        </div>

        <div style={{ display: 'grid', gridTemplateColumns: '1fr auto 1fr', alignItems: 'center', gap: 8 }}>
          <div style={{ display: 'flex', flexDirection: 'column', alignItems: 'center', gap: 5, textAlign: 'center' }}>
            <ClubLogo clubCode={fx.homeCode} color={fx.homeColor} size={42} alt={fx.homeClub} />
            <span style={{ fontSize: '0.75rem', fontWeight: 800, lineHeight: 1.2 }}>{fx.homeClub}</span>
          </div>

          <div
            style={{
              background: 'var(--navy-deep)',
              border: `1px solid ${isLive ? 'var(--error)' : 'var(--border-subtle)'}`,
              borderRadius: 12,
              padding: '8px 12px',
              textAlign: 'center',
              minWidth: 96,
            }}
          >
            <div style={{ fontSize: '1.25rem', fontWeight: 900, color: isLive ? 'var(--error)' : isFinished ? 'var(--gold)' : '#fff' }}>
              {hasScore ? `${fx.homeScore} - ${fx.awayScore}` : 'VS'}
            </div>
            <div style={{ fontSize: '0.62rem', fontWeight: 800, color: isLive ? 'var(--error)' : isFinished ? 'var(--success)' : 'var(--text-subtle)' }}>
              {isLive ? 'En cours' : isFinished ? 'Score final' : ''}
            </div>
            <div style={{ fontSize: '0.62rem', color: 'var(--text-muted)', marginTop: 2, lineHeight: 1.2 }}>
              {fx.kickoffLabel}
            </div>
          </div>

          <div style={{ display: 'flex', flexDirection: 'column', alignItems: 'center', gap: 5, textAlign: 'center' }}>
            <ClubLogo clubCode={fx.awayCode} color={fx.awayColor} size={42} alt={fx.awayClub} />
            <span style={{ fontSize: '0.75rem', fontWeight: 800, lineHeight: 1.2 }}>{fx.awayClub}</span>
          </div>
        </div>

        <div style={{ borderTop: '1px solid rgba(50,80,122,0.5)', paddingTop: 8 }}>
          <div style={{ fontSize: '0.66rem', fontWeight: 800, color: isLive ? 'var(--error)' : 'var(--gold)', marginBottom: 4 }}>
            {isLive ? 'BUTEURS & PASSES EN DIRECT' : isFinished ? 'BUTEURS & DÉTAILS' : 'STATUT & STATS FANTASY'}
          </div>
          {goals.length > 0 ? (
            <div style={{ display: 'flex', flexDirection: 'column', gap: 4 }}>
              {goals.map((g, i) => (
                <div key={i} style={{ fontSize: '0.76rem' }}>
                  <div style={{ display: 'flex', alignItems: 'center', gap: 6 }}>
                    <span>⚽</span>
                    {g.minuteLabel && (
                      <span
                        style={{
                          fontSize: '0.66rem',
                          fontWeight: 800,
                          color: isLive ? 'var(--error)' : 'var(--gold)',
                          background: 'rgba(16,31,57,0.85)',
                          padding: '1px 5px',
                          borderRadius: 5,
                        }}
                      >
                        {g.minuteLabel}
                      </span>
                    )}
                    <strong style={{ color: '#fff' }}>{g.scorerName}</strong>
                    <span style={{ color: 'var(--text-muted)', fontSize: '0.7rem' }}>({g.teamCode})</span>
                  </div>
                  {g.assistName && (
                    <div style={{ fontSize: '0.7rem', color: 'var(--text-muted)', paddingLeft: 22 }}>
                      ↳ Passe décisive : {g.assistName}
                    </div>
                  )}
                </div>
              ))}
            </div>
          ) : (
            <div style={{ fontSize: '0.74rem', color: 'var(--text-muted)' }}>{fx.performancesSummary}</div>
          )}
        </div>
      </div>
    );
  };

  return (
    <div style={{ display: 'flex', flexDirection: 'column', gap: 12 }}>
      {/* Live Status Bar */}
      <div className="card" style={{ display: 'flex', alignItems: 'center', justifyContent: 'space-between', gap: 10 }}>
        <div style={{ minWidth: 0 }}>
          <div style={{ fontWeight: 900, fontSize: '0.88rem', display: 'flex', alignItems: 'center', gap: 6 }}>
            <Radio size={16} color={liveSync.liveMatchesCount > 0 ? 'var(--error)' : 'var(--gold)'} />
            LIVE Ligue 1 Tunisienne ({liveSync.sourceName})
          </div>
          <div style={{ fontSize: '0.73rem', color: 'var(--text-muted)', marginTop: 2 }}>
            {liveSync.messageFr}
          </div>
        </div>
        <button className="icon-btn" onClick={onRefreshLive} aria-label="Actualiser les scores">
          <RefreshCw size={18} />
        </button>
      </div>

      {/* Tabs */}
      <div style={{ display: 'grid', gridTemplateColumns: 'repeat(3, 1fr)', gap: 6 }}>
        <button className={`btn ${tab === 'calendar' ? 'btn-gold' : 'btn-ghost'}`} onClick={() => setTab('calendar')}>
          30 Journées
        </button>
        <button className={`btn ${tab === 'live' ? 'btn-gold' : 'btn-ghost'}`} onClick={() => setTab('live')}>
          LIVE ({liveFixtures.length})
        </button>
        <button className={`btn ${tab === 'standings' ? 'btn-gold' : 'btn-ghost'}`} onClick={() => setTab('standings')}>
          Classement
        </button>
      </div>

      {/* Fantasy Scoring Rules Card */}
      <div className="card-elevated" style={{ fontSize: '0.72rem', lineHeight: 1.5 }}>
        <div style={{ color: 'var(--gold)', fontWeight: 800 }}>BARÈME POINTS FANTASY (ÉVÉNEMENTS VÉRIFIÉS)</div>
        <div>But : <strong>+6 pts (tous postes)</strong> • Passe décisive : <strong>+4 pts</strong></div>
        <div style={{ color: 'var(--text-muted)' }}>
          Clean sheet : GK/DEF +4 • MIL +1 • Jaune : -1 • Rouge : -3 • Capitaine : x2
        </div>
      </div>

      {tab === 'calendar' && (
        <>
          <div className="chip-row">
            {matchweeks.map((mw) => (
              <button
                key={mw.number}
                className={`chip ${selectedMw === mw.number ? 'active' : ''}`}
                onClick={() => onSelectMw(mw.number)}
              >
                J{mw.number}
              </button>
            ))}
          </div>

          {currentMwObj && (
            <div style={{ fontSize: '0.78rem', color: 'var(--text-muted)', display: 'flex', justifyContent: 'space-between' }}>
              <strong style={{ color: 'var(--gold)' }}>{currentMwObj.label}</strong>
              <span>{currentMwObj.dateRange}</span>
            </div>
          )}

          <div style={{ display: 'flex', flexDirection: 'column', gap: 10 }}>
            {mwFixtures.map(renderFixtureCard)}
          </div>
        </>
      )}

      {tab === 'live' && (
        <div style={{ display: 'flex', flexDirection: 'column', gap: 10 }}>
          {liveFixtures.length > 0 ? (
            liveFixtures.map(renderFixtureCard)
          ) : (
            <div className="card" style={{ textAlign: 'center', padding: 24 }}>
              <Radio size={28} color="var(--gold)" style={{ marginBottom: 8 }} />
              <div style={{ fontWeight: 800, fontSize: '0.98rem' }}>Données indisponibles</div>
              <div style={{ fontSize: '0.78rem', color: 'var(--text-muted)', marginTop: 6 }}>
                {liveSync.messageFr}
              </div>
              <button className="btn btn-gold" style={{ marginTop: 14 }} onClick={onRefreshLive}>
                <RefreshCw size={16} /> Vérifier maintenant
              </button>
            </div>
          )}
        </div>
      )}

      {tab === 'standings' && (
        <div className="card" style={{ padding: 10, overflowX: 'auto' }}>
          <div style={{ display: 'flex', alignItems: 'center', gap: 6, marginBottom: 10, padding: '0 4px' }}>
            <Trophy size={16} color="var(--gold)" />
            <strong style={{ fontSize: '0.86rem' }}>Classement officiel Ligue 1 (auto-calculé)</strong>
          </div>
          <table style={{ width: '100%', borderCollapse: 'collapse', fontSize: '0.74rem' }}>
            <thead>
              <tr style={{ color: 'var(--text-muted)', borderBottom: '1px solid var(--border-subtle)' }}>
                <th style={{ textAlign: 'left', padding: '6px 4px' }}>#</th>
                <th style={{ textAlign: 'left', padding: '6px 4px' }}>Club</th>
                <th style={{ padding: '6px 3px' }}>MJ</th>
                <th style={{ padding: '6px 3px' }}>G</th>
                <th style={{ padding: '6px 3px' }}>N</th>
                <th style={{ padding: '6px 3px' }}>P</th>
                <th style={{ padding: '6px 3px' }}>DB</th>
                <th style={{ padding: '6px 4px', color: 'var(--gold)' }}>Pts</th>
              </tr>
            </thead>
            <tbody>
              {standings.map((r, idx) => (
                <tr key={r.clubCode} style={{ borderBottom: '1px solid rgba(50,80,122,0.3)' }}>
                  <td style={{ padding: '7px 4px', fontWeight: 800, color: idx < 3 ? 'var(--gold)' : 'var(--text-muted)' }}>
                    {idx + 1}
                  </td>
                  <td style={{ padding: '7px 4px' }}>
                    <div style={{ display: 'flex', alignItems: 'center', gap: 6 }}>
                      <ClubLogo clubCode={r.clubCode} color={r.primaryColor} size={22} alt={r.clubName} />
                      <span style={{ fontWeight: 700, whiteSpace: 'nowrap' }}>{r.clubCode}</span>
                    </div>
                  </td>
                  <td style={{ textAlign: 'center', padding: '7px 3px' }}>{r.played}</td>
                  <td style={{ textAlign: 'center', padding: '7px 3px' }}>{r.won}</td>
                  <td style={{ textAlign: 'center', padding: '7px 3px' }}>{r.drawn}</td>
                  <td style={{ textAlign: 'center', padding: '7px 3px' }}>{r.lost}</td>
                  <td style={{ textAlign: 'center', padding: '7px 3px' }}>{r.goalDiff > 0 ? `+${r.goalDiff}` : r.goalDiff}</td>
                  <td style={{ textAlign: 'center', padding: '7px 4px', fontWeight: 900, color: 'var(--gold)' }}>{r.points}</td>
                </tr>
              ))}
            </tbody>
          </table>
        </div>
      )}
    </div>
  );
}
