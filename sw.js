// App shell: network first, so a new version shows up on the very next load;
// the cache is only the offline fallback. Streams and directories are never cached.
const CACHE = 'live-globe-v6';
const SHELL = ['./', 'index.html', 'style.css', 'plus.css', 'app.js', 'aliases.js', 'js/search.js', 'js/globe.js', 'js/fx.js', 'js/tvplus.js', 'js/library.js', 'js/discover.js', 'js/modes.js', 'js/boot.js', 'features.json', 'countries.js', 'data/catalog.json', 'manifest.json', 'vendor/qrcode.js',
  'vendor/d3.min.js', 'vendor/topojson-client.min.js', 'vendor/countries-110m.json',
  'fonts/heebo-hebrew-wght-normal.woff2', 'fonts/heebo-latin-wght-normal.woff2',
  'fonts/karantina-hebrew-700-normal.woff2', 'fonts/karantina-latin-700-normal.woff2',
  'icon-192.png', 'icon-512.png'];
const STATIC = /\/(vendor|fonts)\/|\.png$/; // files that never change between versions

self.addEventListener('install', e => e.waitUntil(caches.open(CACHE).then(c => c.addAll(SHELL)).then(() => self.skipWaiting())));
self.addEventListener('activate', e => e.waitUntil(
  caches.keys().then(keys => Promise.all(keys.filter(k => k.startsWith('live-globe-v') && k !== CACHE).map(k => caches.delete(k)))).then(() => self.clients.claim())));

self.addEventListener('fetch', e => {
  const url = new URL(e.request.url);
  if (e.request.method !== 'GET' || url.origin !== location.origin) return;
  e.respondWith(caches.open(CACHE).then(async cache => {
    const hit = await cache.match(e.request, { ignoreSearch: true });
    if (hit && STATIC.test(url.pathname)) return hit;
    try {
      const ctl = new AbortController(); const t = setTimeout(() => ctl.abort(), hit ? 4000 : 20000);
      const res = await fetch(e.request, { signal: ctl.signal, cache: 'no-cache' }); clearTimeout(t);
      if (res.ok) cache.put(e.request, res.clone());
      return res;
    } catch (err) { if (hit) return hit; throw err; }
  }));
});
