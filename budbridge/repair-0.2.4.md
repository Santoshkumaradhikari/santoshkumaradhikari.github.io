# BudBridge 0.2.4 Repair Test — Galaxy S24 Ultra and AirPods Pro 2

This is an opt-in compatibility candidate, not a verified hardware fix. It uses a separate application ID and test signing certificate, so it cannot update 0.2.0 or the earlier previews. Stop the old BudBridge monitor before starting the test to avoid duplicate scan/control attempts.

## Source findings and implemented changes
- **Connection events:** the existing dynamic receiver was NOT_EXPORTED. Bluetooth is a privileged system app, not always the system UID. The Bluetooth-only receiver is now exported but guarded by the system Bluetooth privileged sender permission; screen/location events remain separate. Audio profile connections are checked earlier. Actual event delivery is device-dependent.
- **Battery delay:** the control socket previously hid nearby broadcasts while waiting for AAP replies. Separate fresh nearby battery evidence can now be shown as an explicitly unverified estimate without granting control or ownership. Exact reports take precedence. Expired readings are rejected.
- **Case pop-up:** weak close events now reach the case detection gate independently of the battery filter. Default nearby threshold is -75 dBm instead of -68 dBm; silence re-arm is six seconds instead of ten. Only recognized cases can pass the existing ownership logic when a key is known. Scan failures trigger a bounded retry schedule respecting scan throttling.
- **Noise mode:** the app no longer selects the requested mode until a report actually returns, rejects out-of-range mode replies, and prevents queued stale requests from being sent. Socket construction alone does not enable noise controls.
- **Retries:** unsuccessful or timed-out control attempts use the bounded reconnect path. Repeated scans and commands remain limited.
- **Privacy:** the candidate preserves the existing no-INTERNET manifest. It does not change Android security settings, acquire elevated privileges or introduce a new Bluetooth transport. Existing experimental hidden-API transport limitations remain.

## Galaxy S24 Ultra test
1. Stop older BudBridge editions in Settings > Apps > Force stop. Launch the Repair Test.
2. Grant Nearby devices and notifications. From the app's Case pop-up section, allow Show over other apps and enable its case notification category. If desired, use the existing lock-screen settings; Android may disallow full-screen alerts.
3. Samsung Settings > Apps > BudBridge Repair Test > Battery > Unrestricted, if desired; remove it from Sleeping/Deep sleeping apps. This can increase power use.
4. With AirPods in the case, near the unlocked phone, close the lid for at least 10 seconds and reopen. Repeat five times, once while using another app. Record time to first card and first meaningful battery readings. Test locked-screen separately.
5. Pair/connect AirPods for audio in Android Bluetooth settings. Put both earbuds in your ears. Open BudBridge > What works on this phone. Test Noise Cancellation, Transparency and Adaptive if reported; compare the actual audible effect and the confirmed mode. Off depends on the AirPods' own settings and firmware.
6. If the socket stays at waiting/no reports, use the AirPods' stem controls. Send a screenshot of the diagnostics status and last popup route (avoid sharing Bluetooth identifiers or serial numbers). Native ANC works independently of the phone app.

## Remaining limits
Android can filter or defer Bluetooth advertisements, Samsung may stop the app, and Apple may refuse the experimental control channel. There is no guarantee of an instant pop-up or battery value when the case is closed, and the app cannot force noise control if the headset does not accept the protocol. Bench testing on the actual phone, AirPods firmware and screen state is required before promotion to the regular download.
