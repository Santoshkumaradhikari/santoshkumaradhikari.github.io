"""Organise Gecko's existing Shields/UI controls without changing native policy."""
from html import escape
import re
import json

# The numbers are native level IDs; do not reorder or change them.
LEVELS = [
    ("Off", "Troubleshooting", "No Shields filtering. Independent HTTPS, safe browsing and cookie settings still apply.", "Best compatibility; no Shields ad/tracker protection."),
    ("Standard", "Recommended for everyday use", "Known third-party ad and tracker domains and selected ad paths; Gecko's standard tracking protection.", "Low breakage risk. Some ads and trackers remain."),
    ("Aggressive", "Stronger everyday privacy", "Standard plus known first-party tracker subdomains, ad-box hiding, cookie notice hiding and Gecko strict tracking protection.", "Some embedded widgets, consent flows or sign-in pages may fail."),
    ("Maximum", "16 optional list sources", "Adds sixteen filter sources, including Brave’s default set (uBlock Origin and Brave lists), runs their page-fixing scriptlets and collapses some empty YouTube ad cards.", "More downloads, processing and possible site breakage."),
    ("Extreme", "24 optional list sources", "Adds eight AdGuard sources, third-party ad host checks and extra ad-only Search containers.", "Higher risk of broken widgets, login or playback."),
    ("Extreme+", "28 optional list sources", "Adds four filter sources, more hostname checks and extra feed and companion ad-only containers.", "Higher false positives. URLhaus is not a guarantee against malware."),
    ("Pro Max", "34 optional list sources", "Adds Brave regional and alias rules, selected Ghostery tracker rules and three manually selected AdGuard language lists.", "Highest breakage and resource risk; no live CNAME lookup, no anonymity."),
]

def level_chooser(id):
    groups = [("Compatibility &amp; daily use", (0,1,2)), ("Extended filtering", (3,4)), ("Advanced filtering", (5,6))]
    parts = []
    if id == "lv2":
        parts.append('<p class="note">Selecting Maximum or higher can download filter lists from external providers, which receive your IP address. Download status is shown in the library below.</p>')
    for group, ids in groups:
        rows = []
        for i in ids:
            name, subtitle, _, _ = LEVELS[i]
            rows.append(f'<button type="button" data-level="{i}" aria-pressed="false"><span class="level-index">{i}</span><span class="level-label"><b>{escape(name)}</b><small>{escape(subtitle)}</small></span><span aria-hidden="true" class="level-check"></span></button>')
        parts.append(f'<div class="level-group"><h3>{group}</h3><div class="level-choices">' + ''.join(rows) + '</div></div>')
    return f'<div class="level-stack" id="{id}" role="group" aria-label="Global Shields level">' + ''.join(parts) + '</div>'

def organise_privacy(html):
    style = """
/* Shields categories, native level IDs remain unchanged */
.level-stack{padding:0 14px 14px}
.level-group h3,.privacy-subtitle{color:var(--muted);font-size:.75rem;letter-spacing:.045em;text-transform:uppercase;margin:16px 0 7px;font-weight:750}
.level-choices{display:grid;gap:6px}
.level-choices button{display:flex;align-items:center;gap:11px;text-align:left;min-height:58px;width:100%;padding:10px 13px;background:var(--bg);border:1px solid var(--line);border-radius:13px}
.level-choices button[aria-pressed=true]{border:2px solid var(--red);padding:9px 12px;background:rgba(200,16,46,.075)}
.level-index{display:grid;place-items:center;flex:none;width:30px;height:30px;border-radius:9px;background:var(--line);font-weight:800;color:var(--ink)}
.level-label{min-width:0;flex:1}.level-label b{display:block;font-size:1rem}.level-label small{display:block;color:var(--muted);font-size:.79rem;line-height:1.35}
.level-check{width:20px;height:20px;border:1.5px solid var(--muted);border-radius:50%;flex:none}
.level-choices button[aria-pressed=true] .level-check{border:6px solid var(--red)}
.level-choices button:focus-visible,.privacy-detail summary:focus-visible,.filter-group summary:focus-visible{outline:2px solid var(--red);outline-offset:-3px}
.level-current{margin:14px;padding:14px;border:1px solid var(--line);border-radius:14px;background:var(--bg)}
.level-current b{font-size:1.02rem;display:block}.level-current p{margin:6px 0;font-size:.87rem}.level-current small{display:block;color:var(--muted);font-size:.8rem}
.privacy-detail,.filter-group{border-top:1px solid var(--line)}
.privacy-detail summary,.filter-group summary{cursor:pointer;padding:14px;min-height:48px;color:var(--ink);font-weight:700}
.privacy-detail .detail-copy{padding:0 14px 14px;font-size:.85rem;line-height:1.55}
.privacy-detail .detail-copy dl{margin:0}.privacy-detail .detail-copy dt{font-weight:750;margin-top:10px}.privacy-detail .detail-copy dd{margin:3px 0 10px;color:var(--muted)}
.privacy-category{padding:12px 14px 6px;color:var(--muted);font-size:.74rem;font-weight:800;text-transform:uppercase;letter-spacing:.05em;border-top:1px solid var(--line)}
.privacy-category:first-child{border-top:0}
.filter-group summary small{display:block;color:var(--muted);font-weight:500;font-size:.78rem;padding-left:14px}
#lists .row{align-items:flex-start}#lists .tx{overflow-wrap:anywhere}#lists .pill{min-height:42px}
@media(max-width:350px){#lists .row{flex-wrap:wrap}#lists .row>span:last-child{flex-direction:row!important;flex-wrap:wrap}}
"""
    html = html.replace('/* ---------- pages ---------- */', style+'\n/* ---------- pages ---------- */',1)
    for id in ("lv1","lv2"):
        pattern = r'<div class="lv" id="'+id+r'">.*?</div>'
        html, count = re.subn(pattern, lambda _:level_chooser(id), html, count=1, flags=re.S)
        assert count == 1, id
    details = ''.join(f'<dt>{i} · {escape(name)}</dt><dd>{escape(description)} {escape(risk)}</dd>' for i,(name,sub,description,risk) in enumerate(LEVELS))
    html = re.sub(r'<div class="row" style="padding-bottom:0"><span class="tx"><b>Shields level</b>.*?<div class="row" id="maxNote".*?</div>',
        '<div class="level-current" id="levelCurrent" aria-live="polite"><b id="levelTitle">Global Shields level</b><p id="levelDescription"></p><small id="levelRisk"></small></div>',html,count=1,flags=re.S)
    chooser_end = level_chooser("lv2")
    assert chooser_end in html
    details_html = ('<details class="privacy-detail"><summary>Compare all seven levels</summary><div class="detail-copy"><dl>'+details+'</dl>'
        '<p>Maximum and higher refresh eligible missing or week-old lists on unmetered startup. Removing a list pauses its automatic refresh until you download it again. Downloaded base domains may still be used at lower levels. Counts describe available sources, not successful downloads or percentage of ads blocked.</p></div></details>'
        '<details class="privacy-detail"><summary>What Shields cannot protect</summary><div class="detail-copy">Shields does not hide your IP address or location from websites, stop your logged-in accounts identifying you, make your device anonymous, or guarantee that all ads, fingerprints, malware or in-stream video ads will be blocked. Unsupported rule types are skipped. Site exceptions and paused Shields reduce filtering. Network privacy, cookies, HTTPS, history and permissions have separate controls.</div></details>')
    html = html.replace(chooser_end, chooser_end+details_html, 1)
    # Group existing controls while preserving every bridge key and ID.
    def category(key, title):
        nonlocal html
        pat=r'(<label class="row"[^>]*>[^\n]*?data-set="'+key+r'"[^\n]*?</label>)'
        html,n=re.subn(pat,lambda m:'<div class="privacy-category">'+title+'</div>\n      '+m.group(1),html,count=1)
        assert n == 1,key
    category("cosmetic","Page appearance &amp; interruptions")
    category("strict_windows","Advanced window protection")
    category("strip_tracking","Tracking &amp; identity signals")
    category("save_history","On-device history &amp; sessions")
    category("js","Advanced page behaviour")
    # Separate connection safety from the tracking settings.
    pat=r'(?m)^      <label class="row">[^\n]+data-set="https_first"[^\n]+</label>\n'
    match=re.search(pat,html);assert match
    row=match.group()
    html=html.replace(row,'',1)
    security='<h2 tabindex="-1" id="settings-security">Security</h2>\n    <div class="card">\n'
    assert security in html
    html=html.replace(security,security+'      <div class="privacy-category">Connection &amp; threat protection</div>\n'+row,1)
    html=html.replace('<b>Block lists</b><small id="listInfo"></small>','<b>Filter list library</b><small id="listInfo"></small>',1)
    html=html.replace('Stops other companies\' cookies following you from site to site (Gecko Total Cookie Protection).','Partitions cross-site cookies using Gecko Total Cookie Protection. Does not stop first-party accounts recognising you.',1)
    html=html.replace('Sends the Global Privacy Control and Do Not Track signals.','Sends the Global Privacy Control preference. Sites may not comply; this is not a technical block.',1)
    html=html.replace('Your internet provider can see every site name you look up. Turn on Private DNS so these look-ups are encrypted:', 'Private DNS encrypts supported DNS lookups, not all traffic. The resolver receives your lookups, and networks may still infer destinations:',1)
    html=html.replace('Nepal Browser then goes through it automatically.','Include Nepal Browser in the VPN configuration, and verify that traffic is routed through it. VPN providers can see connection metadata; signed-in sites still know you.',1)
    html=html.replace('id="settings-network">Hide more from your internet provider','id="settings-network">Network privacy',1)
    html=html.replace('id="settings-privacy">Privacy and security','id="settings-privacy">Privacy &amp; local data',1)
    # Keep the active level summary synchronised with all existing selectors.
    old = 'function paintLevels(){ document.querySelectorAll("[data-level]").forEach(b => b.setAttribute("aria-pressed", +b.dataset.level === S.level ? "true" : "false")); }'
    assert old in html
    new = "const LEVEL_DETAILS = " + json.dumps(LEVELS, ensure_ascii=False) + ";\n" + """
function paintLevels(){
  document.querySelectorAll("[data-level]").forEach(b => b.setAttribute("aria-pressed", +b.dataset.level === S.level ? "true" : "false"));
  const level = LEVEL_DETAILS[S.level];
  if ($("levelTitle")) {
    $("levelTitle").textContent = level ? S.level + " · " + level[0] : "Global Shields level unavailable";
    $("levelDescription").textContent = level ? level[2] : "Reopen settings to refresh.";
    $("levelRisk").textContent = level ? level[3] : "";
  }
}
"""
    html=html.replace(old,new,1)
    # Group filter sources by activation tier, and by functional purpose within each tier.
    old_start='  $("lists").innerHTML = L.items.map(l => `'
    assert old_start in html
    start=html.index(old_start)
    end=html.index('  $("ver").textContent',start)
    old=html[start:end]
    assert old.rstrip().endswith('.join("");')
    row=old.replace('  $("lists").innerHTML = L.items.map(l => ', '  const renderList = l => ',1).rstrip()
    row=row[:-len(').join("");')]+';'
    row=row.replace('data-dl="${l.id}"','data-dl="${esc(l.id)}"').replace('data-rm="${l.id}"','data-rm="${esc(l.id)}"')
    grouped = """
  const LIST_GROUPS = [
    ["Maximum · general filters", "10 sources", [
      ["Ads and regional coverage", ["easylist","adguard","adguardmobile","indian","adaway","anudeep"]],
      ["Tracking and broad domain protection", ["easyprivacy","hagezi","steven","oisd"]]]],
    ["Extreme · extended filters", "8 additional sources", [
      ["Tracking and social media", ["agdns","agtrack","agsocial"]],
      ["Cookie notices and interruptions", ["agcookies","agpopups","agappbanners","agother","agwidgets"]]]],
    ["Extreme+ · specialist filters", "10 additional sources", [
      ["Ads, tracking and annoyances", ["ubo","uboprivacy","uboannoy","plowe","bravefp"]],
      ["Threat lists", ["ubobadware","urlhaus"]],
      ["Compatibility and corrections", ["uboquick","ubounbreak","braveunbreak"]]]],
    ["Pro Max · advanced filters", "6 additional sources, 3 manual", [
      ["Regional ads and known tracker aliases", ["braveregional","bravecname"]],
      ["Selected third-party trackers", ["trackerdb"]],
      ["French, German and Spanish ads (download only if needed)", ["ag_fr","ag_de","ag_es"]]]]
  ];
  const library = $("lists");
  const open = new Set(Array.from(library.querySelectorAll("details[open]"), el => el.dataset.filterTier));
  const items = Array.isArray(L.items) ? L.items : [];
  const handled = new Set();
  let output = LIST_GROUPS.map(([title, desc, categories], i) => {
    let count=0, downloaded=0;
    const body = categories.map(([category, ids]) => {
      const found = ids.map(id => items.find(l => l.id === id)).filter(Boolean);
      if (!found.length) return "";
      found.forEach(l => {handled.add(l.id); count++; if(l.has) downloaded++;});
      return '<div class="privacy-category">'+esc(category)+'</div>'+found.map(renderList).join("");
    }).join("");
    if (!count) return "";
    return '<details class="filter-group" data-filter-tier="'+i+'"'+(open.has(String(i))?' open':'')+'><summary>'+esc(title)+'<small>'+esc(desc)+' · '+downloaded+'/'+count+' downloaded</small></summary>'+body+'</details>';
  }).join("");
  const other = items.filter(l => !handled.has(l.id));
  if (other.length) output += '<details class="filter-group" data-filter-tier="other"'+(open.has("other")?' open':'')+'><summary>Other filter sources</summary>'+other.map(renderList).join("")+'</details>';
  library.innerHTML=output || '<p class="note">Filter list status is unavailable. Reopen settings to refresh.</p>';
"""
    html=html[:start]+row+"\n"+grouped+html[end:]
    return html
