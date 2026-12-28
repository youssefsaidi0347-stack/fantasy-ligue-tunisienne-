import {
  ArrowLeftRight,
  Calendar,
  Download,
  Settings,
  Shield,
  Trophy,
  Users,
  Radio,
} from 'lucide-react';
import type { LiveSyncState, TabId, UserTeam } from '../types';
import { formatTndShort } from '../utils/format';

interface HomePageProps {
  team: UserTeam;
  remainingBudget: number;
  userTotalPoints: number;
  liveSync: LiveSyncState;
  canInstall: boolean;
  onInstall: () => void;
  onNavigate: (tab: TabId) => void;
  onOpenSettings: () => void;
}

export function HomePage({
  team,
  remainingBudget,
  userTotalPoints,
  liveSync,
  canInstall,
  onInstall,
  onNavigate,
  onOpenSettings,
}: HomePageProps) {
  return (
    <div style={{ display: 'flex', flexDirection: 'column', gap: 14 }}>
      {/* Top Bar */}
      <div style={{ display: 'flex', justifyContent: 'space-between', alignItems: 'center' }}>
        <div style={{ display: 'flex', alignItems: 'center', gap: 10 }}>
          <img
            src="/logos/ligue1_logo.png"
            alt="Ligue 1"
            style={{ width: 34, height: 42, objectFit: 'contain' }}
          />
          <div>
            <div style={{ fontWeight: 900, fontSize: '1.05rem', letterSpacing: 0.3 }}>
              FANTASY <span style={{ color: 'var(--gold)' }}>LIGUE 1</span>
            </div>
            <div style={{ fontSize: '0.72rem', color: 'var(--text-muted)' }}>
              Saison 2026–2027 • 16 clubs • 433 joueurs
            </div>
          </div>
        </div>
        <button className="icon-btn" onClick={onOpenSettings} aria-label="Paramètres audio">
          <Settings size={20} />
        </button>
      </div>

      {/* Hero with official red LIGUE 1 logo */}
      <div
        className="card"
        style={{
          background:
            'radial-gradient(circle at top, rgba(229,185,76,0.16), transparent 60%), linear-gradient(180deg, #172B4D 0%, #101F39 100%)',
          border: '1px solid rgba(229,185,76,0.5)',
          textAlign: 'center',
          padding: '22px 16px',
        }}
      >
        <div style={{ display: 'flex', justifyContent: 'center', marginBottom: 12 }}>
          <img
            src="/logos/ligue1_logo.png"
            alt="Logo officiel Ligue 1 Tunisie"
            style={{
              width: 146,
              height: 'auto',
              filter: 'drop-shadow(0 12px 24px rgba(0,0,0,0.45))',
            }}
          />
        </div>
        <h1 style={{ fontSize: '1.35rem', fontWeight: 900, marginBottom: 4 }}>
          Fantasy Ligue Tunisienne
        </h1>
        <p style={{ fontSize: '0.82rem', color: 'var(--text-muted)', marginBottom: 14 }}>
          {team.teamName} • Formation {team.formation}
        </p>

        <div style={{ display: 'grid', gridTemplateColumns: 'repeat(3, 1fr)', gap: 8 }}>
          <div className="card-elevated" style={{ padding: 10 }}>
            <div style={{ fontSize: '0.68rem', color: 'var(--text-muted)' }}>Points</div>
            <div style={{ fontSize: '1.15rem', fontWeight: 900, color: 'var(--gold)' }}>
              {userTotalPoints}
            </div>
          </div>
          <div className="card-elevated" style={{ padding: 10 }}>
            <div style={{ fontSize: '0.68rem', color: 'var(--text-muted)' }}>Banque</div>
            <div style={{ fontSize: '0.95rem', fontWeight: 900, color: 'var(--success)' }}>
              {formatTndShort(remainingBudget)}
            </div>
          </div>
          <div className="card-elevated" style={{ padding: 10 }}>
            <div style={{ fontSize: '0.68rem', color: 'var(--text-muted)' }}>Transferts</div>
            <div style={{ fontSize: '1.15rem', fontWeight: 900 }}>{team.freeTransfersRemaining}</div>
          </div>
        </div>
      </div>

      {/* Install PWA Prompt Card when available */}
      {canInstall && (
        <div
          className="card"
          style={{
            borderColor: 'var(--gold)',
            background: 'linear-gradient(90deg, rgba(229,185,76,0.16), rgba(41,70,109,0.9))',
            display: 'flex',
            alignItems: 'center',
            justifyContent: 'space-between',
            gap: 12,
          }}
        >
          <div style={{ fontSize: '0.82rem' }}>
            <div style={{ fontWeight: 800, color: 'var(--gold)' }}>Installer sur Android</div>
            <div style={{ color: 'var(--text-muted)' }}>
              Ajoutez l'application sur votre écran d'accueil.
            </div>
          </div>
          <button className="btn btn-gold" onClick={onInstall}>
            <Download size={16} /> Installer
          </button>
        </div>
      )}

      {/* Live Status Strip */}
      <button
        className="card"
        onClick={() => onNavigate('matchweeks')}
        style={{
          display: 'flex',
          alignItems: 'center',
          justifyContent: 'space-between',
          cursor: 'pointer',
          textAlign: 'left',
          borderColor: liveSync.liveMatchesCount > 0 ? 'var(--error)' : 'var(--border-subtle)',
        }}
      >
        <div style={{ display: 'flex', alignItems: 'center', gap: 10 }}>
          <Radio
            size={20}
            color={liveSync.liveMatchesCount > 0 ? 'var(--error)' : 'var(--gold)'}
          />
          <div>
            <div style={{ fontWeight: 800, fontSize: '0.88rem' }}>
              {liveSync.liveMatchesCount > 0
                ? `${liveSync.liveMatchesCount} match(s) EN DIRECT`
                : 'Suivi LIVE & 30 journées'}
            </div>
            <div style={{ fontSize: '0.74rem', color: 'var(--text-muted)' }}>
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
          {liveSync.liveMatchesCount > 0 ? 'LIVE' : 'VOIR'}
        </span>
      </button>

      {/* Quick Actions Grid */}
      <div style={{ display: 'grid', gridTemplateColumns: '1fr 1fr', gap: 10 }}>
        <button className="card" onClick={() => onNavigate('team')} style={{ textAlign: 'left', cursor: 'pointer' }}>
          <Shield size={22} color="var(--gold)" />
          <div style={{ fontWeight: 800, marginTop: 8 }}>Mon Équipe</div>
          <div style={{ fontSize: '0.75rem', color: 'var(--text-muted)' }}>15 joueurs • Terrain & Capitaine</div>
        </button>
        <button className="card" onClick={() => onNavigate('players')} style={{ textAlign: 'left', cursor: 'pointer' }}>
          <Users size={22} color="var(--success)" />
          <div style={{ fontWeight: 800, marginTop: 8 }}>433 Joueurs</div>
          <div style={{ fontSize: '0.75rem', color: 'var(--text-muted)' }}>16 clubs officiels & prix TND</div>
        </button>
        <button className="card" onClick={() => onNavigate('transfers')} style={{ textAlign: 'left', cursor: 'pointer' }}>
          <ArrowLeftRight size={22} color="#4CA5F5" />
          <div style={{ fontWeight: 800, marginTop: 8 }}>Transferts</div>
          <div style={{ fontSize: '0.75rem', color: 'var(--text-muted)' }}>Budget 100M TND</div>
        </button>
        <button className="card" onClick={() => onNavigate('friends')} style={{ textAlign: 'left', cursor: 'pointer' }}>
          <Trophy size={22} color="var(--warning)" />
          <div style={{ fontWeight: 800, marginTop: 8 }}>Ligues privées</div>
          <div style={{ fontSize: '0.75rem', color: 'var(--text-muted)' }}>Créer ou rejoindre avec un code</div>
        </button>
      </div>

      <button
        className="btn btn-royal"
        style={{ width: '100%' }}
        onClick={() => onNavigate('matchweeks')}
      >
        <Calendar size={18} /> Calendrier, Résultats & Classement L1
      </button>
    </div>
  );
}
