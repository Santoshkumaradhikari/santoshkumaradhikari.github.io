# Nepal Browser · Beta 19 audit and Beta 20 release

Reviewed on 13 December 2026 against [Beta 19, build 37](https://github.com/Santoshkumaradhikari/santoshkumaradhikari.github.io/commit/9d2b097e6c6e147213a4dca2e42880823f14ae24). This is an engineering review of the source, signed packages and simulated behaviour. There was no device image, production crash trace or live ad sample to examine.

Beta 20 · build 38 · Android System WebView
SHA-256 `e564af119d48b2767674a3c627f75c75b2f1023a56b876e86a7add8548e6dac5`

## Findings and corrections

| Area | Beta 19 evidence and practical effect | Beta 20 change and test |
| --- | --- | --- |
| PiP recovery | In media.js, successor ignored a muted preview when the pinned player had sound, but resumePip rejected every active candidate. The new test failed on Beta 19 with that exact state. | Ignore a competing muted video when the pinned player is unmuted. Retain checks for audible playback, user pause, seeking, errors and end of media. Simulated preview and player replacement cases pass. |
| Picture restoration | adStyle included a standalone black filter tied only to the video class. The page could remove its ad marker before the WebView processed cleanup. | Restrict the standalone filter to the Netflix countdown path. YouTube masking needs an active marker. Explicit false Shorts flags do not match the ad attribute selector. Check generated CSS in test-media.cjs. |
| Sound and replacement | A media reset previously waited for a scheduled state report to undo browser-owned muting. A reset element can remain in the page. | Release on emptied, ended or video error. Do not remask a video with no loaded metadata. The simulated reset checks label removal and sound restoration. Keep a user's pre-existing mute. |
| Network filtering | Filters.find returned the first match. A normal match could hide an important parent-domain rule. Shields.allowed also skipped priority checks for built-in matches. | Separate host and token indexes for priority rules. Check them before accepting normal request exceptions. Tests cover parent hosts, third-party matching, types and the built-in path. Site-level allowlisting remains available. |
| URL matching | Shields.adPath considered fragments part of a request path. Fragment text could match an ad filename or hide a real match. A trailing slash could also prevent matching. | Bound matching to the path before either delimiter and normalise one final slash. Tests distinguish real paths, query values, fragment routes and deeper paths. |
| Login links | Tracking cleanup could alter links with OAuth request or renewal fields. | Keep the entire link intact on recognised OAuth tokens, redirect URIs, code challenges and response types. Ordinary link cleanup stays enabled according to the existing switch. |
| Locale | Some filter keywords, hosts and patterns used the device's default lowercasing. | Use Locale.ROOT consistently for the filter parser. |

## Controls reviewed and remaining limits

- BrowserActivity cancels certificate errors and calls backToSafety on Safe Browsing hits. The latter depends on the user's setting and WebView support. HTTPS-first includes a fallback path. It is not an HTTPS-only guarantee.
- PrivateSession uses a separate WebView profile when available. BrowserActivity checks bind failure and excludes private pages from session saving. Profile deletion can be deferred when busy. Disk erasure, system keyboards and device backups were not independently inspected.
- The renderer exit handler, background service, tab sleeping and pause guards were reviewed statically. A background pause can still be ambiguous. No battery, RAM, long-session crash rate or PiP reliability number was measured.
- VerifiedUpdate checks the application ID, a higher version and the pinned signer. Compare the release SHA-256 with the downloaded file. The WebView update path has a 16 MiB size limit and does not install the separate Chromium experiment.
- Network filtering covers intercepted subresources. It cannot guarantee removal of embedded or server-inserted video ads. The browser can hide and mute recognised breaks, which still consume time. Detection depends on site markup. Use Restore picture and sound if masking persists.
- The separate Brave Core build needs a Linux x64 machine. No Chromium binary, signing-key migration or user-data transfer is part of Beta 20.

## Reproduction and release checks

From the project root follow README.md and run `bash browser-app/verify-release.sh`. The script checks compiled PiP manifest flags, rebuilds source and resources, runs Java, JavaScript and panel checks, verifies the signing certificate and compares APK payloads. Run the media suite once directly and once through the WebView report wrapper without counting the same assertions twice. Check every archived APK digest against the website version table.

## Device acceptance still required

Both the existing Pixel 8 virtual device and a fresh API 35 virtual device failed to start here. No physical device was connected. Test on a Samsung phone and a second WebView version. Record version, action and timestamp without collecting private browsing history.

1. Install over Beta 19. Confirm bookmarks and options persist. Check that a private page is absent from history and closed tabs after restarting.
2. Play the same YouTube watch page inline and full screen, press Home, drag and resize, then repeat via the PiP button. Check for 30 seconds of progress. Pause for ten seconds and verify it stays paused. Resume, expand and close.
3. Try a page with a muted preview next to the main video. Repeat with an audible competitor. Confirm recovery never forces simultaneous sound.
4. During a recognised break use Restore. Verify ordinary video returns with sound, and an initially muted video remains muted. Test Shorts, consecutive breaks and player errors.
5. Compare a normal article, login redirect and signed link with Shields on and off. Verify an article with an ad filename in its fragment still loads. If a site breaks, disable the relevant setting and reload.
