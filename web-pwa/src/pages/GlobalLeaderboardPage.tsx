import { useEffect, useMemo, useState } from 'react';
import type { User } from 'firebase/auth';
import type { DocumentData, QueryDocumentSnapshot } from 'firebase/firestore';
import { RefreshCw, ShieldCheck, Trophy, Verified, X } from 'lucide-react';
import {
  MAX_MATCHWEEK,
  MAX_POINTS,
  MIN_MATCHWEEK,
  PAGE_SIZE,
  TOP_LIMIT,
  ensureLeaderboardEntry,
  fetchMyRanking,
  fetchNextLeaderboardPage,
  rankLeaderboardEntries,
  resolveGoogleDisplayName,
  sanitizeHttpsPhotoUrl,
  setOfficialPointsAsAdmin,
  subscribeMatchweekValidated,
  subscribeTopLeaderboard,
  syncPublicProfile,
  type GlobalLeaderboardEntry,
  type MyRankingResult,
  type RankedLeaderboardEntry,
} from '../services/leaderboardService';
import { isAdminEmail } from '../services/versionManager';

interface GlobalLeaderboardPageProps {
  authUser: User;
  onToast: (msg: string) => void;
}

const MATCHWEEKS = Array.from(
  { length: MAX_MATCHWEEK - MIN_MATCHWEEK + 1 },
  (_, idx) => MIN_MATCHWEEK + idx
);

function getInitials(name: string): string {
  return (
    name
      .trim()
      .split(/\s+/)
      .filter(Boolean)
      .slice(0, 2)
      .map((part) => part[0]?.toUpperCase() ?? '')
      .join('') || 'E'
  );
}

function Avatar({
  name,
  photoUrl,
  ringColor,
  size = 38,
}: {
  name: string;
  photoUrl: string | null;
  ringColor: string;
  size?: number;
}) {
  const [imgFailed, setImgFailed] = useState(false);
  const validPhoto = photoUrl && !imgFailed ? photoUrl : null;

  return (
    <div
      style={{
        width: size,
        height: size,
        borderRadius: '50%',
        padding: 2,
        background: ringColor,
        flexShrink: 0,
        display: 'flex',
        alignItems: 'center',
        justifyContent: 'center',
      }}
    >
      {validPhoto ? (
        <img
          src={validPhoto}
          alt={`Avatar de ${name}`}
          onError={() => setImgFailed(true)}
          style={{
            width: '100%',
            height: '100%',
            borderRadius: '50%',
            objectFit: 'cover',
            display: 'block',
          }}
        />
      ) : (
        <div
          style={{
            width: '100%',
            height: '100%',
            borderRadius: '50%',
            background: '#202029',
            color: '#f0c24b',
            fontWeight: 900,
            fontSize: Math.max(11, Math.round(size * 0.34)),
            display: 'flex',
            alignItems: 'center',
            justifyContent: 'center',
          }}
        >
          {getInitials(name)}
        </div>
      )}
    </div>
  );
}

export function GlobalLeaderboardPage({ authUser, onToast }: GlobalLeaderboardPageProps) {
  const isAdmin = isAdminEmail(authUser.email);

  const [selectedMw, setSelectedMw] = useState<number>(1);
  const [loadedLimit, setLoadedLimit] = useState<number>(PAGE_SIZE);
  const [entries, setEntries] = useState<GlobalLeaderboardEntry[]>([]);
  const [lastDoc, setLastDoc] = useState<QueryDocumentSnapshot<DocumentData> | null>(null);
  const [hasMore, setHasMore] = useState<boolean>(false);
  const [loading, setLoading] = useState<boolean>(true);
  const [loadingMore, setLoadingMore] = useState<boolean>(false);
  const [errorMsg, setErrorMsg] = useState<string | null>(null);
  const [isValidated, setIsValidated] = useState<boolean>(false);
  const [myRanking, setMyRanking] = useState<MyRankingResult>({
    entry: null,
    rank: null,
    isOutsideTop500: false,
  });
  const [refreshNonce, setRefreshNonce] = useState<number>(0);

  // Admin modal state
  const [showAdminModal, setShowAdminModal] = useState<boolean>(false);
  const [adminUid, setAdminUid] = useState<string>(authUser.uid);
  const [adminName, setAdminName] = useState<string>(resolveGoogleDisplayName(authUser.displayName));
  const [adminPoints, setAdminPoints] = useState<string>('');
  const [adminValidateMw, setAdminValidateMw] = useState<boolean>(true);
  const [adminSaving, setAdminSaving] = useState<boolean>(false);
  const [adminError, setAdminError] = useState<string | null>(null);

  // Ensure Google profile (no email) + matchweek entry exist (0 pts if new)
  useEffect(() => {
    let active = true;
    (async () => {
      try {
        await syncPublicProfile(authUser);
        await ensureLeaderboardEntry(authUser, selectedMw);
        const mine = await fetchMyRanking(selectedMw, authUser.uid);
        if (active) setMyRanking(mine);
      } catch (err) {
        console.warn('Leaderboard registration sync failed:', err);
      }
    })();
    return () => {
      active = false;
    };
  }, [authUser, selectedMw, refreshNonce]);

  // Real-time Top slice listener (auto-refresh without sign-out)
  useEffect(() => {
    setErrorMsg(null);
    setLoading(true);
    const unsub = subscribeTopLeaderboard(
      selectedMw,
      loadedLimit,
      (page) => {
        setEntries(page.entries);
        setLastDoc(page.lastDoc);
        setHasMore(page.hasMore);
        setLoading(false);
        setErrorMsg(null);
        void fetchMyRanking(selectedMw, authUser.uid).then(setMyRanking);
      },
      () => {
        setLoading(false);
        setErrorMsg(`Impossible de charger le classement mondial pour la Journée ${selectedMw}.`);
      }
    );
    return () => unsub();
  }, [selectedMw, loadedLimit, authUser.uid, refreshNonce]);

  useEffect(() => {
    return subscribeMatchweekValidated(selectedMw, setIsValidated);
  }, [selectedMw, refreshNonce]);

  const rankedList = useMemo(() => rankLeaderboardEntries(entries), [entries]);
  const podium = useMemo(() => rankedList.slice(0, 3), [rankedList]);
  const userInList = useMemo(
    () => rankedList.find((r) => r.entry.userId === authUser.uid) ?? null,
    [rankedList, authUser.uid]
  );

  const displayRank = userInList?.rank ?? myRanking.rank;
  const displayEntry = userInList?.entry ?? myRanking.entry;
  const isOutsideTop500 =
    (displayRank !== null && displayRank > TOP_LIMIT) || myRanking.isOutsideTop500;

  const fallbackName = resolveGoogleDisplayName(authUser.displayName);
  const fallbackPhoto = sanitizeHttpsPhotoUrl(authUser.photoURL);

  const handleLoadMore = async () => {
    if (loadingMore || !hasMore || entries.length >= TOP_LIMIT) return;
    const nextLimit = Math.min(TOP_LIMIT, loadedLimit + PAGE_SIZE);
    setLoadingMore(true);
    try {
      const next = await fetchNextLeaderboardPage(selectedMw, lastDoc, entries.length, PAGE_SIZE);
      setEntries((prev) => {
        const map = new Map<string, GlobalLeaderboardEntry>();
        prev.forEach((e) => map.set(e.userId, e));
        next.entries.forEach((e) => map.set(e.userId, e));
        return Array.from(map.values());
      });
      setLastDoc(next.lastDoc);
      setHasMore(next.hasMore);
      setLoadedLimit(nextLimit);
    } catch {
      onToast('Erreur lors du chargement des joueurs suivants.');
    } finally {
      setLoadingMore(false);
    }
  };

  const handleSaveAdminPoints = async () => {
    setAdminError(null);
    const pts = Number.parseInt(adminPoints, 10);
    if (!adminUid.trim()) {
      setAdminError('Saisissez un UID Google valide.');
      return;
    }
    if (!Number.isFinite(pts) || pts < 0 || pts > MAX_POINTS) {
      setAdminError(`Points entre 0 et ${MAX_POINTS}.`);
      return;
    }
    setAdminSaving(true);
    try {
      await setOfficialPointsAsAdmin({
        matchweek: selectedMw,
        targetUid: adminUid.trim(),
        targetDisplayName: adminName.trim() || undefined,
        points: pts,
        validateMatchweek: adminValidateMw,
      });
      setShowAdminModal(false);
      setRefreshNonce((n) => n + 1);
      onToast(`Points officiels mis à jour pour la Journée ${selectedMw}.`);
    } catch (err) {
      setAdminError(err instanceof Error ? err.message : 'Droits insuffisants ou erreur réseau.');
    } finally {
      setAdminSaving(false);
    }
  };

  const renderPodiumSpot = (
    ranked: RankedLeaderboardEntry | undefined,
    medal: string,
    accent: string,
    champion: boolean
  ) => {
    if (!ranked) return <div style={{ flex: 1 }} />;
    const isMe = ranked.entry.userId === authUser.uid;
    return (
      <div
        style={{
          flex: champion ? 1.18 : 1,
          background: champion
            ? 'linear-gradient(180deg, #2b1d07 0%, #14141a 100%)'
            : 'linear-gradient(180deg, #1b1b23 0%, #121217 100%)',
          border: `${champion || isMe ? 2 : 1}px solid ${accent}`,
          borderRadius: 16,
          padding: champion ? '18px 10px' : '12px 8px',
          display: 'flex',
          flexDirection: 'column',
          alignItems: 'center',
          gap: 6,
          textAlign: 'center',
          boxShadow: champion ? '0 0 26px rgba(240,194,75,0.2)' : '0 4px 16px rgba(0,0,0,0.45)',
        }}
      >
        <div style={{ fontSize: champion ? '1.7rem' : '1.35rem', lineHeight: 1 }}>{medal}</div>
        <Avatar
          name={ranked.entry.displayName}
          photoUrl={ranked.entry.photoUrl}
          ringColor={accent}
          size={champion ? 52 : 42}
        />
        <div
          style={{
            fontWeight: 800,
            fontSize: '0.84rem',
            color: '#f8f8fa',
            maxWidth: '100%',
            overflow: 'hidden',
            textOverflow: 'ellipsis',
            whiteSpace: 'nowrap',
          }}
        >
          {ranked.entry.displayName}
        </div>
        <div
          className="font-display"
          style={{ fontWeight: 900, fontSize: champion ? '1.25rem' : '1rem', color: accent }}
        >
          {ranked.entry.points} pts
        </div>
      </div>
    );
  };

  return (
    <div
      style={{
        display: 'flex',
        flexDirection: 'column',
        gap: 14,
        background: 'linear-gradient(180deg, #1a090b 0%, #0a0a0d 24%, #0a0a0d 100%)',
        borderRadius: 20,
        padding: 14,
        border: '1px solid #2b2b36',
      }}
    >
      {/* Header */}
      <div
        style={{
          background: '#14141a',
          border: '1px solid rgba(225,38,44,0.6)',
          borderRadius: 16,
          padding: '14px 16px',
          display: 'flex',
          alignItems: 'center',
          justifyContent: 'space-between',
          gap: 12,
        }}
      >
        <div style={{ display: 'flex', alignItems: 'center', gap: 12, minWidth: 0 }}>
          <div
            style={{
              width: 48,
              height: 48,
              borderRadius: 14,
              background: 'linear-gradient(135deg, #e1262c 0%, #8f1217 100%)',
              display: 'flex',
              alignItems: 'center',
              justifyContent: 'center',
              flexShrink: 0,
              boxShadow: '0 0 18px rgba(225,38,44,0.35)',
            }}
          >
            <Trophy size={24} color="#f0c24b" />
          </div>
          <div style={{ minWidth: 0 }}>
            <h1
              className="font-display"
              style={{
                fontSize: '1.5rem',
                fontWeight: 900,
                lineHeight: 1.05,
                color: '#f8f8fa',
                margin: 0,
              }}
            >
              CLASSEMENT <span style={{ color: '#f0c24b' }}>MONDIAL</span>
            </h1>
            <div style={{ fontSize: '0.76rem', color: '#a2a2b0', marginTop: 3 }}>
              Top 500 officiel • Journée {selectedMw} • Mise à jour en direct
            </div>
          </div>
        </div>

        <div style={{ display: 'flex', alignItems: 'center', gap: 8 }}>
          {isAdmin && (
            <button
              onClick={() => {
                setAdminError(null);
                setShowAdminModal(true);
              }}
              aria-label="Gérer les points officiels"
              title="Admin : valider les points officiels"
              style={{
                minWidth: 48,
                minHeight: 48,
                borderRadius: 12,
                background: '#1f1607',
                border: '1px solid #f0c24b',
                color: '#f0c24b',
                cursor: 'pointer',
                display: 'flex',
                alignItems: 'center',
                justifyContent: 'center',
              }}
            >
              <ShieldCheck size={20} />
            </button>
          )}
          <button
            onClick={() => setRefreshNonce((n) => n + 1)}
            aria-label="Actualiser le classement"
            style={{
              minWidth: 48,
              minHeight: 48,
              borderRadius: 12,
              background: '#1c1c24',
              border: '1px solid #2b2b36',
              color: '#f8f8fa',
              cursor: 'pointer',
              display: 'flex',
              alignItems: 'center',
              justifyContent: 'center',
            }}
          >
            <RefreshCw size={18} />
          </button>
        </div>
      </div>

      {/* Matchweek selector (1..30) */}
      <div style={{ display: 'flex', flexDirection: 'column', gap: 8 }}>
        <div style={{ display: 'flex', alignItems: 'center', justifyContent: 'space-between', gap: 8 }}>
          <span style={{ fontSize: '0.76rem', fontWeight: 800, color: '#f0c24b', letterSpacing: '0.04em' }}>
            JOURNÉE (1 À 30)
          </span>
          <span
            style={{
              display: 'inline-flex',
              alignItems: 'center',
              gap: 5,
              padding: '3px 9px',
              borderRadius: 999,
              fontSize: '0.72rem',
              fontWeight: 700,
              color: isValidated ? '#f0c24b' : '#ff8a8e',
              background: isValidated ? 'rgba(240,194,75,0.14)' : 'rgba(225,38,44,0.14)',
              border: `1px solid ${isValidated ? '#f0c24b' : '#e1262c'}`,
            }}
          >
            {isValidated && <Verified size={13} />}
            {isValidated ? 'Officiel validé' : 'En attente de validation'}
          </span>
        </div>

        <div
          style={{
            display: 'flex',
            gap: 8,
            overflowX: 'auto',
            paddingBottom: 4,
            scrollbarWidth: 'thin',
          }}
        >
          {MATCHWEEKS.map((mw) => {
            const active = selectedMw === mw;
            return (
              <button
                key={mw}
                onClick={() => {
                  if (selectedMw !== mw) {
                    setSelectedMw(mw);
                    setLoadedLimit(PAGE_SIZE);
                    setEntries([]);
                    setLastDoc(null);
                    setHasMore(false);
                  }
                }}
                style={{
                  minWidth: 52,
                  minHeight: 48,
                  padding: '0 14px',
                  borderRadius: 12,
                  background: active ? '#e1262c' : '#1c1c24',
                  border: active ? '2px solid #f0c24b' : '1px solid #2b2b36',
                  color: active ? '#f8f8fa' : '#a2a2b0',
                  fontWeight: 900,
                  fontSize: '0.86rem',
                  cursor: 'pointer',
                  flexShrink: 0,
                }}
              >
                J{mw}
              </button>
            );
          })}
        </div>
      </div>

      {/* MY RANKING Card */}
      <div
        style={{
          borderRadius: 18,
          border: `1.5px solid ${isOutsideTop500 ? '#e1262c' : '#f0c24b'}`,
          background: 'linear-gradient(100deg, #2d0d11 0%, #14141a 52%, #241b09 100%)',
          padding: 16,
          display: 'flex',
          flexDirection: 'column',
          gap: 10,
          boxShadow: '0 8px 24px rgba(0,0,0,0.45)',
        }}
      >
        <div style={{ display: 'flex', alignItems: 'center', justifyContent: 'space-between' }}>
          <span style={{ fontSize: '0.73rem', fontWeight: 900, color: '#f0c24b', letterSpacing: '0.06em' }}>
            MY RANKING • J{selectedMw}
          </span>
          {isOutsideTop500 && (
            <span
              style={{
                background: '#e1262c',
                color: '#fff',
                fontSize: '0.68rem',
                fontWeight: 900,
                padding: '2px 8px',
                borderRadius: 6,
              }}
            >
              HORS TOP 500
            </span>
          )}
        </div>

        <div style={{ display: 'flex', alignItems: 'center', justifyContent: 'space-between', gap: 12 }}>
          <div style={{ display: 'flex', alignItems: 'center', gap: 12, minWidth: 0 }}>
            <div
              className="font-display"
              style={{
                width: 48,
                height: 48,
                borderRadius: '50%',
                background: 'linear-gradient(135deg, #ffe082, #f0c24b)',
                color: '#0a0a0d',
                fontWeight: 900,
                fontSize: displayRank && displayRank > 999 ? '0.9rem' : '1.15rem',
                display: 'flex',
                alignItems: 'center',
                justifyContent: 'center',
                flexShrink: 0,
              }}
            >
              {displayRank !== null ? `#${displayRank}` : '—'}
            </div>
            <Avatar
              name={displayEntry?.displayName ?? fallbackName}
              photoUrl={displayEntry?.photoUrl ?? fallbackPhoto}
              ringColor="#f0c24b"
              size={40}
            />
            <div style={{ minWidth: 0 }}>
              <div
                style={{
                  fontWeight: 800,
                  fontSize: '1rem',
                  color: '#f8f8fa',
                  overflow: 'hidden',
                  textOverflow: 'ellipsis',
                  whiteSpace: 'nowrap',
                }}
              >
                {displayEntry?.displayName ?? fallbackName}
              </div>
              <div style={{ fontSize: '0.73rem', color: '#a2a2b0', marginTop: 2 }}>
                {myRanking.errorMessage
                  ? myRanking.errorMessage
                  : displayEntry?.validatedByAdmin
                  ? 'Points officiels validés'
                  : 'En attente de validation officielle'}
              </div>
            </div>
          </div>

          <div style={{ textAlign: 'right', flexShrink: 0 }}>
            <div
              className="font-display"
              style={{ fontSize: '1.8rem', fontWeight: 900, color: '#f0c24b', lineHeight: 1 }}
            >
              {displayEntry?.points ?? 0}
            </div>
            <div style={{ fontSize: '0.68rem', fontWeight: 700, color: '#a2a2b0' }}>PTS</div>
          </div>
        </div>
      </div>

      {/* Loading / Error / Empty / Podium + Top 500 */}
      {loading && rankedList.length === 0 ? (
        <div style={{ textAlign: 'center', padding: 36, color: '#f0c24b', fontWeight: 700 }}>
          Chargement du classement mondial...
        </div>
      ) : errorMsg && rankedList.length === 0 ? (
        <div
          style={{
            background: '#14141a',
            border: '1px solid #e1262c',
            borderRadius: 16,
            padding: 18,
            textAlign: 'center',
            display: 'flex',
            flexDirection: 'column',
            gap: 10,
            alignItems: 'center',
          }}
        >
          <div style={{ color: '#ff8a8e', fontSize: '0.88rem' }}>{errorMsg}</div>
          <button
            onClick={() => setRefreshNonce((n) => n + 1)}
            style={{
              minHeight: 48,
              padding: '0 20px',
              borderRadius: 12,
              background: '#e1262c',
              color: '#fff',
              border: 'none',
              fontWeight: 800,
              cursor: 'pointer',
            }}
          >
            Réessayer
          </button>
        </div>
      ) : rankedList.length === 0 ? (
        <div
          style={{
            background: '#14141a',
            border: '1px solid #2b2b36',
            borderRadius: 16,
            padding: 24,
            textAlign: 'center',
            display: 'flex',
            flexDirection: 'column',
            gap: 6,
            alignItems: 'center',
          }}
        >
          <Trophy size={32} color="#f0c24b" />
          <div style={{ fontWeight: 800, color: '#f8f8fa' }}>
            Aucun participant classé pour la Journée {selectedMw}
          </div>
          <div style={{ fontSize: '0.8rem', color: '#a2a2b0', maxWidth: 420 }}>
            Le classement affiche uniquement les vrais comptes Google et leurs points officiels validés.
          </div>
        </div>
      ) : (
        <>
          {/* Podium */}
          <div
            style={{
              display: 'flex',
              alignItems: 'flex-end',
              gap: 10,
              marginTop: 4,
            }}
          >
            {renderPodiumSpot(podium[1], '🥈', '#cfd4de', false)}
            {renderPodiumSpot(podium[0], '🥇', '#f0c24b', true)}
            {renderPodiumSpot(podium[2], '🥉', '#d08b5b', false)}
          </div>

          {/* List header */}
          <div
            style={{
              display: 'flex',
              alignItems: 'center',
              justifyContent: 'space-between',
              marginTop: 4,
            }}
          >
            <span style={{ fontSize: '0.8rem', fontWeight: 900, color: '#f0c24b', letterSpacing: '0.04em' }}>
              TOP 500 — JOURNÉE {selectedMw}
            </span>
            <span style={{ fontSize: '0.75rem', color: '#a2a2b0' }}>{rankedList.length} affichés</span>
          </div>

          {/* Rows up to 500 */}
          <div style={{ display: 'flex', flexDirection: 'column', gap: 8 }}>
            {rankedList.map((ranked) => {
              const isMe = ranked.entry.userId === authUser.uid;
              const accent =
                ranked.rank === 1
                  ? '#f0c24b'
                  : ranked.rank === 2
                  ? '#cfd4de'
                  : ranked.rank === 3
                  ? '#d08b5b'
                  : '#a2a2b0';
              const medalOrRank =
                ranked.rank === 1
                  ? '🥇'
                  : ranked.rank === 2
                  ? '🥈'
                  : ranked.rank === 3
                  ? '🥉'
                  : `${ranked.rank}`;

              return (
                <div
                  key={ranked.entry.userId}
                  style={{
                    background: isMe ? '#281013' : '#14141a',
                    border: `${isMe ? 1.5 : 1}px solid ${isMe ? '#f0c24b' : '#2b2b36'}`,
                    borderRadius: 14,
                    padding: '10px 14px',
                    display: 'flex',
                    alignItems: 'center',
                    gap: 10,
                  }}
                >
                  <div
                    style={{
                      width: 34,
                      textAlign: 'center',
                      fontWeight: 900,
                      fontSize: ranked.rank <= 3 ? '1.15rem' : '0.92rem',
                      color: accent,
                      flexShrink: 0,
                    }}
                  >
                    {medalOrRank}
                  </div>
                  <Avatar
                    name={ranked.entry.displayName}
                    photoUrl={ranked.entry.photoUrl}
                    ringColor={isMe ? '#f0c24b' : '#2b2b36'}
                    size={36}
                  />
                  <div style={{ flex: 1, minWidth: 0 }}>
                    <div style={{ display: 'flex', alignItems: 'center', gap: 6 }}>
                      <span
                        style={{
                          fontWeight: 700,
                          color: '#f8f8fa',
                          fontSize: '0.9rem',
                          overflow: 'hidden',
                          textOverflow: 'ellipsis',
                          whiteSpace: 'nowrap',
                        }}
                      >
                        {ranked.entry.displayName}
                      </span>
                      {isMe && (
                        <span
                          style={{
                            background: '#f0c24b',
                            color: '#0a0a0d',
                            fontWeight: 900,
                            fontSize: '0.62rem',
                            padding: '1px 6px',
                            borderRadius: 5,
                            flexShrink: 0,
                          }}
                        >
                          VOUS
                        </span>
                      )}
                    </div>
                    {ranked.entry.validatedByAdmin && (
                      <div style={{ fontSize: '0.7rem', color: 'rgba(240,194,75,0.85)' }}>
                        Score officiel validé
                      </div>
                    )}
                  </div>
                  <div
                    className="font-display"
                    style={{
                      fontWeight: 900,
                      fontSize: '1.05rem',
                      color: isMe || ranked.rank <= 3 ? accent : '#f8f8fa',
                      flexShrink: 0,
                    }}
                  >
                    {ranked.entry.points} pts
                  </div>
                </div>
              );
            })}
          </div>

          {hasMore && rankedList.length < TOP_LIMIT && (
            <button
              onClick={handleLoadMore}
              disabled={loadingMore}
              style={{
                minHeight: 48,
                width: '100%',
                borderRadius: 14,
                background: '#1c1c24',
                border: '1px solid rgba(240,194,75,0.65)',
                color: '#f0c24b',
                fontWeight: 800,
                cursor: 'pointer',
              }}
            >
              {loadingMore
                ? 'Chargement...'
                : `Charger plus (${rankedList.length} / ${TOP_LIMIT})`}
            </button>
          )}
        </>
      )}

      {/* Admin Official Score Modal */}
      {showAdminModal && isAdmin && (
        <div
          style={{
            position: 'fixed',
            inset: 0,
            background: 'rgba(0,0,0,0.78)',
            display: 'flex',
            alignItems: 'center',
            justifyContent: 'center',
            padding: 16,
            zIndex: 1200,
          }}
          onClick={() => !adminSaving && setShowAdminModal(false)}
        >
          <div
            onClick={(e) => e.stopPropagation()}
            style={{
              width: '100%',
              maxWidth: 420,
              background: '#121216',
              border: '1.5px solid #f0c24b',
              borderRadius: 18,
              padding: 20,
              display: 'flex',
              flexDirection: 'column',
              gap: 12,
              color: '#f8f8fa',
            }}
          >
            <div style={{ display: 'flex', alignItems: 'center', justifyContent: 'space-between' }}>
              <strong style={{ color: '#f0c24b', fontSize: '0.98rem' }}>
                ADMIN — POINTS OFFICIELS J{selectedMw}
              </strong>
              <button
                onClick={() => !adminSaving && setShowAdminModal(false)}
                aria-label="Fermer"
                style={{
                  minWidth: 48,
                  minHeight: 48,
                  background: 'transparent',
                  border: 'none',
                  color: '#a2a2b0',
                  cursor: 'pointer',
                  display: 'flex',
                  alignItems: 'center',
                  justifyContent: 'center',
                }}
              >
                <X size={20} />
              </button>
            </div>

            <label style={{ fontSize: '0.78rem', color: '#a2a2b0' }}>
              UID Google du joueur
              <input
                className="input"
                style={{ marginTop: 4, width: '100%' }}
                value={adminUid}
                onChange={(e) => setAdminUid(e.target.value)}
              />
            </label>

            <label style={{ fontSize: '0.78rem', color: '#a2a2b0' }}>
              Nom Google (optionnel si existant)
              <input
                className="input"
                style={{ marginTop: 4, width: '100%' }}
                value={adminName}
                onChange={(e) => setAdminName(e.target.value)}
              />
            </label>

            <label style={{ fontSize: '0.78rem', color: '#a2a2b0' }}>
              Points officiels (0 à {MAX_POINTS})
              <input
                className="input"
                type="number"
                min={0}
                max={MAX_POINTS}
                style={{ marginTop: 4, width: '100%' }}
                value={adminPoints}
                onChange={(e) => setAdminPoints(e.target.value)}
              />
            </label>

            <label style={{ display: 'flex', alignItems: 'center', gap: 8, fontSize: '0.82rem' }}>
              <input
                type="checkbox"
                checked={adminValidateMw}
                onChange={(e) => setAdminValidateMw(e.target.checked)}
              />
              Marquer la Journée {selectedMw} comme validée
            </label>

            {adminError && (
              <div style={{ color: '#ff6b70', fontSize: '0.8rem', fontWeight: 700 }}>{adminError}</div>
            )}

            <button
              onClick={() => void handleSaveAdminPoints()}
              disabled={adminSaving}
              style={{
                minHeight: 48,
                borderRadius: 12,
                background: '#e1262c',
                color: '#fff',
                border: 'none',
                fontWeight: 900,
                cursor: 'pointer',
              }}
            >
              {adminSaving ? 'Validation...' : 'Valider les points officiels'}
            </button>
          </div>
        </div>
      )}
    </div>
  );
}
