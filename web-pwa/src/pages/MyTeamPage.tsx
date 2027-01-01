import { useMemo, useState } from 'react';
import { AlertTriangle, ArrowLeftRight, BarChart3, Crown, Lock, RotateCcw, Star, UserCheck } from 'lucide-react';
import type { Coach, Formation, Player, UserTeam } from '../types';
import {
  formatTndShort,
  getSquadClubCounts,
  MAX_CLUB_ERROR_MESSAGE,
  MAX_PLAYERS_PER_CLUB,
  POSITION_COLORS,
} from '../utils/format';
import {
  buildPitchRows,
  FORMATIONS,
  matchesFormation,
  normalizeFormation,
  reconcileFormationLineup,
} from '../utils/formations';
import {
  getClubLockInfo,
  isClubLocked,
  type ClubMatchLockInfo,
} from '../utils/clubMatchLocks';
import { ClubJersey } from '../components/ClubJersey';
import { CoachCard } from '../components/CoachCard';

interface MyTeamPageProps {
  team: UserTeam;
  playersById: Map<string, Player>;
  clubLocks: Record<string, ClubMatchLockInfo>;
  remainingBudget: number;
  userTotalPoints: number;
  selectedCoach?: Coach | null;
  onChangeFormation: (f: Formation) => void;
  onSetCaptain: (playerId: string) => void;
  onSetViceCaptain: (playerId: string) => void;
  onSwapPlayers: (idA: string, idB: string) => void;
  onRenameTeam: (name: string) => void;
  onResetTeam: () => void;
  onOpenTransfers: () => void;
  onOpenCoachPicker?: () => void;
  onReplacePlayer: (playerId: string) => void;
  onInspectPlayer?: (playerId: string) => void;
}


export function MyTeamPage({
  team,
  playersById,
  clubLocks,
  remainingBudget,
  userTotalPoints,
  selectedCoach = null,
  onChangeFormation,
  onSetCaptain,
  onSetViceCaptain,
  onSwapPlayers,
  onRenameTeam,
  onResetTeam,
  onOpenTransfers,
  onOpenCoachPicker,
  onReplacePlayer,
  onInspectPlayer,
}: MyTeamPageProps) {
  const [selectedId, setSelectedId] = useState<string | null>(null);
  const [editingName, setEditingName] = useState(false);
  const [draftName, setDraftName] = useState(team.teamName);

  const activeFormation = normalizeFormation(team.formation);
  const displayTeam = useMemo(() => {
    if (
      team.members.length >= 11 &&
      !matchesFormation(activeFormation, team.members, playersById)
    ) {
      return reconcileFormationLineup(activeFormation, { ...team, formation: activeFormation }, playersById);
    }
    return { ...team, formation: activeFormation };
  }, [team, activeFormation, playersById]);

  const startersWithOrder = displayTeam.members
    .filter((m) => m.isStarter)
    .map((m) => {
      const player = playersById.get(m.playerId);
      return player ? { player, slotOrder: m.slotOrder } : null;
    })
    .filter((x): x is { player: Player; slotOrder: number } => Boolean(x));

  const bench = displayTeam.members
    .filter((m) => !m.isStarter)
    .sort((a, b) => a.slotOrder - b.slotOrder)
    .map((m) => playersById.get(m.playerId))
    .filter((p): p is Player => Boolean(p));

  const clubCounts = useMemo(
    () => getSquadClubCounts(displayTeam.members, playersById),
    [displayTeam.members, playersById]
  );
  const overLimitClubs = useMemo(
    () => Array.from(clubCounts.values()).filter((c) => c.count > MAX_PLAYERS_PER_CLUB),
    [clubCounts]
  );

  const rows = useMemo(
    () => buildPitchRows(displayTeam.formation, startersWithOrder),
    [displayTeam.formation, startersWithOrder]
  );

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
  const selectedLockInfo = selectedPlayer ? getClubLockInfo(clubLocks, selectedPlayer.clubCode) : undefined;
  const selectedIsLocked = Boolean(selectedLockInfo?.isLocked);
  const selectedIsStarter = selectedId
    ? displayTeam.members.some((m) => m.playerId === selectedId && m.isStarter)
    : false;
  const starterCount = startersWithOrder.length;

  const lockedClubsInSquad = useMemo(() => {
    const seen = new Map<string, ClubMatchLockInfo>();
    for (const m of displayTeam.members) {
      const p = playersById.get(m.playerId);
      if (!p) continue;
      const info = getClubLockInfo(clubLocks, p.clubCode);
      if (info?.isLocked && !seen.has(info.normalizedClubCode)) {
        seen.set(info.normalizedClubCode, info);
      }
    }
    return Array.from(seen.values()).sort((a, b) => a.clubCode.localeCompare(b.clubCode));
  }, [displayTeam.members, playersById, clubLocks]);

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
              className={`chip ${displayTeam.formation === f ? 'active' : ''}`}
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
                  className="quota-pill"
                  style={{
                    border: `1px solid ${over ? 'rgba(255,91,98,0.75)' : full ? 'rgba(242,201,76,0.65)' : 'rgba(132,168,219,0.24)'}`,
                    background: over ? 'rgba(255,91,98,0.16)' : full ? 'rgba(242,201,76,0.14)' : 'rgba(6,14,28,0.58)',
                    color: over ? '#FF9AA0' : full ? 'var(--gold-soft)' : 'var(--text-muted)',
                  }}
                >
                  <span>{entry.code}</span>
                  <span className="quota-dots" aria-hidden="true">
                    {[0, 1, 2].map((idx) => (
                      <span key={idx} className={`quota-dot ${idx < entry.count ? 'filled' : ''}`} />
                    ))}
                  </span>
                  <span>{entry.count}/{MAX_PLAYERS_PER_CLUB}</span>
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

      {lockedClubsInSquad.length > 0 && (
        <div
          className="card"
          role="status"
          data-testid="locked-clubs-banner"
          style={{
            borderColor: 'rgba(239,90,90,0.6)',
            background: 'rgba(239,90,90,0.14)',
            display: 'flex',
            alignItems: 'center',
            gap: 9,
            padding: '9px 13px',
            fontSize: '0.78rem',
            fontWeight: 700,
            color: '#FFE3E3',
          }}
        >
          <Lock size={15} color="#EF5A5A" />
          <span>
            Verrouillés :{' '}
            {lockedClubsInSquad
              .map((c) => (c.lockTimeLabel ? `${c.clubCode} (${c.lockTimeLabel})` : c.clubCode))
              .join(' • ')}{' '}
            — Les autres clubs restent modifiables.
          </span>
        </div>
      )}

      {/* Selected Player Action Bar */}
      {selectedPlayer && (
        <div
          className="card"
          style={{
            borderColor: selectedIsLocked ? '#EF5A5A' : 'var(--gold)',
            background: selectedIsLocked
              ? 'linear-gradient(95deg, rgba(239,90,90,0.2), rgba(20,38,68,0.95))'
              : 'linear-gradient(95deg, rgba(242,201,76,0.2), rgba(14,28,52,0.96))',
            display: 'flex',
            alignItems: 'center',
            justifyContent: 'space-between',
            gap: 10,
            flexWrap: 'wrap',
          }}
        >
          <div style={{ fontSize: '0.84rem' }}>
            <strong style={{ color: selectedIsLocked ? '#FF9A9A' : 'var(--gold-soft)' }}>
              {selectedIsLocked && '🔒 '}
              {selectedPlayer.name}
            </strong>{' '}
            ({selectedPlayer.clubCode})
            <div style={{ color: selectedIsLocked ? '#FFD2D2' : 'var(--text-muted)', fontSize: '0.73rem' }}>
              {selectedIsLocked
                ? selectedLockInfo?.reasonFr || `${selectedPlayer.clubCode} verrouillé (6h avant le match).`
                : 'Touchez un autre joueur de même poste pour échanger.'}
            </div>
          </div>
          <div style={{ display: 'flex', gap: 6, flexWrap: 'wrap' }}>
            <button
              className="btn btn-gold"
              disabled={selectedIsLocked}
              style={{
                minHeight: 38,
                padding: '6px 12px',
                fontSize: '0.78rem',
                opacity: selectedIsLocked ? 0.5 : 1,
              }}
              onClick={() => {
                onReplacePlayer(selectedPlayer.id);
                setSelectedId(null);
              }}
            >
              {selectedIsLocked ? <Lock size={14} /> : <ArrowLeftRight size={14} />}{' '}
              {selectedIsLocked ? 'Verrouillé' : 'Replace Player'}
            </button>
            {selectedIsStarter && selectedPlayer.id !== team.captainPlayerId && (
              <button
                className="btn btn-ghost"
                disabled={selectedIsLocked}
                style={{
                  minHeight: 38,
                  padding: '6px 12px',
                  fontSize: '0.78rem',
                  borderColor: 'rgba(242,201,76,0.55)',
                  color: 'var(--gold-soft)',
                  opacity: selectedIsLocked ? 0.5 : 1,
                }}
                onClick={() => {
                  onSetCaptain(selectedPlayer.id);
                  setSelectedId(null);
                }}
              >
                {selectedIsLocked ? <Lock size={14} /> : <Crown size={14} />} Capitaine (×2)
              </button>
            )}
            {selectedIsStarter &&
              selectedPlayer.id !== team.captainPlayerId &&
              selectedPlayer.id !== team.viceCaptainPlayerId && (
                <button
                  className="btn btn-ghost"
                  disabled={selectedIsLocked}
                  style={{
                    minHeight: 38,
                    padding: '6px 12px',
                    fontSize: '0.78rem',
                    borderColor: 'rgba(227,236,247,0.4)',
                    color: '#E3ECF7',
                    opacity: selectedIsLocked ? 0.5 : 1,
                  }}
                  onClick={() => {
                    onSetViceCaptain(selectedPlayer.id);
                    setSelectedId(null);
                  }}
                >
                  {selectedIsLocked ? <Lock size={14} /> : <Star size={14} />} Vice-cap. (V)
                </button>
              )}
            {onInspectPlayer && (
              <button
                className="btn btn-ghost"
                style={{ minHeight: 38, padding: '6px 12px', fontSize: '0.78rem', borderColor: 'rgba(242,201,76,0.4)', color: 'var(--gold-soft)' }}
                onClick={() => {
                  onInspectPlayer(selectedPlayer.id);
                  setSelectedId(null);
                }}
              >
                <BarChart3 size={14} /> Historique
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

      {/* Flat 2D Broadcast Football Pitch (Zero 3D Perspective) */}
      <div className="pitch-frame">
        <div className={`pitch ${displayTeam.formation === '4-2-3-1' ? 'pitch-5rows' : ''}`}>
          <span className="pitch-formation-pill">{displayTeam.formation}</span>
          <svg className="pitch-svg-lines" viewBox="0 0 400 560" preserveAspectRatio="none" aria-hidden="true">
            {/* Outer touchline */}
            <rect x="12" y="12" width="376" height="536" rx="4" fill="none" stroke="#FFFFFF" strokeWidth="2.4" />
            {/* Corner arcs */}
            <path d="M 12 28 A 16 16 0 0 0 28 12" fill="none" stroke="#FFFFFF" strokeWidth="1.8" />
            <path d="M 372 12 A 16 16 0 0 0 388 28" fill="none" stroke="#FFFFFF" strokeWidth="1.8" />
            <path d="M 12 532 A 16 16 0 0 1 28 548" fill="none" stroke="#FFFFFF" strokeWidth="1.8" />
            <path d="M 372 548 A 16 16 0 0 1 388 532" fill="none" stroke="#FFFFFF" strokeWidth="1.8" />
            {/* Halfway line & center circle */}
            <line x1="12" y1="280" x2="388" y2="280" stroke="#FFFFFF" strokeWidth="2" />
            <circle cx="200" cy="280" r="52" fill="none" stroke="#FFFFFF" strokeWidth="2" />
            <circle cx="200" cy="280" r="4.5" fill="#FFFFFF" />
            {/* Top penalty box, 6-yard box, spot & D-arc */}
            <rect x="88" y="12" width="224" height="84" fill="none" stroke="#FFFFFF" strokeWidth="2" />
            <rect x="144" y="12" width="112" height="30" fill="none" stroke="#FFFFFF" strokeWidth="2" />
            <circle cx="200" cy="68" r="3" fill="#FFFFFF" />
            <path d="M 156 96 A 48 48 0 0 0 244 96" fill="none" stroke="#FFFFFF" strokeWidth="2" />
            {/* Bottom penalty box, 6-yard box, spot & D-arc */}
            <rect x="88" y="464" width="224" height="84" fill="none" stroke="#FFFFFF" strokeWidth="2" />
            <rect x="144" y="518" width="112" height="30" fill="none" stroke="#FFFFFF" strokeWidth="2" />
            <circle cx="200" cy="492" r="3" fill="#FFFFFF" />
            <path d="M 156 464 A 48 48 0 0 1 244 464" fill="none" stroke="#FFFFFF" strokeWidth="2" />
          </svg>

          {rows.map((row) => {
            const denseRow = row.list.length >= 5;
            return (
            <div className={`pitch-row ${denseRow ? 'pitch-row-dense' : ''}`} key={row.label} data-row={row.label}>
              {row.list.map((p) => {
                const isCap = p.id === displayTeam.captainPlayerId;
                const isVice = p.id === displayTeam.viceCaptainPlayerId;
                const isLocked = isClubLocked(clubLocks, p.clubCode);
                return (
                  <button
                    key={p.id}
                    className={`player-node ${denseRow ? 'player-node-dense' : ''} ${selectedId === p.id ? 'selected' : ''}`}
                    onClick={() => handleTapPlayer(p)}
                  >
                    <div className="player-jersey-anchor">
                      <ClubJersey
                        clubCode={p.clubCode}
                        color={p.clubColor}
                        alt={p.club}
                        variant={denseRow ? 'pitch-dense' : 'pitch'}
                      />
                      {isLocked && (
                        <span
                          title={`${p.clubCode} verrouillé`}
                          aria-label={`${p.clubCode} verrouillé`}
                          style={{
                            position: 'absolute',
                            top: 1,
                            left: 1,
                            width: 18,
                            height: 18,
                            borderRadius: '50%',
                            background: '#D93E3E',
                            border: '1.5px solid #0B192E',
                            display: 'inline-flex',
                            alignItems: 'center',
                            justifyContent: 'center',
                            color: '#fff',
                            zIndex: 3,
                          }}
                        >
                          <Lock size={10} />
                        </span>
                      )}
                      {(isCap || isVice) && (
                        <span
                          className="badge-cap"
                          style={isVice && !isCap ? { background: 'linear-gradient(135deg,#f3f7fc,#9db0c8)' } : undefined}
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
                    <span
                      className="node-meta"
                      style={isCap ? undefined : { background: 'rgba(255, 255, 255, 0.96)' }}
                    >
                      {displayTeam.formation === '4-2-3-1' && (row.label === 'MO' || row.label === 'MD')
                        ? row.label
                        : p.position}
                    </span>
                  </button>
                );
              })}
            </div>
            );
          })}
        </div>
      </div>

      {/* Elevated Bench Dugout Tray */}
      <div className="bench-tray">
        <div style={{ display: 'flex', justifyContent: 'space-between', alignItems: 'center', marginBottom: 11 }}>
          <span className="section-eyebrow" style={{ fontSize: '0.88rem' }}>
            Banc des remplaçants ({bench.length})
          </span>
          <span style={{ fontSize: '0.72rem', color: 'var(--text-muted)', fontWeight: 600 }}>
            {starterCount} titulaires • {displayTeam.formation}
          </span>
        </div>
        <div className="bench-grid" data-testid="bench-grid">
          {bench.map((p) => {
            const isLocked = isClubLocked(clubLocks, p.clubCode);
            return (
            <button
              key={p.id}
              onClick={() => handleTapPlayer(p)}
              className="card-elevated bench-player-card"
              style={{
                display: 'flex',
                flexDirection: 'column',
                alignItems: 'center',
                gap: 0,
                padding: '10px 4px 8px',
                cursor: 'pointer',
                borderColor: selectedId === p.id ? 'var(--gold)' : isLocked ? 'rgba(239,90,90,0.65)' : undefined,
                borderTop: `2px solid ${isLocked ? '#EF5A5A' : POSITION_COLORS[p.position]}`,
              }}
            >
              <div style={{ position: 'relative', display: 'inline-flex' }}>
                <ClubJersey
                  clubCode={p.clubCode}
                  color={p.clubColor}
                  alt={p.club}
                  variant="bench"
                />
                {isLocked && (
                  <span
                    title={`${p.clubCode} verrouillé`}
                    aria-label={`${p.clubCode} verrouillé`}
                    style={{
                      position: 'absolute',
                      top: 0,
                      left: -2,
                      width: 17,
                      height: 17,
                      borderRadius: '50%',
                      background: '#D93E3E',
                      border: '1.5px solid #0B192E',
                      display: 'inline-flex',
                      alignItems: 'center',
                      justifyContent: 'center',
                      color: '#fff',
                      zIndex: 3,
                    }}
                  >
                    <Lock size={9} />
                  </span>
                )}
              </div>
              <span
                style={{
                  marginTop: 5,
                  fontSize: '0.72rem',
                  fontWeight: 800,
                  textAlign: 'center',
                  lineHeight: 1.15,
                  width: '100%',
                  overflow: 'hidden',
                  textOverflow: 'ellipsis',
                  whiteSpace: 'nowrap',
                  color: isLocked ? 'var(--text-muted)' : undefined,
                }}
              >
                {p.shortName}
              </span>
              <span
                style={{
                  marginTop: 3,
                  fontSize: '0.62rem',
                  color: POSITION_COLORS[p.position],
                  fontWeight: 800,
                  textAlign: 'center',
                  letterSpacing: '0.03em',
                }}
              >
                {p.position}
              </span>
            </button>
            );
          })}
        </div>
      </div>

      {/* Coach Fantasy Slot (outside 3 players/club quota) */}
      <div className="bench-tray">
        <div style={{ display: 'flex', justifyContent: 'space-between', alignItems: 'center', marginBottom: 10 }}>
          <span className="section-eyebrow" style={{ fontSize: '0.88rem' }}>
            Entraîneur Fantasy
          </span>
          <span style={{ fontSize: '0.68rem', color: 'var(--success)', fontWeight: 700 }}>
            Hors quota 3 joueurs/club
          </span>
        </div>
        {selectedCoach ? (
          <CoachCard
            coach={selectedCoach}
            selected={true}
            compact={true}
            actionLabel="Changer d’entraîneur"
            onAction={onOpenCoachPicker || onOpenTransfers}
          />
        ) : (
          <div
            className="card-elevated"
            style={{
              display: 'flex',
              alignItems: 'center',
              justifyContent: 'space-between',
              gap: 12,
              padding: '12px 14px',
              borderStyle: 'dashed',
              borderColor: 'rgba(242,201,76,0.45)',
            }}
          >
            <div>
              <div style={{ fontWeight: 800, fontSize: '0.9rem' }}>Aucun entraîneur sélectionné</div>
              <div style={{ fontSize: '0.73rem', color: 'var(--text-muted)', marginTop: 2 }}>
                Budget restant : <strong style={{ color: 'var(--success)' }}>{formatTndShort(remainingBudget)}</strong> • Hors quota club
              </div>
            </div>
            <button
              className="btn btn-gold"
              style={{ minHeight: 40, padding: '6px 12px', fontSize: '0.76rem', flexShrink: 0 }}
              onClick={onOpenCoachPicker || onOpenTransfers}
            >
              <UserCheck size={15} /> Choisir
            </button>
          </div>
        )}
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
