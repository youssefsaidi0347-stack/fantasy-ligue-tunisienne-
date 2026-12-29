const CACHE_NAME = 'fantasy-l1-tn-v6';
const BASE = '/fantasy-ligue-tunisienne-/';
const APP_SHELL = [
  BASE,
  `${BASE}index.html`,
  `${BASE}manifest.json`,
  `${BASE}favicon.ico`,
  `${BASE}apple-touch-icon.png`,
  `${BASE}icons/icon-192.png`,
  `${BASE}icons/icon-512.png`,
  `${BASE}icons/icon-maskable-512.png`,
  `${BASE}icons/apple-touch-icon.png`,
  `${BASE}icons/favicon.ico`,
  `${BASE}icons/favicon-16x16.png`,
  `${BASE}icons/favicon-32x32.png`,
  `${BASE}icons/favicon-48x48.png`,
  `${BASE}icons/favicon-64.png`,
  `${BASE}icons/favicon-96x96.png`,
  `${BASE}images/hero_stadium.jpg`,
  `${BASE}images/league_banner.jpg`,
  `${BASE}logos/ligue1_logo.png`,
  `${BASE}logos/ic_club_est.png`,
  `${BASE}logos/ic_club_ca.png`,
  `${BASE}logos/ic_club_ess.png`,
  `${BASE}logos/ic_club_ob.png`,
  `${BASE}logos/ic_club_cab.png`,
  `${BASE}logos/ic_club_st.png`,
  `${BASE}logos/ic_club_css.png`,
  `${BASE}logos/ic_club_jso.png`,
  `${BASE}logos/ic_club_usmo.png`,
  `${BASE}logos/ic_club_usbg.png`,
  `${BASE}logos/ic_club_esz.png`,
  `${BASE}logos/ic_club_esm.png`,
  `${BASE}logos/ic_club_asm.png`,
  `${BASE}logos/ic_club_cshl.png`,
  `${BASE}logos/ic_club_eshs.png`,
  `${BASE}logos/ic_club_psse.png`,
];

self.addEventListener('install', (event) => {
  event.waitUntil(
    caches.open(CACHE_NAME).then((cache) => cache.addAll(APP_SHELL)).catch(() => {})
  );
  self.skipWaiting();
});

self.addEventListener('message', (event) => {
  if (event.data === 'SKIP_WAITING' || event.data?.type === 'SKIP_WAITING') {
    self.skipWaiting();
  }
});

self.addEventListener('activate', (event) => {
  event.waitUntil(
    caches.keys().then((keys) =>
      Promise.all(keys.filter((k) => k !== CACHE_NAME).map((k) => caches.delete(k)))
    )
  );
  self.clients.claim();
});

self.addEventListener('fetch', (event) => {
  const { request } = event;
  if (request.method !== 'GET') return;

  const url = new URL(request.url);

  // Live sports APIs: network-only so live scores are never stale
  if (
    url.hostname.includes('api-sports.io') ||
    url.hostname.includes('thesportsdb.com')
  ) {
    event.respondWith(fetch(request));
    return;
  }

  // Same-origin navigations: network-first with cached app shell fallback
  if (request.mode === 'navigate') {
    event.respondWith(
      fetch(request)
        .then((response) => {
          const clone = response.clone();
          caches.open(CACHE_NAME).then((cache) => cache.put(`${BASE}index.html`, clone));
          return response;
        })
        .catch(() => caches.match(`${BASE}index.html`))
    );
    return;
  }

  // Audio files with HTTP Range requests must go straight to network for Chrome Android playback
  if (url.origin === self.location.origin && (url.pathname.endsWith('.mp3') || request.headers.has('range'))) {
    event.respondWith(
      fetch(request).then((response) => response).catch(() => caches.match(request))
    );
    return;
  }

  // Static assets, logos, icons, images, JS/CSS bundles: cache-first with background refresh
  if (url.origin === self.location.origin) {
    event.respondWith(
      caches.match(request).then((cached) => {
        const networkFetch = fetch(request)
          .then((response) => {
            const contentType = (response.headers.get('content-type') || '').toLowerCase();
            if (response && response.status === 200 && !contentType.includes('text/html')) {
              const clone = response.clone();
              caches.open(CACHE_NAME).then((cache) => cache.put(request, clone));
            }
            return response;
          })
          .catch(() => cached);
        return cached || networkFetch;
      })
    );
  }
});
