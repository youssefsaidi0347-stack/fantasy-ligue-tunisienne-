import { useMemo, useState } from 'react';
import { AlertTriangle, ArrowLeftRight, CheckCircle2, Lock, Search, UserCheck, Users } from 'lucide-react';
import type { Club, Coach, Player, UserTeam } from '../types';
import {
  formatTndShort,
  getSquadClubCounts,
  MAX_CLUB_ERROR_MESSAGE,
  MAX_PLAYERS_PER_CLUB,
  normalizeClubKey,
  POSITION_COLORS,
  POSITION_LABELS,
  TOTAL_BUDGET_TND,
  wouldExceedClubLimit,
} from '../utils/format';
import { getOfficialPlayerPrice } from '../data/officialPrices';
import { ClubLogo } from '../components/ClubLogo';
import { CoachCard } from '../components/CoachCard';
import { getClubLockInfo, type ClubMatchLockInfo } from '../utils/clubMatchLocks';

interface TransfersPageProps {
  team: UserTeam;
  clubs: Club[];
  players: Player[];
  coaches?: Coach[];
  initialMode?: 'players' | 'coaches';
  clubLocks: Record<string, ClubMatchLockInfo>;
  remainingBudget: number;
  selectedOutId: string | null;
  onSelectOutId: (playerId: string | null) => void;
  onExecuteTransfer: (outId: string, inId: string) => boolean;
  onSelectCoach?: (coachId: string | null) => boolean;
}

export function TransfersPage({
  team,
  clubs,
  players,
  coaches = [],
  initialMode = 'players',
  clubLocks,
  remainingBudget,
  selectedOutId,
  onSelectOutId,
  onExecuteTransfer,
  onSelectCoach,
}: TransfersPageProps) {
  const [marketMode, setMarketMode] = useState<'players' | 'coaches'>(initialMode);
  const [search, setSearch] = useState('');
  const [clubFilter, setClubFilter] = useState<string>('ALL');
  const [affordableOnly, setAffordableOnly] = useState(false);
  const [ruleError, setRuleError] = useState<string | null>(null);
  const selectedCoach = useMemo(
    () => (team.coachId ? coaches.find((c) => c.id === team.coachId) ?? null : null),
    [coaches, team.coachId]
  );

  const playersById = useMemo(() => new Map(players.map((p) => [p.id, p])), [players]);
  const squadIds = useMemo(() => new Set(team.members.map((m) => m.playerId)), [team.members]);
  const squadPlayers = useMemo(
    () =>
      team.members
        .map((m) => playersById.get(m.playerId))
        .filter((p): p is Player => Boolean(p)),
    [team.members, playersById]
  );

  const clubCounts = useMemo(
    () => getSquadClubCounts(team.members, playersById),
    [team.members, playersById]
  );
  const overLimitClubs = useMemo(
    () => Array.from(clubCounts.values()).filter((c) => c.count > MAX_PLAYERS_PER_CLUB),
    [clubCounts]
  );

  const usedPct = Math.min(100, Math.max(0, ((TOTAL_BUDGET_TND - remainingBudget) / TOTAL_BUDGET_TND) * 100));
  const selectedOut = selectedOutId ? playersById.get(selectedOutId) || null : null;
  const selectedOutPrice = selectedOut ? getOfficialPlayerPrice(selectedOut.id, selectedOut.priceTnd) : 0;
  const maxAllowedPrice = selectedOut ? remainingBudget + selectedOutPrice : remainingBudget;

  const candidates = useMemo(() => {
    if (!selectedOut) return [];
    const q = search.trim().toLowerCase();
    return players
      .filter((p) => {
        if (p.position !== selectedOut.position) return false;
        if (squadIds.has(p.id)) return false;
        if (clubFilter !== 'ALL' && p.clubCode !== clubFilter) return false;
        const price = getOfficialPlayerPrice(p.id, p.priceTnd);
        if (affordableOnly && price > maxAllowedPrice) return false;
        if (
          q &&
          !p.name.toLowerCase().includes(q) &&
          !p.clubCode.toLowerCase().includes(q) &&
          !p.club.toLowerCase().includes(q)
        ) {
          return false;
        }
        return true;
      })
      .sort((a, b) => getOfficialPlayerPrice(b.id, b.priceTnd) - getOfficialPlayerPrice(a.id, a.priceTnd));
  }, [players, selectedOut, squadIds, clubFilter, affordableOnly, maxAllowedPrice, search]);

  return (
    <div style={{ display: 'flex', flexDirection: 'column', gap: 14 }}>
      <div className="card card-gold" style={{ display: 'flex', flexDirection: 'column', gap: 11 }}>
        <div style={{ display: 'flex', justifyContent: 'space-between', alignItems: 'center', gap: 10 }}>
          <div>
            <h1 className="font-display" style={{ fontSize: '1.72rem', fontWeight: 900, lineHeight: 1 }}>
              MARCHÉ DES <span style={{ color: 'var(--gold)' }}>TRANSFERTS</span>
            </h1>
            <div style={{ fontSize: '0.74rem', color: 'var(--text-muted)', marginTop: 3 }}>
              Transferts gratuits : <strong style={{ color: '#fff' }}>{team.freeTransfersRemaining}</strong> • Max <strong style={{ color: 'var(--gold)' }}>{MAX_PLAYERS_PER_CLUB} joueurs/club</strong>
            </div>
          </div>
          <div className="stat-tile" style={{ padding: '7px 12px', textAlign: 'right' }}>
            <div style={{ fontSize: '0.62rem', color: 'var(--text-subtle)', textTransform: 'uppercase', fontWeight: 700 }}>Banque</div>
            <div className="font-display" style={{ fontWeight: 900, color: 'var(--success)', fontSize: '1.28rem', lineHeight: 1.1 }}>
              {formatTndShort(remainingBudget)}
            </div>
          </div>
        </div>
        <div className="budget-track">
          <div className="budget-fill" style={{ width: `${usedPct}%` }} />
        </div>
        <div style={{ display: 'flex', justifyContent: 'space-between', fontSize: '0.68rem', color: 'var(--text-subtle)' }}>
          <span>Utilisé : <strong style={{ color: 'var(--text-muted)' }}>{formatTndShort(TOTAL_BUDGET_TND - remainingBudget)}</strong></span>
          <span>Budget max : <strong style={{ color: 'var(--gold-soft)' }}>{formatTndShort(TOTAL_BUDGET_TND)}</strong></span>
        </div>

        {/* Squad club quota pills with visual dots */}
        <div style={{ display: 'flex', flexWrap: 'wrap', gap: 6, marginTop: 2 }}>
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
            fontSize: '0.82rem',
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

      {ruleError && (
        <div
          className="card"
          role="alert"
          style={{
            borderColor: '#EF5A5A',
            background: 'rgba(239,90,90,0.18)',
            display: 'flex',
            alignItems: 'center',
            justifyContent: 'space-between',
            gap: 10,
            padding: '10px 14px',
            fontSize: '0.84rem',
            fontWeight: 800,
            color: '#FFE0E0',
          }}
        >
          <div style={{ display: 'flex', alignItems: 'center', gap: 8 }}>
            <AlertTriangle size={18} color="#EF5A5A" />
            <span>{ruleError}</span>
          </div>
          <button
            className="btn btn-ghost"
            style={{ minHeight: 30, padding: '4px 9px', fontSize: '0.7rem' }}
            onClick={() => setRuleError(null)}
          >
            OK
          </button>
        </div>
      )}

      {coaches.length > 0 && (
        <div style={{ display: 'flex', gap: 8 }}>
          <button
            className={marketMode === 'players' ? 'btn btn-gold' : 'btn btn-ghost'}
            style={{ flex: 1, minHeight: 42, fontSize: '0.8rem' }}
            onClick={() => {
              setMarketMode('players');
              setRuleError(null);
            }}
          >
            <Users size={15} /> Joueurs (15)
          </button>
          <button
            className={marketMode === 'coaches' ? 'btn btn-gold' : 'btn btn-ghost'}
            style={{ flex: 1, minHeight: 42, fontSize: '0.8rem' }}
            onClick={() => {
              setMarketMode('coaches');
              setRuleError(null);
            }}
          >
            <UserCheck size={15} /> Entraîneurs ({coaches.length})
          </button>
        </div>
      )}

      {marketMode === 'coaches' ? (
        <div style={{ display: 'flex', flexDirection: 'column', gap: 10 }}>
          <div className="card-elevated" style={{ fontSize: '0.75rem', color: 'var(--text-muted)', lineHeight: 1.4 }}>
            <strong style={{ color: 'var(--gold-soft)' }}>Règles Entraîneur Fantasy :</strong>{' '}
            l’entraîneur est <strong>totalement exclu</strong> de la limite des 3 joueurs par club. Son prix de jeu (modifiable par l’administrateur) est déduit du budget total de 100 M TND.
            {selectedCoach && (
              <div style={{ marginTop: 6, color: 'var(--success)', fontWeight: 700 }}>
                Actuel : {selectedCoach.name} ({selectedCoach.clubCode}) — {formatTndShort(selectedCoach.priceTnd)}
              </div>
            )}
          </div>

          <div className="grid-cards">
            {coaches.map((coach) => {
              const isSelected = team.coachId === coach.id;
              const refund = selectedCoach?.priceTnd ?? 0;
              const projectedRemaining = remainingBudget + refund - coach.priceTnd;
              const inLock = getClubLockInfo(clubLocks, coach.clubCode);
              const outLock = selectedCoach ? getClubLockInfo(clubLocks, selectedCoach.clubCode) : undefined;
              let blockedReason: string | null = null;
              if (!isSelected) {
                if (outLock?.isLocked) {
                  blockedReason = `Entraîneur actuel verrouillé (${selectedCoach?.clubCode}).`;
                } else if (inLock?.isLocked) {
                  blockedReason = `Club verrouillé (${coach.clubCode}).`;
                } else if (projectedRemaining < 0) {
                  blockedReason = `Budget insuffisant (manque ${formatTndShort(-projectedRemaining)}).`;
                }
              }
              return (
                <CoachCard
                  key={coach.id}
                  coach={coach}
                  selected={isSelected}
                  blockedReason={blockedReason}
                  actionLabel={isSelected ? 'Retirer l’entraîneur' : 'Choisir cet entraîneur'}
                  onAction={() => {
                    if (!onSelectCoach) return;
                    if (isSelected) {
                      const ok = onSelectCoach(null);
                      if (ok) setRuleError(null);
                      return;
                    }
                    if (blockedReason) {
                      setRuleError(blockedReason);
                      return;
                    }
                    const ok = onSelectCoach(coach.id);
                    if (ok) setRuleError(null);
                  }}
                />
              );
            })}
          </div>
        </div>
      ) : !selectedOut ? (
        <>
          <div className="font-display" style={{ fontSize: '0.96rem', fontWeight: 800, color: 'var(--gold)', letterSpacing: '0.03em' }}>
            1. CHOISISSEZ LE JOUEUR À REMPLACER
          </div>
          <div className="grid-cards">
            {squadPlayers.map((p) => {
              const clubCount = clubCounts.get(normalizeClubKey(p.clubCode))?.count ?? 0;
              const isOver = clubCount > MAX_PLAYERS_PER_CLUB;
              const lockInfo = getClubLockInfo(clubLocks, p.clubCode);
              const isLocked = Boolean(lockInfo?.isLocked);
              return (
                <button
                  key={p.id}
                  className="card card-interactive"
                  onClick={() => {
                    if (isLocked) {
                      setRuleError(
                        lockInfo?.reasonFr || `${p.clubCode} est verrouillé (6h avant le match).`
                      );
                      return;
                    }
                    onSelectOutId(p.id);
                    setClubFilter('ALL');
                    setSearch('');
                    setRuleError(null);
                  }}
                  style={{
                    display: 'flex',
                    alignItems: 'center',
                    gap: 11,
                    padding: '12px 12px 12px 14px',
                    borderLeft: `4px solid ${isLocked || isOver ? '#EF5A5A' : POSITION_COLORS[p.position]}`,
                    opacity: isLocked ? 0.72 : 1,
                  }}
                >
                  <ClubLogo clubCode={p.clubCode} color={p.clubColor} size={40} alt={p.club} />
                  <div style={{ flex: 1, minWidth: 0 }}>
                    <div style={{ fontWeight: 800, fontSize: '0.9rem' }}>
                      {isLocked && '🔒 '}
                      {p.name}
                    </div>
                    <div style={{ fontSize: '0.72rem', color: isLocked ? '#FF9A9A' : 'var(--text-muted)' }}>
                      {isLocked
                        ? `Verrouillé${lockInfo?.lockTimeLabel ? ` (${lockInfo.lockTimeLabel})` : ''}`
                        : `${POSITION_LABELS[p.position]} • ${p.club} (${clubCount}/${MAX_PLAYERS_PER_CLUB})`}
                    </div>
                  </div>
                  <div style={{ textAlign: 'right' }}>
                    <span className="font-display" style={{ fontWeight: 900, color: isLocked ? 'var(--text-muted)' : 'var(--gold)', fontSize: '1.1rem', display: 'block', lineHeight: 1.05 }}>
                      {formatTndShort(getOfficialPlayerPrice(p.id, p.priceTnd))}
                    </span>
                    <span style={{ fontSize: '0.62rem', color: isLocked ? '#FF9A9A' : 'var(--text-subtle)', fontWeight: 700 }}>
                      {isLocked ? 'Verrouillé' : 'Replace Player'}
                    </span>
                  </div>
                </button>
              );
            })}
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
                REPLACE PLAYER • {POSITION_LABELS[selectedOut.position].toUpperCase()} ONLY
              </div>
              <div style={{ fontWeight: 900, fontSize: '1rem' }}>
                {selectedOut.name} ({selectedOut.clubCode}) • {formatTndShort(selectedOutPrice)}
              </div>
              <div style={{ fontSize: '0.74rem', color: 'var(--text-muted)' }}>
                Budget max recrue : <strong style={{ color: 'var(--success)' }}>{formatTndShort(maxAllowedPrice)}</strong> • Prix officiels fixes
              </div>
            </div>
            <button
              className="btn btn-ghost"
              onClick={() => {
                onSelectOutId(null);
                setClubFilter('ALL');
                setSearch('');
                setRuleError(null);
              }}
            >
              Changer
            </button>
          </div>

          <div style={{ display: 'flex', flexDirection: 'column', gap: 8 }}>
            <div style={{ position: 'relative' }}>
              <Search
                size={17}
                color="var(--gold)"
                style={{ position: 'absolute', left: 13, top: '50%', transform: 'translateY(-50%)' }}
              />
              <input
                className="input"
                style={{ paddingLeft: 39 }}
                placeholder={`Rechercher un ${POSITION_LABELS[selectedOut.position].toLowerCase()} disponible…`}
                value={search}
                onChange={(e) => setSearch(e.target.value)}
              />
            </div>

            <div className="chip-row">
              <button
                className={`chip ${affordableOnly ? 'active' : ''}`}
                onClick={() => setAffordableOnly((prev) => !prev)}
              >
                Dans mon budget ({formatTndShort(maxAllowedPrice)})
              </button>
              <button
                className={`chip ${clubFilter === 'ALL' ? 'active' : ''}`}
                onClick={() => setClubFilter('ALL')}
              >
                Tous les clubs ({clubs.length})
              </button>
              {clubs.map((c) => {
                const count = clubCounts.get(normalizeClubKey(c.code))?.count ?? 0;
                return (
                  <button
                    key={c.code}
                    className={`chip ${clubFilter === c.code ? 'active' : ''}`}
                    onClick={() => setClubFilter(c.code)}
                  >
                    {c.code}{count > 0 ? ` (${count}/${MAX_PLAYERS_PER_CLUB})` : ''}
                  </button>
                );
              })}
            </div>
          </div>

          <div className="grid-cards">
            {candidates.slice(0, 80).map((p) => {
              const price = getOfficialPlayerPrice(p.id, p.priceTnd);
              const priceDelta = price - selectedOutPrice;
              const projectedRemaining = remainingBudget - priceDelta;
              const blockedByBudget = projectedRemaining < 0;
              const blockedByClub = wouldExceedClubLimit(team.members, playersById, p, selectedOut.id);
              const outLock = getClubLockInfo(clubLocks, selectedOut.clubCode);
              const inLock = getClubLockInfo(clubLocks, p.clubCode);
              const blockedByMatchLock = Boolean(outLock?.isLocked || inLock?.isLocked);
              const blocked = blockedByMatchLock || blockedByClub || blockedByBudget;
              const existingCount = clubCounts.get(normalizeClubKey(p.clubCode))?.count ?? 0;
              return (
                <div
                  key={p.id}
                  className="card"
                  style={{
                    display: 'flex',
                    alignItems: 'center',
                    gap: 10,
                    padding: 12,
                    borderLeft: `4px solid ${blocked ? '#EF5A5A' : POSITION_COLORS[p.position]}`,
                    opacity: blocked ? 0.8 : 1,
                  }}
                >
                  <ClubLogo clubCode={p.clubCode} color={p.clubColor} size={38} alt={p.club} />
                  <div style={{ flex: 1, minWidth: 0 }}>
                    <div style={{ display: 'flex', alignItems: 'center', gap: 6, flexWrap: 'wrap' }}>
                      <span style={{ fontWeight: 800, fontSize: '0.88rem' }}>{p.name}</span>
                      {blockedByMatchLock && (
                        <span
                          style={{
                            fontSize: '0.58rem',
                            fontWeight: 900,
                            padding: '1px 6px',
                            borderRadius: 999,
                            background: 'rgba(239,90,90,0.22)',
                            border: '1px solid rgba(239,90,90,0.6)',
                            color: '#FF9A9A',
                          }}
                        >
                          LOCK
                        </span>
                      )}
                      {!blockedByMatchLock && blockedByClub && (
                        <span
                          style={{
                            fontSize: '0.58rem',
                            fontWeight: 900,
                            padding: '1px 6px',
                            borderRadius: 999,
                            background: 'rgba(239,90,90,0.22)',
                            border: '1px solid rgba(239,90,90,0.6)',
                            color: '#FF9A9A',
                          }}
                        >
                          {existingCount}/{MAX_PLAYERS_PER_CLUB} MAX
                        </span>
                      )}
                      {!blockedByMatchLock && !blockedByClub && blockedByBudget && (
                        <span
                          style={{
                            fontSize: '0.58rem',
                            fontWeight: 900,
                            padding: '1px 6px',
                            borderRadius: 999,
                            background: 'rgba(239,90,90,0.22)',
                            border: '1px solid rgba(239,90,90,0.6)',
                            color: '#FF9A9A',
                          }}
                        >
                          BUDGET
                        </span>
                      )}
                    </div>
                    <div style={{ fontSize: '0.72rem', color: blocked ? '#FF9A9A' : 'var(--text-muted)' }}>
                      {outLock?.isLocked
                        ? `${selectedOut.clubCode} verrouillé (${outLock.lockTimeLabel || '6h'})`
                        : inLock?.isLocked
                          ? `${p.clubCode} verrouillé (${inLock.lockTimeLabel || '6h'})`
                          : blockedByClub
                            ? MAX_CLUB_ERROR_MESSAGE
                            : blockedByBudget
                              ? `Budget insuffisant (manque ${formatTndShort(-projectedRemaining)})`
                              : `${p.club} (${existingCount}/${MAX_PLAYERS_PER_CLUB}) • Reste : ${formatTndShort(projectedRemaining)}`}
                    </div>
                  </div>
                  <div style={{ textAlign: 'right' }}>
                    <span className="font-display" style={{ fontWeight: 900, color: 'var(--gold)', fontSize: '1.05rem', display: 'block', lineHeight: 1.05 }}>
                      {formatTndShort(price)}
                    </span>
                    <span style={{ fontSize: '0.62rem', fontWeight: 700, color: blockedByBudget ? '#FF9A9A' : priceDelta <= 0 ? 'var(--success)' : 'var(--gold-soft)' }}>
                      {priceDelta > 0 ? `+${formatTndShort(priceDelta)}` : priceDelta < 0 ? `-${formatTndShort(-priceDelta)}` : 'Même prix'}
                    </span>
                  </div>
                  <button
                    className={blocked ? 'btn btn-ghost' : 'btn btn-gold'}
                    disabled={blockedByBudget && !blockedByClub && !blockedByMatchLock}
                    style={{
                      minHeight: 38,
                      padding: '6px 10px',
                      fontSize: '0.76rem',
                      borderColor: blocked ? 'rgba(239,90,90,0.6)' : undefined,
                      color: blocked ? '#FF9A9A' : undefined,
                    }}
                    onClick={() => {
                      if (blockedByMatchLock) {
                        const msg =
                          outLock?.reasonFr ||
                          inLock?.reasonFr ||
                          'Ce club est verrouillé (6h avant le match).';
                        setRuleError(msg);
                        onExecuteTransfer(selectedOut.id, p.id);
                        return;
                      }
                      if (blockedByClub) {
                        setRuleError(MAX_CLUB_ERROR_MESSAGE);
                        onExecuteTransfer(selectedOut.id, p.id);
                        return;
                      }
                      if (blockedByBudget) {
                        setRuleError('Budget insuffisant : le budget total ne peut pas être dépassé.');
                        return;
                      }
                      const ok = onExecuteTransfer(selectedOut.id, p.id);
                      if (ok) {
                        onSelectOutId(null);
                        setClubFilter('ALL');
                        setSearch('');
                        setRuleError(null);
                      }
                    }}
                  >
                    {blocked ? <Lock size={14} /> : <ArrowLeftRight size={14} />}
                    {blockedByMatchLock
                      ? ' Match'
                      : blockedByClub
                        ? ' Max 3'
                        : blockedByBudget
                          ? ' Budget'
                          : ' Choisir'}
                  </button>
                </div>
              );
            })}
          </div>
          {candidates.length === 0 && (
            <div className="card" style={{ textAlign: 'center', color: 'var(--text-muted)', fontSize: '0.84rem', padding: 24 }}>
              <CheckCircle2 size={24} color="var(--gold)" style={{ marginBottom: 8 }} />
              <div>Aucun joueur disponible pour ce filtre.</div>
            </div>
          )}
        </>
      )}
    </div>
  );
}
