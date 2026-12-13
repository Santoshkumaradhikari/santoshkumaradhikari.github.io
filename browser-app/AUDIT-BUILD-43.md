# Nepal Browser Beta 25 • build 43

Signed APK SHA-256 `61931af5652180d983441ebea7b7d8324316dfa3ae2294565e7a6c0dc05361cf`

## Experimental playback

In a regular tab play a YouTube watch video, open the browser menu and choose **Try native YouTube playback**. The user initiates every attempt. WebView remains the default. The separate YouTube app option is unchanged.

The handoff accepts an active, single main video with a finite duration and a direct HTTPS Google video delivery URL. It checks the host and path and accepts only a single format identifier of 18 or 22 as candidates for combined audio and video. A matching identifier cannot guarantee the server will allow playback or that the device can decode both tracks. It does not resolve a watch URL, decrypt protected media, pass browser cookies, extract separate tracks or convert blob URLs. Ad transitions detected by the browser are excluded. This is not an ad-removal feature.

The native activity seeks to the requested position. If startup fails before a frame appears, or no frame renders in 12 seconds, the app attempts to return to the same page. Recovery requires the original tab and document. Returning after playback with Back updates the original paused video where possible. Native playback offers ten-second seek controls on seekable media.

## Validation limits

Tests cover candidate URL parsing, invalid hosts, duplicate identifiers, blocked partial streams, media changes and paused state restoration. Simulated media and local Android playback tests do not establish live YouTube support. Verify a real watch page, a protected title, changing the video, turning off PiP and playback on a physical phone separately.

## Build 43 results

415 Java and ZIP checks, 240 media checks and 16 Shields panel checks passed. The clean rebuild matched 39 APK payload entries. On Android 15, local native PiP and simulated web interruption recovery through Home and the PiP button passed. The public YouTube watch probe reached the URL but could not select the experimental menu item. Live native YouTube playback remains unverified. See [Android run](https://github.com/Santoshkumaradhikari/santoshkumaradhikari.github.io/actions/runs/49074541082).
