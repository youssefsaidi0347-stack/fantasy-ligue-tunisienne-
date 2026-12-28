import { useMemo, useState } from 'react';
import { ArrowLeftRight, CheckCircle2 } from 'lucide-react';
import type { Player, UserTeam } from '../types';
import { formatTndShort, POSITION_LABELS } from '../utils/format';
import { ClubLogo } from '../components/ClubLogo';

interface TransfersPageProps {
  team: UserTeam;
  players: Player[];
  remainingBudget: number;
  onExecuteTransfer: (outId: string, inId: string) => void;
}

export function TransfersPage({
  team,
  players,
  remainingBudget,
  onExecuteTransfer,
}: TransfersPageProps) {
  const [outId, setOutId] = useState<string | null>(null);
  const [search, setSearch] = useState('');

  const squadIds = useMemo(() => new Set(team.members.map((m) => m.playerId)), [team.members]);
  const squadPlayers = useMemo(
    () =>
      team.members
        .map((m) => players.find((p) => p.id === m.playerId))
        .filter((p): p is Player => Boolean(p)),
    [team.members, players]
  );

  const selectedOut = outId ? players.find((p) => p.id === outId) || null : null;
  const maxAllowedPrice = selectedOut ? remainingBudget + selectedOut.priceTnd : remainingBudget;

  const candidates = useMemo(() => {
    if (!selectedOut) return [];
    const q = search.trim().toLowerCase();
    return players
      .filter(
        (p) =>
          p.position === selectedOut.position &&
          !squadIds.has(p.id) &&
          p.priceTnd <= maxAllowedPrice &&
          (!q || p.name.toLowerCase().includes(q) || p.clubCode.toLowerCase().includes(q))
      )
      .sort((a, b) => b.priceTnd - a.priceTnd);
  }, [players, selectedOut, squadIds, maxAllowedPrice, search]);

  return (
    <div style={{ display: 'flex', flexDirection: 'column', gap: 12 }}>
      <div className="card" style={{ display: 'flex', justifyContent: 'space-between', alignItems: 'center' }}>
        <div>
          <h1 style={{ fontSize: '1.15rem', fontWeight: 900 }}>TRANSFERTS</h1>
          <div style={{ fontSize: '0.74rem', color: 'var(--text-muted)' }}>
            Transferts gratuits : {team.freeTransfersRemaining}
          </div>
        </div>
        <div style={{ textAlign: 'right' }}>
          <div style={{ fontSize: '0.68rem', color: 'var(--text-muted)' }}>Banque</div>
          <div style={{ fontWeight: 900, color: 'var(--success)' }}>{formatTndShort(remainingBudget)}</div>
        </div>
      </div>

      {!selectedOut ? (
        <>
          <div style={{ fontSize: '0.8rem', fontWeight: 700, color: 'var(--gold)' }}>
            1. Choisissez le joueur à sortir de votre équipe :
          </div>
          <div style={{ display: 'flex', flexDirection: 'column', gap: 8 }}>
            {squadPlayers.map((p) => (
              <button
                key={p.id}
                className="card"
                onClick={() => setOutId(p.id)}
                style={{ display: 'flex', alignItems: 'center', gap: 10, cursor: 'pointer', textAlign: 'left' }}
              >
                <ClubLogo clubCode={p.clubCode} color={p.clubColor} size={36} alt={p.club} />
                <div style={{ flex: 1 }}>
                  <div style={{ fontWeight: 800, fontSize: '0.88rem' }}>{p.name}</div>
                  <div style={{ fontSize: '0.72rem', color: 'var(--text-muted)' }}>
                    {POSITION_LABELS[p.position]} • {p.club}
                  </div>
                </div>
                <span style={{ fontWeight: 900, color: 'var(--gold)' }}>{formatTndShort(p.priceTnd)}</span>
              </button>
            ))}
          </div>
        </>
      ) : (
        <>
          <div className="card" style={{ borderColor: 'var(--gold)', display: 'flex', justifyContent: 'space-between', alignItems: 'center' }}>
            <div>
              <div style={{ fontSize: '0.72rem', color: 'var(--gold)', fontWeight: 800 }}>SORTIE</div>
              <div style={{ fontWeight: 900 }}>{selectedOut.name}</div>
              <div style={{ fontSize: '0.74rem', color: 'var(--text-muted)' }}>
                Budget max recrue : {formatTndShort(maxAllowedPrice)}
              </div>
            </div>
            <button className="btn btn-ghost" onClick={() => setOutId(null)}>Changer</button>
          </div>

          <input
            className="input"
            placeholder={`Rechercher un ${POSITION_LABELS[selectedOut.position].toLowerCase()}…`}
            value={search}
            onChange={(e) => setSearch(e.target.value)}
          />

          <div style={{ display: 'flex', flexDirection: 'column', gap: 8 }}>
            {candidates.slice(0, 60).map((p) => (
              <div key={p.id} className="card" style={{ display: 'flex', alignItems: 'center', gap: 10, padding: 12 }}>
                <ClubLogo clubCode={p.clubCode} color={p.clubColor} size={36} alt={p.club} />
                <div style={{ flex: 1, minWidth: 0 }}>
                  <div style={{ fontWeight: 800, fontSize: '0.88rem' }}>{p.name}</div>
                  <div style={{ fontSize: '0.72rem', color: 'var(--text-muted)' }}>{p.club}</div>
                </div>
                <span style={{ fontWeight: 900, color: 'var(--gold)', fontSize: '0.82rem' }}>
                  {formatTndShort(p.priceTnd)}
                </span>
                <button
                  className="btn btn-gold"
                  style={{ minHeight: 36, padding: '6px 10px', fontSize: '0.76rem' }}
                  onClick={() => {
                    onExecuteTransfer(selectedOut.id, p.id);
                    setOutId(null);
                    setSearch('');
                  }}
                >
                  <ArrowLeftRight size={14} /> Choisir
                </button>
              </div>
            ))}
            {candidates.length === 0 && (
              <div className="card" style={{ textAlign: 'center', color: 'var(--text-muted)', fontSize: '0.84rem' }}>
                <CheckCircle2 size={20} style={{ marginBottom: 6 }} />
                <div>Aucun joueur disponible dans ce budget.</div>
              </div>
            )}
          </div>
        </>
      )}
    </div>
  );
}
