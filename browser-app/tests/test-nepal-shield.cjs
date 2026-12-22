"use strict";
// Nepal Shield (0.3.41): the background page's structured decisions and frame element hiding, the frame script
// cosmetic.js in a real browser page, and the Shields panel engine row. The native engine itself is tested by
// cargo test and the JNI harness (browser-app/tests/native).
const fs = require("fs");
const path = require("path");
const vm = require("vm");
const assert = require("assert");

const ROOT = path.resolve(__dirname, "..");
const X = path.join(ROOT, "gecko-preview/app/src/main/assets/nbext");
let passed = 0;
const ok = (c, m) => { assert.ok(c, m); passed++; };

// ---------- background.js with a mock WebExtension API ----------
function loadBackground(answer) {
  const listeners = {};
  const css = [];
  const sent = [];
  function api(p) {
    const fn = function () { };
    return new Proxy(fn, {
      get(t, k) {
        if (k === "then") return undefined;
        const name = p + "." + String(k);
        if (k === "addListener") return (f) => { (listeners[p] = listeners[p] || []).push(f); };
        if (name === "browser.runtime.sendNativeMessage") return (app, m) => { sent.push(m); return Promise.resolve(answer(m)); };
        if (name === "browser.runtime.getURL") return (u) => "moz-extension://uuid/" + u;
        if (name === "browser.tabs.insertCSS") return (tab, o) => { css.push({ tab, ...o }); return Promise.resolve(); };
        if (name === "browser.runtime.connectNative") return () => ({ onMessage: { addListener() { } }, onDisconnect: { addListener() { } }, postMessage() { } });
        return api(name);
      },
      apply() { return Promise.resolve([]); }
    });
  }
  const ctx = { browser: api("browser"), console, URL, setTimeout: () => 0, clearTimeout() { }, Promise, JSON, Date, Map, Set, Math };
  vm.createContext(ctx);
  vm.runInContext(fs.readFileSync(path.join(X, "background.js"), "utf8") + "\n;globalThis.__setLevel = l => { config.level = l; };", ctx);
  return { listeners, css, sent, ctx };
}

(async () => {
  const replies = { decide: 0, cosmetic: "" };
  const bg = loadBackground(m => typeof replies[m.type] === "function" ? replies[m.type](m) : replies[m.type]);
  bg.ctx.__setLevel(3);
  const onReq = bg.listeners["browser.webRequest.onBeforeRequest"][0];
  const req = (url, type, method) => onReq({ tabId: 4, type: type || "script", url, documentUrl: "https://news.example.org/a", method: method || "GET" });

  replies.decide = 5;
  ok((await req("https://ads.example.com/1.js")).cancel === true, "a reason number cancels the request");
  ok(bg.sent[bg.sent.length - 1].method === "GET" && bg.sent[bg.sent.length - 1].kind === "script", "method and request type go to the app");
  replies.decide = '{"reason":5,"redirect":"noop.js"}';
  ok((await req("https://ads.example.com/2.js")).redirectUrl === "moz-extension://uuid/war/noop.js", "$redirect gives the blank stand-in file");
  replies.decide = '{"reason":5,"redirect":"../../evil.js"}';
  ok((await req("https://ads.example.com/3.js")).cancel === true, "an unknown stand-in name is only blocked");
  replies.decide = '{"reason":0,"url":"https://shop.example.com/p?id=1"}';
  ok((await req("https://shop.example.com/p?id=1&utm_source=x", "xmlhttprequest")).redirectUrl === "https://shop.example.com/p?id=1", "$removeparam cleans the address");
  replies.decide = '{"reason":0,"url":"https://elsewhere.example.net/p"}';
  const moved = await req("https://shop.example.com/q?utm_source=x", "xmlhttprequest");
  ok(!moved.redirectUrl && !moved.cancel, "a rewrite to another host is refused");
  replies.decide = 0;
  const allowed = await req("https://cdn.example.com/app.js");
  ok(!allowed.cancel && !allowed.redirectUrl, "0 allows");
  replies.decide = 5;
  ok((await req("https://ads.example.com/2.js")).redirectUrl, "decisions are cached with their stand-in file");

  const onMsg = bg.listeners["browser.runtime.onMessage"][0];
  replies.cosmetic = JSON.stringify({ hide: [".ad-box", "div{color:red}.x", "@import url(x)", "#sponsor"], proc: ['{"selector":[{"type":"css-selector","arg":".p"}],"action":{"type":"remove"}}'], exc: [".keep"], generichide: false });
  const r = await onMsg({ op: "nb-cosmetic", url: "https://frame.example.net/ad" }, { tab: { id: 4, url: "https://news.example.org/a" }, frameId: 7, url: "https://frame.example.net/ad" });
  ok(r && r.exc[0] === ".keep" && r.proc.length === 1 && r.generichide === false, "the frame gets exceptions and procedural rules");
  const asked = bg.sent[bg.sent.length - 1];
  ok(asked.type === "cosmetic" && asked.page === "https://news.example.org/a" && asked.url === "https://frame.example.net/ad", "a frame is judged with its top page");
  await new Promise(res => setImmediate(res));
  const sheet = bg.css[bg.css.length - 1];
  ok(sheet.frameId === 7 && sheet.cssOrigin === "user", "the style sheet goes into exactly that frame, as a user sheet");
  ok(/\.ad-box\{display:none!important\}/.test(sheet.code) && /#sponsor\{/.test(sheet.code), "hiding rules are applied");
  ok(!/color:red/.test(sheet.code) && !/@import/.test(sheet.code), "selectors that could inject CSS are dropped");

  replies.generic = '[".ad-banner"]';
  const g = await onMsg({ op: "nb-generic", classes: ["ad-banner", "x".repeat(300)], ids: [], exc: [] }, { tab: { id: 4, url: "https://news.example.org/a" }, frameId: 0, url: "https://news.example.org/a" });
  ok(g === true && bg.sent[bg.sent.length - 1].classes.length === 1, "generic rules for the names in use; overlong names are not sent");
  bg.ctx.__setLevel(2);
  ok((await onMsg({ op: "nb-cosmetic", url: "https://a.example/" }, { tab: { id: 4, url: "https://a.example/" }, frameId: 0 })) === null, "below Maximum nothing is asked");

  // ---------- manifest and stand-in files ----------
  const man = JSON.parse(fs.readFileSync(path.join(X, "manifest.json"), "utf8"));
  const cs = man.content_scripts.find(c => c.js.includes("cosmetic.js"));
  ok(cs && cs.all_frames === true && cs.run_at === "document_start", "cosmetic.js runs in every frame at document_start");
  ok(Array.isArray(man.web_accessible_resources) && man.web_accessible_resources.includes("war/*"), "stand-in files are web-accessible");
  for (const f of ["noop.js", "1x1.gif", "noop.html", "noop-1s.mp4"]) ok(fs.existsSync(path.join(X, "war", f)), "stand-in file " + f);
  ok(/\(function\(\)\{\}\)\(\);/.test(fs.readFileSync(path.join(X, "war/noop.js"), "utf8")), "noop.js is an empty script");

  // ---------- cosmetic.js in a real page ----------
  const { chromium } = require("playwright-core");
  const browser = await chromium.launch({ executablePath: process.env.CHROMIUM_PATH });
  const page = await browser.newPage();
  await page.route("https://site.test/**", route => route.fulfill({ contentType: "text/html", body:
    `<!DOCTYPE html><html><body><div class="feed"><div class="post"><span>News</span></div><div class="post"><span class="lbl">Sponsored</span></div></div>
     <div class="gone">x</div><div class="styled">y</div><a class="clicky" onclick="x()">z</a><div id="side" class="ad-banner">ad</div></body></html>` }));
  await page.addInitScript(() => {
    window.__sent = [];
    window.browser = { runtime: { sendMessage(m) {
      window.__sent.push(m);
      if (m.op === "nb-cosmetic") return Promise.resolve({ exc: [], generichide: false, proc: [
        '{"selector":[{"type":"css-selector","arg":".post"},{"type":"has-text","arg":"Sponsored"}]}',
        '{"selector":[{"type":"css-selector","arg":".lbl"},{"type":"has-text","arg":"/sponsor/i"},{"type":"upward","arg":"1"}],"action":{"type":"style","arg":"opacity: 0.5"}}',
        '{"selector":[{"type":"css-selector","arg":".gone"}],"action":{"type":"remove"}}',
        '{"selector":[{"type":"css-selector","arg":".styled"}],"action":{"type":"style","arg":"background: url(https://x)"}}',
        '{"selector":[{"type":"css-selector","arg":".clicky"}],"action":{"type":"remove-attr","arg":"onclick"}}',
        '{"selector":[{"type":"css-selector","arg":".x"},{"type":"xpath","arg":"//div"}]}'] });
      return Promise.resolve(true);
    } } };
  });
  await page.addInitScript({ content: fs.readFileSync(path.join(X, "cosmetic.js"), "utf8") });
  await page.goto("https://site.test/");
  await page.waitForTimeout(600);
  const res = await page.evaluate(() => {
    const posts = document.querySelectorAll(".post");
    return { first: getComputedStyle(posts[0]).display, second: posts[1].style.display, opacity: posts[1].style.opacity, gone: !document.querySelector(".gone"),
      styled: document.querySelector(".styled").style.background, onclick: document.querySelector(".clicky").hasAttribute("onclick"),
      generic: window.__sent.filter(m => m.op === "nb-generic") };
  });
  ok(res.first !== "none" && res.second === "none", ":has-text() hides only the sponsored post");
  ok(res.opacity === "0.5", ":upward() with :style() reaches the parent");
  ok(res.gone, ":remove() removes the element");
  ok(res.styled === "", ":style() with url() is refused");
  ok(!res.onclick, ":remove-attr() removes the attribute");
  const names = res.generic.flatMap(m => m.classes);
  ok(names.includes("ad-banner") && names.includes("post") && res.generic.some(m => m.ids.includes("side")), "class and id names go for generic rules");
  await page.evaluate(() => { const d = document.createElement("div"); d.className = "late-ad"; document.body.appendChild(d); });
  await page.waitForTimeout(700);
  ok(await page.evaluate(() => window.__sent.some(m => m.op === "nb-generic" && m.classes.includes("late-ad"))), "names added later are sent too");
  ok(await page.evaluate(() => window.__sent.filter(m => m.op === "nb-generic").every(m => !m.classes.includes("post") || m === window.__sent.find(x => x.op === "nb-generic" && x.classes.includes("post")))), "each name is sent once");

  // ---------- panel ----------
  const panelPath = path.join(ROOT, "gecko-preview/app/src/main/assets/ui/panel.html");
  const html = fs.readFileSync(panelPath, "utf8");
  ok(html.includes('id="nsInfo"') && html.includes("adblock-rust 0.14.0 by Brave Software"), "engine row and MPL-2.0 notice are in the panel");
  await browser.close();
  console.log(passed + " Nepal Shield checks passed (background decisions, frame hiding, stand-in files, panel).");
})().catch(e => { console.error(e); process.exit(1); });
