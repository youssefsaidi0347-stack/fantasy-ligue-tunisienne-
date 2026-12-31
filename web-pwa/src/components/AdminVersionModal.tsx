import { useState } from 'react';
import { Save, ShieldAlert, X } from 'lucide-react';
import {
  APP_VERSION,
  APP_VERSION_CODE,
  DEFAULT_MANDATORY_UPDATE_MESSAGE,
  OFFICIAL_ANDROID_UPDATE_URL,
  saveVersionConfigAsAdmin,
  type AppVersionConfig,
} from '../services/versionManager';

interface AdminVersionModalProps {
  currentConfig: AppVersionConfig | null;
  onSaved: (config: AppVersionConfig) => void;
  onClose: () => void;
}

export function AdminVersionModal({
  currentConfig,
  onSaved,
  onClose,
}: AdminVersionModalProps) {
  const [latestVersion, setLatestVersion] = useState(currentConfig?.latestVersion || APP_VERSION);
  const [minSupportedVersion, setMinSupportedVersion] = useState(
    currentConfig?.minSupportedVersion || APP_VERSION
  );
  const [latestVersionCode, setLatestVersionCode] = useState(
    String(currentConfig?.latestVersionCode || APP_VERSION_CODE)
  );
  const [minSupportedVersionCode, setMinSupportedVersionCode] = useState(
    String(currentConfig?.minSupportedVersionCode || APP_VERSION_CODE)
  );
  const [androidUpdateUrl, setAndroidUpdateUrl] = useState(
    currentConfig?.androidUpdateUrl || OFFICIAL_ANDROID_UPDATE_URL
  );
  const [webUpdateUrl, setWebUpdateUrl] = useState(currentConfig?.webUpdateUrl || '');
  const [forceUpdate, setForceUpdate] = useState(Boolean(currentConfig?.forceUpdate));
  const [message, setMessage] = useState(
    currentConfig?.message || DEFAULT_MANDATORY_UPDATE_MESSAGE
  );

  const [saving, setSaving] = useState(false);
  const [feedback, setFeedback] = useState<{ ok: boolean; text: string } | null>(null);

  const handleSave = async () => {
    setSaving(true);
    setFeedback(null);
    const nextConfig: AppVersionConfig = {
      latestVersion: latestVersion.trim(),
      minSupportedVersion: minSupportedVersion.trim(),
      latestVersionCode: Number.parseInt(latestVersionCode, 10) || 1,
      minSupportedVersionCode: Number.parseInt(minSupportedVersionCode, 10) || 1,
      androidUpdateUrl: androidUpdateUrl.trim(),
      webUpdateUrl: webUpdateUrl.trim(),
      forceUpdate,
      message: message.trim() || DEFAULT_MANDATORY_UPDATE_MESSAGE,
    };

    try {
      await saveVersionConfigAsAdmin(nextConfig);
      setFeedback({ ok: true, text: 'Configuration publiée dans Firestore.' });
      onSaved(nextConfig);
    } catch (err) {
      setFeedback({
        ok: false,
        text: err instanceof Error ? err.message : 'Échec de la publication (droits admin requis).',
      });
    } finally {
      setSaving(false);
    }
  };

  return (
    <div className="modal-backdrop" onClick={onClose}>
      <div className="modal-sheet" onClick={(e) => e.stopPropagation()} style={{ maxWidth: 500 }}>
        <div style={{ display: 'flex', justifyContent: 'space-between', alignItems: 'center' }}>
          <div style={{ display: 'flex', alignItems: 'center', gap: 10 }}>
            <ShieldAlert size={22} color="var(--gold)" />
            <div>
              <h2 className="font-display" style={{ fontSize: '1.35rem', fontWeight: 900, lineHeight: 1 }}>
                VERSIONS &amp; <span style={{ color: 'var(--gold)' }}>MISES À JOUR</span>
              </h2>
              <p style={{ fontSize: '0.74rem', color: 'var(--text-muted)', marginTop: 2 }}>
                Configuration distante sécurisée (Admin uniquement)
              </p>
            </div>
          </div>
          <button className="icon-btn" onClick={onClose} aria-label="Fermer">
            <X size={20} />
          </button>
        </div>

        <div
          style={{
            padding: '10px 12px',
            borderRadius: 12,
            fontSize: '0.76rem',
            lineHeight: 1.45,
            background: currentConfig ? 'rgba(52,199,123,0.12)' : 'rgba(240,169,62,0.14)',
            border: `1px solid ${currentConfig ? 'rgba(52,199,123,0.45)' : 'rgba(240,169,62,0.55)'}`,
            color: currentConfig ? 'var(--success)' : 'var(--gold-soft)',
          }}
        >
          {currentConfig
            ? `Statut Firestore : /app_config/version actif — min. v${currentConfig.minSupportedVersion} (code ${currentConfig.minSupportedVersionCode}), dernière v${currentConfig.latestVersion} (code ${currentConfig.latestVersionCode}), forcer : ${currentConfig.forceUpdate ? 'OUI' : 'NON'}.`
            : `Statut Firestore : document /app_config/version absent. Tant qu'il n'est pas publié avec une version minimale supérieure à la version installée (v${APP_VERSION}, code ${APP_VERSION_CODE}), l'écran de mise à jour obligatoire ne s'affiche pas.`}
        </div>

        <div style={{ display: 'grid', gridTemplateColumns: '1fr 1fr', gap: 10 }}>
          <label style={{ display: 'grid', gap: 4, fontSize: '0.76rem', color: 'var(--text-muted)' }}>
            Dernière version
            <input
              className="input-field"
              value={latestVersion}
              onChange={(e) => setLatestVersion(e.target.value)}
              placeholder="1.1.0"
            />
          </label>
          <label style={{ display: 'grid', gap: 4, fontSize: '0.76rem', color: 'var(--text-muted)' }}>
            Code max
            <input
              className="input-field"
              type="number"
              min={1}
              value={latestVersionCode}
              onChange={(e) => setLatestVersionCode(e.target.value)}
            />
          </label>
          <label style={{ display: 'grid', gap: 4, fontSize: '0.76rem', color: 'var(--text-muted)' }}>
            Min. supportée
            <input
              className="input-field"
              value={minSupportedVersion}
              onChange={(e) => setMinSupportedVersion(e.target.value)}
              placeholder="1.0.0"
            />
          </label>
          <label style={{ display: 'grid', gap: 4, fontSize: '0.76rem', color: 'var(--text-muted)' }}>
            Code min
            <input
              className="input-field"
              type="number"
              min={1}
              value={minSupportedVersionCode}
              onChange={(e) => setMinSupportedVersionCode(e.target.value)}
            />
          </label>
        </div>

        <label style={{ display: 'grid', gap: 4, fontSize: '0.76rem', color: 'var(--text-muted)' }}>
          URL officielle Android (GitHub Releases)
          <input
            className="input-field"
            value={androidUpdateUrl}
            onChange={(e) => setAndroidUpdateUrl(e.target.value)}
            placeholder={OFFICIAL_ANDROID_UPDATE_URL}
          />
        </label>

        <label style={{ display: 'grid', gap: 4, fontSize: '0.76rem', color: 'var(--text-muted)' }}>
          URL officielle Web PWA (GitHub Pages https://...)
          <input
            className="input-field"
            value={webUpdateUrl}
            onChange={(e) => setWebUpdateUrl(e.target.value)}
            placeholder="https://.../fantasy-ligue-tunisienne-/"
          />
        </label>

        <div
          className="card-elevated"
          style={{ display: 'flex', justifyContent: 'space-between', alignItems: 'center' }}
        >
          <div>
            <div style={{ fontWeight: 700, fontSize: '0.88rem' }}>Forcer la mise à jour</div>
            <div style={{ fontSize: '0.72rem', color: 'var(--text-muted)' }}>
              Bloque tout appareil inférieur à la dernière version
            </div>
          </div>
          <button
            className={forceUpdate ? 'btn btn-gold' : 'btn btn-ghost'}
            style={{ minWidth: 74, minHeight: 38 }}
            onClick={() => setForceUpdate(!forceUpdate)}
          >
            {forceUpdate ? 'ON' : 'OFF'}
          </button>
        </div>

        <label style={{ display: 'grid', gap: 4, fontSize: '0.76rem', color: 'var(--text-muted)' }}>
          Message obligatoire
          <textarea
            className="input-field"
            rows={4}
            value={message}
            onChange={(e) => setMessage(e.target.value)}
            style={{ resize: 'vertical' }}
          />
        </label>

        {feedback && (
          <div
            style={{
              padding: '10px 12px',
              borderRadius: 12,
              fontSize: '0.78rem',
              background: feedback.ok ? 'rgba(52,199,123,0.14)' : 'rgba(239,90,90,0.14)',
              border: `1px solid ${feedback.ok ? 'rgba(52,199,123,0.5)' : 'rgba(239,90,90,0.5)'}`,
              color: feedback.ok ? 'var(--success)' : '#ff9b9b',
            }}
          >
            {feedback.text}
          </div>
        )}

        <button className="btn btn-gold" onClick={() => void handleSave()} disabled={saving}>
          <Save size={18} />
          {saving ? 'Publication…' : 'Publier la configuration'}
        </button>
      </div>
    </div>
  );
}
