# Nepal Browser 1.9.0 Beta 11 • build 29

12 December 2026. Signed Android beta. Upgrade from build 28 without uninstalling. APK SHA-256 `48fdf102c4ae88a6f73c15d76f8d21d7ebe14a0845625152ffa7e61b1883f672`.

## SmartTube comparison

I reviewed selected files at [SmartTube revision d0f199e](https://github.com/yuliskov/SmartTube/tree/d0f199eee5db3b46e2a6af54c75bd3c1efea9831). SmartTube is an Android TV media client. Nepal Browser renders the YouTube website in Android System WebView. A line-for-line transplant would require the TV app's model, service, player and UI layers. No SmartTube APK, native libraries, account handling, signing configuration or update channel was imported.

| Source reviewed | Decision for Nepal Browser |
|---|---|
| VideoZoomManager.java and ExoPlayerController.java | Adapt the width and height modes to the visible WebView video box and PiP viewport. Keep the existing Fit, Crop, Stretch and pinch options. |
| SponsorBlockController.java | Adapt the speed-aware entry window, grouping of overlapping ranges and repeat prevention to HTML media events. Do not skip across gaps between markers. |
| SponsorBlockData.java and SponsorBlockSettingsPresenter.java | Offer a single opt-in switch for creator sponsorships. Leave music, normal introductions, endings, self-promotions and other categories alone. |
| TV player, feeds, remote and login | Retain the browser's existing mobile website, navigation, private browsing, Shields and Android media controls. No claim of native stream access or ad-free playback. |

Adapted logic includes the [SmartTube MIT notice](app/assets/SmartTube-LICENSE.txt), © 2020–present yuliskov. Uses [SponsorBlock data](https://sponsor.ajay.app/) under [CC BY-NC-SA 4.0](https://creativecommons.org/licenses/by-nc-sa/4.0/). Filtered ranges are temporary, restricted to sponsor skips and subject to the same data terms. No affiliation with either project.

## Settings → YouTube

- **Hide YouTube ad cards** starts on. Local selectors hide recognised promoted cards, banner and companion slots. They do not change the media stream.
- **Use YouTube’s Skip button** starts off. It attempts a click on a recognised player button when enabled, unobstructed and visible. YouTube may change its markup or ignore programmatic clicks. Non-skippable ads still play.
- **Skip creator sponsorships** starts off. Eligible regular HTTPS watch pages send a four-hex-digit SHA-256 video ID prefix to SponsorBlock. The service receives the IP address and app version. A prefix narrows the video set and is not anonymous. No private-tab requests. No credentials, playback reports or persistent segment cache are required. In-flight requests may finish after disabling.
- All three respect Shields. The first two features work locally. Rewind to replay a skipped sponsor segment. Unavailable service, missing or inaccurate markers, late results, changing video IDs, live playback and unsupported players may prevent a skip.

## Verification and limitations

The release suite checks 168 Java assertions and 100 media assertions. An additional TrackerDB fixture brings the Java count to 169. A live public SponsorBlock sample for prefix 5f6b returned 45 video records, 42 with eligible ranges. The parser rejected an unrelated ID. This checks API format, not actual skip success on a phone.

Device testing remains open. Verify a regular watch page, a video with a marked creator sponsor, rewind, playlist transitions, a non-skippable ad, a disabled Skip button, private mode, Shields off, full-screen rotation and PiP resizing. Compare the same watch URL with each option independently disabled. If a page breaks, switch off the relevant option and reload. No Android phone was attached for this release.
