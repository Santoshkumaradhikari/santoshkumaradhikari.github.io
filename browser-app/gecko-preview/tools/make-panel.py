#!/usr/bin/env python3
"""Make the GeckoView preview's panel from the WebView release's panel.

The preview must look and work exactly like Nepal Browser 1.9.0-beta.28 (build 46), so it reuses
browser-app/app/assets/ui/panel.html unchanged except for texts that describe the engine
(WebView -> GeckoView), the update check and the credits. Since 0.3.0 every control of the release works,
so nothing is hidden any more.

Run from the repository root after changing the release panel:
    python3 browser-app/gecko-preview/tools/make-panel.py
"""
import pathlib
import sys

ROOT = pathlib.Path(__file__).resolve().parents[3]
SRC = ROOT / "browser-app/app/assets/ui/panel.html"
DST = ROOT / "browser-app/gecko-preview/app/src/main/assets/ui/panel.html"

REPLACE = [
    # GeckoView print workspace (keeps regular WebView menu unchanged).
    ('<button data-act="print" id="mPrint"><svg viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2.1" stroke-linecap="round" stroke-linejoin="round"><path d="M6 9V3h12v6M6 18H4a1 1 0 0 1-1-1v-6a2 2 0 0 1 2-2h14a2 2 0 0 1 2 2v6a1 1 0 0 1-1 1h-2"/><path d="M6 14h12v7H6z"/></svg>Print / PDF</button>',
     '<button data-act="print" id="mPrint"><svg viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2.1" stroke-linecap="round" stroke-linejoin="round"><path d="M6 9V3h12v6M6 18H4a1 1 0 0 1-1-1v-6a2 2 0 0 1 2-2h14a2 2 0 0 1 2 2v6a1 1 0 0 1-1 1h-2"/><path d="M6 14h12v7H6z"/></svg>Print / PDF</button>\n    <button data-act="nepalprint"><svg viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2.1" stroke-linecap="round" stroke-linejoin="round"><path d="M6 9V3h12v6M6 18H4a1 1 0 0 1-1-1v-6a2 2 0 0 1 2-2h14a2 2 0 0 1 2 2v6a1 1 0 0 1-1 1h-2"/><path d="M6 14h12v7H6z"/></svg>Nepal Print</button>'),
    ("Chromecast · Start or stop mirroring", "Chromecast · Direct media or screen mirroring"),
    ("Site styles · MV3 CSS (up to 16 sites)", "Site styles and Firefox add-ons"),
    ("Show Cast in the menu and video tools for regular tabs. Android or Google Home mirrors your screen, including notifications. Turning this off hides the shortcut. Stop mirroring separately in the casting app.",
     "Show Cast in regular tabs. Cast a public MP4, WebM or MP3 link directly to a compatible TV, or choose screen mirroring separately. The TV receives the direct link; Google Cast handles diagnostics. Not for YouTube, Netflix or private tabs."),
    # Shields level explanation: the release's text, plus what Gecko adds
    ("Standard suits most people. Aggressive and Maximum block more ads; turn Shields off for one site if it breaks.</small>",
     "Standard suits most people. Aggressive and Maximum block more ads; turn Shields off for one site if it breaks. "
     "GeckoView preview: Mozilla's Enhanced Tracking Protection also runs from Standard up (strict lists from Aggressive up).</small>"),
    # Engine texts
    ("Private tabs share a temporary WebView profile with each other.",
     "Private tabs share a temporary GeckoView private session with each other."),
    ("It uses your phone's own Android System WebView engine, which Google keeps updated through the Play Store, so keep that up to date for security fixes.",
     "This experimental edition shows web pages with Mozilla GeckoView (the Gecko engine of Firefox), which is built into the app. Update the preview to get Gecko security fixes. Menus and settings are the app's own pages."),
    ("Manual update requests reveal your IP address to the download host.",
     "Manual update checks reveal your IP address to GitHub, which hosts the preview."),
    ("<small>WebView checks for known threats. On supported versions the browser returns to safety when WebView flags a page. Detection is incomplete.</small>",
     "<small>GeckoView checks pages against Google Safe Browsing lists and warns before opening a flagged page. Detection is incomplete.</small>"),
    ("<small>Tries HTTPS first for public HTTP links. Asks before opening HTTP after a failed upgrade. Certificate failures stop loading.</small>",
     "<small>Opens sites over HTTPS. If a site has no HTTPS, GeckoView asks before opening it over HTTP. Certificate failures stop loading.</small>"),
    ("<small>Stops other companies' cookies following you from site to site.</small>",
     "<small>Stops other companies' cookies following you from site to site (Gecko Total Cookie Protection).</small>"),
    ("<small>When your phone is in dark mode, pages are shown dark too (Android 10 and newer).</small>",
     "<small>When your phone is in dark mode, pages that have a dark design use it.</small>"),
    ("<b>Check for signed update</b><small>Downloads the APK from santoshkumaradhikari.com.np to verify its signer and version. Installation is manual.</small>",
     "<b>Check for signed update</b><small>Looks for a newer GeckoView preview on GitHub Releases, then downloads it to verify its SHA-256, package, build number and signer. Installation is manual.</small>"),
    ('<b>Web engine:</b> Android System WebView, built from Chromium by Google and The Chromium Authors (BSD-3 / Apache-2.0). Part of your phone, not of this app.<br>',
     '<b>Web engine:</b> Mozilla GeckoView (Gecko), © Mozilla Foundation and contributors, Mozilla Public License 2.0, bundled in this app. Source: mozilla.org.<br>'
     '<b>Tracking protection lists:</b> Disconnect lists used by Mozilla Enhanced Tracking Protection, downloaded and updated by GeckoView.<br>'
     '<b>App menus and settings:</b> shown with Android System WebView (part of your phone) from a page inside the app.<br>'
     '<b>Sign-in:</b> AndroidX Browser (Custom Tabs), Apache-2.0.<br>'),
    # One-tap pop-up switch in the menu (GeckoView preview 0.3.5)
    ('<button data-act="pastewatch" id="mPasteWatch">Play a YouTube link</button>',
     '<button data-act="pastewatch" id="mPasteWatch">Play a YouTube link</button>\n'
     '    <label class="row" id="mPopups" style="border-top:0;padding:11px 8px"><span class="tx"><b>Block pop-ups</b>'
     '<small>On: new windows and pop-up links are stopped. Off: they open in a new tab.</small></span>'
     '<span class="sw"><input type="checkbox" data-set="block_popups" aria-label="Block pop-ups"><i></i></span></label>'),
    # Site permissions (0.3.7): reset what sites were allowed or blocked
    ('<button data-act="otherbrowser" id="mOtherBrowser">Open in another browser</button>',
     '<button data-act="siteperms" id="mSitePerms">Site permissions</button>\n'
     '    <button data-act="otherbrowser" id="mOtherBrowser">Open in another browser</button>\n'
     '    <button data-act="playbackhelp">Video not playing?</button>'),
    # ...and its state each time the menu opens (settings switches are otherwise painted only on the Settings page)
    ('  else if (m === "menu") paintMenu();',
     '  else if (m === "menu") { paintMenu(); const pp = document.querySelector("#mPopups input"); if (pp) pp.checked = !!(S.set || {}).block_popups; }'),
    ("<b>Native player</b> · SmartTube ExoPlayer fork (Android Open Source Project and contributors), Apache 2.0. See assets/ExoPlayer-LICENSE.txt.<br>",
     "<b>Native player</b> · ExoPlayer 2.13 (Android Open Source Project and contributors), Apache 2.0. See assets/ExoPlayer-LICENSE.txt.<br>"),
]


def main():
    html = SRC.read_text(encoding="utf-8")
    for old, new in REPLACE:
        if html.count(old) != 1:
            sys.exit("make-panel: expected exactly one match for: " + old[:80])
        html = html.replace(old, new)
    start = html.index("<b>Built with:</b>")
    end = html.index("<b>Names</b>")
    html = html[:start] + "<b>Built with:</b> Gradle and the Android SDK (Apache-2.0) on GitHub Actions. These tools are not inside the app.<br>\n" + html[end:]
    DST.parent.mkdir(parents=True, exist_ok=True)
    DST.write_text(html, encoding="utf-8")
    print("wrote", DST.relative_to(ROOT))


if __name__ == "__main__":
    main()
