import {
  AlertCircle,
  CheckCircle2,
  Compass,
  Download,
  ExternalLink,
  PlusSquare,
  RefreshCw,
  Share,
  ShieldCheck,
  Smartphone,
  X,
} from 'lucide-react';
import type { InstallPlatform, InstallUnavailableReason } from '../services/installPrompt';
import { OFFICIAL_ANDROID_UPDATE_URL } from '../services/versionManager';

interface InstallAppModalProps {
  platform: InstallPlatform;
  isInstalled: boolean;
  canPromptNative: boolean;
  isPrompting: boolean;
  unavailableReason: InstallUnavailableReason;
  onTriggerNativeInstall: () => void;
  onRetryCheck: () => void;
  onClose: () => void;
}

function getReasonCopy(reason: InstallUnavailableReason, platform: InstallPlatform): {
  title: string;
  description: string;
} {
  switch (reason) {
    case 'dismissed':
      return {
        title: 'Fenêtre d’installation fermée',
        description:
          'Vous avez annulé la fenêtre native du navigateur. Chrome peut temporairement masquer la réouverture directe ; vous pouvez réessayer plus tard ou utiliser l’APK officiel Android ci-dessous.',
      };
    case 'in-app-browser':
      return {
        title: 'Navigateur intégré détecté',
        description:
          'Ce lien est ouvert depuis un navigateur intégré (WhatsApp, Facebook, Instagram, etc.) qui ne prend pas en charge l’installation directe PWA. Ouvrez cette adresse dans Android Chrome pour déclencher la fenêtre native « Installer ».',
      };
    case 'http-context':
      return {
        title: 'Connexion sécurisée HTTPS requise',
        description:
          'Le navigateur n’autorise l’installation PWA directe que sur une adresse HTTPS officielle.',
      };
    case 'unsupported-browser':
      return {
        title: 'Navigateur non compatible',
        description:
          platform === 'android'
            ? 'Ce navigateur ne supporte pas la fenêtre native `beforeinstallprompt`. Utilisez Android Chrome pour l’installation directe, ou téléchargez l’APK officiel ci-dessous.'
            : 'Ce navigateur ne supporte pas la fenêtre native d’installation PWA. Utilisez Chrome ou Edge pour installer l’application en un clic.',
      };
    case 'ios':
      return {
        title: 'Installation directe non disponible sur iOS',
        description:
          'Safari sur iPhone et iPad ne prend pas en charge la fenêtre automatique `beforeinstallprompt`. Utilisez l’option d’ajout rapide de Safari ci-dessous comme alternative.',
      };
    case 'waiting-browser':
    default:
      return {
        title: 'Fenêtre native non prête pour le moment',
        description:
          platform === 'android'
            ? 'Android Chrome n’a pas encore émis l’événement `beforeinstallprompt` (première visite récente, délai interne de Chrome, ou application déjà installée sur cet appareil). Appuyez sur « Réessayer » ou choisissez l’APK officiel en alternative.'
            : 'Le navigateur n’a pas encore émis l’événement d’installation directe `beforeinstallprompt` (l’application est peut-être déjà installée ou en cours de vérification).',
      };
  }
}

export function InstallAppModal({
  platform,
  isInstalled,
  canPromptNative,
  isPrompting,
  unavailableReason,
  onTriggerNativeInstall,
  onRetryCheck,
  onClose,
}: InstallAppModalProps) {
  const base = import.meta.env.BASE_URL;
  const isIos = platform === 'ios-safari' || platform === 'ios-other';
  const isAndroid = platform === 'android';
  const reasonCopy = getReasonCopy(unavailableReason, platform);

  return (
    <div className="modal-backdrop" onClick={onClose}>
      <div
        className="modal-sheet card-gold"
        onClick={(e) => e.stopPropagation()}
        role="dialog"
        aria-modal="true"
        aria-label="Installer Fantasy Ligue Tunisienne"
      >
        <div style={{ display: 'flex', justifyContent: 'space-between', alignItems: 'center', gap: 12 }}>
          <div style={{ display: 'flex', alignItems: 'center', gap: 11 }}>
            <img
              src={`${base}icons/icon-192.png`}
              alt="Fantasy Ligue Tunisienne"
              style={{
                width: 46,
                height: 46,
                borderRadius: 12,
                border: '1.5px solid var(--gold)',
                boxShadow: '0 4px 14px rgba(242,201,76,0.28)',
              }}
            />
            <div>
              <h2 className="font-display" style={{ fontSize: '1.55rem', fontWeight: 900, lineHeight: 1 }}>
                INSTALL <span style={{ color: 'var(--gold)' }}>APP</span>
              </h2>
              <p style={{ fontSize: '0.75rem', color: 'var(--text-muted)', marginTop: 2 }}>
                {isInstalled
                  ? 'Application déjà installée'
                  : isIos
                  ? 'iPhone & iPad • Alternative Safari'
                  : isAndroid
                  ? 'Android Chrome • PWA & APK officiel'
                  : 'Ordinateur • Installation PWA'}
              </p>
            </div>
          </div>
          <button className="icon-btn" onClick={onClose} aria-label="Fermer">
            <X size={20} />
          </button>
        </div>

        {isInstalled ? (
          <div
            className="card-elevated"
            style={{
              borderColor: 'rgba(45,212,127,0.6)',
              background: 'rgba(45,212,127,0.12)',
              display: 'flex',
              alignItems: 'flex-start',
              gap: 12,
            }}
          >
            <CheckCircle2 size={22} color="var(--success)" style={{ flexShrink: 0, marginTop: 2 }} />
            <div>
              <div style={{ fontWeight: 800, fontSize: '0.92rem', color: '#fff' }}>
                Fantasy Ligue Tunisienne est déjà installée
              </div>
              <div style={{ fontSize: '0.79rem', color: 'var(--text-muted)', lineHeight: 1.45, marginTop: 3 }}>
                Vous pouvez ouvrir l’application directement depuis votre écran d’accueil en mode
                plein écran.
              </div>
            </div>
          </div>
        ) : canPromptNative ? (
          <>
            <div
              className="card-elevated"
              style={{
                borderColor: 'rgba(242,201,76,0.58)',
                background: 'rgba(242,201,76,0.1)',
                display: 'flex',
                alignItems: 'flex-start',
                gap: 12,
              }}
            >
              <Smartphone size={22} color="var(--gold)" style={{ flexShrink: 0, marginTop: 2 }} />
              <div>
                <div style={{ fontWeight: 800, fontSize: '0.92rem', color: '#fff' }}>
                  Installation native prête
                </div>
                <div style={{ fontSize: '0.79rem', color: 'var(--text-muted)', lineHeight: 1.45, marginTop: 3 }}>
                  Appuyez sur le bouton ci-dessous pour ouvrir directement la fenêtre native
                  « Installer » du navigateur.
                </div>
              </div>
            </div>

            <button
              className="btn btn-gold"
              onClick={onTriggerNativeInstall}
              disabled={isPrompting}
              style={{ width: '100%', minHeight: 50, fontWeight: 900, letterSpacing: '0.03em' }}
            >
              <Download size={18} />
              {isPrompting ? 'Ouverture de la fenêtre…' : 'INSTALLER MAINTENANT'}
            </button>
          </>
        ) : (
          <>
            <div
              className="card-elevated"
              style={{
                borderColor: 'rgba(245,170,60,0.55)',
                background: 'rgba(245,170,60,0.1)',
                display: 'flex',
                alignItems: 'flex-start',
                gap: 12,
              }}
            >
              <AlertCircle size={21} color="var(--warning)" style={{ flexShrink: 0, marginTop: 2 }} />
              <div>
                <div style={{ fontWeight: 800, fontSize: '0.9rem', color: '#fff' }}>
                  {reasonCopy.title}
                </div>
                <div style={{ fontSize: '0.78rem', color: 'var(--text-muted)', lineHeight: 1.45, marginTop: 3 }}>
                  {reasonCopy.description}
                </div>
              </div>
            </div>

            {!isIos && (
              <button
                className="btn btn-gold"
                onClick={onRetryCheck}
                disabled={isPrompting}
                style={{ width: '100%', minHeight: 48, fontWeight: 900 }}
              >
                <RefreshCw size={17} />
                Réessayer l’installation directe
              </button>
            )}

            {isIos && (
              <div style={{ display: 'grid', gap: 10 }}>
                {platform === 'ios-other' && (
                  <div
                    className="card-elevated"
                    style={{
                      display: 'flex',
                      alignItems: 'center',
                      gap: 10,
                      fontSize: '0.78rem',
                      color: 'var(--gold-soft)',
                    }}
                  >
                    <Compass size={18} color="var(--gold)" style={{ flexShrink: 0 }} />
                    <span>Ouvrez d’abord cette page dans Safari pour pouvoir l’ajouter.</span>
                  </div>
                )}
                <div className="card-elevated" style={{ display: 'flex', alignItems: 'center', gap: 12 }}>
                  <Share size={19} color="var(--gold)" style={{ flexShrink: 0 }} />
                  <span style={{ fontSize: '0.8rem', color: 'var(--text-muted)', lineHeight: 1.4 }}>
                    1. Touchez <strong style={{ color: '#fff' }}>Partager</strong> dans Safari.
                  </span>
                </div>
                <div className="card-elevated" style={{ display: 'flex', alignItems: 'center', gap: 12 }}>
                  <PlusSquare size={19} color="var(--gold)" style={{ flexShrink: 0 }} />
                  <span style={{ fontSize: '0.8rem', color: 'var(--text-muted)', lineHeight: 1.4 }}>
                    2. Choisissez <strong style={{ color: '#fff' }}>Sur l’écran d’accueil</strong> puis{' '}
                    <strong style={{ color: '#fff' }}>Ajouter</strong>.
                  </span>
                </div>
              </div>
            )}

            {isAndroid && (
              <a
                href={OFFICIAL_ANDROID_UPDATE_URL}
                target="_blank"
                rel="noopener noreferrer"
                className="btn btn-royal"
                style={{
                  width: '100%',
                  minHeight: 48,
                  textDecoration: 'none',
                  borderColor: 'rgba(242,201,76,0.42)',
                }}
              >
                <Download size={17} color="var(--gold)" />
                <span>Solution alternative : Télécharger l’APK officiel</span>
                <ExternalLink size={15} />
              </a>
            )}
          </>
        )}

        <div
          style={{
            display: 'flex',
            alignItems: 'center',
            gap: 8,
            fontSize: '0.73rem',
            color: 'var(--text-muted)',
            padding: '2px 2px 0',
          }}
        >
          <ShieldCheck size={16} color="var(--success)" style={{ flexShrink: 0 }} />
          <span>Votre compte Google, votre équipe et vos points restent synchronisés.</span>
        </div>

        <button className="btn btn-ghost" onClick={onClose} style={{ width: '100%', minHeight: 44 }}>
          Fermer
        </button>
      </div>
    </div>
  );
}
