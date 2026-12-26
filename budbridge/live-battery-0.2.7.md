# BudBridge 0.2.7 Live Battery Test

Separate test installation for Android 8 or newer. Stop monitoring in previous BudBridge editions before starting this one. Android 17 and AirPods Pro 2 are priority test hardware, not a guarantee.

## Connection and reporting

- Recognized, bonded AirPods audio-profile connection events start a control attempt directly rather than waiting for two separate profile checks. Periodic profile discovery covers missing broadcasts; a successful control report resets retry backoff. Fast initial retry (350 ms), then 1.2, 3, 10, 30 and 120 seconds; actual attempts also depend on the profile query and socket response. Stale candidate references are not retried directly.
- The existing authenticated/encrypted accessory socket keeps its connection deadline, uses a shorter internal retry gap and now has a bounded write deadline. Socket open, first recognized report and battery report count are separate. Real connection speed depends on Android and the earbuds; BudBridge cannot force the system audio pairing or guarantee a latency.
- Existing event-driven notifications remain primary. Automatic subscription refresh requests run about every 10 seconds with the app visible and 30 seconds in background, with backoff to two minutes if battery reports do not arrive. Requests do not guarantee a report. Manual refresh checks the channel, and reconnect controls is available on the home screen.
- Each component retains its own monotonic report timestamp. A partial battery packet cannot renew another component's age; receive timestamps reject delayed BLE reports. Fresh own-device Bluetooth broadcasts can fill missing fields or replace aging fine-grained readings and newly reported charging-state changes. Unverified nearby advertisements cannot supply connected-device battery data.
- Live labels mean a report less than 45 seconds old, not continuously measured current. After 45 seconds, values are marked last seen and charging icons disappear if there is no fresh report. Historical control values expire after ten minutes; nearby broadcast values expire after 45 seconds. Closed cases and disconnected earbuds may not send current data. “Not charging” is not proof of a particular discharge rate. Change in percentage points is calculated only between successive available, fresh control readings, and suppressed for estimates/history. No predicted percentage or invented charging current.
- The home screen, notification and widget use the same display policy; low battery alerts ignore history. Existing control confirmation, case popup and diagnostic features remain. No new network permission, root, identity spoofing or Apple cloud integration.

## Physical verification

1. Install and open the test edition. Give Nearby Devices permission; allow notifications and Samsung unrestricted battery mode if you want background monitoring. Pair and connect for audio in Android Bluetooth settings.
2. Note the displayed audio-detected-to-socket and socket-to-first-report times. Disconnect/reconnect five times; record median and worst time. These timings exclude the time before BudBridge detects the system audio connection.
3. Play audio for 15 minutes, record both earbuds' reported percentages and whether timestamps and changes update. Return one earbud to the case, reopen the case, and check the charging icon and case report; switch to the other earbud. Test charging the case with earbuds inside, then unplug it.
4. Lock the phone and check notification/widget. Close the case and wait for old readings to be labeled last seen or unavailable. Check that nearby devices do not supply the paired readings.
5. Verify previous noise modes, case popup, ear detection, conversation awareness and press/hold using actual audible/media responses. Copy diagnostic report if issues persist. Do not share addresses, serial numbers, or keys.

Automated assertion tests cover charging-state precedence, stale and partial readings, mismatched identity, future timestamps, zero vs missing, backoff, and observed level change. Android CI tests/build/lint/signing are publication gates. Physical earbud and phone testing has not been performed.
