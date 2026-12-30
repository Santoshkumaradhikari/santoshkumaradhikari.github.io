# The 0.4.1 audit, answered for 0.5.1

What was done about each of the 25 findings and 50 features. "Emulator" means the automatic test on an Android 14
emulator; results are in the release files `device-results-standard.json` and `device-results-lab.json`.

## Findings

| ID | Finding | Now |
|---|---|---|
| NB-01 | Manual security updates | Checks once a day by default; verifies SHA-256, app name, build number and signer; Android still asks before installing |
| NB-02 | Black screen after fast floating-video changes | 104 fast returns in the regular app and 24 in Lab on the emulator, none lost |
| NB-03 | HTTPS-only off | On by default, with an explanation when a site has no secure version |
| NB-04 | Cleartext traffic allowed | Off in the manifest. Pages follow HTTPS-only instead, because the manifest setting does not cover the engine |
| NB-05 | Tor without a leak test | Tested on the emulator with a recording proxy. **Not tested on the real Tor network or a real phone** |
| NB-06 | WebRTC leaks unverified | Emulator: no own address shown to pages |
| NB-07 | Fingerprint resistance not compared | Readings of the recommended and strongest settings are published. **No comparison with other phones or browsers** |
| NB-08 | Policy described accounts | Policy rewritten for the current apps; old account text is marked as history |
| NB-09 | Synchronous JavaScript bridge | Hardened: only the app's own page, only known switches, no network or files. **Still synchronous; not rebuilt** |
| NB-10 | No independent review | **Still open.** Nobody can do this for their own work |
| NB-11, NB-22 | No repeatable blocking test | Script and results published; hosts chosen by hand, counted outside the app |
| NB-12, 13, 14 | YouTube, Facebook, Instagram ads | Rules are tested on saved page structures. **Not verified with signed-in accounts** |
| NB-15 | Battery use | **Not measured**; an emulator cannot show it |
| NB-16 | Memory with many tabs | Measured with 24 opened tabs, on the emulator only |
| NB-17 | Old WebView edition | Download page and policy say what it lacks and when not to use it. Its own code is unchanged |
| NB-18, 19 | Lab and regular paths differ | Both updates are published together and explained on the page |
| NB-20 | Private data deletion | Emulator: after closing, no trace of a private tab's markers in the app's files |
| NB-21 | Hardware lockdown | Emulator: no WebGL and no web audio in pages |
| NB-23 | Requests without a page address | Checked as third-party requests from an unknown page |
| NB-24 | No patch time published | Aim published on the security page; a daily check opens an issue when Mozilla has a newer engine |
| NB-25 | Many editions in one policy | One part per current app, history separate |

## Features

**Was there before, checked again:** 1 network blocking, 2 cosmetic filtering, 3 procedural filtering, 4 first-party
filtering, 5 CNAME check, 6 regional lists, 8 element picker, 9 forget a site when it closes, 10 Shields per site,
14 separate storage per site, 15 canvas noise, 17 common user agent (Strict engine protection), 18 levels, 20 outside
apps blocked in Tor tabs, 23 WebGL lockdown, 24 audio noise and lockdown, 25 processor count, 26 no device memory,
27 sensors off, 32 no usage statistics, 33 cookies separated per site, 34 storage separated per site, 35 link cleaning, 38 encrypted
DNS choice, 40 suggestions from this phone only, 41 one-tap clearing, 43 dashboard, 46 email trackers (Shields
Aggressive and above), 47 Global Privacy Control.

**Repaired in 0.5.1:** 11 and 12 Tor tabs and their lookups, 15, 23 and 24 page errors from the noise script, 38 DNS choice,
and site parts that the engine's widest list blocked by default (Google Fonts, script libraries, maps, video players).

**Changed or new in 0.5.1:** 7 lists you added refresh weekly at every level, 13 safer video-call addresses by profile,
16 rounded page size, 19 New identity, 21 time zone, 22 fonts, 28 screen details, 29 three profiles, 30 private tabs by
default, 31 HTTPS-only by default, 36 page address trimmed for other sites, 37 no early connections, 39 permissions end
after a day, 42 clear after 30 minutes away, 44 site privacy report, 45 cookie notices answered with Reject, 48 Mojeek
and Qwant search, 49 lock for private tabs, 50 Restore recommended protection.

**Limits.** No browser can promise zero ads or zero tracking. Ads that come from the same servers as the page, creator
sponsorships and posts that look like ordinary posts can remain. Feature 16 is an app frame around the page, not Tor
Browser's own method. Feature 45 covers common consent tools, not every notice.
