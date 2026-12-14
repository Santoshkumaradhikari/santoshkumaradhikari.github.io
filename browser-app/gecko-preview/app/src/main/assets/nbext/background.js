"use strict";
// Nepal Browser GeckoView preview: background page of the built-in page-tools extension.
// Every request a page makes is checked by the app's own Shields engine (the release's Shields.decide), the same
// one Nepal Browser 1.9.0-beta.28 uses in WebView's shouldInterceptRequest. Nothing is sent anywhere but the app.

const APP = "browser";
let config = { level: 0, noImages: false };
let port = null;
const cache = new Map();          // "tabId page url" -> reason (0 = allow), small and short lived
const CACHE_MAX = 4000;

function connect() {
  try {
    port = browser.runtime.connectNative(APP);
    port.onMessage.addListener(m => {
      if (m && m.type === "config") { config = m; cache.clear(); }
    });
    port.onDisconnect.addListener(() => { port = null; setTimeout(connect, 1000); });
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
  cache.set(key, reason);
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
  const key = d.tabId + " " + page + " " + d.url;
  if (cache.has(key)) return report(d, page, cache.get(key));
  return browser.runtime.sendNativeMessage(APP, { type: "decide", tabId: d.tabId, page: page, url: d.url, kind: d.type })
    .then(r => { const reason = (r | 0); remember(key, reason); return report(d, page, reason); }, () => ({}));
}, { urls: ["<all_urls>"] }, ["blocking"]);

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
registerPageScripts();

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
