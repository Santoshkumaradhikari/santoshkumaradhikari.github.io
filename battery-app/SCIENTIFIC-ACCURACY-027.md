# Battery Monitor 0.2.7 Scientific Accuracy Beta (build 9)
25 December 2026. Candidate, not lab validated. 0.2.6 remains the regular download until a matching release signer and testing are verified.

## Implemented
- Documented Android µA default; no 1,000x magnitude-only override. Three matched counter windows required for alternative unit. Reject implausible current, voltage, temperature, invalid SOC and absent battery. A poll timestamp is not a hardware sample timestamp; display that limitation. Strict nonstandard sign evidence, avoid guessing paused magnitude-only direction.
- Separate current integration and counter edge tracking, direction-aware power and energy, separate power/temperature coverage, no inventing values on missing data. Non-destructive DB migration preserves old sessions, resets the capacity-method epoch and legacy calibration. Partial sessions do not survive unvalidated service restarts. Power peaks separate charging and discharging; exported energy is signed net battery Wh, not charger input.
- Data quality card shows unit/sign provenance, usable and paired sessions, illustrative SOC-step sensitivity, poll age and clear uncertainty wording. Repeated estimates are not independent calibration or confidence bounds. Missing readings are not zero.
- Conditional charging-time projection based on comparable recent charging source, screen state, battery temperature and complete edges; require three edges per SOC band; no extrapolation through missing bands. Show observed min/max duration envelope, not statistical confidence. Manual selected alert target is not Android's enforced charging limit; OS estimate remains preferred where supplied.
- Device-reported remaining energy (nWh/1e9 → Wh) when available; observed net battery Wh from trapezoidal integration, with power coverage; separately manually entered optional USB-meter average W and duration, clearly not a phone measurement and never used to infer efficiency.
- History, sleep and overnight calculations fail closed for insufficient coverage; per-app drain remains whole-device context, not attribution. Charger comparison requires >=90% power and temperature coverage; 60-second benchmark requires >=54 valid calibrated samples. Removed stale 0–100 charge-score claim.
- 26 measurement/forecast checks (including prior checks updated for the strict policy), existing chart and export tests must pass in CI.

## Physical validation gate — not performed
On each Galaxy S24 Ultra and Pixel 6 Pro, record exact build, OS, charger, cable, design reference (typical vs rated), meter brand/serial/calibration information, ambient/battery temp, screen state, charge limit, and start/end times. Use ordinary charge sessions with usual battery limits. No repeated full discharge or heat stress.

| Test | Repeat | Acceptance before making claims |
|---|---:|---|
| Android reported %/voltage/temp/current sign | wired and wireless, unplugged, paused, full, screen on/off | Correct unit, no inferred wall W, missing/stale labels; compare with Android diagnostic paths when supported |
| Net-power calculation and charge integration | three or more comparable sessions | Reproduce CSV current × voltage and time-weighted Wh/mAh, reconcile only covered duration and report systematic uncertainty |
| External USB meter | three or more matched 10-minute ordinary charge windows | Verify independently measured USB input W and Wh; never equate USB input with net-cell power. Note meter accuracy and phone workload |
| Capacity | >=3 suitable sessions with >=15 percentage points | Publish individual estimate, spread and counter comparison; no absolute accuracy without an independent reference method |
| Forecast | >=10 predictions at matched SOC/charger toward usual target | Report MAE, median absolute error, coverage and failures; compare Android estimate, constant-rate and history prediction out of sample |
| Sleep/overnight, interruptions, foreground monitor | normal usage, reboot, clock change, app stop, >2-minute gaps | Avoid extrapolation or stale readings; measure monitoring-on vs monitoring-off overhead on the same device and comparable conditions |
| Database and alarms | upgrade disposable 0.2.6 history, permissions denied/allowed | Old history retained, new method not pooled, no crash; notifications may be delayed and not safety controls |

External meter measures input to the device, not independent charge/current inside the cell. Service or laboratory equipment is needed for absolute battery-capacity calibration. No validated percent accuracy is claimed.

Primary references: https://developer.android.com/reference/android/os/BatteryManager and https://developer.android.com/reference/android/os/SystemClock . Samsung S24 Ultra rated and typical capacity differ: https://www.samsung.com/uk/business/smartphones/galaxy-s/galaxy-s24-ultra-titanium-gray-256gb-sm-s928bztgeub/ .
