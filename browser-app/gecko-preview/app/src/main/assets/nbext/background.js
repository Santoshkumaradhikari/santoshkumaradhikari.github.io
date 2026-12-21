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
function invalidateDecisions() { policyEpoch++; cache.clear(); }

function connect() {
  try {
    port = browser.runtime.connectNative(APP);
    port.onMessage.addListener(m => {
      if (m && m.type === "config") { config = m; invalidateDecisions(); syncYouTubeCleaner(m.ytClean !== false); }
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

function remember(key, reason) {
  if (cache.size >= CACHE_MAX) cache.delete(cache.keys().next().value);
  cache.set(key, { reason, expires: Date.now() + CACHE_TTL_MS });
}

function report(d, page, reason) {
  if (!reason) return {};
  if (port) port.postMessage({ type: "blocked", tabId: d.tabId, page: page, host: hostOf(d.url), reason: reason, kind: d.type });
  return { cancel: true };
}

browser.webRequest.onBeforeRequest.addListener(d => {
  if (d.type === "main_frame" || d.tabId < 0) return {};
  const page = pageOf(d);
  if (!/^https?:/.test(page) || !/^(https?|wss?):/.test(d.url)) return {};
  if (config.noImages && (d.type === "image" || d.type === "imageset")) return { cancel: true };
  if (!config.level) return {};
  const key = JSON.stringify([d.tabId, page, d.type, d.url]);
  const hit = cache.get(key);
  if (hit && hit.expires > Date.now()) return report(d, page, hit.reason);
  if (hit) cache.delete(key);
  const epoch = policyEpoch;
  return browser.runtime.sendNativeMessage(APP, { type: "decide", tabId: d.tabId, page: page, url: d.url, kind: d.type })
    .then(r => {
      const reason = (r | 0);
      // A setting changed or navigation started while the request was in flight.
      // Never seed the new document or policy with the old decision.
      if (epoch === policyEpoch) remember(key, reason);
      return report(d, page, reason);
    }, () => ({}));
}, { urls: ["<all_urls>"] }, ["blocking"]);

// Video files and streams a page loads (also those a player builds from pieces in a blob: address), so the app's
// download button can offer them. Only the address, type and size go to the app; nothing is fetched here.
const seen = new Map();            // tabId -> Set of reported addresses
const VIDEO_TYPE = /^(video\/(?!mp2t)|application\/(vnd\.apple\.mpegurl|x-mpegurl))/i;
const VIDEO_PATH = /\.(mp4|webm|m4v|mov|ogv|m3u8)$/i;
const PIECE_PATH = /\.(ts|m4s|m4a|m4f|aac|cmfv|cmfa|key|vtt|webvtt)$/i;
function header(d, name) {
  for (const h of d.responseHeaders || []) if (h.name && h.name.toLowerCase() === name) return h.value || "";
  return "";
}
browser.webRequest.onHeadersReceived.addListener(d => {
  if (d.tabId < 0 || !port || (d.statusCode !== 200 && d.statusCode !== 206)) return;
  let path = "";
  try { const u = new URL(d.url); if (!/^https?:$/.test(u.protocol)) return; path = u.pathname; } catch (e) { return; }
  const type = header(d, "content-type").split(";")[0].trim();
  if (PIECE_PATH.test(path) || /^video\/mp2t$/i.test(type)) return;
  const playlist = /\.m3u8$/i.test(path) || /mpegurl/i.test(type);
  if (!VIDEO_TYPE.test(type) && !VIDEO_PATH.test(path)) return;
  if (!playlist && /^(text|image)\//i.test(type)) return;
  let set = seen.get(d.tabId);
  if (!set) { if (seen.size > 60) seen.clear(); seen.set(d.tabId, set = new Set()); }
  if (set.has(d.url) || set.size > 200) return;
  set.add(d.url);
  let size = -1;
  const range = /\/(\d+)\s*$/.exec(header(d, "content-range"));
  if (range) size = +range[1]; else if (d.statusCode === 200 && header(d, "content-length")) size = +header(d, "content-length");
  port.postMessage({ type: "media", tabId: d.tabId, page: pageOf(d), frame: d.documentUrl || "", url: d.url, mime: type, size: size, hls: playlist });
}, { urls: ["<all_urls>"], types: ["media", "xmlhttprequest", "other", "object"] }, ["responseHeaders"]);
browser.tabs.onRemoved.addListener(id => { seen.delete(id); invalidateDecisions(); });
browser.webRequest.onBeforeRequest.addListener(d => { if (d.tabId >= 0) { seen.delete(d.tabId); invalidateDecisions(); } },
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
      await browser.scripting.registerContentScripts([{
        id: "nb-ytclean", matches: YT_PAGES, js: ["ytclean.js"],
        runAt: "document_start", allFrames: true, world: "MAIN", persistAcrossSessions: false
      }]);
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

// Requests from a page's content script (they arrive with the tab they come from).
browser.runtime.onMessage.addListener((m, sender) => {
  const tabId = sender && sender.tab ? sender.tab.id : -1;
  if (!m || tabId < 0) return;
  if (m.type === "hello") return Promise.resolve({ tabId: tabId });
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
