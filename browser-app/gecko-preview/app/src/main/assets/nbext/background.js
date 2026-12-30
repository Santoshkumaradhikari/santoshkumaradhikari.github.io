"use strict";
// Nepal Browser GeckoView preview: background page of the built-in page-tools extension.
// Every request a page makes is checked by the app's own Shields engine (the release's Shields.decide), the same
// one Nepal Browser 1.9.0-beta.28 uses in WebView's shouldInterceptRequest. Nothing is sent anywhere but the app.

const APP = "browser";
let config = { level: 0, noImages: false };
let port = null;
const cache = new Map();          // tab, document, resource type, URL -> bounded, expiring decision
const CACHE_MAX = 4000;
const CACHE_TTL_MS = 2000;
let policyEpoch = 0;
const docEpochs = new Map();
function invalidateDecisions() { policyEpoch++; cache.clear(); }
function tabEpoch(id) { return docEpochs.get(id) || 0; }
function advanceTab(id) { docEpochs.set(id, tabEpoch(id) + 1); }

function connect() {
  try {
    port = browser.runtime.connectNative(APP);
    port.onMessage.addListener(m => {
      if (m && m.type === "config") { config = m; invalidateDecisions(); syncYouTubeCleaner(m.ytClean !== false); resetScriptlets(); syncTor(m); syncWebRTC(m.webrtc); syncDeAmp(m.amp !== false); syncConsent(m); syncTorCircuits(m); syncFarble(m); }
    });
    port.onDisconnect.addListener(() => { port = null; invalidateDecisions(); setTimeout(connect, 1000); });
    port.postMessage({ type: "ready" });
  } catch (e) { port = null; setTimeout(connect, 2000); }
}
connect();

function hostOf(u) {
  try { return new URL(u).hostname; } catch (e) { return ""; }
}

function pageOf(d) {
  if (d.frameAncestors && d.frameAncestors.length) return d.frameAncestors[d.frameAncestors.length - 1].url;
  return d.documentUrl || d.originUrl || "";
}

// Nepal Shield: stand-in files the app's engine may name for $redirect rules (nbext/war/).
const WAR = new Set(["1x1.gif", "2x2.png", "3x2.png", "32x32.png", "noop.js", "noop.txt", "noop.html", "noop.css", "noop.json", "empty", "noop-0.1s.mp3", "noop-1s.mp4", "noop-vmap1.xml"]);
// The app answers with a reason number, or JSON for a replacement file or a cleaned address.
function verdict(r) {
  if (typeof r === "string" && r.charAt(0) === "{") {
    try {
      const o = JSON.parse(r);
      return { reason: o.reason | 0, redirect: WAR.has(o.redirect) ? o.redirect : "", url: typeof o.url === "string" ? o.url : "" };
    } catch (e) { }
  }
  return { reason: r | 0, redirect: "", url: "" };
}
// $removeparam may only drop parameters: same scheme and host, http(s) only.
function safeRewrite(a, b) {
  try {
    const x = new URL(a), y = new URL(b);
    if (!/^https?:$/.test(y.protocol) || x.protocol !== y.protocol || x.host !== y.host
        || x.pathname !== y.pathname || x.hash !== y.hash || x.username || x.password || y.username || y.password) return false;
    const before = x.search.slice(1).split("&").filter(Boolean), after = y.search.slice(1).split("&").filter(Boolean);
    if (before.some(v => /^(?:sig(?:nature)?|token|auth|expires|policy|x-amz-[^=]+|x-goog-[^=]+)=/i.test(v))) return false;
    // Only drop raw parameter pairs, never change or add values or reorder a URL.
    let i = 0;
    for (const v of after) { while (i < before.length && before[i] !== v) i++; if (i === before.length) return false; i++; }
    return after.length < before.length;
  }
  catch (e) { return false; }
}

function remember(key, reason) {
  if (cache.size >= CACHE_MAX) cache.delete(cache.keys().next().value);
  cache.set(key, { reason, expires: Date.now() + CACHE_TTL_MS });
}

function report(d, page, v) {
  if (typeof v !== "object" || !v) v = { reason: v | 0, redirect: "", url: "" };
  if (v.reason) {
    if (port && d.tabId >= 0) port.postMessage({ type: "blocked", tabId: d.tabId, page: page, host: hostOf(d.url), reason: v.reason, kind: d.type });
    // A blank file of the same kind keeps pages that wait for the ad script working ($redirect rules).
    if (v.redirect) return { redirectUrl: browser.runtime.getURL("war/" + v.redirect) };
    return { cancel: true };
  }
  if (v.url && v.url !== d.url && /^(GET|HEAD)$/i.test(d.method || "GET") && safeRewrite(d.url, v.url)) return { redirectUrl: v.url };
  return {};
}

let degraded = false;
function filterFailed() {
  if (!degraded) { degraded = true; try { if (port) port.postMessage({type:"filter-degraded"}); } catch (_) {} }
  return config.level >= 3 ? {cancel:true} : {};
}
function filterHealthy() {
  if (degraded) { degraded = false; try { if (port) port.postMessage({type:"filter-healthy"}); } catch (_) {} }
}
browser.webRequest.onBeforeRequest.addListener(d => decideRequest(d, 0), { urls: ["<all_urls>"] }, ["blocking"]);
function decideRequest(d, tries) {
  if (torOn === true && !(d.incognito === false && Number.isInteger(d.tabId) && d.tabId >= 0) && !torPrivacyReady) return {cancel:true};
  if (d.type === "main_frame") return {};
  let page = pageOf(d);
  if (!/^(https?|wss?):/.test(d.url)) return {};
  // A page address that is not a website (extension or browser pages) keeps the engine's own protection only. No page
  // address at all (workers, beacons sent while a page closes) is still checked against the lists.
  if (!/^https?:/.test(page)) { if (page || d.type === "speculative") return {}; page = "https://unknown-page.invalid/"; }
  if (config.noImages && (d.type === "image" || d.type === "imageset")) return { cancel: true };
  if (!config.level) return {};
  const method = String(d.method || "GET").toUpperCase();
  const documentEpoch = tabEpoch(d.tabId);
  const key = JSON.stringify([d.tabId, documentEpoch, d.incognito === true, page, d.type, method, d.url]);
  const hit = cache.get(key);
  if (d.tabId >= 0 && hit && hit.expires > Date.now()) return report(d, page, hit.reason);
  if (hit) cache.delete(key);
  const epoch = policyEpoch;
  return browser.runtime.sendNativeMessage(APP, { type: "decide", tabId: d.tabId, page: page, url: d.url, kind: d.type, method: method, incognito: d.incognito === true })
    .then(r => {
      if (r === -1 || r === null || r === undefined) return filterFailed();
      filterHealthy();
      const reason = verdict(r);
      // A setting changed or navigation started while the request was in flight.
      // Never seed the new document or policy with the old decision.
      if (epoch === policyEpoch && documentEpoch === tabEpoch(d.tabId)) { if (d.tabId >= 0) remember(key, reason); return report(d, page, reason); }
      // Do not apply stale rules/allow-lists after a site navigation or preference change: ask again under the new
      // ones. This also happens at every start, when the lists become ready while the first page is loading.
      if (tries < 3) return decideRequest(d, tries + 1);
      return config.level ? { cancel: true } : {};
    }, filterFailed);
}

// Video files and streams a page loads (also those a player builds from pieces in a blob: address), so the app's
// download button can offer them. Only the address, type and size go to the app; nothing is fetched here.
const seen = new Map();            // tabId -> Set of reported addresses
const VIDEO_TYPE = /^(video\/(?!mp2t)|application\/(vnd\.apple\.mpegurl|x-mpegurl))/i;
const VIDEO_PATH = /\.(mp4|webm|m4v|mov|ogv|m3u8)$/i;
const PIECE_PATH = /\.(ts|m4s|m4a|m4f|aac|cmfv|cmfa|key|vtt|webvtt)$/i;
// Only for the Cast button (not offered for download): music files and DASH stream descriptions.
const CAST_TYPE = /^(audio\/(?!(x-)?mpegurl)[a-z0-9.+-]+|application\/dash\+xml)$/i;
const CAST_PATH = /\.(mp3|ogg|oga|opus|flac|wav|mpd)$/i;
function header(d, name) {
  for (const h of d.responseHeaders || []) if (h.name && h.name.toLowerCase() === name) return h.value || "";
  return "";
}
browser.webRequest.onHeadersReceived.addListener(d => {
  if (d.incognito === true || d.tabId < 0 || !port || (d.statusCode !== 200 && d.statusCode !== 206)) return;
  let path = "";
  try { const u = new URL(d.url); if (!/^https?:$/.test(u.protocol)) return; path = u.pathname; } catch (e) { return; }
  const type = header(d, "content-type").split(";")[0].trim();
  if (PIECE_PATH.test(path) || /^video\/mp2t$/i.test(type)) return;
  const playlist = /\.m3u8$/i.test(path) || /mpegurl/i.test(type);
  let castOnly = false;
  if (!VIDEO_TYPE.test(type) && !VIDEO_PATH.test(path)) {
    if (!CAST_TYPE.test(type) && !CAST_PATH.test(path)) return;
    castOnly = true;
  }
  if (!playlist && /^(text|image)\//i.test(type)) return;
  let set = seen.get(d.tabId);
  if (!set) { if (seen.size > 60) seen.clear(); seen.set(d.tabId, set = new Set()); }
  if (set.has(d.url) || set.size > 200) return;
  set.add(d.url);
  let size = -1;
  const range = /\/(\d+)\s*$/.exec(header(d, "content-range"));
  if (range) size = +range[1]; else if (d.statusCode === 200 && header(d, "content-length")) size = +header(d, "content-length");
  port.postMessage({ type: "media", tabId: d.tabId, page: pageOf(d), frame: d.documentUrl || "", url: d.url, mime: type, size: size, hls: playlist, castOnly: castOnly });
}, { urls: ["<all_urls>"], types: ["media", "xmlhttprequest", "other", "object"] }, ["responseHeaders"]);
browser.tabs.onRemoved.addListener(id => { seen.delete(id); docEpochs.delete(id); for (const key of cache.keys()) if (key.startsWith("[" + id + ",")) cache.delete(key); });
browser.webRequest.onBeforeRequest.addListener(d => { if (d.tabId >= 0) { seen.delete(d.tabId); advanceTab(d.tabId); } },
  { urls: ["<all_urls>"], types: ["main_frame"] });

// Page-world scripts: a tiny bridge, then the release's media.js (video, background play and YouTube tools).
async function registerPageScripts() {
  try { await browser.scripting.unregisterContentScripts({ ids: ["nb-page"] }); } catch (e) { }
  try {
    await browser.scripting.registerContentScripts([{
      id: "nb-page", matches: ["http://*/*", "https://*/*"], js: ["page.js", "media.js"],
      runAt: "document_idle", allFrames: false, world: "MAIN", persistAcrossSessions: false
    }]);
    if (port) port.postMessage({ type: "log", text: "page scripts registered" });
  } catch (e) {
    if (port) port.postMessage({ type: "log", text: "page scripts: " + e });
  }
}
const pageScriptsReady = registerPageScripts();

// Also run in the empty frames a page makes for itself (about:blank, srcdoc, blob:), where a site could otherwise find
// untouched browser functions. Engines without this option refuse the whole request, so it is then asked for without it.
async function registerEverywhere(script) {
  try { await browser.scripting.registerContentScripts([Object.assign({ matchOriginAsFallback: true }, script)]); }
  catch (e) { await browser.scripting.registerContentScripts([script]); }
}

// YouTube ad cleaner: must run before YouTube's own scripts, so it is registered for document_start.
// On by default (as "Block YouTube ads" is); the app's config turns it off with that setting or Shields.
const YT_PAGES = ["https://*.youtube.com/*", "https://youtube.com/*", "https://*.youtube-nocookie.com/*"];
let ytCleanerOn = null, ytWanted = true, ytCleanerBusy = Promise.resolve(), ytCleanerTries = 0;
function syncYouTubeCleaner(on) {
  ytWanted = on;
  if (on === ytCleanerOn) return;
  ytCleanerOn = on;
  ytCleanerBusy = ytCleanerBusy.then(async () => {
    if (ytCleanerOn !== on) return;                 // a newer call replaced this one
    try { await browser.scripting.unregisterContentScripts({ ids: ["nb-ytclean"] }); } catch (e) { }
    if (!on) return;
    try {
      await registerEverywhere({
        id: "nb-ytclean", matches: YT_PAGES, js: ["ytclean.js"],
        runAt: "document_start", allFrames: true, world: "MAIN", persistAcrossSessions: false
      });
      ytCleanerTries = 0;
      if (port) port.postMessage({ type: "log", text: "YouTube cleaner registered" });
    } catch (e) {
      // Right after start-up the extension may not be able to reach the engine yet: try again shortly.
      if (ytCleanerOn === on && ++ytCleanerTries <= 5) {
        ytCleanerOn = null;
        setTimeout(() => syncYouTubeCleaner(ytWanted), 1000 * ytCleanerTries);
      }
    }
  });
}
// Started after the page scripts, once the extension has finished starting.
pageScriptsReady.then(() => syncYouTubeCleaner(ytWanted));

// Scriptlets (Brave / uBlock Origin "+js" rules): scriptlets.js runs in every frame at document_start and waits for
// its rules. Before a page or frame loads, the app's Shields engine gives the rules for that host, and a tiny isolated
// script registered for exactly that host hands them over (the same way uBlock Origin does it in Firefox).
const SCRIPTLET_HOSTS_MAX = 60;
const scriptletRegs = new Map();   // host -> { json, reg }
const scriptletAsked = new Map();  // page + " " + host -> { json, at }
async function registerScriptletLibrary() {
  try { await browser.scripting.unregisterContentScripts({ ids: ["nb-scriptlets"] }); } catch (e) { }
  try {
    await registerEverywhere({
      id: "nb-scriptlets", matches: ["http://*/*", "https://*/*"], js: ["scriptlets.js"],
      runAt: "document_start", allFrames: true, world: "MAIN", persistAcrossSessions: false
    });
    return true;
  } catch (e) {
    if (port) port.postMessage({ type: "log", text: "scriptlets: " + e });
    return false;
  }
}
let scriptletLibrary = pageScriptsReady.then(registerScriptletLibrary);
setTimeout(() => { scriptletLibrary.then(ok => { if (!ok) scriptletLibrary = registerScriptletLibrary(); }); }, 3000);

function resetScriptlets() {
  scriptletAsked.clear();
  for (const [, r] of scriptletRegs) { try { r.reg.unregister(); } catch (e) { } }
  scriptletRegs.clear();
}
async function placeScriptlets(host, json) {
  const old = scriptletRegs.get(host);
  if (old && old.json === json) { scriptletRegs.delete(host); scriptletRegs.set(host, old); return; }
  if (old) { scriptletRegs.delete(host); try { await old.reg.unregister(); } catch (e) { } }
  if (!json) return;
  const code = "(function(){var j=" + JSON.stringify(json) + ";try{(window.wrappedJSObject||window).__nbPendingScriptlets=j;}catch(e){}" +
    "try{window.dispatchEvent(new CustomEvent('nb-scriptlets',{detail:j}));}catch(e){}" +
    // Diagnostics for the app's log only: how many scriptlet actions ran in this page.
    "if(window.top===window)setTimeout(function(){try{var w=window.wrappedJSObject||window;" +
    "browser.runtime.sendMessage({op:'scriptlets-applied',host:location.hostname,n:w.__nbScriptletsApplied|0,rules:JSON.parse(j).length});}catch(e){}},5000);})();";
  try {
    const reg = await browser.contentScripts.register({
      js: [{ code: code }], matches: ["http://" + host + "/*", "https://" + host + "/*"],
      runAt: "document_start", allFrames: true, matchAboutBlank: true
    });
    scriptletRegs.set(host, { json: json, reg: reg });
    while (scriptletRegs.size > SCRIPTLET_HOSTS_MAX) {
      const first = scriptletRegs.keys().next().value;
      const r = scriptletRegs.get(first);
      scriptletRegs.delete(first);
      try { r.reg.unregister(); } catch (e) { }
    }
  } catch (e) { }
}
browser.webRequest.onBeforeRequest.addListener(d => {
  if (d.tabId < 0 || (config.level | 0) < 3) return {};
  let host;
  try { const u = new URL(d.url); if (!/^https?:$/.test(u.protocol)) return {}; host = u.hostname; } catch (e) { return {}; }
  const page = d.type === "main_frame" ? d.url : pageOf(d);
  const key = hostOf(page) + " " + host;
  const known = scriptletAsked.get(key);
  if (known && Date.now() - known.at < 120000) return placeScriptlets(host, known.json).then(() => ({}), () => ({}));
  return browser.runtime.sendNativeMessage(APP, { type: "scriptlets", tabId: d.tabId, page: page, url: d.url })
    .then(r => {
      const json = typeof r === "string" && r.charAt(0) === "[" ? r : "";
      if (scriptletAsked.size > 500) scriptletAsked.clear();
      scriptletAsked.set(key, { json: json, at: Date.now() });
      return placeScriptlets(host, json);
    }, () => null)
    .then(() => ({}), () => ({}));
}, { urls: ["http://*/*", "https://*/*"], types: ["main_frame", "sub_frame"] }, ["blocking"]);

// Tor mode: while it is on, every private tab's requests (pages, frames, workers, DNS) go through Orbot's SOCKS proxy
// on this phone (127.0.0.1:9050). Until the app has said whether Tor mode is on, private requests are sent to Tor
// too, so a private page can never load directly by mistake. If Orbot is not running, the request fails.
let torOn = null, torPort = 9050;
let proxyInstalled = false, torPrivacyReady = false, torWork = Promise.resolve(), torGeneration = 0;
function reportTor() {
  if (port) port.postMessage({ type: "tor-ready", on: torOn === true, ready: torOn !== true || (proxyInstalled && torPrivacyReady) });
}
function syncTor(m) {
  const want = m.tor === true;
  if (m.torPort > 0 && m.torPort < 65536) torPort = m.torPort | 0;
  if (want === torOn && (!want || torPrivacyReady)) { reportTor(); return; }
  torOn = want;
  torPrivacyReady = false;
  const gen = ++torGeneration;
  // Serialize changes to avoid a late "off" clearing restrictions after Tor is switched on.
  torWork = torWork.then(async () => {
    if (gen !== torGeneration) return;
    torPrivacyReady = await privacyForTor(want);
    if (gen === torGeneration) reportTor();
  }).catch(() => { if (gen === torGeneration) { torPrivacyReady = false; reportTor(); } });
}
async function privacyForTor(on) {
  const net = browser.privacy && browser.privacy.network;
  if (!net) return !on;
  let ok = true;
  // WebRTC and speculative connections are not interchangeable with proxy routing; verify both restrictions.
  for (const name of ["peerConnectionEnabled", "networkPredictionEnabled"]) {
    try {
      if (on) { await net[name].set({ value: false }); const actual = await net[name].get({}); if (!actual || actual.value !== false) ok = false; }
      else await net[name].clear({});
    } catch (e) { ok = false; if (port) port.postMessage({ type: "log", text: "Tor: protection unavailable: " + name }); }
  }
  return ok;
}
// WebRTC IP handling (Brave's setting): which network addresses video calls and peer connections may use.
const WEBRTC = ["default", "default_public_and_private_interfaces", "default_public_interface_only", "disable_non_proxied_udp"];
let webrtcNow = null;
async function syncWebRTC(policy) {
  const p = WEBRTC.includes(policy) ? policy : "default";
  if (p === webrtcNow) return;
  webrtcNow = p;
  const net = browser.privacy && browser.privacy.network;
  if (!net || !net.webRTCIPHandlingPolicy) { if (port) port.postMessage({ type: "log", text: "WebRTC policy: privacy API unavailable" }); return; }
  try {
    if (p === "default") await net.webRTCIPHandlingPolicy.clear({});
    else await net.webRTCIPHandlingPolicy.set({ value: p });
    const now = await net.webRTCIPHandlingPolicy.get({});
    if (port) port.postMessage({ type: "log", text: "WebRTC policy " + (now && now.value) });
  } catch (e) { webrtcNow = null; if (port) port.postMessage({ type: "log", text: "WebRTC policy: " + e }); }
}

// De-AMP for AMP pages served from the publisher's own site (the app handles Google and AMP-cache addresses).
let deAmpOn = null, deAmpBusy = Promise.resolve();
function syncDeAmp(on) {
  if (on === deAmpOn) return;
  deAmpOn = on;
  deAmpBusy = deAmpBusy.then(() => pageScriptsReady).then(async () => {
    if (deAmpOn !== on) return;
    try { await browser.scripting.unregisterContentScripts({ ids: ["nb-deamp"] }); } catch (e) { }
    if (!on) return;
    try {
      await browser.scripting.registerContentScripts([{
        id: "nb-deamp", matches: ["http://*/*", "https://*/*"], js: ["deamp.js"],
        runAt: "document_end", allFrames: false, persistAcrossSessions: false
      }]);
    } catch (e) { deAmpOn = null; if (port) port.postMessage({ type: "log", text: "De-AMP: " + e }); }
  });
}

// "Reject optional cookies": consent.js presses a consent tool's own reject button. Sites where Shields are off are left alone.
let consentWanted = "", consentReg = null, consentBusy = Promise.resolve();
function syncConsent(m) {
  const off = Array.isArray(m.consentOff) ? m.consentOff.filter(x => typeof x === "string" && /^[a-z0-9.-]{1,253}$/.test(x)).slice(0, 500) : [];
  const want = m.consent === true ? JSON.stringify(off) : "";
  if (want === consentWanted) return;
  consentWanted = want;
  consentBusy = consentBusy.then(async () => {
    if (consentWanted !== want) return;
    if (consentReg) { try { await consentReg.unregister(); } catch (e) { } consentReg = null; }
    if (!want) return;
    try {
      const options = { js: [{ file: "consent.js" }], matches: ["http://*/*", "https://*/*"], allFrames: true, runAt: "document_idle" };
      if (off.length) options.excludeMatches = off.flatMap(h => ["*://" + h + "/*", "*://*." + h + "/*"]);
      consentReg = await browser.contentScripts.register(options);
    } catch (e) { consentWanted = ""; if (port) port.postMessage({ type: "log", text: "cookie choices: " + e }); }
  });
}

// Tor keeps connections with different proxy names on different routes (IsolateSOCKSAuth, on by default). Each site
// in a private tab gets its own name, so two sites do not share a route; "New identity" changes the secret part.
let circuitSecret = "", circuitId = -1;
function syncTorCircuits(m) {
  const id = Number.isInteger(m.identity) ? m.identity : 0;
  if (id === circuitId && circuitSecret) return;
  // syncFarble runs right after this and registers its script again with the new key.
  if (circuitId >= 0) { farbleKey = null; farbleWanted = "new"; }     // other noise per site for the new identity
  circuitId = id;
  const b = new Uint8Array(16);
  crypto.getRandomValues(b);
  circuitSecret = Array.from(b, x => x.toString(16).padStart(2, "0")).join("");
}
function circuitSite(d) {
  // Must never throw: an error in a proxy listener could let the request go out directly.
  try {
    const h = hostOf(d.type === "main_frame" ? d.url : pageOf(d)) || "none";
    const p = h.split(".");
    return (p.length > 2 ? p.slice(-(p[p.length - 1].length === 2 && p[p.length - 2].length <= 3 ? 3 : 2)).join(".") : h).slice(0, 200);
  } catch (_) { return "none"; }
}

function torProxyDecision(d) {
  if (torOn === false) return { type: "direct" };
  // Known regular tabs remain direct. Unknown/worker requests are conservatively proxied during Tor mode.
  if (d.incognito === false && Number.isInteger(d.tabId) && d.tabId >= 0) return { type: "direct" };
  // MDN proxy.onRequest: the terminal null explicitly disables default/browser proxy fallback.
  // Returning only the SOCKS object can fall back; do not silently expose the real IP.
  return [{ type: "socks", host: "127.0.0.1", port: torPort, proxyDNS: true, failoverTimeout: 1,
    username: circuitSite(d), password: circuitSecret || "start" }, null];
}
if (browser.proxy && browser.proxy.onRequest) {
  try {
    browser.proxy.onRequest.addListener(torProxyDecision, { urls: ["<all_urls>"] });
    proxyInstalled = true;
  } catch (_) { proxyInstalled = false; }
}

// Requests from a page's content script (they arrive with the tab they come from).
browser.runtime.onMessage.addListener((m, sender) => {
  const tabId = sender && sender.tab ? sender.tab.id : -1;
  if (!m || tabId < 0) return;
  if (m.op === "nb-cosmetic" || m.op === "nb-generic") return shieldCosmetic(m, sender, tabId);
  if (m.type === "hello") return Promise.resolve({ tabId: tabId });
  if (m.op === "scriptlets-applied") {
    if (port) port.postMessage({ type: "log", text: "scriptlets " + String(m.host).slice(0, 80) + ": " + (m.rules | 0) + " rules, " + (m.n | 0) + " actions" });
    return;
  }
  if (m.op === "exec") {
    return browser.tabs.executeScript(tabId, { code: String(m.code), frameId: 0, runAt: "document_idle" })
      .then(r => (r && r.length ? r[0] : null), () => null);
  }
  if (m.op === "css") {
    return browser.tabs.insertCSS(tabId, { code: String(m.css), frameId: 0, cssOrigin: "user", runAt: "document_start" })
      .then(() => true, () => false);
  }
  if (m.op === "uncss") {
    return browser.tabs.removeCSS(tabId, { code: String(m.css), frameId: 0, cssOrigin: "user" }).then(() => true, () => false);
  }
});

// Nepal Shield element hiding (Maximum and higher): cosmetic.js runs in every frame and asks here; the app's
// adblock-rust engine answers with selectors, and they go in as a user style sheet for exactly that frame.
function hideCss(list) {
  if (!Array.isArray(list)) return "";
  const out = [];
  for (const s of list) {
    if (typeof s !== "string" || !s || s.length > 1000 || /[{}]/.test(s) || /^\s*@/.test(s) || NESTED_TEXT.test(s)) continue;
    out.push(s + "{display:none!important}");
    if (out.length >= 6000) break;
  }
  return out.join("\n");
}
// Hiding rules with a text test inside :has() or :not() are not CSS: cosmetic.js does those itself.
const NESTED_TEXT = /:(?:has-text|contains|-abp-contains|-abp-has)\(/;
function nestedRules(list) {
  return Array.isArray(list) ? list.filter(s => typeof s === "string" && s.length <= 4000 && NESTED_TEXT.test(s)).slice(0, 200) : [];
}
function shortNames(a, max) {
  return Array.isArray(a) ? a.filter(x => typeof x === "string" && x.length < 200).slice(0, max) : [];
}
function shieldCosmetic(m, sender, tabId) {
  if ((config.level | 0) < 3) return Promise.resolve(null);
  const frameId = sender.frameId | 0;
  const top = sender.tab && sender.tab.url ? sender.tab.url : "";
  const url = String(m.url || sender.url || "").slice(0, 4096);
  const ask = m.op === "nb-generic"
    ? { type: "generic", tabId: tabId, page: top, url: url, classes: shortNames(m.classes, 2000), ids: shortNames(m.ids, 2000), exc: shortNames(m.exc, 4000) }
    : { type: "cosmetic", tabId: tabId, page: frameId === 0 ? url : top, url: url };
  const put = css => css ? browser.tabs.insertCSS(tabId, { code: css, frameId: frameId, cssOrigin: "user", runAt: "document_start" }).then(() => true, () => false) : Promise.resolve(false);
  return browser.runtime.sendNativeMessage(APP, ask).then(r => {
    let o = null;
    try { o = typeof r === "string" && r ? JSON.parse(r) : null; } catch (e) { o = null; }
    if (!o) return null;
    if (m.op === "nb-generic") return put(hideCss(o));
    put(hideCss(o.hide));
    return { exc: shortNames(o.exc, 4000), proc: Array.isArray(o.proc) ? o.proc.filter(x => typeof x === "string" && x.length < 4000).slice(0, 400) : [], nested: nestedRules(o.hide), generichide: o.generichide === true };
  }, () => null);
}

// Site-scoped fingerprint randomisation (0.3.42). A random session key is made here, once per app start, and
// handed to farble.js through a code snippet that runs in the same isolated world just before it. Pages never see
// the key; each site gets its own stable noise derived from it.
let farbleKey = null, farbleReg = null, farbleWanted = "", farbleBusy = Promise.resolve();
function farbleSecret() {
  if (!farbleKey) {
    const b = new Uint8Array(32);
    crypto.getRandomValues(b);
    farbleKey = Array.from(b, x => x.toString(16).padStart(2, "0")).join("");
  }
  return farbleKey;
}
function syncFarble(m) {
  const off = Array.isArray(m.farbleOff) ? m.farbleOff.filter(x => typeof x === "string" && x.length < 255).slice(0, 500) : [];
  const want = m.farble === true ? JSON.stringify([m.farbleStrict === true, off]) : "";
  if (want === farbleWanted) return;
  farbleWanted = want;
  farbleBusy = farbleBusy.then(async () => {
    if (farbleWanted !== want) return;
    if (farbleReg) { try { await farbleReg.unregister(); } catch (e) { } farbleReg = null; }
    if (!want) return;
    try {
      farbleReg = await browser.contentScripts.register({
        js: [{ code: "var __nbFarbleKey=" + JSON.stringify(farbleSecret()) + ";var __nbFarbleStrict=" + (m.farbleStrict === true) +
                     ";var __nbFarbleOff=" + JSON.stringify(off) + ";" }, { file: "farble.js" }],
        matches: ["http://*/*", "https://*/*"], allFrames: true, matchAboutBlank: true, runAt: "document_start"
      });
    } catch (e) { farbleWanted = ""; if (port) port.postMessage({ type: "log", text: "farbling: " + e }); }
  });
}
