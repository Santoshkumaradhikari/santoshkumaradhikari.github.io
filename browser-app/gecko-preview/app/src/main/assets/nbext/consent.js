"use strict";
// Cookie notices: press the site's own "Reject" button (setting "Reject optional cookies"). Runs in the extension's
// isolated world. It presses only a visible button of a known consent tool whose job is refusing; it never presses
// accept, never opens settings pages and never guesses from a page's wording. A notice without a reject button stays.
(function () {
  const BUTTONS = [
    "#onetrust-reject-all-handler",                                             // OneTrust
    "#CybotCookiebotDialogBodyButtonDecline",                                   // Cookiebot
    "#CybotCookiebotDialogBodyLevelButtonLevelOptinDeclineAll",
    "#didomi-notice-disagree-button", ".didomi-continue-without-agreeing",      // Didomi
    "#truste-consent-required",                                                 // TrustArc
    ".osano-cm-denyAll", ".osano-cm-deny",                                      // Osano
    ".cky-btn-reject",                                                          // CookieYes
    ".cmplz-deny",                                                              // Complianz
    ".iubenda-cs-reject-btn",                                                   // iubenda
    "#cookie_action_close_header_reject", ".cli_action_button.wt-cli-reject-btn", // Cookie Law Info
    "#cn-refuse-cookie",                                                        // Cookie Notice
    "[data-cookiefirst-action=\"reject\"]",                                     // CookieFirst
    "[data-tid=\"banner-decline\"]",                                            // Termly
    ".cc-deny", ".cc-btn.cc-deny",                                              // Cookie Consent (Osano's older tool)
    "#tarteaucitronAllDenied2",                                                 // tarteaucitron
    ".klaro .cn-decline",                                                       // Klaro
    ".moove-gdpr-infobar-reject-btn",                                           // Moove
    "[data-borlabs-cookie-actions=\"accept-only-essential\"]", "a._brlbs-refuse-btn", // Borlabs
    "#cookiescript_reject",                                                     // CookieScript
    ".ch2-deny-all-btn",                                                        // CookieHub
    "#axeptio_btn_dismiss",                                                     // Axeptio
    ".trustarc-banner-container #truste-consent-required",
    ".sp_choice_type_13",                                                       // Sourcepoint "reject all"
    ".fc-cta-do-not-consent",                                                   // Google Funding Choices
    "#ppms_cm_reject-all",                                                      // Piwik PRO
    "#uc-btn-deny-banner"                                                       // Usercentrics (older)
  ];
  const SHADOW = [["#usercentrics-root", "[data-testid=\"uc-deny-all-button\"]"], ["#usercentrics-cmp-ui", "#deny"]];
  function visible(e) {
    if (!e || e.disabled) return false;
    const r = e.getBoundingClientRect(), s = getComputedStyle(e);
    return r.width > 4 && r.height > 4 && s.visibility !== "hidden" && s.display !== "none";
  }
  function find() {
    for (const s of BUTTONS) for (const e of document.querySelectorAll(s)) if (visible(e)) return e;
    for (const [host, s] of SHADOW) {
      const h = document.querySelector(host), root = h && (h.openOrClosedShadowRoot || h.shadowRoot);
      const e = root && root.querySelector(s);
      if (visible(e)) return e;
    }
    return null;
  }
  let pressed = 0, waiting = 0, stop = 0, watcher = null;
  function end() { if (watcher) watcher.disconnect(); watcher = null; clearTimeout(waiting); }
  function look() {
    waiting = 0;
    const e = find();
    if (!e) return;
    // A tool that ignores the press must not be pressed for ever.
    if (++pressed > 3) { end(); return; }
    e.click();
  }
  function soon() { if (!waiting && watcher) waiting = setTimeout(look, 300); }
  watcher = new MutationObserver(soon);
  watcher.observe(document.documentElement, { childList: true, subtree: true, attributes: true, attributeFilter: ["class", "style"] });
  soon();
  clearTimeout(stop); stop = setTimeout(end, 20000);     // notices come early; do not watch the page for ever
})();
