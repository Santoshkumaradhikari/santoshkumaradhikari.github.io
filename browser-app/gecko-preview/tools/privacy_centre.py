"""Source-backed privacy inventory and opt-in settings for Gecko Preview."""
import re
from html import escape
import json

# status: tier (minimum level), setting (requested preference), existing, partial, verify, planned.
# No status represents a passed physical-device or network test.
CATALOGUE = [
 ("Advertisements and interruptions", [
 ("Third-party ad domains","tier",1,"Known domains; filter rules and exceptions apply."),
 ("Selected ad URL paths","tier",1,"Standard covers third-party paths; Aggressive adds first-party paths."),
 ("Known first-party trackers","tier",2,"Domain matching, not all first-party tracking."),
 ("Cosmetic ad spaces","tier",2,"Standard can enable separately."),
 ("Cookie notice hiding","tier",2,"Hiding is not consent rejection."),
 ("General and regional URL rules","tier",3,"Supported downloaded rules only."),
 ("Mobile banners and social widgets","tier",4,"Requires appropriate lists."),
 ("Ad-like first-party hostnames","tier",5,"Heuristic; false positives are possible."),
 ("Automatic popup blocking","setting","block_popups","Separate from the seven profiles; site exceptions apply."),
 ("Strict window blocking","setting","strict_windows","Can disrupt logins and payments."),
 ("Automatic audible playback blocking","setting","no_autoplay","Some muted content may play."),
 ("YouTube ad tools","setting","yt_ads_enabled","Maximum and higher can hide additional ad-only page containers. This does not prevent in-stream ads or change SponsorBlock."),
 ("Server-inserted video ads","planned",None,"Not supported; can be indistinguishable from video content."),
 ("Automatic cookie consent rejection","planned",None,"Cookie hiding is not consent.")]),
 ("Tracking, cookies and identity", [
 ("Gecko tracking protection","tier",1,"Standard engine lists; strict from Aggressive."),
 ("Known cryptomining and fingerprinting scripts","tier",1,"List matching is not comprehensive identity protection."),
 ("Social media trackers","tier",1,"Strict social tracking from Aggressive."),
 ("Known analytics and tracking pixels","partial",None,"Depends on rules and request type."),
 ("Email tracking resources","partial",None,"Web requests only; not every tracker is identified."),
 ("Cross-site storage isolation","setting","block_3p","Compatibility mode partitions cookies; strict profile blocks third-party storage. Accounts can still identify you."),
 ("Tracking URL parameters","setting","strip_tracking","Known tags only; signed URLs may be preserved."),
 ("Global Privacy Control","setting","gpc","Preference signal, not guaranteed compliance."),
 ("Known CNAME aliases","tier",6,"List-based only."),
 ("Live DNS CNAME uncloaking","planned",None,"Not implemented."),
 ("Bounce/redirect tracking storage cleanup","verify",None,"Engine behavior requires device testing."),
 ("Separate persistent profiles","planned",None,"Private browsing is not a separate persistent account profile."),
 ("Signed-in account anonymity","planned",None,"Websites recognise accounts even with strong Shields.")]),
 ("Fingerprinting and device characteristics", [
 ("Strict engine privacy profile","setting","strict_privacy","First-party-only storage, strict tracking protection and engine fingerprint targets. See readback."),
 ("Canvas and WebGL fingerprint resistance","verify",None,"Strict requests Gecko’s efficient canvas noise, WebGL readback noise and WebGL capability limits. Neither test uniqueness nor a different hash on every visit is guaranteed."),
 ("GPU and hardware details","verify",None,"Strict requests a generic WebGL renderer/vendor where Gecko applies that target. Other graphics signals may still be visible."),
 ("AudioContext fingerprint resistance","verify",None,"Strict profile requests engine audio fingerprint targets; hardware lockdown separately disables Web Audio."),
 ("Font and language fingerprint resistance","verify",None,"Do not independently spoof characteristics."),
 ("Screen size and pixel ratio","verify",None,"Engine behavior not measured."),
 ("Timezone and locale","verify",None,"May remain visible."),
 ("CPU and device memory","verify",None,"Strict requests Gecko’s fixed website-visible CPU count (4 on Android). This does not change the device’s actual cores or hide every hardware signal."),
 ("Hardware API lockdown","setting","hardware_lockdown","Separate hardening option, off by default. Disabled APIs are detectable and can make a fingerprint more distinctive."),
 ("TLS fingerprint resistance","verify",None,"No separate identity spoofing."),
 ("Camera requests","setting","block_camera","Deny new browser requests; revoke OS permission for existing sessions."),
 ("Microphone requests","setting","block_mic","Deny new browser requests; revoke OS permission for existing sessions."),
 ("Location requests","setting","block_location","Deny new requests; IP-derived location remains."),
 ("Web notification permissions","existing",None,"New requests rejected; no web notification delegate.")]),
 ("Connection and threat protection", [
 ("HTTPS-first","setting","https_first","Try HTTPS; may offer insecure fallback."),
 ("HTTPS-only web connections","setting","https_only","Opt-in engine enforcement; no HTTP fallback from app prompt."),
 ("Certificate error checks","existing",None,"Normal engine validation; do not trust every HTTPS site."),
 ("Known dangerous site warnings","setting","safe_browsing","Safe Browsing lists are incomplete."),
 ("URLhaus malicious URL filters","tier",5,"Downloaded list; not a full malware scanner."),
 ("Verified signed update checks","existing",None,"Checks APK package, version, digest and signer."),
 ("Download malware scanning","planned",None,"Not a universal antivirus service."),
 ("Security patch cadence","verify",None,"Bundled Gecko requires app updates.")]),
 ("Network privacy", [
 ("Android system Private DNS","existing",None,"Open Android settings; app cannot guarantee its status."),
 ("Gecko DNS-over-HTTPS option","partial",None,"Opt-in resolver choice; configuration readback is not a leak test."),
 ("DNS / IPv6 / WebRTC leak testing","verify",None,"Requires independent network endpoint tests."),
 ("Encrypted Client Hello","verify",None,"Server, network and engine support varies."),
 ("External VPN / Orbot","partial",None,"Requires external app routing verification."),
 ("Built-in VPN and kill switch","planned",None,"Not implemented; requires reviewed tunnel infrastructure."),
 ("Tor for private tabs (Orbot)","setting","tor_private","Private tabs only, through the Orbot app. Not Tor Browser-level anonymity."),
 ("Public IP masking","planned",None,"Shields cannot change the source IP."),
 ("ISP destination metadata privacy","planned",None,"DNS encryption alone cannot hide all traffic metadata.")]),
 ("Local data, permissions and storage", [
 ("Private browsing sessions","existing",None,"Not network anonymity."),
 ("Save browsing history","setting","save_history","When on, normal history remains on device."),
 ("Restore normal tabs","setting","restore_tabs","Stores open addresses for next launch."),
 ("Recently closed tabs","setting","recent_tabs","Stores regular tabs in memory."),
 ("Clear data on Exit","setting","clear_on_exit","Only from the app Exit workflow. Waits for local and engine cleanup confirmation; Android force-stop or swipe-away is not a cleanup command."),
 ("Manual clear cookies and cache","existing",None,"Downloads and other public files may remain."),
 ("Site permission management","existing",None,"Review and reset saved choices."),
 ("Private-tab screenshot restriction","existing",None,"Main browser activity uses FLAG_SECURE."),
 ("Regular-tab screenshot restriction","setting","secure_regular","Main browser activity only; not all Android screens."),
 ("Block scripts globally","setting","js","Switch off JavaScript to block; many sites break."),
 ("Private PiP control","setting","private_pip","When enabled, private video may be visible outside tabs."),
 ("Local crash reports","existing",None,"Stored locally; copying/sharing can disclose details."),
 ("Android app backup disabled","existing",None,"Manifest restricts app backup; public files may remain."),
 ("Encrypted bookmark/history vault","planned",None,"No application-specific encrypted vault yet."),
 ("Biometric privacy vault","planned",None,"Requires reviewed authentication and storage design."),
 ("Complete forensic wipe","planned",None,"Cannot guarantee erasure from Android, website or provider logs.")]),
 ("External services and audit", [
 ("Search provider","existing",None,"Receives submitted search queries."),
 ("Filter list providers","existing",None,"Receive IP and requests during updates."),
 ("SponsorBlock","setting","yt_sponsors","External service receives hash-prefix requests."),
 ("Chromecast controls","setting","cast_controls","TV receives direct media link in supported cases."),
 ("Privacy audit dashboard","existing",None,"Local configuration inventory; no automatic external queries."),
 ("Third-party privacy test","existing",None,"Optional external EFF test, disclosed before opening."),
 ("Live privacy leak certification","verify",None,"No independent network or physical-device certification.")])
]

def add_centre(html):
    def replace(old,new):
        nonlocal html
        assert html.count(old)==1,old[:80]
        html=html.replace(old,new,1)
    def switch(key,title,desc):
        return f'<label class="row"><span class="tx"><b>{escape(title)}</b><small>{escape(desc)}</small></span><span class="sw"><input type="checkbox" data-set="{key}"><i></i></span></label>'
    css = """
.privacy-dashboard{margin:0 0 10px;padding:14px;border:1px solid var(--line);border-radius:18px;background:var(--card)}
.privacy-dashboard h2{margin:0 0 5px;color:var(--ink);font-size:1.1rem;text-transform:none;letter-spacing:0}
.privacy-dashboard p{font-size:.82rem;color:var(--muted);margin:6px 0}
.privacy-metrics{display:grid;grid-template-columns:repeat(2,minmax(0,1fr));gap:7px;margin:12px 0}
.privacy-metric{padding:10px;background:var(--bg);border-radius:12px;border:1px solid var(--line);min-width:0;overflow-wrap:anywhere}
.privacy-metric small{display:block;color:var(--muted);font-size:.74rem}.privacy-metric b{font-size:.87rem;display:block;margin-top:4px}
.protection-row{padding:12px 14px;border-top:1px solid var(--line);display:grid;gap:4px}
.protection-row b{font-size:.86rem}.protection-row small{color:var(--muted);font-size:.78rem}
.protection-status{font-size:.71rem;font-weight:700;color:var(--blue);display:block}
.privacy-select{display:block;border:1px solid var(--line);background:var(--bg);color:var(--ink);width:100%;min-height:44px;font:inherit;border-radius:10px;padding:6px;margin:9px 0}
.privacy-status{font-size:.8rem;color:var(--muted);overflow-wrap:anywhere}
"""
    replace('/* ---------- pages ---------- */',css+'\n/* ---------- pages ---------- */')
    # Overview immediately after the existing settings navigation. Keep old jump targets unchanged.
    marker='    <h2 tabindex="-1" id="settings-shields">Shields</h2>'
    overview='''<div class="privacy-dashboard"><h2>Privacy centre</h2><p>Review actual configuration and protection limitations. No privacy score or anonymity claim.</p>
<div class="privacy-metrics"><div class="privacy-metric"><small>Global Shields</small><b id="privacyLevelStatus">Unknown</b></div><div class="privacy-metric"><small>Cross-site storage</small><b id="privacyCookieStatus">Unknown</b></div><div class="privacy-metric"><small>Web connection</small><b id="privacyHttpsStatus">Unknown</b></div><div class="privacy-metric"><small>Downloaded filter sources</small><b id="privacyListStatus">Unknown</b></div></div>
<p>Settings shown here are not proof that a particular website or the network cannot track you.</p></div>'''
    replace(marker,overview+'\n'+marker)
    clear_exit = 'Deletes cookies, cache and history when you tap Exit.'
    replace(clear_exit, 'Waits for cookie, site storage, sign-in, cache and history cleanup when you tap Exit. Open-tab addresses still follow your restore-tabs setting.')
    exit_row = re.search(r'      <label[^\n]*data-set="clear_on_exit"[^\n]*</label>', html)
    assert exit_row
    replace(exit_row.group(), exit_row.group()+'\n      <div class="row"><span class="tx"><b>One-time cleanup</b><small>Also forgets open-tab addresses. Keeps bookmarks, downloads and offline pages.</small></span><button type="button" class="pill ghost" data-act="cleanup_exit">Clear and exit…</button></div>')
    # Compatibility cookie switch no longer implies full third-party storage blocking.
    replace("Block cross-site cookies</b><small>Partitions cross-site cookies using Gecko Total Cookie Protection. Does not stop first-party accounts recognising you.", "Isolate cross-site cookies (compatibility)</b><small>Only applies when Strict privacy profile is off. Partitions cross-site cookies; accounts still recognise you.")
    # Native boolean settings; existing defaults and Shield IDs remain intact.
    security='<div class="privacy-category">Connection &amp; threat protection</div>'
    replace(security,security+switch("tor_private","Tor for private tabs (needs Orbot)","Off by default. While on, every private tab sends all its traffic, including DNS, through the Tor network using the free Orbot app, so sites don’t see your IP address. It does not block ads. Pages are slower, private tabs fail to load when Orbot isn’t connected (never a direct fallback), and WebRTC is turned off. Not as anonymous as Tor Browser.")+switch("https_only","HTTPS-only web connections","Use Gecko HTTPS-only mode; the browser does not offer its HTTP fallback. Reload open tabs after switching. Existing downloads and external apps are outside this setting. May break local devices."))
    privacy='<div class="privacy-category">Advanced page behaviour</div>'
    replace(privacy,'<div class="privacy-category">Device permissions</div>'+switch("block_camera","Deny new camera requests","Reject new browser camera requests. Stop active calls and revoke Android permission for existing access.")+switch("block_mic","Deny new microphone requests","Reject new browser microphone requests. Stop active calls and revoke Android permission for existing access.")+switch("block_location","Deny new location requests","Reject new browser location requests. Websites can still infer location from your IP. Existing site grants may need resetting.")+'<div class="row"><button class="pill ghost" data-act="siteperms">Manage saved site permissions</button></div><div class="privacy-category">Local screen privacy</div>'+switch("secure_regular","Block regular-tab screenshots","Apply Android secure-window protection in the main browser activity; not separate player, download or external app screens.")+'<div class="privacy-category">Fingerprint protection</div>'+switch("strict_privacy","Strict privacy profile","Default on. First-party storage only, strict engine tracking, canvas and WebGL readback protection, a generic WebGL renderer and a fixed website-visible CPU count in regular and private tabs, even when Shields are paused. Turn off for compatibility. Review saved site permissions and reload pages.")+'<div class="row"><small id="strictReadback" class="privacy-status" aria-live="polite">Engine status unknown</small></div>'+switch("hardware_lockdown","Hardware API lockdown","Optional and off by default. Leave off for everyday browsing: blocking sensors, Web Audio and WebGL can break websites, and their absence may make your browser easier to distinguish. Existing choices are kept. Reload after changing; restart if needed.")+'<div class="row"><small id="hardwareReadback" class="privacy-status" aria-live="polite">Engine status unknown</small></div>'+switch("fingerprint_guard","Extra fingerprint protection in compatibility mode","Strict profile already requests this. The engine readback does not establish anonymity or pass a fingerprint test.")+'<div class="row"><small id="fingerprintReadback" class="privacy-status">Engine status unknown</small></div>'+privacy)
    extra=switch("extreme_fingerprint","Extreme fingerprint protection (test)","Off by default; requires Strict privacy. Requests stronger native masks for touchscreen, pointer and keyboard details, gamepads, window coordinates, screen color depth, build ID, precise timers and network hints. Can affect games or input-heavy websites. Reopen open tabs after changing.")
    replace(privacy,extra+'<div class="row"><small id="extremeHint" class="privacy-status" aria-live="polite"></small></div>'+privacy)
    network='<h2 tabindex="-1" id="settings-network">Network privacy</h2>\n    <div class="card">'
    replace(network,network+'''<div class="row" style="display:block"><b>Browser DNS-over-HTTPS</b><small>Optional. Only Gecko web DNS is configured; Android services and direct downloads may use other resolvers. Providers receive DNS queries. Encrypted-only mode may break captive portals or local names.</small>
<label for="privacyDns" class="privacy-status">Requested resolver</label><select class="privacy-select" id="privacyDns"><option value="default" disabled>Engine default (untouched)</option><option value="system">System DNS</option><option value="quad9">Quad9 · encrypted only</option><option value="cloudflare">Cloudflare · encrypted only</option></select><small id="dnsReadback" aria-live="polite">Configuration unknown</small></div>''')
    # Local catalogue, no network calls and no storage of actual browsing activity.
    groups=[]
    for title,entries in CATALOGUE:
        rows=[]
        for name,mode,value,desc in entries:
            key = str(value) if value is not None else ""
            rows.append(f'<div class="protection-row"><b>{escape(name)}</b><span class="protection-status" data-protection="{mode}" data-value="{escape(key)}"></span><small>{escape(desc)}</small></div>')
        groups.append(f'<details class="privacy-detail" data-privacy-group><summary>{escape(title)} · {len(entries)}</summary>'+''.join(rows)+'</details>')
    catalogue='<div class="card" style="margin-top:10px"><div class="row"><span class="tx"><b>Full protection library</b><small>Includes existing, partial, test-required and planned features. Planned features are not active switches.</small></span></div><div class="row" style="display:block"><label for="privacyFilter" class="privacy-status">Search protections</label><input type="search" id="privacyFilter" class="privacy-select" placeholder="e.g. fingerprint, DNS, cookies"><small id="privacyMatches" aria-live="polite"></small></div>'+''.join(groups)+'<div class="row" style="display:block"><b>Independent browser test</b><small>Opens EFF Cover Your Tracks in the browser. EFF receives your visit and runs fingerprinting tests if you opt in. No test is sent automatically.</small><button type="button" class="pill ghost" data-sgo="https://coveryourtracks.eff.org/" style="margin-top:8px">Open EFF test website</button></div></div>'
    replace('    <h2 tabindex="-1" id="settings-battery">Battery and data</h2>',catalogue+'\n    <h2 tabindex="-1" id="settings-battery">Battery and data</h2>')
    # Live labels read settings from native state, not inferred protection.
    code = """
function filterPrivacyCatalogue(){
  const input=$("privacyFilter"); if(!input) return;
  const q=String(input.value||"").trim().toLowerCase(); let n=0;
  document.querySelectorAll("[data-privacy-group]").forEach(group=>{
    let found=0; group.querySelectorAll(".protection-row").forEach(row=>{
      const match=!q || row.textContent.toLowerCase().includes(q); row.hidden=!match; if(match) found++;
    }); group.hidden=found===0; if(q && found) group.open=true; n+=found;
  });
  if($("privacyMatches")) $("privacyMatches").textContent=n+" protections";
}
function paintPrivacyCentre(){
  const s = S.set || {};
  const status = (id,value) => { const e=$(id); if(e) e.textContent=value; };
  const setting = k => k in s ? (s[k] ? "On (configured)" : "Off (configured)") : "Unknown";
  status("privacyLevelStatus", LVNAME[S.level] || "Unknown");
  status("privacyCookieStatus",s.strict_privacy ? "First-party only (configured)" : setting("block_3p"));
  status("strictReadback",S.strictStatus || "Engine configuration unknown");
  const extreme=document.querySelector('[data-set="extreme_fingerprint"]');
  if(extreme) extreme.disabled=!s.strict_privacy;
  status("extremeHint",!s.strict_privacy ? "Enable Strict privacy to make this option available." :
    s.extreme_fingerprint ? "Extreme requested. Check engine readback above; this is not a fingerprint test." : "Extreme is off. Existing Strict protections still apply.");
  status("hardwareReadback",S.hardwareStatus || "Engine configuration unknown");
  status("privacyHttpsStatus",s.https_only ? "HTTPS-only requested" : (s.https_first ? "HTTPS-first" : "Not enforced by app"));
  const lists=S.lists && Array.isArray(S.lists.items)?S.lists.items:null;
  status("privacyListStatus",lists?lists.filter(x=>x.has).length+" / "+lists.length:"Unknown");
  status("fingerprintReadback",S.fingerprintStatus || "Engine configuration unknown");
  status("dnsReadback",S.dnsStatus || "Engine configuration unknown");
  if($("privacyDns")) $("privacyDns").value=S.privacyDns || "default";
  document.querySelectorAll("[data-protection]").forEach(el=>{
    const k=el.dataset.value, p=el.dataset.protection;
    const notes={existing:"Available · not independently tested",partial:"Partial · limitations apply",verify:"Needs verification",planned:"Not implemented / cannot guarantee"};
    el.textContent=p==="tier" ? (S.level>=Number(k) ? "Eligible at selected level · not a test" : "Available from "+LVNAME[Number(k)]) :
      p==="setting" ? (k==="js" ? (k in s ? (s[k]?"JavaScript allowed":"JavaScript blocked (configured)"):"Unknown") : setting(k)) : (notes[p]||"Unknown");
  });
  filterPrivacyCatalogue();
}
"""
    replace('function paintSettings(){',code+'\nfunction paintSettings(){\n  paintPrivacyCentre();')
    replace('  if (i.name === "eng") NB.setEngine(i.value);','  if (i.dataset && i.dataset.set) paintPrivacyCentre();\n  if (i.id === "privacyDns") { NB.setPrivacyDns(i.value); $("dnsReadback").textContent="Applying requested resolver; not yet verified"; }\n  if (i.name === "eng") NB.setEngine(i.value);')
    replace('if (mode === "shields") setTimeout(UI.refresh, 300); return; }','if (mode === "shields") setTimeout(UI.refresh, 300); if(mode==="settings") paintPrivacyCentre(); return; }')
    replace('$("sbForm").onsubmit =','if($("privacyFilter")) $("privacyFilter").addEventListener("input",filterPrivacyCatalogue);\n$("sbForm").onsubmit =')
    return html
