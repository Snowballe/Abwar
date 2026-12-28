// Hors ligne : tout le site est mis en cache à l'installation, puis servi depuis le cache.
// scripts/build-web.sh remplace la version par un hash du contenu : un site modifié installe un nouveau cache.
const VERSION = '__ABWAR_CACHE_VERSION__';
const CACHE = `abwar-${VERSION}`;

const CORE = [
  './',
  'index.html',
  'style.css',
  'app.js',
  'engine.js',
  'questions.json',
  'manifest.webmanifest',
  'icons/icon-192.png',
  'icons/icon-512.png',
  'icons/maskable-512.png',
  'icons/apple-touch-icon.png',
  'img/logo.webp',
  'img/title.webp',
  'img/iceberg.webp',
  'img/difficulty_easy.webp',
  'img/difficulty_medium.webp',
  'img/difficulty_hard.webp',
];

// cache: 'reload' : on contourne le cache HTTP, pour ne jamais mélanger deux versions du site.
const fresh = (url) => fetch(new Request(url, { cache: 'reload' })).then((r) => {
  if (!r.ok) throw new Error(`${url} : ${r.status}`);
  return r;
});

self.addEventListener('install', (event) => {
  event.waitUntil((async () => {
    const cache = await caches.open(CACHE);
    const responses = await Promise.all(CORE.map(fresh));
    await Promise.all(CORE.map((url, i) => cache.put(url, responses[i])));
    // Fonds des cartes : listés dans le paquet, pour que toute la partie marche sans réseau.
    const questions = await cache.match('questions.json').then((r) => r.json());
    const assets = [...new Set(questions.map((q) => q.backgroundAsset).filter(Boolean))];
    await Promise.all(assets.map((url) => fresh(url).then((r) => cache.put(url, r))));
    await self.skipWaiting();
  })());
});

self.addEventListener('activate', (event) => {
  event.waitUntil((async () => {
    const names = await caches.keys();
    await Promise.all(names.filter((n) => n.startsWith('abwar-') && n !== CACHE).map((n) => caches.delete(n)));
    await self.clients.claim();
  })());
});

self.addEventListener('fetch', (event) => {
  const request = event.request;
  if (request.method !== 'GET' || new URL(request.url).origin !== self.location.origin) return;
  event.respondWith((async () => {
    const cache = await caches.open(CACHE);
    const key = request.mode === 'navigate' ? './' : request;
    const hit = await cache.match(key, { ignoreSearch: true });
    if (hit) return hit;
    const response = await fetch(request);
    if (response.ok && response.type === 'basic') cache.put(request, response.clone());
    return response;
  })());
});
