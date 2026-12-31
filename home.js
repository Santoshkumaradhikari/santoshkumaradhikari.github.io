/* Home page: the calendar leaf, the tool filter, "continue reading", the contact form.
   Calendar sums live in /site-search.js, so the leaf and the search box always agree. */
(function () {
  "use strict";
  var $ = function (id) { return document.getElementById(id); }, S = window.SiteSearch;

  /* ---------- calendar leaf ---------- */
  var leaf = $("leaf"), cal = null, today = 0, day = 0;
  function show(turn) {
    var b = cal.toBs(day); if (!b) return;
    var n = S.names, w = S.weekday(day), hol = cal.holiday(day), events = cal.events(day), ad = S.adText(day);
    $("leafMonth").textContent = n.bsNe[b.m - 1] + " " + S.deva(b.y);
    $("leafMonthEn").textContent = n.bsEn[b.m - 1] + " " + b.y;
    $("leafNum").textContent = S.deva(b.d);
    $("leafWeek").textContent = n.wdNe[w];
    $("leafAd").textContent = n.wdEn[w] + " " + ad;
    $("leafNote").textContent = hol ? hol[3] : events.length ? events[0][1] : cal.tithi(day);
    leaf.classList.toggle("is-red", w === 6 || Boolean(hol && !hol[5]));
    $("leafToday").hidden = day === today;
    $("leafPick").value = new Date(day * 864e5).toISOString().slice(0, 10);
    var date = $("leafDate"); date.classList.remove("tear-next", "tear-back");
    if (turn) { void date.offsetWidth; date.classList.add(turn > 0 ? "tear-next" : "tear-back"); }
  }
  function go(to) { if (cal && cal.toBs(to)) { var turn = to - day; day = to; if (turn) show(turn); } }
  function tick() {
    var x = new Date(Date.now() + 345 * 6e4), p = function (n) { return (n < 10 ? "0" : "") + n; };
    $("factTime").textContent = p(x.getUTCHours()) + ":" + p(x.getUTCMinutes());
    var now = S.nepalToday();
    if (cal && now !== today) { var follow = day === today; today = now; if (follow) { day = now; show(0); } nextHoliday(); }
    setTimeout(tick, 60000 - Date.now() % 60000 + 50);
  }
  function nextHoliday() {
    var soon = null;
    cal.data.holidays.forEach(function (h) {
      if (h[5] || !cal.ok(h[0], h[1], h[2])) return;
      var d = cal.fromBs(h[0], h[1], h[2]); if (d > today && (!soon || d < soon[0])) soon = [d, h[3]];
    });
    if (!soon) { var u = cal.upcoming(today, 1)[0]; if (u) soon = [u[0], u[1][1]]; }
    if (!soon) return;
    var b = cal.toBs(soon[0]);
    $("factHoliday").textContent = "";
    var a = document.createElement("a"); a.href = "/patro/#" + b.y + "-" + b.m + "-" + b.d; a.textContent = soon[1] + ", " + S.away(soon[0] - today);
    $("factHoliday").append(a);
  }
  if (leaf && S) {
    tick();
    fetch("/site-calendar.json").then(function (r) { return r.json(); }).then(function (d) {
      cal = S.Calendar(d); today = day = S.nepalToday(); show(0); nextHoliday();
    }).catch(function () { $("leafAd").textContent = "The calendar could not load. Check your connection."; });
    fetch("/patro/forex.json").then(function (r) { return r.json(); }).then(function (fx) {
      [["GBP", "factGbp"], ["USD", "factUsd"]].forEach(function (c) {
        var r = fx.rates.filter(function (x) { return x.iso3 === c[0]; })[0]; if (r) $(c[1]).textContent = "Rs " + (r.buy / r.unit).toFixed(2);
        $(c[1]).title = "Nepal Rastra Bank buying rate, " + fx.date;
      });
    }).catch(function () { /* the rows keep their dash */ });
    $("leafBack").addEventListener("click", function () { go(day - 1); });
    $("leafNext").addEventListener("click", function () { go(day + 1); });
    $("leafToday").addEventListener("click", function () { go(today); $("leafPick").focus(); });
    $("leafPick").addEventListener("change", function () { var t = Date.parse(this.value + "T00:00:00Z"); if (!isNaN(t)) go(t / 864e5); });
    $("leafGo").addEventListener("submit", function (e) { e.preventDefault(); });
    var x0 = null, date = $("leafDate");
    date.addEventListener("touchstart", function (e) { x0 = e.touches[0].clientX; }, { passive: true });
    date.addEventListener("touchend", function (e) { if (x0 === null) return; var dx = e.changedTouches[0].clientX - x0; x0 = null; if (Math.abs(dx) > 45) go(day + (dx < 0 ? 1 : -1)); }, { passive: true });
  }

  /* ---------- tools: all, in the browser, Android ---------- */
  var pick = $("pick");
  if (pick) {
    pick.hidden = false;
    pick.addEventListener("click", function (e) {
      var b = e.target.closest("button"); if (!b) return;
      var want = b.dataset.show, n = 0;
      pick.querySelectorAll("button").forEach(function (x) { x.setAttribute("aria-pressed", String(x === b)); });
      document.querySelectorAll(".tool-group:not(.news)").forEach(function (g) {
        var here = 0;
        g.querySelectorAll("li").forEach(function (li) { var ok = want === "all" || li.dataset.on.split(" ").indexOf(want) >= 0; li.hidden = !ok; if (ok) here++; });
        g.hidden = !here; n += here;
      });
      $("pickSaid").textContent = n + " shown";
    });
  }

  /* ---------- continue reading (saved by site-navigation.js on chapter pages) ---------- */
  try {
    var last = JSON.parse(localStorage.getItem("canon-last"));
    if (last && /^\/investors-canon\/chapters\/ch-[\w-]+\.html$/.test(last[1]) && typeof last[0] === "string") {
      var b = $("readOn"); b.href = last[1]; b.textContent = "Continue chapter " + last[0].slice(0, 6);
    }
  } catch (e) { /* storage off */ }

  /* ---------- email: the address is put together here, so robots do not find it in the page ---------- */
  var mail = document.querySelector(".contact-email[data-e]"), address = mail ? atob(mail.dataset.e) : "";
  if (mail) { mail.href = "mailto:" + address; mail.querySelector(".email-text").textContent = address; }
  var form = $("contactForm");
  if (form) form.addEventListener("submit", function (e) {
    e.preventDefault();
    var f = form.elements, wrong = null, say = $("formError");
    [["name", "Write your name."], ["email", "Write your email address, like name@example.com."], ["message", "Write a message."]].forEach(function (x) {
      var bad = !f[x[0]].value.trim() || !f[x[0]].checkValidity(); f[x[0]].setAttribute("aria-invalid", String(bad)); if (bad && !wrong) wrong = [f[x[0]], x[1]];
    });
    say.hidden = !wrong; say.textContent = wrong ? wrong[1] : "";
    if (wrong) { wrong[0].focus(); return; }
    var name = f.name.value.trim();
    location.href = "mailto:" + address + "?subject=" + encodeURIComponent("Message from " + name + " via santoshkumaradhikari.com.np") + "&body=" + encodeURIComponent(f.message.value.trim() + "\n\n" + name + " (" + f.email.value.trim() + ")");
  });

  /* ---------- footer ---------- */
  $("year").textContent = new Date().getFullYear();
  document.querySelectorAll("[data-print]").forEach(function (b) { b.addEventListener("click", function () { window.print(); }); });
  fetch("https://santoshcanon.goatcounter.com/counter/TOTAL.json").then(function (r) { return r.ok ? r.json() : Promise.reject(); }).then(function (d) {
    var n = parseInt(String(d && d.count || "").replace(/\D/g, ""), 10); if (n) { $("views-total").textContent = n.toLocaleString("en-GB"); $("views-tile").hidden = false; }
  }).catch(function () { /* the public counter is off: say nothing */ });
})();
