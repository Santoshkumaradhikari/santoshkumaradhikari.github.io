"""Brave-style Settings pages for the GeckoView preview (0.3.40).

Settings opens on a short home list: the account card, a search box, rows with icons grouped like
Brave's settings, and the Feature Centre. Each row opens one section as its own page with a Back
button. Signed in, the account card opens a Chrome-style Account page. The Clear browsing data
section becomes a Brave-style Delete browsing data page with a time range. YouTube gets four page
clean-up switches and a new Tabs page holds "Closing all tabs closes the browser".

Every section keeps its id, heading and controls, so the app code, the Feature Centre and the
tests keep working. Pages are hidden with the hidden attribute and opened by spOpen().
"""
import re

SVG = '<svg viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="1.9" stroke-linecap="round" stroke-linejoin="round" aria-hidden="true">{}</svg>'
ICONS = {
    "shields": '<path d="M12 3l7 3v5c0 5-3.2 8.6-7 10-3.8-1.4-7-5-7-10V6z"/><path d="M9 12l2 2 4-4"/>',
    "privacy": '<rect x="5" y="11" width="14" height="9" rx="2"/><path d="M8 11V8a4 4 0 018 0v3"/>',
    "brave": '<path d="M4 12h4l2-5 4 10 2-5h4"/>',
    "network": '<circle cx="12" cy="12" r="9"/><path d="M3 12h18M12 3c2.5 2.6 3.8 5.6 3.8 9S14.5 18.4 12 21c-2.5-2.6-3.8-5.6-3.8-9S9.5 5.6 12 3z"/>',
    "security": '<path d="M12 3l7 3v5c0 5-3.2 8.6-7 10-3.8-1.4-7-5-7-10V6z"/><path d="M12 8v5M12 16h.01"/>',
    "search": '<circle cx="11" cy="11" r="6.5"/><path d="M20 20l-4.2-4.2"/>',
    "appearance": '<path d="M12 3a9 9 0 100 18c1.1 0 1.6-.9 1.2-1.8-.5-1-.1-2.2 1.1-2.2H17a4 4 0 004-4c0-5.5-4-10-9-10z"/><circle cx="7.5" cy="11" r="1"/><circle cx="10" cy="7" r="1"/><circle cx="15" cy="7.5" r="1"/>',
    "tabs": '<rect x="3" y="7" width="14" height="13" rx="2"/><path d="M7 4h12a2 2 0 012 2v10"/>',
    "youtube": '<rect x="3" y="6" width="18" height="12" rx="3"/><path d="M10.5 9.5l4 2.5-4 2.5z"/>',
    "video": '<rect x="3" y="5" width="18" height="14" rx="2"/><path d="M3 9h18M3 15h18M8 5v14M16 5v14"/>',
    "battery": '<rect x="3" y="8" width="16" height="9" rx="2"/><path d="M21 11v3M8 10.5l-1.5 2.5h3L8 15.5"/>',
    "data": '<path d="M4 7h16M9 7V4h6v3M6 7l1 13h10l1-13M10 11v6M14 11v6"/>',
    "about": '<circle cx="12" cy="12" r="9"/><path d="M12 11v5M12 8h.01"/>',
}

# (group label, [(page id, title, caption, keywords)])
HOME = [
    ("Protection", [
        ("shields", "Shields & ad blocking", "Blocking level, filter lists and counts", "ads trackers filters lists level"),
        ("privacy", "Privacy & local data", "Fingerprinting, cookies, history and DNS", "fingerprint cookies history strict dns tor"),
        ("brave", "Brave-style protections", "AMP, tracking links, forget me, social media", "amp redirect debounce forget social facebook webrtc"),
        ("network", "Network privacy", "Private DNS and connection details", "dns vpn network"),
        ("security", "Security & permissions", "HTTPS, safe browsing, camera and location", "https ssl safe browsing camera microphone location permission"),
    ]),
    ("Browsing", [
        ("search", "Search engine", "Choose who answers your searches", "duckduckgo google brave startpage"),
        ("appearance", "Appearance", "Address bar, text size and dark pages", "theme dark text size zoom toolbar bottom"),
        ("tabs", "Tabs", "What happens when you close your tabs", "tabs close exit restore"),
    ]),
    ("Media", [
        ("youtube", "YouTube", "Ads, Shorts, recommendations and comments", "shorts ads sponsorblock recommended thumbnails comments"),
        ("video", "Video playback", "Fullscreen, gestures and picture-in-picture", "fullscreen pip gestures autoplay cast"),
    ]),
    ("Device & data", [
        ("battery", "Battery & data saver", "Tab sleeping and image loading", "battery data saver images sleep"),
        ("data", "Delete browsing data", "History, cookies, cache and site permissions", "clear delete history cookies cache wipe"),
    ]),
    ("About", [
        ("about", "About Nepal Browser", "Version, updates, credits and licences", "version update credits licence"),
    ]),
]
JUMP = {"shields", "privacy", "security", "network", "search", "appearance", "youtube", "video", "battery", "data", "about"}

CHEVRON = '<span class="sp-chev" aria-hidden="true"><svg viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2" stroke-linecap="round"><path d="M9 6l6 6-6 6"/></svg></span>'
BACK = ('<button type="button" class="sp-back" data-sp-back><svg viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2.2" '
        'stroke-linecap="round" aria-hidden="true"><path d="M15 18l-6-6 6-6"/></svg>Settings</button>\n')

TABS = '''    <h2 tabindex="-1" id="settings-tabs">Tabs</h2>
    <div class="card">
      <label class="row"><span class="tx"><b>Closing all tabs closes the browser</b><small>When you close your last tab, Nepal Browser goes to the background and opens a fresh tab next time, instead of staying on the start page.</small></span><span class="sw"><input type="checkbox" data-set="close_all_exits"><i></i></span></label>
    </div>
    <p class="sp-hint">Reopening tabs after a restart and recently closed tabs are in <button type="button" class="sp-link" data-sp="privacy">Privacy &amp; local data</button>. Letting background tabs sleep is in <button type="button" class="sp-link" data-sp="battery">Battery &amp; data saver</button>.</p>
'''

YT_MORE = '''    <h3 class="sp-sub">Clean up YouTube pages</h3>
    <div class="card">
      <label class="row"><span class="tx"><b>Hide YouTube Shorts</b><small>Removes Shorts shelves and Shorts videos from the home page, subscriptions and search on youtube.com.</small></span><span class="sw"><input type="checkbox" data-set="yt_hide_shorts"><i></i></span></label>
      <label class="row"><span class="tx"><b>Hide recommended videos</b><small>Hides the Up next suggestions under a video and the video cards at its end.</small></span><span class="sw"><input type="checkbox" data-set="yt_hide_recs"><i></i></span></label>
      <label class="row"><span class="tx"><b>Hide comments and distractions</b><small>Hides comments, live chat and the Shorts prompts on watch pages.</small></span><span class="sw"><input type="checkbox" data-set="yt_hide_comments"><i></i></span></label>
      <label class="row"><span class="tx"><b>Hide thumbnails</b><small>Shows video titles without preview pictures on youtube.com.</small></span><span class="sw"><input type="checkbox" data-set="yt_hide_thumbs"><i></i></span></label>
    </div>
    <p class="sp-hint">YouTube changes its pages often, so some items can still appear. These work in regular and private tabs.</p>
'''

DATA = '''    <h2 tabindex="-1" id="settings-data">Delete browsing data</h2>
    <div class="card dd">
      <div class="row dd-range"><span class="tx"><b>Time range</b><small>Applies to history. Cookies, cache and permissions are deleted for all time.</small></span>
        <select id="cRange" aria-label="Time range"><option value="1">Last hour</option><option value="24">Last 24 hours</option><option value="168">Last 7 days</option><option value="672">Last 4 weeks</option><option value="0" selected>All time</option></select></div>
      <label class="row dd-item"><span class="dd-ico">{clock}</span><span class="tx"><b>Browsing history</b><small id="cHistInfo">Pages you visited in regular tabs</small></span><input type="checkbox" id="cHist"></label>
      <label class="row dd-item"><span class="dd-ico">{cookie}</span><span class="tx"><b>Cookies and site data</b><small>Signs you out of most sites.</small></span><input type="checkbox" id="cCookies" checked></label>
      <label class="row dd-item"><span class="dd-ico">{image}</span><span class="tx"><b>Cached images and files</b><small>Some sites may load more slowly on your next visit.</small></span><input type="checkbox" id="cCache" checked></label>
      <label class="row dd-item"><span class="dd-ico">{perm}</span><span class="tx"><b>Site permissions</b><small>Camera, microphone, location and other choices you made for sites.</small></span><input type="checkbox" id="cPerms"></label>
      <div class="dd-foot"><button class="dd-go" id="clearBtn">Delete data</button></div>
    </div>
    <h3 class="sp-sub">More</h3>
    <div class="card"><div class="row" style="display:block">
      <b>Blocked counts</b><small>Set the ads and trackers counters on the start page back to zero.</small>
      <button class="pill ghost" id="resetStats" style="margin-top:8px">Reset blocked counts</button>
    </div>
    <div class="row" style="display:block"><b>Clear browsing data and close tabs</b><small>Closes all tabs and deletes cookies, sign-ins, site data, cache, saved form data, history, bookmarks and offline pages. Settings, site styles, quick links, local diagnostics and public downloads remain. This cannot be undone.</small>
      <button class="pill" id="burnBtn" style="margin-top:8px;background:#7f1d1d">🔥 Delete all browsing data</button></div>
    </div>
'''.replace("{clock}", SVG.format('<circle cx="12" cy="12" r="9"/><path d="M12 7v5l3 2"/>')) \
   .replace("{cookie}", SVG.format('<path d="M20.5 12.5A8.5 8.5 0 1111.5 3.5a3 3 0 004 4 3 3 0 005 5z"/><circle cx="9" cy="10" r=".8"/><circle cx="14" cy="15" r=".8"/><circle cx="9" cy="15.5" r=".8"/>')) \
   .replace("{image}", SVG.format('<rect x="3" y="5" width="18" height="14" rx="2"/><circle cx="9" cy="10" r="1.6"/><path d="M21 16l-5-5-8 8"/>')) \
   .replace("{perm}", SVG.format('<rect x="4" y="4" width="16" height="16" rx="3"/><circle cx="12" cy="12" r="3"/><path d="M12 4v3M12 17v3M4 12h3M17 12h3"/>'))

ACCOUNT_PAGE = '''<div class="sp-page" data-page="account" hidden>
''' + BACK + '''<div class="ap-hero"><span class="ap-photo" id="apPhoto" aria-hidden="true"></span><h2 tabindex="-1" id="apName" class="ap-name">Nepal Browser account</h2><small id="apEmail"></small><span class="ap-badge" id="apSession">Signed in</span></div>
<h3 class="sp-sub">In your Nepal Browser account</h3>
<div class="card ap-sync">
  <label class="row is-soon"><span class="tx"><b>History and tabs</b><small>Coming with encrypted sync</small></span><span class="sw"><input type="checkbox" disabled aria-label="History and tabs sync, not available yet"><i></i></span></label>
  <label class="row is-soon"><span class="tx"><b>Bookmarks</b><small>Coming with encrypted sync</small></span><span class="sw"><input type="checkbox" disabled aria-label="Bookmarks sync, not available yet"><i></i></span></label>
  <label class="row is-soon"><span class="tx"><b>Passwords</b><small>Coming with encrypted sync</small></span><span class="sw"><input type="checkbox" disabled aria-label="Passwords sync, not available yet"><i></i></span></label>
  <label class="row is-soon"><span class="tx"><b>Settings</b><small>Coming with encrypted sync</small></span><span class="sw"><input type="checkbox" disabled aria-label="Settings sync, not available yet"><i></i></span></label>
</div>
<p class="sp-hint">Sync is not on yet. It is being built with end-to-end encryption, so only your own devices can read what is synced. For now the account only confirms who you are, and nothing from your browsing leaves this phone.</p>
<h3 class="sp-sub">Control your data and account</h3>
<div class="card">
  <button type="button" class="row sp-rowbtn" data-ap="google"><span class="tx"><b>Manage your Google Account</b><small>Opens myaccount.google.com in this tab</small></span>''' + CHEVRON + '''</button>
  <button type="button" class="row sp-rowbtn" data-ap="privacy"><span class="tx"><b>Account privacy</b><small>What the account stores and how to delete it</small></span>''' + CHEVRON + '''</button>
  <button type="button" class="row sp-rowbtn" data-act="accountpilot"><span class="tx"><b>Account details</b><small>The sign-in screen with your session status</small></span>''' + CHEVRON + '''</button>
</div>
<button type="button" class="ap-signout" data-act="accountsignout">Sign out</button>
</div>
'''

JS = r'''<script>
/* ---------- Settings pages (0.3.40) ---------- */
(function(){
  const box = document.getElementById("settings");
  if (!box) return;
  const home = document.getElementById("spHome");
  let open = "";
  window.spOpen = function(page, keepScroll){
    const target = box.querySelector('.sp-page[data-page="' + page + '"]');
    if (!target) return false;
    box.querySelectorAll(".sp-page").forEach(p => { p.hidden = p !== target; });
    home.hidden = true; open = page; box.classList.add("sp-in");
    if (!keepScroll) box.scrollTop = 0;
    return true;
  };
  window.spHome = function(){
    const was = open;
    box.querySelectorAll(".sp-page").forEach(p => { p.hidden = true; });
    home.hidden = false; open = ""; box.classList.remove("sp-in");
    if (was) { const row = home.querySelector('[data-sp="' + was + '"]'); if (row) { row.scrollIntoView({block:"center"}); row.focus({preventScroll:true}); } else box.scrollTop = 0; }
    return !!was;
  };
  window.spPage = () => open;
  window.spBack = () => open ? (spHome(), true) : false;
  document.addEventListener("click", e => {
    if (!box.contains(e.target) && e.target.id !== "fc-top") return;
    if (e.target.closest("#fc-top")) { spHome(); return; }
    if (open && e.target.closest("#settings .top [data-close]")) { e.stopImmediatePropagation(); e.preventDefault(); spHome(); return; }
    if (e.target.closest("[data-sp-back]")) { spHome(); return; }
    const row = e.target.closest("[data-sp]");
    if (row) {
      e.stopImmediatePropagation();
      spOpen(row.dataset.sp);
      const h = box.querySelector('.sp-page[data-page="' + row.dataset.sp + '"] h2'); if (h) h.focus({preventScroll:true});
      box.scrollTop = 0;
      return;
    }
    const ap = e.target.closest("[data-ap]");
    if (ap) {
      const url = ap.dataset.ap === "google" ? "https://myaccount.google.com/" : "https://santoshkumaradhikari.com.np/browser/privacy.html#account";
      try { NB.go(url); } catch(err) {}
    }
  }, true);
  const show = UI.show;
  UI.show = function(m){ if (m === "settings") spHome(); return show.apply(this, arguments); };

  /* search the home list */
  const find = document.getElementById("spFind"), none = document.getElementById("spNone");
  find.addEventListener("input", () => {
    const q = find.value.trim().toLowerCase(); let any = false;
    home.querySelectorAll(".sp-group").forEach(g => {
      let shown = 0;
      g.querySelectorAll(".sp-row").forEach(r => { const hit = !q || (r.textContent + " " + (r.dataset.k || "")).toLowerCase().includes(q); r.hidden = !hit; if (hit) shown++; });
      g.hidden = !shown; if (shown) any = true;
    });
    none.hidden = any;
  });
  document.getElementById("spFindAll").addEventListener("click", () => {
    const fc = document.getElementById("fc-search"); if (!fc) return;
    fc.value = find.value; fc.dispatchEvent(new Event("input", {bubbles:true}));
    document.getElementById("fc-title").scrollIntoView({block:"start"}); fc.focus({preventScroll:true});
  });

  /* signed-in account page */
  window.spAccount = function(){
    const a = S.account && typeof S.account === "object" ? S.account : null;
    const card = document.querySelector("#accountPilotEntry button");
    if (card) {
      if (a) { card.removeAttribute("data-act"); card.dataset.sp = "account"; }
      else { card.setAttribute("data-act", "accountpilot"); delete card.dataset.sp; }
    }
    if (!a) { if (open === "account") spHome(); return; }
    const name = String(a.name || "Signed in"), email = String(a.email || "");
    const photo = document.getElementById("apPhoto"); photo.textContent = "";
    if (/^data:image\/(jpeg|png|webp);base64,[A-Za-z0-9+/=]+$/.test(a.photo || "")) {
      const img = document.createElement("img"); img.alt = ""; img.src = a.photo; photo.appendChild(img);
    } else photo.textContent = (name.trim()[0] || "N").toUpperCase();
    document.getElementById("apName").textContent = name;
    document.getElementById("apEmail").textContent = email;
    const m = Number(a.minutes) || 0;
    document.getElementById("apSession").textContent = m ? "Signed in · session ends in " + m + " min" : "Signed in";
  };

  /* Delete browsing data */
  const range = document.getElementById("cRange"), info = document.getElementById("cHistInfo");
  function histInfo(){
    let rows = [];
    try { rows = JSON.parse(NB.history() || "[]"); } catch(e) { rows = []; }
    if (!Array.isArray(rows)) rows = [];
    const hours = Number(range.value) || 0, from = hours ? Date.now() - hours * 3600000 : 0;
    const hosts = []; let n = 0;
    rows.forEach(r => { if (r && (!from || Number(r.t) >= from)) { n++; try { const h = new URL(r.url).hostname.replace(/^www\./, ""); if (h && !hosts.includes(h)) hosts.push(h); } catch(e) {} } });
    info.textContent = !n ? "Nothing in this time range" : "From " + hosts[0] + (hosts.length > 1 ? " + " + (hosts.length - 1) + (hosts.length === 2 ? " site" : " sites") : "") + " · " + n + (n === 1 ? " page" : " pages");
  }
  range.addEventListener("change", histInfo);
  window.spData = histInfo;
  document.getElementById("clearBtn").onclick = () => {
    const c = document.getElementById("cCookies").checked, k = document.getElementById("cCache").checked,
          h = document.getElementById("cHist").checked, p = document.getElementById("cPerms").checked;
    if (!c && !k && !h && !p) return;
    if (typeof NB.clearRange === "function") NB.clearRange(c, k, h, p, Number(range.value) || 0);
    else NB.clearData(c, k, h);
    setTimeout(histInfo, 300);
  };
})();
</script>
'''

CSS = '''
/* ---------- Settings pages (0.3.40) ---------- */
#settings .sp-search{display:flex;align-items:center;gap:10px;margin:0 0 6px;padding:0 6px 0 14px;border:1px solid var(--line);border-radius:999px;background:var(--card)}
#settings .sp-search svg{width:20px;height:20px;flex:none;color:var(--muted)}
#settings .sp-search input{flex:1;min-width:0;border:0;background:transparent;color:var(--ink);font:inherit;font-size:.95rem;padding:13px 0;outline:0}
#settings .sp-search:focus-within{border-color:var(--red)}
#settings .sp-label{margin:22px 6px 8px;font-size:.78rem;font-weight:800;letter-spacing:.04em;color:var(--muted)}
#settings .sp-list{display:flex;flex-direction:column;gap:2px;border-radius:20px;overflow:hidden}
#settings .sp-row{display:flex;align-items:center;gap:14px;width:100%;min-height:64px;padding:12px 14px;border:0;background:var(--card);color:var(--ink);font:inherit;text-align:left;cursor:pointer}
#settings .sp-row:focus-visible,#settings .sp-back:focus-visible,#settings .sp-rowbtn:focus-visible{outline:2px solid var(--red);outline-offset:-3px}
#settings .sp-ico{flex:none;display:grid;place-items:center;width:40px;height:40px;border-radius:12px;background:color-mix(in srgb,var(--red) 12%,transparent);color:var(--red)}
#settings .sp-ico svg{width:22px;height:22px}
#settings .sp-tx{flex:1;min-width:0}
#settings .sp-tx b{display:block;font-size:.98rem;font-weight:700}
#settings .sp-tx small{display:block;margin-top:2px;font-size:.8rem;line-height:1.35;color:var(--muted)}
#settings .sp-chev{flex:none;color:var(--muted)}
#settings .sp-chev svg{width:18px;height:18px;display:block}
#settings .sp-none{margin:14px 6px;color:var(--muted);font-size:.88rem}
#settings .sp-none button,#settings .sp-link{border:0;background:none;color:var(--red);font:inherit;font-weight:700;padding:0;cursor:pointer;text-decoration:underline}
#settings #spHome>.fc{margin-top:28px}
#settings .sp-back{display:inline-flex;align-items:center;gap:4px;margin:0 0 4px -6px;padding:8px 10px 8px 4px;border:0;border-radius:10px;background:none;color:var(--red);font:inherit;font-size:.9rem;font-weight:700;cursor:pointer}
#settings .sp-back svg{width:20px;height:20px}
#settings .sp-page>h2[id^="settings-"]{margin:4px 4px 14px;font-size:1.45rem;font-weight:800;letter-spacing:-.01em;text-transform:none;color:var(--ink)}
#settings .sp-page>h2[id^="settings-"]::before{display:none}
#settings .sp-page h2[id^="settings-"]~h2[id^="settings-"]{margin-top:26px;font-size:1.1rem}
#settings .sp-sub{margin:24px 6px 8px;font-size:.78rem;font-weight:800;letter-spacing:.04em;text-transform:uppercase;color:var(--muted)}
#settings .sp-hint{margin:10px 6px 0;font-size:.82rem;line-height:1.5;color:var(--muted)}
#settings .ap-hero{display:flex;flex-direction:column;align-items:center;text-align:center;gap:4px;padding:8px 0 6px}
#settings .ap-photo{display:grid;place-items:center;width:96px;height:96px;border-radius:50%;overflow:hidden;background:linear-gradient(135deg,#c8102e,#8a0a1f);color:#fff;font-size:2.6rem;font-weight:800;margin-bottom:8px}
#settings .ap-photo img{width:100%;height:100%;object-fit:cover;display:block}
#settings .ap-name{margin:0;font-size:1.3rem;font-weight:750;text-transform:none;letter-spacing:0;color:var(--ink);overflow-wrap:anywhere}
#settings .ap-hero small{color:var(--muted);font-size:.9rem;overflow-wrap:anywhere}
#settings .ap-badge{margin-top:8px;padding:5px 12px;border-radius:999px;background:color-mix(in srgb,#22c55e 16%,transparent);color:var(--ok);font-size:.78rem;font-weight:700}
#settings .is-soon{opacity:.62}
#settings .sp-rowbtn{display:flex;align-items:center;gap:10px;width:100%;border:0;background:transparent;color:var(--ink);font:inherit;text-align:left;cursor:pointer}
#settings .ap-signout{display:block;margin:26px auto 8px;padding:12px 28px;border:0;border-radius:999px;background:none;color:var(--red);font:inherit;font-size:1rem;font-weight:750;cursor:pointer}
#settings .dd-range{display:flex;align-items:center;gap:12px}
#settings .dd-range select{flex:none;max-width:46%;padding:9px 10px;border-radius:12px;border:1px solid var(--line);background:var(--bg);color:var(--ink);font:inherit;font-size:.88rem}
#settings .dd-item{display:flex;align-items:center;gap:14px;cursor:pointer}
#settings .dd-ico{flex:none;display:grid;place-items:center;width:36px;height:36px;color:var(--ink)}
#settings .dd-ico svg{width:24px;height:24px}
#settings .dd-item input{flex:none;width:22px;height:22px;accent-color:var(--red)}
#settings .dd-foot{display:flex;justify-content:flex-end;padding:12px 14px 14px}
#settings .dd-go{padding:12px 24px;border:0;border-radius:999px;background:var(--red);color:#fff;font:inherit;font-weight:750;cursor:pointer}
@media(max-width:340px){#settings .sp-ico{width:34px;height:34px}#settings .dd-range{flex-wrap:wrap}#settings .dd-range select{max-width:none;width:100%}}
'''


def _cut(body, start, end, after=0):
    i = body.find(start, after)
    j = body.find(end, i + len(start)) if i >= 0 else -1
    if i < 0 or j < 0:
        raise ValueError("Settings pages anchor missing: " + start[:60])
    return body[i:j], body[:i] + body[j:]


def settings_pages(html):
    head = '<section class="view solid" id="settings">'
    if html.count(head) != 1:
        raise ValueError("Settings page anchors changed")
    sec = html.index(head)
    wrap = '  <div class="wrap">\n'
    b0 = html.index(wrap, sec) + len(wrap)
    b1 = html.index('\n  </div>\n</section>', b0)
    body = html[b0:b1]

    account, body = _cut(body, '<div id="accountPilotEntry"', '<div class="set-index">')
    chips, body = _cut(body, '<div class="set-index">', '<div class="set-group"')
    if chips.count('data-settings-jump="settings-') != 11:
        raise ValueError("Settings shortcuts changed")
    body = re.sub(r'<div class="set-group" role="presentation">.*?</div>\n', "", body)
    dash, body = _cut(body, '<div class="privacy-dashboard">', '    <h2 tabindex="-1" id="settings-')
    fc, body = _cut(body, '<div role="region" class="fc" id="feature-centre"', '    <h2 tabindex="-1" id="settings-about"')

    parts = re.split(r'(?=    <h2 tabindex="-1" id="settings-)', body)
    sections = {}
    for part in parts:
        if not part.strip():
            continue
        m = re.match(r'    <h2 tabindex="-1" id="settings-([a-z]+)"', part)
        if not m or m.group(1) in sections:
            raise ValueError("Unexpected settings section layout")
        sections[m.group(1)] = part if part.endswith("\n") else part + "\n"
    if set(sections) != JUMP | {"brave"}:
        raise ValueError("Settings sections changed")

    old = sections["data"]
    for needed in ('id="cCookies"', 'id="cCache"', 'id="cHist"', 'id="clearBtn"', 'id="resetStats"', 'id="burnBtn"'):
        if old.count(needed) != 1:
            raise ValueError("Clear data controls changed")
    sections["data"] = DATA
    sections["youtube"] = sections["youtube"] + YT_MORE
    sections["tabs"] = TABS
    sections["privacy"] = dash + sections["privacy"]

    rows = []
    for label, items in HOME:
        rows.append(f'<div class="sp-group"><p class="sp-label">{label}</p><nav class="sp-list" aria-label="{label}">')
        for pid, title, caption, words in items:
            jump = f' data-settings-jump="settings-{pid}"' if pid in JUMP else ""
            rows.append(f'<button type="button" class="sp-row" data-sp="{pid}"{jump} data-k="{words}"><span class="sp-ico">{SVG.format(ICONS[pid])}</span>'
                        f'<span class="sp-tx"><b>{title}</b><small>{caption}</small></span>{CHEVRON}</button>')
        rows.append('</nav></div>\n')
    search = ('<label class="sp-search"><svg viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2" stroke-linecap="round" aria-hidden="true">'
              '<circle cx="11" cy="11" r="6.5"/><path d="M20 20l-4.2-4.2"/></svg><input id="spFind" type="search" autocomplete="off" maxlength="80" '
              'placeholder="Search settings" aria-label="Search settings"></label>\n'
              '<p class="sp-none" id="spNone" hidden>No settings page matches. <button type="button" id="spFindAll">Search every feature</button></p>\n')
    out = ['<div id="spHome">\n', account, search, "".join(rows), fc, '</div>\n', ACCOUNT_PAGE]
    order = ["shields", "privacy", "brave", "network", "security", "search", "appearance", "tabs", "youtube", "video", "battery", "data", "about"]
    for pid in order:
        out.append(f'<div class="sp-page" data-page="{pid}" hidden>\n{BACK}{sections[pid].rstrip()}\n</div>\n')
    html = html[:b0] + "".join(out).rstrip("\n") + html[b1:]

    # The Feature Centre opens the page that holds a result before focusing it.
    hook = 'if (outer.tagName === "DETAILS") outer.open = true;'
    if html.count(hook) < 1:
        raise ValueError("Feature Centre reveal changed")
    html = html.replace(hook, hook + ' if (outer.classList && outer.classList.contains("sp-page") && window.spOpen) spOpen(outer.dataset.page, true);')
    paint = '\n  paintAccount();'
    if html.count(paint) != 1:
        raise ValueError("Account paint hook changed")
    html = html.replace(paint, paint + '\n  if (window.spAccount) spAccount();\n  if (window.spData) spData();', 1)
    if html.count("</style>") != 1 or html.count("</body>") != 1:
        raise ValueError("Expected one style block and one body")
    html = html.replace("</style>", CSS + "</style>", 1)
    return html.replace("</body>", JS + "</body>", 1)
