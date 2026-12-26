# BudBridge 0.2.6 Guided Test — Android 17 / Samsung and AirPods

Separate Android 8+ test app. No root, no Apple identity spoofing, no Internet permission. Stop older BudBridge versions first.

## Fixed
- A battery report that lists only one earbud no longer erases the other one or the case. "Not connected" is shown separately from "no reading yet", with the last known level.
- Missing left, right or case levels are filled from the broadcast of your own earbuds (proven by their identity key), marked as approximate. Other people's earbuds are never used.
- Several reports arriving together are all read, not only settings.
- Identity key: 0.2.5 used a narrower request that may go unanswered. If there is no answer, the widely used form is sent. Only the address key is read.
- Case pop-up no longer insists on the identity key until that key has really matched a broadcast. If the phone hears no Apple broadcast at all for 20 seconds, two other scan methods are tried.
- Ear detection starts from your own broadcast, so the first earbud taken out can pause music.
- Conversational Awareness: added the missing "Lower music when I speak" switch (off until you turn it on).
- Press and hold can be set even if the earbuds have not reported it. The choice then goes to both stems, and the app says so.
- "What works" rows say what to do next and can be tapped. "Copy diagnostic report" copies packet counts and plain setting values, with no name, address, serial number or key.

## Test on the phone
1. Connect the AirPods, open "What works on this phone". Take one earbud out, wait two seconds, put it back.
2. Put both earbuds in the case, close it for 10 seconds, open it next to the phone.
3. Tap Press and hold, choose an action, then try both stems.
4. If a row stays orange or red, tap "Copy diagnostic report".

## Not possible in an ordinary Android app
Battery inside Android's own Bluetooth settings, Apple hearing features, Find My and case sound, automatic switching between Apple devices, firmware updates. Head-tracked spatial audio is not implemented.

Protocol facts come from the LibrePods project's public notes. Unit-tested; behaviour on real earbuds still needs checking.
