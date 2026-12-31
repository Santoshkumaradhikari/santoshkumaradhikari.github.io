#!/usr/bin/env node
/* Tests the search box's own sums and its ranking against the site's other sources.
   Run: node tools/test-site-search.js   (after node tools/build-site-search.js) */
"use strict";
const fs = require("fs"), path = require("path"), assert = require("assert");
const root = path.resolve(__dirname, ".."), read = f => fs.readFileSync(path.join(root, f), "utf8"), json = f => JSON.parse(read(f));
const S = require("../site-search.js"), data = json("site-search.json"), cal = S.Calendar(json("site-calendar.json")), fx = json("patro/forex.json");
const DAY = 864e5, day = iso => Date.parse(iso + "T00:00:00Z") / DAY;
let n = 0; const ok = (value, message) => { n++; assert.ok(value, message); }, eq = (a, b, m) => { n++; assert.strictEqual(a, b, m); };

/* 1. The calendar agrees with patro/patro.txt, which the apps use, on the length of every month it lists. */
const [from, first, lengths] = read("patro/patro.txt").split("\n");
const start = cal.fromBs(+from, 1, 1); eq(start, day(first.trim()), "first day of " + from);
lengths.trim().split(";").forEach((y, i) => y.split(",").forEach((len, m) => eq(cal.length(+from + i, m + 1), +len, `${+from + i}/${m + 1}`)));
/* Every day of the calendar goes there and back. */
const c = cal.data; let d = cal.fromBs(c.from, 1, 1);
for (let y = c.from; y <= c.to; y++) for (let m = 1; m <= 12; m++) for (let k = 1; k <= cal.length(y, m); k++, d++) { const b = cal.toBs(d); if (b.y !== y || b.m !== m || b.d !== k || cal.fromBs(y, m, k) !== d) assert.fail(`${y}-${m}-${k}`); }
n++;
/* Fixed points printed on public calendars. */
[["2024-04-13", 2081, 1, 1], ["2025-04-14", 2082, 1, 1], ["2026-04-14", 2083, 1, 1], ["2015-04-25", 2072, 1, 12], ["2026-12-31", 2083, 9, 16]].forEach(([iso, y, m, k]) => eq(cal.fromBs(y, m, k), day(iso), iso));

/* 2. Answers: dates, money at the bank's own rates, land units as in Ganana, sums, lakh and crore, the time. */
const now = Date.parse("2026-12-31T06:00:00Z"), ask = q => S.answers(q, { cal, fx }, now), says = (q, title, more) => {
  const a = ask(q); ok(a.length, q + " has no answer"); if (title !== null) eq(a[0].title, title, q); if (more) ok((a[0].sub + " " + a[0].note).includes(more), `${q}: ${a[0].sub} ${a[0].note}`); return a;
};
says("today", "16 Poush 2083 BS"); says("31 Dec 2026 in BS", "16 Poush 2083 BS"); says("16 Poush 2083", "Thursday 31 December 2026"); says("2083-09-16", "Thursday 31 December 2026"); says("१६ पुस २०८३", "Thursday 31 December 2026");
says("15% of 2500", "375"); says("2+3*4", "14"); says("(2+3)*4", "20"); says("1 crore", "1,00,00,000", "10,000,000"); says("0.1+0.2", "0.3"); says("time in nepal", "11:45 in Nepal");
["2+", "hello", "1/0", "alert(1)", "constructor", "x".repeat(500)].forEach(q => eq(ask(q).length, 0, q.slice(0, 20) + " must have no answer"));
const rate = fx.rates && (Array.isArray(fx.rates) ? fx.rates.find(r => /GBP/.test(JSON.stringify(r))) : fx.rates.GBP); ok(rate, "GBP rate in patro/forex.json");
const buy = JSON.stringify(rate).match(/\d+\.\d+/g).map(Number)[0]; ok(ask("100 GBP")[0].title.replace(/[^\d.]/g, "") * 1 > 0 && ask("100 GBP")[0].note.includes(S.lakh(buy)), "100 GBP uses the bank's buying rate " + buy);
const FT = 0.09290304, unit = read("ganana/toolkit.js").match(/'ropani':(\d+)\*0\.09290304/), bigha = read("ganana/toolkit.js").match(/'bigha':(\d+)\*0\.09290304/);
ok(unit && bigha, "land units in ganana/toolkit.js"); says("5 ropani", S.lakh(5 * unit[1]).replace(".00", "") + " sq ft"); says("1 bigha", S.lakh(+bigha[1]).replace(".00", "") + " sq ft"); says("5 ropani", null, S.lakh(5 * unit[1] * FT) + " m²");

/* 3. What people look for comes first. */
const find = S.Finder(data, cal), top = (q, name) => { const h = find(q, 3); ok(h[0] && h[0].name.includes(name), `${q}: ${h.map(x => x.name).join(" | ")}`); };
[["dashain", "Vijaya Dashami"], ["dasain 2084", "Vijaya Dashami"], ["tihar", "Laxmi Puja"], ["दशैं", "Dashami"], ["nabil", "Nabil Bank"], ["patro", "Nepali Patro"], ["emi", "Loan EMI"], ["ipo", "IPO"], ["roe", "ROE"], ["flight", "Nepal Flight Finder"], ["browser", "Nepal Browser"],
 ["calculator", "Ganana"], ["radio", "Nepal FM Radio"], ["radio kantipur", "Radio Kantipur"], ["glosary", "Glossary"], ["contact", "Contact"], ["about", "About me"], ["print", "Nepal Print"], ["scan", "Nepal Scan"], ["canon", "The Investor"], ["sip", "SIP"], ["p/e", "P/E"]].forEach(x => top(...x));
["chapter 45", "ch 45"].forEach(q => eq(find(q, 1)[0].kind, "Chapter 45", q)); eq(find("zzzzqqq", 5).length, 0, "nonsense finds nothing");
ok(cal.inYear(find("dashain", 1)[0].key, 2084) !== null, "Dashain 2084 has a date");

/* 4. Every link the box can offer leads to a file and, where it has one, to a place on that page. */
const pages = new Map(), page = url => { if (!pages.has(url)) { const f = path.join(root, url.endsWith("/") ? url + "index.html" : url); pages.set(url, fs.existsSync(f) ? fs.readFileSync(f, "utf8") : null); } return pages.get(url); };
const link = href => { const [url, id] = href.split("#"), html = page(url || "/"); ok(html !== null, href + " is missing"); if (id && !/^\/(patro|radio|ganana)\//.test(url) && !/^\/ganana/.test(url)) ok(html.includes(`id="${id}"`), href + " has no such place"); };
const apart = ["/cv-website/", "/gosaikunda-website/"];   // two sites with their own repositories
data.pages.filter(p => !apart.includes(p[1])).forEach(p => link(p[1])); data.chapters.forEach(x => link("/investors-canon/chapters/" + x[1])); data.lessons.forEach(l => link("/investors-canon/chapters/" + data.chapters[l[1]][1] + "#" + l[2]));
data.words.forEach(w => link("/investors-canon/glossary.html#" + w[1])); data.tools.forEach(x => link(x[1])); c.festivals.forEach(f => link(f[4] ? "/patro/festival/" + f[0] + "/" : "/patro/festivals/"));
console.log(`  ✓ site search: ${n} checks passed`);
