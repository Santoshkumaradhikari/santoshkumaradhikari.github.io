"""GeckoView preview 0.3.42 panel: the rest of the Brave Shields audit and encrypted sync.

 - Shields modes are named Disabled, Standard, Aggressive, Maximum and Lockdown; Extreme and Extreme+ stay
   available under "Expert filter depth".
 - Shields page: switches for site-scoped fingerprint randomisation (normal and strict) and CNAME uncloaking, and the
   CNAME counters next to the Nepal Shield engine row.
 - Filter list library: each list shows its rule count, SHA-256 fingerprint and whether an update was refused.
 - Account page: end-to-end encrypted sync (bookmarks and quick links, settings, history) replaces the
   "Coming with encrypted sync" placeholders.
 - Lab: the experimental build says so at the top of Settings.
"""
import re

BTN = ('<button type="button" data-level="{n}" aria-pressed="false"><span class="level-index">{i}</span>'
       '<span class="level-label"><b>{name}</b><small>{small}</small></span><span aria-hidden="true" class="level-check"></span></button>')


def _b(n, i, name, small):
    return BTN.format(n=n, i=i, name=name, small=small)


LEVELS = ('<div class="level-group"><h3>Everyday</h3><div class="level-choices">'
          + _b(0, "D", "Disabled", "No filtering · for troubleshooting")
          + _b(1, "S", "Standard", "Recommended for everyday use")
          + _b(2, "A", "Aggressive", "Stronger everyday privacy")
          + '</div></div><div class="level-group"><h3>Strongest protection</h3><div class="level-choices">'
          + _b(3, "M", "Maximum", "Brave’s default lists · Nepal Shield engine")
          + _b(6, "L", "Lockdown", "Every list · strict fingerprint randomisation")
          + '</div></div><details class="more level-expert"><summary>Expert filter depth · Extreme and Extreme+</summary>'
          + '<div class="level-group"><div class="level-choices">'
          + _b(4, "E", "Extreme", "24 optional list sources")
          + _b(5, "E+", "Extreme+", "28 optional list sources")
          + '</div></div></details>')

LEVEL_END = ('Pro Max</b><small>34 optional list sources</small></span><span aria-hidden="true" class="level-check"></span></button>'
             '</div></div>')

COMPARE_OLD = '<summary>Compare all seven levels</summary>'
COMPARE_NEW = '<summary>Compare the modes</summary>'
DT = [('<dt>0 · Off</dt>', '<dt>Disabled</dt>'), ('<dt>1 · Standard</dt>', '<dt>Standard</dt>'), ('<dt>2 · Aggressive</dt>', '<dt>Aggressive</dt>'),
      ('<dt>3 · Maximum</dt>', '<dt>Maximum</dt>'), ('<dt>4 · Extreme</dt>', '<dt>Extreme (expert)</dt>'),
      ('<dt>5 · Extreme+</dt>', '<dt>Extreme+ (expert)</dt>'), ('<dt>6 · Pro Max</dt>', '<dt>Lockdown</dt>')]

LVNAME_OLD = 'const LVNAME = ["Off", "Standard", "Aggressive", "Maximum", "Extreme", "Extreme+", "Pro Max"];'
LVNAME_NEW = 'const LVNAME = ["Disabled", "Standard", "Aggressive", "Maximum", "Extreme", "Extreme+", "Lockdown"];'

SW = ('<label class="row"><span class="tx"><b>{b}</b><small>{s}</small></span>'
      '<span class="sw"><input type="checkbox" data-set="{k}"><i></i></span></label>')
SHIELD_ROWS_AFTER = '<small id="nsInfo">Used at Maximum and higher.</small></span></div>'
SHIELD_ROWS = ('\n      <div class="row" style="display:block"><b>Fingerprinting</b><small id="fpInfo">Site-scoped randomisation, as in Brave.</small></div>'
               + SW.format(k="fp_farble", b="Randomise fingerprints per site",
                           s="Canvas, WebGL and audio readings and the number of processor cores differ slightly for every site and stay the same within a site for this session, so sites cannot match you by them. Off when Fingerprint protection (Gecko) or Adblock-only mode is on.")
               + SW.format(k="fp_farble_strict", b="Strict randomisation",
                           s="Also hides the graphics chip’s name and reports two processor cores. Always on in Lockdown. May change how some games and maps look.")
               + '\n      <div class="row" style="display:block"><b>CNAME uncloaking</b><small id="cnInfo">Finds trackers hiding behind a site’s own subdomain.</small></div>'
               + SW.format(k="cname_uncloak", b="Uncloak first-party trackers",
                           s="Looks up the real name behind a site’s own subdomains (as Brave does) and blocks it when a list names it. Aggressive and higher, Android 10 and newer. Skipped when Secure DNS or Tor is on, so no name is sent anywhere it would not go anyway."))

PAINT_ENGINE_OLD = '  })(L.engine);'
PAINT_ENGINE_NEW = r'''  })(L.engine);
  (function paintAudit(){
    const fp = $("fpInfo"), cn = $("cnInfo"), s = S.set || {};
    if (fp) fp.textContent = S.level === 0 ? "Off while Shields are disabled." : s.fingerprint_guard ? "Gecko fingerprint protection is on, so randomisation steps aside." :
      s.adblock_only ? "Off in Adblock-only mode." : s.fp_farble === false ? "Off." : (S.level >= 6 || s.fp_farble_strict ? "On · strict" : "On") + " · a new random key each time the app starts.";
    const c = S.cname || {};
    if (cn) cn.textContent = c.supported === false ? "Needs Android 10 or newer." : s.cname_uncloak === false ? "Off." :
      `On at Aggressive and higher · ${fmt(c.lookups || 0)} names looked up, ${fmt(c.uncloaked || 0)} aliases found, ${fmt(c.blocked || 0)} hidden trackers blocked since start.`;
  })();'''

LIST_OLD = '${l.has ? ` <span class="ok">Downloaded · ${fmt(l.size)} host or URL entries, ${new Date(l.at).toLocaleDateString()}</span>` : ""}'
LIST_NEW = ('${l.has ? ` <span class="ok">Downloaded · ${fmt(l.size)} host or URL entries, ${new Date(l.at).toLocaleDateString()}</span>` : ""}'
            '${l.has && l.sha ? ` · ${fmt(l.rulesN || 0)} rules · SHA-256 <code title="${esc(l.sha)}">${esc(String(l.sha).slice(0, 12))}…</code>` : ""}'
            '${l.guard ? ` · <b>${esc(l.guard)}</b>` : ""}')

SYNC_OLD_START = '<div class="card ap-sync">'
SYNC_OLD_END = 'and nothing from your browsing leaves this phone.</p>'
SYNC_NEW = '''<div class="card ap-sync" id="apSync">
  <div class="row" style="display:block"><b id="apSyncTitle">Sync is off</b><small id="apSyncSub">Keep bookmarks, settings and history the same on your phones, end-to-end encrypted.</small></div>
  <label class="row"><span class="tx"><b>Bookmarks and quick links</b><small>Added, renamed and deleted ones</small></span><span class="sw"><input type="checkbox" data-sync="bm" aria-label="Sync bookmarks and quick links"><i></i></span></label>
  <label class="row"><span class="tx"><b>Settings</b><small>Shields mode, search engine and privacy and video switches. Device settings such as camera or screen stay on each phone.</small></span><span class="sw"><input type="checkbox" data-sync="set" aria-label="Sync settings"><i></i></span></label>
  <label class="row"><span class="tx"><b>History</b><small>The 1,000 most recent pages from regular tabs. Off unless you turn it on; private tabs are never synced.</small></span><span class="sw"><input type="checkbox" data-sync="hist" aria-label="Sync history"><i></i></span></label>
  <div class="row is-soon"><span class="tx"><b>Passwords</b><small>Nepal Browser does not save passwords, so there are none to sync.</small></span></div>
</div>
<div class="ap-sync-actions" id="apSyncOff">
  <button type="button" class="dd-go" data-sync-act="start">Start sync on this phone</button>
  <button type="button" class="pill ghost" data-sync-act="showjoin">I have a sync code</button>
  <div id="apSyncJoin" hidden><label for="apSyncCodeIn" class="privacy-status">Sync code from your other phone</label>
    <input id="apSyncCodeIn" class="ap-code-in" autocomplete="off" autocapitalize="characters" spellcheck="false" placeholder="ABCD-EFGH-…">
    <button type="button" class="dd-go" data-sync-act="join">Join sync</button></div>
</div>
<div class="ap-sync-actions" id="apSyncOn" hidden>
  <button type="button" class="dd-go" data-sync-act="now">Sync now</button>
  <button type="button" class="pill ghost" data-sync-act="code">Show sync code</button>
  <div id="apSyncCode" class="ap-code" hidden></div>
  <button type="button" class="pill ghost" data-sync-act="off">Turn off sync on this phone</button>
  <button type="button" class="pill" style="background:#7f1d1d" data-sync-act="delete">Delete synced data from the server</button>
</div>
<p class="sp-hint" id="apSyncHint">End-to-end encrypted: this phone makes a 256-bit key and seals everything with AES-256-GCM before it leaves. The server (Supabase) keeps only the sealed data and when it changed; nobody without your sync code, including Nepal Browser, can read it. Anyone with the code and your Google account could, so keep it private. To add a phone, sign in there with the same Google account and enter the code.</p>'''

SYNC_CSS = '''<style>
.ap-sync-actions{display:flex;flex-direction:column;gap:8px;margin:10px 0}
.ap-code{font:600 15px/1.6 ui-monospace,monospace;letter-spacing:.04em;word-break:break-word;padding:12px;border-radius:12px;background:rgba(127,127,127,.14)}
.ap-code-in{width:100%;box-sizing:border-box;font:600 15px ui-monospace,monospace;padding:12px;border-radius:12px;border:1px solid rgba(127,127,127,.4);background:transparent;color:inherit;margin:6px 0}
.level-expert summary{padding:10px 4px;font-weight:600}
.lab-note{margin:0 0 10px;padding:10px 12px;border-radius:12px;background:rgba(245,158,11,.16);font-size:13px}
</style>'''

SYNC_JS = r'''<script>
/* ---------- Encrypted sync (0.3.42) ---------- */
(function(){
  const $s = id => document.getElementById(id);
  function ago(t){ if (!t) return "never"; const m = Math.round((Date.now() - t) / 60000); return m < 1 ? "just now" : m < 60 ? m + " min ago" : m < 1440 ? Math.round(m / 60) + " h ago" : new Date(t).toLocaleDateString(); }
  window.syncPaint = function(){
    const y = S.sync && typeof S.sync === "object" ? S.sync : {};
    const title = $s("apSyncTitle"); if (!title) return;
    title.textContent = y.busy ? "Syncing…" : y.on ? "Sync is on" : "Sync is off";
    $s("apSyncSub").textContent = y.on ? (y.status || "") + (y.status ? " · " : "") + "Last synced " + ago(y.last) + (y.keyId ? " · chain " + y.keyId : "")
      : "Keep bookmarks, settings and history the same on your phones, end-to-end encrypted.";
    $s("apSyncSub").classList.toggle("bad", !!y.error);
    document.querySelectorAll("[data-sync]").forEach(i => { i.checked = y[i.dataset.sync] !== false && (i.dataset.sync !== "hist" || y.hist === true); });
    $s("apSyncOff").hidden = !!y.on; $s("apSyncOn").hidden = !y.on;
    if (!y.on) { const c = $s("apSyncCode"); c.hidden = true; c.textContent = ""; }
    const sub = $s("acctSub"), a = S.account && typeof S.account === "object" ? S.account : null;
    if (sub && a) sub.textContent = (a.email ? a.email + " · " : "") + (y.on ? "Sync on · " + ago(y.last) : "Signed in · sync off");
    const lab = $s("labNote"); if (lab) lab.hidden = !S.lab;
  };
  document.addEventListener("change", e => {
    const i = e.target && e.target.dataset && e.target.dataset.sync;
    if (i) { try { NB.syncKind(i, !!e.target.checked); } catch (x) {} }
  }, true);
  document.addEventListener("click", e => {
    const b = e.target && e.target.closest ? e.target.closest("[data-sync-act]") : null;
    if (!b) return;
    const act = b.dataset.syncAct;
    try {
      if (act === "start") NB.syncStart();
      else if (act === "showjoin") { $s("apSyncJoin").hidden = false; $s("apSyncCodeIn").focus(); }
      else if (act === "join") { const v = $s("apSyncCodeIn").value; if (v.trim()) { NB.syncJoin(v); $s("apSyncCodeIn").value = ""; } }
      else if (act === "now") NB.syncNow();
      else if (act === "code") { const c = $s("apSyncCode"); if (c.hidden) { c.textContent = NB.syncCode() || ""; c.hidden = !c.textContent; b.textContent = "Hide sync code"; } else { c.hidden = true; c.textContent = ""; b.textContent = "Show sync code"; } }
      else if (act === "off") NB.syncOff();
      else if (act === "delete") NB.syncDelete();
    } catch (x) {}
  });
})();
</script>'''

LAB_NOTE_AFTER = '<div id="accountPilotEntry" class="set-account" hidden>'
LAB_NOTE = ('<p class="lab-note" id="labNote" hidden><b>Nepal Browser Lab</b> · experimental build. It installs beside the regular preview, '
            'starts at Maximum with strict fingerprint randomisation, and gets new protections first. Expect more site breakage.</p>\n')


def audit42(html):
    # Shields modes, in both level pickers (the Shields sheet and Settings).
    for lv in ('id="lv1"', 'id="lv2"'):
        s = html.index(lv)
        a = html.index('<div class="level-group">', s)
        b = html.index(LEVEL_END, a) + len(LEVEL_END)
        html = html[:a] + LEVELS + html[b:]
    for old, new in [(COMPARE_OLD, COMPARE_NEW), (LVNAME_OLD, LVNAME_NEW), (SHIELD_ROWS_AFTER, SHIELD_ROWS_AFTER + SHIELD_ROWS),
                     (PAINT_ENGINE_OLD, PAINT_ENGINE_NEW), (LIST_OLD, LIST_NEW), (LAB_NOTE_AFTER, LAB_NOTE + LAB_NOTE_AFTER),
                     ('  if (window.spAccount) spAccount();', '  if (window.spAccount) spAccount();\n  if (window.syncPaint) syncPaint();')] + DT:
        if html.count(old) != 1:
            raise ValueError("audit42 anchor changed: " + old[:70])
        html = html.replace(old, new)
    html = html.replace("Highest breakage and resource risk; no live CNAME lookup, no anonymity.",
                        "Also turns on strict fingerprint randomisation and CNAME uncloaking. Highest breakage and resource risk; no anonymity.")
    html = html.replace("Pro Max", "Lockdown")
    s = html.index(SYNC_OLD_START)
    e = html.index(SYNC_OLD_END, s) + len(SYNC_OLD_END)
    html = html[:s] + SYNC_NEW + html[e:]
    i = html.rindex("</body>")
    html = html[:i] + SYNC_CSS + SYNC_JS + html[i:]
    return html
