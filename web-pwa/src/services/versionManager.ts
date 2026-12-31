import {
  doc,
  getDocFromServer,
  onSnapshot,
  serverTimestamp,
  setDoc,
} from 'firebase/firestore';
import { db } from './firebase';

export const APP_VERSION = '1.0.0';
export const APP_VERSION_CODE = 1;
export const ADMIN_EMAIL = 'youssefsaidi0347@gmail.com';
export const GITHUB_REPO = 'youssefsaidi0347-stack/fantasy-ligue-tunisienne-';
export const OFFICIAL_ANDROID_UPDATE_URL = `https://github.com/${GITHUB_REPO}/releases/latest`;
const SERVER_CHECK_TIMEOUT_MS = 12_000;

export const DEFAULT_MANDATORY_UPDATE_MESSAGE =
  'Une nouvelle version de Fantasy Ligue 1 Tunisienne est disponible.\n\n' +
  'Veuillez mettre à jour votre application pour continuer à jouer.';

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

export type VersionFetchResult =
  | { ok: true; config: AppVersionConfig | null }
  | { ok: false; messageFr: string };

export type VersionGateState =
  | { status: 'checking' }
  | { status: 'update-required'; config: AppVersionConfig }
  | { status: 'up-to-date'; config: AppVersionConfig | null }
  | { status: 'error'; messageFr: string };

export function isAdminEmail(email: string | null | undefined): boolean {
  return (email ?? '').trim().toLowerCase() === ADMIN_EMAIL;
}

export function isValidOptionalHttpsUrl(url: string): boolean {
  const trimmed = url.trim();
  return (
    trimmed === '' ||
    (trimmed.startsWith('https://') && !/\s/.test(trimmed) && trimmed.length <= 500)
  );
}

export function resolveAndroidUpdateUrl(config: AppVersionConfig | null): string {
  const candidate = config?.androidUpdateUrl?.trim() ?? '';
  return candidate !== '' && isValidOptionalHttpsUrl(candidate)
    ? candidate
    : OFFICIAL_ANDROID_UPDATE_URL;
}

/**
 * Resolves the official update link opened by "TAPEZ ICI POUR METTRE À JOUR".
 * Always defaults to the official GitHub Releases page when not overridden.
 */
export function resolveOfficialUpdateUrl(config: AppVersionConfig | null): string {
  return resolveAndroidUpdateUrl(config);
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

export function evaluateVersionGate(
  fetchResult: VersionFetchResult,
  currentVersion = APP_VERSION,
  currentCode = APP_VERSION_CODE
): VersionGateState {
  if (!fetchResult.ok) {
    return { status: 'error', messageFr: fetchResult.messageFr };
  }
  if (fetchResult.config && isUpdateRequired(fetchResult.config, currentVersion, currentCode)) {
    return { status: 'update-required', config: fetchResult.config };
  }
  return { status: 'up-to-date', config: fetchResult.config };
}

function parseVersionCode(raw: unknown, fallback: number): number {
  let num: number | null = null;
  if (typeof raw === 'number' && Number.isFinite(raw)) {
    num = Math.round(raw);
  } else if (typeof raw === 'string' && /^\d+$/.test(raw.trim())) {
    num = Number.parseInt(raw.trim(), 10);
  }
  const safe = num !== null && Number.isFinite(num) ? num : fallback;
  return Math.max(1, Math.min(1_000_000, safe));
}

export function parseVersionDoc(data: Record<string, unknown> | undefined): AppVersionConfig | null {
  if (!data) return null;
  const latestVersion =
    typeof data.latestVersion === 'string' && data.latestVersion.trim()
      ? data.latestVersion.trim()
      : APP_VERSION;
  const minSupportedVersion =
    typeof data.minSupportedVersion === 'string' && data.minSupportedVersion.trim()
      ? data.minSupportedVersion.trim()
      : latestVersion;
  const latestVersionCode = parseVersionCode(data.latestVersionCode, APP_VERSION_CODE);
  const minSupportedVersionCode = parseVersionCode(data.minSupportedVersionCode, 1);
  const rawAndroidUrl =
    typeof data.androidUpdateUrl === 'string' ? data.androidUpdateUrl.trim() : '';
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

/**
 * Real-time listener on /app_config/version so already-open or signed-in tabs lock immediately
 * when an admin publishes a mandatory update.
 * Never trusts stale cached data to grant access.
 */
export function subscribeVersionConfig(
  callback: (result: VersionFetchResult) => void
): () => void {
  try {
    return onSnapshot(
      versionDocRef(),
      (snap) => {
        if (!snap.metadata.fromCache) {
          callback({
            ok: true,
            config: snap.exists() ? parseVersionDoc(snap.data() as Record<string, unknown>) : null,
          });
        } else if (snap.exists()) {
          // Emit cached config ONLY if it already forces an update (fail-safe blocking)
          const cachedCfg = parseVersionDoc(snap.data() as Record<string, unknown>);
          if (cachedCfg && isUpdateRequired(cachedCfg)) {
            callback({ ok: true, config: cachedCfg });
          }
        }
      },
      (err) => {
        console.warn('Version config listener error:', err);
        callback({
          ok: false,
          messageFr:
            'Impossible de vérifier la version officielle. Vérifiez votre connexion Internet.',
        });
      }
    );
  } catch (err) {
    console.warn('Failed to subscribe to version config:', err);
    callback({
      ok: false,
      messageFr: 'Impossible de contacter le serveur de mise à jour.',
    });
    return () => {};
  }
}

/**
 * Strict server-only version fetch (bypasses browser/IndexedDB cache) with timeout.
 */
export async function fetchVersionFromServer(): Promise<VersionFetchResult> {
  let timeoutId: number | undefined;
  const timeoutPromise = new Promise<never>((_, reject) => {
    timeoutId = window.setTimeout(() => {
      reject(new Error('timeout'));
    }, SERVER_CHECK_TIMEOUT_MS);
  });

  try {
    const snap = await Promise.race([getDocFromServer(versionDocRef()), timeoutPromise]);
    return {
      ok: true,
      config: snap.exists() ? parseVersionDoc(snap.data() as Record<string, unknown>) : null,
    };
  } catch (err) {
    const isTimeout = err instanceof Error && err.message === 'timeout';
    console.warn('Server version config check failed:', err);
    return {
      ok: false,
      messageFr: isTimeout
        ? 'La vérification de version a expiré. Vérifiez votre connexion puis réessayez.'
        : 'Impossible de vérifier la version officielle. Vérifiez votre connexion Internet.',
    };
  } finally {
    if (timeoutId !== undefined) window.clearTimeout(timeoutId);
  }
}

export async function fetchVersionConfigOnce(): Promise<AppVersionConfig | null> {
  const res = await fetchVersionFromServer();
  return res.ok ? res.config : null;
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
    minSupportedVersionCode: Math.max(
      1,
      Math.min(1_000_000, Math.round(config.minSupportedVersionCode || 1))
    ),
    androidUpdateUrl: androidUpdateUrl.slice(0, 500),
    webUpdateUrl: webUpdateUrl.slice(0, 500),
    forceUpdate: Boolean(config.forceUpdate),
    message: message.slice(0, 1000),
    updatedAt: serverTimestamp(),
  });
}

/**
 * Safely clears ONLY Service Worker caches (never localStorage, sessionStorage, or IndexedDB),
 * triggers a SW update check, and finishes quickly so navigation is never stalled.
 */
export async function refreshServiceWorkerCachesSafely(): Promise<void> {
  const task = (async () => {
    try {
      if ('serviceWorker' in navigator) {
        const registrations = await navigator.serviceWorker.getRegistrations();
        await Promise.all(
          registrations.map(async (reg) => {
            if (reg.waiting) reg.waiting.postMessage('SKIP_WAITING');
            try {
              await reg.update();
            } catch {
              // ignore update errors
            }
          })
        );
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
  })();

  await Promise.race([
    task,
    new Promise<void>((resolve) => window.setTimeout(resolve, 400)),
  ]);
}

/**
 * Refreshes cached Service Worker assets safely (preserving ALL user data)
 * and opens the official update URL (GitHub Releases by default).
 */
export async function performSafePwaUpdate(config: AppVersionConfig): Promise<void> {
  await refreshServiceWorkerCachesSafely();
  const targetUrl = resolveOfficialUpdateUrl(config);
  window.location.assign(targetUrl);
}
