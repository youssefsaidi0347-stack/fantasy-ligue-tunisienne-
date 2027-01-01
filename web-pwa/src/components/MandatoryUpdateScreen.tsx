import { useEffect, useState } from 'react';
import { DownloadCloud, RefreshCw, ShieldCheck } from 'lucide-react';
import {
  APP_VERSION,
  APP_VERSION_CODE,
  DEFAULT_MANDATORY_UPDATE_MESSAGE,
  performSafePwaUpdate,
  refreshServiceWorkerCachesSafely,
  resolveOfficialUpdateUrl,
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
  const targetUrl = resolveOfficialUpdateUrl(config);

  // Proactively refresh stale Service Worker caches in background (NEVER clears user data)
  useEffect(() => {
    void refreshServiceWorkerCachesSafely();
  }, []);

  const handleUpdate = async () => {
    if (updating) return;
    setUpdating(true);
    try {
      await performSafePwaUpdate(config);
    } catch {
      window.location.assign(targetUrl);
      setUpdating(false);
    }
  };

  const displayMessage = (config.message || '').trim() || DEFAULT_MANDATORY_UPDATE_MESSAGE;

  return (
    <div
      role="dialog"
      aria-modal="true"
      aria-label="Mise à jour obligatoire"
      style={{
        position: 'relative',
        minHeight: '100dvh',
        display: 'flex',
        alignItems: 'center',
        justifyContent: 'center',
        padding: '24px 16px',
        overflow: 'hidden',
        background: '#050c19',
      }}
    >
      <img
        src={`${base}images/hero_stadium.jpg`}
        alt=""
        aria-hidden="true"
        style={{
          position: 'absolute',
          inset: 0,
          width: '100%',
          height: '100%',
          objectFit: 'cover',
          filter: 'saturate(1.14) brightness(0.36)',
        }}
      />
      <div
        aria-hidden="true"
        style={{
          position: 'absolute',
          inset: 0,
          background:
            'radial-gradient(ellipse 52% 38% at 15% 6%, rgba(168,210,255,0.24), transparent 62%), radial-gradient(ellipse 52% 38% at 85% 6%, rgba(253,230,158,0.22), transparent 62%), linear-gradient(180deg, rgba(5,12,25,0.5) 0%, rgba(5,12,25,0.96) 100%)',
        }}
      />
      <div
        className="card card-gold"
        style={{
          position: 'relative',
          zIndex: 1,
          width: '100%',
          maxWidth: 460,
          padding: 28,
          borderRadius: 26,
          border: '1.5px solid rgba(242,201,76,0.68)',
          background: 'linear-gradient(180deg, rgba(14,29,56,0.94) 0%, rgba(6,15,30,0.97) 100%)',
          boxShadow: 'inset 0 1px 0 rgba(255,255,255,0.18), 0 26px 64px rgba(0, 0, 0, 0.65)',
          textAlign: 'center',
        }}
      >
        <div
          className="logo-float"
          style={{
            width: 88,
            height: 88,
            margin: '0 auto 16px',
            borderRadius: '50%',
            display: 'flex',
            alignItems: 'center',
            justifyContent: 'center',
            background: 'radial-gradient(circle at 50% 35%, rgba(242,201,76,0.22), rgba(9,21,41,0.96) 72%)',
            border: '2px solid var(--gold)',
            boxShadow: '0 0 24px rgba(242,201,76,0.22)',
            padding: 12,
          }}
        >
          <img
            src={`${base}logos/ligue1_logo.png`}
            alt="Fantasy Ligue 1 Tunisienne"
            style={{ width: '100%', height: '100%', objectFit: 'contain' }}
          />
        </div>

        <h1
          style={{
            display: 'inline-flex',
            alignItems: 'center',
            gap: 6,
            padding: '7px 14px',
            borderRadius: 999,
            background: 'rgba(240,194,75,0.16)',
            border: '1px solid rgba(240,194,75,0.55)',
            color: 'var(--gold)',
            fontSize: '0.8rem',
            fontWeight: 900,
            letterSpacing: '0.04em',
            marginBottom: 14,
            marginTop: 0,
          }}
        >
          <DownloadCloud size={16} />
          MISE À JOUR OBLIGATOIRE
        </h1>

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
          {displayMessage}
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
          {updating ? 'OUVERTURE DE LA MISE À JOUR…' : 'TAPEZ ICI POUR METTRE À JOUR'}
        </button>

        <button
          className="btn btn-ghost"
          onClick={() => {
            void refreshServiceWorkerCachesSafely();
            onRecheck();
          }}
          disabled={isChecking || updating}
          style={{
            width: '100%',
            minHeight: 48,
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
            Votre compte Google, votre équipe, votre budget, vos points et vos transferts sont
            conservés en toute sécurité.
          </span>
        </div>
      </div>
    </div>
  );
}

interface VersionCheckGateScreenProps {
  errorMessage: string | null;
  isChecking: boolean;
  onRetry: () => void;
}

export function VersionCheckGateScreen({
  errorMessage,
  isChecking,
  onRetry,
}: VersionCheckGateScreenProps) {
  const base = import.meta.env.BASE_URL;
  return (
    <div
      role="status"
      aria-live="polite"
      aria-label="Vérification de version"
      style={{
        position: 'relative',
        minHeight: '100dvh',
        display: 'flex',
        alignItems: 'center',
        justifyContent: 'center',
        padding: '24px 16px',
        overflow: 'hidden',
        background: '#050c19',
      }}
    >
      <img
        src={`${base}images/hero_stadium.jpg`}
        alt=""
        aria-hidden="true"
        style={{
          position: 'absolute',
          inset: 0,
          width: '100%',
          height: '100%',
          objectFit: 'cover',
          filter: 'saturate(1.14) brightness(0.36)',
        }}
      />
      <div
        aria-hidden="true"
        style={{
          position: 'absolute',
          inset: 0,
          background:
            'radial-gradient(ellipse 52% 38% at 15% 6%, rgba(168,210,255,0.24), transparent 62%), radial-gradient(ellipse 52% 38% at 85% 6%, rgba(253,230,158,0.22), transparent 62%), linear-gradient(180deg, rgba(5,12,25,0.52) 0%, rgba(5,12,25,0.96) 100%)',
        }}
      />
      <div
        className="card card-gold"
        style={{
          position: 'relative',
          zIndex: 1,
          width: '100%',
          maxWidth: 420,
          padding: 28,
          borderRadius: 26,
          border: `1.5px solid ${errorMessage ? 'rgba(239,90,90,0.68)' : 'rgba(242,201,76,0.62)'}`,
          background: 'linear-gradient(180deg, rgba(14,29,56,0.94) 0%, rgba(6,15,30,0.97) 100%)',
          boxShadow: 'inset 0 1px 0 rgba(255,255,255,0.18), 0 26px 64px rgba(0, 0, 0, 0.65)',
          textAlign: 'center',
        }}
      >
        <div
          className="logo-float"
          style={{
            width: 82,
            height: 82,
            margin: '0 auto 14px',
            borderRadius: '50%',
            display: 'flex',
            alignItems: 'center',
            justifyContent: 'center',
            background: 'radial-gradient(circle at 50% 35%, rgba(242,201,76,0.22), rgba(9,21,41,0.96) 72%)',
            border: '2px solid var(--gold)',
            boxShadow: '0 0 24px rgba(242,201,76,0.22)',
            padding: 12,
          }}
        >
          <img
            src={`${base}logos/ligue1_logo.png`}
            alt="Fantasy Ligue 1 Tunisienne"
            style={{ width: '100%', height: '100%', objectFit: 'contain' }}
          />
        </div>
        <div className="hero-gold-rule" style={{ margin: '0 auto 16px' }} />

        {errorMessage && !isChecking ? (
          <>
            <h1 style={{ fontSize: '1.1rem', fontWeight: 900, color: '#ff8a8e', margin: '0 0 10px' }}>
              VÉRIFICATION IMPOSSIBLE
            </h1>
            <p style={{ color: 'var(--text-white)', fontSize: '0.9rem', lineHeight: 1.5, marginBottom: 18 }}>
              {errorMessage}
            </p>
            <button
              className="btn btn-gold"
              onClick={onRetry}
              style={{
                width: '100%',
                minHeight: 50,
                fontWeight: 900,
                display: 'flex',
                alignItems: 'center',
                justifyContent: 'center',
                gap: 8,
              }}
            >
              <RefreshCw size={18} />
              Réessayer
            </button>
          </>
        ) : (
          <>
            <div
              style={{
                width: 34,
                height: 34,
                margin: '0 auto 14px',
                borderRadius: '50%',
                border: '3px solid rgba(240,194,75,0.25)',
                borderTopColor: 'var(--gold)',
                animation: 'spin 0.85s linear infinite',
              }}
            />
            <div style={{ fontWeight: 800, color: 'var(--text-white)', fontSize: '0.95rem', marginBottom: 6 }}>
              Vérification de la version officielle…
            </div>
            <div style={{ color: 'var(--text-muted)', fontSize: '0.8rem', lineHeight: 1.45 }}>
              Fantasy Ligue 1 Tunisienne vérifie si une mise à jour obligatoire est disponible avant la
              connexion.
            </div>
          </>
        )}
      </div>
    </div>
  );
}
