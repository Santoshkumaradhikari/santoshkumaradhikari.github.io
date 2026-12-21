"use strict";
// Nepal Browser GeckoView preview, layer 1 (opt-in "Block YouTube ads before they load").
// Runs in the page world at document_start on YouTube only, before YouTube's own scripts. It removes the ad
// fields from YouTube's player data, so the player never schedules an ad. Nothing is sent anywhere.
// Registered by background.js only while the setting is on; off by default because YouTube may notice it.
(function () {
  if (window.__nbYtPrune) return;
  Object.defineProperty(window, "__nbYtPrune", { value: true });

  var AD_KEYS = ["adPlacements", "playerAds", "adSlots", "adBreakHeartbeatParams"];
  var WRAPPERS = ["playerResponse", "response"];

  function clean(o, depth) {
    if (!o || typeof o !== "object" || depth > 3) return o;
    for (var i = 0; i < AD_KEYS.length; i++) if (Object.prototype.hasOwnProperty.call(o, AD_KEYS[i])) {
      try { delete o[AD_KEYS[i]]; } catch (e) { }
    }
    for (var j = 0; j < WRAPPERS.length; j++) {
      var inner = o[WRAPPERS[j]];
      if (inner && typeof inner === "object") clean(inner, depth + 1);
    }
    if (Array.isArray(o)) for (var k = 0; k < o.length && k < 8; k++) clean(o[k], depth + 1);
    return o;
  }

  // Keep wrapped functions looking native to page code that inspects them.
  function disguise(fn, original) {
    try {
      Object.defineProperty(fn, "name", { value: original.name });
      Object.defineProperty(fn, "length", { value: original.length });
      fn.toString = original.toString.bind(original);
    } catch (e) { }
    return fn;
  }

  // 1. Player data parsed from text (fetch().text() -> JSON.parse, inline config strings).
  var parse = JSON.parse;
  JSON.parse = disguise(function (text, reviver) {
    var value = parse.apply(this, arguments);
    if (typeof text === "string" && text.length > 200 &&
        (text.indexOf('"adPlacements"') >= 0 || text.indexOf('"playerAds"') >= 0 || text.indexOf('"adSlots"') >= 0)) clean(value, 0);
    return value;
  }, parse);

  // 2. Player data read with Response.json() (youtubei/v1/player and /next).
  var json = Response.prototype.json;
  Response.prototype.json = disguise(function () {
    var url = this.url || "";
    var p = json.apply(this, arguments);
    if (url.indexOf("/youtubei/v1/") < 0) return p;
    return p.then(function (v) { return clean(v, 0); });
  }, json);

  // 3. The first video's data, which the page assigns directly: var ytInitialPlayerResponse = {...}.
  function trap(name) {
    var value;
    try {
      Object.defineProperty(window, name, {
        configurable: true, enumerable: true,
        get: function () { return value; },
        set: function (v) { value = clean(v, 0); }
      });
    } catch (e) { }
  }
  trap("ytInitialPlayerResponse");
})();
