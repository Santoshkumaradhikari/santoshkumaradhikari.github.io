# BudBridge 0.2.5 Evidence Test — Android 17 / Samsung and AirPods

Separate Android 8+ compatibility preview; no root, vendor-identity spoofing, firmware modification, or Apple-account integration. The regular download and previous versions are unchanged. Stop the older BudBridge monitor before using this preview; test certificates differ.

## What changed and why

- A successful Bluetooth socket connection is transport evidence only. Android version is not a compatibility verdict. The diagnostics screen now reports current-session recognised report count, last report age and refresh/retry buttons. A transport-only session times out after 15 seconds and uses the existing bounded retry policy.
- All implemented control packets must pass format and range checks. Unknown IDs, malformed payloads and invalid settings do not establish valid control evidence. AAP battery levels outside the allowed 0–100 range or unavailable component states are not real values.
- Noise, Conversational Awareness, Adaptive level, press-and-hold and cycle changes only show real reported values. A request is pending until a write succeeds and a matching later report arrives. Different, missing and failed replies are shown separately; no optimistic state overwrite or replay of old unconfirmed settings. A matching report is not proof of an audible or physical effect. Off mode waits for the separate allow-Off setting to be reported.
- Each actual control connection resets old evidence (and old device details). Nearby BLE battery estimates stay separate from the paired control state. Future/missing/stale samples are not used as current readings; one-point reports are not calibrated accuracy. The app requests only the existing address-recognition key it uses, rather than an additional unused key.
- Model-specific controls and actions are gated on compatible reported state; preserving the opposite stem setting requires both existing values. Head tracking and real calls need a compatible connection, opt-in and phone permission. Delayed simulated requests cannot be fed into a real session.
- Case status distinguishes displayed/requested/notification posted/blocked; notification posting is not a guarantee of a heads-up banner. The feature screen groups battery and case, controls, gestures/identity and platform limits.

## Feature verification guide (on actual Samsung + AirPods Pro 2)

1. Force-stop previous BudBridge editions. Install this separate Evidence Test. Grant Nearby devices, optional notifications and overlay only for case cards.
2. Pair and connect your AirPods for audio, open **What works on this phone** and tap **Try control channel again**. A genuine report is indicated by Data received, a nonzero recognised-report count, and a named reported value. If socket-only, try Request fresh earbud reports; do not assume Android 17 alone proves support.
3. With both buds worn, individually select ANC, Transparency, Adaptive and Off if permitted. Wait for readback. Listen for the actual change; log each as matched, different, failed, or not confirmed, and note audible results separately.
4. Check charge levels after opening/closing the case, inserting/reinserting buds, and leaving the case closed. Repeat five case openings on unlocked and locked phone. Record display route and time to first fresh reading, not a guessed percentage.
5. Change adaptive level and conversation setting; test actual speech-related behavior only with opt-in. Test press-and-hold each side, preserving the other. Confirm a rename in Android Bluetooth settings after disconnect/reconnect.
6. Testing ear gestures/phone calls requires explicit opt-in, a safe test call and compatible firmware. Do not use this feature for urgent calls before hardware testing.

## Unsupported integrations

BudBridge cannot write into Android's own Bluetooth settings, provide medically validated hearing-aid or hearing-protection adjustment, perform head-tracked spatial audio rendering, access Apple's Find My network or case locator, manage Apple account auto-switching, or update AirPods firmware. Apple documents supported firmware update and hearing aid setup on its support pages: https://support.apple.com/en-gb/106340 and https://support.apple.com/en-gb/120992. No new platform bypass is introduced; the existing experimental classic Bluetooth transport still depends on device support.

## Validation boundary

Standalone regression tests exercise actual parser, reading policy, model metadata, popup gates, control ledger and per-feature evidence, with fixtures/stubs only for Android-dependent methods; 43 passed. Android build, full JUnit, lint and signature checks gate release. Physical S24 Ultra, Pixel 6 Pro, AirPods firmware and earbud audio behavior still need testing. No claim of complete compatibility or guaranteed fast battery/popup delivery.
