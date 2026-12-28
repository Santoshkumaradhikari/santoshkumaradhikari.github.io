/* Nepal FM Radio: cache the page shell only, so the station list opens offline.
   Audio streams, other sites and other parts of this website are never cached. */
const CACHE = "nfm-app-v17";
const SHELL = ["./", "manifest.webmanifest", "icons/icon.svg", "icons/icon-192.png", "icons/icon-512.png", "icons/apple-180.png"];
self.addEventListener("install", e => {
  e.waitUntil(caches.open(CACHE).then(c => c.addAll(SHELL)).then(() => self.skipWaiting()));
});
self.addEventListener("activate", e => {
  e.waitUntil(caches.keys().then(keys => Promise.all(keys.filter(k => /^nfm-app-v\d+$/.test(k) && k !== CACHE).map(k => caches.delete(k)))).then(() => self.clients.claim()));
});
self.addEventListener("fetch", e => {
  const req = e.request, url = new URL(req.url);
  if (req.method !== "GET" || url.origin !== location.origin || req.headers.get("range")) return;
  const page = url.pathname === "/radio/" || url.pathname === "/radio/index.html";
  const key = page ? "./" : SHELL.find(p => new URL(p, self.registration.scope).pathname === url.pathname);
  if (!key) return;                                   // not part of the shell: straight to the network
  e.respondWith(fetch(req).then(res => {               // network first, so updates show at once
    if (res.ok && res.type === "basic") { const copy = res.clone(); e.waitUntil(caches.open(CACHE).then(c => c.put(key, copy))); }
    return res;
  }).catch(() => caches.open(CACHE).then(c => c.match(key)).then(r => r || Response.error())));
});
