import { useMemo, useState } from 'react';
import { AlertTriangle, ArrowLeftRight, Crown, RotateCcw } from 'lucide-react';
import type { Formation, Player, UserTeam } from '../types';
import {
  FORMATION_COUNTS,
  formatTndShort,
  getSquadClubCounts,
  MAX_CLUB_ERROR_MESSAGE,
  MAX_PLAYERS_PER_CLUB,
  POSITION_COLORS,
} from '../utils/format';
import { ClubLogo } from '../components/ClubLogo';

interface MyTeamPageProps {
  team: UserTeam;
  playersById: Map<string, Player>;
  remainingBudget: number;
  userTotalPoints: number;
  onChangeFormation: (f: Formation) => void;
  onSetCaptain: (playerId: string) => void;
  onSwapPlayers: (idA: string, idB: string) => void;
  onRenameTeam: (name: string) => void;
  onResetTeam: () => void;
  onOpenTransfers: () => void;
  onReplacePlayer: (playerId: string) => void;
}

const FORMATIONS: Formation[] = ['4-3-3', '4-4-2', '3-4-3', '3-5-2'];

export function MyTeamPage({
  team,
  playersById,
  remainingBudget,
  userTotalPoints,
  onChangeFormation,
  onSetCaptain,
  onSwapPlayers,
  onRenameTeam,
  onResetTeam,
  onOpenTransfers,
  onReplacePlayer,
}: MyTeamPageProps) {
  const [selectedId, setSelectedId] = useState<string | null>(null);
  const [editingName, setEditingName] = useState(false);
  const [draftName, setDraftName] = useState(team.teamName);

  const starters = team.members
    .filter((m) => m.isStarter)
    .map((m) => playersById.get(m.playerId))
    .filter((p): p is Player => Boolean(p));

  const bench = team.members
    .filter((m) => !m.isStarter)
    .map((m) => playersById.get(m.playerId))
    .filter((p): p is Player => Boolean(p));

  const clubCounts = useMemo(
    () => getSquadClubCounts(team.members, playersById),
    [team.members, playersById]
  );
  const overLimitClubs = useMemo(
    () => Array.from(clubCounts.values()).filter((c) => c.count > MAX_PLAYERS_PER_CLUB),
    [clubCounts]
  );

  const rows: Array<{ label: string; list: Player[] }> = [
    { label: 'FWD', list: starters.filter((p) => p.position === 'FWD') },
    { label: 'MID', list: starters.filter((p) => p.position === 'MID') },
    { label: 'DEF', list: starters.filter((p) => p.position === 'DEF') },
    { label: 'GK', list: starters.filter((p) => p.position === 'GK') },
  ];

  const handleTapPlayer = (p: Player) => {
    if (!selectedId) {
      setSelectedId(p.id);
      return;
    }
    if (selectedId === p.id) {
      setSelectedId(null);
      return;
    }
    onSwapPlayers(selectedId, p.id);
    setSelectedId(null);
  };

  const selectedPlayer = selectedId ? playersById.get(selectedId) || null : null;
  const selectedIsStarter = selectedId
    ? team.members.some((m) => m.playerId === selectedId && m.isStarter)
    : false;
  const starterCount =
    FORMATION_COUNTS[team.formation].GK +
    FORMATION_COUNTS[team.formation].DEF +
    FORMATION_COUNTS[team.formation].MID +
    FORMATION_COUNTS[team.formation].FWD;

  return (
    <div style={{ display: 'flex', flexDirection: 'column', gap: 14 }}>
      {/* Team Header */}
      <div className="card" style={{ display: 'flex', flexDirection: 'column', gap: 12 }}>
        <div style={{ display: 'flex', justifyContent: 'space-between', alignItems: 'center', gap: 10 }}>
          {editingName ? (
            <div style={{ display: 'flex', gap: 6, flex: 1 }}>
              <input
                className="input"
                value={draftName}
                onChange={(e) => setDraftName(e.target.value)}
                maxLength={32}
              />
              <button
                className="btn btn-gold"
                onClick={() => {
                  if (draftName.trim()) onRenameTeam(draftName.trim());
                  setEditingName(false);
                }}
              >
                OK
              </button>
            </div>
          ) : (
            <div onClick={() => { setDraftName(team.teamName); setEditingName(true); }} style={{ cursor: 'pointer' }}>
              <h1 className="font-display" style={{ fontSize: '1.6rem', fontWeight: 900, lineHeight: 1 }}>
                {team.teamName}
              </h1>
              <div style={{ fontSize: '0.75rem', color: 'var(--text-muted)', marginTop: 4 }}>
                Touchez le nom pour renommer • <strong style={{ color: 'var(--gold)' }}>{userTotalPoints} pts</strong>
              </div>
            </div>
          )}
          <div className="stat-tile" style={{ padding: '7px 12px', textAlign: 'right' }}>
            <div style={{ fontSize: '0.64rem', color: 'var(--text-muted)', textTransform: 'uppercase' }}>Banque</div>
            <div className="font-display" style={{ fontWeight: 900, color: 'var(--success)', fontSize: '1.2rem', lineHeight: 1.1 }}>
              {formatTndShort(remainingBudget)}
            </div>
          </div>
        </div>

        <div className="chip-row" style={{ alignItems: 'center' }}>
          <span style={{ fontSize: '0.72rem', fontWeight: 700, color: 'var(--text-subtle)', marginRight: 4 }}>
            FORMATION
          </span>
          {FORMATIONS.map((f) => (
            <button
              key={f}
              className={`chip ${team.formation === f ? 'active' : ''}`}
              onClick={() => onChangeFormation(f)}
            >
              {f}
            </button>
          ))}
        </div>

        <div style={{ display: 'flex', alignItems: 'center', flexWrap: 'wrap', gap: 6 }}>
          <span style={{ fontSize: '0.68rem', fontWeight: 700, color: 'var(--text-subtle)', marginRight: 2 }}>
            MAX {MAX_PLAYERS_PER_CLUB}/CLUB :
          </span>
          {Array.from(clubCounts.values())
            .sort((a, b) => b.count - a.count || a.code.localeCompare(b.code))
            .map((entry) => {
              const over = entry.count > MAX_PLAYERS_PER_CLUB;
              const full = entry.count === MAX_PLAYERS_PER_CLUB;
              return (
                <span
                  key={entry.code}
                  style={{
                    fontSize: '0.64rem',
                    fontWeight: 800,
                    padding: '2px 7px',
                    borderRadius: 999,
                    border: `1px solid ${over ? 'rgba(239,90,90,0.75)' : full ? 'rgba(240,194,75,0.6)' : 'rgba(114,152,206,0.25)'}`,
                    background: over ? 'rgba(239,90,90,0.16)' : full ? 'rgba(240,194,75,0.14)' : 'rgba(255,255,255,0.04)',
                    color: over ? '#FF8F8F' : full ? 'var(--gold-soft)' : 'var(--text-muted)',
                  }}
                >
                  {entry.code} {entry.count}/{MAX_PLAYERS_PER_CLUB}
                </span>
              );
            })}
        </div>
      </div>

      {overLimitClubs.length > 0 && (
        <div
          className="card"
          role="alert"
          style={{
            borderColor: 'rgba(239,90,90,0.75)',
            background: 'rgba(239,90,90,0.14)',
            display: 'flex',
            alignItems: 'center',
            gap: 10,
            padding: '10px 14px',
            fontSize: '0.8rem',
            fontWeight: 700,
            color: '#FFD0D0',
          }}
        >
          <AlertTriangle size={18} color="#EF5A5A" />
          <span>
            {MAX_CLUB_ERROR_MESSAGE} ({overLimitClubs.map((c) => `${c.code}: ${c.count}/${MAX_PLAYERS_PER_CLUB}`).join(', ')})
          </span>
        </div>
      )}

      {/* Selected Player Action Bar */}
      {selectedPlayer && (
        <div
          className="card"
          style={{
            borderColor: 'var(--gold)',
            background: 'linear-gradient(95deg, rgba(240,194,75,0.2), rgba(20,38,68,0.95))',
            display: 'flex',
            alignItems: 'center',
            justifyContent: 'space-between',
            gap: 10,
            flexWrap: 'wrap',
          }}
        >
          <div style={{ fontSize: '0.84rem' }}>
            <strong style={{ color: 'var(--gold-soft)' }}>{selectedPlayer.name}</strong> ({selectedPlayer.clubCode})
            <div style={{ color: 'var(--text-muted)', fontSize: '0.73rem' }}>
              Touchez un autre joueur de même poste pour échanger.
            </div>
          </div>
          <div style={{ display: 'flex', gap: 6, flexWrap: 'wrap' }}>
            <button
              className="btn btn-gold"
              style={{ minHeight: 38, padding: '6px 12px', fontSize: '0.78rem' }}
              onClick={() => {
                onReplacePlayer(selectedPlayer.id);
                setSelectedId(null);
              }}
            >
              <ArrowLeftRight size={14} /> Replace Player
            </button>
            {selectedIsStarter && selectedPlayer.id !== team.captainPlayerId && (
              <button
                className="btn btn-ghost"
                style={{ minHeight: 38, padding: '6px 12px', fontSize: '0.78rem', borderColor: 'rgba(240,194,75,0.55)', color: 'var(--gold-soft)' }}
                onClick={() => {
                  onSetCaptain(selectedPlayer.id);
                  setSelectedId(null);
                }}
              >
                <Crown size={14} /> Capitaine (×2)
              </button>
            )}
            <button
              className="btn btn-ghost"
              style={{ minHeight: 38, padding: '6px 12px', fontSize: '0.78rem' }}
              onClick={() => setSelectedId(null)}
            >
              Annuler
            </button>
          </div>
        </div>
      )}

      {/* Broadcast Football Pitch with realistic SVG field markings */}
      <div className="pitch">
        <svg className="pitch-svg-lines" viewBox="0 0 400 560" preserveAspectRatio="none" aria-hidden="true">
          {/* Outer touchline */}
          <rect x="14" y="14" width="372" height="532" rx="6" fill="none" stroke="#FFFFFF" strokeWidth="2.5" />
          {/* Halfway line & center circle */}
          <line x1="14" y1="280" x2="386" y2="280" stroke="#FFFFFF" strokeWidth="2" />
          <circle cx="200" cy="280" r="50" fill="none" stroke="#FFFFFF" strokeWidth="2" />
          <circle cx="200" cy="280" r="4" fill="#FFFFFF" />
          {/* Top penalty box */}
          <rect x="92" y="14" width="216" height="82" fill="none" stroke="#FFFFFF" strokeWidth="2" />
          <rect x="146" y="14" width="108" height="30" fill="none" stroke="#FFFFFF" strokeWidth="2" />
          <path d="M 156 96 A 50 50 0 0 0 244 96" fill="none" stroke="#FFFFFF" strokeWidth="2" />
          {/* Bottom penalty box */}
          <rect x="92" y="464" width="216" height="82" fill="none" stroke="#FFFFFF" strokeWidth="2" />
          <rect x="146" y="516" width="108" height="30" fill="none" stroke="#FFFFFF" strokeWidth="2" />
          <path d="M 156 464 A 50 50 0 0 1 244 464" fill="none" stroke="#FFFFFF" strokeWidth="2" />
        </svg>

        {rows.map((row) => (
          <div className="pitch-row" key={row.label}>
            {row.list.map((p) => {
              const isCap = p.id === team.captainPlayerId;
              const isVice = p.id === team.viceCaptainPlayerId;
              const pts = (p.fantasyPoints ?? 0) * (isCap ? 2 : 1);
              return (
                <button
                  key={p.id}
                  className={`player-node ${selectedId === p.id ? 'selected' : ''}`}
                  onClick={() => handleTapPlayer(p)}
                >
                  <div style={{ position: 'relative' }}>
                    <ClubLogo clubCode={p.clubCode} color={p.clubColor} size={46} alt={p.club} />
                    {(isCap || isVice) && (
                      <span
                        className="badge-cap"
                        style={isVice && !isCap ? { background: 'linear-gradient(135deg,#e3ecf7,#9fb2c9)' } : undefined}
                      >
                        {isCap ? 'C' : 'V'}
                      </span>
                    )}
                  </div>
                  <span
                    className="node-tag"
                    style={{ borderBottom: `2px solid ${POSITION_COLORS[p.position]}` }}
                  >
                    {p.shortName}
                  </span>
                  <span className="node-meta">
                    {pts} pts • {p.priceTnd / 1_000_000}M
                  </span>
                </button>
              );
            })}
          </div>
        ))}
      </div>

      {/* Bench Dugout Deck */}
      <div className="card">
        <div style={{ display: 'flex', justifyContent: 'space-between', alignItems: 'center', marginBottom: 10 }}>
          <span className="font-display" style={{ fontSize: '0.95rem', fontWeight: 800, color: 'var(--gold)', letterSpacing: '0.04em' }}>
            BANC DES REMPLAÇANTS ({bench.length})
          </span>
          <span style={{ fontSize: '0.72rem', color: 'var(--text-muted)' }}>
            {starterCount} titulaires • {team.formation}
          </span>
        </div>
        <div style={{ display: 'grid', gridTemplateColumns: 'repeat(4, 1fr)', gap: 8 }}>
          {bench.map((p) => (
            <button
              key={p.id}
              onClick={() => handleTapPlayer(p)}
              className="card-elevated"
              style={{
                display: 'flex',
                flexDirection: 'column',
                alignItems: 'center',
                gap: 5,
                padding: '10px 4px',
                cursor: 'pointer',
                borderColor: selectedId === p.id ? 'var(--gold)' : undefined,
                borderTop: `2px solid ${POSITION_COLORS[p.position]}`,
              }}
            >
              <ClubLogo clubCode={p.clubCode} color={p.clubColor} size={34} alt={p.club} />
              <span style={{ fontSize: '0.7rem', fontWeight: 800, textAlign: 'center', lineHeight: 1.15 }}>
                {p.shortName}
              </span>
              <span style={{ fontSize: '0.62rem', color: 'var(--gold-soft)', fontWeight: 700 }}>
                {p.position} • {p.priceTnd / 1_000_000}M
              </span>
            </button>
          ))}
        </div>
      </div>

      <div style={{ display: 'flex', gap: 10 }}>
        <button className="btn btn-gold" style={{ flex: 1, minHeight: 48 }} onClick={onOpenTransfers}>
          <ArrowLeftRight size={18} /> Marché des transferts
        </button>
        <button className="btn btn-ghost" style={{ minWidth: 52 }} onClick={onResetTeam} aria-label="Réinitialiser">
          <RotateCcw size={18} />
        </button>
      </div>
    </div>
  );
}
