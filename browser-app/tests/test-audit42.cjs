"use strict";
// 0.3.42: site-scoped fingerprint randomisation (farble.js), the remaining procedural rules (cosmetic.js), the
// Shields mode names, list fingerprints and the encrypted-sync account page, in a real browser page.
// (Firefox runs farble.js in an isolated world with exportFunction; Chromium has neither, so the script's own
// fallback path runs here: the same noise logic on the page's objects.)
const fs = require("fs");
const path = require("path");
const assert = require("assert");
const ROOT = path.resolve(__dirname, "..");
const X = path.join(ROOT, "gecko-preview/app/src/main/assets/nbext");
let passed = 0;
const ok = (c, m) => { assert.ok(c, m); passed++; };

(async () => {
  const { chromium } = require("playwright-core");
  const browser = await chromium.launch({ executablePath: process.env.CHROMIUM_PATH });
  const farble = fs.readFileSync(path.join(X, "farble.js"), "utf8");
  const body = `<!DOCTYPE html><html><body><canvas id="c" width="220" height="60"></canvas></body></html>`;

  async function probe(host, key, opts = {}) {
    const page = await browser.newPage();
    await page.route(/^https:\/\/[^/]+\/.*/, route => route.fulfill({ contentType: "text/html", body }));
    if (key !== null) await page.addInitScript({ content: "var __nbFarbleKey=" + JSON.stringify(key) + ";var __nbFarbleStrict=" + !!opts.strict + ";var __nbFarbleOff=" + JSON.stringify(opts.off || []) + ";\n" + farble });
    await page.goto("https://" + host + "/");
    const r = await page.evaluate(() => {
      const c = document.getElementById("c"), x = c.getContext("2d");
      x.fillStyle = "#f60"; x.fillRect(10, 10, 100, 30); x.fillStyle = "#069"; x.font = "16px sans-serif"; x.fillText("Nepal Browser 😀", 12, 30);
      const a = c.toDataURL(), b = c.toDataURL();
      const d1 = Array.from(x.getImageData(0, 0, 220, 60).data), d2 = Array.from(x.getImageData(0, 0, 220, 60).data);
      const ctx = new OfflineAudioContext(1, 4410, 44100), buf = ctx.createBuffer(1, 4410, 44100);
      buf.copyToChannel(new Float32Array(4410).fill(0.5), 0);
      const audio = buf.getChannelData(0)[100];
      let gl = null;
      try { const g = document.createElement("canvas").getContext("webgl"); const ext = g && g.getExtension("WEBGL_debug_renderer_info"); gl = g && ext ? g.getParameter(ext.UNMASKED_RENDERER_WEBGL) : "n/a"; } catch (e) { gl = "err"; }
      return { a, b, same: a === b, img: d1.join(","), imgSame: d1.join(",") === d2.join(","), cores: navigator.hardwareConcurrency, audio, gl };
    });
    await page.close();
    return r;
  }

  const plain = await probe("news.example.org", null);
  const siteA = await probe("news.example.org", "k1");
  const siteA2 = await probe("www.news.example.org", "k1");
  const siteB = await probe("shop.example.net", "k1");
  const nextSession = await probe("news.example.org", "k2");
  const excluded = await probe("news.example.org", "k1", { off: ["example.org"] });
  const strict = await probe("news.example.org", "k1", { strict: true });

  ok(siteA.same && siteA.imgSame, "the same site gets the same canvas answer every time");
  ok(siteA.a !== plain.a, "the canvas answer differs from the real one");
  ok(siteA.a === siteA2.a, "subdomains of one site share their noise");
  ok(siteA.a !== siteB.a, "another site gets a different canvas answer");
  ok(siteA.a !== nextSession.a, "a new session key gives new answers");
  ok(excluded.a === plain.a && excluded.cores === plain.cores, "sites with Shields off are left alone");
  const diff = siteA.img.split(",").filter((v, i) => v !== plain.img.split(",")[i]).length;
  ok(diff > 0 && diff <= 10, "only a few pixel values change (" + diff + ")");
  ok(siteA.cores >= 2 && siteA.cores <= plain.cores, "processor cores between 2 and the real count");
  ok(strict.cores === 2 || plain.cores <= 2, "strict mode reports two cores");
  ok(siteA.audio !== 0.5 && Math.abs(siteA.audio - 0.5) < 0.0001, "audio samples are scaled a hair");
  ok(plain.gl === "n/a" || plain.gl === "err" || strict.gl === "Mozilla", "strict mode hides the graphics chip name");

  // ---------- the remaining procedural rules ----------
  const page = await browser.newPage();
  await page.route("https://site.test/**", route => route.fulfill({ contentType: "text/html", body:
    `<!DOCTYPE html><html><head><style>.boxed{position:fixed} .tag::before{content:"Ad"}</style></head><body>
     <div class="card" data-kind="promo-1">a</div><div class="card" data-kind="story">b</div>
     <div class="banner boxed">c</div><div class="banner">d</div>
     <span class="tag">e</span><span>f</span>
     <section><p>Sponsored content</p></section><section><p>News</p></section></body></html>` }));
  await page.addInitScript(() => {
    window.browser = { runtime: { sendMessage(m) {
      if (m.op === "nb-cosmetic") return Promise.resolve({ exc: [], generichide: true, proc: [
        '{"selector":[{"type":"css-selector","arg":".card"},{"type":"matches-attr","arg":"\\"data-kind\\"=\\"/^promo/\\""}]}',
        '{"selector":[{"type":"css-selector","arg":".banner"},{"type":"matches-css","arg":"position: fixed"}]}',
        '{"selector":[{"type":"css-selector","arg":"span"},{"type":"matches-css-before","arg":"content: /Ad/"}]}',
        '{"selector":[{"type":"xpath","arg":"//section[p[contains(text(),\'Sponsored\')]]"}]}'] });
      return Promise.resolve(true);
    } } };
  });
  await page.addInitScript({ content: fs.readFileSync(path.join(X, "cosmetic.js"), "utf8") });
  await page.goto("https://site.test/");
  await page.waitForTimeout(500);
  const hidden = await page.evaluate(() => Array.from(document.querySelectorAll("body > *")).map(e => e.style.display === "none" ? 1 : 0).join(""));
  ok(hidden === "10101010", ":matches-attr, :matches-css, :matches-css-before and :xpath hide only their targets (" + hidden + ")");
  await page.close();

  // ---------- panel: modes, list fingerprints, sync ----------
  const html = fs.readFileSync(path.join(ROOT, "gecko-preview/app/src/main/assets/ui/panel.html"), "utf8");
  ok(!html.includes("Pro Max") && html.includes("<b>Lockdown</b>") && html.includes("<b>Disabled</b>"), "Shields modes are Disabled, Standard, Aggressive, Maximum and Lockdown");
  ok((html.match(/data-level="6"/g) || []).length >= 2 && html.includes("Expert filter depth"), "Extreme and Extreme+ remain as expert depth");
  ok(html.includes('data-set="fp_farble"') && html.includes('data-set="cname_uncloak"') && html.includes('data-set="fp_farble_strict"'), "fingerprint and CNAME switches");
  ok(!html.includes("Coming with encrypted sync"), "sync placeholders are gone");

  const p = await browser.newPage({ viewport: { width: 390, height: 860 } });
  const errs = []; p.on("pageerror", e => errs.push(e.message));
  await p.route(/^https?:/, r => r.abort());
  await p.addInitScript(() => {
    window.calls = [];
    window.state = { level: 6, version: "0.3.42", home: false, host: "a.com", url: "https://a.com", siteOn: true, accountPilot: true, lab: true, priv: false,
      set: { js: true, fp_farble: true, cname_uncloak: true }, cname: { supported: true, lookups: 12, uncloaked: 3, blocked: 2 },
      lists: { items: [{ id: "easylist", name: "EasyList", lic: "GPL", has: true, size: 100, at: Date.now(), sha: "ab12cd34ef56aa99bb88", rulesN: 59155, guard: "" }], engine: {} },
      account: { name: "Santosh", email: "s@example.com", minutes: 40 },
      sync: { on: false, bm: true, set: true, hist: false, last: 0, status: "", keyId: "" } };
    window.NB = new Proxy({ state: () => JSON.stringify(window.state), syncCode: () => "ABCD-EFGH-IJKL" }, { get: (o, k) => k in o ? o[k] : (...a) => { window.calls.push([k, ...a]); return "[]"; } });
  });
  await p.goto("data:text/html;base64," + Buffer.from(html).toString("base64"));
  await p.evaluate(() => UI.show("settings"));
  await p.waitForTimeout(150);
  ok(await p.isVisible("#labNote"), "Lab builds say so at the top of Settings");
  await p.click('#accountPilotEntry button');
  await p.waitForTimeout(100);
  ok((await p.textContent("#apSyncTitle")) === "Sync is off" && await p.isVisible("#apSyncOff") && !(await p.isVisible("#apSyncOn")), "sync off: start and join buttons");
  await p.click('[data-sync-act="start"]');
  await p.click('[data-sync-act="showjoin"]');
  await p.fill("#apSyncCodeIn", "abcd-efgh");
  await p.click('[data-sync-act="join"]');
  await p.click('label.row:has([data-sync="hist"])');
  let calls = await p.evaluate(() => window.calls.filter(c => c[0].startsWith("sync")));
  ok(calls.some(c => c[0] === "syncStart") && calls.some(c => c[0] === "syncJoin" && c[1] === "abcd-efgh") && calls.some(c => c[0] === "syncKind" && c[1] === "hist" && c[2] === true), "start, join and history switch reach the app");
  await p.evaluate(() => { state.sync = { on: true, bm: true, set: true, hist: true, last: Date.now() - 120000, status: "Synced · 12 bookmarks", keyId: "ab12cd34" }; UI.show("settings"); });
  await p.click('#accountPilotEntry button');
  await p.waitForTimeout(100);
  ok((await p.textContent("#apSyncTitle")) === "Sync is on" && /2 min ago/.test(await p.textContent("#apSyncSub")), "sync on: status and last sync time");
  await p.click('[data-sync-act="code"]');
  ok((await p.textContent("#apSyncCode")) === "ABCD-EFGH-IJKL", "the sync code is shown only when asked");
  await p.click('[data-sync-act="code"]');
  ok(!(await p.isVisible("#apSyncCode")), "and hidden again");
  await p.click('[data-sync-act="now"]'); await p.click('[data-sync-act="off"]'); await p.click('[data-sync-act="delete"]');
  calls = await p.evaluate(() => window.calls.map(c => c[0]));
  ok(["syncNow", "syncOff", "syncDelete"].every(k => calls.includes(k)), "sync now, off and delete reach the app");
  const wide = await p.evaluate(() => [...document.querySelectorAll("#settings *")].filter(e => { const r = e.getBoundingClientRect(); return r.width && r.right > innerWidth + 1; }).length);
  ok(wide === 0, "nothing wider than the phone");
  await p.evaluate(() => UI.show("settings"));
  await p.click('[data-sp="shields"]');
  await p.waitForTimeout(100);
  ok(/12 names looked up, 3 aliases found, 2 hidden trackers blocked/.test(await p.textContent("#cnInfo")), "CNAME counters");
  ok(/strict/.test(await p.textContent("#fpInfo")), "Lockdown means strict randomisation");
  ok(errs.length === 0, "no script errors: " + errs.join(" | "));
  await browser.close();
  console.log(passed + " checks passed (fingerprint randomisation, procedural rules, modes, sync page).");
})().catch(e => { console.error(e); process.exit(1); });
