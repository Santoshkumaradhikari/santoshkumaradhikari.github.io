/* The Investor's Canon app: offline support.
   Registered only when a reader opens the app or presses "Save the book" on the contents page,
   so other visitors are not affected.

   Three rules:
   1. The app's own files (app/) come from the copy saved with this version.
   2. Book files asked for with a fingerprint (?h=...) come from the saved book; a new fingerprint is a new file.
   3. Every other page of the book comes from the internet, and is kept as it is read. With no internet, the newest
      copy on the device is used.

   tools/build-app.py rewrites the next two lines. */
const SHELL_VERSION = "a7b88a42bf";
const SHELL_FILES = ["app.css", "app.js", "base.css", "charts.js", "content.css", "manifest.webmanifest", "fonts/mukta-devanagari-400-normal.woff2", "fonts/mukta-devanagari-600-normal.woff2", "fonts/mukta-latin-400-normal.woff2", "fonts/mukta-latin-600-normal.woff2", "fonts/mukta-latin-700-normal.woff2", "fonts/source-serif-4-italic.woff2", "fonts/source-serif-4-normal.woff2", "icons/apple-180.png", "icons/icon-192.png", "icons/icon-512.png", "icons/maskable-192.png", "icons/maskable-512.png"];

const BASE = new URL("./", self.location).pathname;      // /investors-canon/
const APP = BASE + "app/";
const SHELL = "canon-app-" + SHELL_VERSION;
const BOOK = "canon-book-verified-v2";          // saved by the reader, by fingerprint
const SEEN = "canon-seen";          // kept while reading the website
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

async function verified(req, mark) {
  if (!/^[0-9a-f]{10}$/.test(mark || "")) return new Response("Invalid book fingerprint", {status:400});
  const c = await caches.open(BOOK);
  const matches = async r => {
    if (!r || !r.ok) return false;
    const a = new Uint8Array(await crypto.subtle.digest("SHA-256", await r.clone().arrayBuffer()));
    return Array.from(a, x => ("0"+x.toString(16)).slice(-2)).join("").slice(0,10) === mark;
  };
  const saved = await c.match(req);
  if (await matches(saved)) return saved;
  if (saved) await c.delete(req);
  try {
    const fresh = await fetch(req);
    if (await matches(fresh)) return fresh;
  } catch (e) {}
  return new Response("This exact book revision is unavailable", {status:503,headers:{"Content-Type":"text/plain"}});
}
async function newestCopy(p) {
  const found = await Promise.all([BOOK, SEEN].map((n) => caches.open(n).then((c) => c.match(p, { ignoreSearch: true }))));
  const when = (r) => Date.parse(r.headers.get("date") || "") || 0;
  return found.filter(Boolean).sort((a, b) => when(b) - when(a))[0];
}

const NOT_SAVED = '<!DOCTYPE html><html lang="en"><meta charset="utf-8"><meta name="viewport" content="width=device-width">' +
  '<title>Not saved on this device</title><body style="font:18px/1.6 system-ui;max-width:32em;margin:15vh auto;padding:0 24px">' +
  '<h1 style="font-size:1.4em">This page is not saved on this device</h1><p>You are offline. Connect to the internet to open it, ' +
  'or go back to the saved chapters.</p><p><a href="' + BASE + 'index.html">Contents</a></p>';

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
    e.respondWith(verified(req, url.searchParams.get("h")));
    return;
  }
  if (!p.startsWith(BASE) && !/^\/site-navigation\.(css|js)$/.test(p)) return;
  const at = p === BASE ? BASE + "index.html" : p;
  const keep = /\.(html|css|js|json)$/.test(at)
    ? (r) => r.redirected ? null : caches.open(SEEN).then((c) => c.put(at, r)).catch(() => {}) : null;
  e.respondWith(netFirst(req, () => newestCopy(at), keep)
    .catch(() => req.mode === "navigate"
      ? new Response(NOT_SAVED, { status: 503, headers: { "Content-Type": "text/html; charset=utf-8" } })
      : Response.error()));
});
