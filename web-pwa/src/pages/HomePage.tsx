import {
  ArrowLeftRight,
  Calendar,
  CheckCircle2,
  ChevronRight,
  Download,
  Newspaper,
  Radio,
  Settings,
  Shield,
  Trophy,
  Users,
  Volume2,
  VolumeX,
} from 'lucide-react';
import type { LiveSyncState, TabId, UserTeam } from '../types';
import { formatTndShort } from '../utils/format';

interface HomePageProps {
  team: UserTeam;
  remainingBudget: number;
  userTotalPoints: number;
  liveSync: LiveSyncState;
  isInstalled: boolean;
  isPrompting?: boolean;
  installSubtitle: string;
  musicEnabled: boolean;
  onToggleMusic: () => void;
  onInstall: () => void;
  onNavigate: (tab: TabId) => void;
  onOpenSettings: () => void;
}

const LEAGUE_CLUB_CODES = [
  'EST', 'CA', 'ESS', 'CSS', 'USMO', 'ST', 'CAB', 'OB',
  'USBG', 'ESZ', 'ESM', 'ASM', 'JSO', 'CSHL', 'ESHS', 'PSSE',
] as const;

export function HomePage({
  team,
  remainingBudget,
  userTotalPoints,
  liveSync,
  isInstalled,
  isPrompting = false,
  installSubtitle,
  musicEnabled,
  onToggleMusic,
  onInstall,
  onNavigate,
  onOpenSettings,
}: HomePageProps) {
  const base = import.meta.env.BASE_URL;

  return (
    <div style={{ display: 'flex', flexDirection: 'column', gap: 16 }}>
      {/* Broadcast Top Bar */}
      <header style={{ display: 'flex', justifyContent: 'space-between', alignItems: 'center', gap: 12 }}>
        <div style={{ display: 'flex', alignItems: 'center', gap: 11, minWidth: 0 }}>
          <div
            style={{
              width: 44,
              height: 44,
              borderRadius: 13,
              background: 'linear-gradient(180deg, rgba(17,34,62,0.95), rgba(6,14,28,0.98))',
              border: '1px solid rgba(242,201,76,0.5)',
              display: 'flex',
              alignItems: 'center',
              justifyContent: 'center',
              flexShrink: 0,
              boxShadow: 'inset 0 1px 0 rgba(255,255,255,0.14), 0 4px 12px rgba(0,0,0,0.4)',
            }}
          >
            <img
              src={`${base}logos/ligue1_logo.png`}
              alt="Ligue 1"
              style={{ width: 32, height: 34, objectFit: 'contain' }}
            />
          </div>
          <div style={{ minWidth: 0 }}>
            <div className="font-display" style={{ fontWeight: 900, fontSize: '1.42rem', lineHeight: 1, letterSpacing: '0.04em' }}>
              FANTASY <span style={{ color: 'var(--gold)' }}>LIGUE 1</span>
            </div>
            <div style={{ fontSize: '0.72rem', color: 'var(--text-muted)', marginTop: 3, whiteSpace: 'nowrap', overflow: 'hidden', textOverflow: 'ellipsis' }}>
              Tunisie • 2026–2027 • 16 clubs • 477 joueurs
            </div>
          </div>
        </div>
        <div style={{ display: 'flex', alignItems: 'center', gap: 8, flexShrink: 0 }}>
          <button
            className="icon-btn"
            onClick={onToggleMusic}
            aria-label={musicEnabled ? 'Désactiver la musique' : 'Activer la musique'}
            title={musicEnabled ? 'Musique : ON' : 'Musique : OFF'}
            style={{ color: musicEnabled ? 'var(--gold)' : 'var(--text-muted)' }}
          >
            {musicEnabled ? <Volume2 size={20} /> : <VolumeX size={20} />}
          </button>
          <button className="icon-btn" onClick={onOpenSettings} aria-label="Paramètres audio">
            <Settings size={20} />
          </button>
        </div>
      </header>

      {/* Illuminated Night Stadium Hero (Strictly 2D) */}
      <section className="hero-banner">
        <img
          src={`${base}images/hero_stadium.jpg`}
          alt=""
          className="hero-bg-img"
          aria-hidden="true"
        />
        <div className="hero-scrim" />
        <div className="hero-content">
          <div
            style={{
              display: 'inline-flex',
              alignItems: 'center',
              gap: 7,
              marginBottom: 14,
              padding: '5px 14px',
              borderRadius: 999,
              background: 'rgba(5,12,25,0.78)',
              border: '1px solid rgba(242,201,76,0.48)',
              fontSize: '0.68rem',
              fontWeight: 800,
              color: 'var(--gold-soft)',
              letterSpacing: '0.09em',
            }}
          >
            <span
              style={{
                width: 6,
                height: 6,
                borderRadius: '50%',
                background: 'var(--gold)',
                boxShadow: '0 0 8px rgba(242,201,76,0.85)',
              }}
            />
            SAISON OFFICIELLE 2026–2027
          </div>

          <div style={{ display: 'flex', justifyContent: 'center', marginBottom: 12 }}>
            <img
              src={`${base}logos/ligue1_logo.png`}
              alt="Logo officiel Ligue 1 Tunisie"
              className="logo-float"
              style={{ width: 152, height: 'auto', maxHeight: 176, objectFit: 'contain' }}
            />
          </div>

          <div className="hero-gold-rule" style={{ marginBottom: 12 }} />

          <h1
            className="font-display"
            style={{
              fontSize: '2.35rem',
              fontWeight: 900,
              lineHeight: 0.98,
              marginBottom: 6,
              letterSpacing: '0.04em',
              textShadow: '0 4px 20px rgba(0,0,0,0.72)',
            }}
          >
            FANTASY LIGUE <span style={{ color: 'var(--gold)' }}>TUNISIENNE</span>
          </h1>
          <p style={{ fontSize: '0.86rem', color: 'var(--text-muted)', marginBottom: 18 }}>
            <strong style={{ color: '#fff' }}>{team.teamName}</strong> • Formation{' '}
            <span
              style={{
                color: 'var(--gold-soft)',
                fontWeight: 800,
                padding: '1px 7px',
                borderRadius: 6,
                background: 'rgba(242,201,76,0.14)',
                border: '1px solid rgba(242,201,76,0.34)',
              }}
            >
              {team.formation}
            </span>
          </p>

          {/* Broadcast KPI Bar */}
          <div style={{ display: 'grid', gridTemplateColumns: 'repeat(3, 1fr)', gap: 10 }}>
            <div className="stat-tile">
              <div style={{ fontSize: '0.64rem', color: 'var(--text-subtle)', textTransform: 'uppercase', letterSpacing: '0.07em', fontWeight: 700 }}>
                Points
              </div>
              <div className="font-display" style={{ fontSize: '1.8rem', fontWeight: 900, color: 'var(--gold)', lineHeight: 1.08 }}>
                {userTotalPoints}
              </div>
            </div>
            <div className="stat-tile">
              <div style={{ fontSize: '0.64rem', color: 'var(--text-subtle)', textTransform: 'uppercase', letterSpacing: '0.07em', fontWeight: 700 }}>
                Banque
              </div>
              <div className="font-display" style={{ fontSize: '1.45rem', fontWeight: 900, color: 'var(--success)', lineHeight: 1.28 }}>
                {formatTndShort(remainingBudget)}
              </div>
            </div>
            <div className="stat-tile">
              <div style={{ fontSize: '0.64rem', color: 'var(--text-subtle)', textTransform: 'uppercase', letterSpacing: '0.07em', fontWeight: 700 }}>
                Transferts
              </div>
              <div className="font-display" style={{ fontSize: '1.8rem', fontWeight: 900, color: '#fff', lineHeight: 1.08 }}>
                {team.freeTransfersRemaining}
              </div>
            </div>
          </div>
        </div>
      </section>

      {/* Prominent INSTALL APP Banner (adapts when already installed) */}
      <div
        className={isInstalled ? 'card' : 'card card-gold'}
        style={{
          borderColor: isInstalled ? 'rgba(45,212,127,0.45)' : undefined,
          background: isInstalled
            ? 'linear-gradient(110deg, rgba(11,34,28,0.86) 0%, rgba(9,21,41,0.92) 100%)'
            : undefined,
          boxShadow: isInstalled ? 'var(--shadow-sm)' : 'var(--shadow-gold), var(--shadow-md)',
          display: 'flex',
          alignItems: 'center',
          justifyContent: 'space-between',
          flexWrap: 'wrap',
          gap: 12,
        }}
      >
        <div style={{ display: 'flex', alignItems: 'center', gap: 12, minWidth: 0, flex: '1 1 200px' }}>
          <img
            src={`${base}icons/icon-192.png`}
            alt="Fantasy Ligue Tunisienne"
            style={{
              width: 44,
              height: 44,
              borderRadius: 12,
              border: `1.5px solid ${isInstalled ? 'rgba(45,212,127,0.68)' : 'rgba(242,201,76,0.7)'}`,
              flexShrink: 0,
            }}
          />
          <div style={{ minWidth: 0 }}>
            <div
              className="font-display"
              style={{
                fontWeight: 900,
                fontSize: '1.18rem',
                letterSpacing: '0.04em',
                color: isInstalled ? 'var(--success)' : 'var(--gold-soft)',
                lineHeight: 1.05,
              }}
            >
              FANTASY LIGUE TUNISIENNE
            </div>
            <div style={{ color: 'var(--text-muted)', fontSize: '0.74rem', marginTop: 2 }}>
              {installSubtitle}
            </div>
          </div>
        </div>
        {isInstalled ? (
          <div
            role="status"
            aria-label="Application déjà installée"
            style={{
              display: 'inline-flex',
              alignItems: 'center',
              gap: 7,
              minHeight: 42,
              padding: '8px 16px',
              borderRadius: 12,
              background: 'rgba(45,212,127,0.16)',
              border: '1px solid rgba(45,212,127,0.55)',
              color: 'var(--success)',
              fontWeight: 900,
              fontSize: '0.82rem',
              letterSpacing: '0.04em',
            }}
          >
            <CheckCircle2 size={17} /> APP INSTALLÉE
          </div>
        ) : (
          <button
            className="btn btn-gold"
            onClick={onInstall}
            disabled={isPrompting}
            style={{ minHeight: 46, padding: '10px 18px', fontWeight: 900, letterSpacing: '0.04em' }}
          >
            <Download size={18} /> {isPrompting ? 'OUVERTURE…' : 'INSTALL APP'}
          </button>
        )}
      </div>

      {/* Live Matchday Broadcast Strip */}
      <button
        className="card card-interactive"
        onClick={() => onNavigate('matchweeks')}
        style={{
          display: 'flex',
          alignItems: 'center',
          justifyContent: 'space-between',
          gap: 12,
          borderColor: liveSync.liveMatchesCount > 0 ? 'rgba(255,91,98,0.8)' : 'rgba(132,168,219,0.28)',
          boxShadow: liveSync.liveMatchesCount > 0 ? 'var(--shadow-crimson), var(--shadow-sm)' : undefined,
        }}
      >
        <div style={{ display: 'flex', alignItems: 'center', gap: 12, minWidth: 0 }}>
          <div
            className="icon-medallion"
            style={{
              background:
                liveSync.liveMatchesCount > 0
                  ? 'linear-gradient(135deg, rgba(255,91,98,0.34), rgba(180,28,38,0.42))'
                  : 'linear-gradient(135deg, rgba(242,201,76,0.28), rgba(190,143,31,0.22))',
              border: `1px solid ${liveSync.liveMatchesCount > 0 ? 'rgba(255,91,98,0.65)' : 'rgba(242,201,76,0.48)'}`,
            }}
          >
            <Radio size={20} color={liveSync.liveMatchesCount > 0 ? 'var(--error)' : 'var(--gold)'} />
          </div>
          <div style={{ minWidth: 0 }}>
            <div style={{ fontWeight: 800, fontSize: '0.95rem' }}>
              {liveSync.liveMatchesCount > 0
                ? `${liveSync.liveMatchesCount} match(s) EN DIRECT`
                : 'Suivi LIVE & 30 journées'}
            </div>
            <div style={{ fontSize: '0.74rem', color: 'var(--text-muted)', overflow: 'hidden', textOverflow: 'ellipsis', whiteSpace: 'nowrap' }}>
              {liveSync.messageFr}
            </div>
          </div>
        </div>
        <span
          className="status-pill"
          style={{
            color: liveSync.liveMatchesCount > 0 ? 'var(--error)' : 'var(--gold)',
          }}
        >
          {liveSync.liveMatchesCount > 0 && <span className="pulse-dot" />}
          {liveSync.liveMatchesCount > 0 ? 'LIVE' : 'OUVRIR'}
        </span>
      </button>

      {/* Section Header */}
      <div style={{ display: 'flex', justifyContent: 'space-between', alignItems: 'center', padding: '0 2px' }}>
        <span className="section-eyebrow">Accès rapide</span>
        <span style={{ fontSize: '0.72rem', color: 'var(--text-subtle)', fontWeight: 600 }}>16 clubs officiels</span>
      </div>

      {/* Broadcast Quick Actions Grid */}
      <div className="grid-actions">
        <button className="card card-interactive card-gold" onClick={() => onNavigate('team')}>
          <div style={{ display: 'flex', justifyContent: 'space-between', alignItems: 'flex-start' }}>
            <div
              className="icon-medallion"
              style={{ background: 'linear-gradient(135deg, rgba(242,201,76,0.32), rgba(190,143,31,0.22))', border: '1px solid rgba(242,201,76,0.52)' }}
            >
              <Shield size={21} color="var(--gold-soft)" />
            </div>
            <ChevronRight size={17} color="var(--gold)" />
          </div>
          <div style={{ fontWeight: 800, fontSize: '0.96rem', marginTop: 12 }}>Mon Équipe</div>
          <div style={{ fontSize: '0.73rem', color: 'var(--text-muted)', marginTop: 2 }}>15 joueurs • Terrain 2D</div>
        </button>

        <button className="card card-interactive" onClick={() => onNavigate('players')}>
          <div style={{ display: 'flex', justifyContent: 'space-between', alignItems: 'flex-start' }}>
            <div
              className="icon-medallion"
              style={{ background: 'linear-gradient(135deg, rgba(45,212,127,0.28), rgba(16,120,70,0.24))', border: '1px solid rgba(45,212,127,0.46)' }}
            >
              <Users size={21} color="var(--success)" />
            </div>
            <ChevronRight size={17} color="var(--text-subtle)" />
          </div>
          <div style={{ fontWeight: 800, fontSize: '0.96rem', marginTop: 12 }}>477 Joueurs</div>
          <div style={{ fontSize: '0.73rem', color: 'var(--text-muted)', marginTop: 2 }}>16 clubs officiels</div>
        </button>

        <button className="card card-interactive" onClick={() => onNavigate('transfers')}>
          <div style={{ display: 'flex', justifyContent: 'space-between', alignItems: 'flex-start' }}>
            <div
              className="icon-medallion"
              style={{ background: 'linear-gradient(135deg, rgba(79,176,255,0.28), rgba(28,88,160,0.28))', border: '1px solid rgba(79,176,255,0.48)' }}
            >
              <ArrowLeftRight size={21} color="var(--blue-accent)" />
            </div>
            <ChevronRight size={17} color="var(--text-subtle)" />
          </div>
          <div style={{ fontWeight: 800, fontSize: '0.96rem', marginTop: 12 }}>Transferts</div>
          <div style={{ fontSize: '0.73rem', color: 'var(--text-muted)', marginTop: 2 }}>Budget 100M TND</div>
        </button>

        <button className="card card-interactive" onClick={() => onNavigate('friends')}>
          <div style={{ display: 'flex', justifyContent: 'space-between', alignItems: 'flex-start' }}>
            <div
              className="icon-medallion"
              style={{ background: 'linear-gradient(135deg, rgba(245,170,60,0.28), rgba(180,104,22,0.24))', border: '1px solid rgba(245,170,60,0.48)' }}
            >
              <Trophy size={21} color="var(--warning)" />
            </div>
            <ChevronRight size={17} color="var(--text-subtle)" />
          </div>
          <div style={{ fontWeight: 800, fontSize: '0.96rem', marginTop: 12 }}>Ligues</div>
          <div style={{ fontSize: '0.73rem', color: 'var(--text-muted)', marginTop: 2 }}>Privées & amis</div>
        </button>
      </div>

      {/* Editorial News Banner */}
      <button
        className="card card-interactive card-gold"
        onClick={() => onNavigate('news')}
        style={{
          display: 'flex',
          alignItems: 'center',
          justifyContent: 'space-between',
          gap: 12,
        }}
      >
        <div style={{ display: 'flex', alignItems: 'center', gap: 12, minWidth: 0 }}>
          <div
            className="icon-medallion"
            style={{
              background: 'rgba(242,201,76,0.2)',
              border: '1px solid rgba(242,201,76,0.52)',
            }}
          >
            <Newspaper size={20} color="var(--gold)" />
          </div>
          <div style={{ minWidth: 0 }}>
            <div style={{ display: 'flex', alignItems: 'center', gap: 7 }}>
              <span style={{ fontWeight: 800, fontSize: '0.95rem' }}>ACTUALITÉS LIGUE 1</span>
              <span
                style={{
                  fontSize: '0.58rem',
                  fontWeight: 900,
                  padding: '2px 6px',
                  borderRadius: 999,
                  background: 'rgba(224,40,53,0.22)',
                  border: '1px solid rgba(224,40,53,0.65)',
                  color: '#ff9ea5',
                  letterSpacing: '0.06em',
                }}
              >
                VÉRIFIÉ
              </span>
            </div>
            <div
              style={{
                fontSize: '0.74rem',
                color: 'var(--text-muted)',
                overflow: 'hidden',
                textOverflow: 'ellipsis',
                whiteSpace: 'nowrap',
                marginTop: 2,
              }}
            >
              Transferts, blessures, clubs &amp; Breaking News vérifiés
            </div>
          </div>
        </div>
        <ChevronRight size={19} color="var(--gold)" />
      </button>

      {/* 16 Official Clubs Showcase Ribbon */}
      <section className="card" style={{ padding: '12px 12px 10px' }}>
        <div style={{ display: 'flex', justifyContent: 'space-between', alignItems: 'center', marginBottom: 8, padding: '0 2px' }}>
          <span className="section-eyebrow" style={{ fontSize: '0.84rem' }}>Les 16 clubs</span>
          <button
            onClick={() => onNavigate('players')}
            style={{
              background: 'transparent',
              border: 'none',
              color: 'var(--gold-soft)',
              fontSize: '0.72rem',
              fontWeight: 700,
              cursor: 'pointer',
              display: 'inline-flex',
              alignItems: 'center',
              gap: 3,
            }}
          >
            Voir les effectifs <ChevronRight size={14} />
          </button>
        </div>
        <div className="club-ribbon" aria-label="Les 16 clubs de Ligue 1 Tunisie">
          {LEAGUE_CLUB_CODES.map((code) => (
            <button
              key={code}
              className="club-ribbon-item"
              onClick={() => onNavigate('players')}
              aria-label={`Voir les joueurs ${code}`}
            >
              <span className="club-crest" style={{ width: 34, height: 34, padding: 3 }}>
                <img
                  src={`${base}logos/ic_club_${code.toLowerCase()}.png`}
                  alt={code}
                  style={{ width: '100%', height: '100%', objectFit: 'contain' }}
                  loading="lazy"
                />
              </span>
              <span className="font-display" style={{ fontSize: '0.7rem', fontWeight: 800, color: 'var(--text-muted)', letterSpacing: '0.04em' }}>
                {code}
              </span>
            </button>
          ))}
        </div>
      </section>

      <button
        className="btn btn-gold"
        style={{ width: '100%', minHeight: 52, justifyContent: 'space-between', padding: '12px 20px', fontSize: '0.94rem' }}
        onClick={() => onNavigate('matchweeks')}
      >
        <span style={{ display: 'inline-flex', alignItems: 'center', gap: 9 }}>
          <Calendar size={19} /> Calendrier, Résultats & Classement L1
        </span>
        <ChevronRight size={19} />
      </button>
    </div>
  );
}
