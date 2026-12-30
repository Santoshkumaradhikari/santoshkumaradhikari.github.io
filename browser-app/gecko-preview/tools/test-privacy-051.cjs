"use strict";
// 0.5.1: the cookie-notice script in a real browser engine, the page tools' proxy and request rules, and source contracts.
const fs = require("node:fs"), path = require("node:path"), vm = require("node:vm"), assert = require("node:assert/strict");
const main = path.join(__dirname, "../app/src/main"), nb = path.join(main, "assets/nbext");
const read = p => fs.readFileSync(path.join(main, p), "utf8");
const J = "java/np/com/santoshkumaradhikari/browser/gecko/";
let n = 0; const ok = (c, w) => { assert.ok(c, w); n++; }, eq = (a, b, w) => { assert.deepEqual(JSON.parse(JSON.stringify(a)), b, w); n++; };

function background() {
  const listeners = { before: [], proxy: null }, registered = [], posts = [];
  const ev = f => ({ addListener: f });
  const net = {}; for (const k of ["peerConnectionEnabled", "networkPredictionEnabled", "webRTCIPHandlingPolicy"]) { let v = true; net[k] = { set: async o => { v = o.value; }, get: async () => ({ value: v }), clear: async () => { v = true; } }; }
  let onMessage = null; const asked = [];
  const browser = {
    runtime: { connectNative: () => ({ onMessage: ev(f => onMessage = f), onDisconnect: ev(() => {}), postMessage: m => posts.push(m) }), onMessage: ev(() => {}), getURL: x => x,
      sendNativeMessage: async (a, m) => { asked.push(m); return m.type === "decide" && /ads\.example/.test(m.url) ? 1 : 0; } },
    webRequest: { onBeforeRequest: { addListener: (f, o) => listeners.before.push([f, o]) }, onHeadersReceived: ev(() => {}) },
    tabs: { onRemoved: ev(() => {}) }, scripting: { unregisterContentScripts: async () => {}, registerContentScripts: async () => {} },
    contentScripts: { register: async o => { const r = { o, live: true, unregister: async () => { r.live = false; } }; registered.push(r); return r; } },
    privacy: { network: net }, proxy: { onRequest: { addListener: f => listeners.proxy = f } }
  };
  const box = vm.createContext({ browser, URL, crypto: globalThis.crypto, setTimeout: () => 0, clearTimeout: () => {}, console, Date });
  vm.runInContext(fs.readFileSync(path.join(nb, "background.js"), "utf8"), box);
  return { send: m => onMessage(Object.assign({ type: "config", level: 1 }, m)), listeners, registered, asked, posts };
}
const wait = ms => new Promise(r => setTimeout(r, ms));

(async () => {
  // ---- Tor routes ----
  const b = background(), proxy = b.listeners.proxy;
  const req = (url, page, extra) => Object.assign({ url, type: page === url ? "main_frame" : "script", documentUrl: page, tabId: 4, incognito: true }, extra);
  b.send({ tor: true, identity: 0 });
  const a1 = proxy(req("https://a.example.com/", "https://a.example.com/")), a2 = proxy(req("https://cdn.other.net/x.js", "https://a.example.com/")), c1 = proxy(req("https://www.site.co.uk/", "https://www.site.co.uk/"));
  ok(a1[0].type === "socks" && a1[0].proxyDNS === true && a1[1] === null, "private tabs: SOCKS with remote DNS and no fallback");
  eq([a1[0].username, a2[0].username, c1[0].username], ["example.com", "example.com", "site.co.uk"], "one route name per site");
  ok(/^[0-9a-f]{32}$/.test(a1[0].password) && a1[0].password === c1[0].password, "a secret per identity");
  b.send({ tor: true, identity: 1 });
  ok(proxy(req("https://a.example.com/", "https://a.example.com/"))[0].password !== a1[0].password, "New identity changes every route");
  eq(proxy(req("https://a.example.com/", "https://a.example.com/", { incognito: false })), { type: "direct" }, "regular tabs stay direct");
  for (const odd of [{ tabId: -1 }, { incognito: true, type: "main_frame" }, { incognito: true, frameAncestors: [null], url: "x" }, { incognito: true, url: 5, documentUrl: {} }]) {
    let r = null; try { r = proxy(odd); } catch (e) { r = null; }
    ok(r && r[0].type === "socks" && r[1] === null, "an odd request still goes to Tor, never direct");
  }
  b.send({ tor: false }); eq(proxy(req("https://a.example.com/", "https://a.example.com/")), { type: "direct" }, "Tor off");

  // ---- requests without a page address ----
  const decide = b.listeners.before.find(x => x[1].urls[0] === "<all_urls>" && !x[1].types)[0];
  const res = await decide({ tabId: -1, type: "beacon", url: "https://ads.example/t", method: "POST" });
  eq(res, { cancel: true }, "a listed request from nowhere is blocked");
  eq(await decide({ tabId: -1, type: "xmlhttprequest", url: "https://good.example/t", method: "GET" }), {}, "an unlisted one is not");
  const before = b.asked.length;
  eq(await decide({ tabId: 2, type: "script", documentUrl: "moz-extension://abc/x.html", url: "https://ads.example/t" }), {}, "extension pages are left alone");
  eq(b.asked.length, before, "and not asked about");

  // ---- registering the cookie script ----
  b.send({ consent: true, consentOff: ["shop.example", "bad host/*"] }); await wait(20);
  let live = b.registered.filter(r => r.live && JSON.stringify(r.o.js).includes("consent.js"));
  ok(live.length === 1 && live[0].o.allFrames === true, "registered once");
  eq(live[0].o.excludeMatches, ["*://shop.example/*", "*://*.shop.example/*"], "sites with Shields off are excluded, odd names dropped");
  b.send({ consent: false }); await wait(20);
  eq(b.registered.filter(r => r.live && JSON.stringify(r.o.js).includes("consent.js")).length, 0, "switched off");

  // ---- the cookie script itself ----
  const { chromium } = require("playwright-core");
  const browser = await chromium.launch({ executablePath: process.env.CHROMIUM_PATH || "/usr/bin/chromium", args: ["--no-sandbox"] });
  try {
    const script = fs.readFileSync(path.join(nb, "consent.js"), "utf8");
    const run = async (html, ms = 900) => {
      const p = await browser.newPage();
      await p.setContent("<script>window.log=[]</script>" + html); await p.evaluate(script); await p.waitForTimeout(ms);
      const log = await p.evaluate(() => window.log); await p.close(); return log;
    };
    const button = (attrs, name) => `<button ${attrs} onclick="log.push('${name}');this.parentNode.remove()">${name}</button>`;
    eq(await run(`<div>${button('id="onetrust-accept-btn-handler"', "accept")}${button('id="onetrust-reject-all-handler"', "reject")}</div>`), ["reject"], "OneTrust: reject, never accept");
    eq(await run(`<div>${button('id="CybotCookiebotDialogBodyLevelButtonLevelOptinAllowAll"', "allow")}${button('id="CybotCookiebotDialogBodyButtonDecline"', "decline")}</div>`), ["decline"], "Cookiebot");
    eq(await run(`<div>${button('class="cky-btn cky-btn-accept"', "accept")}</div>`), [], "only an accept button: nothing is pressed");
    eq(await run(`<div><button>Reject all</button><button>Decline offer</button></div><form><button class="deny">No</button></form>`), [], "ordinary buttons are never guessed");
    eq(await run(`<div style="display:none">${button('id="onetrust-reject-all-handler"', "reject")}</div>`), [], "a notice that is not shown was answered before");
    eq(await run(`<script>setTimeout(()=>{document.body.insertAdjacentHTML("beforeend", ${JSON.stringify("<div>" + button('class="cmplz-btn cmplz-deny"', "late") + "</div>")})},500)</script>`, 1600), ["late"], "a late notice");
    eq(await run(`<div id="usercentrics-root"></div><script>const r=document.getElementById("usercentrics-root").attachShadow({mode:"open"});r.innerHTML='<button data-testid="uc-accept-all-button">a</button><button data-testid="uc-deny-all-button">d</button>';for(const b of r.querySelectorAll("button"))b.onclick=()=>{log.push(b.textContent);b.remove()}</script>`), ["d"], "Usercentrics in its shadow tree");
    eq((await run(`<button id="onetrust-reject-all-handler" onclick="log.push('x');document.body.append(document.createElement('i'))">x</button>`, 3000)).length, 3, "a button that does nothing is pressed three times at most");

    // ---- the new settings, painted ----
    const p = await browser.newPage({ viewport: { width: 360, height: 780 } }), errors = [];
    p.on("pageerror", e => errors.push(e.message));
    await p.addInitScript(() => { window.calls = []; window.NB = new Proxy({ state: () => JSON.stringify({ level: 1, profile: "strict", guards: "Referrer trimming: on, engine confirms 2 of 2", set: { cookie_reject: true }, lists: { items: [] } }) }, { get: (o, k) => k in o ? o[k] : (...a) => { calls.push([k, ...a]); return "[]"; } }); });
    await p.goto("data:text/html;base64," + Buffer.from(read("assets/ui/panel.html")).toString("base64"));
    await p.evaluate(() => UI.show("settings"));
    await p.locator('#spHome [data-sp="privacy"]').click();
    eq(await p.locator('[data-profile][aria-pressed="true"]').textContent(), "Strict", "the last profile is marked");
    ok((await p.locator("#profileNow").textContent()).includes("engine confirms 2 of 2"), "engine readback shown");
    await p.locator('[data-profile="extreme"]').click();
    ok((await p.evaluate(() => calls)).some(c => c[0] === "action" && c[1] === "profile_extreme"), "a profile is asked for, not set by the page");
    for (const [page, keys] of [["privacy", ["cookie_reject", "referrer_trim", "screen_guard", "utc_time", "font_guard", "letterbox", "clear_idle"]], ["security", ["limit_prefetch", "temp_permissions", "safer_js"]], ["tabs", ["private_default", "private_lock"]], ["video", ["parallel_downloads", "resume_downloads"]]]) {
      await p.evaluate(() => UI.show("settings")); await p.evaluate(x => document.querySelector('#spHome [data-sp="' + x + '"]').click(), page);
      for (const k of keys) ok(await p.locator(`#settings .sp-page[data-page="${page}"] label.row:has([data-set="${k}"])`).first().isVisible(), k + " on " + page);
      ok(await p.evaluate(() => document.documentElement.scrollWidth <= innerWidth), "no sideways scrolling: " + page);
    }
    eq(errors, [], "no page errors");
  } finally { await browser.close(); }

  // ---- source contracts ----
  const app = read(J + "GeckoBrowserActivity.java"), manifest = read("AndroidManifest.xml"), guard = read(J + "EngineGuard.java");
  ok(manifest.includes('android:usesCleartextTraffic="false"') && !manifest.includes('usesCleartextTraffic="true"'), "the app's own connections are encrypted");
  ok(/EmojiCompatInitializer" tools:node="remove"/.test(manifest), "no emoji font from Google Play services at start");
  ok(manifest.includes('android:allowBackup="false"'), "no backup of private data");
  ok(!/PREF_BRANCH_USER/.test(guard), "guards never write lasting engine preferences");
  ok(/if \(!knownSwitch\(key\)\)/.test(app) && /if \(trusted\(\)\) r\.run\(\)/.test(app), "the settings bridge takes known switches from its own page");
  ok(/private void leaving\(\)[\s\S]{0,640}coverPrivate\(\)/.test(app) && /onStop\(\) \{\s*leaving\(\);/.test(app), "private tabs are covered when the app leaves the screen");
  ok(/if \(lockCover == null\) leftAt = /.test(app), "leaving a locked app does not start the seconds of grace again");
  ok(/level >= Shields\.EXTREME \? categories : categories & ~ContentBlocking\.AntiTracking\.CONTENT/.test(app), "script libraries, fonts and players that sites need are left alone below Extreme");
  ok(/again = failed > 0/.test(app) && /refreshLists\(turn \+ 1\)/.test(app), "lists that did not arrive are asked for again");
  ok(/torWaiting = u;/.test(app) && /if \(torConfirmed && !was\)/.test(app), "a Tor page that came too early opens when the protection is ready");
  ok(!/\.apply\((this|copy|ctx), arguments\)/.test(read("assets/nbext/farble.js")), "page functions never get this script's own argument list");
  ok(/closePrivateTabs\(\);\s*identity\+\+;\s*pushConfig\(\);/.test(app), "a new identity ends the old one first");
  for (const m of app.matchAll(/case "(\w+)": hidePanel\(\); (siteReport)/g)) ok(m[1] === "site_report", "report action");
  console.log("0.5.1 privacy: " + n + " checks passed");
})().catch(e => { console.error(e); process.exit(1); });
