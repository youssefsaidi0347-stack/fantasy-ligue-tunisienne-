import { useRef } from 'react';
import { CheckCircle2, Cloud, Download, LogOut, Music, Music2, Play, ShieldAlert, Upload, UserCheck, Volume2, X } from 'lucide-react';
import type { AudioPlaybackStatus, AudioPrefs } from '../types';
import { BUNDLED_AUDIO_FILENAME, BUNDLED_AUDIO_TITLE } from '../services/audio';

interface SettingsModalProps {
  prefs: AudioPrefs;
  status: AudioPlaybackStatus;
  userDisplayName?: string | null;
  userEmail?: string | null;
  cloudSyncStatus?: string | null;
  isAdmin?: boolean;
  isInstalled?: boolean;
  isPromptingInstall?: boolean;
  onOpenVersionAdmin?: () => void;
  onOpenPlayersAdmin?: () => void;
  onOpenCoachesAdmin?: () => void;
  onInstallClick?: () => void;
  onSignOut?: () => void;
  onClose: () => void;
  onToggle: (enabled: boolean) => void;
  onVolume: (v: number) => void;
  onActivateClick: () => void;
  onImportFile: (file: File) => void;
}

export function SettingsModal({
  prefs,
  status,
  userDisplayName,
  userEmail,
  cloudSyncStatus,
  isAdmin,
  isInstalled = false,
  isPromptingInstall = false,
  onOpenVersionAdmin,
  onOpenPlayersAdmin,
  onOpenCoachesAdmin,
  onInstallClick,
  onSignOut,
  onClose,
  onToggle,
  onVolume,
  onActivateClick,
  onImportFile,
}: SettingsModalProps) {
  const fileRef = useRef<HTMLInputElement>(null);

  const statusText =
    status === 'playing'
      ? 'En lecture continue pendant la navigation.'
      : status === 'blocked'
      ? 'Lecture automatique bloquée. Cliquez sur « Activer la musique » ou touchez l’écran.'
      : status === 'disabled'
      ? 'Musique désactivée dans vos préférences.'
      : status === 'error'
      ? 'Erreur de lecture du fichier MP3. Vérifiez ou réimportez le fichier.'
      : status === 'paused'
      ? 'Musique en pause.'
      : `Fichier manquant : placez ${BUNDLED_AUDIO_FILENAME} dans web-pwa/public/audio/ ou importez-le ci-dessous (aucun son simulé).`;

  const statusColor =
    status === 'playing'
      ? 'var(--success)'
      : status === 'missing' || status === 'blocked'
      ? 'var(--gold)'
      : status === 'error'
      ? 'var(--error)'
      : 'var(--text-muted)';

  return (
    <div className="modal-backdrop" onClick={onClose}>
      <div className="modal-sheet" onClick={(e) => e.stopPropagation()}>
        <div style={{ display: 'flex', justifyContent: 'space-between', alignItems: 'center' }}>
          <div>
            <h2 className="font-display" style={{ fontSize: '1.5rem', fontWeight: 900, lineHeight: 1 }}>
              PARAMÈTRES <span style={{ color: 'var(--gold)' }}>AUDIO</span>
            </h2>
            <p style={{ fontSize: '0.78rem', color: 'var(--text-muted)', marginTop: 2 }}>
              {BUNDLED_AUDIO_TITLE}
            </p>
          </div>
          <button className="icon-btn" onClick={onClose} aria-label="Fermer">
            <X size={20} />
          </button>
        </div>

        <div
          className="card-elevated"
          style={{ borderColor: statusColor, background: 'rgba(8,18,36,0.75)' }}
        >
          <div style={{ display: 'flex', gap: 11, alignItems: 'center' }}>
            <div
              className="icon-medallion"
              style={{
                width: 40,
                height: 40,
                background: 'rgba(240,194,75,0.14)',
                border: `1px solid ${statusColor}`,
              }}
            >
              <Music size={19} color={statusColor} />
            </div>
            <div style={{ fontSize: '0.82rem', color: statusColor, fontWeight: 700 }}>
              {prefs.importedName || BUNDLED_AUDIO_TITLE}
              <div style={{ fontWeight: 400, color: 'var(--text-muted)', marginTop: 2, fontSize: '0.76rem' }}>
                {statusText}
              </div>
            </div>
          </div>
        </div>

        {status === 'blocked' && (
          <button className="btn btn-gold" onClick={onActivateClick}>
            <Play size={18} /> Activer la musique
          </button>
        )}

        <input
          ref={fileRef}
          type="file"
          accept="audio/mpeg,audio/mp3,audio/*"
          style={{ display: 'none' }}
          onChange={(e) => {
            const f = e.target.files?.[0];
            if (f) onImportFile(f);
            e.target.value = '';
          }}
        />
        <button
          className={status === 'missing' ? 'btn btn-gold' : 'btn btn-royal'}
          onClick={() => fileRef.current?.click()}
        >
          <Upload size={18} />{' '}
          {status === 'missing' ? 'Importer le fichier MP3' : 'Remplacer le fichier MP3'}
        </button>

        <div
          className="card-elevated"
          style={{ display: 'flex', justifyContent: 'space-between', alignItems: 'center' }}
        >
          <div style={{ display: 'flex', alignItems: 'center', gap: 10 }}>
            <Music2 size={20} color={prefs.enabled ? 'var(--gold)' : 'var(--text-muted)'} />
            <div>
              <div style={{ fontWeight: 700, fontSize: '0.9rem' }}>
                {prefs.enabled ? 'Musique activée' : 'Musique désactivée'}
              </div>
              <div style={{ fontSize: '0.73rem', color: 'var(--text-muted)' }}>
                Continue pendant la navigation
              </div>
            </div>
          </div>
          <button
            className={prefs.enabled ? 'btn btn-gold' : 'btn btn-ghost'}
            style={{ minWidth: 82, minHeight: 38 }}
            onClick={() => onToggle(!prefs.enabled)}
          >
            {prefs.enabled ? 'ON' : 'OFF'}
          </button>
        </div>

        <div className="card-elevated">
          <div style={{ display: 'flex', justifyContent: 'space-between', alignItems: 'center', marginBottom: 10 }}>
            <span style={{ display: 'inline-flex', alignItems: 'center', gap: 6, fontWeight: 700, fontSize: '0.9rem' }}>
              <Volume2 size={18} color="var(--gold)" /> Volume
            </span>
            <span className="font-display" style={{ color: 'var(--gold)', fontWeight: 900, fontSize: '1.15rem' }}>
              {prefs.volumePercent} %
            </span>
          </div>
          <input
            type="range"
            className="slider-gold"
            min={0}
            max={100}
            value={prefs.volumePercent}
            onChange={(e) => onVolume(Number(e.target.value))}
          />
        </div>

        {(userEmail || userDisplayName) && onSignOut && (
          <div className="card-elevated" style={{ display: 'grid', gap: 10 }}>
            <div style={{ display: 'flex', alignItems: 'center', gap: 10 }}>
              <UserCheck size={20} color="var(--gold)" />
              <div style={{ flex: 1, minWidth: 0 }}>
                <div style={{ fontWeight: 700, fontSize: '0.88rem', overflow: 'hidden', textOverflow: 'ellipsis' }}>
                  {userDisplayName || 'Compte Google'}
                </div>
                {userEmail && (
                  <div style={{ fontSize: '0.73rem', color: 'var(--text-muted)', overflow: 'hidden', textOverflow: 'ellipsis' }}>
                    {userEmail}
                  </div>
                )}
              </div>
              <Cloud size={18} color="var(--success)" />
            </div>
            {cloudSyncStatus && (
              <div style={{ fontSize: '0.74rem', color: 'var(--success)' }}>{cloudSyncStatus}</div>
            )}
            {isAdmin && onOpenVersionAdmin && (
              <button
                className="btn btn-royal"
                style={{ width: '100%', display: 'inline-flex', alignItems: 'center', justifyContent: 'center', gap: 8 }}
                onClick={() => {
                  onClose();
                  onOpenVersionAdmin();
                }}
              >
                <ShieldAlert size={16} /> Gestion des versions (Admin)
              </button>
            )}
            {isAdmin && onOpenPlayersAdmin && (
              <button
                className="btn btn-royal"
                style={{ width: '100%', display: 'inline-flex', alignItems: 'center', justifyContent: 'center', gap: 8 }}
                onClick={() => {
                  onClose();
                  onOpenPlayersAdmin();
                }}
              >
                <ShieldAlert size={16} /> Gestion des joueurs (Admin)
              </button>
            )}
            {isAdmin && onOpenCoachesAdmin && (
              <button
                className="btn btn-royal"
                style={{ width: '100%', display: 'inline-flex', alignItems: 'center', justifyContent: 'center', gap: 8 }}
                onClick={() => {
                  onClose();
                  onOpenCoachesAdmin();
                }}
              >
                <ShieldAlert size={16} /> Admin Entraîneurs (local)
              </button>
            )}
            <button
              className="btn btn-ghost"
              style={{ width: '100%', display: 'inline-flex', alignItems: 'center', justifyContent: 'center', gap: 8 }}
              onClick={() => {
                onClose();
                onSignOut();
              }}
            >
              <LogOut size={16} /> Se déconnecter
            </button>
          </div>
        )}

        {isInstalled ? (
          <div
            role="status"
            style={{
              width: '100%',
              minHeight: 46,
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
            <CheckCircle2 size={18} /> APP INSTALLÉE
          </div>
        ) : onInstallClick ? (
          <button
            className="btn btn-gold"
            disabled={isPromptingInstall}
            style={{ width: '100%', fontWeight: 900, letterSpacing: '0.04em' }}
            onClick={() => {
              onClose();
              onInstallClick();
            }}
          >
            <Download size={18} /> {isPromptingInstall ? 'OUVERTURE…' : 'INSTALL APP'}
          </button>
        ) : null}
      </div>
    </div>
  );
}
