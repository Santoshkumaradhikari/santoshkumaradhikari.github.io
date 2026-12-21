"use strict";
// Nepal Browser (GeckoView): Brave-style De-AMP. An AMP page names its publisher's normal page with
// <link rel="canonical">; open that page instead. Top-level pages only, http(s) only, never back and forth.
(function () {
  try {
    if (window.top !== window) return;
    const root = document.documentElement;
    if (!root || !(root.hasAttribute("amp") || root.hasAttribute("\u26a1"))) return;
    const link = document.querySelector('head > link[rel~="canonical"][href]');
    if (!link) return;
    const target = new URL(link.href, location.href);
    if (!/^https?:$/.test(target.protocol)) return;
    const strip = u => { const x = new URL(u); x.hash = ""; return x.href; };
    const here = strip(location.href), there = strip(target.href);
    if (here === there) return;
    // Came from that page already (a canonical page that points back to its AMP copy): stay.
    if (document.referrer && strip(document.referrer) === there) return;
    const key = "nbDeAmp:" + here;
    try { if (sessionStorage.getItem(key)) return; sessionStorage.setItem(key, "1"); } catch (e) { }
    location.replace(target.href);
  } catch (e) { }
})();
