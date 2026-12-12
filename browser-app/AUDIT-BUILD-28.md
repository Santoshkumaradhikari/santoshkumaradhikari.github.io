# Nepal Browser 1.9.0 Beta 10 • build 28

12 December 2026 · Upgrade from Beta 9 · Android API 21 minimum, target 34

This is a signed beta. The tests verify policy, media helper behavior, packaging and reproducibility. The Android rendering and lifecycle scenarios below still need a working device.

## Changes and limits

| Area | Change | Remaining verification or limitation |
|---|---|---|
| YouTube full screen | media.js prefers media inside the actual full-screen element, avoids collapsed duplicate players, suppresses recognised ambient layers and repairs zero-size or offscreen video boxes. Exit clears the overrides. | WebView compositor output, changing YouTube markup and cross-origin frames require device testing. Site-only controls skip browser sizing. |
| Picture-in-picture | PipPlayback allows one late retry per unexpected playing-to-paused transition even without a resize callback. Three attempts per minute remain the ceiling. Deliberate pauses, seeking, ended and failed media are protected. | Android may not identify the reason for a pause. A player or OS pause may be misclassified. |
| Pinch | One queued draw per frame, finite positive scale steps, snap to Fit near 100%, stale callback checks and native fallback for missing CSS scale support. | Test physical two-finger input, controls and distortion at rotation boundaries. |
| Private storage | PrivateSession binds a fresh AndroidX WebKit profile before use, including popups and renderer replacement. No shared-profile fallback. Close all private tabs to end the session. Screenshot protection is requested for private tabs and the tab list containing them. | Private mode requires multi-profile support. Profile deletion may be asynchronous or deferred to a later process. Bookmarks, app settings, diagnostics, system services and the network remain outside this boundary. Old shared cookies survive upgrade until cleared. |
| Dangerous sites | Return to safety when WebView reports a threat and ask before visiting HTTP following a failed automatic HTTPS upgrade. | Detection depends on WebView and Safe Browsing settings. This is not HTTPS-only browsing. |
| Pro Max | Canonical host comparison including international and trailing-dot hosts, a domain boundary check and support for TrackerDB third-party option aliases. Reuse a single rule snapshot and normalized URL in the request path. | Filtering covers a subset of rules. An increase in parsed domains does not measure protection or false positives. |
| Resources | Release elevated renderer priority after playback, allow hidden inactive renderers to be reclaimed and skip redundant zoom draws and per-host numeric regex checks. | No measured RAM or battery savings. Under pressure, a background tab may need to reload. |
| Recovery | Debounced regular URL snapshots include the selected regular tab. Renderer failures use monotonic timing, discard stale file and error state and stop repeated background reloads. | Restores URLs only when enabled. Unsaved forms, scroll position and media position may be lost. |
| Updates | Settings → About → Check for signed update retrieves the canonical APK on demand over HTTPS, rejects redirects and checks package, pinned signer and a strictly higher version before offering export. No silent installation. | Android handles installation. Check is limited to 16 MiB. A future signer rotation needs a planned migration. |

## Release checks

- APK SHA-256 `b111bb0122b1492c3aeea541c8bee289cfb917907702ad710410207eddec3519`
- Certificate SHA-256 `1d0655e2b2e940ce23a5794670561392816230f751d561907a5b6bcfa9be43e5`
- Run `bash browser-app/verify-release.sh` as described in README.md. 159 Java assertions and 80 media assertions passed. An additional sample check parsed 2,221 eligible TrackerDB domains. Both download paths contain the same signed bytes. All 33 rebuilt payload entries matched. The build reports compile-time annotation and deprecated API warnings.
- AndroidX WebKit 1.12.1 is fetched from Google Maven with a pinned checksum in webkit.sh. The Apache license is included in the APK.
- No device was attached. The emulator exited before boot. Desktop Chromium-family launches failed before the pixel test could execute. No device pass, battery benchmark or independent certification is claimed.

## Device acceptance checklist

1. Update over build 27 and confirm PIN-free start and bookmark retention. With a regular tab signed into a test site, confirm a private tab starts signed out. Check cookie and local storage separation in both directions. Close every private tab and repeat after restart. Check the unsupported-profile message on an older WebView.
2. Use one YouTube watch URL. Confirm moving frames, captions, menu access and correct Fit in both orientations. Pinch in and out, release near 100%, switch Crop and Stretch, exit and re-enter. Repeat with site controls only.
3. Test Home and full-screen PiP separately. Wait ten seconds, drag without resizing, resize, deliberately pause, drag, resume, take a call and close PiP. Verify no spontaneous resume after intentional pause and no audio after close.
4. Select a middle regular tab, wait two seconds, restart and compare with restore disabled. Test memory pressure with a playing and several sleeping tabs. Compare memory and battery over equal playback intervals.
5. Check the current signed release returns the same-build message. On a future signed newer build, check save, cancel, manual installation and preservation of data. Check failed downloads and offline operation.
