import { useCallback, useEffect, useMemo, useState } from 'react';
import {
  AlertTriangle,
  BadgeCheck,
  Bell,
  CloudOff,
  ExternalLink,
  Megaphone,
  Newspaper,
  Plus,
  RefreshCw,
  Save,
  X,
} from 'lucide-react';
import type { NewsArticle, NewsCategory, NewsVerificationStatus } from '../types';
import {
  NEWS_CATEGORIES,
  VERIFICATION_LABELS,
  fetchNews,
  loadCachedNews,
  notifyImportantNewsWeb,
  publishVerifiedNewsAsAdmin,
} from '../services/newsService';
import { isAdminEmail } from '../services/versionManager';

interface NewsPageProps {
  userEmail: string | null | undefined;
  onToast: (msg: string) => void;
}

const DATE_FMT = new Intl.DateTimeFormat('fr-FR', {
  day: '2-digit',
  month: 'short',
  year: 'numeric',
  hour: '2-digit',
  minute: '2-digit',
});

const TIME_FMT = new Intl.DateTimeFormat('fr-FR', {
  hour: '2-digit',
  minute: '2-digit',
});

export function NewsPage({ userEmail, onToast }: NewsPageProps) {
  const base = import.meta.env.BASE_URL;
  const isAdmin = isAdminEmail(userEmail);

  const [articles, setArticles] = useState<NewsArticle[]>(() => loadCachedNews());
  const [selectedCategory, setSelectedCategory] = useState<NewsCategory>('ALL');
  const [loading, setLoading] = useState<boolean>(() => loadCachedNews().length === 0);
  const [refreshing, setRefreshing] = useState(false);
  const [sourceSummary, setSourceSummary] = useState('Mosaïque FM • Google Actualités TN • Officiel');
  const [errorMessage, setErrorMessage] = useState<string | null>(null);
  const [lastUpdated, setLastUpdated] = useState<number | null>(null);
  const [showPublishModal, setShowPublishModal] = useState(false);
  const [notifPermission, setNotifPermission] = useState<NotificationPermission | 'unsupported'>(() =>
    typeof window !== 'undefined' && 'Notification' in window ? Notification.permission : 'unsupported'
  );

  const load = useCallback(async (force: boolean) => {
    setRefreshing(true);
    try {
      const outcome = await fetchNews(force);
      setArticles(outcome.articles);
      setSourceSummary(outcome.sourceSummary);
      setErrorMessage(outcome.errorMessage);
      if (outcome.articles.length > 0 && !outcome.errorMessage) {
        setLastUpdated(Date.now());
      }
      notifyImportantNewsWeb(outcome.articles);
    } finally {
      setLoading(false);
      setRefreshing(false);
    }
  }, []);

  // Load on mount + auto-refresh every 15 minutes
  useEffect(() => {
    void load(false);
    const id = window.setInterval(() => void load(true), 15 * 60 * 1000);
    return () => window.clearInterval(id);
  }, [load]);

  const filtered = useMemo(() => {
    if (selectedCategory === 'ALL') return articles;
    if (selectedCategory === 'BREAKING') return articles.filter((a) => a.isBreaking);
    return articles.filter((a) => a.category === selectedCategory);
  }, [articles, selectedCategory]);

  const breakingCount = useMemo(() => articles.filter((a) => a.isBreaking).length, [articles]);

  const handleRequestNotifications = async () => {
    if (typeof window === 'undefined' || !('Notification' in window)) return;
    const perm = await Notification.requestPermission();
    setNotifPermission(perm);
    if (perm === 'granted') {
      onToast('Alertes actualités importantes activées.');
      notifyImportantNewsWeb(articles);
    } else {
      onToast('Notifications refusées par le navigateur.');
    }
  };

  return (
    <div style={{ display: 'flex', flexDirection: 'column', gap: 14 }}>
      {/* Header Banner */}
      <section
        className="card"
        style={{
          borderColor: 'rgba(240,194,75,0.52)',
          background:
            'linear-gradient(110deg, rgba(13,26,48,0.96) 0%, rgba(41,73,120,0.72) 55%, rgba(13,26,48,0.96) 100%)',
        }}
      >
        <div style={{ display: 'flex', alignItems: 'center', justifyContent: 'space-between', gap: 12 }}>
          <div style={{ display: 'flex', alignItems: 'center', gap: 12, minWidth: 0 }}>
            <div
              className="icon-medallion"
              style={{
                background: 'rgba(240,194,75,0.18)',
                border: '1px solid rgba(240,194,75,0.5)',
              }}
            >
              <Newspaper size={22} color="var(--gold)" />
            </div>
            <div style={{ minWidth: 0 }}>
              <h1
                className="font-display"
                style={{ fontSize: '1.85rem', fontWeight: 900, lineHeight: 1, letterSpacing: '0.04em' }}
              >
                ACTUALITÉS <span style={{ color: 'var(--gold)' }}>LIGUE 1</span>
              </h1>
              <div style={{ fontSize: '0.75rem', color: 'var(--gold-soft)', marginTop: 3 }}>
                Flux vérifiés en direct • {sourceSummary}
              </div>
            </div>
          </div>

          <div style={{ display: 'flex', alignItems: 'center', gap: 8 }}>
            {isAdmin && (
              <button
                className="btn btn-gold"
                style={{ minHeight: 40, padding: '8px 12px', fontSize: '0.78rem' }}
                onClick={() => setShowPublishModal(true)}
                aria-label="Publier un communiqué officiel"
              >
                <Plus size={16} /> Publier
              </button>
            )}
            <button
              className="icon-btn"
              onClick={() => void load(true)}
              disabled={refreshing}
              aria-label="Actualiser les actualités"
              title="Actualiser"
            >
              <RefreshCw
                size={18}
                style={{
                  animation: refreshing ? 'spin 0.9s linear infinite' : undefined,
                }}
              />
            </button>
          </div>
        </div>

        <div
          style={{
            display: 'flex',
            flexWrap: 'wrap',
            alignItems: 'center',
            gap: 12,
            marginTop: 12,
            fontSize: '0.72rem',
            color: 'var(--text-muted)',
          }}
        >
          <span style={{ display: 'inline-flex', alignItems: 'center', gap: 5 }}>
            <span style={{ width: 8, height: 8, borderRadius: '50%', background: 'var(--success)' }} />
            Confirmé / Officiel
          </span>
          <span style={{ display: 'inline-flex', alignItems: 'center', gap: 5 }}>
            <span style={{ width: 8, height: 8, borderRadius: '50%', background: 'var(--warning)' }} />
            Rumeur
          </span>
          <span style={{ display: 'inline-flex', alignItems: 'center', gap: 5 }}>
            <span style={{ width: 8, height: 8, borderRadius: '50%', background: 'var(--blue-accent)' }} />
            Source presse
          </span>
          {lastUpdated && (
            <span style={{ marginLeft: 'auto', color: 'var(--success)', fontWeight: 700 }}>
              MAJ {TIME_FMT.format(new Date(lastUpdated))}
            </span>
          )}
        </div>
      </section>

      {/* Web Notification Opt-In */}
      {notifPermission === 'default' && (
        <div
          className="card-elevated"
          style={{
            display: 'flex',
            alignItems: 'center',
            justifyContent: 'space-between',
            gap: 12,
            borderColor: 'rgba(240,194,75,0.4)',
          }}
        >
          <div style={{ display: 'flex', alignItems: 'center', gap: 10, minWidth: 0 }}>
            <Bell size={20} color="var(--gold)" />
            <div style={{ fontSize: '0.8rem' }}>
              <div style={{ fontWeight: 700 }}>Alertes Breaking News &amp; blessures</div>
              <div style={{ fontSize: '0.72rem', color: 'var(--text-muted)' }}>
                Notifications navigateur uniquement pour les infos urgentes.
              </div>
            </div>
          </div>
          <button
            className="btn btn-gold"
            style={{ minHeight: 38, padding: '6px 12px', fontSize: '0.76rem', flexShrink: 0 }}
            onClick={() => void handleRequestNotifications()}
          >
            Activer
          </button>
        </div>
      )}

      {/* Category Filters */}
      <div className="chip-row" role="tablist" aria-label="Catégories d'actualités">
        {NEWS_CATEGORIES.map((cat) => {
          const active = selectedCategory === cat.id;
          const isBreakingTab = cat.id === 'BREAKING';
          const label =
            isBreakingTab && breakingCount > 0 ? `${cat.label} (${breakingCount})` : cat.label;
          return (
            <button
              key={cat.id}
              role="tab"
              aria-selected={active}
              className={`chip ${active ? 'active' : ''}`}
              onClick={() => setSelectedCategory(cat.id)}
              style={
                isBreakingTab && !active
                  ? { borderColor: 'rgba(255,91,98,0.55)', color: '#ff8a8f' }
                  : isBreakingTab && active
                  ? { background: 'linear-gradient(135deg, #ff5b62 0%, #c81e24 100%)', color: '#fff', borderColor: '#ff5b62', boxShadow: '0 6px 18px rgba(225,38,44,0.38)' }
                  : undefined
              }
            >
              {isBreakingTab && <Megaphone size={13} style={{ marginRight: 5, verticalAlign: -2 }} />}
              {label}
            </button>
          );
        })}
      </div>

      {/* Offline / Rate Limit Banner */}
      {errorMessage && (
        <div
          className="card-elevated"
          style={{
            display: 'flex',
            alignItems: 'center',
            gap: 10,
            borderColor: 'rgba(245,170,60,0.55)',
            background: 'rgba(245,170,60,0.12)',
            fontSize: '0.8rem',
          }}
        >
          <CloudOff size={18} color="var(--warning)" />
          <span>{errorMessage}</span>
        </div>
      )}

      {/* Content */}
      {loading ? (
        <div className="card" style={{ textAlign: 'center', padding: '42px 16px', color: 'var(--text-muted)' }}>
          Chargement des actualités vérifiées…
        </div>
      ) : filtered.length === 0 ? (
        <div
          className="card"
          style={{
            textAlign: 'center',
            padding: '38px 20px',
            display: 'flex',
            flexDirection: 'column',
            alignItems: 'center',
            gap: 10,
          }}
        >
          <Newspaper size={36} color="var(--text-muted)" />
          <div style={{ fontWeight: 800, fontSize: '0.96rem' }}>
            {selectedCategory === 'ALL'
              ? 'Aucune actualité disponible pour le moment.'
              : 'Aucun article vérifié dans cette catégorie.'}
          </div>
          <p style={{ fontSize: '0.78rem', color: 'var(--text-muted)', maxWidth: 420 }}>
            Seules les informations issues de sources fiables et autorisées sont affichées — aucune fausse actualité n&apos;est inventée.
          </p>
          <button
            className="btn btn-ghost"
            onClick={() => (selectedCategory === 'ALL' ? void load(true) : setSelectedCategory('ALL'))}
          >
            {selectedCategory === 'ALL' ? 'Réessayer' : 'Afficher toutes les catégories'}
          </button>
        </div>
      ) : (
        <div className="grid-cards">
          {filtered.map((article, idx) => (
            <NewsCard key={article.id} article={article} base={base} featured={idx === 0} />
          ))}
        </div>
      )}

      <p style={{ fontSize: '0.7rem', color: 'var(--text-subtle)', textAlign: 'center', padding: '6px 8px' }}>
        Sources autorisées : Mosaïque FM, Google Actualités TN et communiqués officiels publiés par
        l&apos;administrateur. Actualisation automatique toutes les 15 minutes.
      </p>

      {showPublishModal && isAdmin && (
        <AdminPublishNewsModal
          onClose={() => setShowPublishModal(false)}
          onPublished={() => {
            setShowPublishModal(false);
            onToast('Communiqué officiel publié.');
            void load(true);
          }}
        />
      )}
    </div>
  );
}

function NewsCard({ article, base, featured }: { article: NewsArticle; base: string; featured?: boolean }) {
  const [imgFailed, setImgFailed] = useState(false);
  const clubLogo = article.clubCode
    ? `${base}logos/ic_club_${article.clubCode.toLowerCase()}.png`
    : null;
  const fallbackBg = `${base}images/hero_stadium.jpg`;

  const badgeStyle =
    article.verificationStatus === 'CONFIRMED'
      ? { color: 'var(--success)', borderColor: 'rgba(45,212,127,0.6)' }
      : article.verificationStatus === 'RUMOR'
      ? { color: 'var(--warning)', borderColor: 'rgba(245,170,60,0.6)' }
      : { color: 'var(--blue-accent)', borderColor: 'rgba(79,176,255,0.6)' };

  const showRemoteImg = Boolean(article.imageUrl && !imgFailed);
  const hasLink = Boolean(article.sourceUrl && article.sourceUrl.startsWith('https://'));

  return (
    <article
      className={`card news-card-2d ${featured ? 'news-card-featured' : ''}`}
      style={{
        borderColor: article.isBreaking ? 'rgba(255,91,98,0.78)' : undefined,
        boxShadow: article.isBreaking ? 'var(--shadow-crimson), var(--shadow-sm)' : undefined,
      }}
    >
      {/* Image Banner */}
      <div
        style={{
          position: 'relative',
          width: '100%',
          aspectRatio: '16 / 8.5',
          background: 'radial-gradient(circle at 50% 45%, #294978 0%, #0d1a30 100%)',
          overflow: 'hidden',
          display: 'flex',
          alignItems: 'center',
          justifyContent: 'center',
        }}
      >
        {showRemoteImg ? (
          <img
            src={article.imageUrl!}
            alt=""
            onError={() => setImgFailed(true)}
            loading="lazy"
            style={{ width: '100%', height: '100%', objectFit: 'cover' }}
          />
        ) : clubLogo ? (
          <img
            src={clubLogo}
            alt={article.clubCode || ''}
            style={{ width: 82, height: 82, objectFit: 'contain', filter: 'drop-shadow(0 6px 14px rgba(0,0,0,0.5))' }}
          />
        ) : (
          <img
            src={fallbackBg}
            alt=""
            style={{ width: '100%', height: '100%', objectFit: 'cover', opacity: 0.72 }}
          />
        )}

        <div
          style={{
            position: 'absolute',
            inset: 0,
            background:
              'linear-gradient(180deg, rgba(8,18,36,0.3) 0%, transparent 45%, rgba(8,18,36,0.88) 100%)',
            pointerEvents: 'none',
          }}
        />

        <div
          style={{
            position: 'absolute',
            top: 10,
            left: 10,
            right: 10,
            display: 'flex',
            flexWrap: 'wrap',
            gap: 6,
          }}
        >
          {article.isBreaking && (
            <span
              className="status-pill"
              style={{
                background: 'var(--crimson)',
                color: '#fff',
                borderColor: 'rgba(255,255,255,0.55)',
              }}
            >
              <span className="pulse-dot" />
              BREAKING NEWS
            </span>
          )}
          <span
            className="status-pill"
            style={{
              background: 'rgba(8,18,36,0.86)',
              color: 'var(--gold-soft)',
              borderColor: 'rgba(240,194,75,0.55)',
            }}
          >
            {NEWS_CATEGORIES.find((c) => c.id === article.category)?.label || article.category}
          </span>
        </div>

        <span
          className="status-pill"
          style={{
            position: 'absolute',
            bottom: 10,
            left: 10,
            background: 'rgba(8,18,36,0.9)',
            fontSize: '0.64rem',
            ...badgeStyle,
          }}
        >
          {article.verificationStatus === 'RUMOR' ? (
            <AlertTriangle size={12} />
          ) : (
            <BadgeCheck size={12} />
          )}
          {VERIFICATION_LABELS[article.verificationStatus]}
        </span>
      </div>

      {/* Body */}
      <div style={{ padding: 14, display: 'flex', flexDirection: 'column', gap: 7, flex: 1 }}>
        <h2 style={{ fontSize: '0.96rem', fontWeight: 800, lineHeight: 1.3 }}>
          {article.title}
        </h2>
        <p
          style={{
            fontSize: '0.79rem',
            color: 'var(--text-muted)',
            lineHeight: 1.45,
            display: '-webkit-box',
            WebkitLineClamp: 3,
            WebkitBoxOrient: 'vertical',
            overflow: 'hidden',
            flex: 1,
          }}
        >
          {article.description}
        </p>

        <div
          style={{
            display: 'flex',
            alignItems: 'center',
            justifyContent: 'space-between',
            gap: 10,
            paddingTop: 6,
            borderTop: '1px solid rgba(114,152,206,0.16)',
          }}
        >
          <div style={{ minWidth: 0 }}>
            <div
              style={{
                fontSize: '0.75rem',
                fontWeight: 700,
                color: 'var(--gold)',
                overflow: 'hidden',
                textOverflow: 'ellipsis',
                whiteSpace: 'nowrap',
              }}
            >
              {article.sourceName}
            </div>
            <div style={{ fontSize: '0.68rem', color: 'var(--text-subtle)' }}>
              {DATE_FMT.format(new Date(article.publishedAtMillis))}
            </div>
          </div>

          {hasLink && (
            <a
              href={article.sourceUrl}
              target="_blank"
              rel="noopener noreferrer"
              className="btn btn-ghost"
              style={{
                minHeight: 36,
                padding: '6px 10px',
                fontSize: '0.72rem',
                color: 'var(--gold-soft)',
                textDecoration: 'none',
                flexShrink: 0,
              }}
            >
              Lire la source <ExternalLink size={13} />
            </a>
          )}
        </div>
      </div>
    </article>
  );
}

function AdminPublishNewsModal({
  onClose,
  onPublished,
}: {
  onClose: () => void;
  onPublished: () => void;
}) {
  const [title, setTitle] = useState('');
  const [description, setDescription] = useState('');
  const [sourceName, setSourceName] = useState('Communiqué Officiel');
  const [clubCode, setClubCode] = useState('');
  const [sourceUrl, setSourceUrl] = useState('');
  const [imageUrl, setImageUrl] = useState('');
  const [category, setCategory] = useState<Exclude<NewsCategory, 'ALL'>>('CLUBS');
  const [verificationStatus, setVerificationStatus] = useState<NewsVerificationStatus>('CONFIRMED');
  const [isBreaking, setIsBreaking] = useState(false);
  const [saving, setSaving] = useState(false);
  const [err, setErr] = useState<string | null>(null);

  const handleSubmit = async () => {
    if (title.trim().length < 3 || description.trim().length < 3 || sourceName.trim().length < 2) {
      setErr('Veuillez renseigner un titre, une description et une source valides.');
      return;
    }
    if (
      (sourceUrl.trim() && !sourceUrl.trim().startsWith('https://')) ||
      (imageUrl.trim() && !imageUrl.trim().startsWith('https://'))
    ) {
      setErr('Les URLs doivent commencer par https://');
      return;
    }
    setErr(null);
    setSaving(true);
    try {
      await publishVerifiedNewsAsAdmin({
        title,
        description,
        sourceName,
        sourceUrl,
        imageUrl,
        category,
        verificationStatus,
        isBreaking,
        clubCode: clubCode || null,
      });
      onPublished();
    } catch (e) {
      setErr(e instanceof Error ? e.message : 'Échec de la publication (droits admin requis).');
    } finally {
      setSaving(false);
    }
  };

  return (
    <div className="modal-backdrop" onClick={onClose}>
      <div className="modal-sheet" onClick={(e) => e.stopPropagation()}>
        <div style={{ display: 'flex', justifyContent: 'space-between', alignItems: 'center' }}>
          <h2 className="font-display" style={{ fontSize: '1.45rem', fontWeight: 900 }}>
            PUBLIER UN <span style={{ color: 'var(--gold)' }}>COMMUNIQUÉ</span>
          </h2>
          <button className="icon-btn" onClick={onClose} aria-label="Fermer">
            <X size={20} />
          </button>
        </div>

        <label style={{ display: 'grid', gap: 4, fontSize: '0.74rem', color: 'var(--text-muted)' }}>
          Titre
          <input className="input" value={title} onChange={(e) => setTitle(e.target.value)} />
        </label>
        <label style={{ display: 'grid', gap: 4, fontSize: '0.74rem', color: 'var(--text-muted)' }}>
          Description vérifiée
          <textarea
            className="input"
            rows={3}
            value={description}
            onChange={(e) => setDescription(e.target.value)}
            style={{ resize: 'vertical' }}
          />
        </label>
        <div style={{ display: 'grid', gridTemplateColumns: '1fr 110px', gap: 8 }}>
          <label style={{ display: 'grid', gap: 4, fontSize: '0.74rem', color: 'var(--text-muted)' }}>
            Source officielle
            <input className="input" value={sourceName} onChange={(e) => setSourceName(e.target.value)} />
          </label>
          <label style={{ display: 'grid', gap: 4, fontSize: '0.74rem', color: 'var(--text-muted)' }}>
            Club (EST…)
            <input
              className="input"
              value={clubCode}
              onChange={(e) => setClubCode(e.target.value.toUpperCase().slice(0, 6))}
            />
          </label>
        </div>
        <label style={{ display: 'grid', gap: 4, fontSize: '0.74rem', color: 'var(--text-muted)' }}>
          URL source https:// (optionnel)
          <input className="input" value={sourceUrl} onChange={(e) => setSourceUrl(e.target.value)} />
        </label>
        <label style={{ display: 'grid', gap: 4, fontSize: '0.74rem', color: 'var(--text-muted)' }}>
          URL image https:// (optionnel)
          <input className="input" value={imageUrl} onChange={(e) => setImageUrl(e.target.value)} />
        </label>

        <div style={{ display: 'grid', gridTemplateColumns: '1fr 1fr', gap: 8 }}>
          <label style={{ display: 'grid', gap: 4, fontSize: '0.74rem', color: 'var(--text-muted)' }}>
            Catégorie
            <select
              className="input"
              value={category}
              onChange={(e) => setCategory(e.target.value as Exclude<NewsCategory, 'ALL'>)}
            >
              {NEWS_CATEGORIES.filter((c) => c.id !== 'ALL').map((c) => (
                <option key={c.id} value={c.id}>
                  {c.label}
                </option>
              ))}
            </select>
          </label>
          <label style={{ display: 'grid', gap: 4, fontSize: '0.74rem', color: 'var(--text-muted)' }}>
            Statut
            <select
              className="input"
              value={verificationStatus}
              onChange={(e) => setVerificationStatus(e.target.value as NewsVerificationStatus)}
            >
              <option value="CONFIRMED">OFFICIEL / CONFIRMÉ</option>
              <option value="RUMOR">RUMEUR</option>
              <option value="PRESS">SOURCE PRESSE</option>
            </select>
          </label>
        </div>

        <div className="card-elevated" style={{ display: 'flex', justifyContent: 'space-between', alignItems: 'center' }}>
          <span style={{ fontSize: '0.84rem', fontWeight: 700 }}>Marquer BREAKING NEWS</span>
          <button
            className={isBreaking ? 'btn btn-gold' : 'btn btn-ghost'}
            style={{ minHeight: 36, minWidth: 68 }}
            onClick={() => setIsBreaking(!isBreaking)}
          >
            {isBreaking ? 'ON' : 'OFF'}
          </button>
        </div>

        {err && <div style={{ color: '#ff9b9b', fontSize: '0.78rem' }}>{err}</div>}

        <button className="btn btn-gold" onClick={() => void handleSubmit()} disabled={saving}>
          <Save size={17} /> {saving ? 'Publication…' : 'Publier'}
        </button>
      </div>
    </div>
  );
}
