/* The search box on every page. It finds pages, chapters, glossary words, calculators, festivals and radio stations,
   and answers a few things itself: money at Nepal Rastra Bank rates, Nepali and English dates, land units and sums.
   Everything happens in the browser; what you type is not sent anywhere.
   Data: site-search.json and site-calendar.json (tools/build-site-search.js), /patro/forex.json. */
(function (root) {
  "use strict";

  /* ================= answers (no page needed, tested by tools/test-site-search.js) ================= */
  var DAY = 864e5, NEPAL = 345 * 6e4;                       // Nepal is 5 hours 45 minutes ahead of UTC
  var BS_EN = ["Baisakh", "Jestha", "Asar", "Shrawan", "Bhadra", "Asoj", "Kartik", "Mangsir", "Poush", "Magh", "Falgun", "Chaitra"];
  var BS_NE = ["बैशाख", "जेठ", "असार", "साउन", "भदौ", "असोज", "कात्तिक", "मंसिर", "पुस", "माघ", "फागुन", "चैत"];
  var AD_EN = ["January", "February", "March", "April", "May", "June", "July", "August", "September", "October", "November", "December"];
  var WD_EN = ["Sunday", "Monday", "Tuesday", "Wednesday", "Thursday", "Friday", "Saturday"];
  var WD_NE = ["आइतबार", "सोमबार", "मंगलबार", "बुधबार", "बिहीबार", "शुक्रबार", "शनिबार"];
  var TITHI = ["Pratipada", "Dwitiya", "Tritiya", "Chaturthi", "Panchami", "Shashthi", "Saptami", "Ashtami", "Navami", "Dashami", "Ekadashi", "Dwadashi", "Trayodashi", "Chaturdashi"];
  var BS_NAMES = {};
  [["baisakh", "baishakh", "vaisakh", "vaishakh", "बैशाख", "वैशाख"], ["jestha", "jeth", "jyestha", "जेठ", "जेष्ठ"], ["asar", "ashadh", "ashad", "asadh", "असार", "आषाढ"],
   ["shrawan", "saun", "sawan", "srawan", "साउन", "श्रावण"], ["bhadra", "bhadau", "bhadaw", "भदौ", "भाद्र"], ["asoj", "ashwin", "aswin", "ashoj", "असोज", "आश्विन"],
   ["kartik", "kattik", "कात्तिक", "कार्तिक"], ["mangsir", "marga", "mansir", "मंसिर", "मङ्सिर"], ["poush", "push", "pus", "paush", "पुस", "पौष"],
   ["magh", "माघ"], ["falgun", "phagun", "fagun", "phalgun", "फागुन", "फाल्गुन"], ["chaitra", "chait", "चैत", "चैत्र"]]
    .forEach(function (names, i) { names.forEach(function (n) { BS_NAMES[n] = i + 1; }); });

  function ascii(s) { return String(s).replace(/[०-९]/g, function (c) { return c.charCodeAt(0) - 0x966; }); }
  function deva(n) { return String(n).replace(/\d/g, function (c) { return String.fromCharCode(0x966 + +c); }); }
  function fold(s) {
    return ascii(s).toLowerCase().normalize("NFKD").replace(/[\u0300-\u036f]/g, "").normalize("NFC")
      .replace(/['’‘`]/g, "").replace(/[^\p{L}\p{M}\p{N}.%]+/gu, " ").trim();
  }
  /* 1234567.5 -> 12,34,567.5 as written in Nepal */
  function lakh(n, places) {
    var p = places === undefined ? 2 : places, s = Math.abs(n).toFixed(p), dot = s.indexOf("."), a = dot < 0 ? s : s.slice(0, dot), b = dot < 0 ? "" : s.slice(dot).replace(/\.?0+$/, "");
    if (p === 2 && b.length === 2) b += "0";
    if (a.length > 3) a = a.slice(0, -3).replace(/\B(?=(\d\d)+$)/g, ",") + "," + a.slice(-3);
    return (n < 0 ? "−" : "") + a + b;
  }
  function tidy(n) {
    if (!isFinite(n)) return null;
    var x = Math.abs(n) >= 1e15 || (n !== 0 && Math.abs(n) < 1e-6) ? n.toExponential(6) : String(+n.toPrecision(12));
    return x.replace("-", "−");
  }

  /* ---- calendar ---- */
  function Calendar(d) {
    var starts = [0], days0 = Date.parse(d.day0 + "T00:00:00Z") / DAY;
    var len = function (y, m) { return 29 + +d.len[(y - d.from) * 12 + m - 1]; };
    for (var y = d.from; y <= d.to; y++) { var n = 0; for (var m = 1; m <= 12; m++) n += len(y, m); starts.push(starts[starts.length - 1] + n); }
    var det0 = Date.parse(d.detail.day0 + "T00:00:00Z") / DAY, byDay = {}, fest = {};
    d.festivals.forEach(function (f) { fest[f[0]] = f; });
    d.detail.days.forEach(function (x) { (byDay[det0 + x[0]] = byDay[det0 + x[0]] || []).push(x[1]); });
    var self = {
      data: d, fest: fest, length: len,
      ok: function (y, m, day) { return y >= d.from && y <= d.to && m >= 1 && m <= 12 && day >= 1 && day <= len(y, m); },
      fromBs: function (y, m, day) { var n = starts[y - d.from]; for (var k = 1; k < m; k++) n += len(y, k); return days0 + n + day - 1; },
      toBs: function (day) {
        var n = day - days0; if (n < 0 || n >= starts[starts.length - 1]) return null;
        var i = 0; while (starts[i + 1] <= n) i++;
        n -= starts[i]; var m = 1; while (n >= len(d.from + i, m)) { n -= len(d.from + i, m); m++; }
        return { y: d.from + i, m: m, d: n + 1 };
      },
      tithi: function (day) {
        var c = d.detail.tithi[day - det0]; if (!c) return "";
        var t = "ABCDEFGHIJKLMNOPQRSTUVWXYZabcd".indexOf(c) + 1;
        return t === 15 ? "Purnima, full moon" : t === 30 ? "Aunsi, new moon" : TITHI[(t - 1) % 15] + (t < 15 ? ", waxing moon" : ", waning moon");
      },
      events: function (day) { return (byDay[day] || []).map(function (k) { return fest[k]; }); },
      holiday: function (day) {
        var b = self.toBs(day); if (!b) return null;
        for (var i = 0; i < d.holidays.length; i++) { var h = d.holidays[i]; if (h[0] === b.y && h[1] === b.m && h[2] === b.d) return h; }
        return null;
      },
      next: function (key, today) { for (var i = 0; i < d.detail.days.length; i++) { var x = d.detail.days[i]; if (x[1] === key && det0 + x[0] >= today) return det0 + x[0]; } return null; },
      /* The festival's day in a year someone typed: 2070 and later is read as BS, earlier as AD. */
      inYear: function (key, year) {
        for (var i = 0; i < d.detail.days.length; i++) {
          var x = d.detail.days[i], day = det0 + x[0];
          if (x[1] === key && (year >= 2070 ? self.toBs(day).y : adParts(day).y) === year) return day;
        }
        return null;
      },
      upcoming: function (today, limit) {
        var out = [];
        for (var i = 0; i < d.detail.days.length && out.length < limit; i++) { var x = d.detail.days[i], f = fest[x[1]]; if (det0 + x[0] > today && f[3] === "P") out.push([det0 + x[0], f]); }
        return out;
      }
    };
    return self;
  }
  function nepalToday(now) { return Math.floor(((now === undefined ? Date.now() : now) + NEPAL) / DAY); }
  function weekday(day) { return ((day + 4) % 7 + 7) % 7; }
  function adParts(day) { var x = new Date(day * DAY); return { y: x.getUTCFullYear(), m: x.getUTCMonth() + 1, d: x.getUTCDate() }; }
  function adText(day) { var a = adParts(day); return a.d + " " + AD_EN[a.m - 1] + " " + a.y; }
  function bsText(b) { return b.d + " " + BS_EN[b.m - 1] + " " + b.y; }
  function bsNepali(b) { return deva(b.y) + " " + BS_NE[b.m - 1] + " " + deva(b.d); }
  function away(n) {
    var a = Math.abs(n), y = Math.floor(a / 365.2425);
    if (a >= 731) return n > 0 ? "in " + y + " years" : y + " years ago";
    return n === 0 ? "today" : n === 1 ? "tomorrow" : n === -1 ? "yesterday" : n > 0 ? "in " + n + " days" : -n + " days ago";
  }
  function adDay(y, m, d) { var t = Date.UTC(y, m - 1, d), x = new Date(t); return x.getUTCMonth() === m - 1 && x.getUTCDate() === d ? t / DAY : null; }

  function dateAnswer(cal, day, today, asked) {
    var b = cal.toBs(day); if (!b) return null;
    var hol = cal.holiday(day), ev = cal.events(day).map(function (f) { return f[1]; }), note = [];
    if (hol) note.push("Public holiday: " + hol[3]);
    else if (ev.length) note.push(ev.join(", "));
    var t = cal.tithi(day); if (t) note.push(t);
    if (b.y > cal.data.official) note.push("Dates after " + cal.data.official + " BS are this site’s forecast");
    return {
      kind: "date", title: asked === "bs" ? WD_EN[weekday(day)] + " " + adText(day) : bsText(b) + " BS",
      sub: (asked === "bs" ? bsText(b) + " BS" : WD_EN[weekday(day)] + " " + adText(day)) + ", " + away(day - today), ne: bsNepali(b) + ", " + WD_NE[weekday(day)],
      note: note.join(". "), href: "/patro/#" + b.y + "-" + b.m + "-" + b.d, go: "Open in Nepali Patro"
    };
  }
  function dates(q, cal, now) {
    if (!cal) return [];
    var today = nepalToday(now), s = " " + ascii(q).toLowerCase().replace(/[,।]/g, " ").replace(/\b(\d{1,2})(st|nd|rd|th)\b/g, "$1") + " ", era = "";
    if (/\sad\s|english|a\.d/.test(s)) era = "ad"; if (/\sbs\s|b\.s|nepali|bikram/.test(s)) era = era || "bs";
    var into = s.match(/\s(?:in|to|into)\s+(?:the\s+)?(bs|b\.s\.?|nepali|bikram|ad|a\.d\.?|english)/);
    if (into) era = /^(bs|b\.s|nepali|bikram)/.test(into[1]) ? "ad" : "bs";              // the date itself is in the other calendar
    var made = function (day, asked) { var a = dateAnswer(cal, day, today, asked); return a ? [a] : []; };
    if (/^\s*(what\s+is\s+)?(today|todays date|today'?s date|aaja|aja|आज|miti|date today|nepali date|nepali miti)(\s+(in\s+)?(bs|nepali|date|nepal))*\s*$/.test(s)) return made(today, "");
    if (/^\s*(tomorrow|bholi|भोलि)\s*$/.test(s)) return made(today + 1, "");
    if (/^\s*(yesterday|hijo|हिजो)\s*$/.test(s)) return made(today - 1, "");
    var y, m, d, x;
    if ((x = s.match(/\s(\d{4})[-\/.](\d{1,2})[-\/.](\d{1,2})\s/))) { y = +x[1]; m = +x[2]; d = +x[3]; }
    else if ((x = s.match(/\s(\d{1,2})[-\/.](\d{1,2})[-\/.](\d{4})\s/))) { d = +x[1]; m = +x[2]; y = +x[3]; }
    if (y) {
      var asBs = cal.ok(y, m, d) ? made(cal.fromBs(y, m, d), "bs") : [], ad = adDay(y, m, d), asAd = ad === null ? [] : made(ad, "ad");
      if (era === "bs") return asBs; if (era === "ad") return asAd;
      if (y >= 2044) return asBs;
      if (y < cal.data.from) return asAd;
      asAd.concat(asBs).forEach(function (a) { a.if = true; });
      if (asAd[0]) asAd[0].label = "If " + y + " is AD"; if (asBs[0]) asBs[0].label = "If " + y + " is BS";
      return asAd.concat(asBs);
    }
    var parts = s.trim().split(/\s+/), nums = parts.filter(function (p) { return /^\d+$/.test(p); }).map(Number), bm = 0, am = 0;
    parts.forEach(function (p) {
      if (BS_NAMES[p]) bm = BS_NAMES[p];
      else if (/^[a-z]{3,}$/.test(p)) AD_EN.forEach(function (n, i) { if (n.toLowerCase().indexOf(p) === 0 || (p === "sept" && i === 8)) am = am || i + 1; });
    });
    if (!(bm || am) || !nums.length || nums.length > 2) return [];
    var allowed = /^(\d+|bs|ad|in|to|into|the|what|is|date|nepali|english|when|on|of|day|गते|gate|b\.s\.?|a\.d\.?|bikram|sambat)$/;
    if (!parts.every(function (p) { return allowed.test(p) || BS_NAMES[p] || AD_EN.some(function (n) { return n.toLowerCase().indexOf(p) === 0; }) || p === "sept"; })) return [];
    y = nums.filter(function (n) { return n > 32; })[0]; d = nums.filter(function (n) { return n <= 32; })[0];
    if (!d) return [];
    if (bm) { y = y || cal.toBs(today).y; return cal.ok(y, bm, d) ? made(cal.fromBs(y, bm, d), "bs") : []; }
    y = y || adParts(today).y; var a = adDay(y, am, d); return a === null ? [] : made(a, "ad");
  }

  /* ---- numbers ---- */
  var SCALE = { k: 1e3, thousand: 1e3, hajar: 1e3, lakh: 1e5, lac: 1e5, lakhs: 1e5, million: 1e6, m: 1e6, crore: 1e7, karod: 1e7, cr: 1e7, arab: 1e9, arba: 1e9, billion: 1e9, "हजार": 1e3, "लाख": 1e5, "करोड": 1e7, "अर्ब": 1e9 };
  function amount(s) {
    var x = s.match(/^(\d+(?:\.\d+)?|\.\d+)\s*(k|thousand|hajar|lakhs?|lac|million|m|crore|karod|cr|arab|arba|billion|हजार|लाख|करोड|अर्ब)?$/);
    return x ? +x[1] * (x[2] ? SCALE[x[2]] : 1) : null;
  }

  /* ---- money, at Nepal Rastra Bank rates ---- */
  var MONEY = {
    NPR: ["npr", "rs", "rs.", "rupee", "rupees", "nrs", "रु", "रु.", "रुपैयाँ", "nepali rupee", "nepali rupees", "nepalese rupee", "nepalese rupees"],
    INR: ["inr", "ic", "irs", "₹", "indian rupee", "indian rupees", "indian", "bharu"], USD: ["usd", "$", "us$", "dollar", "dollars", "us dollar", "us dollars", "american dollar", "डलर"],
    GBP: ["gbp", "£", "pound", "pounds", "quid", "sterling", "british pound", "british pounds", "uk pound", "uk pounds", "पाउन्ड"], EUR: ["eur", "€", "euro", "euros"],
    AUD: ["aud", "a$", "australian dollar", "australian dollars"], CAD: ["cad", "c$", "canadian dollar", "canadian dollars"], SGD: ["sgd", "singapore dollar", "singapore dollars"],
    JPY: ["jpy", "¥", "yen", "japanese yen"], CNY: ["cny", "rmb", "yuan"], CHF: ["chf", "franc", "swiss franc"], SAR: ["sar", "saudi riyal", "saudi riyals", "riyal"], QAR: ["qar", "qatari riyal", "qatari riyals"],
    AED: ["aed", "dirham", "dirhams", "uae dirham"], MYR: ["myr", "ringgit"], KRW: ["krw", "won", "korean won"], THB: ["thb", "baht"], KWD: ["kwd", "kuwaiti dinar"], BHD: ["bhd", "bahraini dinar"],
    OMR: ["omr", "omani rial"], HKD: ["hkd", "hong kong dollar"], SEK: ["sek", "swedish krona"], DKK: ["dkk", "danish krone"]
  }, MONEY_OF = {};
  Object.keys(MONEY).forEach(function (k) { MONEY[k].forEach(function (n) { MONEY_OF[n] = k; }); });
  function sum(q) {                                                      // "£100", "100 pounds", "rs 5 lakh" -> [amount, currency]
    q = q.trim();
    if (MONEY_OF[q]) return [null, MONEY_OF[q]];
    var x = q.match(/^([^\d.\s]+\.?)\s*(.*)$/), n;
    if (x && MONEY_OF[x[1]] && (n = amount(x[2])) !== null) return [n, MONEY_OF[x[1]]];
    var words = q.match(/^([\d.]+\s*(?:k|thousand|hajar|lakhs?|lac|million|m|crore|karod|cr|arab|arba|billion|हजार|लाख|करोड|अर्ब)?(?![a-z]))\s*(.+)$/);
    if (words && MONEY_OF[words[2].trim()] && (n = amount(words[1].trim())) !== null) return [n, MONEY_OF[words[2].trim()]];
    return null;
  }
  function money(q, fx) {
    if (!fx || !fx.rates) return [];
    var s = ascii(q).toLowerCase().replace(/(\d),(?=\d)/g, "$1").replace(/^(convert|how much is|what is)\s+/, "").replace(/\?$/, "").trim();
    var cut = s.split(/\s+(?:to|in|into|=|मा)\s+/), a = sum(cut[0]), to = cut[1] ? MONEY_OF[cut[1].trim()] : "";
    if (!a || cut.length > 2 || (cut[1] && !to)) return [];
    if (a[0] === null) { if (!to && !/^[a-z]{3}$|^[£$€¥₹]$/.test(cut[0].trim()) || a[1] === "NPR" && !to) return []; a[0] = 1; }
    var rate = {}; fx.rates.forEach(function (r) { rate[r.iso3] = r; });
    var from = a[1], more = []; if (!to) { to = from === "NPR" ? "USD" : "NPR"; if (from === "NPR") more = ["GBP", "INR"]; }
    if (from === to || (from !== "NPR" && !rate[from]) || (to !== "NPR" && !rate[to])) return [];
    var show = function (n, c) { return c === "NPR" ? "Rs " + lakh(n) : n.toLocaleString("en-GB", { minimumFractionDigits: 2, maximumFractionDigits: 2 }).replace(/\.00$/, "") + " " + c; };
    var npr = from === "NPR" ? a[0] : a[0] / rate[from].unit * rate[from].buy, out = to === "NPR" ? npr : npr / rate[to].sell * rate[to].unit;
    var cross = from !== "NPR" && to !== "NPR", per = function (c, side) { return rate[c].unit + " " + c + " = Rs " + rate[c][side].toFixed(2); };
    var one = cross ? per(from, "buy") + " buying, " + per(to, "sell") + " selling" : from === "NPR" ? per(to, "sell") : per(from, "buy");
    var also = more.map(function (c) { return show(npr / rate[c].sell * rate[c].unit, c); }).join(" or ");
    return [{ kind: "money", title: show(out, to), sub: show(a[0], from) + (also ? " is also " + also + "," : "") + " at the Nepal Rastra Bank " + (cross ? "rates" : from === "NPR" ? "selling rate" : "buying rate"), note: one + ". Rates of " + adText(Date.parse(fx.date + "T00:00:00Z") / DAY) + ". Banks and money changers may use slightly different rates.", href: "/patro/#fx", go: "All exchange rates" }];
  }

  /* ---- land and length of a side is not here on purpose: the calculators cover the rest ---- */
  var FOOT = 0.3048 * 0.3048, LAND = {
    ropani: 5476 * FOOT, aana: 5476 / 16 * FOOT, paisa: 5476 / 64 * FOOT, daam: 5476 / 256 * FOOT, bigha: 72900 * FOOT, kattha: 3645 * FOOT, dhur: 182.25 * FOOT,
    "sq ft": FOOT, "m²": 1, hectare: 1e4, acre: 4046.8564224
  }, LAND_OF = { ropani: "ropani", ropanis: "ropani", "रोपनी": "ropani", aana: "aana", ana: "aana", anna: "aana", "आना": "aana", paisa: "paisa", "पैसा": "paisa", daam: "daam", dam: "daam", "दाम": "daam", bigha: "bigha", bighas: "bigha", "बिघा": "bigha",
    kattha: "kattha", katha: "kattha", kattha: "kattha", "कट्ठा": "kattha", "कठ्ठा": "kattha", dhur: "dhur", "धुर": "dhur", "sq ft": "sq ft", sqft: "sq ft", "square feet": "sq ft", "square foot": "sq ft", "ft²": "sq ft", ft2: "sq ft", "sq feet": "sq ft",
    "sq m": "m²", sqm: "m²", "m²": "m²", m2: "m²", "square metres": "m²", "square meters": "m²", "square metre": "m²", "square meter": "m²", hectare: "hectare", hectares: "hectare", ha: "hectare", acre: "acre", acres: "acre" };
  function land(q) {
    var s = ascii(q).toLowerCase().replace(/(\d),(?=\d)/g, "$1").trim(), cut = s.split(/\s+(?:to|in|into)\s+/), to = cut[1] ? LAND_OF[cut[1].trim()] : "", total = 0, any = false, unit = "", rest = cut[0];
    if (cut.length > 2 || (cut[1] && !to)) return [];
    var re = /^(\d+(?:\.\d+)?)\s*([^\d]+?)(?=\s*(?:\d|$))\s*/, x;
    while ((x = rest.match(re))) { var u = LAND_OF[x[2].trim().replace(/\s+/g, " ")]; if (!u) return []; total += +x[1] * LAND[u]; unit = unit || u; any = true; rest = rest.slice(x[0].length); }
    if (!any || rest) return [];
    var f = function (n) { return n >= 1000 ? lakh(n, 2).replace(/\.00$/, "") : String(+n.toPrecision(6)); };
    var hill = { ropani: 1, aana: 1, paisa: 1, daam: 1 }, pick = to ? [to] : hill[unit] ? ["sq ft", "m²", "kattha"] : { bigha: 1, kattha: 1, dhur: 1 }[unit] ? ["sq ft", "m²", "ropani"] : ["ropani", "aana", "kattha"];
    return [{ kind: "land", title: f(total / LAND[pick[0]]) + " " + pick[0], sub: cut[0].trim() + (pick.length > 1 ? " is also " + pick.slice(1).map(function (p) { return f(total / LAND[p]) + " " + p; }).join(" or ") : ""), note: "1 ropani = 16 aana = 5,476 sq ft. 1 bigha = 20 kattha = 72,900 sq ft.", href: "/ganana/tools.html#land-unit", go: "Open the land converter" }];
  }

  /* ---- sums, read by hand: nothing typed is ever run as code ---- */
  function reckon(q) {
    var s = ascii(q).toLowerCase().replace(/(\d),(?=\d)/g, "$1").replace(/×|(?<=[\d)\s])x(?=[\d(\s])/g, "*").replace(/÷/g, "/").replace(/[−–]/g, "-").replace(/\s*=\s*$/, "").replace(/%\s*of\s+/g, "%*").replace(/\s+/g, "");
    if (!/^[\d.+\-*/^()%]+$/.test(s) || !/\d/.test(s) || !/[+*/^%]|\d-|\)-/.test(s) || /^\d{1,4}[-/]\d{1,2}([-/]\d{1,4})?$/.test(s) && /-.*-|\/.*\//.test(s)) return null;
    var i = 0, deep = 0;
    var expr = function () { var a = term(); for (;;) { var c = s[i]; if (c !== "+" && c !== "-") return a.v; i++; var b = term(); a = { v: c === "+" ? a.v + (b.pc ? a.v * b.v : b.v) : a.v - (b.pc ? a.v * b.v : b.v) }; } };
    var term = function () { var a = power(), pc = a.pc, v = a.v; for (;;) { var c = s[i]; if (c !== "*" && c !== "/") return { v: v, pc: pc }; i++; var b = power(); pc = false; v = c === "*" ? v * b.v : v / b.v; } };
    var power = function () { if (s[i] === "-") { i++; var n = power(); return { v: -n.v, pc: n.pc }; } if (s[i] === "+") { i++; return power(); } var a = atom(); if (s[i] === "^") { i++; return { v: Math.pow(a.v, power().v) }; } return a; };
    var atom = function () {
      var v; if (++deep > 200) throw 0;
      if (s[i] === "(") { i++; v = expr(); if (s[i++] !== ")") throw 0; }
      else { var m = s.slice(i).match(/^(\d+\.?\d*|\.\d+)/); if (!m) throw 0; i += m[0].length; v = +m[0]; }
      if (s[i] === "%") { i++; return { v: v / 100, pc: true }; }
      return { v: v };
    };
    try { var r = expr(); return i === s.length ? r : null; } catch (e) { return null; }
  }
  function sums(q) {
    var big = amount(ascii(q).toLowerCase().replace(/(\d),(?=\d)/g, "$1").trim());
    if (big !== null && /[a-z\u0900-\u097f]\s*$/i.test(q) && !/\d\s*[km]$/i.test(q)) return [{ kind: "sum", title: lakh(big).replace(/\.00$/, ""), sub: q.trim() + " =", note: "In international grouping: " + big.toLocaleString("en-GB"), href: "/ganana/", go: "Open the calculators" }];
    var r = reckon(q), t = r === null ? null : tidy(r); if (t === null) return [];
    return [{ kind: "sum", title: t, sub: q.trim().replace(/\s*=\s*$/, "") + " =", note: Math.abs(r) >= 1e5 && Math.abs(r) < 1e13 ? "In Nepali grouping: " + lakh(r).replace(/\.00$/, "") : "", href: "/ganana/scientific.html", go: "Open the scientific calculator" }];
  }
  function clock(q, now) {
    if (!/^(what(s| is) the )?(time( now)?|nepal time|nepali time|kathmandu time|time in (nepal|kathmandu)|samaya|समय)$/.test(fold(q))) return [];
    var x = new Date((now === undefined ? Date.now() : now) + NEPAL), p = function (n) { return (n < 10 ? "0" : "") + n; };
    return [{ kind: "time", title: p(x.getUTCHours()) + ":" + p(x.getUTCMinutes()) + " in Nepal", sub: WD_EN[x.getUTCDay()] + " " + adText(nepalToday(now)), note: "Nepal is 5 hours 45 minutes ahead of UTC all year.", href: "/patro/", go: "Open Nepali Patro" }];
  }
  function answers(q, data, now) {
    q = String(q || "").trim(); if (!q || q.length > 120) return [];
    var a = clock(q, now); if (a.length) return a;
    a = money(q, data.fx); if (a.length) return a;
    a = land(q); if (a.length) return a;
    a = dates(q, data.cal, now); if (a.length) return a;
    return sums(q);
  }

  /* ================= finding ================= */
  function Finder(d, cal) {
    var all = [], add = function (kind, weight, name, href, hint, more, extra) {
      var n = fold(name); all.push({ kind: kind, k: /\d/.test(kind) ? fold(kind) : 0, w: weight, name: name, href: href, hint: hint, n: n, x: n + " " + fold((more || "") + " " + (hint || "")), t: n.split(" "), key: extra });
    };
    d.pages.forEach(function (p) { add("Page", p[4] ? 62 : 28, p[0], p[1], p[2], p[3]); if (p[4]) all[all.length - 1].alt = fold(p[0]).replace(/^(nepali?|the investors) /, ""); });
    d.chapters.forEach(function (c) { add("Chapter " + c[2], 16, c[0], "/investors-canon/chapters/" + c[1], "The Investor’s Canon", "chapter " + c[2] + " ch " + c[2]); });
    d.tools.forEach(function (t) { add("Calculator", 14, t[0], t[1], t[2], t[3]); });
    if (cal) cal.data.festivals.forEach(function (f) { add("Festival", f[3] === "P" ? 22 : 13, f[1], f[4] ? "/patro/festival/" + f[0] + "/" : "/patro/festivals/", "", f[2] + " " + f[5] + " " + f[6], f[0]); if (f[6]) all[all.length - 1].alt = fold(f[6]); });
    d.words.forEach(function (w) { add("Glossary", 12, w[0], "/investors-canon/glossary.html#" + w[1], w[2], w[3]); });
    d.stations.forEach(function (s) { add("Radio", 8, s[0], "/radio/#play=" + s[1], s[2], "fm radio"); });
    d.lessons.forEach(function (l) { add("Lesson " + l[3], 4, l[0], "/investors-canon/chapters/" + d.chapters[l[1]][1] + "#" + l[2], d.chapters[l[1]][0]); });
    var SAME = { dasain: "dashain", bijaya: "vijaya", diwali: "tihar", deepawali: "tihar", losar: "lhosar", lakshmi: "laxmi" };
    var STOP = { the: 1, a: 1, an: 1, of: 1, is: 1, what: 1, when: 1, how: 1, to: 1, in: 1, for: 1, "do": 1, i: 1, my: 1, me: 1, on: 1, and: 1, kahile: 1, kati: 1, ho: 1, date: 1, next: 1, "कहिले": 1, "कति": 1, "हो": 1 };
    var near = function (a, b) {                                         // one wrong, missing, extra or swapped letter
      if (Math.abs(a.length - b.length) > 1) return false;
      var i = 0; while (i < a.length && a[i] === b[i]) i++;
      if (a.slice(i + 1) === b.slice(i + 1) || a.slice(i) === b.slice(i + 1) || a.slice(i + 1) === b.slice(i)) return true;
      return a[i] === b[i + 1] && a[i + 1] === b[i] && a.slice(i + 2) === b.slice(i + 2);
    };
    var score = function (e, words, whole, loose) {
      if (e.k === whole) return 400;                                     // "chapter 45", "lesson 14.5"
      var s = e.w;
      if (e.n === whole || e.alt === whole) s += 120; else if ((e.n + " ").indexOf(whole + " ") === 0) s += 60; else if ((" " + e.n + " ").indexOf(" " + whole + " ") >= 0) s += 40; else if (e.n.indexOf(whole) === 0) s += 14;
      for (var i = 0; i < words.length; i++) {
        var w = words[i], at = (" " + e.n).indexOf(" " + w);
        if (e.t.indexOf(w) >= 0) s += 30; else if (at >= 0) s += 22; else if ((" " + e.x).indexOf(" " + w) >= 0) s += (" " + e.x + " ").indexOf(" " + w + " ") >= 0 ? 16 : 9; else if (w.length > 2 && e.n.indexOf(w) >= 0) s += 6;
        else if (loose && w.length > 3 && e.x.split(" ").some(function (t) { return near(w, t) || (t.length > w.length && near(w, t.slice(0, w.length))); })) s += 5;
        else return 0;
      }
      return s - Math.min(e.n.length, 80) / 20;
    };
    return function (q, limit) {
      var whole = fold(q).replace(/%/g, "").replace(/^ch (?=\d)/, "chapter ").replace(/\b(dasain|bijaya|diwali|deepawali|losar|lakshmi)\b/g, function (w) { return SAME[w]; }), words = whole.split(" ").filter(Boolean), kept = words.filter(function (w) { return !STOP[w]; });
      if (kept.length) words = kept; if (!words.length) return [];
      whole = words.join(" ");
      var go = function (loose) {
        var out = []; all.forEach(function (e) { var s = score(e, words, whole, loose); if (s) out.push([s, e]); });
        return out.sort(function (a, b) { return b[0] - a[0]; });
      };
      var hits = go(false);
      if (!hits.length && words.length > 1 && /\b20\d\d\b/.test(whole)) { words = words.filter(function (w) { return !/^20\d\d$/.test(w); }); whole = words.join(" "); hits = words.length ? go(false) : []; }   // "Dashain 2084"
      if (!hits.length && words.length) hits = go(true);
      return hits.slice(0, limit || 24).map(function (h) { return h[1]; });
    };
  }

  var api = { answers: answers, Calendar: Calendar, Finder: Finder, reckon: reckon, lakh: lakh, deva: deva, nepalToday: nepalToday, weekday: weekday, adText: adText, adParts: adParts, bsText: bsText, away: away,
    names: { bsEn: BS_EN, bsNe: BS_NE, adEn: AD_EN, wdEn: WD_EN, wdNe: WD_NE } };
  if (typeof module === "object" && module.exports) { module.exports = api; return; }
  root.SiteSearch = api;
  /* ================= the box itself ================= */
  var doc = root.document, STORE = "site-search-recent";
  if (!doc) return;
  var box, input, list, info, sheet, data = null, loading = null, active = -1, shown = [], opener = null;
  var EXAMPLES = ["100 GBP", "today", "Dashain", "5 ropani", "15% of 2500", "Nabil Bank", "IPO", "EMI"];

  function el(tag, cls, text) { var e = doc.createElement(tag); if (cls) e.className = cls; if (text !== undefined) e.textContent = text; return e; }
  function get(url) { return fetch(url, { credentials: "same-origin" }).then(function (r) { if (!r.ok) throw new Error(url + " " + r.status); return r.json(); }); }
  function load() {
    if (data) return Promise.resolve(data);
    if (loading) return loading;
    loading = Promise.all([get("/site-search.json"), get("/site-calendar.json"), get("/patro/forex.json").catch(function () { return null; })]).then(function (r) {
      var cal = Calendar(r[1]); data = { pages: r[0].pages, find: Finder(r[0], cal), cal: cal, fx: r[2] }; return data;
    });
    loading.catch(function () { loading = null; });
    return loading;
  }
  api.load = load;

  function recent(add) {
    var a = []; try { a = JSON.parse(localStorage.getItem(STORE)) || []; } catch (e) { /* storage off */ }
    if (!Array.isArray(a)) a = [];
    if (add) { a = [add].concat(a.filter(function (x) { return x[1] !== add[1]; })).slice(0, 5); try { localStorage.setItem(STORE, JSON.stringify(a)); } catch (e) { /* storage off */ } }
    return a.filter(function (x) { return x && typeof x[0] === "string" && /^\//.test(x[1]); });
  }

  function build() {
    box = el("dialog", "sna sna-search"); box.setAttribute("aria-label", "Search this site");
    var bar = el("div", "sna-search-bar"); bar.setAttribute("role", "search");
    input = el("input"); input.type = "search"; input.autocomplete = "off"; input.spellcheck = false; input.enterKeyHint = "go"; input.placeholder = "Search or ask, like 100 GBP";
    [["role", "combobox"], ["aria-expanded", "true"], ["aria-controls", "sna-results"], ["aria-autocomplete", "list"], ["aria-label", "Search this site"], ["autocapitalize", "off"]].forEach(function (a) { input.setAttribute(a[0], a[1]); });
    var shut = el("button", "sna-search-close", "Close"); shut.type = "button"; shut.addEventListener("click", function () { box.close(); });
    bar.append(input, shut);
    sheet = el("div", "sna-search-sheet"); info = el("p", "sna-search-info"); info.setAttribute("role", "status");
    list = el("div", "sna-search-list"); list.id = "sna-results"; list.setAttribute("role", "listbox"); list.setAttribute("aria-label", "Results");
    sheet.append(info, list); box.append(bar, sheet); doc.body.append(box);
    input.addEventListener("input", function () { draw(); });
    input.addEventListener("keydown", keys);
    box.addEventListener("click", function (e) { if (e.target === box) box.close(); });
    box.addEventListener("close", function () { doc.documentElement.classList.remove("sna-locked"); if (opener && opener.focus) opener.focus({ preventScroll: true }); });
  }

  function choose(i) {
    var all = list.querySelectorAll("[role=option]"); if (!all.length) { active = -1; input.removeAttribute("aria-activedescendant"); return; }
    active = (i + all.length) % all.length;
    all.forEach(function (o, k) { o.setAttribute("aria-selected", k === active ? "true" : "false"); });
    input.setAttribute("aria-activedescendant", all[active].id); all[active].scrollIntoView({ block: "nearest" });
  }
  function keys(e) {
    if (e.key === "Escape") { e.preventDefault(); e.stopPropagation(); box.close(); }
    else if (e.key === "ArrowDown") { e.preventDefault(); choose(active + 1); }
    else if (e.key === "ArrowUp") { e.preventDefault(); choose(active < 0 ? -1 : active - 1); }
    else if (e.key === "Enter" && !e.isComposing) { var all = list.querySelectorAll("[role=option]"), o = all[active < 0 ? 0 : active]; if (o) { e.preventDefault(); o.click(); } }
  }

  function row(kind, name, hint, href) {
    var a = el("a", "sna-hit"); a.href = href; a.id = "sna-hit-" + shown.length; a.setAttribute("role", "option"); a.setAttribute("aria-selected", "false"); a.tabIndex = -1; shown.push(a);
    var words = el("span", "sna-hit-words"); words.append(el("span", "sna-hit-name", name)); if (hint) words.append(el("span", "sna-hit-hint", hint));
    a.append(words, el("span", "sna-hit-kind", kind));
    a.addEventListener("click", function () { recent([name, href, kind]); if (href.split("#")[0] === location.pathname) box.close(); });
    list.append(a); return a;
  }
  function heading(text) { var h = el("p", "sna-search-head", text); h.setAttribute("role", "presentation"); list.append(h); }

  function answer(a) {
    var card = el("div", "sna-answer"); if (a.label) card.append(el("p", "sna-answer-label", a.label));
    card.append(el("p", "sna-answer-title", a.title), el("p", "sna-answer-sub", a.sub));
    if (a.ne) { var ne = el("p", "sna-answer-ne", a.ne); ne.lang = "ne"; card.append(ne); }
    if (a.note) card.append(el("p", "sna-answer-note", a.note));
    var acts = el("p", "sna-answer-acts"), open = el("a", "", a.go); open.href = a.href; open.addEventListener("click", function () { if (a.href.split("#")[0] === location.pathname) box.close(); }); acts.append(open);
    if (navigator.clipboard && root.isSecureContext) {
      var copy = el("button", "", "Copy"); copy.type = "button";
      copy.addEventListener("click", function () { navigator.clipboard.writeText(a.title).then(function () { copy.textContent = "Copied"; setTimeout(function () { copy.textContent = "Copy"; }, 1600); }, function () { copy.textContent = "Copy failed"; }); });
      acts.append(copy);
    }
    card.append(acts); list.append(card);
  }

  function draw() {
    var q = input.value.trim(); shown = []; active = -1; input.removeAttribute("aria-activedescendant"); list.textContent = ""; info.textContent = ""; sheet.scrollTop = 0;
    if (!data) { info.textContent = "Loading…"; return; }
    if (!q) {
      var tries = el("div", "sna-tries"); EXAMPLES.forEach(function (t) { var b = el("button", "", t); b.type = "button"; b.addEventListener("click", function () { input.value = t; draw(); input.focus(); }); tries.append(b); });
      heading("Try"); list.append(tries);
      var r = recent(); if (r.length) { heading("Opened before"); r.forEach(function (x) { row(x[2] || "Page", x[0], "", x[1]); }); }
      heading("Main pages"); data.pages.filter(function (p) { return p[4] && p[1] !== "/" && p[1].indexOf("#") < 0; }).forEach(function (p) { row("", p[0], "", p[1]); });
      return;
    }
    var found = answers(q, data), today = nepalToday(); found.forEach(answer);
    var hits = data.find(q, 20), guess = false, year = +(ascii(q).match(/\b20\d\d\b/) || [0])[0];
    hits.forEach(function (h) {
      var hint = h.hint;
      if (h.key) { var n = year ? data.cal.inYear(h.key, year) : data.cal.next(h.key, today), b = n === null ? null : data.cal.toBs(n); if (b && b.y > data.cal.data.official) guess = true; hint = b ? WD_EN[weekday(n)] + " " + adText(n) + " (" + b.d + " " + BS_EN[b.m - 1] + "), " + away(n - today) : year ? "No date for " + year + " here yet" : "See the festival page for its date"; }
      row(h.kind, h.name, hint, h.href);
    });
    if (guess) list.append(el("p", "sna-search-foot", "Festival dates after " + data.cal.data.official + " BS are this site’s forecast."));
    if (!hits.length && !found.length) info.textContent = "Nothing found for “" + q + "”. Try a shorter word, or open the menu to browse.";
    else if (hits.length) info.textContent = found.length ? "" : hits.length >= 20 ? "Best matches" : hits.length === 1 ? "1 match" : hits.length + " matches";
  }

  api.open = function (q, from) {
    if (!box) build();
    opener = from || doc.activeElement;
    input.value = q || "";
    if (!box.open) { doc.documentElement.classList.add("sna-locked"); box.showModal(); }
    input.focus(); input.select(); draw();
    return load().then(draw, function (e) {
      if (from) { box.close(); throw e; }                                 // the page's menu takes over (site-navigation.js)
      info.textContent = "The search could not load. Check your connection, then try again.";
    });
  };
})(typeof self === "undefined" ? this : self);
