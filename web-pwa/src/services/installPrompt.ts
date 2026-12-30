import { useCallback, useEffect, useState } from 'react';

export interface BeforeInstallPromptEvent extends Event {
  prompt: () => Promise<void>;
  userChoice: Promise<{ outcome: 'accepted' | 'dismissed' }>;
}

export type InstallPlatform = 'ios-safari' | 'ios-other' | 'android' | 'desktop';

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

export function isAppInstalled(): boolean {
  if (typeof window === 'undefined') return false;
  const standaloneMedia =
    typeof window.matchMedia === 'function' &&
    (window.matchMedia('(display-mode: standalone)').matches ||
      window.matchMedia('(display-mode: fullscreen)').matches);
  const iosStandalone = Boolean(
    (navigator as Navigator & { standalone?: boolean }).standalone
  );
  const twaReferrer =
    typeof document !== 'undefined' &&
    document.referrer.startsWith('android-app://');

  return standaloneMedia || iosStandalone || twaReferrer;
}

export function getInstallSubtitle(
  platform: InstallPlatform,
  canPromptNative: boolean
): string {
  switch (platform) {
    case 'ios-safari':
      return 'iPhone / iPad • Ajouter à l’écran d’accueil via Safari';
    case 'ios-other':
      return 'iPhone / iPad • Ouvrez dans Safari pour installer l’app';
    case 'android':
      return canPromptNative
        ? 'Android • Installation rapide en plein écran'
        : 'Android • Installer via Chrome ou APK officiel';
    case 'desktop':
    default:
      return canPromptNative
        ? 'Bureau • Installer l’application en plein écran'
        : 'Installez Fantasy L1 TN sur votre écran d’accueil';
  }
}

export function usePwaInstall() {
  const [platform] = useState<InstallPlatform>(() => detectInstallPlatform());
  const [isInstalled, setIsInstalled] = useState<boolean>(() => isAppInstalled());
  const [deferredPrompt, setDeferredPrompt] =
    useState<BeforeInstallPromptEvent | null>(null);

  useEffect(() => {
    const handleBeforeInstall = (e: Event) => {
      e.preventDefault();
      setDeferredPrompt(e as BeforeInstallPromptEvent);
    };

    const handleInstalled = () => {
      setIsInstalled(true);
      setDeferredPrompt(null);
    };

    const media =
      typeof window !== 'undefined' && typeof window.matchMedia === 'function'
        ? window.matchMedia('(display-mode: standalone)')
        : null;
    const handleMediaChange = (e: MediaQueryListEvent) => {
      if (e.matches) {
        setIsInstalled(true);
        setDeferredPrompt(null);
      }
    };

    window.addEventListener('beforeinstallprompt', handleBeforeInstall);
    window.addEventListener('appinstalled', handleInstalled);
    media?.addEventListener?.('change', handleMediaChange);

    return () => {
      window.removeEventListener('beforeinstallprompt', handleBeforeInstall);
      window.removeEventListener('appinstalled', handleInstalled);
      media?.removeEventListener?.('change', handleMediaChange);
    };
  }, []);

  const promptNativeInstall = useCallback(async (): Promise<
    'accepted' | 'dismissed' | 'unavailable'
  > => {
    if (!deferredPrompt) return 'unavailable';
    await deferredPrompt.prompt();
    const choice = await deferredPrompt.userChoice;
    if (choice.outcome === 'accepted') {
      setIsInstalled(true);
      setDeferredPrompt(null);
    }
    return choice.outcome;
  }, [deferredPrompt]);

  return {
    platform,
    isInstalled,
    canPromptNative: Boolean(deferredPrompt),
    promptNativeInstall,
  };
}
