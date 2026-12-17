# Battery Monitor measurement and release audit

17 December 2026 · Published APK baseline **0.2.4 (build 6)** · corrected source candidate **0.2.5 (build 7)**.

The website continues to offer the existing signed APK until the candidate can be signed and verified with the same certificate. Source fixes described below do not change the installed 0.2.4 binary.

| Surface | Baseline issue | Candidate correction |
|---|---|---|
| Device readings | A small raw charge counter could be multiplied by 1,000 depending on the displayed battery percentage. Voltage guesses could hide unsupported values. | Treat documented counter values as µAh and voltage as mV. Reject implausible or unsupported inputs instead of silently scaling them. Invalid charge percentage is missing, not zero. Current interpretation is limited by the device gauge and calibration. |
| Net power | Unsigned “charging speed” and charger class went beyond what Android measures. | Show net watts at the battery, positive into it and negative out of it. Distinguish charging, plugged in without charging, full and unplugged. No inferred Qi class, wall watts, charger rating or efficiency. |
| Capacity | An extrapolation was described as a measurement; missing or stale counters could boost confidence. | Integrate signed current across usable intervals and divide by the reported state-of-charge fraction changed. Counter deltas must move in the expected direction. Gaps, missing readings, gauge jumps and reversals do not generate an invented edge. Older estimate history remains but is not pooled into the revised method. |
| Confidence | “Verified” could be shown without counter evidence. | “Repeated estimate” requires at least three paired sessions, spread under 4%, and paired signals differing by under 4%. These can come from the same gauge; agreement is not calibration, independence, or a laboratory error bar. |
| Health and wear | Generic health, stress and charge scores looked like device-specific engineering predictions. | Remove generic wear and composite scores from the dashboard, exports, and new sessions. Keep estimated capacity divided by its design reference separate from Android's reported condition, capacity health when offered, and system cycle count. Estimated equivalent cycles cover only the app's eligible observations. |
| Time and use | A fixed taper and per-app wording implied forecasts or attribution the data cannot justify. | Prefer Android's time-to-full estimate when available. A constant-rate projection is labelled conditional; it cannot predict taper, charge limits or workload. Screen time is not per-app power. Deep sleep uses elapsed realtime minus uptime for retained intervals, not doze time. |
| Charts and interface | Uneven samples could appear equally spaced; all-negative bars lacked a true zero axis; gauges were hard to read aloud. | Position two-hour readings by timestamp, break lines over gaps, use a zero baseline for bars, and add text summaries and larger navigation targets. |
| Backup and exports | “No internet permission” did not mean no cloud transfer; older encrypted sync files could include settings and recent readings. | The app still declares no internet permission. The file provider may upload an explicitly selected file. Peer sync writes encrypted session summaries, not raw readings or settings. Same-phone backup retains recent readings and selected settings but excludes volatile state and sync credentials. CSV/PDF are plaintext; CSV text cells are escaped defensively. |
| Alerts and weekly report | Some advisory thresholds were presented as universal battery limits; a weekly fixed-duration interval can drift across daylight saving changes. | Temperature alerts report the user's threshold, not a safety diagnosis. Weekly alarm recalculates local Sunday time and accepts only its own or the expected Android broadcasts. Alerts can be delayed by Android and never stop the charger. |

### Units and limits

- Android's current contract is µA. Convert to mA by dividing by 1,000; battery-side watts are mA × mV / 1,000,000. For example, +1,350 mA × 4,000 mV gives +5.4 W at the battery.
- 900 mAh across 20 **percentage points** implies about 4,500 mAh if the reported level change is proportional to available charge. Phone percentage is quantized, gauge lag and load matter, and results can vary with voltage, temperature, and the charge interval.
- Comparing chargers requires the same phone, battery level band, workload, temperature and cable placement. Even a repeatable benchmark reports the phone's net charging, not the adapter's rated output.
- A repeatable capacity estimate is not evidence that a swollen, damaged or unsafe battery is healthy. Use the phone manufacturer's diagnostics or service guidance rather than this app for repair decisions.

### What still needs device verification

Check a same-signer update over 0.2.4 using a non-sensitive test history. On more than one phone and Android version, test USB and wireless charging, a charge limit that holds the battery while plugged in, no-reading gauges, sleep, notification and overlay controls, export and encrypted restore. If comparing charger power, label an independent external USB meter as **input power**; don't compare it directly with net battery power as if they measured the same point. No physical-device accuracy or laboratory calibration claim is made.

### Release identity

The public 0.2.4 APK and its archive copy match SHA-256 `ec86d6e77e316ab72c3ab2ab0b31b73a47dd1427207578c80c4ddccead0b4a6b`. The expected signing certificate SHA-256 for a compatible release is `5c6d45b77efeaf8bb7d6556114d13dd8bea36ccc7e7d01a3dbd1b6ba9d2b7213`. Never replace the live APK with an unsigned or differently signed candidate.

References: [Android BatteryManager](https://developer.android.com/reference/android/os/BatteryManager), [Android SystemClock](https://developer.android.com/reference/android/os/SystemClock), [AOSP Health HAL](https://source.android.com/docs/core/perf/health/implementation-2-1), [Android file providers](https://developer.android.com/training/data-storage/shared/documents-files).
