# BudBridge measurement and compatibility audit

17 December 2026. Public APK baseline **0.2.0 (build 7)**. Corrected source candidate **0.2.1 (build 8)**. The download does not include candidate fixes until the new APK is signed and verified with the original certificate.

| Surface | Finding in the baseline | Candidate correction or documented limit |
|---|---|---|
| Battery display | Published copy overstated universal battery compatibility and treated some readings as exact. Invalid broadcast readings could be mistaken for full battery. | Reject invalid values and distinguish unknown, last seen, coarse Bluetooth broadcast, accessory-reported and demo readings. A finer display resolution is not a calibrated measurement or a battery-health test. |
| Source and freshness | Availability of Bluetooth, nearby broadcasts, and a usable control connection were conflated. Cached battery values and receiving a packet do not prove the accessory is currently connected. | Compare data provenance before using it for controls or reactions. Expire stale observations and preserve the distinction between an unavailable value and 0%. |
| Ear detection, playback and calls | Playback and call controls depend on both the active accessory and Android permissions. A demo should never change real calls, media or volume. | Isolate the simulator and restrict system actions to appropriate real accessory and phone state. Do not treat protocol support or a successful demo as proof of physical behavior. |
| Noise controls and firmware | Phone brands and Android versions were presented as if they formed a verified compatibility matrix. | Treat the existing companion connection as experimental. The model and firmware must expose the feature and Android must permit the connection. No new bypass or privileged access is added. No Apple Find My, firmware updates, or system-level hearing feature claims. |
| Display, accessibility and navigation | Missing values were not differentiated well; compact card content and icon controls lacked useful text alternatives on some screens. | Improve contrast and targets, provide actionable text/keyboard controls and battery summaries, and identify demo data explicitly. Cancelled touches do not commit a slider change. |
| Permissions and privacy | “No Internet permission” did not explain Bluetooth interaction, background limitations, or what notifications might reveal. | Page explains Nearby devices on Android 12+, legacy scan requirements, separate phone permissions, optional background and lock-screen display, and device-local settings. Release build remains without Android Internet permission. |
| Published build | A branch's built APK is not a compatible update until it is signed correctly. | Verify package and build metadata in CI. Keep the default APK and all archives intact. Use the original signer for any replacement. |

## What to verify on a physical phone before calling a device supported

1. Install over a signed 0.2.0 copy without removing it. Confirm battery cards, Settings, and low-battery behavior with Nearby devices allowed, then repeat after denying it.
2. Use a physically paired, supported accessory. Compare multiple battery levels and case-open/closed transitions with the manufacturer's own display. A coarse Bluetooth report may legitimately differ by several percentage points or become unavailable. Record device, firmware, Android build and whether a reading was live, cached or demo.
3. Test connection and reconnection, no accessory, two nearby accessories, and a paused accessory with the case shut. Confirm notifications and lock-screen behavior with optional permissions both denied and enabled.
4. Check playback, volume and call behavior with real and simulated inputs separately. Verify that unsupported controls are not advertised as working. Verify screen-reader and keyboard handling on-device.
5. Treat parser fixtures, simulator behavior and a passing Android build as software checks, not evidence of radio reliability or a device compatibility certification.

## Release identity

Default and archived 0.2.0 APKs match SHA-256 `5e317c7c6ceafcbae427e02222edad6435b90e825e8a4ef437add46c7cfc2e56`. The original signer SHA-256 is `8aef10a464f0e03335f2f7645ca6897f18b5a7834a6ef1ac306056322a3aebf0`. The redesign does not modify the binaries.

Sources: [Android Bluetooth permissions](https://developer.android.com/develop/connectivity/bluetooth/bt-permissions), [Bluetooth SIG Battery Service](https://www.bluetooth.com/specifications/specs/battery-service/), [Android notification permissions](https://developer.android.com/develop/ui/views/notifications/notification-permission), [Android app signing](https://developer.android.com/studio/publish/app-signing).
