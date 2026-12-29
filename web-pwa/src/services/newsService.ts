import {
  collection,
  doc,
  getDocs,
  limit,
  orderBy,
  query,
  serverTimestamp,
  setDoc,
} from 'firebase/firestore';
import type { NewsArticle, NewsCategory, NewsVerificationStatus } from '../types';
import { db } from './firebase';

const CACHE_KEY = 'fl1_news_cache_v1';
const CACHE_TIME_KEY = 'fl1_news_cache_time_v1';
const NOTIFIED_KEY = 'fl1_news_notified_v1';
const CACHE_TTL_MS = 15 * 60 * 1000;

const MOSAIQUE_RSS = 'https://www.mosaiquefm.net/fr/rss';
const GOOGLE_NEWS_RSS =
  'https://news.google.com/rss/search?q=' +
  encodeURIComponent(
    'Ligue 1 Tunisie football OR "Espérance de Tunis" OR "Club Africain" OR "Etoile du Sahel" OR "Club Sportif Sfaxien"'
  ) +
  '&hl=fr&gl=TN&ceid=TN:fr';

export const NEWS_CATEGORIES: Array<{ id: NewsCategory; label: string }> = [
  { id: 'ALL', label: 'TOUT' },
  { id: 'PLAYERS', label: 'JOUEURS' },
  { id: 'CLUBS', label: 'CLUBS' },
  { id: 'TRANSFERS', label: 'TRANSFERTS' },
  { id: 'INJURIES', label: 'BLESSURES' },
  { id: 'BREAKING', label: 'BREAKING NEWS' },
];

export const VERIFICATION_LABELS: Record<NewsVerificationStatus, string> = {
  CONFIRMED: 'OFFICIEL / CONFIRMÉ',
  RUMOR: 'RUMEUR',
  PRESS: 'SOURCE PRESSE',
};

function normalize(input: string): string {
  return input
    .normalize('NFD')
    .replace(/[\u0300-\u036f]/g, '')
    .toLowerCase();
}

const CLUB_MATCHERS: Array<[string, string[]]> = [
  ['CAB', ['ca bizertin', 'bizertin', 'bizerte', 'cab ']],
  ['EST', ['esperance', 'taraji', 'est ']],
  ['CA', ['club africain', 'ca ']],
  ['ESS', ['etoile du sahel', 'etoile sportive du sahel', 'ess ']],
  ['CSS', ['club sportif sfaxien', 'cs sfaxien', 'sfaxien', 'css ']],
  ['ST', ['stade tunisien']],
  ['USMO', ['us monastir', 'monastir', 'usmo']],
  ['OB', ['olympique de beja', 'olympique beja', 'beja']],
  ['USBG', ['ben guerdane', 'usbg']],
  ['ESZ', ['zarzis', 'esz ']],
  ['ESM', ['metlaoui', 'esm ']],
  ['ASM', ['as marsa', 'la marsa', 'avenir sportif de la marsa']],
  ['CSHL', ['hammam-lif', 'hammam lif', 'cshl']],
  ['ESHS', ['hammam-sousse', 'hammam sousse', 'eshs']],
  ['JSO', ['omrane', 'js omrane', 'jso ']],
  ['PSSE', ['soliman', 'as soliman', 'psse']],
];

const FOOTBALL_KEYWORDS = [
  'ligue 1', 'ligue1', 'ftf', 'championnat de tunisie', 'supercoupe',
  'coupe de tunisie', 'football', 'mercato', 'transfert', 'entraineur',
  'blessure', 'suspension', 'arbitrage', 'derby', 'journee', 'buteur',
  'contrat', 'prolongation', 'esperance', 'club africain', 'etoile du sahel',
  'cs sfaxien', 'stade tunisien', 'us monastir', 'ca bizertin', 'ben guerdane',
  'es zarzis', 'es metlaoui', 'olympique de beja', 'as marsa', 'js omrane',
  'as soliman', 'hammam-lif', 'hammam-sousse', 'caf', 'ligue des champions',
];

const INJURY_KEYWORDS = [
  'blessure', 'blesse', 'forfait', 'absent', 'indisponible', 'operation',
  'chirurgie', 'reeducation', 'suspendu', 'suspension', 'carton rouge',
  'sanction', 'infirmerie', 'incertain', 'disponibilite', 'entorse',
  'dechirure', 'ligament',
];

const TRANSFER_KEYWORDS = [
  'mercato', 'transfert', 'recrutement', 'recrue', 'signature', 'signe',
  'contrat', 'prolongation', 'prolonge', 'pret', 'depart', 'arrivee',
  'resiliation', 'resilie', 'courtise', 'cible', 'libre', 'renfort',
];

const PLAYER_KEYWORDS = [
  'joueur', 'attaquant', 'milieu', 'defenseur', 'gardien', 'buteur',
  'capitaine', 'entrainement', 'convocation', 'convoque', 'selection',
  'groupe', 'liste', 'reprise',
];

const CONFIRMED_KEYWORDS = [
  'officiel', 'officiellement', 'communique', 'ftf', 'confirme',
  'annonce', 'signe', 'prolonge', 'nomme', 'designe', 'suspendu',
  'sanction', 'resultat', 'vainqueur', "s'impose", 'match nul', 'fixe',
  'devoile', 'termine', 'qualifie',
];

const RUMOR_KEYWORDS = [
  'rumeur', 'piste', 'courtise', 'interesserait', 'pourrait',
  'vers un', 'approches', 'pourparlers', 'selon des sources',
  'en discussion', 'souhaiterait', 'envisage', 'possible',
];

const BREAKING_KEYWORDS = [
  'urgent', 'breaking', 'officiel :', 'limoge', 'demission',
  'rupture', 'grave blessure', 'forfait', 'sanction', 'exclu',
  'supercoupe', 'derby', 'crise', 'suspendu',
];

function isRelevantToTunisianFootball(title: string, description: string, categories: string[]): boolean {
  const catText = normalize(categories.join(' '));
  if (catText.includes('football')) return true;
  const text = normalize(`${title} ${description} `);
  return (
    FOOTBALL_KEYWORDS.some((kw) => text.includes(kw)) ||
    CLUB_MATCHERS.some(([, terms]) => terms.some((t) => text.includes(t)))
  );
}

function detectClubCode(title: string, description: string): string | null {
  const text = ` ${normalize(`${title} ${description}`)} `;
  const found = CLUB_MATCHERS.find(([, terms]) => terms.some((t) => text.includes(t)));
  return found ? found[0] : null;
}

function classifyCategory(title: string, description: string): Exclude<NewsCategory, 'ALL'> {
  const text = normalize(`${title} ${description}`);
  if (INJURY_KEYWORDS.some((kw) => text.includes(kw))) return 'INJURIES';
  if (TRANSFER_KEYWORDS.some((kw) => text.includes(kw))) return 'TRANSFERS';
  if (PLAYER_KEYWORDS.some((kw) => text.includes(kw))) return 'PLAYERS';
  return 'CLUBS';
}

function classifyVerification(title: string, description: string): NewsVerificationStatus {
  const text = normalize(`${title} ${description}`);
  if (RUMOR_KEYWORDS.some((kw) => text.includes(kw))) return 'RUMOR';
  if (CONFIRMED_KEYWORDS.some((kw) => text.includes(kw))) return 'CONFIRMED';
  return 'PRESS';
}

function isBreakingNews(title: string, description: string, publishedAtMillis: number): boolean {
  const ageMs = Date.now() - publishedAtMillis;
  if (ageMs > 48 * 60 * 60 * 1000) return false;
  const text = normalize(`${title} ${description}`);
  return BREAKING_KEYWORDS.some((kw) => text.includes(kw));
}

function stripHtml(raw: string): string {
  return raw
    .replace(/<[^>]*>/g, ' ')
    .replace(/&amp;/g, '&')
    .replace(/&quot;/g, '"')
    .replace(/&#39;/g, "'")
    .replace(/&apos;/g, "'")
    .replace(/&nbsp;/g, ' ')
    .replace(/&lt;/g, '<')
    .replace(/&gt;/g, '>')
    .replace(/\s+/g, ' ')
    .trim();
}

function extractImg(html: string): string | null {
  const m = html.match(/<img[^>]+src=["'](https:\/\/[^"']+)["']/i);
  return m?.[1] ?? null;
}

function splitTitleAndSource(title: string, fallbackSource: string): { title: string; source: string } {
  const idx = title.lastIndexOf(' - ');
  if (idx > 20 && title.length - idx <= 38) {
    return {
      title: title.slice(0, idx).trim(),
      source: title.slice(idx + 3).trim(),
    };
  }
  return { title, source: fallbackSource };
}

function hashId(input: string): string {
  let h = 2166136261;
  for (let i = 0; i < input.length; i += 1) {
    h ^= input.charCodeAt(i);
    h = Math.imul(h, 16777619);
  }
  return `rss_${(h >>> 0).toString(16)}`;
}

interface Rss2JsonResponse {
  status?: string;
  items?: Array<{
    title?: string;
    pubDate?: string;
    link?: string;
    thumbnail?: string;
    description?: string;
    enclosure?: { link?: string };
    categories?: string[];
  }>;
}

async function fetchRssViaBridge(
  rssUrl: string,
  defaultSource: string,
  filterStrictly: boolean
): Promise<{ articles: NewsArticle[]; rateLimited: boolean }> {
  const apiUrl = `https://api.rss2json.com/v1/api.json?rss_url=${encodeURIComponent(rssUrl)}`;
  const res = await fetch(apiUrl, { method: 'GET' });
  if (res.status === 429) {
    return { articles: [], rateLimited: true };
  }
  if (!res.ok) {
    return { articles: [], rateLimited: false };
  }
  const data = (await res.json()) as Rss2JsonResponse;
  if (data.status !== 'ok' || !Array.isArray(data.items)) {
    return { articles: [], rateLimited: false };
  }

  const parsed: NewsArticle[] = [];
  for (const item of data.items) {
    const cleanTitle = stripHtml(item.title || '');
    if (!cleanTitle) continue;
    const rawDesc = item.description || '';
    const cleanDesc = stripHtml(rawDesc);
    const cats = Array.isArray(item.categories) ? item.categories : [];

    if (filterStrictly && !isRelevantToTunisianFootball(cleanTitle, cleanDesc, cats)) {
      continue;
    }

    const { title, source } = splitTitleAndSource(cleanTitle, defaultSource);
    const parsedTime = item.pubDate ? Date.parse(item.pubDate.replace(' ', 'T') + (item.pubDate.includes('T') || item.pubDate.includes('Z') ? '' : 'Z')) : NaN;
    const publishedAtMillis = Number.isFinite(parsedTime) ? parsedTime : Date.now();
    const displayDesc =
      cleanDesc.toLowerCase() === title.toLowerCase() || cleanDesc.length < 18
        ? `Actualité relayée par ${source}.`
        : cleanDesc.slice(0, 320);

    const encLink = item.enclosure?.link?.trim();
    const thumb = item.thumbnail?.trim();
    const rawImg =
      (encLink && encLink.startsWith('https://') ? encLink : null) ||
      (thumb && thumb.startsWith('https://') ? thumb : null) ||
      extractImg(rawDesc);

    const link = (item.link || '').trim();
    const clubCode = detectClubCode(title, displayDesc);

    parsed.push({
      id: hashId(link || title),
      title,
      description: displayDesc,
      sourceName: source,
      sourceUrl: link.startsWith('https://') ? link : '',
      imageUrl: rawImg,
      publishedAtMillis,
      category: classifyCategory(title, displayDesc),
      verificationStatus: classifyVerification(title, displayDesc),
      isBreaking: isBreakingNews(title, displayDesc, publishedAtMillis),
      clubCode,
    });
  }

  return { articles: parsed, rateLimited: false };
}

async function fetchFirestoreAnnouncements(): Promise<NewsArticle[]> {
  const q = query(collection(db, 'news'), orderBy('publishedAt', 'desc'), limit(20));
  const snap = await getDocs(q);
  const items: NewsArticle[] = [];
  snap.forEach((docSnap) => {
    const d = docSnap.data();
    const title = typeof d.title === 'string' ? d.title.trim() : '';
    if (!title) return;
    const cat = typeof d.category === 'string' ? d.category : 'CLUBS';
    const validCat: Exclude<NewsCategory, 'ALL'> =
      cat === 'PLAYERS' || cat === 'CLUBS' || cat === 'TRANSFERS' || cat === 'INJURIES' || cat === 'BREAKING'
        ? cat
        : 'CLUBS';
    const ver = typeof d.verificationStatus === 'string' ? d.verificationStatus : 'CONFIRMED';
    const validVer: NewsVerificationStatus =
      ver === 'CONFIRMED' || ver === 'RUMOR' || ver === 'PRESS' ? ver : 'CONFIRMED';
    const pubTs = d.publishedAt as { toMillis?: () => number } | undefined;
    const publishedAtMillis = typeof pubTs?.toMillis === 'function' ? pubTs.toMillis() : Date.now();
    const srcUrl = typeof d.sourceUrl === 'string' && d.sourceUrl.startsWith('https://') ? d.sourceUrl : '';
    const imgUrl = typeof d.imageUrl === 'string' && d.imageUrl.startsWith('https://') ? d.imageUrl : null;

    items.push({
      id: `fs_${docSnap.id}`,
      title,
      description: typeof d.description === 'string' ? d.description.trim() : '',
      sourceName: typeof d.sourceName === 'string' && d.sourceName.trim() ? d.sourceName.trim() : 'Officiel',
      sourceUrl: srcUrl,
      imageUrl: imgUrl,
      publishedAtMillis,
      category: validCat,
      verificationStatus: validVer,
      isBreaking: Boolean(d.isBreaking),
      clubCode: typeof d.clubCode === 'string' && d.clubCode.trim() ? d.clubCode.trim() : null,
    });
  });
  return items;
}

function deduplicateAndSort(items: NewsArticle[]): NewsArticle[] {
  const seen = new Set<string>();
  return items
    .slice()
    .sort((a, b) => {
      if (b.publishedAtMillis !== a.publishedAtMillis) return b.publishedAtMillis - a.publishedAtMillis;
      if (a.verificationStatus === 'CONFIRMED' && b.verificationStatus !== 'CONFIRMED') return -1;
      if (b.verificationStatus === 'CONFIRMED' && a.verificationStatus !== 'CONFIRMED') return 1;
      return 0;
    })
    .filter((item) => {
      const normTitle = item.title.toLowerCase().replace(/[^a-z0-9]/g, '').slice(0, 48);
      const key = normTitle.length >= 12 ? normTitle : item.id;
      if (seen.has(key)) return false;
      seen.add(key);
      return true;
    })
    .slice(0, 50);
}

export function loadCachedNews(): NewsArticle[] {
  try {
    const raw = localStorage.getItem(CACHE_KEY);
    if (!raw) return [];
    const parsed = JSON.parse(raw);
    return Array.isArray(parsed) ? (parsed as NewsArticle[]) : [];
  } catch {
    return [];
  }
}

function getCacheTimestamp(): number {
  try {
    return Number(localStorage.getItem(CACHE_TIME_KEY) || 0);
  } catch {
    return 0;
  }
}

function saveCachedNews(articles: NewsArticle[]) {
  try {
    localStorage.setItem(CACHE_KEY, JSON.stringify(articles));
    localStorage.setItem(CACHE_TIME_KEY, String(Date.now()));
  } catch {
    // ignore storage quota errors
  }
}

export interface FetchNewsOutcome {
  articles: NewsArticle[];
  fromCache: boolean;
  sourceSummary: string;
  errorMessage: string | null;
}

export async function fetchNews(forceRefresh = false): Promise<FetchNewsOutcome> {
  const cached = loadCachedNews();
  const age = Date.now() - getCacheTimestamp();
  if (!forceRefresh && cached.length > 0 && age < CACHE_TTL_MS) {
    return {
      articles: cached,
      fromCache: true,
      sourceSummary: 'Mosaïque FM • Google Actualités TN • Officiel',
      errorMessage: null,
    };
  }

  const collected: NewsArticle[] = [];
  const sources: string[] = [];
  let hitRateLimit = false;

  // 1. Official admin-verified announcements from Firestore
  try {
    const official = await fetchFirestoreAnnouncements();
    if (official.length > 0) {
      collected.push(...official);
      sources.push('Officiel');
    }
  } catch (err) {
    console.warn('Firestore news fetch skipped:', err);
  }

  // 2. Authorized Tunisian football RSS feeds (via CORS bridge, no API key needed)
  const rssList: Array<{ url: string; label: string; strict: boolean }> = [
    { url: MOSAIQUE_RSS, label: 'Mosaïque FM', strict: true },
    { url: GOOGLE_NEWS_RSS, label: 'Actualités TN', strict: false },
  ];

  for (const feed of rssList) {
    try {
      const res = await fetchRssViaBridge(feed.url, feed.label, feed.strict);
      if (res.rateLimited) {
        hitRateLimit = true;
      } else if (res.articles.length > 0) {
        collected.push(...res.articles);
        sources.push(feed.label);
      }
    } catch (err) {
      console.warn(`RSS fetch failed for ${feed.label}:`, err);
    }
  }

  const merged = deduplicateAndSort(collected);
  if (merged.length > 0) {
    saveCachedNews(merged);
    return {
      articles: merged,
      fromCache: false,
      sourceSummary: Array.from(new Set(sources)).join(' • '),
      errorMessage: hitRateLimit
        ? 'Un flux RSS est temporairement limité — affichage des sources disponibles.'
        : null,
    };
  }

  if (cached.length > 0) {
    return {
      articles: cached,
      fromCache: true,
      sourceSummary: 'Cache vérifié',
      errorMessage: hitRateLimit
        ? 'Limite de requêtes atteinte — affichage du dernier flux vérifié en cache.'
        : 'Connexion indisponible — affichage du dernier flux vérifié en cache.',
    };
  }

  return {
    articles: [],
    fromCache: false,
    sourceSummary: 'Flux indisponibles',
    errorMessage: hitRateLimit
      ? 'Le service de flux RSS limite temporairement les requêtes. Réessayez dans quelques minutes.'
      : 'Impossible de charger les actualités en direct pour le moment.',
  };
}

export function notifyImportantNewsWeb(articles: NewsArticle[]) {
  if (typeof window === 'undefined' || !('Notification' in window)) return;
  if (Notification.permission !== 'granted') return;

  try {
    const raw = localStorage.getItem(NOTIFIED_KEY);
    const ids: string[] = raw ? (JSON.parse(raw) as string[]) : [];
    const seen = new Set(ids);
    const important = articles.filter((a) => a.isBreaking || a.category === 'INJURIES');

    if (seen.size === 0) {
      // Seed silently on first run so existing articles don't trigger spam
      const seeded = important.map((a) => a.id).slice(0, 100);
      localStorage.setItem(NOTIFIED_KEY, JSON.stringify(seeded));
      return;
    }

    const fresh = important.find((a) => !seen.has(a.id));
    if (!fresh) return;

    seen.add(fresh.id);
    localStorage.setItem(NOTIFIED_KEY, JSON.stringify(Array.from(seen).slice(-100)));

    const prefix = fresh.isBreaking ? 'BREAKING NEWS' : 'ACTUALITÉ IMPORTANTE';
    new Notification(`${prefix} • ${fresh.sourceName}`, {
      body: fresh.title,
      tag: fresh.id,
    });
  } catch {
    // ignore browser notification failures
  }
}

export async function publishVerifiedNewsAsAdmin(input: {
  title: string;
  description: string;
  sourceName: string;
  sourceUrl: string;
  imageUrl: string;
  category: Exclude<NewsCategory, 'ALL'>;
  verificationStatus: NewsVerificationStatus;
  isBreaking: boolean;
  clubCode?: string | null;
}): Promise<void> {
  const docId = `ann_${Date.now()}`;
  const payload: Record<string, unknown> = {
    title: input.title.trim().slice(0, 200),
    description: input.description.trim().slice(0, 2000),
    sourceName: input.sourceName.trim().slice(0, 100),
    sourceUrl: input.sourceUrl.trim().slice(0, 500),
    imageUrl: input.imageUrl.trim().slice(0, 500),
    category: input.category,
    verificationStatus: input.verificationStatus,
    isBreaking: input.isBreaking,
    publishedAt: serverTimestamp(),
    createdAt: serverTimestamp(),
  };
  const code = input.clubCode?.trim().toUpperCase();
  if (code) {
    payload.clubCode = code.slice(0, 10);
  }
  await setDoc(doc(db, 'news', docId), payload);
}
