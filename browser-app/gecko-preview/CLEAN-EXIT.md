# Nepal Browser GeckoView: Clean Exit RC7 candidate

**Baseline:** signed Engine RC6, build 39, integrated source c4c021caeb5507919321ad8c2089c57f931160f6. **Candidate:** build 40, Android 8+ ARM64; same Gecko dependency. Regular WebView and the automatic feed are outside the change. Inspired by [LibreWolf's local-data policy](https://librewolf.net/docs/features/), not a LibreWolf port.

## What changes on your phone

| Control | Browser data removed | What is kept |
| --- | --- | --- |
| Exit (cleanup setting off, still the default) | Nothing is removed as part of Exit. | Your usual history and tab-restore choices. |
| Clear data when I exit (opt-in) | Browser cookies, site storage, authentication sessions, cache and history. The browser waits for the local preference write and Gecko's cleanup callback. | Open-tab addresses still follow Restore tabs. Bookmarks, downloads, and saved offline pages stay. |
| Privacy & local data → Clear and exit… (one-time, confirmed) | Same as above, plus addresses saved for tab restore. May sign you out. | Bookmarks, downloads, saved offline pages and settings. |

This workflow closes tabs before clearing to stop the tab from repopulating its storage during cleanup. If a new-window handoff is still underway, the app asks you to try again. No default starts deleting data; no deletion is triggered by upgrading. If cleanup is taking longer than 15 seconds, the app says it has not been confirmed and lets the user exit without waiting. Failure is reported, not treated as success. Source-level tests exercise these transitions.

This is an in-app **Exit** feature. Android may kill the process without letting it run: swiping away or force-stopping is not a cleanup method. This does not wipe Android-wide data, files downloaded to your phone, external apps, website-side logs, IP addresses, or saved browsing activity kept by signed-in services.

## What was deliberately left alone

- **HTTPS-only:** RC6 already offers Gecko HTTPS-only and enables HTTPS-first by default. Keep the stronger mode available without forcing it on local HTTP devices. Neither mode makes a malicious HTTPS site trustworthy.
- **Fingerprinting:** Keep the existing Strict mode and do not force Hardware API lockdown. Disabling WebGL/Web Audio across the board can break websites and is not a shortcut to anonymity.
- **Blocking and threat protection:** Keep current Shields and Safe Browsing defaults. Do not disable Safe Browsing just to mirror a LibreWolf default. Do not claim bundled uBlock Origin or promise full YouTube in-stream ad blocking.
- **Updates:** No signer, package ID, Gecko dependency, regular browser download, or automatic update feed changes are required for this source change. A signed build must still pass metadata and lint checks before it is offered.

## Release checks and phone smoke test

Automated checks: clean-exit Java fakes, Privacy Centre and grouping, Gecko stability, ad controls, media helpers, and session ownership. These do not simulate Gecko clearing storage on a real handset.

On a test profile, export bookmarks first. Use a non-sensitive test site with a cookie, local storage and several navigations. Test normal Exit (setting off), opt-in Exit, one-time Clear and exit, and Cancel. Reopen and verify the affected data is gone, tab restoration matches the chosen mode, and bookmarks, Downloads and offline pages remain. Test signed installation over RC6 without uninstalling, rotate during cleanup, test leaving the app while the progress message is visible, and verify that the signed-in session and browse history are not unexpectedly lost on normal Exit with the toggle off. Run on S24 Ultra and Pixel 6 Pro before promoting.
