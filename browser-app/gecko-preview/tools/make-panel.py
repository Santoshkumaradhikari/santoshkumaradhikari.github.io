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
import re
import sys

from privacy_groups import organise_privacy
from privacy_centre import add_centre
from brave_settings import add_brave, add_brave_summary
from feature_centre import add_feature_centre
from tab_studio import add_tab_studio
from cast_hub import add_cast_hub
from shields_sheet import tidy_shields
from settings_order import order_settings
from settings_pages import settings_pages
from shield_engine import shield_engine
from audit42 import audit42

ROOT = pathlib.Path(__file__).resolve().parents[3]
SRC = ROOT / "browser-app/app/assets/ui/panel.html"
DST = ROOT / "browser-app/gecko-preview/app/src/main/assets/ui/panel.html"

REPLACE = [
    # GeckoView removes YouTube's ad data before the player loads it (nbext/ytclean.js); WebView cannot.
    ('<small>Hide recognised cards, use visible Skip buttons and hide or mute detected video ads, according to your YouTube settings.',
     '<small>Removes video ads from YouTube’s data before the player loads them, then hides recognised cards, uses visible Skip buttons and hides or mutes any ad left, according to your YouTube settings.'),
    # GeckoView print workspace (keeps regular WebView menu unchanged).
    ('<button data-act="print" id="mPrint"><svg viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2.1" stroke-linecap="round" stroke-linejoin="round"><path d="M6 9V3h12v6M6 18H4a1 1 0 0 1-1-1v-6a2 2 0 0 1 2-2h14a2 2 0 0 1 2 2v6a1 1 0 0 1-1 1h-2"/><path d="M6 14h12v7H6z"/></svg>Print / PDF</button>',
     '<button data-act="print" id="mPrint"><svg viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2.1" stroke-linecap="round" stroke-linejoin="round"><path d="M6 9V3h12v6M6 18H4a1 1 0 0 1-1-1v-6a2 2 0 0 1 2-2h14a2 2 0 0 1 2 2v6a1 1 0 0 1-1 1h-2"/><path d="M6 14h12v7H6z"/></svg>Print / PDF</button>\n    <button data-act="nepalprint"><svg viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2.1" stroke-linecap="round" stroke-linejoin="round"><path d="M6 9V3h12v6M6 18H4a1 1 0 0 1-1-1v-6a2 2 0 0 1 2-2h14a2 2 0 0 1 2 2v6a1 1 0 0 1-1 1h-2"/><path d="M6 14h12v7H6z"/></svg>Nepal Print</button>'),
    ("Chromecast · Start or stop mirroring", "Cast &amp; mirror"),
    ("Site styles · MV3 CSS (up to 16 sites)", "Site styles and Firefox add-ons"),
    ("Show Cast in the menu and video tools for regular tabs. Android or Google Home mirrors your screen, including notifications. Turning this off hides the shortcut. Stop mirroring separately in the casting app.",
     "Enable playback and screen-mirroring controls on regular tabs. The menu keeps a setup shortcut when off. Google Cast diagnostics and device compatibility depend on the platform."),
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


def organise(html):
    """Group every existing Gecko menu action without replacing its action ID or native bridge."""
    start = html.index('<section class="view" id="menu">')
    end = html.index('</section>', start) + len('</section>')
    menu = html[start:end]
    # Collect the original full button or label text; fail if a new menu action has not been classified.
    head, rest = menu.split('  <div class="icons">', 1)
    nav, rest = rest.split('  </div>', 1)
    read, rest = rest.split('  <div class="icons">', 1)[1].split('  </div>', 1)
    ad, listing = rest.split('  <div class="list">', 1)
    ad = ad[ad.index('  <div class="card" id="menuAdControls">'):].strip()
    items = {}
    for line in listing.splitlines():
        if line.strip().startswith('</div>'):
            break
        if not line.strip():
            continue
        m = re.search(r'data-(?:act|go)="([^"]+)"', line)
        key = m.group(1) if m else 'popups' if 'id="mPopups"' in line else None
        if key is None or key in items:
            sys.exit("make-panel: unclassified menu item: " + line[:80])
        items[key] = line
    def group(title, keys):
        return ('  <h2 class="menu-heading">' + title + '</h2>\n  <div class="list menu-group">\n'
                + '\n'.join(items.pop(k) for k in keys) + '\n  </div>\n')
    menu = head + '<h2 class="menu-heading">Navigation</h2>\n  <div class="icons">' + nav + '  </div>\n'
    menu += group('Tabs &amp; library', ['newtab','newpriv','bookmarks','history','downloads','offlinepages'])
    menu += group('Video &amp; audio', ['playbackhelp','restorevideo','pagefullscreen','pip','webtracks','videofit','speed','playhere','nativevideo','cast','dlvideo'])
    menu += group('YouTube', ['ytlibrary','pastewatch','ytplayer'])
    menu += '  <h2 class="menu-heading">Reading &amp; page tools</h2>\n  <div class="icons page-grid">' + read + '  </div>\n'
    menu += group('Page actions', ['find','desktop','quickadd','homescreen','otherbrowser'])
    menu += '  <h2 class="menu-heading">Privacy &amp; site permissions</h2>\n  ' + ad + '\n'
    menu += group('Site controls', ['popups','siteperms','extensions'])
    menu += group('Browser', ['settings','exit'])
    if items:
        sys.exit("make-panel: ungrouped actions: " + str(items.keys()))
    menu += '</div></section>'
    menu = menu.replace('data-act="playbackhelp">Video not playing?', 'data-act="playbackhelp" id="mPlaybackHelp">Video not playing? · Diagnostics')
    menu = menu.replace('On: new windows and pop-up links are stopped. Off: they open in a new tab.',
                        'Blocks automatic pop-ups. Strict blocking of user-opened windows is a separate setting.')
    html = html[:start] + menu + html[end:]
    html = html.replace('  $("mOff").disabled = !page || S.priv;',
                        '  $("mOff").disabled = !page || S.priv;\n  $("mPlaybackHelp").disabled = !page;')
    # Keep all settings and add compact jump controls. Move autoplay into media, and strict pop-ups to Shields.
    settings_start = html.index('<section class="view solid" id="settings">')
    settings_end = html.index('</section>', settings_start)
    settings = html[settings_start:settings_end]
    autoplay = re.search(r'(?m)^      <label class="row">[^\n]+data-set="no_autoplay"[^\n]+</label>\n', settings)
    strict = re.search(r'(?m)^    <div class="card"><label class="row">[^\n]+data-set="strict_windows"[^\n]+</div>\n', settings)
    if not autoplay or not strict:
        sys.exit("make-panel: settings grouping changed")
    autoplay_text, strict_text = autoplay.group(), strict.group()
    settings = settings.replace(autoplay_text, '').replace(strict_text, '')
    settings = settings.replace('    <h2>Privacy and security</h2>', strict_text + '    <h2>Privacy and security</h2>')
    settings = settings.replace('    <h2>Video playback</h2>', '    <h2>Video playback</h2>\n    <div class="card">\n' + autoplay_text + '    </div>')
    sections = [('Shields','shields'),('Privacy and security','privacy'),('Battery and data','battery'),
                ('YouTube','youtube'),('Video playback','video'),('Security','security'),
                ('Hide more from your internet provider','network'),('Search engine','search'),
                ('Appearance','appearance'),('Clear browsing data','data'),('About','about')]
    for title, key in sections:
        old = '<h2>' + title + '</h2>'
        if settings.count(old) != 1:
            sys.exit("make-panel: missing settings category " + title)
        settings = settings.replace(old, '<h2 tabindex="-1" id="settings-' + key + '">' + title + '</h2>')
    short = {'Privacy and security':'Privacy','Battery and data':'Battery &amp; data','Hide more from your internet provider':'Network','Clear browsing data':'Clear data'}
    jump = '<nav class="settings-jump" aria-label="Settings categories">' + ''.join(
        '<button data-settings-jump="settings-' + key + '">' + short.get(title,title) + '</button>' for title,key in sections) + '</nav>'
    settings = settings.replace('  <div class="wrap">', '  <div class="wrap">\n    ' + jump, 1)
    html = html[:settings_start] + settings + html[settings_end:]
    html = html.replace('/* ---------- pages ---------- */', """
/* Gecko menu groups and settings navigation */
#menu .sheet{padding:8px 16px 24px}
.menu-heading{font-size:.77rem;font-weight:800;color:var(--muted);letter-spacing:.045em;margin:17px 3px 7px;text-transform:uppercase}
.menu-heading:first-of-type{margin-top:5px}
.menu-group{background:var(--card);border:1px solid var(--line);border-radius:16px;overflow:hidden;margin-bottom:10px;padding:3px 6px}
.menu-group button{min-height:46px;padding:11px 9px;line-height:1.25}
.menu-group button:disabled{opacity:.38}
.menu-group button:not([hidden])+button:not([hidden]){border-top:1px solid var(--line)}
.page-grid{grid-template-columns:repeat(3,minmax(0,1fr));background:var(--card);border:1px solid var(--line);border-radius:16px;padding:5px}
.settings-jump{display:flex;flex-wrap:wrap;gap:7px;padding:4px 0 12px}
.settings-jump button{font:inherit;font-size:.82rem;font-weight:650;color:var(--ink);background:var(--card);border:1px solid var(--line);border-radius:12px;padding:9px 11px;min-height:42px}
#settings h2[id]{scroll-margin-top:70px}
#menu button:focus-visible,.settings-jump button:focus-visible{outline:2px solid var(--red);outline-offset:-3px}
@media(prefers-reduced-motion:reduce){#menu .sheet{animation:none}}
/* ---------- pages ---------- */""", 1)
    html = html.replace('  const c = e.target.closest("[data-close]");', '''  const jump = e.target.closest("[data-settings-jump]");
  if (jump) { const target = $(jump.dataset.settingsJump); if (target) { target.scrollIntoView({block:"start"}); target.focus({preventScroll:true}); } return; }
  const c = e.target.closest("[data-close]");''', 1)
    return html


def main():
    html = SRC.read_text(encoding="utf-8")
    for old, new in REPLACE:
        if html.count(old) != 1:
            sys.exit("make-panel: expected exactly one match for: " + old[:80])
        html = html.replace(old, new)
    start = html.index("<b>Built with:</b>")
    end = html.index("<b>Names</b>")
    html = html[:start] + "<b>Built with:</b> Gradle and the Android SDK (Apache-2.0) on GitHub Actions. These tools are not inside the app.<br>\n" + html[end:]
    html = add_tab_studio(add_brave_summary(add_feature_centre(add_brave(add_centre(organise_privacy(organise(html)))))))
    html = tidy_shields(add_cast_hub(html))
    marker = '    <h2 tabindex="-1" id="settings-search">Search engine</h2>'
    if html.count(marker) != 1:
        raise ValueError("account pilot settings anchor changed")
    html = html.replace(marker, '<div id="accountPilotEntry" hidden><h2>Nepal Browser account</h2>'
                        '<button class="row" data-act="accountpilot"><span class="tx"><b>Account test</b>'
                        '<small>Optional Google sign-in. No browser data sync.</small></span></button></div>\n' + marker)
    html = html.replace('function paintSettings(){', 'function paintSettings(){\n  $("accountPilotEntry").hidden = S.accountPilot !== true || !!S.priv;', 1)
    html = order_settings(html)
    html = settings_pages(html)
    html = shield_engine(html)
    html = audit42(html)

    DST.parent.mkdir(parents=True, exist_ok=True)
    DST.write_text(html, encoding="utf-8")
    print("wrote", DST.relative_to(ROOT))


if __name__ == "__main__":
    main()
