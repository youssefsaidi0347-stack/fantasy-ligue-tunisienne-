import { useMemo, useState } from 'react';
import { Radio, RefreshCw, Trophy } from 'lucide-react';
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
  const base = import.meta.env.BASE_URL;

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
          borderColor: isLive ? 'rgba(255,91,98,0.85)' : undefined,
          boxShadow: isLive
            ? '0 0 24px rgba(255,91,98,0.18), inset 0 1px 0 rgba(255,255,255,0.12)'
            : undefined,
          display: 'flex',
          flexDirection: 'column',
          gap: 11,
        }}
      >
        <div style={{ display: 'flex', justifyContent: 'space-between', alignItems: 'center', gap: 8 }}>
          <span style={{ fontSize: '0.71rem', color: 'var(--text-muted)', overflow: 'hidden', textOverflow: 'ellipsis', whiteSpace: 'nowrap' }}>
            J{fx.matchweekNumber} • {fx.stadiumName}
          </span>
          <span className="status-pill" style={{ color }}>
            {isLive && <span className="pulse-dot" />}
            {fx.statusLabel}
          </span>
        </div>

        {/* Broadcast Scoreboard Row */}
        <div style={{ display: 'grid', gridTemplateColumns: '1fr auto 1fr', alignItems: 'center', gap: 10 }}>
          <div style={{ display: 'flex', flexDirection: 'column', alignItems: 'center', gap: 6, textAlign: 'center' }}>
            <ClubLogo clubCode={fx.homeCode} color={fx.homeColor} size={46} alt={fx.homeClub} />
            <span style={{ fontSize: '0.76rem', fontWeight: 800, lineHeight: 1.2 }}>{fx.homeClub}</span>
          </div>

          <div
            style={{
              background: 'linear-gradient(180deg, rgba(8,18,36,0.95) 0%, rgba(16,32,58,0.92) 100%)',
              border: `1px solid ${isLive ? 'var(--error)' : 'rgba(240,194,75,0.3)'}`,
              borderRadius: 14,
              padding: '9px 14px',
              textAlign: 'center',
              minWidth: 104,
              boxShadow: 'inset 0 2px 10px rgba(0,0,0,0.45)',
            }}
          >
            <div
              className="font-display"
              style={{
                fontSize: '1.75rem',
                fontWeight: 900,
                lineHeight: 1,
                color: isLive ? 'var(--error)' : isFinished ? 'var(--gold)' : '#fff',
              }}
            >
              {hasScore ? `${fx.homeScore} – ${fx.awayScore}` : 'VS'}
            </div>
            {(isLive || isFinished) && (
              <div
                style={{
                  fontSize: '0.62rem',
                  fontWeight: 800,
                  marginTop: 2,
                  color: isLive ? 'var(--error)' : 'var(--success)',
                  textTransform: 'uppercase',
                  letterSpacing: '0.04em',
                }}
              >
                {isLive ? 'En cours' : 'Score final'}
              </div>
            )}
            <div style={{ fontSize: '0.62rem', color: 'var(--text-muted)', marginTop: 3, lineHeight: 1.2 }}>
              {fx.kickoffLabel}
            </div>
          </div>

          <div style={{ display: 'flex', flexDirection: 'column', alignItems: 'center', gap: 6, textAlign: 'center' }}>
            <ClubLogo clubCode={fx.awayCode} color={fx.awayColor} size={46} alt={fx.awayClub} />
            <span style={{ fontSize: '0.76rem', fontWeight: 800, lineHeight: 1.2 }}>{fx.awayClub}</span>
          </div>
        </div>

        <div style={{ borderTop: '1px solid rgba(114,152,206,0.2)', paddingTop: 9 }}>
          <div style={{ fontSize: '0.65rem', fontWeight: 800, color: isLive ? 'var(--error)' : 'var(--gold)', marginBottom: 5, letterSpacing: '0.05em' }}>
            {isLive ? 'BUTEURS & PASSES EN DIRECT' : isFinished ? 'BUTEURS & DÉTAILS' : 'STATUT & STATS FANTASY'}
          </div>
          {goals.length > 0 ? (
            <div style={{ display: 'flex', flexDirection: 'column', gap: 5 }}>
              {goals.map((g, i) => (
                <div key={i} style={{ fontSize: '0.77rem' }}>
                  <div style={{ display: 'flex', alignItems: 'center', gap: 6 }}>
                    <span>⚽</span>
                    {g.minuteLabel && (
                      <span
                        className="font-display"
                        style={{
                          fontSize: '0.78rem',
                          fontWeight: 800,
                          color: isLive ? 'var(--error)' : 'var(--gold)',
                          background: 'rgba(8,18,36,0.85)',
                          padding: '0 6px',
                          borderRadius: 5,
                        }}
                      >
                        {g.minuteLabel}
                      </span>
                    )}
                    <strong style={{ color: '#fff' }}>{g.scorerName}</strong>
                    <span style={{ color: 'var(--text-subtle)', fontSize: '0.7rem' }}>({g.teamCode})</span>
                  </div>
                  {g.assistName && (
                    <div style={{ fontSize: '0.7rem', color: 'var(--text-muted)', paddingLeft: 24 }}>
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
    <div style={{ display: 'flex', flexDirection: 'column', gap: 14 }}>
      {/* League Banner Header */}
      <div className="hero-banner" style={{ borderRadius: 20 }}>
        <img src={`${base}images/league_banner.jpg`} alt="" className="hero-bg-img" aria-hidden="true" />
        <div
          className="hero-scrim"
          style={{
            background: 'linear-gradient(90deg, rgba(8,18,36,0.92) 0%, rgba(15,31,58,0.74) 100%)',
          }}
        />
        <div
          style={{
            position: 'relative',
            zIndex: 1,
            padding: '15px 16px',
            display: 'flex',
            alignItems: 'center',
            justifyContent: 'space-between',
            gap: 12,
          }}
        >
          <div style={{ minWidth: 0 }}>
            <div className="font-display" style={{ fontWeight: 900, fontSize: '1.35rem', display: 'flex', alignItems: 'center', gap: 8 }}>
              <Radio size={18} color={liveSync.liveMatchesCount > 0 ? 'var(--error)' : 'var(--gold)'} />
              LIGUE 1 • {liveSync.sourceName.toUpperCase()}
            </div>
            <div style={{ fontSize: '0.74rem', color: 'var(--text-muted)', marginTop: 2 }}>
              {liveSync.messageFr}
            </div>
          </div>
          <button className="icon-btn" onClick={onRefreshLive} aria-label="Actualiser les scores">
            <RefreshCw size={18} />
          </button>
        </div>
      </div>

      {/* Tabs */}
      <div style={{ display: 'grid', gridTemplateColumns: 'repeat(3, 1fr)', gap: 8 }}>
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
      <div
        className="card-elevated"
        style={{
          fontSize: '0.73rem',
          lineHeight: 1.55,
          borderColor: 'rgba(240,194,75,0.32)',
          background: 'linear-gradient(95deg, rgba(240,194,75,0.12), rgba(16,32,58,0.88))',
        }}
      >
        <div className="font-display" style={{ color: 'var(--gold)', fontWeight: 800, fontSize: '0.88rem', letterSpacing: '0.04em' }}>
          BARÈME POINTS FANTASY (ÉVÉNEMENTS VÉRIFIÉS)
        </div>
        <div>
          But : <strong style={{ color: 'var(--gold-soft)' }}>+6 pts (tous postes)</strong> • Passe décisive :{' '}
          <strong style={{ color: 'var(--gold-soft)' }}>+4 pts</strong>
        </div>
        <div style={{ color: 'var(--text-muted)' }}>
          Clean sheet : GK/DEF +4 • MIL +1 • Jaune : -1 • Rouge : -3 • Capitaine : ×2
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
            <div style={{ fontSize: '0.8rem', color: 'var(--text-muted)', display: 'flex', justifyContent: 'space-between', padding: '0 2px' }}>
              <strong className="font-display" style={{ color: 'var(--gold)', fontSize: '1.05rem', letterSpacing: '0.03em' }}>
                {currentMwObj.label.toUpperCase()}
              </strong>
              <span>{currentMwObj.dateRange}</span>
            </div>
          )}

          <div className="grid-cards">
            {mwFixtures.map(renderFixtureCard)}
          </div>
        </>
      )}

      {tab === 'live' && (
        <div className={liveFixtures.length > 0 ? 'grid-cards' : ''}>
          {liveFixtures.length > 0 ? (
            liveFixtures.map(renderFixtureCard)
          ) : (
            <div className="card" style={{ textAlign: 'center', padding: 28 }}>
              <Radio size={32} color="var(--gold)" style={{ marginBottom: 10 }} />
              <div className="font-display" style={{ fontWeight: 900, fontSize: '1.3rem' }}>
                Données indisponibles
              </div>
              <div style={{ fontSize: '0.8rem', color: 'var(--text-muted)', marginTop: 6 }}>
                {liveSync.messageFr}
              </div>
              <button className="btn btn-gold" style={{ marginTop: 16 }} onClick={onRefreshLive}>
                <RefreshCw size={16} /> Vérifier maintenant
              </button>
            </div>
          )}
        </div>
      )}

      {tab === 'standings' && (
        <div className="card" style={{ padding: 12, overflowX: 'auto' }}>
          <div style={{ display: 'flex', alignItems: 'center', gap: 8, marginBottom: 10, padding: '0 4px' }}>
            <Trophy size={18} color="var(--gold)" />
            <strong className="font-display" style={{ fontSize: '1.1rem', letterSpacing: '0.03em' }}>
              CLASSEMENT OFFICIEL LIGUE 1
            </strong>
          </div>
          <table className="standings-table">
            <thead>
              <tr>
                <th style={{ textAlign: 'left' }}>#</th>
                <th style={{ textAlign: 'left' }}>Club</th>
                <th>MJ</th>
                <th>G</th>
                <th>N</th>
                <th>P</th>
                <th>DB</th>
                <th style={{ color: 'var(--gold)' }}>Pts</th>
              </tr>
            </thead>
            <tbody>
              {standings.map((r, idx) => {
                const zoneColor =
                  idx < 2 ? 'var(--gold)' : idx === 2 ? 'var(--success)' : idx >= standings.length - 2 ? 'var(--error)' : 'transparent';
                return (
                  <tr key={r.clubCode} className="std-row">
                    <td style={{ padding: '8px 4px', fontWeight: 900, borderLeft: `3px solid ${zoneColor}`, color: idx < 3 ? 'var(--gold)' : 'var(--text-muted)' }}>
                      {idx + 1}
                    </td>
                    <td style={{ padding: '8px 4px' }}>
                      <div style={{ display: 'flex', alignItems: 'center', gap: 8 }}>
                        <ClubLogo clubCode={r.clubCode} color={r.primaryColor} size={24} alt={r.clubName} />
                        <span style={{ fontWeight: 800, whiteSpace: 'nowrap' }}>{r.clubCode}</span>
                      </div>
                    </td>
                    <td style={{ textAlign: 'center', padding: '8px 3px' }}>{r.played}</td>
                    <td style={{ textAlign: 'center', padding: '8px 3px' }}>{r.won}</td>
                    <td style={{ textAlign: 'center', padding: '8px 3px' }}>{r.drawn}</td>
                    <td style={{ textAlign: 'center', padding: '8px 3px' }}>{r.lost}</td>
                    <td style={{ textAlign: 'center', padding: '8px 3px', color: r.goalDiff > 0 ? 'var(--success)' : r.goalDiff < 0 ? 'var(--error)' : 'var(--text-muted)' }}>
                      {r.goalDiff > 0 ? `+${r.goalDiff}` : r.goalDiff}
                    </td>
                    <td className="font-display" style={{ textAlign: 'center', padding: '8px 4px', fontWeight: 900, fontSize: '1.05rem', color: 'var(--gold)' }}>
                      {r.points}
                    </td>
                  </tr>
                );
              })}
            </tbody>
          </table>
        </div>
      )}
    </div>
  );
}
