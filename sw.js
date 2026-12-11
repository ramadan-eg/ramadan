const CACHE = 'ramadan-v41';
const ASSETS = ['./index.html', './engine.js', './manifest.webmanifest', './icon.svg', './icon-192.png', './icon-512.png', './fonts/cairo-400.woff2', './fonts/cairo-700.woff2', './fonts/amiri-400.woff2', './fonts/naskh-400.woff2'];

// Downloads must never be answered by the service worker. When the cached page
// answers an .apk link, the browser shows the app's HTML instead of saving the file.
const PASSTHROUGH = /\.(apk|aab|xapk|ipa|zip|dmg|exe)$/i;

// --- offline Quran -------------------------------------------------------
// The page fetches each surah once and keeps it in this cache. Warming the
// likely ones at install means the mushaf opens with no connection at all.
const QCACHE = 'ramadan-quran-v1'; // must match QCACHE in index.html: the page reads this cache itself
const QAPI = 'https://api.alquran.cloud/v1/surah/';
// pages 1-2 of the mushaf, where the khatma plan starts, then what people open
// on a Friday or in a hurry. Everything else warms in the background below.
const QFIRST = [1, 2, 36, 112, 113, 114];
// the rest, most-read first: يس، الكهف، الملك، الرحمن، then جزء عمّ, then the long ones
const QORDER = [...new Set([36, 18, 67, 55, 2, 1].concat(
  Array.from({ length: 114 - 78 + 1 }, (_, i) => 78 + i),
  Array.from({ length: 78 - 1 }, (_, i) => 1 + i)
))];

const qKey = (n) => new URL('./__quran/' + n, self.registration.scope).href;

function withTimeout(p, ms) {
  return Promise.race([p, new Promise((r) => setTimeout(r, ms))]);
}

async function warmSurah(n) {
  try {
    const c = await caches.open(QCACHE);
    const hit = await c.match(qKey(n));
    if (hit) {
      // an older warm stored the API's own «سُورَةُ …» title; replace those once
      const cur = await hit.clone().json().catch(() => null);
      if (cur && cur.name && !/^\u0633\u064f\u0648\u0631\u064e\u0629\u064f/.test(cur.name)) return false;
    }
    const r = await fetch(QAPI + n + '/quran-uthmani', { cache: 'no-store' });
    if (!r.ok) return false;
    const j = await r.json();
    const ayahs = j.data.ayahs.map((a) => ({ i: a.numberInSurah, t: a.text }));
    // the page prints this name after «سورة», and the API already starts it with «سُورَةُ»
    const name = String(j.data.name || '').replace(/^\u0633\u064f\u0648\u0631\u064e\u0629\u064f\s*/u, '').trim();
    const body = JSON.stringify({ n: n, name: name || j.data.name, ayahs: ayahs });
    await c.put(qKey(n), new Response(body, { headers: { 'content-type': 'application/json' } }));
    return true;
  } catch (e) { return false; /* offline or API down: the page falls back to its own fetch */ }
}


let warmCursor = 0;

// Chrome stops a service worker when it has been idle, so a single long loop
// cannot be relied on to finish 114 surahs. Every page open nudges the next
// batch along instead, which also keeps the traffic gentle.
async function warmBatch(limit) {
  const c = self.navigator && self.navigator.connection;
  if (c && (c.saveData || c.effectiveType === 'slow-2g' || c.effectiveType === '2g')) return;
  let done = 0, tries = 0;
  while (warmCursor < QORDER.length && done < limit && tries < 400) {
    // a surah already in the cache does not use up the batch
    if (await warmSurah(QORDER[warmCursor++])) done++;
    tries++;
    await new Promise((r) => setTimeout(r, 400));
  }
}

async function warmRest() {
  if (self.navigator && self.navigator.onLine === false) return;
  await new Promise((r) => setTimeout(r, 4000)); // let the page paint first
  await warmBatch(QORDER.length);
}

self.addEventListener('install', (e) => {
  e.waitUntil((async () => {
    const c = await caches.open(CACHE);
    await c.addAll(ASSETS);
    // best effort and capped: a slow or down API must not hold the install open
    await withTimeout(Promise.all(QFIRST.map(warmSurah)), 8000);
    await self.skipWaiting();
  })());
});

self.addEventListener('activate', (e) => {
  e.waitUntil((async () => {
    const keys = await caches.keys();
    await Promise.all(keys.filter((k) => k !== CACHE && k !== QCACHE).map((k) => caches.delete(k)));
    await self.clients.claim();
  })());
  // fire and forget: resumes on the next activate if the worker is stopped first
  warmRest();
});

self.addEventListener('fetch', (e) => {
  const req = e.request;
  if (req.method !== 'GET') return;
  const url = new URL(req.url);
  if (url.origin !== self.location.origin) return;
  if (PASSTHROUGH.test(url.pathname)) return;
  // pages: try the network first so a new version shows up on the next open,
  // fall back to the cached copy when offline.
  if (req.mode === 'navigate') {
    e.waitUntil(warmBatch(8));
    e.respondWith(
      fetch(req).then((res) => {
        const copy = res.clone();
        caches.open(CACHE).then((c) => c.put('./index.html', copy)).catch(() => {});
        return res;
      }).catch(() => caches.match('./index.html', { ignoreSearch: true }))
    );
    return;
  }
  e.respondWith(
    caches.match(req, { ignoreSearch: true }).then((hit) => {
      if (hit) return hit;
      return fetch(req).then((res) => {
        const copy = res.clone();
        caches.open(CACHE).then((c) => c.put(req, copy)).catch(() => {});
        return res;
      }).catch(() => caches.match('./index.html', { ignoreSearch: true }));
    })
  );
});

self.addEventListener('notificationclick', (e) => {
  e.notification.close();
  e.waitUntil(
    self.clients.matchAll({ type: 'window', includeUncontrolled: true }).then((list) => {
      for (const c of list) { if ('focus' in c) return c.focus(); }
      if (self.clients.openWindow) return self.clients.openWindow('./');
    })
  );
});
