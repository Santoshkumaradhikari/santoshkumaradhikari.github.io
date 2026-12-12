# Nepal Browser 1.9.0 Beta 17 · build 35

APK SHA-256 1b5da262ec4f2195a21ea318bde728df63c468205e8fdc31821bffc1d09e5060

## YouTube pause during Picture-in-Picture

Both the previous and current builds declare PiP support for BrowserActivity and NativePlayback. Their compiled configuration masks are 0x40001ff0 and 0xfa0 respectively. Both include 0xd80 for orientation, screen layout, screen size and smallest screen size. The release check now reads the XML source and binary APK manifest.

The following are code-level failure modes. A device trace would be needed to identify which one affected a particular phone.

- A pause between losing focus and entering PiP could disable automatic entry. Preserve eligibility for the prepared playing tab for up to three seconds. A pause command cancels that intent. The existing private tab, settings, file chooser and casting restrictions still apply.
- A temporarily missing video could clear playback intent before the PiP callback. Allow the player 1.5 seconds to return during entry, as in the floating window.
- A silent pause after the first state report could leave Android showing outdated controls. Android now asks the page to recheck at approximately 160, 540, 1190, 2190 and 3290 ms after entry or resize. Duplicate states are suppressed. There is no continuous polling.
- Repeated updates could indefinitely defer the next recovery attempt. Keep one queued attempt and retain the three-attempt limit per minute within a session. A single-video YouTube player can receive playVideo first. If unavailable or throwing, use HTML playback. If still paused, subsequent attempts can use HTML playback.
- Skip recovery while locked, on a call or with the screen off. The page checks for a deliberate pause, a competing active player, a seek, a media error and end of playback.

## Validation and limits

The Java policy suite simulates callback order and expiry. The JavaScript suite simulates a lost pause event, YouTube player refusal, fallback, seeking, user pause and exit. These are simulated tests. A site may still reject playback or change its player implementation. Android does not always notify the app of a window move. A silent pause after the last probe can go undetected.

No physical device was connected. Test on the affected phone with a normal YouTube watch page already playing for ten seconds. Press Home, wait ten seconds and drag and resize the window. Repeat using the browser PiP button from full screen. Check that the picture and time advance, Pause stays paused for ten seconds, Play resumes, and expanding keeps the position. Repeat with background playback disabled. Check that a paused video stays paused and private automatic PiP stays off by default.
