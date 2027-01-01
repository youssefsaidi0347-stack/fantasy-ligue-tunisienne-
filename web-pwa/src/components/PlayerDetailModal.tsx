import { useMemo } from 'react';
import { ArrowLeftRight, BarChart3, Lock, X } from 'lucide-react';
import type { Player, PlayerMatchweekHistoryEntry } from '../types';
import { formatTndShort, POSITION_COLORS, POSITION_LABELS } from '../utils/format';
import { ClubJersey } from './ClubJersey';
import { ClubLogo } from './ClubLogo';

interface PlayerDetailModalProps {
  player: Player;
  isInSquad: boolean;
  isCaptain?: boolean;
  historyEntries: PlayerMatchweekHistoryEntry[];
  playedMatchweeks: number[];
  onReplacePlayer?: () => void;
  onClose: () => void;
}

export function PlayerDetailModal({
  player,
  isInSquad,
  isCaptain = false,
  historyEntries,
  playedMatchweeks,
  onReplacePlayer,
  onClose,
}: PlayerDetailModalProps) {
  const posColor = POSITION_COLORS[player.position];

  const rows = useMemo(() => {
    const byMw = new Map<number, PlayerMatchweekHistoryEntry>();
    for (const entry of historyEntries) {
      byMw.set(entry.matchweek, entry);
    }
    const allMws = Array.from(new Set([...playedMatchweeks, ...Array.from(byMw.keys())])).sort((a, b) => a - b);
    const mwList = allMws.length > 0 ? allMws : [1, 2, 3, 4, 5, 6, 7, 8, 9, 10, 11, 12];
    return mwList.map((mw) => {
      const found = byMw.get(mw);
      if (found && found.status === 'VERIFIED' && found.points !== null) {
        return { matchweek: mw, status: 'VERIFIED' as const, points: found.points, entry: found };
      }
      return { matchweek: mw, status: 'UNAVAILABLE' as const, points: null, entry: null };
    });
  }, [historyEntries, playedMatchweeks]);

  const verifiedRows = useMemo(() => rows.filter((r) => r.status === 'VERIFIED' && r.points !== null), [rows]);
  const seasonTotal =
    verifiedRows.length > 0
      ? verifiedRows.reduce((sum, r) => sum + (r.points ?? 0), 0)
      : player.fantasyPoints;

  // Build 2D SVG chart path strictly for verified matchweeks (zero invented points)
  const chartData = useMemo(() => {
    if (verifiedRows.length === 0) return null;
    const width = 320;
    const height = 112;
    const padX = 24;
    const padY = 18;
    const pts = verifiedRows.map((r) => r.points as number);
    const minVal = Math.min(0, ...pts);
    const maxVal = Math.max(6, ...pts);
    const range = Math.max(1, maxVal - minVal);
    const coords = verifiedRows.map((r, idx) => {
      const x =
        verifiedRows.length === 1
          ? width / 2
          : padX + (idx / (verifiedRows.length - 1)) * (width - padX * 2);
      const y = height - padY - (((r.points as number) - minVal) / range) * (height - padY * 2);
      return { x, y, mw: r.matchweek, pts: r.points as number };
    });
    const linePath = coords
      .map((c, idx) => `${idx === 0 ? 'M' : 'L'} ${c.x.toFixed(1)} ${c.y.toFixed(1)}`)
      .join(' ');
    const areaPath =
      coords.length > 1
        ? `${linePath} L ${coords[coords.length - 1].x.toFixed(1)} ${(height - padY).toFixed(1)} L ${coords[0].x.toFixed(1)} ${(height - padY).toFixed(1)} Z`
        : '';
    return { width, height, padY, coords, linePath, areaPath, minVal, maxVal };
  }, [verifiedRows]);

  return (
    <div className="modal-backdrop" onClick={onClose}>
      <div
        className="modal-sheet"
        onClick={(e) => e.stopPropagation()}
        style={{ maxHeight: '88vh', overflowY: 'auto' }}
      >
        {/* Header */}
        <div style={{ display: 'flex', alignItems: 'center', gap: 12 }}>
          <div style={{ position: 'relative', flexShrink: 0 }}>
            <div className="player-card-jersey-stage" style={{ width: 54, height: 64 }}>
              <ClubJersey clubCode={player.clubCode} color={player.clubColor} alt={player.club} variant="pitch" />
            </div>
            <div
              style={{
                position: 'absolute',
                bottom: -3,
                right: -3,
                borderRadius: '50%',
                border: '1.5px solid #091529',
                background: '#fff',
                display: 'flex',
              }}
            >
              <ClubLogo clubCode={player.clubCode} color={player.clubColor} size={20} alt={player.club} />
            </div>
          </div>

          <div style={{ flex: 1, minWidth: 0 }}>
            <div style={{ fontWeight: 900, fontSize: '1.15rem', lineHeight: 1.15 }}>
              {player.name}
            </div>
            <div style={{ display: 'flex', alignItems: 'center', gap: 6, marginTop: 4, flexWrap: 'wrap' }}>
              <span
                style={{
                  color: posColor,
                  fontWeight: 800,
                  fontSize: '0.68rem',
                  padding: '2px 7px',
                  borderRadius: 6,
                  background: `${posColor}22`,
                  border: `1px solid ${posColor}55`,
                }}
              >
                {POSITION_LABELS[player.position]}
              </span>
              <span style={{ fontSize: '0.78rem', color: 'var(--text-muted)' }}>{player.club}</span>
            </div>
          </div>

          <button className="icon-btn" onClick={onClose} aria-label="Fermer">
            <X size={20} />
          </button>
        </div>

        {/* Summary KPIs */}
        <div style={{ display: 'grid', gridTemplateColumns: 'repeat(3, 1fr)', gap: 8 }}>
          <div className="stat-tile" style={{ textAlign: 'center', padding: '9px 6px' }}>
            <div style={{ fontSize: '0.6rem', color: 'var(--text-subtle)', textTransform: 'uppercase', fontWeight: 700 }}>Prix fixe</div>
            <div className="font-display" style={{ fontWeight: 900, color: 'var(--success)', fontSize: '1.08rem', marginTop: 2 }}>
              {formatTndShort(player.priceTnd)}
            </div>
          </div>
          <div className="stat-tile" style={{ textAlign: 'center', padding: '9px 6px' }}>
            <div style={{ fontSize: '0.6rem', color: 'var(--text-subtle)', textTransform: 'uppercase', fontWeight: 700 }}>
              {isCaptain ? 'Total (×2)' : 'Total saison'}
            </div>
            <div className="font-display" style={{ fontWeight: 900, color: 'var(--gold)', fontSize: '1.08rem', marginTop: 2 }}>
              {seasonTotal !== null ? `${isCaptain ? seasonTotal * 2 : seasonTotal} pts` : 'Indisp.'}
            </div>
          </div>
          <div className="stat-tile" style={{ textAlign: 'center', padding: '9px 6px' }}>
            <div style={{ fontSize: '0.6rem', color: 'var(--text-subtle)', textTransform: 'uppercase', fontWeight: 700 }}>Barème</div>
            <div style={{ fontSize: '0.68rem', fontWeight: 800, color: 'var(--text-muted)', marginTop: 4 }}>
              +5 V · -2 J · -4 R
            </div>
          </div>
        </div>

        {/* 5-stat strip */}
        <div
          className="player-card-stats-bar"
          style={{ gridTemplateColumns: 'repeat(5, 1fr)' }}
        >
          <div className="player-stat-cell">
            <div className="player-stat-cell-label">Buts</div>
            <div className="player-stat-cell-val">{player.goals ?? '—'}</div>
          </div>
          <div className="player-stat-cell">
            <div className="player-stat-cell-label">Passes</div>
            <div className="player-stat-cell-val">{player.assists ?? '—'}</div>
          </div>
          <div className="player-stat-cell">
            <div className="player-stat-cell-label">CS</div>
            <div className="player-stat-cell-val">{player.cleanSheets ?? '—'}</div>
          </div>
          <div className="player-stat-cell">
            <div className="player-stat-cell-label">Jaunes</div>
            <div className="player-stat-cell-val" style={{ color: 'var(--warning)' }}>{player.yellowCards ?? '—'}</div>
          </div>
          <div className="player-stat-cell">
            <div className="player-stat-cell-label">Rouges</div>
            <div className="player-stat-cell-val" style={{ color: '#FF8A92' }}>{player.redCards ?? '—'}</div>
          </div>
        </div>

        {/* HISTORIQUE DES POINTS */}
        <section className="card-elevated" style={{ display: 'flex', flexDirection: 'column', gap: 10 }}>
          <div style={{ display: 'flex', justifyContent: 'space-between', alignItems: 'center', gap: 8 }}>
            <div style={{ display: 'flex', alignItems: 'center', gap: 7 }}>
              <BarChart3 size={17} color="var(--gold)" />
              <h3 className="font-display" style={{ fontSize: '1.05rem', fontWeight: 900, letterSpacing: '0.03em' }}>
                HISTORIQUE DES POINTS
              </h3>
            </div>
            <span style={{ fontSize: '0.7rem', color: 'var(--text-muted)', fontWeight: 700 }}>
              {verifiedRows.length} journée(s) vérifiée(s)
            </span>
          </div>

          {/* 2D SVG Evolution Chart */}
          {chartData ? (
            <div
              style={{
                borderRadius: 12,
                background: 'rgba(5,12,25,0.75)',
                border: '1px solid rgba(132,168,219,0.2)',
                padding: '8px 6px 4px',
              }}
            >
              <svg
                viewBox={`0 0 ${chartData.width} ${chartData.height}`}
                style={{ width: '100%', height: 112, display: 'block' }}
                role="img"
                aria-label="Courbe 2D d'évolution des points par journée"
              >
                <line x1="20" y1={chartData.height - chartData.padY} x2={chartData.width - 20} y2={chartData.height - chartData.padY} stroke="rgba(132,168,219,0.25)" strokeWidth="1" />
                {chartData.areaPath && (
                  <path d={chartData.areaPath} fill="rgba(242,201,76,0.16)" />
                )}
                {chartData.coords.length > 1 && (
                  <path d={chartData.linePath} fill="none" stroke="#F2C94C" strokeWidth="2.4" strokeLinecap="round" strokeLinejoin="round" />
                )}
                {chartData.coords.map((c) => (
                  <g key={c.mw}>
                    <circle cx={c.x} cy={c.y} r="4.2" fill="#F2C94C" stroke="#091529" strokeWidth="1.5" />
                    <text x={c.x} y={c.y - 8} fill="#F8E29D" fontSize="9" fontWeight="700" textAnchor="middle">
                      {c.pts}
                    </text>
                    <text x={c.x} y={chartData.height - 4} fill="#9DB0C8" fontSize="8.5" textAnchor="middle">
                      J{c.mw}
                    </text>
                  </g>
                ))}
              </svg>
            </div>
          ) : (
            <div
              style={{
                borderRadius: 12,
                background: 'rgba(5,12,25,0.68)',
                border: '1px dashed rgba(242,201,76,0.35)',
                padding: '14px 12px',
                textAlign: 'center',
                fontSize: '0.78rem',
                color: 'var(--text-muted)',
              }}
            >
              <strong style={{ color: 'var(--gold-soft)' }}>Données indisponibles</strong>
              <div style={{ marginTop: 3, fontSize: '0.72rem' }}>
                Aucun détail par journée vérifié n’est encore enregistré (zéro point estimé).
              </div>
            </div>
          )}

          {/* Matchweek Table */}
          <div
            style={{
              maxHeight: 200,
              overflowY: 'auto',
              borderRadius: 10,
              border: '1px solid rgba(132,168,219,0.2)',
            }}
          >
            <table style={{ width: '100%', borderCollapse: 'collapse', fontSize: '0.78rem' }}>
              <thead>
                <tr style={{ background: 'rgba(18,58,115,0.45)', color: 'var(--gold-soft)' }}>
                  <th style={{ textAlign: 'left', padding: '7px 10px', fontWeight: 800 }}>Journée</th>
                  <th style={{ textAlign: 'right', padding: '7px 10px', fontWeight: 800 }}>Points</th>
                </tr>
              </thead>
              <tbody>
                {rows.map((r) => (
                  <tr
                    key={r.matchweek}
                    style={{ borderTop: '1px solid rgba(132,168,219,0.14)' }}
                  >
                    <td style={{ padding: '6px 10px', fontWeight: 700 }}>
                      Journée {r.matchweek}
                    </td>
                    <td
                      style={{
                        padding: '6px 10px',
                        textAlign: 'right',
                        fontWeight: r.status === 'VERIFIED' ? 900 : 500,
                        color: r.status === 'VERIFIED' ? 'var(--gold)' : 'var(--text-subtle)',
                      }}
                    >
                      {r.status === 'VERIFIED' && r.points !== null
                        ? `${r.points > 0 ? '+' : ''}${r.points} pts`
                        : 'Données indisponibles'}
                    </td>
                  </tr>
                ))}
              </tbody>
            </table>
          </div>
        </section>

        <div style={{ display: 'flex', alignItems: 'center', gap: 6, fontSize: '0.7rem', color: 'var(--text-subtle)' }}>
          <Lock size={12} color="var(--gold)" /> Prix officiel fixe (administrateur uniquement)
        </div>

        {isInSquad && onReplacePlayer && (
          <button
            className="btn btn-gold"
            style={{ width: '100%', minHeight: 44 }}
            onClick={() => {
              onClose();
              onReplacePlayer();
            }}
          >
            <ArrowLeftRight size={16} /> Replace Player
          </button>
        )}
      </div>
    </div>
  );
}
