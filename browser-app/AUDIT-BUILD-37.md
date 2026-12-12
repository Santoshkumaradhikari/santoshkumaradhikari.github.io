# Nepal Browser 1.9.0 Beta 19 · build 37

APK SHA-256 ff60c62714a49edd7c86ee0b8241410f4e971ec24074dfa07a9a64005eeb2d96

This Android System WebView release adapts [Brave query filter data](https://github.com/brave/adblock-lists/blob/7642edefeeb43558d1044815a43551e11b96d5f7/brave-lists/query-filter.json). The unmodified snapshot and MPL 2.0 text are bundled in the APK. The separate Chromium experiment has no effect on this package. No new network service or permissions are required.

With Remove tracking tags from links enabled the app checks web links passed through its existing navigation cleanup. It recognises encoded query names, preserves retained query values and fragments, and skips recognised signatures, authentication codes and malformed addresses. Site-specific rules include YouTube si and Instagram stkn. YouTube t timestamps remain intact. Existing global tag removal remains in effect. Site-internal JavaScript navigation may bypass this path. Some legitimate query parameters can look like trackers. Turn off the setting if a site breaks.

The Java suite includes 88 new cases covering every entry in the four upstream groups, lookalike hosts, encoded names, fragments, repeated keys and signed links. Run bash browser-app/verify-release.sh from the repository root with the documented SDK dependencies. There was no physical Android device attached. Live playback and sign-in remain unverified. No change to video ad skipping or PiP is claimed.
