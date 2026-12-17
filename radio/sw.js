/* Cache only the public radio directory shell; no streams or unrelated site routes. */
const CACHE = "nfm-app-v3";
const SHELL = ["./", "manifest.webmanifest", "icons/icon-192.png", "icons/icon-512.png", "config.js"];
self.addEventListener("install", e => {
  e.waitUntil(caches.open(CACHE).then(c => c.addAll(SHELL)).then(() => self.skipWaiting()));
});
self.addEventListener("activate", e => {
  e.waitUntil(caches.keys().then(keys => Promise.all(keys.filter(k => /^nfm-app-v\d+$/.test(k) && k !== CACHE).map(k => caches.delete(k)))).then(() => self.clients.claim()));
});
self.addEventListener("fetch", e => {
  const req = e.request, url = new URL(req.url);
  if (req.method !== "GET" || url.origin !== location.origin || !url.pathname.startsWith("/radio/") || req.headers.get("range")) return;
  const isPage = ["/radio/", "/radio/index.html"].includes(url.pathname);
  const cached = isPage ? "./" : req;
  e.respondWith(fetch(req).then(res => {
    if (res.ok && res.type === "basic") {
      const copy = res.clone();
      e.waitUntil(caches.open(CACHE).then(c => c.put(cached, copy)).catch(() => {}));
    }
    return res;
  }).catch(() => caches.open(CACHE).then(c => c.match(cached)).then(r => r || Response.error())));
});
