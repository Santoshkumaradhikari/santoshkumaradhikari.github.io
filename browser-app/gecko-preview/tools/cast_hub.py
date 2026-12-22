"""GeckoView TV controls, intentionally not part of the regular WebView build."""
from tab_studio import replace_one

CSS = """
/* TV hub: clear separation between a media URL and the whole display. */
#castHub .wrap{max-width:780px;display:grid;gap:14px;padding-bottom:30px}
#castHub .tv-hero,#castHub .tv-card,#castHub .tv-notice{border:1px solid var(--line);border-radius:18px;padding:16px;min-width:0}
#castHub .tv-hero{background:var(--card);border-inline-start:4px solid var(--blue)}
#castHub h2{margin:0 0 6px;text-transform:none;letter-spacing:0;color:var(--ink);font-size:1.2rem;line-height:1.2}
#castHub p{margin:5px 0;line-height:1.45}
#castHub .tv-grid{display:grid;gap:12px;grid-template-columns:minmax(0,1fr)}
#castHub .tv-card{background:var(--card);display:flex;flex-direction:column;gap:5px}
#castHub .tv-card strong{font-size:.78rem;letter-spacing:.08em;text-transform:uppercase;color:var(--blue)}
#castHub .tv-card p,#castHub .tv-note{color:var(--muted)}
#castHub .tv-notice{background:var(--card)}
#castHub .tv-button{margin-top:auto;width:100%;min-height:48px;padding:8px 12px;border:1px solid var(--line);border-radius:12px;background:var(--bg);color:var(--ink);font:inherit;font-weight:700;text-align:left}
#castHub .tv-button[data-act="cast_direct"]{border-color:var(--blue);color:var(--blue)}
#castHub .tv-button:disabled{opacity:.58}
#castHub .tv-button:focus-visible,#castHub summary:focus-visible{outline:2px solid var(--blue);outline-offset:2px}
#castHub summary{cursor:pointer;min-height:48px;padding:12px 0;font-weight:700}
@media(min-width:650px){#castHub .tv-grid{grid-template-columns:repeat(3,minmax(0,1fr))}}
"""

HTML = """
<section class="view solid" id="castHub" aria-labelledby="castHubTitle">
  <header class="top"><button class="ib" data-close aria-label="Back to browser">‹</button><h1 id="castHubTitle">Cast &amp; mirror</h1></header>
  <div class="wrap">
    <div class="tv-hero">
      <h2>Watch on a bigger screen</h2>
      <p>Send just a public media link to a compatible Google Cast receiver, or use your phone's controls to mirror the full display.</p>
      <p class="tv-note" id="castHubStatus" role="status"></p>
      <button type="button" class="tv-button" data-act="cast_enable" id="castHubEnable" hidden>Enable Cast controls</button>
    </div>
    <div class="tv-card" id="castNow">
      <strong>This page</strong><h2>Cast what is playing</h2>
      <p>Sends the video or music playing on this page to your Chromecast. Plain files and HLS/DASH streams play on the TV by themselves, so your phone stays free. YouTube opens in the YouTube app at the same moment, ready for its Cast icon. Copy-protected video and players without an address are explained, with screen mirroring offered instead.</p>
      <button type="button" class="tv-button" data-act="cast_media">Cast this page's media</button>
      <label class="tv-note"><input type="checkbox" data-set="cast_button"> Show the round Cast button over videos and music</label>
    </div>
    <div class="tv-grid">
      <article class="tv-card">
        <strong>Media only</strong><h2>Chromecast</h2>
        <p>Plays a public HTTPS MP4, WebM or MP3 on a compatible receiver. Your screen, cookies and sign-in are not sent.</p>
        <button type="button" class="tv-button" data-act="cast_direct" disabled>Open media Cast</button>
      </article>
      <article class="tv-card">
        <strong>Whole display</strong><h2>Android Cast / Smart View</h2>
        <p>Use Android's wireless-display controls. On compatible Galaxy phones, use Smart View in Quick Settings for compatible TVs.</p>
        <button type="button" class="tv-button" data-act="mirror_android" disabled>Open Android Cast settings</button>
      </article>
      <article class="tv-card">
        <strong>Whole display</strong><h2>Google Home</h2>
        <p>For Chromecast, Google TV or another supported receiver. In Google Home, hold the device tile and choose <b>Cast my screen</b>.</p>
        <button type="button" class="tv-button" data-act="mirror_home" disabled>Open Google Home</button>
      </article>
    </div>
    <div class="tv-notice">
      <h2>Before mirroring</h2>
      <p>Your display, other apps and notifications may be visible on the TV. Connect only to a screen you trust. This browser does not start screen capture or change screenshot protection.</p>
      <p class="tv-note" id="castHubSecure" hidden>Regular-tab screenshot protection is on; Android may hide browser content when mirroring.</p>
      <details open><summary>Find a display or stop mirroring</summary>
        <p>Put your phone and receiver on the same Wi-Fi for Google Cast. For Samsung Smart View, swipe down twice, tap <b>Smart View</b>, then choose your TV. Other phones may call this <b>Cast</b>, <b>Screen Cast</b> or <b>Wireless display</b>. Some phones and TVs don't support the same standard.</p>
        <p>Disconnect from the same control where you started, or use the device tile in Google Home. Closing this panel does not stop mirroring. A supported USB-C-to-HDMI connection is a separate wired option.</p>
        <p>Protected video can remain black. Direct Cast does not support YouTube or Netflix page links, sign-in-only streams, or local files.</p>
      </details>
    </div>
  </div>
</section>
"""

JS = """
function paintCastHub(){
  const off = !(S.set || {}).cast_controls;
  const blocked = !!S.priv || off;
  $("castHubEnable").hidden = !!S.priv || !off;
  $("castHubStatus").textContent = S.priv ? "Cast controls are unavailable in private tabs."
    : off ? "Cast controls are off. Enabling them does not connect to a TV."
    : "Choose a method. Enabling these controls does not share a page.";
  $("castHubSecure").hidden = !(S.set || {}).secure_regular;
  $("castHub").querySelectorAll('[data-act="cast_direct"],[data-act^="mirror_"]').forEach(b => b.disabled = blocked);
  $("castNow").hidden = !!S.priv;
  $("castNow").querySelector('[data-set="cast_button"]').checked = (S.set || {}).cast_button !== false;
}
"""


def add_cast_hub(html):
    html = replace_one(html, '</style>\n</head>', CSS + '</style>\n</head>')
    html = replace_one(html, '<section class="view solid" id="settings">', HTML + '\n<section class="view solid" id="settings">')
    html = replace_one(html, '\nfunction paint(m){', '\n' + JS + '\nfunction paint(m){')
    html = replace_one(html, '  else if (m === "tabs") paintTabs();',
                       '  else if (m === "tabs") paintTabs();\n  else if (m === "castHub") paintCastHub();')
    dl = '<input type="checkbox" data-set="dl_button"><i></i></span></label>'
    html = replace_one(html, dl, dl + '\n      <label class="row"><span class="tx"><b>Cast button on videos and music</b><small>A round blue Cast button appears over a page that plays video or audio. Tap it to play it on your Chromecast; YouTube opens in its app. Not in private tabs. Only the media address goes to your TV, never your screen, cookies or sign-in.</small></span><span class="sw"><input type="checkbox" data-set="cast_button"><i></i></span></label>')
    html = replace_one(html, '$("mCast").hidden = !!S.priv || !(S.set || {}).cast_controls;',
                       '$("mCast").hidden = !!S.priv;')
    return html
