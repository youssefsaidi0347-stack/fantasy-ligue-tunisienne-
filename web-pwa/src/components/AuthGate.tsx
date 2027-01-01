import { useState } from 'react';
import { CheckCircle2, Cloud, Download, Lock, Smartphone } from 'lucide-react';
import { signInWithGoogle } from '../services/firebase';

interface AuthGateProps {
  isCheckingAuth: boolean;
  showInstallButton?: boolean;
  isInstalled?: boolean;
  isPromptingInstall?: boolean;
  onInstallClick?: () => void;
}

export function AuthGate({
  isCheckingAuth,
  showInstallButton = false,
  isInstalled = false,
  isPromptingInstall = false,
  onInstallClick,
}: AuthGateProps) {
  const [busy, setBusy] = useState(false);
  const [error, setError] = useState<string | null>(null);
  const base = import.meta.env.BASE_URL;

  const handleLogin = async () => {
    if (busy) return;
    setError(null);
    setBusy(true);
    try {
      await signInWithGoogle();
    } catch (err: unknown) {
      const code = (err as { code?: string })?.code ?? '';
      if (code === 'auth/popup-closed-by-user' || code === 'auth/cancelled-popup-request') {
        setError(null);
      } else if (code === 'auth/unauthorized-domain') {
        setError(
          'Domaine non autorisé pour Google Sign-In. Ajoutez ce domaine dans Firebase Console → Authentication → Settings → Authorized domains.'
        );
      } else {
        setError(
          err instanceof Error
            ? `Connexion impossible : ${err.message}`
            : 'Erreur lors de la connexion Google. Veuillez réessayer.'
        );
      }
    } finally {
      setBusy(false);
    }
  };

  return (
    <div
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
          filter: 'saturate(1.18) brightness(0.42) contrast(1.08)',
        }}
      />
      <div
        aria-hidden="true"
        style={{
          position: 'absolute',
          inset: 0,
          background:
            'radial-gradient(ellipse 52% 38% at 15% 6%, rgba(168,210,255,0.28), transparent 62%), radial-gradient(ellipse 52% 38% at 85% 6%, rgba(253,230,158,0.24), transparent 62%), radial-gradient(circle at 50% 24%, rgba(242,201,76,0.16), transparent 48%), linear-gradient(180deg, rgba(5,12,25,0.45) 0%, rgba(7,16,32,0.82) 55%, rgba(5,12,25,0.97) 100%)',
        }}
      />
      <div
        className="card card-gold"
        style={{
          position: 'relative',
          zIndex: 1,
          width: '100%',
          maxWidth: 440,
          padding: 28,
          borderRadius: 26,
          borderColor: 'rgba(242,201,76,0.55)',
          background:
            'linear-gradient(180deg, rgba(14,29,56,0.92) 0%, rgba(6,15,30,0.96) 100%)',
          boxShadow:
            'inset 0 1px 0 rgba(255,255,255,0.2), 0 28px 70px rgba(0,0,0,0.68), 0 0 40px rgba(242,201,76,0.12)',
          textAlign: 'center',
        }}
      >
        <div
          style={{
            display: 'inline-flex',
            alignItems: 'center',
            gap: 6,
            padding: '4px 12px',
            borderRadius: 999,
            background: 'rgba(5,12,25,0.78)',
            border: '1px solid rgba(242,201,76,0.42)',
            fontSize: '0.64rem',
            fontWeight: 800,
            letterSpacing: '0.09em',
            color: 'var(--gold-soft)',
            marginBottom: 14,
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
          SAISON 2026–2027 • 16 CLUBS • 477 JOUEURS
        </div>

        <div
          className="logo-float"
          style={{
            width: 96,
            height: 96,
            margin: '0 auto 14px',
            borderRadius: '50%',
            display: 'flex',
            alignItems: 'center',
            justifyContent: 'center',
            background:
              'radial-gradient(circle at 50% 35%, rgba(242,201,76,0.22), rgba(9,21,41,0.96) 72%)',
            border: '2px solid rgba(242,201,76,0.85)',
            boxShadow: '0 0 28px rgba(242,201,76,0.24), 0 12px 24px rgba(0,0,0,0.55)',
            padding: 13,
          }}
        >
          <img
            src={`${base}logos/ligue1_logo.png`}
            alt="Fantasy Ligue Tunisienne"
            style={{ width: '100%', height: '100%', objectFit: 'contain' }}
          />
        </div>

        <div className="hero-gold-rule" style={{ marginBottom: 12 }} />

        <h1
          className="font-display"
          style={{ fontSize: '2.05rem', fontWeight: 900, lineHeight: 0.98, letterSpacing: '0.04em', marginBottom: 8 }}
        >
          FANTASY <span style={{ color: 'var(--gold)' }}>LIGUE TUNISIENNE</span>
        </h1>
        <p style={{ color: 'var(--text-muted)', fontSize: '0.85rem', lineHeight: 1.45, marginBottom: 20 }}>
          Connectez-vous avec Google pour sauvegarder et retrouver votre équipe, vos transferts et
          vos points sur tous vos appareils.
        </p>

        <div style={{ display: 'grid', gap: 11, textAlign: 'left', marginBottom: 20 }}>
          <div style={{ display: 'flex', gap: 10, alignItems: 'flex-start' }}>
            <div className="icon-medallion" style={{ width: 34, height: 34, flexShrink: 0, background: 'rgba(242,201,76,0.14)', border: '1px solid rgba(242,201,76,0.36)' }}>
              <Cloud size={17} color="var(--gold)" />
            </div>
            <div>
              <div style={{ fontWeight: 700, fontSize: '0.85rem' }}>Sauvegarde cloud Firestore</div>
              <div style={{ fontSize: '0.75rem', color: 'var(--text-muted)' }}>
                Vos données sont préservées même après une mise à jour de l’application.
              </div>
            </div>
          </div>

          <div style={{ display: 'flex', gap: 10, alignItems: 'flex-start' }}>
            <div className="icon-medallion" style={{ width: 34, height: 34, flexShrink: 0 }}>
              <Smartphone size={17} color="var(--gold)" />
            </div>
            <div>
              <div style={{ fontWeight: 700, fontSize: '0.85rem' }}>Synchronisation Web PWA &amp; Android</div>
              <div style={{ fontSize: '0.75rem', color: 'var(--text-muted)' }}>
                Un compte unique pour accéder à votre équipe depuis n’importe quel appareil.
              </div>
            </div>
          </div>

          <div style={{ display: 'flex', gap: 10, alignItems: 'flex-start' }}>
            <div className="icon-medallion" style={{ width: 34, height: 34, flexShrink: 0 }}>
              <Lock size={17} color="var(--gold)" />
            </div>
            <div>
              <div style={{ fontWeight: 700, fontSize: '0.85rem' }}>Protection stricte du compte</div>
              <div style={{ fontSize: '0.75rem', color: 'var(--text-muted)' }}>
                Seul votre compte Google peut accéder et modifier votre équipe.
              </div>
            </div>
          </div>
        </div>

        {error && (
          <div
            style={{
              marginBottom: 14,
              padding: '10px 12px',
              borderRadius: 12,
              background: 'rgba(239,90,90,0.14)',
              border: '1px solid rgba(239,90,90,0.5)',
              color: '#ff9b9b',
              fontSize: '0.78rem',
              textAlign: 'left',
            }}
          >
            {error}
          </div>
        )}

        <button
          className="btn btn-gold"
          onClick={() => void handleLogin()}
          disabled={busy || isCheckingAuth}
          style={{
            width: '100%',
            minHeight: 52,
            fontSize: '0.96rem',
            fontWeight: 800,
            display: 'flex',
            alignItems: 'center',
            justifyContent: 'center',
            gap: 10,
            opacity: busy || isCheckingAuth ? 0.72 : 1,
          }}
        >
          <svg width="20" height="20" viewBox="0 0 24 24" aria-hidden="true">
            <path
              fill="#4285F4"
              d="M23.745 12.27c0-.7-.06-1.4-.19-2.07H12v4.51h6.6c-.29 1.52-1.14 2.82-2.4 3.68v3.05h3.88c2.27-2.09 3.665-5.17 3.665-9.17z"
            />
            <path
              fill="#34A853"
              d="M12 24c3.24 0 5.95-1.08 7.93-2.91l-3.88-3.05c-1.08.72-2.45 1.16-4.05 1.16-3.12 0-5.77-2.11-6.72-4.96H1.29v3.14C3.26 21.3 7.31 24 12 24z"
            />
            <path
              fill="#FBBC05"
              d="M5.28 14.24c-.24-.72-.38-1.49-.38-2.24s.14-1.52.38-2.24V6.62H1.29C.47 8.24 0 10.06 0 12s.47 3.76 1.29 5.38l3.99-3.14z"
            />
            <path
              fill="#EA4335"
              d="M12 4.75c1.77 0 3.35.61 4.6 1.8l3.42-3.42C17.95 1.19 15.24 0 12 0 7.31 0 3.26 2.7 1.29 6.62l3.99 3.14c.95-2.85 3.6-4.96 6.72-4.96z"
            />
          </svg>
          {isCheckingAuth
            ? 'Vérification du compte…'
            : busy
            ? 'Connexion en cours…'
            : 'Continuer avec Google'}
        </button>

        {showInstallButton && (
          isInstalled ? (
            <div
              role="status"
              style={{
                width: '100%',
                minHeight: 46,
                marginTop: 10,
                display: 'inline-flex',
                alignItems: 'center',
                justifyContent: 'center',
                gap: 8,
                borderRadius: 12,
                background: 'rgba(45,212,127,0.14)',
                border: '1px solid rgba(45,212,127,0.48)',
                color: 'var(--success)',
                fontWeight: 800,
                fontSize: '0.84rem',
                letterSpacing: '0.04em',
              }}
            >
              <CheckCircle2 size={17} /> APP INSTALLÉE
            </div>
          ) : onInstallClick ? (
            <button
              className="btn btn-royal"
              onClick={onInstallClick}
              disabled={isPromptingInstall}
              style={{
                width: '100%',
                minHeight: 46,
                marginTop: 10,
                fontWeight: 800,
                letterSpacing: '0.04em',
                borderColor: 'rgba(242,201,76,0.48)',
              }}
            >
              <Download size={17} color="var(--gold)" />{' '}
              {isPromptingInstall ? 'OUVERTURE…' : 'INSTALL APP'}
            </button>
          ) : null
        )}

        <p style={{ marginTop: 14, fontSize: '0.72rem', color: 'var(--text-muted)', lineHeight: 1.4 }}>
          Vos données locales existantes sont automatiquement migrées sans jamais écraser une
          sauvegarde cloud déjà présente.
        </p>
      </div>
    </div>
  );
}
