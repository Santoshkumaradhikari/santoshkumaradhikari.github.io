# Battery Monitor 0.2.10: smooth scrolling (build 12)

Until 0.2.9 the Now screen was thrown away and made again every 3 seconds, on the drawing thread, together with its
database and usage queries. While the page was being scrolled this showed as a jerk.

- Each part of the Now screen is made once. A refresh puts new values into the same parts (`Slots`), and writes only values that changed.
- Nothing changes while a finger is on the page or the page is still moving (`ScrollRest`). The newest reading is shown when it rests.
- Readings and history are worked out on a background thread (`NowData`). History is worked out again after 20 seconds, or at once when the level, charger or charging state changes.
- The screen gets new parts only when it needs different ones, for example when the charger is plugged in. The place on the page is kept.

Measurements, formulas, stored history and permissions are the same as in 0.2.9.

`device-tests/smooth.py` compares two versions on an emulator. A physical phone has not been used.
