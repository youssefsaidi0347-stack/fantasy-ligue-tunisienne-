import { useCallback, useEffect, useState } from 'react';

export interface BeforeInstallPromptEvent extends Event {
  prompt: () => Promise<void>;
  userChoice: Promise<{ outcome: 'accepted' | 'dismissed' }>;
}

export type InstallPlatform = 'ios-safari' | 'ios-other' | 'android' | 'desktop';

export type InstallPromptOutcome = 'accepted' | 'dismissed' | 'unavailable' | 'error';

export type InstallUnavailableReason =
  | 'dismissed'
  | 'in-app-browser'
  | 'ios'
  | 'unsupported-browser'
  | 'http-context'
  | 'waiting-browser';

interface RelatedInstalledApp {
  platform?: string;
  url?: string;
  id?: string;
}

declare global {
  interface Window {
    __deferredInstallPrompt?: BeforeInstallPromptEvent | null;
    __pwaInstalled?: boolean;
  }
  interface Navigator {
    standalone?: boolean;
    getInstalledRelatedApps?: () => Promise<RelatedInstalledApp[]>;
  }
}

// Module-level store synced with global early capture in index.html
let cachedDeferredPrompt: BeforeInstallPromptEvent | null =
  typeof window !== 'undefined' ? window.__deferredInstallPrompt ?? null : null;
let cachedInstalled = false;
let cachedLastOutcome: InstallPromptOutcome | null = null;

function syncFromWindow(): BeforeInstallPromptEvent | null {
  if (typeof window === 'undefined') return null;
  if (window.__pwaInstalled) {
    cachedInstalled = true;
    cachedDeferredPrompt = null;
    return null;
  }
  if (window.__deferredInstallPrompt) {
    cachedDeferredPrompt = window.__deferredInstallPrompt;
  }
  return cachedDeferredPrompt;
}

export function detectInstallPlatform(): InstallPlatform {
  if (typeof navigator === 'undefined') return 'desktop';
  const ua = navigator.userAgent || '';
  const platform = navigator.platform || '';
  const maxTouchPoints = navigator.maxTouchPoints || 0;

  const isIosDevice =
    /iPad|iPhone|iPod/i.test(ua) ||
    (platform === 'MacIntel' && maxTouchPoints > 1);

  if (isIosDevice) {
    const isOtherBrowser = /CriOS|FxiOS|EdgiOS|OPiOS|DuckDuckGo/i.test(ua);
    const isSafari = /Safari/i.test(ua) && !isOtherBrowser;
    return isSafari ? 'ios-safari' : 'ios-other';
  }

  if (/Android/i.test(ua)) {
    return 'android';
  }

  return 'desktop';
}

export function isInAppAndroidBrowser(): boolean {
  if (typeof navigator === 'undefined') return false;
  const ua = navigator.userAgent || '';
  return (
    /Android/i.test(ua) &&
    /FBAN|FBAV|Instagram|WhatsApp|Snapchat|Line\/|TikTok|Bytedance|;\s*wv\)|WebView/i.test(ua)
  );
}

export function isNonChromiumBrowser(): boolean {
  if (typeof navigator === 'undefined') return false;
  const ua = navigator.userAgent || '';
  const isFirefox = /Firefox|FxiOS/i.test(ua);
  const isDesktopSafari = /Safari/i.test(ua) && !/Chrome|Chromium|Edg|OPR|SamsungBrowser/i.test(ua);
  return isFirefox || isDesktopSafari;
}

export function isAppInstalled(): boolean {
  if (typeof window === 'undefined') return false;
  if (cachedInstalled || window.__pwaInstalled) return true;

  const standaloneMedia =
    typeof window.matchMedia === 'function' &&
    (window.matchMedia('(display-mode: standalone)').matches ||
      window.matchMedia('(display-mode: fullscreen)').matches ||
      window.matchMedia('(display-mode: minimal-ui)').matches);
  const iosStandalone = Boolean(navigator.standalone);
  const twaReferrer =
    typeof document !== 'undefined' &&
    document.referrer.startsWith('android-app://');

  return standaloneMedia || iosStandalone || twaReferrer;
}

export function detectUnavailableReason(
  platform: InstallPlatform,
  lastOutcome: InstallPromptOutcome | null
): InstallUnavailableReason {
  if (lastOutcome === 'dismissed') return 'dismissed';
  if (platform === 'ios-safari' || platform === 'ios-other') return 'ios';
  if (
    typeof window !== 'undefined' &&
    window.location.protocol !== 'https:' &&
    window.location.hostname !== 'localhost' &&
    window.location.hostname !== '127.0.0.1'
  ) {
    return 'http-context';
  }
  if (isInAppAndroidBrowser()) return 'in-app-browser';
  if (isNonChromiumBrowser()) return 'unsupported-browser';
  return 'waiting-browser';
}

export function getInstallSubtitle(
  platform: InstallPlatform,
  canPromptNative: boolean,
  isInstalled = false
): string {
  if (isInstalled) {
    return 'Application installée sur cet appareil';
  }
  switch (platform) {
    case 'ios-safari':
    case 'ios-other':
      return 'iPhone / iPad • Installation alternative via Safari';
    case 'android':
      return canPromptNative
        ? 'Android Chrome • Installation directe en 1 clic'
        : 'Android • Vérifier l’installation ou APK officiel';
    case 'desktop':
    default:
      return canPromptNative
        ? 'Ordinateur • Installation directe en plein écran'
        : 'Application Web installable (PWA)';
  }
}

export function usePwaInstall() {
  const [platform] = useState<InstallPlatform>(() => detectInstallPlatform());
  const [isInstalled, setIsInstalled] = useState<boolean>(() => isAppInstalled());
  const [isPrompting, setIsPrompting] = useState(false);
  const [deferredPrompt, setDeferredPrompt] = useState<BeforeInstallPromptEvent | null>(() =>
    syncFromWindow()
  );
  const [lastOutcome, setLastOutcome] = useState<InstallPromptOutcome | null>(
    () => cachedLastOutcome
  );

  const refreshInstallState = useCallback((): boolean => {
    const installed = isAppInstalled();
    if (installed) {
      cachedInstalled = true;
      cachedDeferredPrompt = null;
      if (typeof window !== 'undefined') {
        window.__deferredInstallPrompt = null;
        window.__pwaInstalled = true;
      }
      setIsInstalled(true);
      setDeferredPrompt(null);
      return false;
    }
    const promptEvent = syncFromWindow();
    setDeferredPrompt(promptEvent);
    return Boolean(promptEvent);
  }, []);

  useEffect(() => {
    // Sync immediately in case beforeinstallprompt fired before mount
    refreshInstallState();

    // Progressive enhancement: detect already-installed PWA via Chrome API if supported
    if (typeof navigator !== 'undefined' && typeof navigator.getInstalledRelatedApps === 'function') {
      navigator
        .getInstalledRelatedApps()
        .then((apps) => {
          if (Array.isArray(apps) && apps.length > 0) {
            cachedInstalled = true;
            cachedDeferredPrompt = null;
            if (typeof window !== 'undefined') {
              window.__pwaInstalled = true;
              window.__deferredInstallPrompt = null;
            }
            setIsInstalled(true);
            setDeferredPrompt(null);
          }
        })
        .catch(() => {});
    }

    const handleBeforeInstall = (e: Event) => {
      e.preventDefault();
      const promptEvent = e as BeforeInstallPromptEvent;
      cachedDeferredPrompt = promptEvent;
      if (typeof window !== 'undefined') {
        window.__deferredInstallPrompt = promptEvent;
      }
      cachedLastOutcome = null;
      setLastOutcome(null);
      setDeferredPrompt(promptEvent);
    };

    const handleEarlyReady = () => {
      const promptEvent = syncFromWindow();
      if (promptEvent) {
        cachedLastOutcome = null;
        setLastOutcome(null);
        setDeferredPrompt(promptEvent);
      }
    };

    const handleInstalled = () => {
      cachedInstalled = true;
      cachedDeferredPrompt = null;
      cachedLastOutcome = 'accepted';
      if (typeof window !== 'undefined') {
        window.__deferredInstallPrompt = null;
        window.__pwaInstalled = true;
      }
      setLastOutcome('accepted');
      setIsInstalled(true);
      setDeferredPrompt(null);
    };

    const media =
      typeof window !== 'undefined' && typeof window.matchMedia === 'function'
        ? window.matchMedia('(display-mode: standalone)')
        : null;
    const handleMediaChange = (e: MediaQueryListEvent) => {
      if (e.matches) {
        handleInstalled();
      }
    };

    window.addEventListener('beforeinstallprompt', handleBeforeInstall);
    window.addEventListener('fantasy-pwa-prompt-ready', handleEarlyReady);
    window.addEventListener('appinstalled', handleInstalled);
    window.addEventListener('fantasy-pwa-installed', handleInstalled);
    media?.addEventListener?.('change', handleMediaChange);

    return () => {
      window.removeEventListener('beforeinstallprompt', handleBeforeInstall);
      window.removeEventListener('fantasy-pwa-prompt-ready', handleEarlyReady);
      window.removeEventListener('appinstalled', handleInstalled);
      window.removeEventListener('fantasy-pwa-installed', handleInstalled);
      media?.removeEventListener?.('change', handleMediaChange);
    };
  }, [refreshInstallState]);

  const promptNativeInstall = useCallback(async (): Promise<InstallPromptOutcome> => {
    if (isAppInstalled()) {
      setIsInstalled(true);
      setDeferredPrompt(null);
      return 'accepted';
    }

    const activePrompt = syncFromWindow() ?? deferredPrompt;
    if (!activePrompt) {
      setDeferredPrompt(null);
      return 'unavailable';
    }

    setIsPrompting(true);
    try {
      await activePrompt.prompt();
      const choice = await activePrompt.userChoice;
      // Clear consumed event per spec — a BeforeInstallPromptEvent can only be used once
      cachedDeferredPrompt = null;
      if (typeof window !== 'undefined') {
        window.__deferredInstallPrompt = null;
      }
      setDeferredPrompt(null);

      if (choice.outcome === 'accepted') {
        cachedInstalled = true;
        cachedLastOutcome = 'accepted';
        if (typeof window !== 'undefined') {
          window.__pwaInstalled = true;
        }
        setIsInstalled(true);
        setLastOutcome('accepted');
        return 'accepted';
      }

      cachedLastOutcome = 'dismissed';
      setLastOutcome('dismissed');
      return 'dismissed';
    } catch {
      cachedDeferredPrompt = null;
      if (typeof window !== 'undefined') {
        window.__deferredInstallPrompt = null;
      }
      setDeferredPrompt(null);
      cachedLastOutcome = 'error';
      setLastOutcome('error');
      return 'error';
    } finally {
      setIsPrompting(false);
    }
  }, [deferredPrompt]);

  const canPromptNative = !isInstalled && Boolean(deferredPrompt);
  const unavailableReason = detectUnavailableReason(platform, lastOutcome);

  return {
    platform,
    isInstalled,
    isPrompting,
    canPromptNative,
    unavailableReason,
    lastOutcome,
    promptNativeInstall,
    refreshInstallState,
  };
}
