import { useState } from 'react';
import { DownloadCloud, RefreshCw, ShieldCheck } from 'lucide-react';
import {
  APP_VERSION,
  APP_VERSION_CODE,
  performSafePwaUpdate,
  type AppVersionConfig,
} from '../services/versionManager';

interface MandatoryUpdateScreenProps {
  config: AppVersionConfig;
  isChecking: boolean;
  onRecheck: () => void;
}

export function MandatoryUpdateScreen({
  config,
  isChecking,
  onRecheck,
}: MandatoryUpdateScreenProps) {
  const [updating, setUpdating] = useState(false);
  const base = import.meta.env.BASE_URL;

  const handleUpdate = async () => {
    if (updating) return;
    setUpdating(true);
    try {
      await performSafePwaUpdate(config);
    } catch {
      setUpdating(false);
    }
  };

  return (
    <div
      role="dialog"
      aria-modal="true"
      aria-label="Mise à jour obligatoire"
      style={{
        minHeight: '100dvh',
        display: 'flex',
        alignItems: 'center',
        justifyContent: 'center',
        padding: '24px 16px',
        background:
          'radial-gradient(circle at top, rgba(240,194,75,0.16), transparent 45%), linear-gradient(180deg, #0d1a31 0%, #172b4d 55%, #1d355b 100%)',
      }}
    >
      <div
        className="card"
        style={{
          width: '100%',
          maxWidth: 460,
          padding: 28,
          borderRadius: 24,
          border: '1.5px solid rgba(240,194,75,0.65)',
          background: 'rgba(16, 31, 57, 0.96)',
          boxShadow: '0 24px 60px rgba(0, 0, 0, 0.5)',
          textAlign: 'center',
        }}
      >
        <div
          style={{
            width: 82,
            height: 82,
            margin: '0 auto 16px',
            borderRadius: '50%',
            display: 'flex',
            alignItems: 'center',
            justifyContent: 'center',
            background: 'rgba(25, 48, 86, 0.9)',
            border: '2px solid var(--gold)',
            padding: 12,
          }}
        >
          <img
            src={`${base}logos/ligue1_logo.png`}
            alt="Fantasy Ligue Tunisienne"
            style={{ width: '100%', height: '100%', objectFit: 'contain' }}
          />
        </div>

        <div
          style={{
            display: 'inline-flex',
            alignItems: 'center',
            gap: 6,
            padding: '6px 14px',
            borderRadius: 999,
            background: 'rgba(240,194,75,0.16)',
            border: '1px solid rgba(240,194,75,0.55)',
            color: 'var(--gold)',
            fontSize: '0.74rem',
            fontWeight: 800,
            letterSpacing: '0.04em',
            marginBottom: 14,
          }}
        >
          <DownloadCloud size={15} />
          MISE À JOUR OBLIGATOIRE
        </div>

        <p
          style={{
            color: 'var(--text-white)',
            fontSize: '0.96rem',
            fontWeight: 600,
            lineHeight: 1.55,
            whiteSpace: 'pre-line',
            marginBottom: 18,
          }}
        >
          {config.message}
        </p>

        <div
          style={{
            display: 'grid',
            gridTemplateColumns: '1fr 1fr',
            gap: 10,
            marginBottom: 18,
          }}
        >
          <div className="card-elevated" style={{ padding: '10px 8px' }}>
            <div style={{ fontSize: '0.7rem', color: 'var(--text-muted)' }}>Version actuelle</div>
            <div style={{ fontWeight: 800, color: '#f0a93e', fontSize: '0.92rem' }}>
              v{APP_VERSION} ({APP_VERSION_CODE})
            </div>
          </div>
          <div
            className="card-elevated"
            style={{ padding: '10px 8px', borderColor: 'rgba(240,194,75,0.5)' }}
          >
            <div style={{ fontSize: '0.7rem', color: 'var(--text-muted)' }}>Version requise</div>
            <div style={{ fontWeight: 800, color: 'var(--success)', fontSize: '0.92rem' }}>
              v{config.minSupportedVersion} ({config.minSupportedVersionCode})
            </div>
          </div>
        </div>

        <button
          className="btn btn-gold"
          onClick={() => void handleUpdate()}
          disabled={updating}
          style={{
            width: '100%',
            minHeight: 58,
            fontSize: '0.95rem',
            fontWeight: 900,
            display: 'flex',
            alignItems: 'center',
            justifyContent: 'center',
            gap: 10,
            marginBottom: 10,
          }}
        >
          <DownloadCloud size={20} />
          {updating ? 'MISE À JOUR EN COURS…' : 'TAPEZ ICI POUR METTRE À JOUR'}
        </button>

        <button
          className="btn btn-ghost"
          onClick={onRecheck}
          disabled={isChecking || updating}
          style={{
            width: '100%',
            minHeight: 46,
            display: 'flex',
            alignItems: 'center',
            justifyContent: 'center',
            gap: 8,
            marginBottom: 14,
          }}
        >
          <RefreshCw size={16} />
          {isChecking ? 'Vérification…' : 'Vérifier à nouveau'}
        </button>

        <div
          style={{
            display: 'flex',
            alignItems: 'center',
            justifyContent: 'center',
            gap: 8,
            fontSize: '0.74rem',
            color: 'var(--text-muted)',
            lineHeight: 1.4,
          }}
        >
          <ShieldCheck size={16} color="var(--success)" style={{ flexShrink: 0 }} />
          <span>
            Votre compte, votre équipe, votre budget, vos points et vos transferts sont conservés
            en toute sécurité.
          </span>
        </div>
      </div>
    </div>
  );
}
