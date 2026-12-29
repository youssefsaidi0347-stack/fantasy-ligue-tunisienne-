import { useMemo, useState } from 'react';
import { ArrowLeftRight, Lock, Search } from 'lucide-react';
import type { Club, Player, Position, UserTeam } from '../types';
import {
  formatTndShort,
  getSquadClubCounts,
  MAX_PLAYERS_PER_CLUB,
  normalizeClubKey,
  POSITION_COLORS,
  POSITION_LABELS,
} from '../utils/format';
import { ClubLogo } from '../components/ClubLogo';

interface PlayersPageProps {
  clubs: Club[];
  players: Player[];
  team: UserTeam;
  playersById: Map<string, Player>;
  teamIds: Set<string>;
  onReplacePlayer: (playerId: string) => void;
}

const POSITIONS: Array<Position | 'ALL'> = ['ALL', 'GK', 'DEF', 'MID', 'FWD'];

export function PlayersPage({
  clubs,
  players,
  team,
  playersById,
  teamIds,
  onReplacePlayer,
}: PlayersPageProps) {
  const [query, setQuery] = useState('');
  const [pos, setPos] = useState<Position | 'ALL'>('ALL');
  const [clubCode, setClubCode] = useState<string>('ALL');
  const [sortBy, setSortBy] = useState<'price_desc' | 'price_asc' | 'pts_desc' | 'name'>('price_desc');

  const clubCounts = useMemo(
    () => getSquadClubCounts(team.members, playersById),
    [team.members, playersById]
  );

  const filtered = useMemo(() => {
    const q = query.trim().toLowerCase();
    return players
      .filter((p) => {
        if (pos !== 'ALL' && p.position !== pos) return false;
        if (clubCode !== 'ALL' && p.clubCode !== clubCode) return false;
        if (
          q &&
          !p.name.toLowerCase().includes(q) &&
          !p.club.toLowerCase().includes(q) &&
          !p.clubCode.toLowerCase().includes(q)
        ) {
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
    <div style={{ display: 'flex', flexDirection: 'column', gap: 14 }}>
      <div className="card" style={{ display: 'flex', flexDirection: 'column', gap: 11 }}>
        <div style={{ display: 'flex', justifyContent: 'space-between', alignItems: 'center', gap: 10 }}>
          <div>
            <h1 className="font-display" style={{ fontSize: '1.6rem', fontWeight: 900, lineHeight: 1 }}>
              MERCATO & JOUEURS <span style={{ color: 'var(--gold)' }}>({filtered.length})</span>
            </h1>
            <div style={{ fontSize: '0.73rem', color: 'var(--text-muted)', marginTop: 2 }}>
              16 clubs officiels • Max {MAX_PLAYERS_PER_CLUB} joueurs/club • Prix officiels fixes
            </div>
          </div>
          <select
            className="input"
            style={{ width: 'auto', minHeight: 38, padding: '6px 10px', fontSize: '0.8rem' }}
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
            size={17}
            color="var(--gold)"
            style={{ position: 'absolute', left: 13, top: '50%', transform: 'translateY(-50%)' }}
          />
          <input
            className="input"
            style={{ paddingLeft: 39 }}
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
              {p === 'ALL' ? 'Tous les postes' : POSITION_LABELS[p]}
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
          {clubs.map((c) => {
            const count = clubCounts.get(normalizeClubKey(c.code))?.count ?? 0;
            return (
              <button
                key={c.code}
                className={`chip ${clubCode === c.code ? 'active' : ''}`}
                onClick={() => setClubCode(c.code)}
              >
                {c.code}{count > 0 ? ` (${count}/${MAX_PLAYERS_PER_CLUB})` : ''}
              </button>
            );
          })}
        </div>
      </div>

      {/* Trading-Card Responsive Grid */}
      <div className="grid-cards">
        {filtered.map((p) => {
          const inTeam = teamIds.has(p.id);
          const clubCount = clubCounts.get(normalizeClubKey(p.clubCode))?.count ?? 0;
          const clubFull = !inTeam && clubCount >= MAX_PLAYERS_PER_CLUB;
          const posColor = POSITION_COLORS[p.position];
          return (
            <div
              key={p.id}
              className="card"
              style={{
                padding: '12px 12px 12px 14px',
                display: 'flex',
                alignItems: 'center',
                gap: 12,
                borderLeft: `4px solid ${posColor}`,
                borderColor: inTeam ? 'rgba(240,194,75,0.68)' : undefined,
                boxShadow: inTeam
                  ? 'inset 0 1px 0 rgba(255,255,255,0.1), 0 0 18px rgba(240,194,75,0.16)'
                  : undefined,
              }}
            >
              <ClubLogo clubCode={p.clubCode} color={p.clubColor} size={44} alt={p.club} />
              <div style={{ flex: 1, minWidth: 0 }}>
                <div style={{ display: 'flex', alignItems: 'center', gap: 6, flexWrap: 'wrap' }}>
                  <span style={{ fontWeight: 800, fontSize: '0.92rem' }}>{p.name}</span>
                  {inTeam && (
                    <span
                      style={{
                        fontSize: '0.6rem',
                        fontWeight: 900,
                        padding: '2px 6px',
                        borderRadius: 999,
                        background: 'var(--gold)',
                        color: '#0b162a',
                      }}
                    >
                      TITU/BANC
                    </span>
                  )}
                  {clubFull && (
                    <span
                      style={{
                        fontSize: '0.58rem',
                        fontWeight: 800,
                        padding: '2px 6px',
                        borderRadius: 999,
                        background: 'rgba(239,90,90,0.2)',
                        border: '1px solid rgba(239,90,90,0.55)',
                        color: '#FF9A9A',
                      }}
                    >
                      MAX {clubCount}/{MAX_PLAYERS_PER_CLUB}
                    </span>
                  )}
                </div>
                <div style={{ fontSize: '0.73rem', color: 'var(--text-muted)', display: 'flex', gap: 6, alignItems: 'center', marginTop: 2 }}>
                  <span
                    style={{
                      color: posColor,
                      fontWeight: 800,
                      fontSize: '0.68rem',
                      padding: '1px 6px',
                      borderRadius: 5,
                      background: `${posColor}1F`,
                    }}
                  >
                    {POSITION_LABELS[p.position]}
                  </span>
                  <span style={{ overflow: 'hidden', textOverflow: 'ellipsis', whiteSpace: 'nowrap' }}>
                    {p.club}
                  </span>
                </div>
                <div style={{ display: 'flex', gap: 8, marginTop: 5, fontSize: '0.68rem', color: 'var(--text-subtle)', fontWeight: 600 }}>
                  <span>Pts <strong style={{ color: '#fff' }}>{p.fantasyPoints ?? '—'}</strong></span>
                  <span>B <strong style={{ color: '#fff' }}>{p.goals ?? '—'}</strong></span>
                  <span>P <strong style={{ color: '#fff' }}>{p.assists ?? '—'}</strong></span>
                  <span>CJ <strong style={{ color: 'var(--warning)' }}>{p.yellowCards ?? '—'}</strong></span>
                </div>
              </div>
              <div style={{ textAlign: 'right', display: 'flex', flexDirection: 'column', alignItems: 'flex-end', gap: 5 }}>
                <span className="font-display" style={{ fontWeight: 900, color: 'var(--gold)', fontSize: '1.15rem', lineHeight: 1 }}>
                  {formatTndShort(p.priceTnd)}
                </span>
                <span
                  style={{
                    display: 'inline-flex',
                    alignItems: 'center',
                    gap: 4,
                    fontSize: '0.62rem',
                    fontWeight: 700,
                    color: 'var(--text-subtle)',
                  }}
                >
                  <Lock size={11} /> Prix fixe
                </span>
                {inTeam && (
                  <button
                    className="btn btn-gold"
                    style={{ minHeight: 32, padding: '4px 9px', fontSize: '0.68rem', marginTop: 2 }}
                    onClick={() => onReplacePlayer(p.id)}
                  >
                    <ArrowLeftRight size={12} /> Replace Player
                  </button>
                )}
              </div>
            </div>
          );
        })}
      </div>
    </div>
  );
}
