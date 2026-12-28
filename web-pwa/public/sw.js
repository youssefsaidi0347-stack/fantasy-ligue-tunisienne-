const CACHE_NAME = 'fantasy-l1-tn-v1';
const APP_SHELL = [
  '/',
  '/index.html',
  '/manifest.json',
  '/icons/icon-192.png',
  '/icons/icon-512.png',
  '/icons/icon-maskable-512.png',
  '/icons/apple-touch-icon.png',
  '/icons/favicon-64.png',
  '/logos/ligue1_logo.png',
  '/logos/ic_club_est.png',
  '/logos/ic_club_ca.png',
  '/logos/ic_club_ess.png',
  '/logos/ic_club_ob.png',
  '/logos/ic_club_cab.png',
  '/logos/ic_club_st.png',
  '/logos/ic_club_css.png',
  '/logos/ic_club_jso.png',
  '/logos/ic_club_usmo.png',
  '/logos/ic_club_usbg.png',
  '/logos/ic_club_esz.png',
  '/logos/ic_club_esm.png',
  '/logos/ic_club_asm.png',
  '/logos/ic_club_cshl.png',
  '/logos/ic_club_eshs.png',
  '/logos/ic_club_psse.png',
];

self.addEventListener('install', (event) => {
  event.waitUntil(
    caches.open(CACHE_NAME).then((cache) => cache.addAll(APP_SHELL)).catch(() => {})
  );
  self.skipWaiting();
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

  // Live sports APIs: network-only / network-first so scores are never falsely cached as live
  if (
    url.hostname.includes('api-sports.io') ||
    url.hostname.includes('thesportsdb.com')
  ) {
    event.respondWith(fetch(request));
    return;
  }

  // Same-origin navigations: network-first with cached app shell fallback for offline install
  if (request.mode === 'navigate') {
    event.respondWith(
      fetch(request)
        .then((response) => {
          const clone = response.clone();
          caches.open(CACHE_NAME).then((cache) => cache.put('/index.html', clone));
          return response;
        })
        .catch(() => caches.match('/index.html'))
    );
    return;
  }

  // Static assets, logos, icons, JS/CSS bundles: cache-first with background refresh
  if (url.origin === self.location.origin) {
    event.respondWith(
      caches.match(request).then((cached) => {
        const networkFetch = fetch(request)
          .then((response) => {
            if (response && response.status === 200) {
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
