import { doc, getDoc, onSnapshot, serverTimestamp, setDoc } from 'firebase/firestore';
import { db } from './firebase';

export const APP_VERSION = '1.0.0';
export const APP_VERSION_CODE = 1;
export const ADMIN_EMAIL = 'youssefsaidi0347@gmail.com';
export const GITHUB_REPO = 'youssefsaidi0347-stack/fantasy-ligue-tunisienne-';
export const OFFICIAL_ANDROID_UPDATE_URL = `https://github.com/${GITHUB_REPO}/releases/latest`;

export const DEFAULT_MANDATORY_UPDATE_MESSAGE =
  'MISE À JOUR OBLIGATOIRE\n' +
  'Une nouvelle version de Fantasy Ligue Tunisienne est disponible !\n' +
  'Veuillez mettre à jour votre application pour continuer à jouer.\n' +
  'TAPEZ ICI POUR METTRE À JOUR';

export interface AppVersionConfig {
  latestVersion: string;
  minSupportedVersion: string;
  latestVersionCode: number;
  minSupportedVersionCode: number;
  androidUpdateUrl: string;
  webUpdateUrl: string;
  forceUpdate: boolean;
  message: string;
}

export function isAdminEmail(email: string | null | undefined): boolean {
  return (email ?? '').trim().toLowerCase() === ADMIN_EMAIL;
}

export function isValidOptionalHttpsUrl(url: string): boolean {
  const trimmed = url.trim();
  return trimmed === '' || (trimmed.startsWith('https://') && !/\s/.test(trimmed) && trimmed.length <= 500);
}

export function resolveAndroidUpdateUrl(config: AppVersionConfig | null): string {
  const candidate = config?.androidUpdateUrl?.trim() ?? '';
  return candidate !== '' && isValidOptionalHttpsUrl(candidate)
    ? candidate
    : OFFICIAL_ANDROID_UPDATE_URL;
}

/**
 * Compares numeric version strings (e.g. "1.0" == "1.0.0", "1.1.0" > "1.0.0").
 * Returns < 0 if a < b, 0 if equal, > 0 if a > b.
 */
export function compareVersions(a: string, b: string): number {
  const cleanA = a.trim().split(/[-+]/)[0];
  const cleanB = b.trim().split(/[-+]/)[0];
  const partsA = cleanA.split('.').map((p) => Number.parseInt(p, 10) || 0);
  const partsB = cleanB.split('.').map((p) => Number.parseInt(p, 10) || 0);
  const maxLen = Math.max(partsA.length, partsB.length);
  for (let i = 0; i < maxLen; i += 1) {
    const va = partsA[i] ?? 0;
    const vb = partsB[i] ?? 0;
    if (va !== vb) return va - vb;
  }
  return 0;
}

export function isUpdateRequired(
  config: AppVersionConfig | null,
  currentVersion = APP_VERSION,
  currentCode = APP_VERSION_CODE
): boolean {
  if (!config) return false;
  if (currentCode < config.minSupportedVersionCode) return true;
  if (compareVersions(currentVersion, config.minSupportedVersion) < 0) return true;
  if (config.forceUpdate) {
    if (currentCode < config.latestVersionCode) return true;
    if (compareVersions(currentVersion, config.latestVersion) < 0) return true;
  }
  return false;
}

function parseVersionDoc(data: Record<string, unknown> | undefined): AppVersionConfig | null {
  if (!data) return null;
  const latestVersion =
    typeof data.latestVersion === 'string' && data.latestVersion.trim()
      ? data.latestVersion.trim()
      : APP_VERSION;
  const minSupportedVersion =
    typeof data.minSupportedVersion === 'string' && data.minSupportedVersion.trim()
      ? data.minSupportedVersion.trim()
      : latestVersion;
  const latestVersionCode =
    typeof data.latestVersionCode === 'number' && Number.isFinite(data.latestVersionCode)
      ? Math.max(1, Math.min(1_000_000, Math.round(data.latestVersionCode)))
      : APP_VERSION_CODE;
  const minSupportedVersionCode =
    typeof data.minSupportedVersionCode === 'number' && Number.isFinite(data.minSupportedVersionCode)
      ? Math.max(1, Math.min(1_000_000, Math.round(data.minSupportedVersionCode)))
      : 1;
  const rawAndroidUrl = typeof data.androidUpdateUrl === 'string' ? data.androidUpdateUrl.trim() : '';
  const rawWebUrl = typeof data.webUpdateUrl === 'string' ? data.webUpdateUrl.trim() : '';
  const forceUpdate = Boolean(data.forceUpdate);
  const message =
    typeof data.message === 'string' && data.message.trim()
      ? data.message.trim()
      : DEFAULT_MANDATORY_UPDATE_MESSAGE;

  return {
    latestVersion,
    minSupportedVersion,
    latestVersionCode,
    minSupportedVersionCode,
    androidUpdateUrl:
      rawAndroidUrl !== '' && isValidOptionalHttpsUrl(rawAndroidUrl)
        ? rawAndroidUrl
        : OFFICIAL_ANDROID_UPDATE_URL,
    webUpdateUrl: isValidOptionalHttpsUrl(rawWebUrl) ? rawWebUrl : '',
    forceUpdate,
    message,
  };
}

const versionDocRef = () => doc(db, 'app_config', 'version');

export function subscribeVersionConfig(callback: (config: AppVersionConfig | null) => void): () => void {
  try {
    return onSnapshot(
      versionDocRef(),
      (snap) => {
        if (snap.exists()) {
          callback(parseVersionDoc(snap.data() as Record<string, unknown>));
        } else {
          callback(null);
        }
      },
      (err) => {
        console.warn('Version config listener error:', err);
      }
    );
  } catch (err) {
    console.warn('Failed to subscribe to version config:', err);
    return () => {};
  }
}

export async function fetchVersionConfigOnce(): Promise<AppVersionConfig | null> {
  try {
    const snap = await getDoc(versionDocRef());
    return snap.exists() ? parseVersionDoc(snap.data() as Record<string, unknown>) : null;
  } catch (err) {
    console.warn('Version config fetch failed:', err);
    return null;
  }
}

export async function saveVersionConfigAsAdmin(config: AppVersionConfig): Promise<void> {
  const latestVersion = config.latestVersion.trim();
  const minSupportedVersion = config.minSupportedVersion.trim();
  const androidUpdateUrl = config.androidUpdateUrl.trim();
  const webUpdateUrl = config.webUpdateUrl.trim();
  const message = config.message.trim() || DEFAULT_MANDATORY_UPDATE_MESSAGE;

  if (!latestVersion || !minSupportedVersion) {
    throw new Error('Les versions minimale et la plus récente sont obligatoires.');
  }
  if (!isValidOptionalHttpsUrl(androidUpdateUrl)) {
    throw new Error("L'URL Android doit être vide ou commencer par https://");
  }
  if (!isValidOptionalHttpsUrl(webUpdateUrl)) {
    throw new Error("L'URL Web PWA doit être vide ou commencer par https://");
  }

  await setDoc(versionDocRef(), {
    latestVersion: latestVersion.slice(0, 32),
    minSupportedVersion: minSupportedVersion.slice(0, 32),
    latestVersionCode: Math.max(1, Math.min(1_000_000, Math.round(config.latestVersionCode || 1))),
    minSupportedVersionCode: Math.max(1, Math.min(1_000_000, Math.round(config.minSupportedVersionCode || 1))),
    androidUpdateUrl: androidUpdateUrl.slice(0, 500),
    webUpdateUrl: webUpdateUrl.slice(0, 500),
    forceUpdate: Boolean(config.forceUpdate),
    message: message.slice(0, 1000),
    updatedAt: serverTimestamp(),
  });
}

/**
 * Safely updates Web PWA cached files and navigates to the official GitHub Pages URL.
 * NEVER clears localStorage, sessionStorage, or IndexedDB (preserving user data & Firebase Auth).
 */
export async function performSafePwaUpdate(config: AppVersionConfig): Promise<void> {
  try {
    if ('serviceWorker' in navigator) {
      const registrations = await navigator.serviceWorker.getRegistrations();
      for (const reg of registrations) {
        if (reg.waiting) {
          reg.waiting.postMessage('SKIP_WAITING');
        }
        try {
          await reg.update();
        } catch {
          // continue safely
        }
      }
    }
  } catch {
    // ignore SW errors
  }

  try {
    if ('caches' in window) {
      const keys = await caches.keys();
      await Promise.all(keys.map((k) => caches.delete(k)));
    }
  } catch {
    // ignore Cache Storage errors
  }

  const base = import.meta.env.BASE_URL || '/fantasy-ligue-tunisienne-/';
  const configuredUrl = config.webUpdateUrl.trim();
  const targetBase = isValidOptionalHttpsUrl(configuredUrl) && configuredUrl !== ''
    ? configuredUrl
    : `${window.location.origin}${base}`;

  const url = new URL(targetBase);
  url.searchParams.set('v', `${config.latestVersion}-${Date.now()}`);
  window.location.replace(url.toString());
}
