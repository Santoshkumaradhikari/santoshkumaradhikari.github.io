// Nepal Browser GeckoView 0.3.43: the Cast button on every video and audio player.
// Real page script in Chromium (media.js castInfo), the background page's reporting with a mock WebExtension API,
// the generated panel (Cast hub card and setting) and the app's source contracts.
const { chromium } = require("playwright-core");
const assert = require("node:assert/strict");
const fs = require("node:fs");
const os = require("node:os");
const path = require("node:path");
const vm = require("node:vm");
const { execFileSync } = require("node:child_process");

const G = "browser-app/gecko-preview/app/src/main";
const X = path.join(G, "assets/nbext");
const J = path.join(G, "java/np/com/santoshkumaradhikari/browser/gecko");
let n = 0;
const ok = (c, what) => { assert.ok(c, what); n++; };

function media() {
  const dir = fs.mkdtempSync(path.join(os.tmpdir(), "cast43-"));
  const v = path.join(dir, "clip.webm"), a = path.join(dir, "song.ogg");
  execFileSync("ffmpeg", ["-loglevel", "error", "-y", "-f", "lavfi", "-i", "testsrc=size=320x180:rate=10", "-t", "4", "-c:v", "libvpx", "-b:v", "150k", v]);
  execFileSync("ffmpeg", ["-loglevel", "error", "-y", "-f", "lavfi", "-i", "sine=frequency=440", "-t", "4", "-c:a", "libopus", a]);
  return { video: fs.readFileSync(v), audio: fs.readFileSync(a) };
}

function loadBackground() {
  const listeners = {}, posted = [];
  function api(p) {
    return new Proxy(function () { }, {
      get(t, k) {
        if (k === "then") return undefined;
        const name = p + "." + String(k);
        if (k === "addListener") return f => { (listeners[p] = listeners[p] || []).push(f); };
        if (name === "browser.runtime.connectNative") return () => ({ onMessage: { addListener() { } }, onDisconnect: { addListener() { } }, postMessage(m) { posted.push(m); } });
        if (name === "browser.runtime.getURL") return u => "moz-extension://uuid/" + u;
        return api(name);
      },
      apply() { return Promise.resolve([]); }
    });
  }
  const ctx = { browser: api("browser"), console, URL, setTimeout: () => 0, clearTimeout() { }, Promise, JSON, Date, Map, Set, Math };
  vm.createContext(ctx);
  vm.runInContext(fs.readFileSync(path.join(X, "background.js"), "utf8"), ctx);
  return { listeners, posted };
}

(async () => {
  // ---------- background.js: video for download and Cast; music and DASH for Cast only ----------
  const bg = loadBackground();
  const heard = bg.listeners["browser.webRequest.onHeadersReceived"][0];
  let id = 10;
  const res = (url, type, extra) => {
    bg.posted.length = 0;
    heard({ tabId: id++, statusCode: 200, url, documentUrl: "https://radio.example/", responseHeaders: [{ name: "Content-Type", value: type }, { name: "Content-Length", value: "5000000" }], ...(extra || {}) });
    return bg.posted.find(m => m.type === "media");
  };
  let m = res("https://radio.example/song.mp3", "audio/mpeg");
  ok(m && m.castOnly === true && m.mime === "audio/mpeg", "a music file is reported for Cast only");
  m = res("https://radio.example/stream", "audio/aacp");
  ok(m && m.castOnly === true, "an internet-radio stream type is reported for Cast only");
  m = res("https://cdn.example/manifest.mpd", "application/dash+xml");
  ok(m && m.castOnly === true, "a DASH description is reported for Cast only");
  m = res("https://cdn.example/v.mp4", "video/mp4");
  ok(m && m.castOnly === false && m.size === 5000000, "a video file is still reported for download and Cast");
  m = res("https://cdn.example/master.m3u8", "application/vnd.apple.mpegurl");
  ok(m && m.hls === true && m.castOnly === false, "an HLS playlist is still reported as before");
  ok(!res("https://cdn.example/seg1.m4a", "audio/mp4"), "audio pieces of a stream are not reported");
  ok(!res("https://cdn.example/seg1.ts", "video/mp2t"), "video pieces are not reported");
  ok(!res("https://cdn.example/list.m3u", "audio/x-mpegurl"), "old-style .m3u lists are not reported");
  ok(!res("https://cdn.example/page", "text/html"), "pages are not reported");
  ok(!res("https://cdn.example/pic.png", "image/png"), "images are not reported");

  // ---------- media.js castInfo in a real browser ----------
  const files = media();
  const mediaJs = fs.readFileSync(path.join(X, "media.js"), "utf8");
  const browser = await chromium.launch({ executablePath: process.env.CHROMIUM_PATH || undefined, args: ["--no-sandbox", "--autoplay-policy=no-user-gesture-required"] });
  try {
    const page = await browser.newPage();
    page.setDefaultTimeout(6000);
    await page.route("https://cast43.example/**", route => {
      const u = route.request().url();
      if (u.endsWith("/clip.webm")) return route.fulfill({ contentType: "video/webm", body: files.video });
      if (u.endsWith("/song.ogg")) return route.fulfill({ contentType: "audio/ogg", body: files.audio });
      return route.fulfill({ contentType: "text/html", body: "<!doctype html><title>Cast   test\n page</title><body></body>" });
    });
    await page.goto("https://cast43.example/");
    await page.evaluate(() => { window.NBMedia = { state() { } }; });
    await page.addScriptTag({ content: mediaJs });
    const info = () => page.evaluate(() => window.__nbMedia.castInfo());
    ok(await info() === "", "nothing to cast on a page without media");

    await page.evaluate(() => new Promise(r => { const v = document.createElement("video"); v.muted = true; v.src = "/clip.webm"; v.oncanplay = r; document.body.appendChild(v); }));
    await page.evaluate(() => new Promise(r => { const v = document.querySelector("video"); v.onplaying = () => setTimeout(r, 900); v.play(); }));
    await page.evaluate(() => document.querySelector("video").pause());
    const at = await page.evaluate(() => Math.floor(document.querySelector("video").currentTime * 1000));
    let p = (await info()).split("\n");
    ok(p.length === 7, "seven lines");
    ok(p[0] === "https://cast43.example/clip.webm", "the player's own address");
    ok(p[1] === "0" && p[2] === "0", "not built in the page, not protected");
    ok(at > 300 && +p[3] === at, "the position it reached");
    ok(p[4] === "video" && p[5] === "0", "a video with an end");
    ok(p[6] === "Cast test page", "the title on one line");

    await page.evaluate(() => { document.querySelector("video").remove(); });
    await page.evaluate(() => new Promise(r => { const a = document.createElement("audio"); a.src = "/song.ogg"; a.oncanplay = r; document.body.appendChild(a); }));
    p = (await info()).split("\n");
    ok(p[0] === "https://cast43.example/song.ogg" && p[4] === "audio", "a music player counts too");

    await page.evaluate(() => { document.querySelector("audio").remove(); });
    await page.evaluate(() => new Promise(r => {
      const v = document.createElement("video"); v.muted = true;
      const ms = new MediaSource(); v.src = URL.createObjectURL(ms); ms.onsourceopen = r; document.body.appendChild(v);
    }));
    p = (await info()).split("\n");
    ok(p[0] === "" && p[1] === "1", "a player built in the page gives no address");
    await page.close();

    // ---------- the panel ----------
    const html = fs.readFileSync(path.join(G, "assets/ui/panel.html"), "utf8");
    const ui = await browser.newPage({ viewport: { width: 360, height: 800 } });
    ui.setDefaultTimeout(4500);
    await ui.route("https://cast-panel.example/", r => r.fulfill({ contentType: "text/html", body: html }));
    await ui.addInitScript(() => {
      window.mode = { priv: false, set: { cast_controls: false, cast_button: true }, level: 1 };
      window.calls = []; window.sets = [];
      window.NB = new Proxy({
        state: () => JSON.stringify(window.mode),
        action: a => { window.calls.push(a); if (a === "cast") UI.show("castHub"); },
        set: (k, v) => window.sets.push([k, v])
      }, { get: (o, k) => k in o ? o[k] : (() => "[]") });
    });
    await ui.goto("https://cast-panel.example/");
    await ui.evaluate(() => UI.show("castHub"));
    const now = ui.getByRole("button", { name: "Cast this page's media" });
    ok(await now.isHidden(), "Chromecast controls off hides the hub's Cast button");
    await ui.evaluate(() => { window.mode.set.cast_controls = true; UI.refresh(); });
    ok(await now.isVisible() && await now.isEnabled(), "Chromecast controls on shows the hub's Cast button");
    await now.click();
    ok((await ui.evaluate(() => window.calls)).includes("cast_media"), "it asks the app to cast this page");
    const box = ui.locator('#castNow [data-set="cast_button"]');
    ok(await box.isChecked(), "the round button setting shows on");
    await box.uncheck();
    ok(JSON.stringify(await ui.evaluate(() => window.sets)) === JSON.stringify([["cast_button", false]]), "the switch saves the setting");
    ok(await ui.locator('#castHub').evaluate(e => e.scrollWidth <= e.clientWidth), "no sideways scrolling at 360 px");
    await ui.evaluate(() => { window.mode.priv = true; UI.refresh(); });
    ok(await ui.locator("#castNow").isHidden(), "hidden in private tabs");
    ok(html.split('data-set="cast_button"').length - 1 >= 2, "the setting is also in Settings");
    await ui.close();
  } finally {
    await browser.close();
  }

  // ---------- source contracts ----------
  const app = fs.readFileSync(path.join(J, "GeckoBrowserActivity.java"), "utf8");
  const cast = fs.readFileSync(path.join(J, "DirectCastActivity.java"), "utf8");
  ok(/private boolean canCast\(Tab t\) \{\s*return t != null && !t\.priv && !t\.home && on\("cast_controls", true\) && on\("cast_button", true\)/.test(app), "no Cast button in private tabs or home");
  ok(/castMedia\(Tab t\) \{\s*if \(!on\("cast_controls", true\)\) return;\s*if \(t == null \|\| t != cur \|\| t\.priv/.test(app), "casting only from the current regular tab");
  ok(app.includes('page(t, "castInfo"'), "asks the player at the moment you tap");
  ok(app.includes('setPackage("com.google.android.youtube")') && app.includes("CastMedia.youtubeLink(id, ms)"), "YouTube goes to its app at the same moment");
  const list = (re) => app.match(re)[1].split(/,\s*/);
  const keys = list(/String\[\] keys = \{("strip_tracking"[\s\S]*?)\};/), defs = list(/boolean\[\] defs = \{(true, false, true,[\s\S]*?)\};/);
  ok(defs[keys.indexOf('"cast_button"')] === "true", "the setting defaults to on");
  ok(app.includes("t.castSeen.clear();"), "a new page forgets the old addresses");
  ok(app.includes('if (m.optBoolean("castOnly")) return;'), "music and DASH never reach the download button");
  ok(app.includes('case "cast_media":'), "the hub's button is handled");
  ok(cast.includes("CastMedia.castable(given)") && cast.includes("TYPES.matcher(type).matches()"), "the Cast screen checks what it is given");
  ok(cast.includes("addSessionManagerListener(sessions, CastSession.class)") && cast.includes("removeSessionManagerListener"), "plays as soon as a Chromecast connects");
  ok(cast.includes("req.setCurrentTime(pageAt)") && cast.includes("STREAM_TYPE_LIVE"), "same moment; live streams at the live edge");
  ok(cast.includes("endCurrentSession(true)"), "Stop casting frees the TV");
  console.log(n + " Cast-everywhere checks passed (background reporting, real player info, panel, source contracts).");
})().catch(e => { console.error(e); process.exit(1); });
