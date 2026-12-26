// Shorts and the floating window, in a real browser: the page is a stand-in for m.youtube.com that sizes its player
// from script when the window changes size, as YouTube does. The window shrinks to a floating window and comes back.
// The order of "window is big again" and "the app says floating is over" is not fixed on a phone, so both are tried.
"use strict";
const pw = require("playwright-core");
const { readFileSync } = require("node:fs");
const path = require("node:path");
const assert = require("node:assert/strict");
const media = readFileSync(process.env.MEDIA_JS || path.join(__dirname, "../gecko-preview/app/src/main/assets/nbext/media.js"), "utf8");
const FULL = { width: 412, height: 774 }, SMALL = { width: 150, height: 266 };

// kind: how the page reacts to a new window size.
const page = kind => `<!doctype html><html><head><meta name="viewport" content="width=device-width"><style>
html,body{margin:0;height:100%;background:#000;overflow:hidden}
#reel{position:relative;height:100vh;overflow:hidden}#shorts-player{position:relative;overflow:hidden;width:100%}
#shorts-player video{position:absolute}.meta{position:absolute;bottom:0;color:#fff}</style></head><body>
<ytm-reel-item-renderer is-active id="reel"><div id="shorts-player" class="html5-video-player"><div class="html5-video-container"><video muted loop playsinline></video></div></div><div class="meta">title</div></ytm-reel-item-renderer>
<script>
const box=document.getElementById("shorts-player"), v=document.querySelector("video"), log=window.log=[];
// Fills the width; the box takes the height that the video really has on the page (YouTube reads it back from there).
function size(){
  const w=innerWidth,h=innerHeight; log.push(w+"x"+h);
  const k=${JSON.stringify(kind)};
  const s=Math.max(w/v.videoWidth,h/v.videoHeight)||1, W=Math.round(v.videoWidth*s), H=Math.round(v.videoHeight*s);
  v.style.width=W+"px"; v.style.height=H+"px"; v.style.left=Math.round((w-W)/2)+"px"; v.style.top=Math.round((h-H)/2)+"px";
  box.style.height=(k==="reads" ? Math.min(h, v.getBoundingClientRect().height, box.scrollHeight||h) : h)+"px";
}
let t; const later=()=>{clearTimeout(t);t=setTimeout(size,${kind === "slow" ? 60 : 0});};
${kind === "shrinks-only" ? 'let last=0;addEventListener("resize",()=>{if(!last||innerWidth<last){last=innerWidth;later();}});' : 'addEventListener("resize",later);'}
const c=document.createElement("canvas");c.width=180;c.height=320;const g=c.getContext("2d");let n=0;setInterval(()=>{g.fillStyle=n++%2?"#246":"#642";g.fillRect(0,0,180,320)},40);
v.srcObject=c.captureStream(25);v.onloadedmetadata=()=>{size();v.play()};
</script></body></html>`;

// The player lives in a frame, and the frame changes size. Changing the browser window itself does not work here: while
// a video floats, media.js keeps the window's "resize" event to itself, and Playwright's Firefox waits for that event.
const HOST = `<!doctype html><style>html,body{margin:0}iframe{border:0;display:block;width:${FULL.width}px;height:${FULL.height}px}</style><iframe id="w" allow="autoplay" src="/shorts/abcdefghijk"></iframe>`;

(async () => {
  const gecko = process.env.GECKO === "1";
  const browser = await (gecko ? pw.firefox : pw.chromium).launch({ ...(!gecko && process.env.CHROMIUM_PATH ? { executablePath: process.env.CHROMIUM_PATH } : {}), args: gecko ? [] : ["--no-sandbox", "--autoplay-policy=no-user-gesture-required"] });
  let n = 0, bad = 0;
  const say = (ok, what, more) => { n++; if (!ok) { bad++; console.log("FAIL " + what + " " + JSON.stringify(more)); } };
  try {
    for (const kind of ["plain", "slow", "reads", "shrinks-only"]) for (const order of ["window-first", "app-first", "together"]) for (const auto of [false, true]) {
      const top = await browser.newPage({ viewport: { width: 500, height: 900 } });
      const errors = []; top.on("pageerror", e => errors.push(String(e)));
      await top.route("**/*", r => r.fulfill({ contentType: "text/html", body: r.request().url().endsWith("/host") ? HOST : page(kind) }));
      await top.addInitScript("window.NBMedia={state(){}, message(){}};");
      await top.goto("https://m.youtube.com/host");
      const p = await (await top.$("#w")).contentFrame();
      const resize = s => top.evaluate(s => { const w = document.getElementById("w"); w.style.width = s.width + "px"; w.style.height = s.height + "px"; }, s);
      await p.waitForFunction(() => { const v = document.querySelector("video"); return v.videoWidth > 0 && !v.paused; });
      await p.evaluate(media);
      await top.waitForTimeout(600);
      const look = () => p.evaluate(() => {
        const r = document.querySelector("video").getBoundingClientRect(), b = document.getElementById("shorts-player").getBoundingClientRect(), v = document.querySelector("video");
        const seen = Math.max(0, Math.min(r.bottom, b.bottom, innerHeight) - Math.max(r.top, b.top, 0));
        return { video: [r.left, r.top, r.width, r.height].map(Math.round), box: Math.round(b.height), seen: Math.round(seen), marks: document.querySelectorAll(".__nbpipv,.__nbparent,.__nbpip").length, fixed: getComputedStyle(v).position, playing: !v.paused };
      });
      const before = await look();
      if (!auto) await p.evaluate(() => window.__nbMedia.preparePip());
      await resize(SMALL);
      await p.evaluate(() => { window.__nbMedia.enterPip(); window.__nbMedia.pip(true); });
      await top.waitForTimeout(300);
      const inside = await look();
      say(inside.video.join() === "0,0,150,266", kind + " " + order + " fills the floating window", inside);
      if (order === "window-first") { await resize(FULL); await top.waitForTimeout(150); await p.evaluate(() => window.__nbMedia.pip(false)); }
      else if (order === "app-first") { await p.evaluate(() => window.__nbMedia.pip(false)); await top.waitForTimeout(150); await resize({ width: 412, height: 520 }); await top.waitForTimeout(80); await resize(FULL); }
      else await Promise.all([resize(FULL), p.evaluate(() => window.__nbMedia.pip(false))]);
      await top.waitForTimeout(1500);
      const after = await look();
      say(JSON.stringify(after) === JSON.stringify(before), kind + " " + order + (auto ? " (no warning before)" : "") + ": the video comes back as it was", { before, after });
      say(!errors.length, "no page errors", errors);
      await top.close();
    }
  } finally { await browser.close(); }
  console.log((bad ? bad + " of " + n + " FAILED" : "Shorts after the floating window: " + n + " checks passed") + " in " + (gecko ? "Firefox" : "Chromium"));
  process.exit(bad ? 1 : 0);
})().catch(e => { console.error(e); process.exit(1); });
