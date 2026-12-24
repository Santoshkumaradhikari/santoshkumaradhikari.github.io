// Runs nbext/scriptlets.js in a real browser page (Firefox when GECKO=1, else Chromium) and checks each scriptlet.
"use strict";
const pw = require("playwright-core");
const { readFileSync } = require("node:fs");
const path = require("node:path");
const http = require("node:http");
const assert = require("node:assert/strict");

const lib = readFileSync(path.join(__dirname, "../gecko-preview/app/src/main/assets/nbext/scriptlets.js"), "utf8");
const rules = [
  ["set-constant", "ads.enabled", "false"],
  ["set-constant", "late.flag", "true"],
  ["set-constant", "bad.value", "alert(1)"],
  ["abort-on-property-read", "adDetector"],
  ["abort-on-property-write", "adWriter"],
  ["abort-current-script", "document.title", "ADSCRIPT"],
  ["abort-current-script", "document.createElement", "ADSCRIPT2"],
  ["json-prune", "adPlacements playerAds", "videoDetails"],
  ["json-prune", "entries.[-].ad"],
  ["json-prune-fetch-response", "adSlots", "", "propsToMatch", "url:/player"],
  ["prevent-setTimeout", "showAdblockWall"],
  ["prevent-setInterval", "pollAds", "500"],
  ["nano-setTimeout-booster", "countdown", "5000", "0.001"],
  ["prevent-addEventListener", "click", "popunder"],
  ["prevent-fetch", "ads.example"],
  ["prevent-xhr", "tracker.example"],
  ["remove-attr", "onclick", "a.ad"],
  ["remove-class", "blurred", "", "stay"],
  ["no-window-open-if", "/pop/"],
  ["noeval-if", "adblock"],
  ["set-local-storage-item", "consent", "true"],
  ["trusted-set-cookie", "x", "y"]
];

const page = `<!doctype html><html><head><script>
window.results = {};
// set-constant
window.ads = { enabled: true }; results.adsEnabled = window.ads.enabled;
window.late = {}; window.late.flag = false; results.lateFlag = window.late.flag;
window.bad = { value: 5 }; results.badValue = window.bad.value;
// aopr
try { window.adDetector; results.aopr = "read"; } catch (e) { results.aopr = "aborted"; }
// aopw
try { window.adWriter = 1; results.aopw = "written"; } catch (e) { results.aopw = "aborted"; }
</script>
<script>/*ADSCRIPT*/ try { var t = document.title; results.acs = "ran"; } catch (e) { results.acs = "aborted"; }</script>
<script>try { var u = document.title; results.acsOther = "ran"; } catch (e) { results.acsOther = "aborted"; }</script>
<script>/*ADSCRIPT2*/ try { document.createElement("a"); results.acsMake = "ran"; } catch (e) { results.acsMake = "aborted"; }</script>
<script>try { results.acsMakeOther = document.createElement("a").tagName; } catch (e) { results.acsMakeOther = String(e); }</script>
<script>
var p = JSON.parse('{"videoDetails":{"id":1},"adPlacements":[1],"playerAds":[2],"x":1}');
results.prune = Object.keys(p).sort().join(",");
var q = JSON.parse('{"adPlacements":[1]}'); results.pruneNeeds = Object.keys(q).join(",");
var e = JSON.parse('{"entries":[{"id":1},{"id":2,"ad":true},{"id":3}]}'); results.pruneList = e.entries.map(function(x){return x.id;}).join(",");
window.timerRan = false; setTimeout(function showAdblockWall(){ window.timerRan = true; }, 10);
window.otherTimer = false; setTimeout(function fine(){ window.otherTimer = true; }, 10);
window.boosted = false; setTimeout(function countdown(){ window.boosted = true; }, 5000);
window.polls = 0; var pid = setInterval(function pollAds(){ window.polls++; }, 500);
window.clicked = false; document.addEventListener("click", function popunder(){ window.clicked = true; });
window.otherClick = false; document.addEventListener("click", function fine(){ window.otherClick = true; });
results.open = String(window.open("https://pop.example/"));
try { results.evalAd = String(eval("'adblock check'")); results.evalOk = String(eval("1+1")); } catch (x) { results.evalErr = String(x); }
results.storage = localStorage.getItem("consent");
</script></head><body><a class="ad" onclick="x()">ad</a><a class="ok" onclick="y()">ok</a><div class="blurred">x</div>
<script>
document.body.click();
fetch("https://ads.example/x.js").then(function(r){ return r.text(); }).then(function(t){ results.fetchBlocked = "empty:" + t.length; }, function(){ results.fetchBlocked = "failed"; });
fetch("/player").then(function(r){ return r.json(); }).then(function(j){ results.fetchPruned = Object.keys(j).sort().join(","); });
var x = new XMLHttpRequest(); x.open("GET", "https://tracker.example/t"); x.onload = function(){ results.xhr = "load:" + x.status; }; x.onerror = function(){ results.xhr = "error"; }; x.send();
setTimeout(function(){
  var d = document.createElement("div"); d.className = "blurred late"; document.body.appendChild(d);
}, 100);
</script></body></html>`;

(async () => {
  const server = http.createServer((req, res) => {
    if (req.url === "/player") { res.writeHead(200, { "content-type": "application/json" }); res.end('{"adSlots":[1],"video":2}'); return; }
    res.writeHead(200, { "content-type": "text/html" }); res.end(page);
  }).listen(0);
  const port = server.address().port;
  const gecko = process.env.GECKO === "1";
  const browser = await (gecko ? pw.firefox : pw.chromium).launch({
    ...(!gecko && process.env.CHROMIUM_PATH ? { executablePath: process.env.CHROMIUM_PATH } : {}),
    headless: true, ...(gecko ? {} : { args: ["--no-sandbox"] })
  });
  const ctx = await browser.newContext();
  // The same hand-over code background.js registers (attribute, then event), so either order works.
  await ctx.addInitScript({ content: "window.__nbPendingScriptlets = " + JSON.stringify(JSON.stringify(rules)) + "; window.dispatchEvent(new CustomEvent('nb-scriptlets', { detail: window.__nbPendingScriptlets }));" });
  await ctx.addInitScript({ content: lib });
  const p = await ctx.newPage();
  const errors = [];
  p.on("pageerror", e => errors.push(String(e)));
  const t0 = Date.now();
  await p.goto("http://127.0.0.1:" + port + "/");
  await p.waitForTimeout(1500);
  const r = await p.evaluate(() => Object.assign({}, window.results, {
    timerRan: window.timerRan, otherTimer: window.otherTimer, boosted: window.boosted, polls: window.polls,
    clicked: window.clicked, otherClick: window.otherClick,
    adOnclick: document.querySelector("a.ad").hasAttribute("onclick"), okOnclick: document.querySelector("a.ok").hasAttribute("onclick"),
    blurred: document.querySelectorAll(".blurred").length, applied: window.__nbScriptletsApplied, attr: "__nbPendingScriptlets" in window
  }));
  const ok = (k, v) => assert.deepEqual(r[k], v, k + ": " + JSON.stringify(r[k]));
  ok("adsEnabled", false); ok("lateFlag", true); ok("badValue", 5);
  ok("aopr", "aborted"); ok("aopw", "aborted");
  ok("acs", "aborted"); ok("acsOther", "ran");
  ok("acsMake", "aborted"); ok("acsMakeOther", "A");
  ok("prune", "videoDetails,x"); ok("pruneNeeds", "adPlacements"); ok("pruneList", "1,3");
  ok("timerRan", false); ok("otherTimer", true); ok("boosted", true); ok("polls", 0);
  ok("clicked", false); ok("otherClick", true);
  ok("open", "null"); ok("evalAd", "undefined"); ok("evalOk", "2"); ok("storage", "true");
  ok("fetchBlocked", "empty:0"); ok("fetchPruned", "video"); ok("xhr", "load:200");
  ok("adOnclick", false); ok("okOnclick", true); ok("blurred", 0); ok("attr", false);
  assert.ok(r.applied >= 15, "applied " + r.applied);
  assert.deepEqual(errors, []);

  // Other order: library first, rules handed over by event.
  const ctx2 = await browser.newContext();
  await ctx2.addInitScript({ content: lib });
  await ctx2.addInitScript({ content: "window.dispatchEvent(new CustomEvent('nb-scriptlets', { detail: '[[\"set-constant\",\"ads.enabled\",\"false\"]]' }));" });
  const p2 = await ctx2.newPage();
  await p2.goto("http://127.0.0.1:" + port + "/");
  assert.equal(await p2.evaluate(() => window.results.adsEnabled), false, "event hand-over");

  // No rules: nothing is wrapped.
  const ctx3 = await browser.newContext();
  await ctx3.addInitScript({ content: lib });
  const p3 = await ctx3.newPage();
  await p3.goto("http://127.0.0.1:" + port + "/");
  assert.equal(await p3.evaluate(() => window.results.adsEnabled), true, "no rules");
  assert.equal(await p3.evaluate(() => window.__nbScriptletsApplied), 0);

  await browser.close();
  server.close();
  console.log("scriptlets: 33 checks passed in " + (gecko ? "Firefox" : "Chromium") + " (" + (Date.now() - t0) + " ms)");
})().catch(e => { console.error(e); process.exit(1); });
