import { useMemo, useState } from 'react';
import { Pencil, Search } from 'lucide-react';
import type { Club, Player, Position } from '../types';
import { formatTndShort, POSITION_COLORS, POSITION_LABELS } from '../utils/format';
import { ClubLogo } from '../components/ClubLogo';

interface PlayersPageProps {
  clubs: Club[];
  players: Player[];
  teamIds: Set<string>;
  onUpdatePrice: (playerId: string, newPriceTnd: number) => void;
}

const POSITIONS: Array<Position | 'ALL'> = ['ALL', 'GK', 'DEF', 'MID', 'FWD'];

export function PlayersPage({ clubs, players, teamIds, onUpdatePrice }: PlayersPageProps) {
  const [query, setQuery] = useState('');
  const [pos, setPos] = useState<Position | 'ALL'>('ALL');
  const [clubCode, setClubCode] = useState<string>('ALL');
  const [sortBy, setSortBy] = useState<'price_desc' | 'price_asc' | 'pts_desc' | 'name'>('price_desc');
  const [editing, setEditing] = useState<Player | null>(null);
  const [draftMillions, setDraftMillions] = useState('');

  const filtered = useMemo(() => {
    const q = query.trim().toLowerCase();
    return players
      .filter((p) => {
        if (pos !== 'ALL' && p.position !== pos) return false;
        if (clubCode !== 'ALL' && p.clubCode !== clubCode) return false;
        if (q && !p.name.toLowerCase().includes(q) && !p.club.toLowerCase().includes(q) && !p.clubCode.toLowerCase().includes(q)) {
          return false;
        }
        return true;
      })
      .sort((a, b) => {
        if (sortBy === 'price_desc') return b.priceTnd - a.priceTnd;
        if (sortBy === 'price_asc') return a.priceTnd - b.priceTnd;
        if (sortBy === 'pts_desc') return (b.fantasyPoints ?? -1) - (a.fantasyPoints ?? -1);
        return a.name.localeCompare(b.name, 'fr');
      });
  }, [players, query, pos, clubCode, sortBy]);

  return (
    <div style={{ display: 'flex', flexDirection: 'column', gap: 12 }}>
      <div className="card" style={{ display: 'flex', flexDirection: 'column', gap: 10 }}>
        <div style={{ display: 'flex', justifyContent: 'space-between', alignItems: 'center' }}>
          <h1 style={{ fontSize: '1.15rem', fontWeight: 900 }}>
            JOUEURS <span style={{ color: 'var(--gold)' }}>({filtered.length})</span>
          </h1>
          <select
            className="input"
            style={{ width: 'auto', minHeight: 36, padding: '4px 10px', fontSize: '0.78rem' }}
            value={sortBy}
            onChange={(e) => setSortBy(e.target.value as typeof sortBy)}
          >
            <option value="price_desc">Prix ↓</option>
            <option value="price_asc">Prix ↑</option>
            <option value="pts_desc">Points ↓</option>
            <option value="name">Nom A–Z</option>
          </select>
        </div>

        <div style={{ position: 'relative' }}>
          <Search
            size={16}
            color="var(--text-muted)"
            style={{ position: 'absolute', left: 12, top: '50%', transform: 'translateY(-50%)' }}
          />
          <input
            className="input"
            style={{ paddingLeft: 36 }}
            placeholder="Rechercher un joueur ou un club…"
            value={query}
            onChange={(e) => setQuery(e.target.value)}
          />
        </div>

        <div className="chip-row">
          {POSITIONS.map((p) => (
            <button
              key={p}
              className={`chip ${pos === p ? 'active' : ''}`}
              onClick={() => setPos(p)}
            >
              {p === 'ALL' ? 'Tous' : POSITION_LABELS[p]}
            </button>
          ))}
        </div>

        <div className="chip-row">
          <button
            className={`chip ${clubCode === 'ALL' ? 'active' : ''}`}
            onClick={() => setClubCode('ALL')}
          >
            16 clubs
          </button>
          {clubs.map((c) => (
            <button
              key={c.code}
              className={`chip ${clubCode === c.code ? 'active' : ''}`}
              onClick={() => setClubCode(c.code)}
            >
              {c.code}
            </button>
          ))}
        </div>
      </div>

      <div style={{ display: 'flex', flexDirection: 'column', gap: 8 }}>
        {filtered.map((p) => {
          const inTeam = teamIds.has(p.id);
          return (
            <div
              key={p.id}
              className="card"
              style={{
                padding: 12,
                display: 'flex',
                alignItems: 'center',
                gap: 12,
                borderColor: inTeam ? 'rgba(229,185,76,0.65)' : undefined,
              }}
            >
              <ClubLogo clubCode={p.clubCode} color={p.clubColor} size={40} alt={p.club} />
              <div style={{ flex: 1, minWidth: 0 }}>
                <div style={{ display: 'flex', alignItems: 'center', gap: 6, flexWrap: 'wrap' }}>
                  <span style={{ fontWeight: 800, fontSize: '0.9rem' }}>{p.name}</span>
                  {inTeam && (
                    <span
                      style={{
                        fontSize: '0.65rem',
                        fontWeight: 800,
                        padding: '1px 6px',
                        borderRadius: 6,
                        background: 'var(--gold)',
                        color: 'var(--navy-deep)',
                      }}
                    >
                      DANS L'ÉQUIPE
                    </span>
                  )}
                </div>
                <div style={{ fontSize: '0.74rem', color: 'var(--text-muted)', display: 'flex', gap: 6, alignItems: 'center', marginTop: 2 }}>
                  <span style={{ color: POSITION_COLORS[p.position], fontWeight: 800 }}>
                    {POSITION_LABELS[p.position]}
                  </span>
                  <span>•</span>
                  <span style={{ overflow: 'hidden', textOverflow: 'ellipsis', whiteSpace: 'nowrap' }}>
                    {p.club}
                  </span>
                </div>
                <div style={{ fontSize: '0.7rem', color: 'var(--text-subtle)', marginTop: 2 }}>
                  Pts : {p.fantasyPoints ?? 'À vérifier'} • B : {p.goals ?? '—'} • P : {p.assists ?? '—'} • CJ : {p.yellowCards ?? '—'}
                </div>
              </div>
              <div style={{ textAlign: 'right', display: 'flex', flexDirection: 'column', alignItems: 'flex-end', gap: 4 }}>
                <span style={{ fontWeight: 900, color: 'var(--gold)', fontSize: '0.88rem' }}>
                  {formatTndShort(p.priceTnd)}
                </span>
                <button
                  className="btn btn-ghost"
                  style={{ minHeight: 30, padding: '4px 8px', fontSize: '0.7rem' }}
                  onClick={() => {
                    setEditing(p);
                    setDraftMillions(String(p.priceTnd / 1_000_000));
                  }}
                >
                  <Pencil size={12} /> Prix
                </button>
              </div>
            </div>
          );
        })}
      </div>

      {editing && (
        <div className="modal-backdrop" onClick={() => setEditing(null)}>
          <div className="modal-sheet" onClick={(e) => e.stopPropagation()}>
            <h3 style={{ fontWeight: 800 }}>Modifier le prix de {editing.name}</h3>
            <p style={{ fontSize: '0.8rem', color: 'var(--text-muted)' }}>
              {POSITION_LABELS[editing.position]} • {editing.club} (en millions TND)
            </p>
            <input
              type="number"
              step="0.5"
              min="1"
              max="20"
              className="input"
              value={draftMillions}
              onChange={(e) => setDraftMillions(e.target.value)}
            />
            <div style={{ display: 'flex', gap: 8 }}>
              <button className="btn btn-ghost" style={{ flex: 1 }} onClick={() => setEditing(null)}>
                Annuler
              </button>
              <button
                className="btn btn-gold"
                style={{ flex: 1 }}
                onClick={() => {
                  const val = parseFloat(draftMillions);
                  if (!Number.isNaN(val) && val >= 1 && val <= 25) {
                    onUpdatePrice(editing.id, Math.round(val * 1_000_000));
                  }
                  setEditing(null);
                }}
              >
                Enregistrer
              </button>
            </div>
          </div>
        </div>
      )}
    </div>
  );
}
