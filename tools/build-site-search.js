#!/usr/bin/env node
/* Makes the two small data files behind the search box and the home page:

     site-search.json    everything the search box can find
     site-calendar.json  the Nepali calendar, for date answers and the home page

   Nothing is written by hand here: pages come from the site menu, chapters and
   lessons from the Canon, words from the glossary, calculators from Ganana,
   festivals and holidays from the Patro, stations from the radio page.

     node tools/build-site-search.js          write the files
     node tools/build-site-search.js --check  stop if they are out of date

   build.py runs this, so new pages and tools appear on the next push. */
"use strict";
const fs = require("fs"), path = require("path"), vm = require("vm");
const ROOT = path.join(__dirname, "..");
const read = f => fs.readFileSync(path.join(ROOT, f), "utf8");
const plain = s => s.replace(/<[^>]+>/g, "").replace(/&amp;/g, "&").replace(/&#39;|&rsquo;|&#x27;/g, "’").replace(/&quot;/g, "\"").replace(/&[lr]dquo;/g, "\"").replace(/&mdash;/g, "—").replace(/&ndash;/g, "–").replace(/&nbsp;/g, " ").replace(/&lt;/g, "<").replace(/&gt;/g, ">").replace(/&middot;/g, "·").replace(/\s+/g, " ").trim();
const run = (file, extra = {}) => { const c = { window: {}, ...extra }; c.globalThis = c; vm.createContext(c); vm.runInContext(read(file), c); return c; };
const need = (what, n, least) => { if (n < least) { console.error(`build-site-search: only ${n} ${what} found, expected at least ${least}`); process.exit(1); } };

/* Other words people type for a page, in English, Nepali and Nepali written in English letters. */
const WORDS = {
  "/": "home about author bio santosh profile",
  "/#contact": "email message hire",
  "/investors-canon/": "book nepse share market stock investing lagani sheyar शेयर लगानी किताब",
  "/investors-canon/framework.html": "overview map start",
  "/investors-canon/study-guide.html": "learning plan beginner order course",
  "/investors-canon/glossary.html": "dictionary meaning terms words शब्दकोश",
  "/investors-canon/first-purchase.html": "beginner demat meroshare buy first share how to",
  "/investors-canon/first-purchase-checklist.html": "checklist before buying",
  "/investors-canon/canon-score-engine.html": "calculator score company rating",
  "/research/": "company analysis report nepse",
  "/research/nabil-bank/": "nabil bank share analysis",
  "/research/chilime-hydropower/": "chcl hydro share analysis",
  "/radio/": "fm live listen online station रेडियो एफएम",
  "/stream/": "movies tv android app film",
  "/video-player/": "video player mp4 mkv subtitle android",
  "/patro/": "nepali calendar miti bikram sambat bs ad tithi holiday date converter पात्रो क्यालेन्डर मिति तिथि बिदा",
  "/patro/festivals/": "chadparva parva festival holiday list चाडपर्व बिदा",
  "/patro/culture/": "jatra culture tradition संस्कृति जात्रा",
  "/patro/news/": "samachar khabar headlines समाचार खबर",
  "/flights/": "ticket airfare plane cheap fare kathmandu london",
  "/ganana/": "calculator converter tools emi gst unit hisab गणना हिसाब क्याल्कुलेटर",
  "/ganana/scientific.html": "sin cos log calculator",
  "/ask/": "ai chat question answer offline",
  "/scanner/": "pdf scan document camera scanner",
  "/print/": "pdf printer merge combine sign",
  "/browser/": "adblock private secure web browser vpn tor",
  "/battery/": "battery health charging mah",
  "/budbridge/": "airpods earbuds battery",
  "/glass-home/": "launcher home screen android",
  "/ember/": "icon pack wallpaper theme samsung",
  "/#apps": "apk download android all apps",
};

/* The names people really type for a festival. */
const FESTIVAL_WORDS = {
  ghatasthapana: "dashain dasain start jamara navaratri", fulpati: "dashain dasain", ashtami: "dashain dasain", navami: "dashain dasain",
  dashami: "dashain dasain tika bijaya dussehra दशैं", kag: "tihar crow", kukur: "tihar dog", laxmi: "tihar deepawali diwali lakshmi तिहार", govardhan: "tihar nepal sambat goru",
  bhaitika: "tihar भाइटीका", newyear: "naya barsa navavarsha", shivaratri: "shivratri", holihill: "holi phagu", holiterai: "holi phagu", buddha: "purnima", janai: "rakhi",
  janmashtami: "krishna", teej: "tij", maghe: "makar", sonam: "losar", tamu: "losar", gyalpo: "losar", tollhosar: "losar", chhath: "chhat", eidfitr: "eid", eidadha: "eid",
  matatirtha: "mothers day aama", kushe: "fathers day buba", saune: "shrawan", dahichiura: "ropain paddy", constitution: "sambidhan diwas", basanta: "sarswati",
};

/* The everyday name that should bring this festival up first. */
const FESTIVAL_NAME = { dashami: "Dashain", laxmi: "Tihar", holihill: "Holi", eidfitr: "Eid", matatirtha: "Mothers Day", kushe: "Fathers Day", buddha: "Buddha Jayanti",
  janai: "Raksha Bandhan", sonam: "Lhosar", basanta: "Saraswati Puja", newyear: "Nepali New Year", shivaratri: "Shivaratri", teej: "Teej", chhath: "Chhath" };

/* ---- pages, from the menu on the home page ---- */
const home = read("index.html");
const menu = home.slice(home.indexOf("public-site-navigation:start"), home.indexOf("public-site-navigation:end"));
const pages = [];
for (const s of menu.matchAll(/<section data-tone="\w+"><h2>(.*?)<\/h2>([\s\S]*?)<\/section>/g)) {
  let main = "";
  for (const a of s[2].matchAll(/<a class="(sna-main|sna-sub)" href="([^"]+)"[^>]*>([\s\S]*?)<\/a>/g)) {
    const name = plain(a[3]), href = a[2].replace("https://santoshkumaradhikari.com.np", "");
    if (a[1] === "sna-main") main = name;
    pages.push([name, href, a[1] === "sna-main" ? plain(s[1]) : main, WORDS[href] || "", a[1] === "sna-main" ? 1 : 0]);
  }
}
need("pages", pages.length, 40);

/* ---- the book ---- */
const canon = read("investors-canon/js/search.js");
const list = name => JSON.parse(canon.match(new RegExp(`var ${name} = (\\[.*?\\]);\\n`))[1]);
const chapters = list("CHAPTERS").map(c => [c.t, c.s, c.n]);
const at = new Map(chapters.map((c, i) => [c[1], i]));
const lessons = list("LESSONS").filter(l => at.has(l.s)).map(l => [l.t, at.get(l.s), l.a, l.n]);
need("chapters", chapters.length, 118); need("lessons", lessons.length, 500);

/* ---- glossary ---- */
const words = [];
for (const m of read("investors-canon/glossary.html").matchAll(/<article class="gl-term[^"]*" id="([^"]+)"([^>]*)>([\s\S]*?)<\/article>/g)) {
  const attr = k => plain((m[2].match(new RegExp(`${k}="([^"]*)"`)) || [])[1] || "");
  const name = plain((m[3].match(/class="gl-name"[^>]*>([\s\S]*?)<\/a>/) || [])[1] || "");
  let def = plain((m[3].match(/class="gl-def"[^>]*>([\s\S]*?)<\/p>/) || [])[1] || "");
  if (def.length > 110) def = def.slice(0, 108).replace(/\s+\S*$/, "") + "…";
  if (name) words.push([name, m[1], def, [attr("data-full"), attr("data-np")].filter(Boolean).join(" ")]);
}
need("glossary words", words.length, 300);

/* ---- calculators and workspaces ---- */
const tools = run("ganana/hub-data.js").window.GananaStudios
  .filter(t => !/^\/(?!ganana\/)/.test(t.href))
  .map(t => [t.title, "/ganana/" + t.href.replace(/^\/ganana\//, "").replace(/\?v=[^#]*/, ""), t.description, t.group]);
const kit = run("ganana/toolkit.js");
for (const t of (kit.GananaToolkit || kit.window.GananaToolkit).tools)
  tools.push([t.title, "/ganana/tools.html#" + t.id, t.category, (t.aliases || []).join(" ")]);
need("calculators", tools.length, 150);

/* ---- radio stations that have a play button ---- */
const stations = JSON.parse(read("radio/index.html").match(/^const ST = (\[.*\]);$/m)[1])
  .filter(s => s.s && s.s.length)
  .map(s => [s.n, s.id, [s.f ? s.f + " MHz" : "", s.p].filter(Boolean).join(", ")]);
need("stations", stations.length, 300);

/* ---- calendar: day 0 is the first day of Baisakh of the first year here ---- */
const PD = run("patro/data.js").window.PD, FROM = 2000, TO = 2100, DETAIL = [2082, 2086];
const DAY = 864e5, epoch = Date.parse(PD.D0 + "T00:00:00Z");
const len = (y, m) => 29 + +PD.ML[(y - PD.Y0) * 12 + m];
const start = y => { let n = 0; for (let k = PD.Y0; k < y; k++) for (let m = 0; m < 12; m++) n += len(k, m); return n; };
const iso = n => new Date(epoch + n * DAY).toISOString().slice(0, 10);
const zero = start(FROM), d0 = start(DETAIL[0]), d1 = start(DETAIL[1] + 1);
const official = JSON.parse(read("patro/index.html").match(/^const OFFICIAL = (\[.*?\]);$/m)[1]);
const used = new Set(), days = [];
let k = 0;
for (let i = 0; i < PD.EV.length; i += 2) {
  k += PD.EV[i];
  const f = PD.FE[PD.EV[i + 1]];
  if (k < d0 || k >= d1 || !"PHO".includes(f[3])) continue;
  used.add(f[0]); days.push([k - d0, f[0]]);
}
const page = key => fs.existsSync(path.join(ROOT, "patro/festival", key, "index.html"));
const festivals = PD.FE.filter(f => used.has(f[0])).map(f => [f[0], f[1], f[2], f[3], page(f[0]) ? 1 : 0, FESTIVAL_WORDS[f[0]] || "", FESTIVAL_NAME[f[0]] || ""]);
need("festivals", festivals.length, 40);
const calendar = {
  note: "Made by tools/build-site-search.js from /patro/data.js. Month lengths up to 2083 BS are published; later ones are this site's forecast.",
  from: FROM, to: TO, day0: iso(zero), official: official[0][0],
  len: PD.ML.slice((FROM - PD.Y0) * 12, (TO + 1 - PD.Y0) * 12),
  detail: { from: DETAIL[0], to: DETAIL[1], day0: iso(d0), tithi: PD.TI.slice(d0, d1), days },
  festivals,
  holidays: official.map(h => [h[0], h[1], h[2], h[3], h[4], h[5] ? 1 : 0]),
};

const files = {
  "site-search.json": JSON.stringify({ pages, chapters, lessons, words, tools, stations }),
  "site-calendar.json": JSON.stringify(calendar),
};
let old = 0;
for (const [f, text] of Object.entries(files)) {
  const p = path.join(ROOT, f), same = fs.existsSync(p) && fs.readFileSync(p, "utf8") === text + "\n";
  if (same) continue;
  old++;
  if (!process.argv.includes("--check")) fs.writeFileSync(p, text + "\n");
}
console.log(`  ✓ search: ${pages.length} pages, ${chapters.length} chapters, ${lessons.length} lessons, ${words.length} words, ${tools.length} calculators, ${stations.length} stations, ${festivals.length} festivals`);
if (old && process.argv.includes("--check")) { console.error("build-site-search: run node tools/build-site-search.js"); process.exit(1); }
