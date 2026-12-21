"""Brave-style settings for the Gecko panel: link privacy, forgetting sites, history retention, social embeds,
Adblock-only mode, WebRTC IP handling and onion sites. Applied by make-panel.py after the privacy centre."""
from html import escape


def switch(key, title, desc):
    return (f'<label class="row"><span class="tx"><b>{escape(title)}</b><small>{escape(desc)}</small></span>'
            f'<span class="sw"><input type="checkbox" data-set="{key}"><i></i></span></label>')


def select(id_, title, desc, options):
    opts = ''.join(f'<option value="{escape(v)}">{escape(t)}</option>' for v, t in options)
    return (f'<div class="row" style="display:block"><b>{escape(title)}</b><small>{escape(desc)}</small>'
            f'<label for="{id_}" class="privacy-status">{escape(title)}</label><select class="privacy-select" id="{id_}">{opts}</select></div>')


HISTORY = [("0", "Until I delete it"), ("1", "1 day"), ("7", "1 week"), ("30", "1 month"), ("90", "3 months"),
           ("180", "6 months"), ("365", "1 year"), ("1825", "5 years")]
WEBRTC = [("default", "Default"), ("default_public_and_private_interfaces", "Default public and private interfaces"),
          ("default_public_interface_only", "Default public interface only"), ("disable_non_proxied_udp", "Disable non-proxied UDP")]


def add_brave(html):
    def replace(old, new):
        nonlocal html
        assert html.count(old) == 1, old[:80]
        html = html.replace(old, new, 1)

    section = ('<h2 tabindex="-1" id="settings-brave">Brave-style protections</h2>\n    <div class="card">'
        + '<div class="privacy-category">Links</div>'
        + switch("amp_redirect", "Auto-redirect AMP pages", "Opens the publisher’s own page instead of an AMP copy served by Google or the AMP cache.")
        + switch("debounce", "Auto-redirect tracking URLs", "Skips well-known redirect links (Google, Facebook, Reddit, YouTube and others) and goes straight to where they lead, so the redirecting company doesn’t see the click.")
        + '<div class="privacy-category">Site data</div>'
        + switch("forget_all", "Forget me when I close every site", "Clears a site’s cookies, site storage, sign-ins and cache when you close its last tab, for every site. You’ll be signed out of sites. Each site can also be set in its Shields panel.")
        + select("historyDays", "Keep history", "How long Nepal Browser keeps your browsing history on this phone.", HISTORY)
        + '<div class="privacy-category">Social media blocking</div>'
        + switch("allow_fb", "Allow Facebook logins and embedded posts", "On lets Facebook’s login button and embedded posts work on other sites, even where filter lists would block them. Off blocks them (Facebook itself still works). With the Strict privacy profile on, the engine’s own social-tracker blocking can still stop some.")
        + switch("allow_x", "Allow X (Twitter) embedded posts", "On lets embedded posts and X widgets load on other sites. Off blocks them. With the Strict privacy profile on, the engine’s own social-tracker blocking can still stop some.")
        + switch("allow_linkedin", "Allow LinkedIn embedded posts", "Off by default: LinkedIn’s embedded posts and buttons on other sites are blocked. On lets them load.")
        + '<div class="privacy-category">Shields mode</div>'
        + switch("adblock_only", "Adblock-only mode", "Keeps ad blocking but removes privacy protections: tracker lists, cookie blocking, the Strict privacy profile and fingerprint protection are off while it’s on. For sites that break; turning Shields off for one site is usually better.")
        + '<div class="privacy-category">Connection</div>'
        + select("webrtcPolicy", "WebRTC IP handling policy", "Which network addresses video calls and peer connections may use. “Disable non-proxied UDP” stops them revealing your real IP address but can break calls. With Tor on, private tabs turn WebRTC off completely.", WEBRTC)
        + '<div class="row"><span class="tx"><b>Onion sites</b><small>.onion addresses open only in private tabs with “Tor for private tabs” on; they are never looked up through normal DNS. Orbot’s own settings offer bridges and Snowflake where Tor is blocked.</small></span></div>'
        + '</div>\n')
    network = '<h2 tabindex="-1" id="settings-network">Network privacy</h2>'
    replace(network, section + '    ' + network)

    site = '<span class="sw"><input type="checkbox" id="shSite"><i></i></span></label>'
    replace(site, site + '\n    <label class="row"><span class="tx"><b>Forget me when I close this site</b><small>Clears this site’s cookies, storage, sign-ins and cache when its last tab closes.</small></span><span class="sw"><input type="checkbox" id="shForget"><i></i></span></label>')

    replace('function paintSettings(){\n  paintPrivacyCentre();', '''function paintBrave(){
  if($("historyDays")) $("historyDays").value=String(S.historyDays||0);
  if($("webrtcPolicy")) $("webrtcPolicy").value=S.webrtc||"default";
}
function paintSettings(){
  paintPrivacyCentre();
  paintBrave();''')
    replace('  $("shSite").checked = !!S.siteOn && allOn; $("shSite").disabled = !S.host || !allOn;',
            '  $("shSite").checked = !!S.siteOn && allOn; $("shSite").disabled = !S.host || !allOn;\n'
            '  if ($("shForget")) { $("shForget").checked = !!S.siteForget; $("shForget").disabled = !S.host || !!S.priv; }')
    replace('  if (i.id === "shSite") { NB.siteShields(i.checked); setTimeout(UI.refresh, 300); }',
            '  if (i.id === "shSite") { NB.siteShields(i.checked); setTimeout(UI.refresh, 300); }\n'
            '  if (i.id === "shForget") { NB.siteForget(i.checked); setTimeout(UI.refresh, 300); }\n'
            '  if (i.id === "historyDays") NB.setHistoryDays(Number(i.value)||0);\n'
            '  if (i.id === "webrtcPolicy") NB.setWebrtc(i.value);')
    return html


def add_brave_summary(html):
    """After the feature centre: the site summary says when Adblock-only mode has turned privacy protections off."""
    def replace(old, new):
        nonlocal html
        assert html.count(old) == 1, old[:80]
        html = html.replace(old, new, 1)
    # Site summary: Adblock-only mode turns the Strict profile and cookie blocking off while Shields are on.
    replace('  const strict=typeof set.strict_privacy==="boolean"?set.strict_privacy:null;',
            '  const adOnly=set.adblock_only===true && (st.level|0)>0;\n'
            '  const strict=adOnly?false:typeof set.strict_privacy==="boolean"?set.strict_privacy:null;')
    replace('  put("nbSiteCookie",!known ? "No website selected" : strict===true ?',
            '  put("nbSiteCookie",!known ? "No website selected" : adOnly ? "All cookies allowed (Adblock-only mode)" : strict===true ?')
    replace('    strict===false ? "Compatibility configured" : "Unknown");',
            '    adOnly ? "Adblock-only mode (privacy protections off)" : strict===false ? "Compatibility configured" : "Unknown");')
    return html
