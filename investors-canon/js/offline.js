/* "Save the book" on the contents page: keeps every page of the book on this device, so the website opens at the
   same address without internet. It shares its saved copy with the app (app/app.js), so saving once serves both.
   Nothing is downloaded until the reader asks. sw.js serves the saved pages. */
(function () {
  "use strict";
  var box = document.getElementById("offline-box"), BOOK = "canon-book-verified-v2", STORE = "canon-app";
  if (!box || !("serviceWorker" in navigator) || !window.caches || window.top !== window) return;
  var files = [], missing = [], total = 0, have = 0, busy = false, error = "", fresh = "";

  function kept(v) {
    var s = {}; try { s = JSON.parse(localStorage.getItem(STORE)) || {}; } catch (e) {}
    if (v !== undefined) { s.keep = v; s.noauto = !v; try { localStorage.setItem(STORE, JSON.stringify(s)); } catch (e) {} }
    return !!s.keep;
  }
  function key(f) { return f[0] + "?h=" + f[1]; }
  function mb(n) { return (n / 1e6).toFixed(1) + " MB"; }

  async function verified(r, mark) {
    if (!r || !r.ok || !/^[0-9a-f]{10}$/.test(mark || "") || !window.crypto || !crypto.subtle) return false;
    var bytes = await r.clone().arrayBuffer();
    var a = new Uint8Array(await crypto.subtle.digest("SHA-256", bytes));
    var h = Array.from(a, function(x) { return ("0" + x.toString(16)).slice(-2); }).join("");
    return h.slice(0,10) === mark;
  }
  async function count() {
    var got = {}, c = await caches.open(BOOK);
    (await c.keys()).forEach(function (r) { var u = new URL(r.url); got[u.pathname + u.search] = 1; });
    have = 0; missing = files.filter(function (f) { if (got[key(f)]) { have += f[2]; return false; } return true; });
  }
  function button(label, act) {
    var b = document.createElement("button"); b.type = "button"; b.textContent = label; b.onclick = act; return b;
  }
  function paint() {
    var title = document.createElement("strong"), p = document.createElement("p"), b;
    box.textContent = "";
    if (busy) {
      title.textContent = "Saving the book: " + mb(have) + " of " + mb(total);
      p.textContent = "Keep this page open.";
      b = document.createElement("progress"); b.max = total; b.value = have; b.setAttribute("aria-label", "Book saved");
    } else if (!missing.length) {
      title.textContent = "The whole book is saved on this device";
      p.textContent = (fresh || "Open this same page without internet and every chapter works.") + " Changed chapters download when you visit this page online.";
      b = button("Remove saved book", remove);
    } else {
      title.textContent = "Read this book without internet";
      p.textContent = error || "Save every chapter, the calculator, the checklist and the glossary in this browser. The download is about 3 MB and takes " + mb(total) + " of space.";
      b = button(have > total / 5 ? "Finish saving the book" : "Save the book", function () { save(); });
    }
    if (error && !busy) p.setAttribute("role", "alert");
    box.append(title, p, b); box.hidden = false;
  }
  async function save(update) {
    if (busy) return;
    busy = true; error = ""; fresh = ""; if (!update) paint();
    try {
      await navigator.serviceWorker.register("/investors-canon/sw.js", { scope: "/investors-canon/" });
      var c = await caches.open(BOOK), queue = missing.slice(), n = queue.length;
      if (navigator.storage && navigator.storage.persist) navigator.storage.persist().catch(function () {});
      await Promise.all([1, 2, 3, 4, 5, 6].map(async function () {
        while (queue.length) {
          var f = queue.shift(), r = await fetch(key(f));
          if (!await verified(r, f[1])) throw new Error("Book fingerprint mismatch");
          await c.put(key(f), r); have += f[2]; if (!update) paint();
        }
      }));
      var want = {}; files.forEach(function (f) { want[location.origin + key(f)] = 1; });
      await Promise.all((await c.keys()).map(function (r) { return want[r.url] ? null : c.delete(r); }));
      await navigator.serviceWorker.ready;
      kept(true);
      if (update) fresh = n + (n === 1 ? " changed page was" : " changed pages were") + " updated just now.";
    } catch (e) {
      error = e && e.name === "QuotaExceededError"
        ? "This device has no space left for the book. Free about 15 MB, then save again."
        : "The download stopped because the connection failed or a file did not match the published fingerprint. Save again to retry.";
    }
    busy = false; await count(); paint();
  }
  async function remove() {
    kept(false); await caches.delete(BOOK); await caches.delete("canon-seen"); await count(); paint();
  }

  fetch("/investors-canon/app/book.json").then(function (r) { if (!r.ok) throw 0; return r.json(); }).then(async function (b) {
    files = b.files.concat(b.web || []);
    total = files.reduce(function (a, f) { return a + f[2]; }, 0);
    await count();
    if (missing.length && kept() && navigator.onLine) await save(true); else paint();
  }).catch(function () {});
})();
