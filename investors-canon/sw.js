/* The Investor's Canon app: offline support.
   Registered only by app/index.html, so visitors who never open the app are not affected.

   Three rules:
   1. The app's own files (app/) come from the copy saved with this version.
   2. Book files asked for with a fingerprint (?h=...) come from the saved book; a new fingerprint is a new file.
   3. Every other page of the book comes from the internet, and from the saved book only when there is no answer.

   tools/build-app.py rewrites the next two lines. */
const SHELL_VERSION = "0910dbc48b";
const SHELL_FILES = ["app.css", "app.js", "base.css", "charts.js", "content.css", "manifest.webmanifest", "fonts/mukta-devanagari-400-normal.woff2", "fonts/mukta-devanagari-600-normal.woff2", "fonts/mukta-latin-400-normal.woff2", "fonts/mukta-latin-600-normal.woff2", "fonts/mukta-latin-700-normal.woff2", "fonts/source-serif-4-italic.woff2", "fonts/source-serif-4-normal.woff2", "icons/apple-180.png", "icons/icon-192.png", "icons/icon-512.png", "icons/maskable-192.png", "icons/maskable-512.png"];

const BASE = new URL("./", self.location).pathname;      // /investors-canon/
const APP = BASE + "app/";
const SHELL = "canon-app-" + SHELL_VERSION;
const BOOK = "canon-book";
const WAIT = 5000;

self.addEventListener("install", (e) => {
  e.waitUntil(caches.open(SHELL).then((c) => c.addAll(
    [APP].concat(SHELL_FILES.map((f) => APP + f), [APP + "book.json", APP + "find.json"])
      .map((u) => new Request(u, { cache: "reload" })))));
});

self.addEventListener("activate", (e) => {
  e.waitUntil(caches.keys()
    .then((keys) => Promise.all(keys.filter((k) => k.startsWith("canon-app-") && k !== SHELL).map((k) => caches.delete(k))))
    .then(() => self.clients.claim()));
});

self.addEventListener("message", (e) => { if (e.data === "update") self.skipWaiting(); });

function fromNet(req, ms) {
  return new Promise((ok, no) => {
    const t = setTimeout(() => no(new Error("slow")), ms);
    fetch(req).then((r) => { clearTimeout(t); ok(r); }, (x) => { clearTimeout(t); no(x); });
  });
}

/* internet first; the saved copy when the internet is missing or too slow */
async function netFirst(req, find, save) {
  const saved = await find();
  try {
    const r = await (saved ? fromNet(req, WAIT) : fetch(req));
    if (r.ok) { if (save) await save(r.clone()); return r; }
    return saved || r;
  } catch (x) {
    if (saved) return saved;
    throw x;
  }
}

const NOT_SAVED = '<!DOCTYPE html><html lang="en"><meta charset="utf-8"><meta name="viewport" content="width=device-width">' +
  '<title>Not saved on this device</title><body style="font:18px/1.6 system-ui;max-width:32em;margin:15vh auto;padding:0 24px">' +
  '<h1 style="font-size:1.4em">This page is not saved on this device</h1><p>You are offline. Connect to the internet to open it, ' +
  'or go back to the app and read the saved chapters.</p><p><a href="' + APP + '">Open the app</a></p>';

self.addEventListener("fetch", (e) => {
  const req = e.request, url = new URL(req.url);
  if (req.method !== "GET" || url.origin !== self.location.origin) return;
  const p = url.pathname;

  if (p.startsWith(APP)) {
    const name = p.slice(APP.length);
    if (name === "" || name === "index.html") {
      e.respondWith(caches.open(SHELL).then((c) => c.match(APP)).then((r) => r || fetch(req)));
    } else if (name === "book.json" || name === "find.json") {
      e.respondWith(caches.open(SHELL).then((c) =>
        netFirst(new Request(p, { cache: "no-cache" }), () => c.match(p), (r) => c.put(p, r))));
    } else {
      e.respondWith(caches.open(SHELL).then((c) => c.match(p)).then((r) => r || fetch(req)));
    }
    return;
  }
  if (url.searchParams.has("h")) {
    e.respondWith(caches.open(BOOK).then((c) => c.match(req)).then((r) => r || fetch(req)));
    return;
  }
  if (!p.startsWith(BASE) && !/^\/site-navigation\.(css|js)$/.test(p)) return;
  e.respondWith(netFirst(req, () => caches.open(BOOK).then((c) => c.match(p, { ignoreSearch: true })))
    .catch(() => req.mode === "navigate"
      ? new Response(NOT_SAVED, { status: 503, headers: { "Content-Type": "text/html; charset=utf-8" } })
      : Response.error()));
});
