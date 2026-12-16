# Nepal Browser audit remediation

Prepared against main `6eb034a59327b00e60bda9a19fc01cf0c5dabd6d`. The regular next build is Beta 29 / build 47; the separate ARM64 GeckoView preview is 0.3.12 / build 15. Existing APKs and download metadata are left in place until verified signed replacements are available.

## Review and release order

1. Review the website-only patch first. It can go live on its own; it fixes unsupported claims without changing APK downloads.
2. Apply the source and workflow patch. Do not apply either patch over unrelated local edits. Run `git diff --check`. On main, the Gecko workflow builds the non-debuggable release and publishes only if the existing signer, build number, package, ABI, SDK and Patro asset checks pass. No unsigned or differently signed artifact is published.
3. Run **Nepal Browser WebView beta 29 candidate** from GitHub Actions on main. The workflow signs with the existing repository release secret and verifies the established browser certificate. Enable **publish_candidate** to create an opt-in GitHub prerelease, not to switch the site default. No release key is included here. Never paste keys, passwords or tokens into chat or commit them.
4. Device gate before promoting the download: on Samsung and Pixel test direct media, fullscreen transitions, Home and menu PiP, deliberate pause/resume, restore, screen-off sound, and dismiss. Repeat on one known YouTube clip with Shields Off and Standard. On Gecko check Android 8/9 compatibility or revise the published minimum and use a test account only after verifying the non-debuggable APK. Test standard-to-private isolation and Delete all, including its offline file result. Both browsers use optional screen mirroring, not a direct Cast sender.
5. With both published, verified signed APKs on hand, run `python3 browser-app/prepare-beta29-publication.py --regular REGULAR.apk --gecko GECKO.apk --aapt2 /path/to/aapt2 --apksigner /path/to/apksigner` from repo root. Verify the Gecko APK argument came from its versioned GitHub Release. Review the diff, commit the two regular APK paths and updated HTML, push normally without force, and fetch the live APKs and page without cache. Compare hashes, package, signer, version and site text. Keep the previous archive intact.

## Third-party register

| Component | Pin or delivery | Notice or limitation |
|---|---|---|
| AndroidX WebKit (regular) | 1.12.1; SHA-256 pinned in `webkit.sh` | AndroidX license file in APK |
| SmartTube components and ExoPlayer fork (regular) | SmartTube commit `d0f199eee5db3b46e2a6af54c75bd3c1efea9831`; build script verifies source checksum | Existing SmartTube and ExoPlayer notices in both distributions. Regular build modifies the fork for its direct-media path. |
| GeckoView (preview) | Mozilla Maven `162.0.20261204170453`; separate signed package | Preserve Mozilla and transitive dependency notices; check bundled source attribution and engine advisory status on each publication. |
| AndroidX Browser and ExoPlayer (preview) | Browser 1.8.0; ExoPlayer core/HLS/DASH 2.13.3 in Gradle | Preview player implementation differs from the regular fork. |
| Brave query filtering and Public Suffix List | Bundled data in both | MPL-2.0 attribution/linkage; preserve exact source revisions and notices on refresh. |
| Shields lists | Individual list URLs and declared licenses in `Shields.java` | Fetching externally does not prove every rule is supported. Reconcile each provider's redistribution terms; avoid redistributing downloadable lists without verifying rights. |
| SponsorBlock and Ghostery TrackerDB | Optional services/data; source links in policy | CC BY-NC-SA 4.0 attribution. No commercial clearance inferred; review before monetisation. |

A passing build does not prove site compatibility, content redistribution rights, comprehensive ads coverage, authenticated YouTube behavior, physical device support or future security. No browser project publishes a bypass or a claim to remove every advertisement.
