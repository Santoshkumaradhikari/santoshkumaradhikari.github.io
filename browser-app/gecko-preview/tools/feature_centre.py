"""Build the Gecko-only Feature Centre from targets that actually exist."""
import html
import json
from pathlib import Path

TOOLS = Path(__file__).resolve().parent


def add_feature_centre(panel):
    _, separator, settings = panel.partition('<section class="view solid" id="settings">')
    if not separator or settings.count('aria-label="Settings categories"') != 1:
        raise ValueError("Settings anchors changed")
    settings = settings.split("</section>", 1)[0]
    groups = json.loads((TOOLS / "feature-centre.json").read_text(encoding="utf-8"))
    ids, targets, titles = set(), set(), set()
    for key, label, summary, rows in groups:
        if key in ids:
            raise ValueError("Duplicate category: " + key)
        ids.add(key)
        for title, selector, _, _ in rows:
            if title in titles or selector in targets:
                raise ValueError("Duplicate feature: " + title)
            titles.add(title)
            targets.add(selector)
            # Allow only explicitly named Settings controls. Check their static HTML
            # anchors; browser tests additionally check the real selector behavior.
            tail = selector.removeprefix("#settings ")
            attr = ('id="' + tail[1:] + '"') if tail.startswith("#") else (
                tail[1:-1].replace("=", '="', 1) + '"')
            if settings.count(attr) != 1:
                raise ValueError(f"Missing or ambiguous anchor: {title} ({selector})")
    if len(titles) != 50 or len(ids) != 6:
        raise ValueError("Expected exactly 50 entries in six categories")
    css = (TOOLS / "feature-centre.css").read_text(encoding="utf-8")
    js = (TOOLS / "feature-centre.js").read_text(encoding="utf-8")
    summaries = (TOOLS / "feature-summary.js").read_text(encoding="utf-8")
    payload = json.dumps(groups, ensure_ascii=False, separators=(",", ":")).replace("<", "\\u003c")
    section = '''<div role="region" class="fc" id="feature-centre" aria-labelledby="fc-title">
<div class="fcHero">
<p class="fcKicker">NEPAL BROWSER · GECKOVIEW</p>
<h2 id="fc-title" tabindex="-1">Feature Centre</h2>
<p>Find 50 controls for a browser that works the way you want. Opening a result never changes a setting.</p>
</div>
<div class="fcBody">
<label for="fc-search">Find a browser feature</label>
<div class="fcSearch"><input id="fc-search" type="search" autocomplete="off" maxlength="120" placeholder="Try fingerprint, HTTPS or video"><button id="fc-clear" type="button" hidden>Clear search</button></div>
<div id="fc-categories" class="fcCategories" role="group" aria-label="Feature categories"></div>
<p id="fc-status" class="fcStatus" role="status"></p>
<ul id="fc-results" class="fcResults" aria-label="Matching features"></ul>
</div>
</div>'''
    panel = panel.replace("</style>", css + "\n</style>", 1)
    anchor = '<nav class="settings-jump" aria-label="Settings categories">'
    panel = panel.replace(anchor, section + '\n<details class="fcOriginal"><summary>Jump to original settings sections</summary>\n' + anchor, 1)
    tail = '<div class="privacy-dashboard">'
    if panel.count(tail) != 1:
        raise ValueError("Privacy dashboard anchor changed")
    panel = panel.replace(tail, '</details>\n' + tail, 1)
    head = '<h1>Settings · सेटिङ</h1></div>'
    if panel.count(head) != 1:
        raise ValueError("Settings header changed")
    panel = panel.replace(head, '<h1>Settings · सेटिङ</h1><button type="button" id="fc-top" class="fcTop">Find feature</button></div>', 1)
    shield_marker = '    <label class="row"><span class="tx"><b>Shields for this site</b>'
    update_marker = '<h2 tabindex="-1" id="settings-about">About</h2>'
    if panel.count(shield_marker) != 1 or panel.count(update_marker) != 1:
        raise ValueError("Shields or About anchors changed")
    panel = panel.replace(shield_marker, """<div class="nbSummary" role="region" aria-labelledby="nb-site-privacy">
<h3 id="nb-site-privacy">Privacy on this site</h3>
<dl><div><dt>Shields</dt><dd id="nbSiteFilter">Unknown</dd></div><div><dt>Connection</dt><dd id="nbSiteConnection">Unknown</dd></div>
<div><dt>Cookie policy</dt><dd id="nbSiteCookie">Unknown</dd></div><div><dt>Website scripts</dt><dd id="nbSiteScripts">Unknown</dd></div>
<div><dt>Privacy profile</dt><dd id="nbSiteProfile">Unknown</dd></div><div><dt>Tab</dt><dd id="nbSiteTab">Unknown</dd></div></dl>
<p>Shows browser configuration, not a safety verdict. Pausing Shields does not turn off Strict mode, HTTPS rules or dangerous-site warnings.</p>
</div>
""" + shield_marker, 1)
    panel = panel.replace(update_marker, update_marker + """
<div class="nbSummary" role="region" aria-labelledby="nb-updates">
<h3 id="nb-updates">Browser &amp; security updates</h3>
<dl><div><dt>Installed app</dt><dd id="nbUpdateInstalled">Unknown</dd></div>
<div><dt>Bundled Gecko engine</dt><dd id="nbUpdateEngine">Unknown</dd></div>
<div><dt>Preview channel</dt><dd id="nbUpdateAvailable">No version confirmed</dd></div>
<div><dt>Last result</dt><dd id="nbUpdateStatus" aria-live="polite">Not checked in this session</dd></div></dl>
<p id="nbUpdateTime">No completed check this session</p>
<p>Checks only when you tap below. GitHub receives the request. Download and Android installation still need confirmation.</p>
</div>""", 1)
    for prefix, hook in [("function paintShields(){", "paintSitePrivacy(S);"), ("function paintSettings(){", "paintUpdateSummary(S);")]:
        if panel.count(prefix)!=1:
            raise ValueError("Unexpected summary hook")
        panel = panel.replace(prefix, prefix + "\n  " + hook, 1)
    marker = '</script>'
    if panel.count(marker) != 1:
        raise ValueError("Expected one trusted local script")
    return panel.replace(marker, '\n/* Feature Centre */\n' + summaries + "\n" + js.replace("/*FC_CATALOG*/[]", payload) + '\n' + marker, 1)
