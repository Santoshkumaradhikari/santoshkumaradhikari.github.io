# Nepal Browser 1.9.0 Beta 14 · Build 32

APK SHA-256 is b7adfc32ef6c2153c013d2c50314d4d2e9e350e95a56b7cc125e07174db9e1f0.

## Picture-in-picture

A trusted page touch within 750 ms of a pause could mark a transition as intentional. Clear the stale touch on preparation and entry. Keep the WebView visible through the transition and refresh the player state on entry even if the pause callback was lost. Keep background visibility during an involuntary PiP pause. Give each new floating session a fresh three-attempt recovery budget. Resizing the same session cannot reset that budget. Explicit pause, ended video and call or lock checks remain in place.

## Chromecast

The optional shortcut opens Google Home or Android Cast. No Cast SDK, receiver discovery, direct media transfer or new permissions. Android owns the mirroring session. The shortcut is off by default, hidden in private tabs and available from the regular menu, browser fullscreen tools and native player. Mirroring may expose other apps or private content. Stop it in the casting app. Protected content may be blank.

## Verification

Run bash browser-app/verify-release.sh with the dependencies in the README. Tests simulate touch before entry, loss of a pause report, explicit pause and consecutive sessions. Check both Home and the manual PiP button on Android, with background playback on and off. Move and resize the window, pause for 10 seconds, resume, expand and enter again. Check that enabling the shortcut shows the Cast controls and disabling hides them. Test connection and disconnection on the same Wi-Fi as the receiver.

Physical Android, live YouTube and receiver tests remain outstanding.
