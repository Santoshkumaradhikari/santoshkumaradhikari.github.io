// The scriptlets added in Lab 0.3.45, in a real browser page with made-up answers shaped like the ones Facebook, X,
// Pinterest and video sites send. The rules are the ones uBlock Origin and AdGuard publish for those sites.
"use strict";
const pw = require("playwright-core");
const { readFileSync } = require("node:fs");
const path = require("node:path");
const http = require("node:http");
const assert = require("node:assert/strict");
const dir = path.join(__dirname, "../gecko-preview/app/src/main/assets/nbext/");
const lib = readFileSync(dir + "scriptlets.js", "utf8"), yt = readFileSync(dir + "ytclean.js", "utf8");

const rules = [
  // Facebook
  ["jsonl-edit-xhr-response", '.data.viewer.news_feed.edges.*[?.category=="SPONSORED"].node', "propsToMatch", "/graphql"],
  ["jsonl-edit-xhr-response", '..node[?.*.__typename=="SponsoredData"]', "propsToMatch", "/graphql"],
  ["json-prune-xhr-response", "data.viewer.instream_video_ads data.scrubber", "", "/api/graphql"],
  ["json-edit", "..nodes.*[?.sponsored_data]", "matches", "/^.{200,}/"],
  ["prevent-dom-bypass", "Node.prototype.appendChild", "JSON.parse"],
  ["prevent-dom-bypass", "Node.prototype.appendChild", "XMLHttpRequest.prototype"],
  // X
  ["json-prune-xhr-response", "data.home.home_timeline_urt.instructions.[].entries.[-].content.itemContent.promotedMetadata", "", "propsToMatch", "url:/Home"],
  // Pinterest, both ways AdGuard writes it
  ["json-prune-xhr-response", "$.resource_response.data[?(@.is_promoted==true)]", "", "UserHomefeedResource", "", "jsonpath"],
  ["json-prune", "$..data.*[?(@.is_promoted==true || @.story.has_affiliate==true)]"],
  // TikTok (AdGuard: "*" and the address as third argument)
  ["json-prune-fetch-response", "itemList.[-].ad_info.ad_id", "", "propsToMatch", "url:api/recommend/item_list/"],
  // Video playlists
  ["m3u-prune", "/ads-cdn\\.example/", ".m3u8"],
  ["xml-prune", 'xpath(//*[name()="MPD"]/@mediaPresentationDuration | //*[name()="Period"][.//*[name()="BaseURL" and contains(text(),"/ads-")]])', "", ".mpd"],
  ["xml-prune", "VAST > Ad", "", "/vast"],
  // Pages
  ["remove-node-text", "script", "adblock-wall"],
  ["remove-node-text", "script", "/popMagic/", "condition", "ZONE"],
  ["abort-on-stack-trace", "document.getElementById", "mountWall"],
  ["set-cookie", "consent", "accepted"],
  ["set-cookie", "evil", "<script>"],
  ["remove-cookie", "/^track_/"],
  ["href-sanitizer", 'a[href*="/redirect?"]', "?q"],
  ["set-attr", "img.lazy", "src", "[data-src]"],
  ["set-attr", "img.lazy", "onerror", "[data-src]"],
  ["set-attr", "a.js", "href", "[data-js]"],
  ["prevent-element-src-loading", "script", "ads-loader"],
  ["prevent-innerHTML", "#wall"],
  ["hide-in-shadow-dom", ".ad-banner"],
  ["nowebrtc"], ["nofab"], ["popads-dummy"],
  // Refused: writes a value, unknown syntax, trusted
  ["json-edit", ".isAdFree=true"], ["json-edit", "..x[?.y~=1]"], ["trusted-json-edit", ".a=1"]
];

const edge = (id, ad) => JSON.stringify({ label: "feed$stream", data: { category: ad ? "SPONSORED" : "ORGANIC", node: { id, text: "post " + id } } });
const jsonl = [
  JSON.stringify({ data: { viewer: { news_feed: { edges: [{ category: "ORGANIC", node: { id: "p1" } }, { category: "SPONSORED", node: { id: "ad1" } }, { category: "ORGANIC", node: { id: "p2" } }] } } } }),
  edge("p3"), JSON.stringify({ data: { node: { id: "ad2", sponsored: { __typename: "SponsoredData", ad_id: 9 } } } }), edge("p4")];
const m3u = "#EXTM3U\n#EXT-X-VERSION:3\n#EXT-X-TARGETDURATION:6\n#EXTINF:6,\nhttps://v.example/1.ts\n#EXT-X-DISCONTINUITY\n#EXTINF:6,\nhttps://ads-cdn.example/a1.ts\n#EXTINF:6,\nhttps://ads-cdn.example/a2.ts\n#EXT-X-DISCONTINUITY\n#EXTINF:6,\nhttps://v.example/2.ts\n#EXT-X-ENDLIST\n";
const mpd = '<?xml version="1.0"?><MPD xmlns="urn:mpeg:dash:schema:mpd:2011" mediaPresentationDuration="PT60S"><Period id="1"><BaseURL>https://v.example/main/</BaseURL></Period><Period id="2"><BaseURL>https://v.example/ads-7/</BaseURL></Period></MPD>';
const answers = {
  "/Home": { data: { home: { home_timeline_urt: { instructions: [{ entries: [{ id: 1, content: { itemContent: {} } }, { id: 2, content: { itemContent: { promotedMetadata: {} } } }, { id: 3, content: {} }] }] } } } },
  "/resource/UserHomefeedResource": { resource_response: { data: [{ id: 1 }, { id: 2, is_promoted: true }, { id: 3, is_promoted: false }] } },
  "/api/recommend/item_list/": { itemList: [{ id: 1 }, { id: 2, ad_info: { ad_id: 5 } }, { id: 3 }] }
};

const page = `<!doctype html><html><head><script>
document.cookie = "track_me=1; path=/";
window.wallRan = window.popRan = window.popOther = false; window.results = {};
</script>
<script>window.wallRan = true; /* adblock-wall */</script>
<script>window.popRan = true; var popMagic = "ZONE";</script>
<script>window.popOther = true; var other = "popMagic";</script>
<script>
function mountWall(){ try { document.getElementById("x"); return "mounted"; } catch (e) { return "aborted"; } }
results.stack = mountWall(); results.stackOther = (function fine(){ document.getElementById("x"); return "ok"; })();
results.native = JSON.parse.toString() + XMLHttpRequest.prototype.open.toString() + Function.prototype.toString.toString() + Function.prototype.toString.call(fetch);
</script></head><body>
<a id="r" href="https://out.example/redirect?q=https%3A%2F%2Fgood.example%2Fpage&t=1">x</a>
<a id="rbad" href="https://out.example/redirect?q=javascript%3Aalert(1)">x</a>
<img class="lazy" data-src="/real.png"><a class="js" href="/ok" data-js="javascript:alert(1)">x</a><div id="wall">clean</div>
</body></html>`;

(async () => {
  let release;
  const server = http.createServer((q, s) => {
    const u = q.url.split("?")[0];
    if (u === "/api/graphql") {
      // Facebook's way: lines arrive one by one, here also cut in the middle of the third line.
      s.writeHead(200, { "content-type": "text/html" });
      s.write(jsonl[0] + "\n" + jsonl[1] + "\n" + jsonl[2].slice(0, 30));
      release = () => s.end(jsonl[2].slice(30) + "\n" + jsonl[3]);
      return;
    }
    if (u === "/release") { release(); s.end("ok"); return; }
    if (u === "/instream/api/graphql") { s.end(JSON.stringify({ data: { viewer: { id: 1, instream_video_ads: [1] }, scrubber: {} } })); return; }
    if (answers[u]) { s.writeHead(200, { "content-type": "application/json" }); s.end(JSON.stringify(answers[u])); return; }
    if (u === "/v.m3u8") { s.end(m3u); return; }
    if (u === "/only-ads.m3u8") { s.end("#EXTM3U\n#EXTINF:6,\nhttps://ads-cdn.example/a1.ts\n"); return; }
    if (u === "/v.mpd") { s.writeHead(200, { "content-type": "application/dash+xml" }); s.end(mpd); return; }
    if (u === "/vast") { s.writeHead(200, { "content-type": "text/xml" }); s.end('<VAST version="3.0"><Ad id="1"><InLine/></Ad></VAST>'); return; }
    if (u === "/bin.m3u8") { s.end(Buffer.from([0xff, 0xfe, 1, 2, 3])); return; }
    if (u.endsWith(".js")) { s.end("window.loaderRan=true"); return; }
    s.writeHead(200, { "content-type": "text/html" }); s.end(page);
  }).listen(0);
  const base = "http://127.0.0.1:" + server.address().port;
  const gecko = process.env.GECKO === "1";
  const browser = await (gecko ? pw.firefox : pw.chromium).launch({ ...(!gecko && process.env.CHROMIUM_PATH ? { executablePath: process.env.CHROMIUM_PATH } : {}), args: gecko ? [] : ["--no-sandbox"] });
  let n = 0;
  const is = (a, b, what) => { assert.deepEqual(a, b, what); n++; };
  try {
    const p = await browser.newPage();
    const errors = [];
    p.on("pageerror", e => errors.push(String(e)));
    await p.addInitScript("window.__nbPendingScriptlets=" + JSON.stringify(JSON.stringify(rules)) + ";\n" + lib);
    await p.goto(base + "/");
    const r = await p.evaluate(async () => {
      const o = {};
      const xhr = (url, type, method) => new Promise((ok, no) => { const x = new XMLHttpRequest(); x.open(method || "GET", url); if (type) x.responseType = type; x.onload = () => ok(x); x.onerror = no; x.send(); });
      // Facebook's reader: takes only the new part of responseText each time.
      o.fb = await new Promise(ok => {
        const x = new XMLHttpRequest(); let read = 0, all = "", released = false;
        const take = () => { const t = x.responseText; all += t.slice(read); read = t.length; };
        x.open("POST", "/api/graphql");
        x.onprogress = () => { take(); if (!released) { released = true; fetch("/release"); } };
        x.onload = () => { take(); ok(all); };
        x.send("q=1");
      });
      o.instream = JSON.parse((await xhr("/instream/api/graphql")).responseText);
      o.x = JSON.parse((await xhr("/i/../Home?variables=1")).responseText).data.home.home_timeline_urt.instructions[0].entries.map(e => e.id);
      o.xJson = (await xhr("/Home", "json")).response.data.home.home_timeline_urt.instructions[0].entries.map(e => e.id);
      o.pins = JSON.parse((await xhr("/resource/UserHomefeedResource")).responseText).resource_response.data.map(e => e.id);
      o.pins2 = JSON.parse('{"data":{"results":[{"id":1},{"id":2,"is_promoted":true},{"id":3,"story":{"has_affiliate":true}},{"id":4,"is_promoted":false}]}}').data.results.map(e => e.id);
      const tk = await fetch("/api/recommend/item_list/?x=1"); o.tkUrl = tk.url.endsWith("item_list/?x=1");
      o.tiktok = (await tk.json()).itemList.map(e => e.id);
      const pad = "x".repeat(200);
      o.nodes = JSON.parse(JSON.stringify({ pad, r: { nodes: [{ id: 1 }, { id: 2, sponsored_data: { ad: 1 } }, { id: 3 }] } })).r.nodes.map(e => e.id);
      o.small = JSON.parse('{"nodes":[{"sponsored_data":1}]}').nodes.length;
      o.free = "isAdFree" in JSON.parse('{"isAdFree":false}') && JSON.parse('{"isAdFree":false}').isAdFree;
      // the frame trick
      const f = document.createElement("iframe"); document.body.appendChild(f);
      o.frame = f.contentWindow.JSON.parse(JSON.stringify({ pad, r: { nodes: [{ id: 1 }, { id: 2, sponsored_data: { ad: 1 } }] } })).r.nodes.length;
      o.frameXhr = await new Promise(ok => { const x = new f.contentWindow.XMLHttpRequest(); x.open("GET", location.origin + "/Home"); x.onload = () => ok(JSON.parse(x.responseText).data.home.home_timeline_urt.instructions[0].entries.length); x.send(); });
      // video
      o.m3u = await (await fetch("/v.m3u8")).text();
      o.m3uXhr = (await xhr("/v.m3u8")).responseText === o.m3u;
      o.m3uBytes = new TextDecoder().decode((await xhr("/v.m3u8", "arraybuffer")).response) === o.m3u;
      o.onlyAds = (await (await fetch("/only-ads.m3u8")).text()).includes("a1.ts");
      o.bin = Array.from(new Uint8Array((await xhr("/bin.m3u8", "arraybuffer")).response));
      o.mpd = await (await fetch("/v.mpd")).text();
      o.mpdDoc = (await xhr("/v.mpd")).responseXML.getElementsByTagName("Period").length;
      o.vast = (await xhr("/vast")).responseText;
      // page tools
      o.cookie = document.cookie;
      o.href = document.getElementById("r").href; o.hrefBad = document.getElementById("rbad").href.startsWith("https://out.example/");
      const im = document.querySelector("img.lazy"); o.lazy = [im.getAttribute("src"), im.hasAttribute("onerror")]; o.jsHref = document.querySelector("a.js").getAttribute("href");
      const s = document.createElement("script"); s.src = "/ads-loader.js"; document.head.append(s);
      const s2 = document.createElement("script"); s2.setAttribute("src", "/ads-loader.js?2"); document.head.append(s2);
      document.getElementById("wall").innerHTML = "<b>turn off your ad blocker</b>"; o.wall = document.getElementById("wall").textContent;
      const h = document.createElement("div"); document.body.append(h); const root = h.attachShadow({ mode: "open" });
      root.innerHTML = '<p class="ad-banner">ad</p><p class="ok">ok</p>';
      o.fab = await new Promise(ok => new window.FuckAdBlock().onDetected(() => ok("found")).onNotDetected(() => ok("not found")));
      o.rtc = await new RTCPeerConnection().createOffer().then(() => "made", () => "refused");
      await new Promise(k => setTimeout(k, 200));
      o.shadow = [getComputedStyle(root.querySelector(".ad-banner")).display, getComputedStyle(root.querySelector(".ok")).display];
      o.loader = window.loaderRan === true;
      return Object.assign(o, { wallRan, popRan, popOther }, results);
    });
    const fb = r.fb.split("\n").map(l => JSON.parse(l));
    is(fb.length, 4, "Facebook: every line is still valid when read in parts");
    is(fb[0].data.viewer.news_feed.edges.map(e => e.node && e.node.id), ["p1", undefined, "p2"], "Facebook: sponsored edge emptied");
    is([fb[1].data.node.id, fb[2].data.node, fb[3].data.node.id], ["p3", undefined, "p4"], "Facebook: sponsored line emptied, posts kept");
    is(r.instream, { data: { viewer: { id: 1 } } }, "Facebook video: ad breaks removed");
    is(r.x, [1, 3], "X: promoted post removed"); is(r.xJson, [1, 3], "X: also as a ready JSON answer");
    is(r.pins, [1, 3], "Pinterest: promoted pin removed"); is(r.pins2, [1, 4], "Pinterest: either test");
    is([r.tiktok, r.tkUrl], [[1, 3], true], "TikTok: ad removed, address kept");
    is([r.nodes, r.small, r.free], [[1, 3], 1, false], "json-edit removes only, and only where it should");
    is([r.frame, r.frameXhr], [1, 2], "an empty frame gives no untouched functions");
    is(r.m3u.includes("ads-cdn"), false, "HLS: ad pieces gone");
    is((r.m3u.match(/#EXTINF/g) || []).length, 2, "HLS: video pieces kept with their length");
    is([r.m3uXhr, r.m3uBytes, r.onlyAds, r.bin], [true, true, true, [255, 254, 1, 2, 3]], "HLS: same by every way of asking; never emptied; bytes untouched");
    is([r.mpd.includes("/ads-7/"), r.mpd.includes("/main/"), r.mpd.includes("mediaPresentationDuration"), r.mpdDoc], [false, true, false, 1], "DASH: ad period gone");
    is(r.vast.includes("<Ad"), false, "VAST: no ad in the ad list");
    is([r.wallRan, r.popRan, r.popOther], [false, false, true], "inline ad scripts emptied before they ran");
    is([r.stack, r.stackOther], ["aborted", "ok"], "abort-on-stack-trace");
    is(r.cookie, "consent=accepted", "cookies: allowed value set, unsafe value refused, tracker removed");
    is([r.href, r.hrefBad], ["https://good.example/page", true], "real link restored; script address refused");
    is([r.lazy, r.jsHref], [["/real.png", false], "/ok"], "set-attr: no event handlers, no script addresses");
    is([r.loader, r.wall, r.shadow], [false, "clean", ["none", "block"]], "ad script not loaded, wall refused, shadow ad hidden");
    is([r.fab, r.rtc], ["not found", "refused"], "ad-block check and WebRTC");
    is((r.native.match(/\[native code\]/g) || []).length, 4, "changed functions still print as native");
    is(errors, [], "no page errors");

    // YouTube: feed ads, and a player answer the browser parsed itself.
    const y = await browser.newPage();
    await y.addInitScript(yt);
    await y.goto(base + "/");
    is(await y.evaluate(async () => {
      const pad = "x".repeat(200), ad = { adSlotRenderer: {} }, v = id => ({ richItemRenderer: { content: { videoRenderer: { videoId: id } } } });
      const feed = { pad, contents: [v("a"), { richItemRenderer: { content: ad } }, v("b"), { itemSectionRenderer: { contents: [ad, { videoRenderer: { videoId: "c" } }] } }] };
      const f = JSON.parse(JSON.stringify(feed));
      const s = document.createElement("script"); s.textContent = "var ytInitialData = " + JSON.stringify(feed) + ";"; document.head.append(s);
      return [f.contents.length, f.contents[2].itemSectionRenderer.contents.length, window.ytInitialData.contents.length, f.contents[1].richItemRenderer.content.videoRenderer.videoId];
    }), [3, 1, 3, "b"], "YouTube: feed ads removed, videos kept");
    // Element hiding in a feed that is still growing long after the page opened (the watch time is shortened here).
    const c = await browser.newPage();
    const cosmetic = readFileSync(dir + "cosmetic.js", "utf8").replace("WATCH_MS = 90000", "WATCH_MS = 300");
    assert.ok(cosmetic.includes("WATCH_MS = 300"));
    const proc = JSON.stringify({ selector: [{ type: "css-selector", arg: "div.post" }, { type: "has-text", arg: "/^(Sponsored|\u092a\u094d\u0930\u093e\u092f\u094b\u091c\u093f\u0924)/" }], action: null });
    await c.addInitScript("window.browser={runtime:{sendMessage:m=>Promise.resolve(m.op==='nb-cosmetic'?{exc:[],proc:[" + JSON.stringify(proc) + "],generichide:false}:null)}};\n" + cosmetic);
    await c.goto(base + "/");
    is(await c.evaluate(async () => {
      const add = t => { const d = document.createElement("div"); d.className = "post"; d.textContent = t; document.body.append(d); return d; };
      const wait = ms => new Promise(k => setTimeout(k, ms));
      await wait(700);
      const a = add("Sponsored: shoes"); await wait(1500);
      const b = add("\u092a\u094d\u0930\u093e\u092f\u094b\u091c\u093f\u0924 shoes"), ok = add("A friend's post, Sponsored"); await wait(1500);
      return [a, b, ok].map(x => getComputedStyle(x).display);
    }), ["none", "none", "block"], "ads added late in a long feed are still hidden");
    // Hiding rules with a text test inside :has(), as the engine sends them for Facebook and Instagram.
    const bg = readFileSync(dir + "background.js", "utf8");
    const nested = new Function(bg.slice(bg.indexOf("function hideCss("), bg.indexOf("function shortNames(")) + ";return {hideCss, nestedRules};")();
    const hide = [".plain-ad", "article:has(> .head span:has-text(/^(Sponsored|\u092a\u094d\u0930\u093e\u092f\u094b\u091c\u093f\u0924)$/)):not(:has(.friend))",
      "section:not(:has-text(keep)) > b.x", "div.lead:has(i:contains(Ad)) + p.body", "div:has(+ b:has-text(a))", "li:has(q:has-text(/(/))"];
    is(nested.hideCss(hide), ".plain-ad{display:none!important}", "only real CSS goes in the style sheet");
    is(nested.nestedRules(hide).length, 5, "the rest goes to the page script");
    const path1 = JSON.stringify({ selector: [{ type: "matches-path", arg: "/^\\/$/" }, { type: "css-selector", arg: " #screen-root > .promo" }], action: null });
    const path2 = JSON.stringify({ selector: [{ type: "matches-path", arg: "/marketplace" }, { type: "css-selector", arg: " #screen-root > .other" }], action: null });
    const attr = JSON.stringify({ selector: [{ type: "css-selector", arg: "a[href]" }, { type: "matches-attr", arg: 'href="/__cft__\\[0\\]=[-\\w]{20,}/"' }, { type: "upward", arg: "div.unit" }], action: null });
    const d = await browser.newPage();
    await d.addInitScript("window.browser={runtime:{sendMessage:m=>Promise.resolve(m.op==='nb-cosmetic'?" + JSON.stringify({ exc: [], proc: [path1, path2, attr], nested: nested.nestedRules(hide), generichide: true }) + ":null)}};\n" + readFileSync(dir + "cosmetic.js", "utf8"));
    await d.goto(base + "/");
    is(await d.evaluate(async () => {
      document.body.innerHTML = '<article id=a1><div class=head><span>Sponsored</span></div></article><article id=a2><div class=head><span>\u092a\u094d\u0930\u093e\u092f\u094b\u091c\u093f\u0924</span></div></article>'
        + '<article id=a3><div class=head><span>Sponsored</span></div><i class=friend></i></article><article id=a4><div class=head><span>Ram shared: Sponsored walk</span></div></article>'
        + '<section><b class=x id=b1>go</b></section><section>keep<b class=x id=b2>stay</b></section><div class=lead><i>Ad</i></div><p class=body id=p1>x</p><p class=body id=p2>x</p>'
        + '<div id=screen-root><div class=promo id=s1>x</div><div class=other id=s2>x</div></div>'
        + '<div class=unit id=u1><a href="?__cft__[0]=abcdefghij-klmnopqrstuvwxyz">x</a></div><div class=unit id=u2><a href="?__cft__[0]=short">x</a></div>';
      await new Promise(k => setTimeout(k, 1200));
      return Array.from(document.querySelectorAll("[id]")).filter(e => getComputedStyle(e).display === "none").map(e => e.id).join(" ") + "|" + document.body.innerHTML.includes("data-nb-");
    }), "a1 a2 b1 p1 s1 u1|false", "sponsored posts go, friends' posts stay");
    console.log("social feeds and video lists: " + n + " checks passed in " + (gecko ? "Firefox" : "Chromium") + " (made-up answers; not a live feed)");
  } finally { await browser.close(); server.close(); }
})().catch(e => { console.error(e); process.exit(1); });
