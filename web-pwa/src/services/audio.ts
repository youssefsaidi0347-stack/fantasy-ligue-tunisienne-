import type { AudioPlaybackStatus, AudioPrefs } from '../types';

const FADE_MS = 850;
const FADE_STEPS = 18;

/**
 * Gestionnaire singleton audio Web (HTMLAudioElement).
 * - Utilise uniquement le fichier MP3 importé par l'utilisateur ou /audio/football_soccer_stadium.mp3
 *   s'il est ajouté au dossier public/audio/.
 * - Ne simule jamais de lecture et ne remplace pas la musique.
 * - Reste actif pendant toute la navigation SPA sans relancer la piste.
 * - Si Chrome bloque la lecture automatique, passe à l'état "blocked" afin d'afficher « Activer la musique ».
 */
class StadiumAudioController {
  private audio: HTMLAudioElement | null = null;
  private fadeTimer: number | null = null;
  private objectUrl: string | null = null;
  private targetVolume = 0.65;
  private status: AudioPlaybackStatus = 'missing';
  private listeners = new Set<(s: AudioPlaybackStatus) => void>();

  subscribe(fn: (s: AudioPlaybackStatus) => void) {
    this.listeners.add(fn);
    fn(this.status);
    return () => {
      this.listeners.delete(fn);
    };
  }

  private emit(s: AudioPlaybackStatus) {
    this.status = s;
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
    this.ensureElement(this.objectUrl);
    this.targetVolume = Math.min(1, Math.max(0, prefs.volumePercent / 100));
    if (prefs.enabled) {
      void this.playWithFade();
    } else {
      this.emit('disabled');
    }
  }

  async checkBundledAndStart(prefs: AudioPrefs) {
    this.targetVolume = Math.min(1, Math.max(0, prefs.volumePercent / 100));
    if (!this.audio) {
      try {
        const audioUrl = `${import.meta.env.BASE_URL}audio/football_soccer_stadium.mp3`;
        const res = await fetch(audioUrl, { method: 'HEAD' });
        if (!res.ok) {
          this.emit('missing');
          return;
        }
        this.ensureElement(audioUrl);
      } catch {
        this.emit('missing');
        return;
      }
    }
    if (!prefs.enabled) {
      this.emit('disabled');
      return;
    }
    await this.playWithFade();
  }

  private ensureElement(src: string) {
    if (!this.audio) {
      this.audio = new Audio();
      this.audio.loop = true;
      this.audio.preload = 'auto';
      this.audio.addEventListener('error', () => this.emit('error'));
    }
    if (this.audio.src !== src) {
      this.audio.src = src;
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
        if (!this.audio) {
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
    if (!this.audio || !this.audio.src) {
      this.emit('missing');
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
