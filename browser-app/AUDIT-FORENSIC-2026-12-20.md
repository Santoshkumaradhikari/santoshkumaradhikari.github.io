# Nepal Browser forensic audit (20 Dec 2026)

Scope: the regular WebView edition (public Beta 28, build 46, plus HEAD, which is the Beta 32 candidate), the GeckoView preview 0.3.16, every APK linked from /browser/, the website pages and the release workflows.
**Snapshot note:** the review was made on a local checkout 120 commits behind main (as of 17 Dec: regular Beta 28 public, GeckoView 0.3.16). Main has since moved on: GeckoView 0.3.26 RC builds up to build 38, regular Beta 35 candidate. Findings F1, F2 and F4 were rechecked against main on 20 Dec and still apply. The other findings were not rechecked.

Method: hash and signature checks on every published APK, manifest dumps, a manual review of the high-risk code paths, the standalone Java checks, and a check of upstream engine versions. No device testing. The Node test suites were not run because Node is not installed on this machine.

## What was verified

| Check | Result |
|---|---|
| 47 regular APKs in /browser/ and /browser/versions/ | Every SHA-256 appears on /browser/index.html. No duplicate files. |
| Regular signer | All 47 signed with `1d0655e2…be43e5` (CN=Nepal FM Radio), v2+v3 schemes verified |
| Live regular APK | `/browser/nepal-browser.apk` = beta.28, build 46, `f066abf1…6eb26f`. Not debuggable. `allowBackup=false`. Only the launcher activity is exported. |
| Gecko 0.3.16 (GitHub release) | `21b537d8…8ded6b` matches the page and GitHub's asset digest. Signer `b3c4d2bd…ada162` matches the stable preview key. Not debuggable, arm64-v8a, minSdk 26. |
| TLS | `onReceivedSslError` always cancels. Mixed content is `NEVER_ALLOW`. |
| File access | Off for all tabs. Turned on only for a tab that shows a saved `files/offline/<digits>.mht` (path canonicalised) and turned off again on navigation |
| Intents | Incoming VIEW intents: http/https with a host only. `intent://` uses only an http(s) `browser_fallback_url`. External schemes are limited to tel/mailto/sms/geo/market and need a user gesture in the selected tab. |
| Privileged panel (`NB` bridge) | Loads only `file:///android_asset/`. Every `innerHTML` sink escapes page-derived titles and URLs (`esc`, `hl`). `Store.q` escapes quotes, `<`, control characters and U+2028/9. |
| Bookmark import | Content URIs only. http(s) URLs only. |
| Private tabs | Separate WebView profile (`MULTI_PROFILE`), refused if unsupported, profiles swept at startup. Not saved in history or session restore. |
| Updater (`VerifiedUpdate`) | HTTPS with no redirects, 16 MiB cap. Pins the signer, package and a higher version code. The user saves the APK through SAF before installing. |
| SponsorBlock | Sends only a 4-hex SHA-256 prefix. Disclosed in privacy.html. |
| Analytics | No analytics or crash SDK in either app. Crash reports are local and copied only by the user. Gecko `consoleOutput(false)`, remote debugging left at its default (off). |
| Standalone checks run | PiP lifecycle: 21/21 passed. Downloads action policy: 14/14 passed. |

## Findings

### F1 · Medium · GeckoView engine is one build behind
`gecko-preview/app/build.gradle` pins `geckoview:162.0.20261204170453`. Mozilla Maven's latest release is `162.0.20261214154921` (published 14–15 Dec). Gecko engine fixes reach users only when the preview is rebuilt.
**Fix:** bump to the latest 162.0 build, rebuild 0.3.17 and repeat the signer and debuggable checks. Recheck before each preview release.
**Status (20 Dec):** still open. Main and the Shields RC5 patch (0.3.26, build 38) still use `162.0.20261204170453`. Releases are cut by per-RC workflows that apply a patch, so the bump belongs in the next RC (build 39 or later), not in a plain `build.gradle` edit. A local build of the 0.3.16 source on the new engine compiled cleanly.

### F2 · Medium · The public regular build can no longer be reproduced from HEAD
`verify-release.sh` compiles HEAD with build 46 and version 1.9.0-beta.28 and compares the result with the published APK. HEAD is the Beta 32 candidate: its manifest adds `REQUEST_INSTALL_PACKAGES`, and the published build 46 manifest does not have it. The script therefore fails at the payload comparison. Regular builds had no git tags.
**Fix:** tag the build 46 source and run `verify-release.sh` from that tag. Tag every future regular release, as is already done for Gecko.
**Status (20 Dec):** fixed. Running `verify-release.sh` (without the Node steps) at commit `7407930` rebuilt all 39 payload entries identically to `f066abf1…`, and 465 Java checks passed. Annotated tag `nepal-browser-beta28-build46` → `7407930` pushed. The README and a guard in `verify-release.sh` now point to the tag.

### F3 · Low–Medium · One signing key covers four apps
The browser, Nepal FM Radio, Radio Patro and the Stream cast preview are all signed with `1d0655e2…` (CN=Nepal FM Radio). The key is also in CI as `NFM_KEYSTORE_B64`. If it leaks, someone could ship updates for all four apps. No `sharedUserId` is declared, so the apps cannot read each other's data.
**Fix:** keep the key, because changing it would break updates. Put the CI secret behind a protected GitHub Environment that needs manual approval. Consider APK Signature Scheme v3 key rotation (`apksigner rotate` with a lineage) to give the browser its own key.

### F4 · Low · Gecko workflow exposes signing secrets on pull-request builds
`browser-gecko-preview.yml` sets `GECKO_PREVIEW_KEYSTORE*` in the step's `env` for every event. On `pull_request` the script skips signing, but Gradle still runs the PR's build code with those variables set. PRs from forks get no secrets. PRs from branches in this repository do. The top-level `contents: write` also applies to PR runs.
**Fix:** move the secrets into a step guarded by `if: github.event_name != 'pull_request'`. Set the default to `contents: read` and grant `write` only to the publish job.
**Status (20 Dec):** fixed on main. PRs run a separate unsigned build step with no secrets. The workflow default is `contents: read`. A new `publish-preview` job, limited to main, is the only job with `contents: write`, and it downloads the verified artifact.

### F5 · Low · CI supply chain
Actions are pinned by tag (`actions/checkout@v4`, third-party `android-actions/setup-android@v3`, `gradle/actions/setup-gradle@v4`), not by commit SHA. `json-20240303.jar` is downloaded without a checksum (it is used only by the tests). The WebKit AAR and the engine inputs do have pinned hashes.
**Fix:** pin actions to full SHAs and check the jar's SHA-256.

### F6 · Low · `NBMedia` bridge is reachable from every frame of every page
`addJavascriptInterface` is not limited to an origin, so any frame, including cross-origin ads, can call `NBMedia.state`. The call is rejected unless it carries the tab's random 36-character ID. That ID is inside the injected script, so the page's own script may be able to recover it (the README acknowledges this). The bridge can only report media state. The worst case is a fake notification title or play/pause state, or triggering the PiP flow.
**Fix (optional):** move to `WebViewCompat.addWebMessageListener` with a per-document port, or keep the bridge and treat the title as display-only (as it is now).

### F7 · Low · Older risky builds are still one tap away
/browser/ still links every old build. GeckoView 0.1.0–0.3.11 predate the first non-debuggable build (0.3.12). In regular betas before 10, private tabs shared regular storage, and builds before Beta 9 passed cookies to the download manager. privacy.html explains this, but the download list does not warn next to each link.
**Fix:** move the debuggable Gecko builds and the pre-Beta 10 builds to an archive page with a warning, or remove them.

### Informational
- **Cleartext:** `usesCleartextTraffic=true` (regular) and Gecko `ALLOW_ALL` are deliberate for the HTTP fallback after HTTPS-first. They are documented.
- **`localHost()` gaps:** 169.254/16, 100.64/10 and IPv6 ULA or link-local addresses are not treated as local, so HTTPS-first tries to upgrade them. This affects usability, not security.
- **Old media engine:** ExoPlayer 2.13.3 (2021, deprecated) is in Gecko, and an ExoPlayer core built from SmartTube is in the regular edition. Both are used only for opt-in direct links. Plan a move to Media3.
- **Saved pages:** saved MHTML pages open with file access on. Chromium does not run scripts in MHTML, and file-URL cross-access stays at its default (off).
- **Stray file:** `browser/index-backup.html` is untracked and not deployed. Delete it or add it to .gitignore so it is never published by accident.
- **History:** commit `58744ad` (14 Dec) reverted a withdrawal of all Android downloads. Every current file matches the page hashes, so the restored files are intact.

## Not covered
Device behaviour (PiP, downloads, sign-in), the Node suites (no Node installed), the full Checks.java suite (needs the WebKit and engine downloads), a line-by-line review of the 4,000-line Gecko activity, and GeckoView Safe Browsing configuration.
