# Nepal Browser GeckoView RC8: Extreme fingerprint protection

Separate signed test candidate (build 41). Based on the Clean Exit RC7 source, with the same GeckoView 162 dependency. Regular WebView, website downloads and the automatic Gecko channel are not changed by this candidate.

## Use and trade-offs

In Settings → Privacy & local data, under Fingerprint protection, leave Strict enabled and turn on **Extreme fingerprint protection (test)**. Read the engine status, then reopen your test tabs. Extreme is off by default and requires Strict. Turning off Strict turns off Extreme too. Turning only Extreme off restores the previous Strict targets. It is neither the *Extreme* Shields ad-filter level nor Hardware API lockdown. Shields, HTTPS-only, DNS, and permission preferences are separate; nothing new is sent to an external service by the switch.

| Surface | Requested from Gecko in Extreme |
| --- | --- |
| Input | Reduce variation exposed by pointer/keyboard events, touch point count, and gamepad APIs. Select the fixed multitouch target rather than combining it with the Android tiered default. Games, input-heavy apps, and device controls need testing. |
| Display metadata | Mask window and inner-screen coordinates and reported color depth. This does not bucket the viewport, resize pages, or implement Tor letterboxing. |
| Browser/runtime | Normalize the navigator build ID, request reduced timer precision and limit exposed network-connection hints. Some targets already exist elsewhere in Gecko; enabling a target is not proof that every API changes on Android. |
| Inherited from Strict | Existing native canvas and WebGL targets, generic renderer controls, fixed reported CPU count, strict tracking and first-party-only storage. RC7’s explicit Clear and exit stays available. |

Requests and configuration readback are verified separately from actual browser signals. If an engine setter fails, the app attempts to restore the previous override and private-mode settings. If rollback cannot be confirmed, the status says configuration is unverified. The app does not report any privacy score. The site can still see your IP and recognize a login, and the app lacks Tor Browser’s user population. More filters or masks do not guarantee a less unique fingerprint.

## Upstream ideas adopted, retained, or not imported

- **Brave:** keep Shields and native canvas/WebGL variation where already configured. Do not clone Brave's Chromium fingerprinting implementation or substitute a fabricated desktop identity.
- **Firefox:** keep Gecko tracking protection and partitioning in Compatibility. Strict uses its existing stronger third-party storage policy. Gecko patches arrive through signed APKs; this candidate itself is not an engine update.
- **LibreWolf:** keep RC7's opt-in local-data cleanup. Do not copy the desktop Safe Browsing default or bundle a new extension without testing it in GeckoView. HTTPS-only is already available separately.
- **Tor Browser and Mullvad Browser:** use selective native standardization, not Tor network routing, circuit isolation, NoScript, letterboxing or a claim of Tor/Mullvad fingerprint equivalence. Leave the website timezone, language, layout, theme and reduced-motion settings alone rather than trading calendar accuracy or accessibility for a test score. Font, GPU and viewport uniformity are outside this release.

### Source of target names

[Firefox 162 source target list](https://github.com/mozilla-firefox/firefox/blob/FIREFOX_162_0_RELEASE/toolkit/components/resistfingerprinting/RFPTargets.inc) and [Android defaults](https://github.com/mozilla-firefox/firefox/blob/FIREFOX_162_0_RELEASE/toolkit/components/resistfingerprinting/RFPTargetsDefault.inc). [GeckoView API](https://mozilla.github.io/geckoview/javadoc/mozilla-central/org/mozilla/geckoview/GeckoRuntimeSettings.html) documents string overrides. [Tor Browser's fingerprinting protections](https://support.torproject.org/tor-browser/features/fingerprinting-protections/) and [LibreWolf features](https://librewolf.net/docs/features/) describe desktop policies, not Android guarantees.

## Test before promotion

On the S24 Ultra and Pixel 6 Pro, export bookmarks. Install over a same-signer recent Gecko preview without uninstalling. Check Strict → Extreme → Strict → Compatibility, across fresh regular/private tabs and after restart. Do not use a sensitive login for the test. Compare touch point count, keyboard shortcuts, gamepad behavior, reported screen coordinate/color fields, timer behaviour, canvas/WebGL and cross-site storage. Test local dates, playing media, opening forms, accessibility and sign-in compatibility. Compare repeat visits and different test origins before drawing fingerprint conclusions. Recheck that regular Exit and confirmed Clean Exit still behave as documented. Configuration and automated regression results alone do not verify on-device effectiveness.
