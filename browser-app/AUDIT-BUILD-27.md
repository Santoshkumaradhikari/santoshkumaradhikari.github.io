# Nepal Browser 1.9.0 Beta 9 • build 27

12 December 2026 • Android package review and regression report

## Release evidence

The public Beta 8 package matched SHA-256 `5256556164b301953494fd50f0def0534e38efdba1f03fb5a5e33bd2be3b0601`. Rebuilding the baseline matched all 32 payload entries. Build 27 keeps the package identity and signing certificate and requires no browser PIN.

- Beta 9 APK SHA-256 `bccd54e5d9d7c6c1ac71ac473fe9b95b371d3e424a97f3e787ef902131aaf20e`
- Signing certificate SHA-256 `1d0655e2b2e940ce23a5794670561392816230f751d561907a5b6bcfa9be43e5`
- Minimum API 21, target 34. Review covered the source and APK payload. Android System WebView, website code and the operating system are separate dependencies.

## Findings and changes

| Priority | Location and finding | Build 27 change | Evidence |
|---|---|---|---|
| High | BrowserActivity.saveOffline could create a persistent MHT and offline index entry from a private tab. | Disable the menu action and reject it in Java. Existing files remain until cleared. | Both paths reviewed |
| High | BrowserActivity.download copied WebView cookies into a separate downloader that handles its own redirects. | Omit the Cookie header. Signed-in downloads may fail. Public files remain outside browser storage. | Source review, no network trace |
| High | Client navigation could send app links outside the browser without checking the initiating frame and gesture. | Require a selected foreground tab, main frame and reported gesture for page handoff. Limit schemes to phone, email, SMS, map and market. Use only a validated web fallback for intent links. Legacy callbacks without gesture data block app handoff. | NavigationPolicy checks and source review |
| Medium | A prefix check admitted malformed download addresses and the guessed name was used directly. | Require HTTP(S) with host, valid port and no embedded credentials. Replace separators, control and format characters. Some unencoded international URLs can be rejected. | Java checks including Nepali filename |
| Medium | Removing a list deleted its file but automatic startup or group downloads could immediately restore it. Removal could overlap updates. | Serialize removal with updates and remember exclusions until successful individual download. Show failure on conflict. Prior removals cannot be inferred from missing files. | Shields.remove, downloadAll and download reviewed |
| Medium | Completing a list batch reloaded whichever page was open. | Remove the delayed reload. Refresh an existing page manually to apply cosmetic rules after downloading. | BrowserActivity.getAllLists reviewed |
| Medium | Concurrent blocking increments could be lost. Private browsing contributed to saved aggregates. | Atomic request counts, coalesced UI callbacks, no private additions to four saved counters. Old totals remain until reset. | All increment sites reviewed, no concurrency benchmark |
| Medium | Repeated skips at a seekable boundary could return the same timestamp indefinitely. | First skip clamps to the edge, next skip crosses the gap. | Two new directional media checks |
| Medium | PiP recovery could expire before a resize without a configuration event. | Actual size changes reopen the 3.5-second recovery window. Retain explicit pause handling and three attempts per minute. Movement without a size change may produce no callback. | Logic review and helper tests. Device result pending |
| Documentation | The download page overstated blocking, cookie isolation and deletion guarantees. | Specify shared storage, filter limits, offline restrictions and retained data. | Page review |

## Reproduction and limits

Run `bash browser-app/verify-release.sh` from the repository root with the dependencies in README.md and both APK paths present. It builds an unsigned comparison package, checks 143 Java assertions and 74 JavaScript media assertions, parses the settings script, compares both downloads, checks alignment and signer, and compares each of 32 payload entries byte for byte. The additional external TrackerDB sample check passed with 2,215 eligible domains. This count describes one input file, not blocking effectiveness.

No connected Android phone or working emulator was available. The following checks remain open. A green helper test does not establish that the Android compositor rendered video correctly.

1. Install over build 26. Check bookmarks and PIN-free launch. Use one identical YouTube URL and timestamp for every comparison. Check full screen, captions, settings, two-finger zoom, Fit, Crop, Stretch, rotation and exit. Confirm the actual moving picture remains visible.
2. Enter PiP from Home and the player button separately. After ten seconds drag without resizing, then resize. Verify audio and time advance, pause manually, resize again and verify it stays paused. Check background audio and an incoming call separately.
3. Try offline save and long-press downloads from private and regular tabs. Check offline pages, public Downloads and saved protection totals after restart. Private tabs still share cookies and web storage. Explicit bookmarks and sharing can persist.
4. Remove a list, relaunch on unmetered Wi-Fi, change levels and check it remains absent. Download it individually. Repeat during an update and confirm a retry message. Switch to a form or video during the batch and confirm no late reload.
5. Compare a public file and a login-required download. Check tapped external links with and without a compatible handler. Older Android WebViews may suppress handoffs.

The browser supports selected CSS extensions and selected TrackerDB rules. It does not run general Chrome extensions or guarantee removal of in-stream ads. This is a scoped release review, with no independent certification or claim of complete defect coverage.
