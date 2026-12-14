#!/usr/bin/env python3
"""Make the GeckoView preview's panel from the WebView release's panel.

The preview must look exactly like Nepal Browser 1.9.0-beta.28 (build 46), so it reuses
browser-app/app/assets/ui/panel.html unchanged except for:
  * texts that describe the engine (WebView -> GeckoView) and the Shields lists,
  * a small script and style block that hides controls GeckoView cannot yet provide.

Run from the repository root after changing the release panel:
    python3 browser-app/gecko-preview/tools/make-panel.py
"""
import pathlib
import sys

ROOT = pathlib.Path(__file__).resolve().parents[3]
SRC = ROOT / "browser-app/app/assets/ui/panel.html"
DST = ROOT / "browser-app/gecko-preview/app/src/main/assets/ui/panel.html"

REPLACE = [
    # Shields level explanation
    ("<b>Shields level</b><small>Maximum and higher can refresh missing or week-old lists on unmetered startup. Removed lists stay off until you tap Download for that list. Unsupported request types and regex rules are skipped. Standard suits most people. Aggressive and Maximum block more ads; turn Shields off for one site if it breaks.</small>",
     "<b>Shields level</b><small>GeckoView preview: Shields use Mozilla's Enhanced Tracking Protection, built into the Gecko engine. Standard suits most people. Aggressive uses the strict lists and blocks more; turn Shields off for one site if it breaks.</small>"),
    ('<div class="row" id="maxNote" style="padding-top:0">',
     '<div class="row" id="maxNote" style="padding-top:0" hidden>'),
    ("<small>Pausing reloads this tab. Network filtering resumes after ten minutes. Reload for all visual filters.</small>",
     "<small>Changing scripts reloads this tab. The Shields switch above turns Gecko tracking protection off for this site only.</small>"),
    # Engine texts
    ("Private tabs share a temporary WebView profile with each other.",
     "Private tabs share a temporary GeckoView private session with each other."),
    ("Downloads and offline saves are blocked.", "Downloads are blocked."),
    ("It uses your phone's own Android System WebView engine, which Google keeps updated through the Play Store, so keep that up to date for security fixes.",
     "This experimental edition shows web pages with Mozilla GeckoView (the Gecko engine of Firefox), which is built into the app. Update the preview to get Gecko security fixes. Menus and settings are the app's own pages."),
    ("Manual update requests reveal your IP address to the download host.",
     "Opening the versions list reveals your IP address to the website host."),
    ("<small>WebView checks for known threats. On supported versions the browser returns to safety when WebView flags a page. Detection is incomplete.</small>",
     "<small>GeckoView checks pages against Google Safe Browsing lists and warns before opening a flagged page. Detection is incomplete.</small>"),
    ("<small>Tries HTTPS first for public HTTP links. Asks before opening HTTP after a failed upgrade. Certificate failures stop loading.</small>",
     "<small>Opens sites over HTTPS. If a site has no HTTPS, GeckoView asks before opening it over HTTP. Certificate failures stop loading.</small>"),
    ("<small>Stops other companies' cookies following you from site to site.</small>",
     "<small>Stops other companies' cookies following you from site to site (Gecko Total Cookie Protection).</small>"),
    ("<small>When your phone is in dark mode, pages are shown dark too (Android 10 and newer).</small>",
     "<small>When your phone is in dark mode, pages that have a dark design use it.</small>"),
    ("<b>Check for signed update</b><small>Downloads the APK from santoshkumaradhikari.com.np to verify its signer and version. Installation is manual.</small>",
     "<b>GeckoView preview versions</b><small>Opens the versions list on santoshkumaradhikari.com.np. Installation is manual.</small>"),
    ('<b>Web engine:</b> Android System WebView, built from Chromium by Google and The Chromium Authors (BSD-3 / Apache-2.0). Part of your phone, not of this app.<br>',
     '<b>Web engine:</b> Mozilla GeckoView (Gecko), © Mozilla Foundation and contributors, Mozilla Public License 2.0, bundled in this app. Source: mozilla.org.<br>'
     '<b>Tracking protection lists:</b> Disconnect lists used by Mozilla Enhanced Tracking Protection, downloaded and updated by GeckoView.<br>'
     '<b>App menus and settings:</b> shown with Android System WebView (part of your phone) from a page inside the app.<br>'
     '<b>Sign-in:</b> AndroidX Browser (Custom Tabs), Apache-2.0.<br>'),
]

# Controls GeckoView cannot provide yet. They are hidden, never shown as working.
OVERLAY = r"""
<style>
.gk-off{display:none!important}
.lv button:disabled{opacity:.42}
.gk-note{color:var(--muted);font-size:.78rem;padding:0 14px 12px;line-height:1.45}
</style>
<script>
(function(){
  if (!window.NB) return;
  const hideRow = el => { if (!el) return; const r = el.closest("label.row,.row,button,.card") || el; r.classList.add("gk-off"); };
  const OFF_SET = ["cosmetic","sleep_tabs","no_images","yt_page_zoom","yt_cards","yt_skip","yt_mute","yt_sponsors","yt_header",
    "strict_windows","netflix_mute","cast_controls","dl_button","auto_rotate","site_fullscreen","pinch_video","gestures","bg_play"];
  OFF_SET.forEach(k => document.querySelectorAll('[data-set="'+k+'"]').forEach(hideRow));
  const OFF_ACT = ["reader","listen","offline","ytlibrary","pastewatch","ytplayer","extensions","cast","restorevideo","playhere",
    "webtracks","nativevideo","videofit","speed","dlvideo","pausesite","tabcookies","pickbox","undobox","undosponsor","edithosts"];
  OFF_ACT.forEach(a => document.querySelectorAll('[data-act="'+a+'"]').forEach(b => b.classList.add("gk-off")));
  document.querySelectorAll('[data-go="offlinepages"]').forEach(b => b.classList.add("gk-off"));
  ["batRow","fitChips","trackerReport"].forEach(id => { const e = document.getElementById(id); if (e) hideRow(e); });
  const fit = document.getElementById("fitChips"); if (fit) { const r = fit.closest(".row"); if (r) r.classList.add("gk-off"); }
  // Empty cards and their headings (YouTube, Netflix) go too.
  document.querySelectorAll("#settings .card").forEach(c => {
    if (!c.querySelector(".row:not(.gk-off),.tip,.radio,.lv") && c.id !== "engines") c.classList.add("gk-off");
  });
  document.querySelectorAll("#settings h2").forEach(h => {
    let n = h.nextElementSibling, shown = false;
    while (n && n.tagName !== "H2") { if (!n.classList.contains("gk-off")) shown = true; n = n.nextElementSibling; }
    if (!shown) h.classList.add("gk-off");
  });
  // Block lists: GeckoView brings its own lists.
  const lists = document.getElementById("lists"); if (lists) lists.classList.add("gk-off");
  const info = document.getElementById("listInfo");
  const paintInfo = () => { if (info) info.textContent = "Mozilla Enhanced Tracking Protection lists (Disconnect), built into GeckoView and kept up to date by it. The downloadable lists of the WebView edition (EasyList, AdGuard, uBlock, Brave, Ghostery and others) are not in the GeckoView preview yet."; };
  // Levels above Aggressive need the downloadable lists.
  const lock = () => document.querySelectorAll("[data-level]").forEach(b => {
    if (+b.dataset.level > 2) { b.disabled = true; const s = b.querySelector("small"); if (s && !s.dataset.gk) { s.dataset.gk = 1; s.textContent = "Not in the GeckoView preview yet"; } }
  });
  lock();
  ["lv1","lv2"].forEach(id => { const lv = document.getElementById(id); if (lv && !lv.nextElementSibling?.classList?.contains("gk-note")) lv.insertAdjacentHTML("afterend", '<div class="gk-note">Off, Standard and Aggressive work in this preview. Maximum to Pro Max use downloadable filter lists and come later.</div>'); });
  // Shields sheet: per-tab scripts and the site switch work, other page tools do not.
  const s = UI.show, r = UI.refresh;
  UI.show = function(m){ s.call(UI, m); paintInfo(); lock(); if (m === "shields") { const tr = document.getElementById("trackerReport"); if (tr) tr.hidden = true; } };
  UI.refresh = function(){ r.call(UI); paintInfo(); lock(); };
  const ver = () => { const v = document.getElementById("ver"); if (v && window.S && S.version) v.textContent = S.version; };
  const p = UI.show; UI.show = function(m){ p.call(UI, m); ver(); };
})();
</script>
"""


def main():
    html = SRC.read_text(encoding="utf-8")
    for old, new in REPLACE:
        if html.count(old) != 1:
            sys.exit("make-panel: expected exactly one match for: " + old[:80])
        html = html.replace(old, new)
    # Credits for block lists, players and video tools do not apply to this edition.
    start = html.index("<b>Built-in block list:</b>")
    end = html.index("<b>Phone and web services:</b>")
    html = html[:start] + html[end:]
    html = html.replace("Google Safe Browsing (dangerous-site warnings), Google Translate (when you tap Translate), and your phone's speech, text-to-speech and print services.",
                        "Google Safe Browsing (dangerous-site warnings, through GeckoView), Google Translate (when you tap Translate), and your phone's speech and sharing services.")
    start = html.index("<b>Built with:</b>")
    end = html.index("<b>Names</b>")
    html = html[:start] + "<b>Built with:</b> Gradle and the Android SDK (Apache-2.0) on GitHub Actions. These tools are not inside the app.<br>\n" + html[end:]
    marker = "</body>"
    html = html.replace(marker, OVERLAY + marker, 1)
    DST.parent.mkdir(parents=True, exist_ok=True)
    DST.write_text(html, encoding="utf-8")
    print("wrote", DST.relative_to(ROOT))


if __name__ == "__main__":
    main()
