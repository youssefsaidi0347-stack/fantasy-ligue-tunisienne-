const CACHE_NAME = 'fantasy-l1-tn-v17';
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
  `${BASE}jerseys/ic_jersey_est.png`,
  `${BASE}jerseys/ic_jersey_ca.png`,
  `${BASE}jerseys/ic_jersey_ess.png`,
  `${BASE}jerseys/ic_jersey_ob.png`,
  `${BASE}jerseys/ic_jersey_cab.png`,
  `${BASE}jerseys/ic_jersey_st.png`,
  `${BASE}jerseys/ic_jersey_css.png`,
  `${BASE}jerseys/ic_jersey_jso.png`,
  `${BASE}jerseys/ic_jersey_usmo.png`,
  `${BASE}jerseys/ic_jersey_usbg.png`,
  `${BASE}jerseys/ic_jersey_esz.png`,
  `${BASE}jerseys/ic_jersey_esm.png`,
  `${BASE}jerseys/ic_jersey_asm.png`,
  `${BASE}jerseys/ic_jersey_cshl.png`,
  `${BASE}jerseys/ic_jersey_eshs.png`,
  `${BASE}jerseys/ic_jersey_psse.png`,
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
    caches
      .keys()
      .then((keys) =>
        Promise.all(keys.filter((k) => k !== CACHE_NAME).map((k) => caches.delete(k)))
      )
      .then(() => self.clients.claim())
      .then(() => self.clients.matchAll({ type: 'window', includeUncontrolled: true }))
      .then((clients) => {
        for (const client of clients) {
          client.postMessage({ type: 'SW_UPDATED', cache: CACHE_NAME });
        }
      })
  );
});

self.addEventListener('fetch', (event) => {
  const { request } = event;
  if (request.method !== 'GET') return;

  const url = new URL(request.url);

  // Never cache Firebase Auth, Firestore, version checks, or live sports APIs
  if (
    url.hostname.includes('firestore.googleapis.com') ||
    url.hostname.includes('firebase') ||
    url.hostname.includes('identitytoolkit.googleapis.com') ||
    url.hostname.includes('securetoken.googleapis.com') ||
    url.hostname.includes('api-sports.io') ||
    url.hostname.includes('thesportsdb.com')
  ) {
    event.respondWith(fetch(request));
    return;
  }

  // Same-origin navigations (index.html): strict network-first with no-store so stale HTML never bypasses mandatory updates
  if (request.mode === 'navigate') {
    event.respondWith(
      fetch(new Request(request, { cache: 'no-store' }))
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

  // JS and CSS bundles: network-first so online users ALWAYS run the latest mandatory update gate
  if (
    url.origin === self.location.origin &&
    (url.pathname.endsWith('.js') || url.pathname.endsWith('.css') || url.pathname.endsWith('.json'))
  ) {
    event.respondWith(
      fetch(new Request(request, { cache: 'no-cache' }))
        .then((response) => {
          const contentType = (response.headers.get('content-type') || '').toLowerCase();
          if (response && response.status === 200 && !contentType.includes('text/html')) {
            const clone = response.clone();
            caches.open(CACHE_NAME).then((cache) => cache.put(request, clone));
          }
          return response;
        })
        .catch(() => caches.match(request))
    );
    return;
  }

  // Static images/logos/icons: cache-first with background refresh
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
