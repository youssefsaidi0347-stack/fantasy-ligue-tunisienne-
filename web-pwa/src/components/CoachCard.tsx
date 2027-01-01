import { AlertTriangle, CheckCircle2, Shield, UserCheck } from 'lucide-react';
import type { Coach } from '../types';
import { formatTndShort } from '../utils/format';
import { ClubLogo } from './ClubLogo';

interface CoachCardProps {
  coach: Coach;
  selected?: boolean;
  blockedReason?: string | null;
  actionLabel?: string;
  onAction?: () => void;
  compact?: boolean;
}

export function CoachCard({
  coach,
  selected = false,
  blockedReason = null,
  actionLabel,
  onAction,
  compact = false,
}: CoachCardProps) {
  const isWarning = coach.status === 'DEPARTURE_UNCONFIRMED';

  return (
    <article
      className={selected ? 'card card-gold' : 'card-elevated'}
      style={{
        display: 'flex',
        flexDirection: 'column',
        gap: compact ? 8 : 10,
        padding: compact ? '11px 12px' : '13px 14px',
        borderLeft: `4px solid ${selected ? 'var(--gold)' : isWarning ? 'var(--warning)' : coach.clubColor}`,
        background: selected
          ? 'linear-gradient(125deg, rgba(242,201,76,0.14), rgba(14,28,52,0.96))'
          : 'rgba(11,23,44,0.92)',
      }}
    >
      <div style={{ display: 'flex', alignItems: 'center', gap: 11 }}>
        <div
          style={{
            position: 'relative',
            flexShrink: 0,
            padding: 3,
            borderRadius: 12,
            background: 'rgba(255,255,255,0.06)',
            border: `1px solid ${selected ? 'rgba(242,201,76,0.65)' : 'rgba(132,168,219,0.28)'}`,
          }}
        >
          <ClubLogo clubCode={coach.clubCode} color={coach.clubColor} size={compact ? 38 : 44} alt={coach.clubName} />
          <span
            style={{
              position: 'absolute',
              bottom: -5,
              right: -5,
              fontSize: '0.52rem',
              fontWeight: 900,
              padding: '2px 5px',
              borderRadius: 999,
              background: selected ? 'var(--gold)' : 'var(--royal)',
              color: selected ? '#091529' : '#fff',
              border: '1px solid #091529',
              letterSpacing: '0.04em',
            }}
          >
            COACH
          </span>
        </div>

        <div style={{ flex: 1, minWidth: 0 }}>
          <div style={{ display: 'flex', alignItems: 'center', gap: 6, flexWrap: 'wrap' }}>
            <span style={{ fontWeight: 900, fontSize: compact ? '0.92rem' : '0.98rem', lineHeight: 1.15 }}>
              {coach.name}
            </span>
            {selected && (
              <span
                style={{
                  display: 'inline-flex',
                  alignItems: 'center',
                  gap: 3,
                  fontSize: '0.56rem',
                  fontWeight: 900,
                  padding: '2px 6px',
                  borderRadius: 999,
                  background: 'var(--gold)',
                  color: '#091529',
                }}
              >
                <CheckCircle2 size={10} /> ACTIF
              </span>
            )}
          </div>
          <div
            style={{
              fontSize: '0.73rem',
              color: 'var(--text-muted)',
              marginTop: 3,
              overflow: 'hidden',
              textOverflow: 'ellipsis',
              whiteSpace: 'nowrap',
            }}
          >
            {coach.clubName} ({coach.clubCode})
          </div>
          <div style={{ display: 'flex', gap: 5, flexWrap: 'wrap', marginTop: 4 }}>
            <span
              style={{
                display: 'inline-flex',
                alignItems: 'center',
                gap: 3,
                fontSize: '0.58rem',
                fontWeight: 800,
                padding: '1px 6px',
                borderRadius: 999,
                background: 'rgba(45,212,127,0.12)',
                border: '1px solid rgba(45,212,127,0.42)',
                color: 'var(--success)',
              }}
            >
              <Shield size={9} /> Hors quota 3/club
            </span>
            {isWarning && (
              <span
                style={{
                  display: 'inline-flex',
                  alignItems: 'center',
                  gap: 3,
                  fontSize: '0.58rem',
                  fontWeight: 800,
                  padding: '1px 6px',
                  borderRadius: 999,
                  background: 'rgba(245,179,66,0.16)',
                  border: '1px solid rgba(245,179,66,0.55)',
                  color: 'var(--warning)',
                }}
              >
                <AlertTriangle size={9} /> Départ non confirmé
              </span>
            )}
          </div>
        </div>

        <div style={{ textAlign: 'right', flexShrink: 0 }}>
          <div
            style={{
              padding: '4px 9px',
              borderRadius: 10,
              background: 'rgba(242,201,76,0.14)',
              border: '1px solid rgba(242,201,76,0.45)',
            }}
          >
            <span className="font-display" style={{ fontWeight: 900, color: 'var(--gold-soft)', fontSize: compact ? '1.05rem' : '1.15rem', lineHeight: 1 }}>
              {formatTndShort(coach.priceTnd)}
            </span>
          </div>
          <div style={{ fontSize: '0.56rem', color: 'var(--text-subtle)', marginTop: 3 }}>
            Prix de jeu
          </div>
        </div>
      </div>

      {/* Stats strip */}
      <div className="player-card-stats-bar">
        <div className="player-stat-cell">
          <div className="player-stat-cell-label">V / N / D</div>
          <div className="player-stat-cell-val" style={{ fontSize: '0.78rem' }}>
            {coach.wins}/{coach.draws}/{coach.losses}
          </div>
        </div>
        <div className="player-stat-cell">
          <div className="player-stat-cell-label">% Vict.</div>
          <div className="player-stat-cell-val" style={{ color: 'var(--success)' }}>
            {coach.winRate}%
          </div>
        </div>
        <div className="player-stat-cell">
          <div className="player-stat-cell-label">Pts L1</div>
          <div className="player-stat-cell-val" style={{ color: 'var(--gold-soft)' }}>
            {coach.leaguePoints}
          </div>
        </div>
        <div className="player-stat-cell">
          <div className="player-stat-cell-label">J. jouées</div>
          <div className="player-stat-cell-val">{coach.played}</div>
        </div>
      </div>

      {isWarning && (
        <div style={{ fontSize: '0.68rem', color: 'var(--warning)', lineHeight: 1.3 }}>
          {coach.statusNote}
        </div>
      )}

      {blockedReason && !selected && (
        <div style={{ fontSize: '0.69rem', color: '#FF9AA0', fontWeight: 700 }}>
          {blockedReason}
        </div>
      )}

      {onAction && actionLabel && (
        <button
          className={selected ? 'btn btn-ghost' : blockedReason ? 'btn btn-ghost' : 'btn btn-gold'}
          disabled={Boolean(blockedReason) && !selected}
          onClick={onAction}
          style={{
            minHeight: 40,
            width: '100%',
            fontSize: '0.78rem',
            borderColor: blockedReason && !selected ? 'rgba(239,90,90,0.5)' : undefined,
            color: blockedReason && !selected ? '#FF9AA0' : undefined,
          }}
        >
          <UserCheck size={15} /> {actionLabel}
        </button>
      )}
    </article>
  );
}
