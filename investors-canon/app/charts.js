/* The Investor's Canon — small, dependency-free charts.
   Each chart is a <figure class="cv-figure"> holding <div class="cv-chart"> and a
   <script type="application/json" class="cv-spec">. The numbers are also printed in a
   table inside the figure ("See the numbers"), so the page reads fine without this script.
   Spec types:
     lines — small multiples sharing one x-axis: {type, x:[...], panels:[{title, unit, zero, series:[{name, values, c}]}], marks:[{x, label}]}
     bars  — vertical columns: {type, categories:[...], values:[...], unit, c, decimals}
     hbars — horizontal bars:  same fields as bars
   Colours come from CSS (.cv-c1, .cv-c2 …), so light and dark mode are handled in style.css. */
(function () {
  "use strict";
  var NS = "http://www.w3.org/2000/svg";
  var MONTHS = ["Jan", "Feb", "Mar", "Apr", "May", "Jun", "Jul", "Aug", "Sep", "Oct", "Nov", "Dec"];

  function el(tag, attrs, parent) {
    var e = document.createElementNS(NS, tag);
    for (var k in attrs) e.setAttribute(k, attrs[k]);
    if (parent) parent.appendChild(e);
    return e;
  }
  function txt(parent, x, y, s, attrs) {
    var t = el("text", Object.assign({ x: x, y: y }, attrs || {}), parent);
    t.textContent = s;
    return t;
  }
  function fmt(v, unit, d) {
    if (v === null || v === undefined || isNaN(v)) return "–";
    var s = Number(v).toLocaleString("en-IN", { minimumFractionDigits: d || 0, maximumFractionDigits: d === undefined ? 1 : d });
    return unit === "%" ? s + "%" : unit ? s + " " + unit : s;
  }
  function monthLabel(m) {
    var p = String(m).split("-");
    return p.length === 2 ? MONTHS[parseInt(p[1], 10) - 1] + " " + p[0] : m;
  }
  function niceTicks(lo, hi, n) {
    var span = hi - lo || 1, step = Math.pow(10, Math.floor(Math.log10(span / n))), err = span / n / step;
    step *= err >= 7.5 ? 10 : err >= 3 ? 5 : err >= 1.5 ? 2 : 1;
    var a = Math.floor(lo / step) * step, out = [];
    for (var v = a; v <= hi + step * 0.5; v += step) out.push(+v.toFixed(10));
    return out;
  }

  function tooltip(fig) {
    var tip = fig.querySelector(".cv-tip");
    if (!tip) { tip = document.createElement("div"); tip.className = "cv-tip"; tip.setAttribute("role", "status"); fig.querySelector(".cv-chart").appendChild(tip); }
    return tip;
  }
  function showTip(fig, html, x, y, w) {
    var tip = tooltip(fig);
    tip.innerHTML = html; tip.style.display = "block";
    var tw = tip.offsetWidth, left = x + 14;
    if (left + tw > w) left = Math.max(0, x - tw - 14);
    tip.style.left = left + "px"; tip.style.top = Math.max(0, y - 10) + "px";
  }
  function hideTip(fig) { var t = fig.querySelector(".cv-tip"); if (t) t.style.display = "none"; }

  function drawLines(fig, box, spec) {
    var W = box.clientWidth, narrow = W < 520;
    var padL = narrow ? 40 : 48, padR = narrow ? 14 : 70, panelH = narrow ? 120 : 140, gap = 34, top = 6;
    var n = spec.x.length, H = top + spec.panels.length * (panelH + gap) + (spec.bands ? 34 : 20);
    var svg = el("svg", { width: W, height: H, viewBox: "0 0 " + W + " " + H, role: "img", "aria-label": spec.alt || "" });
    var X = function (i) { return padL + (W - padL - padR) * (i / (n - 1)); };
    var panels = [];
    var plotBottom = top + spec.panels.length * (panelH + gap) - gap;
    (spec.bands || []).forEach(function (b) {
      var i0 = spec.x.indexOf(b.from), i1 = spec.x.indexOf(b.to); if (i0 < 0 || i1 < 0) return;
      var half = (W - padL - padR) / (n - 1) / 2;
      var x0 = Math.max(padL, X(i0) - half), x1 = Math.min(W - padR, X(i1) + half);
      el("rect", { x: x0, y: top + 18, width: Math.max(1, x1 - x0), height: plotBottom - top - 18, class: "cv-band cv-band-" + b.c }, svg);
      if (b.label && x1 - x0 > (narrow ? 26 : 34)) txt(svg, (x0 + x1) / 2, plotBottom + 13, b.label, { class: "cv-bandlabel", "text-anchor": "middle" });
    });
    spec.panels.forEach(function (p, k) {
      var y0 = top + k * (panelH + gap) + 18, y1 = y0 + panelH - 18;
      var vals = [];
      p.series.forEach(function (s) { s.values.forEach(function (v) { if (v !== null) vals.push(v); }); });
      var lo = Math.min.apply(null, vals), hi = Math.max.apply(null, vals);
      if (p.zero) lo = Math.min(0, lo);
      var ticks = niceTicks(lo, hi, 3); lo = ticks[0]; hi = ticks[ticks.length - 1];
      var Y = function (v) { return y1 - (y1 - y0) * ((v - lo) / (hi - lo || 1)); };
      txt(svg, padL, y0 - 8, p.title, { class: "cv-ptitle" });
      var g = el("g", { class: "cv-grid" }, svg);
      ticks.forEach(function (t) {
        el("line", { x1: padL, x2: W - padR, y1: Y(t), y2: Y(t) }, g);
        txt(svg, padL - 6, Y(t) + 4, fmt(t, p.unit === "%" ? "%" : "", 0), { class: "cv-axis", "text-anchor": "end" });
      });
      (spec.marks || []).forEach(function (m) {
        var i = spec.x.indexOf(m.x); if (i < 0) return;
        el("line", { x1: X(i), x2: X(i), y1: y0, y2: y1, class: "cv-mark" }, svg);
        if (k === 0) txt(svg, X(i) + 4, y1 - 6, m.label, { class: "cv-marklabel" });
      });
      p.series.forEach(function (s) {
        var d = "", pen = false;
        s.values.forEach(function (v, i) {
          if (v === null) { pen = false; return; }
          if (pen && s.step) d += "H" + X(i).toFixed(1);
          d += (pen ? "L" : "M") + X(i).toFixed(1) + "," + Y(v).toFixed(1); pen = true;
        });
        el("path", { d: d, class: "cv-line cv-c" + (s.c || 1) }, svg);
        if (!narrow && p.series.length > 1) {
          var last = s.values.length - 1; while (last > 0 && s.values[last] === null) last--;
          txt(svg, X(last) + 6, Y(s.values[last]) + 4, s.short || s.name, { class: "cv-direct" });
        }
      });
      panels.push({ p: p, Y: Y, y0: y0, y1: y1 });
    });
    // x-axis: one label per year (every second year on narrow screens)
    var yBase = top + spec.panels.length * (panelH + gap) - gap + (spec.bands ? 28 : 14), lastYear = null, every = narrow ? 2 : 1;
    spec.x.forEach(function (m, i) {
      var yr = parseInt(String(m).slice(0, 4), 10);
      if (yr !== lastYear && String(m).slice(5) <= "03" && yr % every === 0) txt(svg, X(i), yBase, String(yr), { class: "cv-axis", "text-anchor": "middle" });
      if (yr !== lastYear && String(m).slice(5) <= "03") lastYear = yr;
    });
    var cross = el("line", { y1: top, y2: yBase - 12, class: "cv-cross", visibility: "hidden" }, svg);
    var dots = [];
    panels.forEach(function (pp) { pp.p.series.forEach(function (s) { dots.push({ s: s, Y: pp.Y, c: el("circle", { r: 4, class: "cv-dot cv-f" + (s.c || 1), visibility: "hidden" }, svg) }); }); });
    var hit = el("rect", { x: padL, y: 0, width: W - padL - padR, height: yBase, class: "cv-hit" }, svg);
    function move(ev) {
      var r = svg.getBoundingClientRect(), px = (ev.touches ? ev.touches[0].clientX : ev.clientX) - r.left;
      var i = Math.round((px - padL) / (W - padL - padR) * (n - 1)); i = Math.max(0, Math.min(n - 1, i));
      cross.setAttribute("x1", X(i)); cross.setAttribute("x2", X(i)); cross.setAttribute("visibility", "visible");
      var html = "<strong>" + monthLabel(spec.x[i]) + "</strong>";
      (spec.bands || []).forEach(function (b) { var i0 = spec.x.indexOf(b.from), i1 = spec.x.indexOf(b.to); if (i >= i0 && i <= i1 && b.name) html += "<br>" + b.name; });
      dots.forEach(function (d) {
        var v = d.s.values[i];
        if (v === null) { d.c.setAttribute("visibility", "hidden"); return; }
        d.c.setAttribute("cx", X(i)); d.c.setAttribute("cy", d.Y(v)); d.c.setAttribute("visibility", "visible");
      });
      panels.forEach(function (pp) { pp.p.series.forEach(function (s) { html += "<br><span class=\"cv-key cv-b" + (s.c || 1) + "\"></span>" + s.name + ": " + fmt(s.values[i], pp.p.unit, pp.p.decimals); }); });
      showTip(fig, html, X(i), (ev.touches ? ev.touches[0].clientY : ev.clientY) - r.top, W);
    }
    function leave() { cross.setAttribute("visibility", "hidden"); dots.forEach(function (d) { d.c.setAttribute("visibility", "hidden"); }); hideTip(fig); }
    hit.addEventListener("pointermove", move); hit.addEventListener("pointerdown", move); hit.addEventListener("pointerleave", leave);
    return svg;
  }

  function drawBars(fig, box, spec, horizontal) {
    var W = box.clientWidth, n = spec.categories.length, svg, c = spec.c || 1, d = spec.decimals;
    var lo = Math.min(0, Math.min.apply(null, spec.values)) * 1.15, hi = Math.max(0, Math.max.apply(null, spec.values)) * 1.15 || 1;
    if (horizontal) {
      var longest = Math.max.apply(null, spec.categories.map(function (c) { return String(c).length; }));
      var stacked = longest * 6.4 > Math.min(170, W * 0.42) - 8;
      var rowH = stacked ? 46 : 34, padL = stacked ? 2 : Math.min(170, W * 0.42), padR = 56, H = n * rowH + 8;
      svg = el("svg", { width: W, height: H, viewBox: "0 0 " + W + " " + H, role: "img", "aria-label": spec.alt || "" });
      var Xh = function (v) { return padL + (W - padL - padR) * ((v - lo) / (hi - lo)); };
      // a full-height zero line would cross stacked labels, so stacked rows get a short line beside each bar
      if (lo < 0 && !stacked) el("line", { x1: Xh(0), x2: Xh(0), y1: 2, y2: H - 2, class: "cv-zero" }, svg);
      spec.categories.forEach(function (cat, i) {
        var y = 4 + i * rowH, v = spec.values[i], x0 = Xh(0), x1 = Xh(v), bx = Math.min(x0, x1), w = Math.max(1, Math.abs(x1 - x0));
        var by = stacked ? y + 18 : y + 6, bh = stacked ? 20 : rowH - 12;
        if (stacked && lo < 0) el("line", { x1: x0, x2: x0, y1: by - 3, y2: by + bh + 3, class: "cv-zero" }, svg);
        if (stacked) txt(svg, 2, y + 13, cat, { class: "cv-cat", "text-anchor": "start" });
        else txt(svg, padL - 8, y + rowH / 2 + 4, cat, { class: "cv-cat", "text-anchor": "end" });
        var b = el("rect", { x: bx, y: by, width: w, height: bh, rx: 4, class: "cv-bar cv-f" + (spec.colors ? spec.colors[i] : c) }, svg);
        txt(svg, v < 0 ? x0 + 6 : x1 + 6, by + bh / 2 + 4, fmt(v, spec.unit, d), { class: "cv-val" });
        b.addEventListener("pointerenter", function (ev) { showTip(fig, "<strong>" + cat + "</strong><br>" + fmt(v, spec.unit, d), bx + w, y, W); });
        b.addEventListener("pointerleave", function () { hideTip(fig); });
      });
      return svg;
    }
    var padL = 36, padB = 34, padT = 22, Hh = 220;
    svg = el("svg", { width: W, height: Hh, viewBox: "0 0 " + W + " " + Hh, role: "img", "aria-label": spec.alt || "" });
    var ticks = niceTicks(lo, hi, 4), top = ticks[ticks.length - 1];
    var Y = function (v) { return Hh - padB - (Hh - padB - padT) * ((v - lo) / (top - lo)); };
    var g = el("g", { class: "cv-grid" }, svg);
    var ad = top < 1 ? 2 : top < 10 ? 1 : 0;
    ticks.forEach(function (t) { el("line", { x1: padL, x2: W - 4, y1: Y(t), y2: Y(t) }, g); txt(svg, padL - 6, Y(t) + 4, fmt(t, spec.unit, ad), { class: "cv-axis", "text-anchor": "end" }); });
    var slot = (W - padL - 8) / n, bw = Math.min(56, slot * 0.6);
    spec.categories.forEach(function (cat, i) {
      var v = spec.values[i], x = padL + slot * i + (slot - bw) / 2, y = Y(v), h = Y(0) - y;
      var b = el("rect", { x: x, y: y, width: bw, height: Math.max(1, h), rx: 4, class: "cv-bar cv-f" + (spec.colors ? spec.colors[i] : c) }, svg);
      txt(svg, x + bw / 2, y - 6, fmt(v, spec.unit, d), { class: "cv-val", "text-anchor": "middle" });
      txt(svg, x + bw / 2, Hh - padB + 18, cat, { class: "cv-cat", "text-anchor": "middle" });
      b.addEventListener("pointerenter", function () { showTip(fig, "<strong>" + cat + "</strong><br>" + fmt(v, spec.unit, d), x + bw, y, W); });
      b.addEventListener("pointerleave", function () { hideTip(fig); });
    });
    return svg;
  }


  function drawDonut(fig, box, spec) {
    var W = box.clientWidth, S = Math.min(W, 260), R = S / 2 - 4, r = R * 0.62, cx = S / 2, cy = S / 2;
    var svg = el("svg", { width: S, height: S, viewBox: "0 0 " + S + " " + S, role: "img", "aria-label": spec.alt || "" });
    var total = spec.slices.reduce(function (a, b) { return a + b.value; }, 0), a0 = -Math.PI / 2;
    spec.slices.forEach(function (sl) {
      var a1 = a0 + 2 * Math.PI * sl.value / total, large = a1 - a0 > Math.PI ? 1 : 0;
      var p = function (rad, a) { return (cx + rad * Math.cos(a)).toFixed(2) + "," + (cy + rad * Math.sin(a)).toFixed(2); };
      var d = "M" + p(R, a0) + "A" + R + "," + R + " 0 " + large + " 1 " + p(R, a1) + "L" + p(r, a1) + "A" + r + "," + r + " 0 " + large + " 0 " + p(r, a0) + "Z";
      var path = el("path", { d: d, class: "cv-slice cv-f" + (sl.c || 1) }, svg);
      path.addEventListener("pointerenter", function () { showTip(fig, "<strong>" + sl.name + "</strong><br>" + fmt(sl.value, spec.unit, spec.decimals), cx + R * 0.5, cy - R * 0.5, W); });
      path.addEventListener("pointerleave", function () { hideTip(fig); });
      a0 = a1;
    });
    if (spec.center) {
      txt(svg, cx, cy + 2, spec.center, { class: "cv-center", "text-anchor": "middle" });
      if (spec.centerLabel) txt(svg, cx, cy + 22, spec.centerLabel, { class: "cv-centerlabel", "text-anchor": "middle" });
    }
    return svg;
  }

  function render(fig) {
    var box = fig.querySelector(".cv-chart"), specEl = fig.querySelector(".cv-spec");
    if (!box || !specEl) return;
    var spec; try { spec = JSON.parse(specEl.textContent); } catch (e) { return; }
    var old = box.querySelector("svg"); if (old) old.remove();
    var svg = spec.type === "lines" ? drawLines(fig, box, spec) : spec.type === "donut" ? drawDonut(fig, box, spec) : drawBars(fig, box, spec, spec.type === "hbars");
    box.insertBefore(svg, box.firstChild);
    box.classList.add("cv-ready");
  }
  var figs = [], width = 0, t, near = null;
  function all() { width = document.documentElement.clientWidth; figs.forEach(function (f) { if (!near || f.cvDrawn) render(f); }); }
  function start() {
    figs = Array.prototype.slice.call(document.querySelectorAll(".cv-figure"));
    // The whole book has more than 200 charts: draw each one a little before it comes into view.
    if (figs.length > 12 && "IntersectionObserver" in window) {
      near = new IntersectionObserver(function (seen) {
        seen.forEach(function (x) { if (x.isIntersecting) { near.unobserve(x.target); x.target.cvDrawn = true; render(x.target); } });
      }, { rootMargin: "1800px 0px" });
      figs.forEach(function (f) { near.observe(f); });
      window.addEventListener("beforeprint", function () { figs.forEach(function (f) { if (!f.cvDrawn) { f.cvDrawn = true; render(f); } }); });
    }
    all();
  }
  // Phones report a "resize" whenever the address bar slides away; only a new width needs new drawings.
  window.addEventListener("resize", function () {
    clearTimeout(t); t = setTimeout(function () { if (document.documentElement.clientWidth !== width) all(); }, 150);
  });
  if (document.readyState === "loading") document.addEventListener("DOMContentLoaded", start); else start();
})();
