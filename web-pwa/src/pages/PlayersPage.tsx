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
import { ClubJersey } from '../components/ClubJersey';

interface PlayersPageProps {
  clubs: Club[];
  players: Player[];
  team: UserTeam;
  playersById: Map<string, Player>;
  teamIds: Set<string>;
  onReplacePlayer: (playerId: string) => void;
  onInspectPlayer?: (playerId: string) => void;
}

const POSITIONS: Array<Position | 'ALL'> = ['ALL', 'GK', 'DEF', 'MID', 'FWD'];

export function PlayersPage({
  clubs,
  players,
  team,
  playersById,
  teamIds,
  onReplacePlayer,
  onInspectPlayer,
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
      <div className="card card-gold" style={{ display: 'flex', flexDirection: 'column', gap: 12 }}>
        <div style={{ display: 'flex', justifyContent: 'space-between', alignItems: 'center', gap: 10 }}>
          <div style={{ minWidth: 0 }}>
            <h1 className="font-display" style={{ fontSize: '1.75rem', fontWeight: 900, lineHeight: 1 }}>
              MERCATO & JOUEURS <span style={{ color: 'var(--gold)' }}>({filtered.length})</span>
            </h1>
            <div style={{ fontSize: '0.73rem', color: 'var(--text-muted)', marginTop: 3 }}>
              16 clubs officiels • Max {MAX_PLAYERS_PER_CLUB} joueurs/club • Prix officiels fixes
            </div>
          </div>
          <select
            className="input"
            style={{ width: 'auto', minHeight: 40, padding: '6px 10px', fontSize: '0.8rem' }}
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

      {/* High-End Flat 2D Broadcast Player Cards Grid */}
      <div className="grid-cards">
        {filtered.map((p) => {
          const inTeam = teamIds.has(p.id);
          const clubCount = clubCounts.get(normalizeClubKey(p.clubCode))?.count ?? 0;
          const clubFull = !inTeam && clubCount >= MAX_PLAYERS_PER_CLUB;
          const posColor = POSITION_COLORS[p.position];
          return (
            <article
              key={p.id}
              className={`player-card-2d ${inTeam ? 'in-team' : ''}`}
              onClick={() => onInspectPlayer?.(p.id)}
              style={{ borderLeft: `4px solid ${posColor}`, cursor: onInspectPlayer ? 'pointer' : undefined }}
            >
              <div style={{ display: 'flex', alignItems: 'center', gap: 12 }}>
                {/* Club Jersey Showcase Stage with micro Club Crest */}
                <div className="player-card-jersey-stage">
                  <ClubJersey clubCode={p.clubCode} color={p.clubColor} alt={p.club} variant="pitch" />
                  <div
                    style={{
                      position: 'absolute',
                      bottom: -4,
                      right: -4,
                      borderRadius: '50%',
                      border: '1.5px solid #091529',
                      background: '#fff',
                      display: 'flex',
                    }}
                  >
                    <ClubLogo clubCode={p.clubCode} color={p.clubColor} size={20} alt={p.club} />
                  </div>
                </div>

                <div style={{ flex: 1, minWidth: 0 }}>
                  <div style={{ display: 'flex', alignItems: 'center', gap: 6, flexWrap: 'wrap' }}>
                    <span style={{ fontWeight: 800, fontSize: '0.96rem', lineHeight: 1.2 }}>{p.name}</span>
                    {inTeam && (
                      <span
                        style={{
                          fontSize: '0.57rem',
                          fontWeight: 900,
                          padding: '2px 6px',
                          borderRadius: 999,
                          background: 'var(--gold)',
                          color: '#091529',
                          letterSpacing: '0.04em',
                        }}
                      >
                        TITU/BANC
                      </span>
                    )}
                    {clubFull && (
                      <span
                        style={{
                          fontSize: '0.57rem',
                          fontWeight: 800,
                          padding: '2px 6px',
                          borderRadius: 999,
                          background: 'rgba(255,91,98,0.2)',
                          border: '1px solid rgba(255,91,98,0.55)',
                          color: '#FF9AA0',
                        }}
                      >
                        MAX {clubCount}/{MAX_PLAYERS_PER_CLUB}
                      </span>
                    )}
                  </div>

                  <div style={{ fontSize: '0.73rem', color: 'var(--text-muted)', display: 'flex', gap: 6, alignItems: 'center', marginTop: 4 }}>
                    <span
                      style={{
                        color: posColor,
                        fontWeight: 800,
                        fontSize: '0.66rem',
                        padding: '1px 7px',
                        borderRadius: 6,
                        background: `${posColor}22`,
                        border: `1px solid ${posColor}55`,
                      }}
                    >
                      {POSITION_LABELS[p.position]}
                    </span>
                    <span style={{ overflow: 'hidden', textOverflow: 'ellipsis', whiteSpace: 'nowrap' }}>
                      {p.club}
                    </span>
                  </div>
                </div>

                {/* Price Pill */}
                <div style={{ textAlign: 'right', display: 'flex', flexDirection: 'column', alignItems: 'flex-end', gap: 4, flexShrink: 0 }}>
                  <div
                    style={{
                      padding: '4px 9px',
                      borderRadius: 10,
                      background: 'rgba(242,201,76,0.14)',
                      border: '1px solid rgba(242,201,76,0.45)',
                    }}
                  >
                    <span className="font-display" style={{ fontWeight: 900, color: 'var(--gold-soft)', fontSize: '1.16rem', lineHeight: 1 }}>
                      {formatTndShort(p.priceTnd)}
                    </span>
                  </div>
                  <span
                    style={{
                      display: 'inline-flex',
                      alignItems: 'center',
                      gap: 3,
                      fontSize: '0.6rem',
                      fontWeight: 700,
                      color: 'var(--text-subtle)',
                    }}
                  >
                    <Lock size={10} /> Prix fixe
                  </span>
                </div>
              </div>

              {/* Clean 4-column Broadcast Stat Strip */}
              <div className="player-card-stats-bar">
                <div className="player-stat-cell">
                  <div className="player-stat-cell-label">PTS</div>
                  <div className="player-stat-cell-val" style={{ color: 'var(--gold-soft)' }}>{p.fantasyPoints ?? '—'}</div>
                </div>
                <div className="player-stat-cell">
                  <div className="player-stat-cell-label">Buts</div>
                  <div className="player-stat-cell-val">{p.goals ?? '—'}</div>
                </div>
                <div className="player-stat-cell">
                  <div className="player-stat-cell-label">Passes</div>
                  <div className="player-stat-cell-val">{p.assists ?? '—'}</div>
                </div>
                <div className="player-stat-cell">
                  <div className="player-stat-cell-label">CJ</div>
                  <div className="player-stat-cell-val" style={{ color: 'var(--warning)' }}>{p.yellowCards ?? '—'}</div>
                </div>
              </div>

              {inTeam && (
                <button
                  className="btn btn-gold"
                  style={{ minHeight: 38, padding: '6px 12px', fontSize: '0.76rem', width: '100%' }}
                  onClick={(e) => {
                    e.stopPropagation();
                    onReplacePlayer(p.id);
                  }}
                >
                  <ArrowLeftRight size={14} /> Replace Player
                </button>
              )}
            </article>
          );
        })}
      </div>
    </div>
  );
}
