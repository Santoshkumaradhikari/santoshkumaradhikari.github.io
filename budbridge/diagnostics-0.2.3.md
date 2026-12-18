# BudBridge 0.2.3 Preview: what each row means

The Samsung screenshot showed Android 17 (API 37), “Allowed” and “Trying…”. The old “Allowed” label meant a test socket could be constructed locally. It did not mean the real AirPods accepted a connection. Android version and manufacturer are now descriptive, not a compatibility verdict.

## 1. Connection, one step at a time

| Status | What it verifies | What to do |
|---|---|---|
| Bluetooth scan | The scanner status in BudBridge. “Scanning” doesn't prove a case packet was received. | Allow Nearby devices, leave the simulator off and open the case next to the unlocked phone. |
| Checking / Opening | BudBridge is attempting a real connection. The control attempt runs separately from the battery scanner and is bounded. | First confirm your AirPods are connected for Bluetooth audio in Android Settings. Then tap **Try control channel again** once. |
| Socket opened / Waiting for data | A transport opened, but BudBridge has not yet recognised an AirPods report. | Wait for the status to update. If it says no reports were received, report that exact status and the AirPods model. |
| Data received | The connected earbuds sent a report that BudBridge recognises. | Check the individual feature rows. One report does not prove all features work. |
| Timed out / Not connected | The app got no usable connection. It must not claim working controls. | Keep using audio and any nearby battery readings. Send the exact **Last attempt** text and model if it persists. |

The low-energy battery and popup paths do not require this control connection. The preview preserves the 0.2.2 case-popup fix; Android still controls whether a notification or overlay is shown.

## 2. Feature-by-feature evidence

| Feature | What BudBridge can verify |
|---|---|
| Left, right and case battery | Shows each received estimate separately; missing components are not filled in. An older case reading is labelled last seen. |
| Case-open popup | Shows the last alert route attempted in this session, not proof the phone displayed it. **Test the pop-up** checks the display separately and does not count as a real case event. |
| Ear detection and auto pause/play | Opt-in; automation acts only on trusted, same-device changes. An ear report does not prove another media app obeyed a pause or play action. |
| Model detection | Identifies known model codes. An unidentified code stays unknown. A broadcast does not prove which headphones are yours. |
| 1-point battery reports | Individual percentage-point readings when sent by the earbuds. It is not a ±1% measurement-accuracy claim. |
| Noise control | Shows the reported current mode. Off, Transparency, ANC and Adaptive depend on the model and its firmware. |
| Conversational Awareness | Shows supported device reports when received. Host volume adjustment is opt-in; a reported setting alone does not prove volume ducking. |
| Adaptive Audio level | Shown once the earbuds report a valid level. |
| Left and right press-and-hold | Shows actions reported by the earbuds when present. Options differ by model. |
| Head gestures for calls | Requires a compatible model, Phone permission and opt-in. Receiving motion data does not verify call handling. |
| Rename | Queues a request; no immediate success is claimed. Confirm the result after reconnecting. |
| Firmware and serial number | Shown only when the earbuds send them. Absence is not inferred as an old or unsupported firmware version. |
| Battery in Samsung Bluetooth Settings | Not implemented by BudBridge. View readings in BudBridge instead. |
| Hearing features and audio tuning | Not implemented. Use Apple’s supported setup; BudBridge does not spoof a Bluetooth identity. |
| Head-tracked spatial audio | Not implemented. Receiving motion data is not the same as rendering spatial audio. |
| Find My and case locator | Not included. BudBridge does not access Find My or offer case sound from that network. |
| Automatic switching across Apple devices | Not included. Change the active device manually. |
| Firmware updates | Not available in BudBridge. Follow [Apple’s firmware instructions](https://support.apple.com/en-gb/106340), or contact an Apple Authorised Service Provider. |

## 3. Test and release scope

0.2.3 is signed on the same **Preview** channel as 0.2.2. It does not replace regular BudBridge.
Build, Android lint and automated parsing/diagnostics tests were run. Successful connection,
the actual timeout on a physical Samsung, and control responses from the user’s AirPods have
not been verified. If both editions are installed, stop regular BudBridge while testing the preview.

Relevant reference: [Android Bluetooth socket documentation](https://developer.android.com/reference/android/bluetooth/BluetoothSocket).
