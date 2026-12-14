# Nepal Browser: GeckoView migration audit

Date: 14 December 2026

## Decision

GeckoView is a viable alternative rendering engine for a separately built Nepal Browser edition. It is not a drop-in replacement for Android `WebView`, and it will not make Google OAuth work inside the app's embedded page. Keep the current release as the stable version while a GeckoView edition is migrated and validated feature by feature.

## Why an engine swap is not a one-line change

`BrowserActivity.java` is 3,658 lines and its tab model exposes `android.webkit.WebView` directly. The activity and helpers call WebView-specific APIs for navigation, injected JavaScript, resource interception, downloads, fullscreen/custom views, page context menus, offline archives, find-in-page, printing, cookies, private data clearing, renderer recovery, user-agent/settings controls and PiP/media recovery. `TabWebView` also overrides WebView visibility behavior to keep background media alive.

GeckoView uses `GeckoRuntime`, `GeckoSession`, `GeckoView` and delegate interfaces. Tabs, navigation, permissions, downloads, content blocking, private contexts, media and lifecycle need explicit Gecko implementations. Replacing only the view would either fail compilation or silently drop browser behavior.

## Feature migration map

| Existing Nepal Browser feature | GeckoView migration work |
|---|---|
| Same toolbar, tab strip, home panel, settings and Nepali date UI | Reuse the existing Android layouts, assets and panel UI. Keep browser chrome independent from the engine. |
| Tabs, restore, back/forward, progress, title and URL | Give each tab a `GeckoSession`; map state and navigation through progress/navigation delegates and Gecko session state. |
| HTTPS-first, unsafe-scheme handling and account routing | Reimplement URI decisions in Gecko navigation delegates. Google auth must continue to a real browser Custom Tab. |
| Shields filters and blocked-request report | Integrate a Gecko-compatible request-blocking mechanism, likely a reviewed WebExtension or supported content-blocking APIs. The current WebView request interceptor cannot be reused as-is. |
| Private tabs, cookie controls and clear-data actions | Use isolated private Gecko sessions/context IDs and Gecko storage APIs; verify that tab close and clear-data operations erase the expected data. |
| Downloads, uploads and site permissions | Implement Gecko external-response/download, file-chooser, Android permission and media-permission delegates. |
| Fullscreen video, background audio and PiP | Migrate fullscreen and media callbacks, session active/inactive policy, renderer lifecycle and Android PiP. Verify on real devices. |
| Script helpers, ad masking, page zoom, text selection and video tools | Replace direct `evaluateJavascript` injection with a controlled Gecko-supported mechanism, such as an app-owned WebExtension. Validate each script against supported extension APIs and page lifecycles. |
| Offline pages, print/PDF, find-in-page, context menus and crash recovery | Rebuild each capability using Gecko session APIs and delegates; do not assume WebView equivalents behave the same. |

## Google sign-in constraint

GeckoView remains an embedded user agent controlled by the app. Google says OAuth authorization requests must not be directed to an embedded user agent. Changing the engine or user-agent string therefore does not remove `disallowed_useragent`. The safe path remains a full browser Custom Tab (or an app-owned Google sign-in integration using Google's supported Android identity flow where applicable). A Custom Tab's browser session is not copied into the GeckoView session.

## Build and release requirements

The current browser source is built with a custom AAPT2/D8 pipeline, Java 8 source compatibility and Android System WebView. Mozilla's current GeckoView quick start uses Mozilla Maven artifacts and Java 17 compatibility. A GeckoView edition needs a Gradle dependency/build setup, Gecko runtime packaging, ABI and APK-size review, updated licenses/attributions, new versioned APK artifacts, and signing with the same certificate as the installed Nepal Browser if users are expected to upgrade in place.

An isolated preview app now exists at `gecko-preview/`. It reuses the production toolbar layout/resources and provides Gecko sessions, basic tabs/navigation, private sessions, tracking protection, GPC, history/bookmarks, find-in-page, data clearing, permission prompts, downloads, fullscreen and a Gecko PiP session. Google authorization routes to Custom Tabs. It still lacks the legacy filter-list Shields, tab restore, richer site tools and media/background-playback stack. The current workspace lacks Android build tools; Gradle could not download its distribution because network access is blocked. No claim of a built, device-tested or published GeckoView APK is made here.

## Safe implementation sequence

1. Keep the separate GeckoView preview target isolated and keep the current WebView APK untouched. (Feature preview source exists; it is not yet releasable.)
2. Reuse the browser UI while porting one session/tab at a time: navigation, tab lifecycle, address bar and restore.
3. Port privacy, content blocking, downloads, permissions and user-data clearing; test data isolation.
4. Port fullscreen, background media and PiP; validate on physical Android devices and across Android versions.
5. Port utility features, then run a feature-by-feature regression matrix against the current browser.
6. Build and sign the beta, verify its certificate and package upgrade behavior, publish it separately, and promote only after parity and device checks pass.

## Primary references

- [GeckoView quick start](https://mozilla.github.io/geckoview/consumer/docs/geckoview-quick-start)
- [GeckoSession API](https://mozilla.github.io/geckoview/javadoc/mozilla-central/org/mozilla/geckoview/GeckoSession.html)
- [GeckoView API changelog](https://mozilla.github.io/geckoview/javadoc/mozilla-central/org/mozilla/geckoview/doc-files/CHANGELOG)
- [Google OAuth 2.0 policies](https://developers.google.com/identity/protocols/oauth2/policies)
