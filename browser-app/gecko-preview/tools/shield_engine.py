"""Nepal Shield engine status and licence notice for the GeckoView preview panel (0.3.41).

Adds one row to Shields > Filter list library that says whether the native adblock-rust engine is in use, how many
rules it understood, how many lines it could not use, and what it decided since the app started; and adds the
MPL-2.0 notice for adblock-rust to About > Licences.
"""

ROW_OLD = '<div class="row"><span class="tx"><b>Filter list library</b><small id="listInfo"></small></span></div>'
ROW_NEW = ROW_OLD + ('\n      <div class="row" id="nsEngine"><span class="tx"><b>Nepal Shield engine</b>'
                     '<small id="nsInfo">Used at Maximum and higher.</small></span></div>')

JS_OLD = '(L.busy ? " Downloading…" : "");'
JS_NEW = JS_OLD + r'''
  (function paintEngine(E) {
    const box = $("nsInfo");
    if (!box) return;
    E = E || {};
    const st = E.stats || {};
    let t;
    if (E.native) {
      t = `On · Brave's adblock-rust engine, ${E.from === "saved engine" ? "loaded from its saved copy" : "built from your lists"} in ${fmt(E.ms || 0)} ms. ` +
        `${fmt(st.network || 0)} network rules and ${fmt(st.cosmetic || 0)} element-hiding rules; ${fmt(st.unsupported || 0)} lines not supported yet. ` +
        `Since start: ${fmt(E.decisions || 0)} requests checked, ${fmt(E.blocks || 0)} blocked, ${fmt(E.redirects || 0)} replaced with a blank file, ` +
        `${fmt(E.rewrites || 0)} tracking parameters removed, ${fmt(E.exceptions || 0)} allowed by list exceptions.`;
    } else if (E.building) t = "Preparing the engine from your lists…";
    else t = "Off" + (E.error ? ` (${esc(E.error)})` : "") + ". At Maximum and higher it adds Brave's adblock-rust engine; the Java Shields engine always works on its own as well.";
    box.innerHTML = t + " Blocking is never 100%: some ads come from the same servers as the page.";
  })(L.engine);'''

LIC_OLD = '<b>Sign-in:</b> AndroidX Browser (Custom Tabs), Apache-2.0.<br>'
LIC_NEW = LIC_OLD + ('<b>Ad and tracker blocking engine (Nepal Shield):</b> adblock-rust 0.14.0 by Brave Software and contributors, '
                     'Mozilla Public License 2.0, used unmodified as a native library. Source: github.com/brave/adblock-rust. '
                     'Its Rust dependencies keep their own MIT or Apache-2.0 licences. The bridge code and the blank stand-in files '
                     'for redirect rules are Nepal Browser\'s own.<br>')


def shield_engine(html):
    for old, new in ((ROW_OLD, ROW_NEW), (JS_OLD, JS_NEW), (LIC_OLD, LIC_NEW)):
        if html.count(old) != 1:
            raise ValueError("shield_engine anchor changed: " + old[:60])
        html = html.replace(old, new)
    return html
