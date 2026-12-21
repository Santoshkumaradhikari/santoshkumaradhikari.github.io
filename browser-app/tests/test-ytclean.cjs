// Checks the YouTube ad cleaner (nbext/ytclean.js) against the shapes of YouTube's real player data.
"use strict";
const fs = require("fs");
const path = require("path");
const vm = require("vm");
const assert = require("assert");

const src = fs.readFileSync(path.join(__dirname, "../gecko-preview/app/src/main/assets/nbext/ytclean.js"), "utf8");

function page(beforeCleaner) {
  const win = {};
  const ctx = vm.createContext(win);
  vm.runInContext("var window = this;", ctx);
  vm.runInContext("this.Response = function Response(t){ this.t = t; };" +
    "Response.prototype.json = function(){ return Promise.resolve(JSON.parse(this.t)); };", ctx);
  if (beforeCleaner) vm.runInContext(beforeCleaner, ctx);
  vm.runInContext(src, ctx);
  return ctx;
}

const player = {
  responseContext: {},
  playabilityStatus: { status: "OK" },
  streamingData: { formats: [] },
  videoDetails: { videoId: "kJQP7kiw5Fk" },
  adPlacements: [{ adPlacementRenderer: { config: { adPlacementConfig: { kind: "AD_PLACEMENT_KIND_START" } } } }],
  playerAds: [{ playerLegacyDesktopWatchAdsRenderer: {} }],
  adSlots: [{ adSlotRenderer: {} }],
  adBreakHeartbeatParams: "Q0FBJTNE"
};
const text = JSON.stringify(player);
const adKeys = ["adPlacements", "playerAds", "adSlots", "adBreakHeartbeatParams"];
function noAds(o, label) {
  for (const k of adKeys) assert.ok(!(k in o), label + ": " + k + " left in");
  assert.strictEqual(o.videoDetails.videoId, "kJQP7kiw5Fk", label + ": video data lost");
  assert.ok(o.streamingData, label + ": streams lost");
}

(async () => {
  // 1. The page writes "var ytInitialPlayerResponse = {...}" after the cleaner (the normal order).
  let p = page();
  vm.runInContext("var ytInitialPlayerResponse = " + text + ";", p);
  noAds(vm.runInContext("ytInitialPlayerResponse", p), "inline page data");
  noAds(vm.runInContext("window.ytInitialPlayerResponse", p), "inline page data via window");

  // 2. JSON.parse of a fetched player response (moving between videos).
  p = page();
  noAds(vm.runInContext("JSON.parse(" + JSON.stringify(text) + ")", p), "JSON.parse");

  // 3. Mobile "pbj" responses: an array with playerResponse inside.
  const pbj = JSON.stringify([{ page: "watch" }, { playerResponse: player }]);
  noAds(vm.runInContext("JSON.parse(" + JSON.stringify(pbj) + ")[1].playerResponse", p), "pbj array");

  // 4. Response.json().
  const r = await vm.runInContext("new Response(" + JSON.stringify(text) + ").json()", p);
  noAds(r, "Response.json");

  // 5. Shorts: sponsored reels are dropped, others kept.
  const reels = JSON.stringify({ entries: [
    { command: { reelWatchEndpoint: { videoId: "a" } } },
    { command: { reelWatchEndpoint: { videoId: "ad", adClientParams: { isAd: true } } } },
    { command: { reelWatchEndpoint: { videoId: "b" } } }
  ], trackingParams: "x".repeat(300) });
  const seq = vm.runInContext("JSON.parse(" + JSON.stringify(reels) + ")", p);
  assert.strictEqual(seq.entries.map(e => e.command.reelWatchEndpoint.videoId).join(","), "a,b", "Shorts ad kept");

  // 6. Data that is not a player response keeps its keys (feeds are left to the ad-box styles).
  const feed = JSON.stringify({ contents: {}, adSlots: [1], padding: "x".repeat(300) });
  assert.ok("adSlots" in vm.runInContext("JSON.parse(" + JSON.stringify(feed) + ")", p), "non-player data changed");

  // 7. Ordinary JSON.parse behaviour is unchanged (reviver, errors, small values).
  assert.strictEqual(vm.runInContext('JSON.parse("[1,2]", function(k,v){ return typeof v === "number" ? v*2 : v; })[1]', p), 4);
  assert.throws(() => vm.runInContext('JSON.parse("{bad")', p));
  assert.strictEqual(vm.runInContext('JSON.parse("5")', p), 5);

  // 8. Running twice does nothing more; the counter reports removals.
  vm.runInContext(src, p);
  assert.ok(vm.runInContext("window.__nbYtCleaned", p) >= 12, "counter");

  // 9. An object already present before the cleaner runs is cleaned too.
  p = page("this.ytInitialPlayerResponse = " + text + ";");
  noAds(vm.runInContext("ytInitialPlayerResponse", p), "data set before the cleaner");

  console.log("ytclean: all 9 checks passed");
})().catch(e => { console.error(e); process.exit(1); });
