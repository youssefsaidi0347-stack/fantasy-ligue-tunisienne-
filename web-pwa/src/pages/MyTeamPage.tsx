import { useState } from 'react';
import { ArrowLeftRight, Crown, RotateCcw } from 'lucide-react';
import type { Formation, Player, UserTeam } from '../types';
import { FORMATION_COUNTS, formatTndShort } from '../utils/format';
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

  return (
    <div style={{ display: 'flex', flexDirection: 'column', gap: 12 }}>
      <div className="card" style={{ display: 'flex', flexDirection: 'column', gap: 10 }}>
        <div style={{ display: 'flex', justifyContent: 'space-between', alignItems: 'center', gap: 8 }}>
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
              <h1 style={{ fontSize: '1.15rem', fontWeight: 900 }}>{team.teamName}</h1>
              <div style={{ fontSize: '0.74rem', color: 'var(--text-muted)' }}>
                Touchez le nom pour renommer • {userTotalPoints} pts Fantasy
              </div>
            </div>
          )}
          <div style={{ textAlign: 'right' }}>
            <div style={{ fontSize: '0.68rem', color: 'var(--text-muted)' }}>Banque</div>
            <div style={{ fontWeight: 900, color: 'var(--gold)', fontSize: '0.92rem' }}>
              {formatTndShort(remainingBudget)}
            </div>
          </div>
        </div>

        <div className="chip-row">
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
      </div>

      {selectedPlayer && (
        <div
          className="card"
          style={{
            borderColor: 'var(--gold)',
            display: 'flex',
            alignItems: 'center',
            justifyContent: 'space-between',
            gap: 8,
            flexWrap: 'wrap',
          }}
        >
          <div style={{ fontSize: '0.82rem' }}>
            <strong style={{ color: 'var(--gold)' }}>{selectedPlayer.name}</strong> ({selectedPlayer.clubCode})
            <div style={{ color: 'var(--text-muted)', fontSize: '0.72rem' }}>
              Touchez un autre joueur de même poste pour échanger.
            </div>
          </div>
          <div style={{ display: 'flex', gap: 6 }}>
            <button
              className="btn btn-gold"
              style={{ minHeight: 36, padding: '6px 10px', fontSize: '0.76rem' }}
              onClick={() => {
                onSetCaptain(selectedPlayer.id);
                setSelectedId(null);
              }}
            >
              <Crown size={14} /> Capitaine (x2)
            </button>
            <button
              className="btn btn-ghost"
              style={{ minHeight: 36, padding: '6px 10px', fontSize: '0.76rem' }}
              onClick={() => setSelectedId(null)}
            >
              Annuler
            </button>
          </div>
        </div>
      )}

      {/* Pitch View */}
      <div className="pitch">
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
                    <ClubLogo clubCode={p.clubCode} color={p.clubColor} size={42} alt={p.club} />
                    {(isCap || isVice) && (
                      <span
                        className="badge-cap"
                        style={isVice && !isCap ? { background: '#C6D1DE' } : undefined}
                      >
                        {isCap ? 'C' : 'V'}
                      </span>
                    )}
                  </div>
                  <span className="node-tag">{p.shortName}</span>
                  <span className="node-meta">
                    {pts} pts • {p.priceTnd / 1_000_000}M
                  </span>
                </button>
              );
            })}
          </div>
        ))}
      </div>

      {/* Bench */}
      <div className="card">
        <div style={{ fontSize: '0.78rem', fontWeight: 800, color: 'var(--gold)', marginBottom: 10 }}>
          REMPLAÇANTS ({bench.length}) • {FORMATION_COUNTS[team.formation].GK + FORMATION_COUNTS[team.formation].DEF + FORMATION_COUNTS[team.formation].MID + FORMATION_COUNTS[team.formation].FWD} TITULAIRES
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
                gap: 4,
                padding: '8px 4px',
                cursor: 'pointer',
                borderColor: selectedId === p.id ? 'var(--gold)' : undefined,
              }}
            >
              <ClubLogo clubCode={p.clubCode} color={p.clubColor} size={32} alt={p.club} />
              <span style={{ fontSize: '0.68rem', fontWeight: 700, textAlign: 'center' }}>
                {p.shortName}
              </span>
              <span style={{ fontSize: '0.62rem', color: 'var(--text-muted)' }}>
                {p.position} • {p.priceTnd / 1_000_000}M
              </span>
            </button>
          ))}
        </div>
      </div>

      <div style={{ display: 'flex', gap: 10 }}>
        <button className="btn btn-gold" style={{ flex: 1 }} onClick={onOpenTransfers}>
          <ArrowLeftRight size={18} /> Faire un transfert
        </button>
        <button className="btn btn-ghost" onClick={onResetTeam} aria-label="Réinitialiser">
          <RotateCcw size={18} />
        </button>
      </div>
    </div>
  );
}
