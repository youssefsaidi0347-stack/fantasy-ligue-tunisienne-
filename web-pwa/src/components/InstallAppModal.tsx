import {
  CheckCircle2,
  Compass,
  Download,
  ExternalLink,
  MoreVertical,
  PlusSquare,
  Share,
  ShieldCheck,
  Smartphone,
  X,
} from 'lucide-react';
import type { InstallPlatform } from '../services/installPrompt';
import { OFFICIAL_ANDROID_UPDATE_URL } from '../services/versionManager';

interface InstallAppModalProps {
  platform: InstallPlatform;
  onClose: () => void;
}

export function InstallAppModal({ platform, onClose }: InstallAppModalProps) {
  const base = import.meta.env.BASE_URL;
  const isIos = platform === 'ios-safari' || platform === 'ios-other';
  const isAndroid = platform === 'android';

  return (
    <div className="modal-backdrop" onClick={onClose}>
      <div
        className="modal-sheet"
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
                width: 44,
                height: 44,
                borderRadius: 12,
                border: '1.5px solid var(--gold)',
                boxShadow: '0 4px 14px rgba(240,194,75,0.28)',
              }}
            />
            <div>
              <h2 className="font-display" style={{ fontSize: '1.55rem', fontWeight: 900, lineHeight: 1 }}>
                INSTALL <span style={{ color: 'var(--gold)' }}>APP</span>
              </h2>
              <p style={{ fontSize: '0.75rem', color: 'var(--text-muted)', marginTop: 2 }}>
                {isIos
                  ? 'iPhone & iPad • Safari'
                  : isAndroid
                  ? 'Android • Chrome / APK officiel'
                  : 'Ordinateur • Navigateur'}
              </p>
            </div>
          </div>
          <button className="icon-btn" onClick={onClose} aria-label="Fermer">
            <X size={20} />
          </button>
        </div>

        {isIos ? (
          <>
            {platform === 'ios-other' && (
              <div
                className="card-elevated"
                style={{
                  borderColor: 'rgba(245,170,60,0.6)',
                  background: 'rgba(245,170,60,0.12)',
                  display: 'flex',
                  alignItems: 'flex-start',
                  gap: 10,
                  fontSize: '0.8rem',
                }}
              >
                <Compass size={19} color="var(--warning)" style={{ flexShrink: 0, marginTop: 1 }} />
                <span>
                  Pour la meilleure expérience sur iPhone et iPad, ouvrez cette page dans{' '}
                  <strong style={{ color: '#fff' }}>Safari</strong> puis suivez les étapes ci-dessous.
                </span>
              </div>
            )}

            <p style={{ fontSize: '0.84rem', color: 'var(--text-muted)', lineHeight: 1.45 }}>
              Ajoutez <strong style={{ color: '#fff' }}>Fantasy Ligue Tunisienne</strong> sur votre
              écran d’accueil pour y accéder en plein écran comme une vraie application :
            </p>

            <div style={{ display: 'grid', gap: 10 }}>
              <StepRow
                number={1}
                icon={<Share size={19} color="var(--gold)" />}
                title="Touchez le bouton Partager"
                desc="L’icône avec un carré et une flèche vers le haut dans la barre Safari (en bas sur iPhone, en haut sur iPad)."
              />
              <StepRow
                number={2}
                icon={<PlusSquare size={19} color="var(--gold)" />}
                title="Sélectionnez « Sur l’écran d’accueil »"
                desc="Faites défiler le menu vers le bas et touchez « Sur l’écran d’accueil » (Add to Home Screen)."
              />
              <StepRow
                number={3}
                icon={<CheckCircle2 size={19} color="var(--success)" />}
                title="Touchez « Ajouter »"
                desc="Confirmez en haut à droite. L’icône Fantasy L1 apparaîtra immédiatement sur votre écran."
              />
            </div>
          </>
        ) : isAndroid ? (
          <>
            <p style={{ fontSize: '0.84rem', color: 'var(--text-muted)', lineHeight: 1.45 }}>
              Installez <strong style={{ color: '#fff' }}>Fantasy Ligue Tunisienne</strong> sur
              votre appareil Android en deux gestes :
            </p>

            <div style={{ display: 'grid', gap: 10 }}>
              <StepRow
                number={1}
                icon={<MoreVertical size={19} color="var(--gold)" />}
                title="Ouvrez le menu du navigateur (⋮)"
                desc="Appuyez sur les trois points en haut à droite de Chrome ou Edge."
              />
              <StepRow
                number={2}
                icon={<Smartphone size={19} color="var(--gold)" />}
                title="Touchez « Installer l’application »"
                desc="Ou « Ajouter à l’écran d’accueil », puis confirmez l’installation."
              />
            </div>

            <a
              href={OFFICIAL_ANDROID_UPDATE_URL}
              target="_blank"
              rel="noopener noreferrer"
              className="btn btn-royal"
              style={{ width: '100%', textDecoration: 'none' }}
            >
              <Download size={17} /> Télécharger l’APK officiel (GitHub Releases)
              <ExternalLink size={15} />
            </a>
          </>
        ) : (
          <>
            <p style={{ fontSize: '0.84rem', color: 'var(--text-muted)', lineHeight: 1.45 }}>
              Installez <strong style={{ color: '#fff' }}>Fantasy Ligue Tunisienne</strong> sur
              votre ordinateur pour un lancement instantané :
            </p>

            <div style={{ display: 'grid', gap: 10 }}>
              <StepRow
                number={1}
                icon={<Download size={19} color="var(--gold)" />}
                title="Cliquez sur l’icône d’installation"
                desc="Dans la barre d’adresse de Chrome, Edge ou Brave, ou dans le menu du navigateur."
              />
              <StepRow
                number={2}
                icon={<CheckCircle2 size={19} color="var(--success)" />}
                title="Confirmez « Installer »"
                desc="L’application s’ouvrira dans sa propre fenêtre plein écran."
              />
            </div>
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

        <button className="btn btn-gold" onClick={onClose} style={{ width: '100%' }}>
          Compris
        </button>
      </div>
    </div>
  );
}

function StepRow({
  number,
  icon,
  title,
  desc,
}: {
  number: number;
  icon: JSX.Element;
  title: string;
  desc: string;
}) {
  return (
    <div
      className="card-elevated"
      style={{ display: 'flex', alignItems: 'flex-start', gap: 12 }}
    >
      <div
        className="icon-medallion"
        style={{
          width: 40,
          height: 40,
          background: 'rgba(240,194,75,0.16)',
          border: '1px solid rgba(240,194,75,0.42)',
          position: 'relative',
        }}
      >
        {icon}
        <span
          style={{
            position: 'absolute',
            top: -5,
            left: -5,
            width: 18,
            height: 18,
            borderRadius: '50%',
            background: 'var(--gold)',
            color: '#0b162a',
            fontSize: '0.66rem',
            fontWeight: 900,
            display: 'flex',
            alignItems: 'center',
            justifyContent: 'center',
          }}
        >
          {number}
        </span>
      </div>
      <div style={{ minWidth: 0 }}>
        <div style={{ fontWeight: 800, fontSize: '0.86rem', color: '#fff' }}>{title}</div>
        <div style={{ fontSize: '0.75rem', color: 'var(--text-muted)', lineHeight: 1.4, marginTop: 2 }}>
          {desc}
        </div>
      </div>
    </div>
  );
}
