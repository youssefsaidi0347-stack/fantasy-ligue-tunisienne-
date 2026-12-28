import { useMemo, useState } from 'react';
import { ArrowLeftRight, CheckCircle2 } from 'lucide-react';
import type { Player, UserTeam } from '../types';
import { formatTndShort, POSITION_COLORS, POSITION_LABELS, TOTAL_BUDGET_TND } from '../utils/format';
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

  const usedPct = Math.min(100, Math.max(0, ((TOTAL_BUDGET_TND - remainingBudget) / TOTAL_BUDGET_TND) * 100));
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
    <div style={{ display: 'flex', flexDirection: 'column', gap: 14 }}>
      <div className="card" style={{ display: 'flex', flexDirection: 'column', gap: 10 }}>
        <div style={{ display: 'flex', justifyContent: 'space-between', alignItems: 'center' }}>
          <div>
            <h1 className="font-display" style={{ fontSize: '1.65rem', fontWeight: 900, lineHeight: 1 }}>
              MARCHÉ DES <span style={{ color: 'var(--gold)' }}>TRANSFERTS</span>
            </h1>
            <div style={{ fontSize: '0.74rem', color: 'var(--text-muted)', marginTop: 3 }}>
              Transferts gratuits restants : <strong style={{ color: '#fff' }}>{team.freeTransfersRemaining}</strong>
            </div>
          </div>
          <div className="stat-tile" style={{ padding: '7px 12px', textAlign: 'right' }}>
            <div style={{ fontSize: '0.62rem', color: 'var(--text-muted)', textTransform: 'uppercase' }}>Banque</div>
            <div className="font-display" style={{ fontWeight: 900, color: 'var(--success)', fontSize: '1.2rem', lineHeight: 1.1 }}>
              {formatTndShort(remainingBudget)}
            </div>
          </div>
        </div>
        <div className="budget-track">
          <div className="budget-fill" style={{ width: `${usedPct}%` }} />
        </div>
        <div style={{ display: 'flex', justifyContent: 'space-between', fontSize: '0.68rem', color: 'var(--text-subtle)' }}>
          <span>Utilisé : {formatTndShort(TOTAL_BUDGET_TND - remainingBudget)}</span>
          <span>Budget max : {formatTndShort(TOTAL_BUDGET_TND)}</span>
        </div>
      </div>

      {!selectedOut ? (
        <>
          <div className="font-display" style={{ fontSize: '0.96rem', fontWeight: 800, color: 'var(--gold)', letterSpacing: '0.03em' }}>
            1. CHOISISSEZ LE JOUEUR À REMPLACER
          </div>
          <div className="grid-cards">
            {squadPlayers.map((p) => (
              <button
                key={p.id}
                className="card card-interactive"
                onClick={() => setOutId(p.id)}
                style={{
                  display: 'flex',
                  alignItems: 'center',
                  gap: 11,
                  padding: '12px 12px 12px 14px',
                  borderLeft: `4px solid ${POSITION_COLORS[p.position]}`,
                }}
              >
                <ClubLogo clubCode={p.clubCode} color={p.clubColor} size={40} alt={p.club} />
                <div style={{ flex: 1, minWidth: 0 }}>
                  <div style={{ fontWeight: 800, fontSize: '0.9rem' }}>{p.name}</div>
                  <div style={{ fontSize: '0.72rem', color: 'var(--text-muted)' }}>
                    {POSITION_LABELS[p.position]} • {p.club}
                  </div>
                </div>
                <span className="font-display" style={{ fontWeight: 900, color: 'var(--gold)', fontSize: '1.1rem' }}>
                  {formatTndShort(p.priceTnd)}
                </span>
              </button>
            ))}
          </div>
        </>
      ) : (
        <>
          <div
            className="card"
            style={{
              borderColor: 'var(--gold)',
              background: 'linear-gradient(95deg, rgba(240,194,75,0.2), rgba(20,38,68,0.95))',
              display: 'flex',
              justifyContent: 'space-between',
              alignItems: 'center',
              gap: 10,
            }}
          >
            <div>
              <div style={{ fontSize: '0.68rem', color: 'var(--gold)', fontWeight: 800, letterSpacing: '0.05em' }}>
                SORTIE • {POSITION_LABELS[selectedOut.position].toUpperCase()}
              </div>
              <div style={{ fontWeight: 900, fontSize: '1rem' }}>{selectedOut.name}</div>
              <div style={{ fontSize: '0.74rem', color: 'var(--text-muted)' }}>
                Budget max recrue : <strong style={{ color: 'var(--success)' }}>{formatTndShort(maxAllowedPrice)}</strong>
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

          <div className="grid-cards">
            {candidates.slice(0, 60).map((p) => (
              <div
                key={p.id}
                className="card"
                style={{
                  display: 'flex',
                  alignItems: 'center',
                  gap: 10,
                  padding: 12,
                  borderLeft: `4px solid ${POSITION_COLORS[p.position]}`,
                }}
              >
                <ClubLogo clubCode={p.clubCode} color={p.clubColor} size={38} alt={p.club} />
                <div style={{ flex: 1, minWidth: 0 }}>
                  <div style={{ fontWeight: 800, fontSize: '0.88rem' }}>{p.name}</div>
                  <div style={{ fontSize: '0.72rem', color: 'var(--text-muted)' }}>{p.club}</div>
                </div>
                <span className="font-display" style={{ fontWeight: 900, color: 'var(--gold)', fontSize: '1.05rem' }}>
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
          </div>
          {candidates.length === 0 && (
            <div className="card" style={{ textAlign: 'center', color: 'var(--text-muted)', fontSize: '0.84rem', padding: 24 }}>
              <CheckCircle2 size={24} color="var(--gold)" style={{ marginBottom: 8 }} />
              <div>Aucun joueur disponible dans ce budget.</div>
            </div>
          )}
        </>
      )}
    </div>
  );
}
