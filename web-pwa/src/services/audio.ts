import type { AudioPlaybackStatus, AudioPrefs } from '../types';

const FADE_MS = 850;
const FADE_STEPS = 18;

export const BUNDLED_AUDIO_FILENAME = 'football_soccer_stadium.mp3';
export const BUNDLED_AUDIO_TITLE = 'Football Soccer Stadium Background Music';

/**
 * Gestionnaire singleton audio Web (HTMLAudioElement).
 * - Utilise uniquement le fichier MP3 réel importé par l'utilisateur ou
 *   `${BASE_URL}audio/football_soccer_stadium.mp3` lorsqu'il est présent dans public/audio/.
 * - Vérifie le Content-Type réel (n'accepte jamais une page HTML de fallback SPA).
 * - Empêche toute lecture en double (instance unique + verrou d'initialisation).
 * - Continue pendant toute la navigation SPA sans relancer la piste.
 * - Gère le blocage autoplay Chrome/Android via le bouton « Activer la musique »
 *   et un déverrouillage unique au premier geste utilisateur.
 */
class StadiumAudioController {
  private audio: HTMLAudioElement | null = null;
  private fadeTimer: number | null = null;
  private objectUrl: string | null = null;
  private targetVolume = 0.65;
  private enabled = true;
  private status: AudioPlaybackStatus = 'missing';
  private listeners = new Set<(s: AudioPlaybackStatus) => void>();
  private initPromise: Promise<void> | null = null;
  private unlockBound = false;

  private readonly handleFirstGesture = () => {
    this.removeUnlockListeners();
    if (this.enabled && this.hasSource() && this.audio?.paused) {
      void this.playWithFade();
    }
  };

  private attachUnlockListeners() {
    if (this.unlockBound || typeof window === 'undefined') return;
    this.unlockBound = true;
    window.addEventListener('pointerdown', this.handleFirstGesture, { passive: true, once: true });
    window.addEventListener('keydown', this.handleFirstGesture, { passive: true, once: true });
  }

  private removeUnlockListeners() {
    if (!this.unlockBound || typeof window === 'undefined') return;
    this.unlockBound = false;
    window.removeEventListener('pointerdown', this.handleFirstGesture);
    window.removeEventListener('keydown', this.handleFirstGesture);
  }

  subscribe(fn: (s: AudioPlaybackStatus) => void) {
    this.listeners.add(fn);
    fn(this.status);
    return () => {
      this.listeners.delete(fn);
    };
  }

  private emit(s: AudioPlaybackStatus) {
    this.status = s;
    if (s === 'blocked' && this.enabled) {
      this.attachUnlockListeners();
    } else if (s === 'playing' || s === 'disabled' || s === 'missing') {
      this.removeUnlockListeners();
    }
    this.listeners.forEach((fn) => fn(s));
  }

  getStatus(): AudioPlaybackStatus {
    return this.status;
  }

  hasSource(): boolean {
    return Boolean(this.audio && this.audio.src);
  }

  loadImportedFile(file: File, prefs: AudioPrefs) {
    if (this.objectUrl) {
      URL.revokeObjectURL(this.objectUrl);
    }
    this.objectUrl = URL.createObjectURL(file);
    this.enabled = prefs.enabled;
    this.targetVolume = Math.min(1, Math.max(0, prefs.volumePercent / 100));
    this.ensureElement(this.objectUrl);
    if (prefs.enabled) {
      void this.playWithFade();
    } else {
      this.pauseWithFade(true);
    }
  }

  checkBundledAndStart(prefs: AudioPrefs): Promise<void> {
    this.enabled = prefs.enabled;
    this.targetVolume = Math.min(1, Math.max(0, prefs.volumePercent / 100));
    if (this.initPromise) {
      return this.initPromise;
    }
    this.initPromise = this.runBundledCheck(prefs).finally(() => {
      this.initPromise = null;
    });
    return this.initPromise;
  }

  private async runBundledCheck(prefs: AudioPrefs) {
    // Never restart or overwrite an already loaded track
    if (this.hasSource()) {
      if (!prefs.enabled) {
        this.emit('disabled');
        return;
      }
      if (this.audio && !this.audio.paused) {
        this.audio.volume = this.targetVolume;
        this.emit('playing');
        return;
      }
      await this.playWithFade();
      return;
    }

    try {
      const audioUrl = `${import.meta.env.BASE_URL}audio/${BUNDLED_AUDIO_FILENAME}`;
      const res = await fetch(audioUrl, { method: 'HEAD' });
      const contentType = (res.headers.get('content-type') || '').toLowerCase();
      const isValidAudio =
        res.ok &&
        !contentType.includes('text/html') &&
        (contentType.includes('audio/') ||
          contentType.includes('application/octet-stream') ||
          contentType === '');

      if (!isValidAudio) {
        this.emit('missing');
        return;
      }
      this.ensureElement(audioUrl);
    } catch {
      this.emit('missing');
      return;
    }

    if (!prefs.enabled) {
      this.emit('disabled');
      return;
    }
    await this.playWithFade();
  }

  private ensureElement(src: string) {
    if (!this.audio) {
      const el = new Audio();
      el.loop = true;
      el.preload = 'auto';
      el.setAttribute('playsinline', '');
      el.addEventListener('error', () => this.emit('error'));
      el.addEventListener('playing', () => this.emit('playing'));
      this.audio = el;
    }
    // Resolve relative URLs before comparing to avoid reloading the same track
    const resolved = new URL(src, window.location.href).href;
    if (this.audio.src !== resolved) {
      this.audio.src = resolved;
    }
  }

  private clearFade() {
    if (this.fadeTimer !== null) {
      window.clearInterval(this.fadeTimer);
      this.fadeTimer = null;
    }
  }

  setVolume(volumePercent: number) {
    this.targetVolume = Math.min(1, Math.max(0, volumePercent / 100));
    this.clearFade();
    if (this.audio && !this.audio.paused) {
      this.audio.volume = this.targetVolume;
    }
  }

  async playWithFade() {
    this.enabled = true;
    if (!this.audio || !this.audio.src) {
      this.emit('missing');
      return;
    }
    this.clearFade();
    if (!this.audio.paused) {
      this.audio.volume = this.targetVolume;
      this.emit('playing');
      return;
    }
    try {
      this.audio.volume = 0;
      await this.audio.play();
      this.emit('playing');
      let step = 0;
      this.fadeTimer = window.setInterval(() => {
        step += 1;
        if (!this.audio || this.audio.paused) {
          this.clearFade();
          return;
        }
        this.audio.volume = Math.min(this.targetVolume, this.targetVolume * (step / FADE_STEPS));
        if (step >= FADE_STEPS) {
          this.audio.volume = this.targetVolume;
          this.clearFade();
        }
      }, FADE_MS / FADE_STEPS);
    } catch (err) {
      const name = err instanceof Error ? err.name : '';
      if (name === 'NotAllowedError') {
        this.emit('blocked');
      } else {
        this.emit('error');
      }
    }
  }

  pauseWithFade(markDisabled = false) {
    if (markDisabled) {
      this.enabled = false;
      this.removeUnlockListeners();
    }
    if (!this.audio || !this.audio.src) {
      this.emit(markDisabled ? 'disabled' : 'missing');
      return;
    }
    this.clearFade();
    if (this.audio.paused) {
      this.emit(markDisabled ? 'disabled' : 'paused');
      return;
    }
    const startVol = this.audio.volume;
    let step = FADE_STEPS;
    this.fadeTimer = window.setInterval(() => {
      step -= 1;
      if (!this.audio) {
        this.clearFade();
        return;
      }
      this.audio.volume = Math.max(0, startVol * (step / FADE_STEPS));
      if (step <= 0) {
        this.audio.pause();
        this.clearFade();
        this.emit(markDisabled ? 'disabled' : 'paused');
      }
    }, FADE_MS / FADE_STEPS);
  }
}

export const stadiumAudio = new StadiumAudioController();
