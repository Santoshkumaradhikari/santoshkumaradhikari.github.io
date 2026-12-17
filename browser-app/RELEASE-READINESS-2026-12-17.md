# Nepal Browser: release checks and remaining limits

## This release
- GeckoView v0.3.16 (build 19): Android 8+ ARM64, existing Gecko preview signer. It is an experimental, separate package.
- WebView Beta 32 (build 50): candidate only until signed with the existing regular-app key. Build with `bash browser-app/build-beta32.sh /absolute/path/unsigned.apk` or the manual Beta 32 Actions workflow. Do not replace the public Beta 28 APK until the signer and upgrade are verified.
- Both: explicit and automatic floating video now observe the settings, including private-tab preferences. Gecko also avoids a pause caused by Android reporting a transition before it reports floating mode.
- Both: Menu → Bookmarks → Import or Export in a regular tab. Android Files opens a user-selected JSON backup. Duplicate URLs are skipped. History, passwords, cookies, and open tabs are not exported. Beta 28 does not have this exporter.
- Gecko: Menu → Site styles and Firefox add-ons. Opt in before installing compatible Mozilla-signed add-ons via a direct Mozilla Add-ons .xpi link. Review permissions. Optional access requests and private access are denied. Not a Firefox catalogue, Chrome Store, toolbar or desktop compatibility guarantee.
- Gecko: enable Settings → Video playback → Chromecast controls, then use Menu → Chromecast → Cast a direct media link. Choose a receiver and paste a public HTTPS MP4, WebM or MP3 link. No screen mirroring, account cookies, YouTube/Netflix, signed URLs or DRM in this mode. The separate mirroring shortcut remains. The Cast SDK and receiver transfer are covered in the privacy policy.
- Downloads: fixes already shipped in Gecko 0.3.13/0.3.14 also remain in this preview and in the regular candidate. Some regular signed-in downloads still cannot be handed to Android Download Manager without cookies.

## Device acceptance before promoting any preview to default
1. Samsung S24 Ultra and Pixel 6 Pro: update over the matching signed edition, check retained bookmarks/tabs, and add, export, merge, reject a malformed backup and cancel a picker.
2. Downloads: download a benign APK, PDF and MP4; use Install/Open, Open with, Share, Folder and Details; cancel deletion, then delete a test copy. Move another test file in Files and check the browser reports it missing. On Android 8–9 test the permission request and competing confirmations.
3. Picture-in-picture: exercise Home and the toolbar from inline and full-screen playback, background play on/off, private control off/on and deliberate pause while in the floating window.
4. Signed-in streaming: test YouTube Library on Gecko without saving credentials in reports. Test ads on/off and ordinary playback. Netflix masking and Pro Max cannot remove all ads. Regular sign-in continues in an external app/browser.
5. Direct Cast: on the same Wi-Fi, send a public test MP4 to a Chromecast; verify TV continues independently on returning to the browser, and private mode cannot initiate Cast. Verify unsupported links are rejected. Native playback still depends on source formats/DRM/device; no universal direct/4K playback promise.
6. Add-ons: opt in, deny then approve a benign signed add-on, disable/enable, verify it is absent in private tabs, then remove it. A signed add-on is not a guarantee of compatibility or privacy.

Build and policy tests do not replace these physical-device checks.
