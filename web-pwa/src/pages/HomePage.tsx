import {
  ArrowLeftRight,
  Calendar,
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
  installSubtitle: string;
  musicEnabled: boolean;
  onToggleMusic: () => void;
  onInstall: () => void;
  onNavigate: (tab: TabId) => void;
  onOpenSettings: () => void;
}

export function HomePage({
  team,
  remainingBudget,
  userTotalPoints,
  liveSync,
  isInstalled,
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
      {/* Top Bar */}
      <div style={{ display: 'flex', justifyContent: 'space-between', alignItems: 'center', gap: 12 }}>
        <div style={{ display: 'flex', alignItems: 'center', gap: 10 }}>
          <img
            src={`${base}logos/ligue1_logo.png`}
            alt="Ligue 1"
            style={{ width: 34, height: 42, objectFit: 'contain', filter: 'drop-shadow(0 4px 10px rgba(0,0,0,0.4))' }}
          />
          <div>
            <div className="font-display" style={{ fontWeight: 900, fontSize: '1.35rem', lineHeight: 1, letterSpacing: '0.04em' }}>
              FANTASY <span style={{ color: 'var(--gold)' }}>LIGUE 1</span>
            </div>
            <div style={{ fontSize: '0.73rem', color: 'var(--text-muted)', marginTop: 2 }}>
              Tunisie • 2026–2027 • 16 clubs • 433 joueurs
            </div>
          </div>
        </div>
        <div style={{ display: 'flex', alignItems: 'center', gap: 8 }}>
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
      </div>

      {/* Floodlit Stadium Hero */}
      <section className="hero-banner">
        <img
          src={`${base}images/hero_stadium.jpg`}
          alt=""
          className="hero-bg-img"
          aria-hidden="true"
        />
        <div className="hero-scrim" />
        <div className="hero-content">
          <div style={{ display: 'inline-flex', alignItems: 'center', gap: 6, marginBottom: 12, padding: '4px 12px', borderRadius: 999, background: 'rgba(8,18,36,0.7)', border: '1px solid rgba(240,194,75,0.4)', fontSize: '0.7rem', fontWeight: 800, color: 'var(--gold-soft)', letterSpacing: '0.06em' }}>
            ★ SAISON OFFICIELLE 2026–2027 ★
          </div>

          <div style={{ display: 'flex', justifyContent: 'center', marginBottom: 14 }}>
            <img
              src={`${base}logos/ligue1_logo.png`}
              alt="Logo officiel Ligue 1 Tunisie"
              className="logo-float"
              style={{ width: 158, height: 'auto' }}
            />
          </div>

          <h1 className="font-display" style={{ fontSize: '2.15rem', fontWeight: 900, lineHeight: 1.02, marginBottom: 6, textShadow: '0 4px 18px rgba(0,0,0,0.6)' }}>
            FANTASY LIGUE <span style={{ color: 'var(--gold)' }}>TUNISIENNE</span>
          </h1>
          <p style={{ fontSize: '0.86rem', color: 'var(--text-muted)', marginBottom: 18 }}>
            {team.teamName} • Formation <strong style={{ color: '#fff' }}>{team.formation}</strong>
          </p>

          <div style={{ display: 'grid', gridTemplateColumns: 'repeat(3, 1fr)', gap: 10 }}>
            <div className="stat-tile">
              <div style={{ fontSize: '0.67rem', color: 'var(--text-muted)', textTransform: 'uppercase', letterSpacing: '0.05em' }}>Points</div>
              <div className="font-display" style={{ fontSize: '1.65rem', fontWeight: 900, color: 'var(--gold)', lineHeight: 1.1 }}>
                {userTotalPoints}
              </div>
            </div>
            <div className="stat-tile">
              <div style={{ fontSize: '0.67rem', color: 'var(--text-muted)', textTransform: 'uppercase', letterSpacing: '0.05em' }}>Banque</div>
              <div className="font-display" style={{ fontSize: '1.35rem', fontWeight: 900, color: 'var(--success)', lineHeight: 1.3 }}>
                {formatTndShort(remainingBudget)}
              </div>
            </div>
            <div className="stat-tile">
              <div style={{ fontSize: '0.67rem', color: 'var(--text-muted)', textTransform: 'uppercase', letterSpacing: '0.05em' }}>Transferts</div>
              <div className="font-display" style={{ fontSize: '1.65rem', fontWeight: 900, color: '#fff', lineHeight: 1.1 }}>
                {team.freeTransfersRemaining}
              </div>
            </div>
          </div>
        </div>
      </section>

      {/* Prominent INSTALL APP Banner (hidden when already installed) */}
      {!isInstalled && (
        <div
          className="card"
          style={{
            borderColor: 'var(--gold)',
            background:
              'linear-gradient(105deg, rgba(240,194,75,0.22) 0%, rgba(28,53,94,0.95) 55%, rgba(16,31,57,0.98) 100%)',
            boxShadow: 'var(--shadow-gold), var(--shadow-md)',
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
                border: '1.5px solid rgba(240,194,75,0.7)',
                flexShrink: 0,
              }}
            />
            <div style={{ minWidth: 0 }}>
              <div
                className="font-display"
                style={{ fontWeight: 900, fontSize: '1.15rem', letterSpacing: '0.04em', color: 'var(--gold-soft)', lineHeight: 1.05 }}
              >
                FANTASY LIGUE TUNISIENNE
              </div>
              <div style={{ color: 'var(--text-muted)', fontSize: '0.74rem', marginTop: 2 }}>
                {installSubtitle}
              </div>
            </div>
          </div>
          <button
            className="btn btn-gold"
            onClick={onInstall}
            style={{ minHeight: 46, padding: '10px 18px', fontWeight: 900, letterSpacing: '0.04em' }}
          >
            <Download size={18} /> INSTALL APP
          </button>
        </div>
      )}

      {/* Live Status Strip */}
      <button
        className="card card-interactive"
        onClick={() => onNavigate('matchweeks')}
        style={{
          display: 'flex',
          alignItems: 'center',
          justifyContent: 'space-between',
          gap: 12,
          borderColor: liveSync.liveMatchesCount > 0 ? 'rgba(255,91,98,0.75)' : undefined,
        }}
      >
        <div style={{ display: 'flex', alignItems: 'center', gap: 12, minWidth: 0 }}>
          <div
            className="icon-medallion"
            style={{
              background:
                liveSync.liveMatchesCount > 0
                  ? 'linear-gradient(135deg, rgba(255,91,98,0.32), rgba(180,28,38,0.4))'
                  : 'linear-gradient(135deg, rgba(240,194,75,0.25), rgba(199,149,34,0.22))',
              border: `1px solid ${liveSync.liveMatchesCount > 0 ? 'rgba(255,91,98,0.6)' : 'rgba(240,194,75,0.45)'}`,
            }}
          >
            <Radio size={20} color={liveSync.liveMatchesCount > 0 ? 'var(--error)' : 'var(--gold)'} />
          </div>
          <div style={{ minWidth: 0 }}>
            <div style={{ fontWeight: 800, fontSize: '0.94rem' }}>
              {liveSync.liveMatchesCount > 0
                ? `${liveSync.liveMatchesCount} match(s) EN DIRECT`
                : 'Suivi LIVE & 30 journées'}
            </div>
            <div style={{ fontSize: '0.75rem', color: 'var(--text-muted)', overflow: 'hidden', textOverflow: 'ellipsis', whiteSpace: 'nowrap' }}>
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

      {/* Gaming Quick Actions */}
      <div className="grid-actions">
        <button className="card card-interactive" onClick={() => onNavigate('team')}>
          <div
            className="icon-medallion"
            style={{ background: 'linear-gradient(135deg, rgba(240,194,75,0.28), rgba(199,149,34,0.18))', border: '1px solid rgba(240,194,75,0.45)' }}
          >
            <Shield size={21} color="var(--gold)" />
          </div>
          <div style={{ fontWeight: 800, fontSize: '0.94rem', marginTop: 10 }}>Mon Équipe</div>
          <div style={{ fontSize: '0.73rem', color: 'var(--text-muted)', marginTop: 2 }}>15 joueurs • Terrain</div>
        </button>

        <button className="card card-interactive" onClick={() => onNavigate('players')}>
          <div
            className="icon-medallion"
            style={{ background: 'linear-gradient(135deg, rgba(45,212,127,0.26), rgba(16,120,70,0.22))', border: '1px solid rgba(45,212,127,0.42)' }}
          >
            <Users size={21} color="var(--success)" />
          </div>
          <div style={{ fontWeight: 800, fontSize: '0.94rem', marginTop: 10 }}>433 Joueurs</div>
          <div style={{ fontSize: '0.73rem', color: 'var(--text-muted)', marginTop: 2 }}>16 clubs officiels</div>
        </button>

        <button className="card card-interactive" onClick={() => onNavigate('transfers')}>
          <div
            className="icon-medallion"
            style={{ background: 'linear-gradient(135deg, rgba(74,168,255,0.26), rgba(28,88,160,0.26))', border: '1px solid rgba(74,168,255,0.45)' }}
          >
            <ArrowLeftRight size={21} color="var(--blue-accent)" />
          </div>
          <div style={{ fontWeight: 800, fontSize: '0.94rem', marginTop: 10 }}>Transferts</div>
          <div style={{ fontSize: '0.73rem', color: 'var(--text-muted)', marginTop: 2 }}>Budget 100M TND</div>
        </button>

        <button className="card card-interactive" onClick={() => onNavigate('friends')}>
          <div
            className="icon-medallion"
            style={{ background: 'linear-gradient(135deg, rgba(245,170,60,0.26), rgba(180,104,22,0.22))', border: '1px solid rgba(245,170,60,0.45)' }}
          >
            <Trophy size={21} color="var(--warning)" />
          </div>
          <div style={{ fontWeight: 800, fontSize: '0.94rem', marginTop: 10 }}>Ligues</div>
          <div style={{ fontSize: '0.73rem', color: 'var(--text-muted)', marginTop: 2 }}>Privées & amis</div>
        </button>
      </div>

      <button
        className="card card-interactive"
        onClick={() => onNavigate('news')}
        style={{
          display: 'flex',
          alignItems: 'center',
          justifyContent: 'space-between',
          gap: 12,
          borderColor: 'rgba(240,194,75,0.52)',
          background:
            'linear-gradient(100deg, rgba(41,73,120,0.88) 0%, rgba(18,35,64,0.95) 100%)',
        }}
      >
        <div style={{ display: 'flex', alignItems: 'center', gap: 12, minWidth: 0 }}>
          <div
            className="icon-medallion"
            style={{
              background: 'rgba(240,194,75,0.2)',
              border: '1px solid rgba(240,194,75,0.5)',
            }}
          >
            <Newspaper size={20} color="var(--gold)" />
          </div>
          <div style={{ minWidth: 0 }}>
            <div style={{ fontWeight: 800, fontSize: '0.94rem' }}>ACTUALITÉS LIGUE 1</div>
            <div
              style={{
                fontSize: '0.74rem',
                color: 'var(--text-muted)',
                overflow: 'hidden',
                textOverflow: 'ellipsis',
                whiteSpace: 'nowrap',
              }}
            >
              Transferts, blessures, clubs &amp; Breaking News vérifiés
            </div>
          </div>
        </div>
        <ChevronRight size={19} color="var(--gold)" />
      </button>

      <button
        className="btn btn-gold"
        style={{ width: '100%', minHeight: 50, justifyContent: 'space-between', padding: '12px 18px' }}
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
