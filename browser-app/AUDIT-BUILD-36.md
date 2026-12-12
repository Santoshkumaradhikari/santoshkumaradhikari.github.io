# Nepal Browser 1.9.0 Beta 18 · build 36

APK SHA-256 09b5d6b6f910b5caa451f88601c9f8b5085e5ee075ef035292524eb775e118fb

## YouTube ad handling and playback

- Added mobile player and promoted card selectors. The local observer now tracks class, is-ad and is-active changes on the player and nested video ancestors. It checks media readiness and playback events without a continuous polling loop.
- Check multiple known Skip buttons in the main player. A hidden or disabled first match no longer prevents a visible control being used. Retain hit testing and throttle repeated clicks. This does not create a Skip button.
- Extend a 45-second mask only if the same playing video has moved forward or changed position and a visible numeric ad timer in a single-video player has changed. Two extensions are allowed. A missing or frozen timer falls back to release. The manual Restore control remains available. A late timer can miss the first sample. Netflix keeps its original limit.
- Avoid treating a preview as the main video. Exclude detected ad markers from SponsorBlock timeline jumps and from the YouTube-specific PiP playVideo call. Normal HTML media recovery and deliberate pause protection remain in place.
- No new data service or Android permissions. Existing Shields and YouTube settings remain in effect.

## Release checks and limits

Run bash browser-app/verify-release.sh with the prerequisites in README.md. The media tests use simulated players, including multiple Skip controls, changing and stale countdowns, restoration, previews, PiP transitions and intentional pause. They do not measure live ad coverage.

Non-skippable ads still take time. A player with unrecognised markers can still display an ad. Test mobile watch pages, Shorts, full screen and PiP on Android. Confirm audio returns after each break, intentional mute persists, Pause stays paused, Restore works and exiting PiP preserves position. No physical device was connected for this release.
