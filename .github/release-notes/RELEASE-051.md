**Protection profiles, a lock for private tabs, automatic "Reject" on cookie notices, and downloads that continue after a broken connection.**

Android 8 or newer, 64-bit ARM phone. About 103 MB.

## Install or update

- **From 0.4.1 or 0.5.0:** Settings → About → Check for signed update. Or download `nepal-browser-0.5.1.apk` below and open it.
- **Lab** is a separate test app with stricter defaults: `nepal-browser-lab-0.5.1.apk`.
- Export your bookmarks first. Do not uninstall the old version, because that deletes your data.

## New

- **Profiles.** Standard (recommended), Strict and Extreme in Settings → Privacy. You can still change every switch.
- **Restore recommended protection** puts everything back in one tap.
- **HTTPS-only** is on by default, with an explanation when a site has no secure version. If you had chosen a setting yourself, it is kept.
- **Cookie notices:** presses Reject on common consent tools. It never presses Accept.
- **Private tabs:** an optional lock (fingerprint, face or PIN), an option to open every new tab as private, New identity, and clearing after 30 minutes away.
- **Less to recognise your phone by:** optional UTC time zone, hidden screen details, fewer visible fonts and a rounded page size.
- **Harder to attack:** an optional hardened engine without WebAssembly and run-time compiled code.
- **Fewer background connections**, and other sites no longer learn the exact page you came from.
- **Permissions** you give a site end after a day.
- **Site privacy report** and the search engines Mojeek and Qwant.
- **Downloads** continue after a broken connection. You can pause and resume, also after Android closed the app. Parallel downloads (off by default) use up to four connections for large files. All of this works only where the site allows it.
- **Updates:** the browser looks for a newer signed version once a day. You can turn this off.

## Repaired

- **Tor private tabs did not open pages** after a normal start, because the engine's DNS setting could not be confirmed. They stayed blocked rather than leaking.
- **DNS choices** (Quad9, Cloudflare, system) failed for the same reason.
- **Ordinary parts of websites were blocked by default:** Google Fonts, shared script libraries, maps, YouTube and Vimeo players, and Google sign-in on other sites. Only the Extreme level blocks them now.
- **The app could close by itself** when Google Play services restarted, because it borrowed an emoji font at every start.
- **Canvas, WebGL and web audio** could fail on pages because of the browser's own fingerprint protection.
- **Filter lists** that could not be downloaded at the start are asked for again while the browser is open.
- The Cast button setting was read differently by two parts of the app.

## Tested

On Android 14 emulators, both editions; starting, tabs and downloads also on Android 8 and 10.

| Question | Result |
|---|---|
| Does the app come back after quickly leaving and reopening it during a video? | Yes: 104 of 104 tries (Lab: 24 of 24). |
| Does the video look right after the floating window and after turning the phone? | Yes. |
| Does it survive 24 tabs, low memory and 4,500 random taps? | Yes, without a crash. The last page came back after a restart. |
| Do private tabs leave traces? | No. A page saved a marker in every way it could. After closing, no app file contained it. |
| Do Tor private tabs stay inside Tor? | Yes. All connections and site names went through the stand-in proxy, each site on its own route. With the proxy gone, nothing loaded. |
| Do video calls show the phone’s network address? | No address of the phone was visible to the page. |
| Do other sites learn the page you came from? | Only the site’s name, not the page. |
| Are cookie notices answered? | Yes, with Reject, on the test notice. Not at all when the switch is off. |
| Does the private-tab lock hold? | Yes. Cancelling, or leaving and coming straight back, kept the tabs covered. The PIN opened them. |
| Do downloads continue? | Yes: after three cut connections, after Android closed the app, and with parallel connections. The files were identical to the originals. |
| Do pages still work with fingerprint protection? | Canvas, WebGL and web audio worked with the recommended settings. |
| Does hardware lockdown work? | Yes. Pages had no WebGL and no web audio. |
| Does it run on older Android versions? | Android 8 and 10: starting, 24 tabs and downloads passed on emulators. |
| How much memory does it use? | About 1.4 GB with 24 tabs opened, on the emulator. |
| Which servers does the app contact by itself? | After a first start with no page open: api.github.com, content-signature-2.cdn.mozilla.net, firefox-settings-attachments.cdn.mozilla.net, firefox.settings.services.mozilla.com, safebrowsing.googleapis.com. They serve updates, security lists and Safe Browsing. |

**Ad and tracker blocking**, counted by a proxy outside the app:

| Shields level | Ad and tracker hosts stopped (chosen by hand) | Stopped from DuckDuckGo's public tracker list | Ordinary hosts still reachable |
|---|---|---|---|
| Off | 0 of 112 | 0 of 300 | 39 of 39 |
| Standard, recommended | 112 of 112 | 244 of 300 | 39 of 39 |
| Maximum, with downloaded lists | 112 of 112 | 274 of 300 | 39 of 39 |

The browser does not use DuckDuckGo's list, so that column is the more independent measure. None of this covers ads that come from the same servers as the page.

## Not verified

- Real phones, a real Chromecast, and battery use.
- Removal of ads inside YouTube videos, and of sponsored posts on Facebook and Instagram when signed in.
- The real Tor network. The test used a stand-in for Orbot that records every connection.
- An independent security review has not been done.

No browser can promise zero ads or zero tracking. `AUDIT-051.md` answers each of the 25 findings and 50 features of the 0.4.1 audit.
