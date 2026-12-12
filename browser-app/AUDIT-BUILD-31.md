# Nepal Browser 1.9.0 Beta 13 · Build 31

The default and versioned APKs contain 1043183 bytes each. SHA-256 is `c045bdb2027cc39dd9601f92ba7b69d0568f82983996ca478ffee1b92a4acfb0`.

## YouTube ad handling

With Shields enabled, Settings → YouTube → Hide and mute YouTube ads defaults on. A saved off setting takes precedence. Automatic Skip and community sponsorship skipping remain separate opt-ins.

The local media helper watches for ad-showing and ad-interrupting on the YouTube player. It darkens the video, shows an ad-break notice and mutes the media element. It leaves the controls available and does not change system volume. Class changes trigger cleanup even while playback is paused. Cleanup restores visibility and releases the browser's mute while preserving an already muted video. Detection adds no remote service.

## Validation and limits

Run bash browser-app/verify-release.sh with the dependencies in the README. The simulated player checks cover detection, paused transitions, label removal, mute restoration, manual unmute and isolation from ordinary pages. The release checks also inspect the settings defaults and APK.

No Android device was available to verify live YouTube, fullscreen or PiP rendering. On a phone, test a normal video, an ad break, a previously muted video and a switch into PiP during an ad. Check that picture and prior sound return. Repeat with Shields off.

This cannot remove the duration of a non-skippable ad. Changes to player markup can cause missed ads or a stuck dark picture. Disable the option and reload if playback stays dark. The separate native player still requires a supported direct HTTPS media URL.
