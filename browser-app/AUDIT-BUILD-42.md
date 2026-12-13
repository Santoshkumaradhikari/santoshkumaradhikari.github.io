# Nepal Browser 1.9.0 Beta 24 (42)

APK SHA-256 `45b36940519364a7e51432bbb1569e0bd0a40e1a8079b8ca05e5a736451d54e8`

## Playback paths

- Ordinary pages keep Android WebView. In regular tabs the Player shortcut transfers supported direct HTTPS MP4, M4V, WebM and HLS URLs and the current position to the existing ExoPlayer activity. Cookies, DRM licences and page credentials are not transferred. Streams may reject requests or seeking. Downloaded videos also use the native player.
- Automatic native PiP uses the browser preference, video dimensions and playback state. Android 12+ receives automatic entry parameters. Android 8–11 uses the Home callback. A stopped activity pauses. The native player keeps its existing media session and audio focus handling.
- YouTube stays in WebView unless the user chooses the installed YouTube app. The handoff only uses a validated watch ID and whole seconds. Private tabs do not offer the handoff. External app playback follows YouTube settings and availability.
- Web PiP checks the pinned video and the single-video controller in desktop and mobile layouts. It skips an ended controller and preserves bounded HTML fallback when the controller throws or silently ignores Play. Deliberate pause, seeking and competing playback guards remain.

## Validation boundaries

The media tests use simulated DOM events. Test the same YouTube video on the target phone by entering PiP with Home and the PiP shortcut, dragging and resizing it, then pausing manually. Check that time advances during playback and that manual pause holds. Verify app handoff with and without YouTube installed. No guarantee of uninterrupted live YouTube playback, exact seeking or support for every codec.
