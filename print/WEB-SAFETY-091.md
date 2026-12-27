# Document tool safety/recovery candidate — 27 December 2026

No live deployment or existing APK/package/signature change has been made. Candidate source is based on exact previously verified:
- Nepal Scan 0.13.0 source SHA-256 69e73c3377f3ff98675fa20a6dd4253d7a57d89ce8b69425f4645122ebecde30
- Nepal Print 0.9.0 source SHA-256 de4439cd7e5445b64f94df58383e5131c0b8ed183f41ff222d08fe21f5e9d562

## Web-only files
The `print-web-publication/` folder is a staging tree structured to copy atomically into the repository. Every module and CSS uses new -091 URLs; existing 0.9 .apk and source links remain unchanged, and the HTML distinguishes the web patch from the existing Android 0.9.0 preview. Do not replace shared PDF binaries; they already match the verified 0.9 sources. Check main print/index.html against the verified previous live 0616b37179428dbaac9347a402aa43137e782b9f0b41e7e4312e5dd394f8b04a before publishing; if changed, reconcile rather than overwrite. Candidate web source ZIP is included.

**Mandatory pre-publish gates on an environment with real Chromium:** from the Print candidate root, Node 22/24:
```
npm ci
npm install --no-save playwright fake-indexeddb
npx playwright install --with-deps chromium
node tests/print-test.mjs
node tests/safety-recovery.test.mjs
node tests/document-edition.test.mjs
node tests/portfolio-repair.test.mjs
node tests/recovery-storage.test.mjs
node tests/mobile-repair-browser.mjs
node tests/portfolio-repair-browser.mjs
```
Local tests: existing 178 + focused 20 + simulated IndexedDB 10 pass. Real browser rerun blocked locally: Chromium executable missing and Playwright official CDN returned 403. Do not claim new real browser verification until CI or another actual browser passes. After deployment verify every linked -091 file HTTP200 and byte equality and interact with actual web page (synthetic document only). Preserve old assets until validated.

## Android candidates
Both candidate ZIPs contain exact prior release sources plus targeted fixes. Native production keys were not available; old release packages remain unchanged for source/build testing. These existing releases were debug-key signed with different one-off certificates, not suitable for update signing without the original key.

- For Scan, use the published prior workflow’s Java 17/Android SDK 35 environment, `gradle :app:testUhdtestUnitTest :app:lintUhdtest :app:assembleUhdtest`; run `scripts/check-edition-wiring.py`, `scripts/check-big-batch.py`, `scripts/check-tools-centre.py`, `scripts/check-edit-journal.py`, and `scripts/check-edition.py <same-version upstream pdfbox-app.jar>`.
- For Print, use Java 17/Android SDK 35 and run `python prepare-android.py` after web tests, then `gradle :app:testReleaseUnitTest :app:lintRelease :app:assembleRelease` in android. Use original released workflow commands for all additional gates (native bridge, recovery, redaction, OCR).
- Existing app ID and signer cannot be silently migrated. Production signer must be generated/managed as a separate deliberate release with secure secret storage, certificate pin verification, release signing (no Gradle debug signing), documented stable app IDs, and explicit export/import/backup migration from preview apps. If same-ID upgrade is not available, clearly label separate candidate package and require user export first; do not uninstall existing app or infer continuity.
- Android compile/lint/runtime unavailable in current environment, so do not publish a new signed APK claiming verified behavior. Check actual Android process kill/recreation, drawer navigation, permissions and storage exhaustion with synthetic standard forms and regions. Verify no loss on failed save; recovery private source exists until successful output or explicit discard. Confirm correct states after 0/90/180/270° page rotations. Test Samsung S24 Ultra and Pixel 6 Pro.

## Functional changes and limits
Print: File recovery for newly derived PDF results is opt-in, stored in app/web browser storage, bounded 3 copies / 200 MiB; it never auto-deletes old drafts or claims encryption. Session unsaved warning applies until user explicitly acknowledges export. Hosted page warns that local copies are readable by all scripts on same origin; actual origin isolation or encrypted vault requires separately configured domain and/or credential design. Browser storage eviction still possible; always export and verify important files. Print native staging/recovery remains intact. Vector subset and layout now warn of hidden-resource retention; separate selected visible-pixels-only export creates fresh image-only PDF from bounded PNG page renders. It is not automatic redaction; inspect every output page. Intended photo PPI editable, 96 assumption labeled; no physical printer promise.

Scan: Private no-backup-directory recovery holds one immutable source and atomic form/region metadata checkpoint. No remote URI permission required to reopen. Clear after verified output commit or explicit discard; failed output leaves recovery available. Per-region/page changes and debounced forms checkpoint; flush on pause. No password persistence. The app does not claim encryption beyond OS sandbox, nor complete-form validation. Native source and journal are size-bounded. Existing camera drafts and other PDF tools untouched.

Dependency use remains the prior pinned versions; audit applicable vulnerabilities against the actual Android fork and test upgrades before release. Physical camera/OCR/printed precision, accessibility and long-term production security remain unverified.
