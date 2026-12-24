// Nepal Browser GeckoView preview: YouTube ad cleaner (page world, document_start, YouTube pages only).
// YouTube sends its video ads inside the same data as the video: the player response carries "adPlacements",
// "playerAds" and "adSlots", and the ad streams from the same servers as the video, so blocking addresses cannot
// stop it. This removes those ad entries from the data before the player reads it, the way content blockers'
// "json-prune" rules do. The player then has no ad to schedule. media.js still mutes and skips anything left.
// The app registers this file only while Shields protect YouTube and "Block YouTube ads" is on.
(function () {
  "use strict";
  if (window.__nbYtClean) return;
  try { Object.defineProperty(window, "__nbYtClean", { value: true }); } catch (e) { return; }

  var AD_KEYS = ["adPlacements", "playerAds", "adSlots", "adBreakHeartbeatParams"];
  var PLAYER_KEYS = ["playabilityStatus", "videoDetails", "streamingData", "playerConfig"];
  var removed = 0;

  function has(o, k) { return Object.prototype.hasOwnProperty.call(o, k); }
  function isPlayer(o) {
    for (var i = 0; i < PLAYER_KEYS.length; i++) if (has(o, PLAYER_KEYS[i])) return true;
    return false;
  }
  function isAdEntry(e) {
    try {
      var p = e && e.command && e.command.reelWatchEndpoint && e.command.reelWatchEndpoint.adClientParams;
      return !!p && (p.isAd === true || p.isAd === "true");
    } catch (x) { return false; }
  }
  // Feed, search and "up next" lists: an entry that holds nothing but an ad slot is taken out of its list, so no empty
  // box is left behind and the ad is never requested. Entries of any other kind are not touched.
  var AD_ITEMS = ["adSlotRenderer", "promotedSparklesWebRenderer", "promotedVideoRenderer", "searchPyvRenderer", "inFeedAdLayoutRenderer", "displayAdRenderer", "companionSlotRenderer"];
  function isAdItem(e) {
    if (!e || typeof e !== "object" || Array.isArray(e)) return false;
    for (var i = 0; i < AD_ITEMS.length; i++) if (has(e, AD_ITEMS[i])) return true;
    var inner = e.richItemRenderer && e.richItemRenderer.content;
    return !!inner && isAdItem(inner);
  }
  function cleanFeed(o, budget) {
    if (!o || typeof o !== "object" || budget.n-- <= 0) return;
    if (Array.isArray(o)) {
      for (var i = o.length - 1; i >= 0; i--) if (isAdItem(o[i])) { o.splice(i, 1); removed++; } else cleanFeed(o[i], budget);
      return;
    }
    for (var k in o) if (has(o, k) && o[k] !== null && typeof o[k] === "object") cleanFeed(o[k], budget);
  }
  var FEED_AD = new RegExp('"(?:' + AD_ITEMS.join("|") + ')"');
  var PLAYER_AD = /"(adPlacements|playerAds|adSlots|adBreakHeartbeatParams|adClientParams)"/;

  // Cleans one parsed value in place and returns it. Only player data is touched: other data with an
  // "adSlots" key (feeds) keeps it, since the browser's ad-box styles already hide those slots.
  function clean(o, depth) {
    if (!o || typeof o !== "object" || depth > 3) return o;
    if (Array.isArray(o)) {
      for (var i = 0; i < o.length && i < 8; i++) clean(o[i], depth + 1);
      return o;
    }
    if (isPlayer(o)) {
      for (var k = 0; k < AD_KEYS.length; k++) if (has(o, AD_KEYS[k])) { try { delete o[AD_KEYS[k]]; removed++; } catch (x) { } }
    }
    if (has(o, "playerResponse")) clean(o.playerResponse, depth + 1);
    if (Array.isArray(o.entries) && o.entries.some(isAdEntry)) {
      // Shorts: drop sponsored entries from the sequence of reels.
      o.entries = o.entries.filter(function (e) { return !isAdEntry(e); });
      removed++;
    }
    return o;
  }

  // 1. JSON.parse: the player parses every response it fetches as text.
  var parse = JSON.parse;
  var cleanParse = function parse_(text, reviver) {
    var v = parse.apply(this, arguments);
    try { if (typeof text === "string" && text.length > 200 && PLAYER_AD.test(text)) clean(v, 0);
      if (typeof text === "string" && text.length > 200 && FEED_AD.test(text)) cleanFeed(v, { n: 300000 }); }
    catch (e) { }
    return v;
  };
  try { Object.defineProperty(cleanParse, "toString", { value: function () { return parse.toString(); } }); } catch (e) { }
  JSON.parse = cleanParse;

  // 2. Response.json(): parses without JSON.parse, so clean what it returns.
  if (window.Response && Response.prototype.json) {
    var json = Response.prototype.json;
    var cleanJson = function json_() { return json.apply(this, arguments).then(function (v) { try { clean(v, 0); cleanFeed(v, { n: 300000 }); } catch (e) { } return v; }); };
    try { Object.defineProperty(cleanJson, "toString", { value: function () { return json.toString(); } }); } catch (e) { }
    Response.prototype.json = cleanJson;
  }

  // XMLHttpRequest with responseType "json" is parsed by the browser itself, without JSON.parse.
  try {
    var X = window.XMLHttpRequest && XMLHttpRequest.prototype, resp = X && Object.getOwnPropertyDescriptor(X, "response");
    if (resp && resp.get) {
      var seen = new WeakSet();
      Object.defineProperty(X, "response", { configurable: true, enumerable: true, get: function () {
        var v = resp.get.call(this);
        if (v && this.responseType === "json" && typeof v === "object" && !seen.has(v)) { seen.add(v); try { clean(v, 0); cleanFeed(v, { n: 300000 }); } catch (e) { } }
        return v;
      } });
    }
  } catch (e) { }

  // 3. The first video's data is written into the page as "var ytInitialPlayerResponse = {...}". The page's own
  //    declaration assigns through this setter, so the player only ever sees the cleaned object.
  function trap(name, clean) {
    var value;
    var own = Object.getOwnPropertyDescriptor(window, name);
    if (own && !own.configurable) return;
    if (own && has(own, "value")) value = clean(own.value, 0);
    try {
      Object.defineProperty(window, name, {
        configurable: true, enumerable: true,
        get: function () { return value; },
        set: function (v) { value = clean(v, 0); }
      });
    } catch (e) { }
  }
  trap("ytInitialPlayerResponse", clean);
  trap("ytInitialData", function (v) { try { cleanFeed(v, { n: 300000 }); } catch (e) { } return v; });

  // For the app's diagnostics: how many ad entries were removed on this page.
  try { Object.defineProperty(window, "__nbYtCleaned", { get: function () { return removed; } }); } catch (e) { }
})();
