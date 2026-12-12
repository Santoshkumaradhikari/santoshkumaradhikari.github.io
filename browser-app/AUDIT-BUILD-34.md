# Nepal Browser Beta 16 · Build 34 · 12 December 2026

The signed APK has SHA-256 117e14a0f62d899ab3596b27ed7cb2ddca662ab34840408b4970bc5131a67154.

## What to try

1. Choose Maximum or higher for type-specific subscriptions. Check Settings for failed downloads. The browser keeps the existing protection level on upgrade.
2. Tap Shields on a page to inspect blocked hosts. Use Block exact hosts to block a particular subresource host with Shields enabled. The editor in regular tabs applies to all tabs and native playback. It does not block main-frame navigation. Use the ten-minute tab pause to test a broken page. Reload to restore visual rules after the timer expires.
3. Hide an element, tap the page and use Undo hide if needed. The picker is temporary and requires JavaScript. It avoids forms and video controls. It does not prevent network downloads. Up to 20 hides can be undone.
4. During an incorrectly detected ad, restore the picture and prior mute state in the menu, full-screen browser tools or the PiP eye action on supported devices. This releases browser masking until the marker clears. Speaker volume is unchanged. Use Replay sponsor to return to the last skipped range.
5. If a filter update causes failures, use Roll back when a previous copy exists. This suspends automatic updates to that source. Use Update to resume. Backups use additional device storage.

## Audit follow-up

| Previous audit items | Build 34 changes | Remaining limits |
|---|---|---|
| 1–9 | Request masks for images, scripts, audio/video, CSS, fonts, frames and objects. Type exclusions and exceptions. Bounded conversion of simple literal, anchored and dot-star expressions into the existing matcher. | WebView must expose the destination. Unknown types skip scoped rules. Full ABP, AdGuard, uBO, XHR classification, arbitrary regex, scriptlets and procedural filters are incomplete. |
| 10–20 | Additional CSS parent matching for selected YouTube cards, manual element picker, exact-host rules and optional blocking of new windows even after taps. | No general HTML rewriting, Shadow DOM or cross-origin frame coverage, service-worker, WebSocket, redirect-chain or CNAME guarantees. |
| 21–40 | Active Shorts selection, marked ad recognition, live page player preference, restoration and sponsor replay. | Detection depends on player markup. Consecutive breaks, Music, embeds and live feeds need device testing. No extra community categories, voting, general countdown or guaranteed skipping. |
| 41–60 | Restore controls apply to recognised Netflix web breaks too. Native player supplies media type to filtering. | Netflix recognition remains experimental. No signed-in stream tests, dedicated support for other services, DRM changes, full VAST/VMAP handling, DASH or direct Cast sender. Stitched ads can remain. |
| 61–80 | Tab-local script and third-party cookie restrictions plus additional URL tracking tag removal. Stronger global restrictions take precedence. | No comprehensive fingerprint resistance, WebRTC controls, DNS implementation, full storage partitioning, consent rejection, tracker attribution or independent privacy certification. |
| 81–100 | Bounded per-tab blocked-host diagnostic log, manual pause, deduplicated site selectors, compact image-host index and one-step rollback. | No complete request inspector, automatic breakage detection, arbitrary subscription imports, provider signature coverage, incremental updates or measured battery, bandwidth or device savings. |

## Tests and evidence

Run bash browser-app/verify-release.sh from the repository root with the README dependencies. The suites use desktop Java, simulated media elements and a simulated Shields panel. The release verifier compares a clean unsigned build to the signed payload.

Replayed 29 archived source snapshots and 12 referenced uBlock files from the Build 33 investigation in a desktop JVM with a 192 MiB heap cap. This is not an Android memory benchmark. The existing 33 illustrative URLs across six enabled levels kept all 198 untyped decisions unchanged. Seven additional resource types were exercised per case. These synthetic decisions cannot estimate live blocking percentages. The network counter includes exact image host fingerprints and rule entries, including exceptions and overlap. The increase does not measure additional ads removed.

| Level | Domain hashes | Network counter | Cosmetic entries | TrackerDB |
|---|---:|---:|---:|---:|
| Standard | 282 | 0 | 0 | 0 |
| Aggressive | 282 | 0 | 0 | 0 |
| Maximum | 396,504 | 40,858 | 80,432 | 0 |
| Extreme | 487,996 | 455,685 | 133,218 | 0 |
| Extreme+ | 490,181 | 463,004 | 142,235 | 0 |
| Pro Max | 490,181 | 463,004 | 142,235 | 2,221 |

No physical device was connected. The emulator exited during startup and the desktop Chromium test could not launch. Live Samsung playback, real YouTube and Netflix sessions, overlay rendering, casting, rollback across app restarts and battery impact remain unverified. Check inline, fullscreen, Home to PiP, rotation, pause, restore and expand on an Android device. Compare ordinary playback and sign-in before and after enabling strict settings.
