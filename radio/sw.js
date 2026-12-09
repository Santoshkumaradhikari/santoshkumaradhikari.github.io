/* Nepal FM Radio – small service worker.
   It keeps a copy of the radio page so the app opens even on a weak connection.
   It never touches the radio streams themselves (they come from other websites). */
const CACHE = "nfm-app-v1";
const SHELL = ["./", "manifest.webmanifest", "icons/icon-192.png", "icons/icon-512.png", "config.js"];

self.addEventListener("install", e => {
  e.waitUntil(caches.open(CACHE).then(c => c.addAll(SHELL)).catch(() => {}));
  self.skipWaiting();
});
self.addEventListener("activate", e => {
  e.waitUntil(caches.keys().then(keys => Promise.all(keys.filter(k => k !== CACHE).map(k => caches.delete(k)))).then(() => self.clients.claim()));
});
self.addEventListener("fetch", e => {
  const req = e.request, url = new URL(req.url);
  if (req.method !== "GET" || url.origin !== location.origin || !url.pathname.startsWith("/radio/")) return;
  if (req.headers.get("range")) return;
  /* Network first, so the station list is always the newest; the saved copy is only a fallback. */
  e.respondWith(
    fetch(req).then(res => {
      if (res && res.ok && res.type === "basic") { const copy = res.clone(); caches.open(CACHE).then(c => c.put(req.mode === "navigate" ? "./" : req, copy)); }
      return res;
    }).catch(() => caches.match(req.mode === "navigate" ? "./" : req).then(r => r || caches.match("./")))
  );
});
