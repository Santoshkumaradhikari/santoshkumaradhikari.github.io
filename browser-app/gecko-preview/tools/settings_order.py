"""Settings page order and layout for the GeckoView preview (0.3.38).

Moves the Nepal Browser account to the top as a sign-in card, shows the section shortcuts as a
grid instead of hiding them in a "Jump to original settings sections" box, and puts the sections
in four labelled groups. Every section keeps its id, heading and controls, so the app code, the
Feature Centre and the tests keep working; only their order and the wrappers change.
"""
import re

ACCOUNT_OLD = ('<div id="accountPilotEntry" hidden><h2>Nepal Browser account</h2>'
               '<button class="row" data-act="accountpilot"><span class="tx"><b>Account test</b>'
               '<small>Optional Google sign-in. No browser data sync.</small></span></button></div>\n')

ACCOUNT_NEW = '''<div id="accountPilotEntry" class="set-account" hidden>
<button type="button" data-act="accountpilot" aria-label="Nepal Browser account: sign in with Google">
<span class="set-avatar" id="acctAvatar" aria-hidden="true"><svg viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2" stroke-linecap="round" stroke-linejoin="round"><circle cx="12" cy="8" r="4"/><path d="M4 21c1.5-4 4.5-6 8-6s6.5 2 8 6"/></svg></span>
<span class="set-account-text"><b id="acctName">Nepal Browser account</b><small id="acctSub">Sign in with Google. Optional, and no browser data is synced.</small></span>
<span class="set-account-go" id="acctGo">Sign in</span>
</button>
</div>
'''

ACCOUNT_JS = r'''
const ACCT_ICON = '<svg viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2" stroke-linecap="round" stroke-linejoin="round"><circle cx="12" cy="8" r="4"/><path d="M4 21c1.5-4 4.5-6 8-6s6.5 2 8 6"/></svg>';
function paintAccount(){
  const box = $("accountPilotEntry"); if (!box) return;
  const a = S.account && typeof S.account === "object" ? S.account : null;
  const av = $("acctAvatar"), btn = typeof box.querySelector === "function" ? box.querySelector("button") : null;
  box.classList.toggle("signed", !!a);
  av.textContent = "";
  if (a) {
    const name = String(a.name || "Signed in"), email = String(a.email || "");
    if (/^data:image\/(jpeg|png|webp);base64,[A-Za-z0-9+/=]+$/.test(a.photo || "")) {
      const img = document.createElement("img"); img.alt = ""; img.src = a.photo; av.appendChild(img);
    } else av.textContent = (name.trim()[0] || "N").toUpperCase();
    $("acctName").textContent = name;
    $("acctSub").textContent = (email ? email + " · " : "") + "Signed in · sync off";
    $("acctGo").textContent = "Manage";
    if (btn) btn.setAttribute("aria-label", "Nepal Browser account: signed in as " + name + ". Manage or sign out");
  } else {
    av.innerHTML = ACCT_ICON;
    $("acctName").textContent = "Nepal Browser account";
    $("acctSub").textContent = "Sign in with Google. Optional, and no browser data is synced.";
    $("acctGo").textContent = "Sign in";
    if (btn) btn.setAttribute("aria-label", "Nepal Browser account: sign in with Google");
  }
}
'''
PAINT_HOOK = '$("accountPilotEntry").hidden = S.accountPilot !== true || !!S.priv;'

# (group title, caption, section ids)
GROUPS = [
    ("Protection", "Ads, trackers, privacy and safety", ["shields", "privacy", "brave", "network", "security"]),
    ("Browsing", "Search and how the browser looks", ["search", "appearance"]),
    ("Video & media", "YouTube and video playback", ["youtube", "video"]),
    ("Device & data", "Battery, mobile data and stored data", ["battery", "data"]),
]
CHIP_ORDER = ["shields", "privacy", "security", "network", "search", "appearance",
              "youtube", "video", "battery", "data", "about"]

CSS = '''
/* ---------- Settings order and layout (0.3.38) ---------- */
#settings .set-account{margin:2px 0 14px}
#settings .set-account button{display:flex;align-items:center;gap:14px;width:100%;padding:16px;border-radius:20px;border:1px solid var(--line);
  background:linear-gradient(135deg,color-mix(in srgb,var(--red) 16%,var(--card)),var(--card));color:var(--ink);font:inherit;text-align:left;cursor:pointer}
#settings .set-avatar{flex:none;display:grid;place-items:center;width:52px;height:52px;border-radius:50%;background:linear-gradient(135deg,#c8102e,#8a0a1f);color:#fff}
#settings .set-avatar svg{width:28px;height:28px}
#settings .set-avatar{overflow:hidden;font-size:1.45rem;font-weight:800}
#settings .set-avatar img{width:100%;height:100%;object-fit:cover;display:block}
#settings .set-account.signed .set-avatar{box-shadow:0 0 0 3px color-mix(in srgb,#22c55e 70%,transparent)}
#settings .set-account.signed .set-account-text b{overflow:hidden;text-overflow:ellipsis;white-space:nowrap}
#settings .set-account.signed .set-account-text small{overflow-wrap:anywhere}
#settings .set-account.signed .set-account-go{background:transparent;color:var(--ink);border:1px solid var(--line)}
#settings .set-account-text{flex:1;min-width:0}
#settings .set-account-text b{display:block;font-size:1.05rem;font-weight:750}
#settings .set-account-text small{display:block;margin-top:3px;color:var(--muted);font-size:.8rem;line-height:1.4}
#settings .set-account-go{flex:none;padding:9px 14px;border-radius:999px;background:var(--red);color:#fff;font-size:.84rem;font-weight:750}
#settings .set-account button:focus-visible{outline:2px solid var(--red);outline-offset:2px}
#settings .set-index{margin:0 0 6px}
#settings .set-index>p{margin:0 4px 8px;font-size:.74rem;font-weight:800;letter-spacing:.05em;text-transform:uppercase;color:var(--muted)}
#settings .set-index .settings-jump{display:grid;grid-template-columns:repeat(6,minmax(0,1fr));gap:8px;padding:0}
#settings .set-index .settings-jump button{grid-column:span 2}
#settings .set-index .settings-jump button:nth-last-child(-n+2){grid-column:span 3}
#settings .set-index .settings-jump button{min-height:46px;padding:8px 6px;border-radius:14px;font-size:.8rem;line-height:1.2;text-align:center}
#settings .set-group{margin:30px 4px 4px}
#settings .set-group b{display:block;font-size:1.2rem;font-weight:800;color:var(--ink);letter-spacing:-.01em}
#settings .set-group small{display:block;margin-top:2px;font-size:.8rem;color:var(--muted)}
#settings .set-group+.privacy-dashboard{margin-top:12px}
#settings .wrap>h2[id^="settings-"]{display:flex;align-items:center;gap:8px;margin:22px 4px 10px;color:var(--ink);font-size:.8rem;font-weight:800}
#settings .wrap>h2[id^="settings-"]::before{content:"";width:4px;height:14px;border-radius:2px;background:var(--red)}
#settings .set-group+h2[id^="settings-"]{margin-top:14px}
#settings .wrap>.fc{margin-top:30px}
@media(max-width:340px){#settings .set-index .settings-jump{grid-template-columns:repeat(2,minmax(0,1fr))}#settings .set-index .settings-jump button,#settings .set-index .settings-jump button:nth-last-child(-n+2){grid-column:auto}#settings .set-index .settings-jump button:last-child{grid-column:1/-1}#settings .set-account-go{display:none}}
'''


def _take(body, start_marker, end_marker):
    i = body.find(start_marker)
    j = body.find(end_marker, i)
    if i < 0 or j < 0 or body.count(start_marker) != 1:
        raise ValueError("Settings anchor changed: " + start_marker[:60])
    return body[i:j], body[:i] + body[j:]


def order_settings(html):
    head = '<section class="view solid" id="settings">'
    if html.count(head) != 1 or html.count(ACCOUNT_OLD) != 1:
        raise ValueError("Settings page anchors changed")
    sec = html.index(head)
    wrap = '  <div class="wrap">\n'
    b0 = html.index(wrap, sec) + len(wrap)
    b1 = html.index('\n  </div>\n</section>', b0)
    body = html[b0:b1]

    body = body.replace(ACCOUNT_OLD, "", 1)
    fc, body = _take(body, '<div role="region" class="fc" id="feature-centre"', '<details class="fcOriginal">')
    jump, body = _take(body, '<details class="fcOriginal">', '<div class="privacy-dashboard">')
    dash, body = _take(body, '<div class="privacy-dashboard">', '    <h2 tabindex="-1" id="settings-')
    if body.strip(" \n") and not body.lstrip(" \n").startswith('<h2 tabindex="-1" id="settings-'):
        raise ValueError("Unexpected content before the first settings section")

    parts = re.split(r'(?=    <h2 tabindex="-1" id="settings-)', body)
    sections = {}
    for part in parts:
        if not part.strip():
            continue
        m = re.match(r'    <h2 tabindex="-1" id="settings-([a-z]+)"', part)
        if not m or m.group(1) in sections:
            raise ValueError("Unexpected settings section layout")
        sections[m.group(1)] = part if part.endswith("\n") else part + "\n"
    wanted = {s for _, _, ids in GROUPS for s in ids} | {"about"}
    if set(sections) != wanted:
        raise ValueError("Settings sections changed: " + ", ".join(sorted(set(sections) ^ wanted)))

    buttons = {k: v for v, k in re.findall(r'(<button data-settings-jump="settings-([a-z]+)">[^<]*</button>)', jump)}
    if sorted(buttons) != sorted(CHIP_ORDER):
        raise ValueError("Settings shortcuts changed")
    chips = ('<div class="set-index"><p>Go to</p><nav class="settings-jump" aria-label="Settings categories">'
             + "".join(buttons[k] for k in CHIP_ORDER) + '</nav></div>\n')

    out = [ACCOUNT_NEW, chips]
    for title, caption, ids in GROUPS:
        out.append(f'<div class="set-group" role="presentation"><b>{title}</b><small>{caption}</small></div>\n')
        if title == "Protection":
            out.append(dash)
        out.extend(sections[i] for i in ids)
    out.append(fc)
    out.append('<div class="set-group" role="presentation"><b>About</b>'
               '<small>Updates, credits and licences</small></div>\n')
    out.append(sections["about"].rstrip("\n"))
    html = html[:b0] + "".join(out) + html[b1:]
    if html.count(PAINT_HOOK) != 1 or html.count("function paintSettings(){") != 1:
        raise ValueError("Settings paint hook changed")
    html = html.replace(PAINT_HOOK, PAINT_HOOK + "\n  paintAccount();", 1)
    html = html.replace("function paintSettings(){", ACCOUNT_JS.strip("\n") + "\nfunction paintSettings(){", 1)
    if html.count("</style>") != 1:
        raise ValueError("Expected one style block")
    return html.replace("</style>", CSS + "</style>", 1)
