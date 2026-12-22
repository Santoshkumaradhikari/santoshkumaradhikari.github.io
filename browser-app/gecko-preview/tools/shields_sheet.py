"""Tidy layout for the GeckoView Shields sheet (0.3.37).

Keeps every id, switch and button of the sheet, so the app code and tests keep working, and only
rearranges them:
  * header: site icon, host, connection and the blocked count side by side;
  * "Privacy on this site" is its own card (no card inside a card) with even, colour-coded tiles;
  * the two per-site switches get their own card;
  * page controls are an even two-column button grid; the TrackerDB note gets padding.
"""

OLD_HEAD = '''  <div class="shield"><div class="big" id="shBig"><svg viewBox="0 0 24 24" fill="none" stroke="#fff" stroke-width="2.2" stroke-linecap="round" stroke-linejoin="round"><path d="M12 2.5 4 5.5v6c0 5 3.4 8.6 8 10 4.6-1.4 8-5 8-10v-6z"/><path d="m8.5 12 2.5 2.5 4.5-5"/></svg></div>
    <div style="flex:1;min-width:0"><b style="display:block;font-size:1.05rem" id="shHost">This page</b><span style="color:var(--muted);font-size:.85rem" id="shSecure"></span></div></div>
  <div class="card">
<div class="nbSummary" role="region" aria-labelledby="nb-site-privacy">
<h3 id="nb-site-privacy">Privacy on this site</h3>
<dl><div><dt>Shields</dt><dd id="nbSiteFilter">Unknown</dd></div><div><dt>Connection</dt><dd id="nbSiteConnection">Unknown</dd></div>
<div><dt>Cookie policy</dt><dd id="nbSiteCookie">Unknown</dd></div><div><dt>Website scripts</dt><dd id="nbSiteScripts">Unknown</dd></div>
<div><dt>Privacy profile</dt><dd id="nbSiteProfile">Unknown</dd></div><div><dt>Tab</dt><dd id="nbSiteTab">Unknown</dd></div></dl>
<p>Shows browser configuration, not a safety verdict. Pausing Shields does not turn off Strict mode, HTTPS rules or dangerous-site warnings.</p>
</div>
'''

NEW_HEAD = '''  <div class="shield shx-head"><div class="big" id="shBig"><svg viewBox="0 0 24 24" fill="none" stroke="#fff" stroke-width="2.2" stroke-linecap="round" stroke-linejoin="round"><path d="M12 2.5 4 5.5v6c0 5 3.4 8.6 8 10 4.6-1.4 8-5 8-10v-6z"/><path d="m8.5 12 2.5 2.5 4.5-5"/></svg></div>
    <div class="shx-site"><b id="shHost">This page</b><span id="shSecure"></span></div>
    <div class="shx-count" role="status"><span class="num" id="shNum">0</span><small>blocked on this page</small></div></div>
<div class="nbSummary shx-summary" role="region" aria-labelledby="nb-site-privacy">
<h3 id="nb-site-privacy">Privacy on this site</h3>
<dl><div><dt>Shields</dt><dd id="nbSiteFilter">Unknown</dd></div><div><dt>Connection</dt><dd id="nbSiteConnection">Unknown</dd></div>
<div><dt>Cookie policy</dt><dd id="nbSiteCookie">Unknown</dd></div><div><dt>Website scripts</dt><dd id="nbSiteScripts">Unknown</dd></div>
<div><dt>Privacy profile</dt><dd id="nbSiteProfile">Unknown</dd></div><div><dt>Tab</dt><dd id="nbSiteTab">Unknown</dd></div></dl>
<p>Shows browser configuration, not a safety verdict. Pausing Shields does not turn off Strict mode, HTTPS rules or dangerous-site warnings.</p>
</div>
  <h3 class="shx-label">This site</h3>
  <div class="card shx-card">
'''

OLD_COUNT = '''    <div class="row"><span class="tx"><span class="num" id="shNum">0</span><small>requests blocked on this page</small></span></div>
  </div>
  <div class="card" id="shTools" hidden>'''

NEW_COUNT = '''  </div>
  <div class="card shx-card shx-tools" id="shTools" hidden>'''

OLD_PILLS = '<div style="display:flex;flex-wrap:wrap;gap:8px;padding:12px">\n      <button class="pill" data-act="pausesite" id="pauseHere">'
NEW_PILLS = '<div class="shx-pills">\n      <button class="pill" data-act="pausesite" id="pauseHere">'

OLD_LEVEL = '<div class="card" style="margin-top:10px"><details class="more" style="border-top:0"><summary>Shields level for all sites'
NEW_LEVEL = '<div class="card shx-card"><details class="more" style="border-top:0"><summary>Shields level for all sites'

OLD_PAINT = 'function paintShields(){\n  paintSitePrivacy(S);'
NEW_PAINT = '''/* Shields sheet: colour each "Privacy on this site" value (good, weak or neutral). */
function shxTone(){
  const rules = {
    nbSiteFilter: [/off|paused/i, /\\(on here\\)/],
    nbSiteConnection: [/not encrypted/i, /^HTTPS/],
    nbSiteCookie: [/all cookies allowed/i, /first-party|isolation|restriction/i],
    nbSiteScripts: [null, /^off/i],
    nbSiteProfile: [/protections off/i, /^strict/i],
    nbSiteTab: [null, /^private/i]
  };
  for (const id in rules) {
    const el = document.getElementById(id); if (!el || !el.parentElement) continue;
    const t = el.textContent || "", [weak, good] = rules[id];
    el.parentElement.dataset.tone = /^(unknown|no website selected)$/i.test(t) ? "" :
      weak && weak.test(t) ? "weak" : good && good.test(t) ? "good" : "";
  }
}

function paintShields(){
  paintSitePrivacy(S); shxTone();'''

CSS = '''
/* ---------- Shields sheet layout (0.3.37) ---------- */
#shields .sheet{padding:8px 16px 22px}
#shields .shx-head{display:grid;grid-template-columns:auto minmax(0,1fr) auto;align-items:center;gap:12px;margin:6px 2px 14px}
#shields .shx-head .big{width:50px;height:50px;border-radius:15px}
#shields .shx-site{min-width:0}
#shields .shx-site b{display:block;font-size:1.08rem;font-weight:750;white-space:nowrap;overflow:hidden;text-overflow:ellipsis}
#shields .shx-site>span{display:block;margin-top:2px;color:var(--muted);font-size:.82rem;font-weight:600}
#shields .shx-count{text-align:center;min-width:64px;padding:7px 10px;border-radius:14px;background:var(--card);border:1px solid var(--line)}
#shields .shx-count .num{display:block;font-size:1.45rem;font-weight:800;line-height:1.05}
#shields .shx-count small{display:block;max-width:76px;margin-top:2px;color:var(--muted);font-size:.66rem;line-height:1.2}
#shields .shx-summary{margin:0 0 6px;padding:14px;border-radius:18px}
#shields .shx-summary h3{margin:0 0 10px;font-size:.98rem;font-weight:750}
#shields .shx-summary dl{grid-template-columns:repeat(2,minmax(0,1fr));gap:8px;font-size:inherit}
#shields .shx-summary dl>div{position:relative;display:flex;flex-direction:column;gap:3px;padding:10px 11px 10px 14px;border-radius:12px;overflow:hidden}
#shields .shx-summary dl>div::before{content:"";position:absolute;left:0;top:10px;bottom:10px;width:3px;border-radius:0 3px 3px 0;background:var(--line)}
#shields .shx-summary dl>div[data-tone="good"]::before{background:var(--ok)}
#shields .shx-summary dl>div[data-tone="weak"]::before{background:#f59e0b}
#shields .shx-summary dt{font-size:.7rem;font-weight:700;letter-spacing:.04em;text-transform:uppercase}
#shields .shx-summary dd{margin:0;font-size:.86rem;font-weight:700;line-height:1.3}
#shields .shx-summary dl>div[data-tone="weak"] dd{color:#d97706}
#shields .shx-summary p{margin:10px 2px 0;font-size:.74rem}
#shields .shx-label{margin:16px 4px 7px;font-size:.74rem;font-weight:800;letter-spacing:.05em;text-transform:uppercase;color:var(--muted)}
#shields .shx-card{margin-top:10px;border-radius:18px}
#shields .shx-label+.shx-card{margin-top:0}
#shields .shx-card>.row:first-child{border-top:0}
#shields .shx-card .row{padding:14px 16px;gap:14px}
#shields .shx-card .row b{font-size:.96rem}
#shields .shx-card .row small{margin-top:2px;font-size:.78rem}
#shields .shx-pills{display:grid;grid-template-columns:repeat(2,minmax(0,1fr));gap:8px;padding:0 14px 14px}
#shields .shx-pills .pill{width:100%;min-height:44px;padding:9px 10px;border-radius:12px;font-size:.82rem;line-height:1.25;white-space:normal;text-align:center;
  background:color-mix(in srgb,var(--red) 14%,transparent);color:var(--red)}
#shields .shx-pills .pill#pauseHere{background:var(--red);color:#fff}
#shields .shx-pills .pill:disabled{opacity:.45}
#shields .shx-pills .pill.ghost{grid-column:1/-1;background:transparent;color:var(--ink);border:1.5px solid var(--line)}
#shields .shx-pills .pill[hidden]{display:none}
#shields .shx-tools .more{padding:0 14px 6px!important}
#shields .shx-tools .more summary{padding:13px 2px}
#shields #trackerReport{margin-top:10px;border-radius:18px;padding:12px 16px;font-size:.8rem;line-height:1.45;color:var(--muted)}
#shields .note{margin:10px 6px}
#shields .list{margin-top:10px}
@media(max-width:340px){#shields .shx-summary dl,#shields .shx-pills{grid-template-columns:minmax(0,1fr)}#shields .shx-count{min-width:54px}}
'''


def tidy_shields(html):
    for old, new in [(OLD_HEAD, NEW_HEAD), (OLD_COUNT, NEW_COUNT), (OLD_PILLS, NEW_PILLS),
                     (OLD_LEVEL, NEW_LEVEL), (OLD_PAINT, NEW_PAINT)]:
        if html.count(old) != 1:
            raise ValueError("Shields sheet anchor changed: " + old[:70])
        html = html.replace(old, new, 1)
    if html.count("</style>") != 1:
        raise ValueError("Expected one style block")
    return html.replace("</style>", CSS + "</style>", 1)
