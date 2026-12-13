# Nepal Browser 1.9.0 Beta 21 · build 39

13 December 2026 · Android System WebView · APK SHA-256 `eee0b8f050e314b3e3e2870b14935fda9625944dce46c78a8628a16533dc9aad`

## Playback and navigation review

- Beta 20 allowed WebView magnification on YouTube. The new default disables page pinch on YouTube, youtube-nocookie.com and youtu.be, including subdomains. A site-specific accessibility switch restores page zoom. The general forced zoom preference does not override this switch. Full-screen pinch uses a separate gesture detector. Open a new YouTube tab to clear a previously enlarged page.
- The initial PiP checks stopped after about three seconds. Later pauses without a media event could go unnoticed. During active PiP the browser now checks the pinned player every 2.5 seconds after the initial checks. It avoids searching the whole document when the existing player is usable. A missing video size during player changes has a 2.2 second grace period. These checks cost some battery while playing.
- PiP preparation and reinjection keep the page visible to the player even with background playback disabled. Failed preparation expires. Recovery is bounded to three attempts per minute. Use the floating pause control to pause intentionally. A website can still refuse play, remove its player or require a user gesture. Android can suspend the app.

## Filtering

Pro Max adds [Brave’s first-party alias list](https://github.com/brave/adblock-lists/blob/master/brave-lists/brave-firstparty-cname.txt). Update lists after selecting Pro Max. This matches known names locally without DNS resolution. A sample download parsed 16,811 domain lines. AliasTest checks that the sample image and script rule leaves media alone. List contents change over time.

Additional YouTube selectors target promoted cards and search ads. Recognised skippable ads can be skipped when a usable button appears. Hiding and muting a recognised break still takes time. Ads embedded in the content stream can be indistinguishable from the programme. This build does not install a Chrome extension or include the full Brave engine. If a site breaks, lower protection for that site or roll back its lists.

## Verification limits

Java policy checks and simulated media tests cover hostname boundaries, preference overrides, player changes, pause detection and filtering. They cannot establish real YouTube ad coverage or Samsung playback reliability.

On a real phone test the same watch link in a fresh tab, pinch the page, switch to full screen and pinch the video. Enter PiP through Home and the player button separately. Move and resize the window after 10 seconds. Check audio and motion for one minute, pause for 10 seconds, resume and exit. Repeat with background playback off. Confirm another site still zooms. If playback fails, record Android and WebView versions, entry method and time to pause.
