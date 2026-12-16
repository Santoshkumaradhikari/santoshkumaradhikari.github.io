# Ganana audit, 16 Dec 2026 (0.1.0 → 0.2.0)

A line-by-line read of all the 0.1.0 code (26 Java files, manifest, build, themes), the rates it relies on, and
the release APK. Each finding gives its effect and what 0.2.0 does about it.

## Fixed in 0.2.0

| # | Area | Finding | Effect | Fix |
|---|------|---------|--------|-----|
| 1 | All screens | Rotating the phone (or folding, split screen) recreated the screen; views built in code have no saved state | Everything typed was lost and choices reset | `configChanges` for orientation and size changes on both activities (dark-mode changes still redraw) |
| 2 | EMI, FD, Interest | No upper limit on the term; FD loops once per quarter on the UI thread | Typing a long number (e.g. 999999999 months) froze the app (ANR); 1,000-year EMI built 12,000 schedule rows | Terms capped at 50 years (EMI, FD, savings) and 100 years (interest), with a message |
| 3 | Exchange rates | One currency with a missing or malformed rate failed the whole NRB response | No rates shown at all | Bad rows are skipped; empty result reported; unit forced ≥ 1 |
| 4 | Exchange rates | Network thread posted to a closed screen; connection never closed | Wasted work after leaving the screen | Checks `isFinishing()`, closes the connection in `finally` |
| 5 | Calendar | Day cells had no spoken label | TalkBack read loose digits ("१ ७ 16") | Each cell says its BS date, AD date, tithi, holiday and today |
| 6 | Home | Tiles had no spoken label; header tap had no press feedback (ripple was overwritten) | Accessibility, feel | Content descriptions; ripple as foreground |
| 7 | Number fields | Autofill could offer names/addresses on number fields | Samsung keyboard suggestions over fields | Autofill off for calculator fields; each field labelled for TalkBack |
| 8 | Date converter | Switching BS→AD / AD→BS jumped back to today | Lost the date being converted | Keeps the current date and shows it in the other calendar |

## Checked and correct (no change)

- BS calendar data: 2000–2083 month lengths match an independent published table exactly (unit test, all 84 years); 2084+ is calculated and labelled.
- Money maths re-derived by hand: EMI and schedule (last month absorbs rounding), flat → reducing bisection, FD quarterly with TDS, share buy/sell costs and CGT on the gain over the full cost, meter byaj simple/compound and legal-limit comparison, land factors (exact), tola = 11.6638038 g.
- Security: only `MainActivity` is exported; HTTPS only (no cleartext); no WebView; no logging of user input; no secrets in the APK; the signing key is outside the repository; INTERNET is used only for nrb.org.np.
- Release APK: signed by the Ganana key (SHA-256 cdae4069…e8731d), not debuggable, lint 0 errors.

## Known limits (not bugs; stated in the app)

- Tithi end times, nakshatra and yoga can differ from printed patros by minutes (Surya Siddhanta); 2084+ month starts can be a day off.
- Festival holidays follow the usual national list; the Government's yearly list can differ.
- Tax, tariff and broker rates are as published by secondary sources, dated, and editable on screen.
- NEA VAT base: publications differ (energy above 50 units vs whole bill); the app uses the first and says so.

## New in 0.2.0

Income tax 2083/84, NEA electricity bill, savings/RD/SIP, bonus/right/dividend, percent, BMI and daily needs,
pregnancy due date (BS/AD), add days and working days, world time, SEE/NEB GPA, and search on the home screen.
`EverydayTest` checks them against worked examples from the cited sources (22 unit tests in total, all passing).

## Not added, on purpose

US-only calculators (401k, IRA, FHA/VA, Social Security), and anything needing live prices without a legitimate
public source (gold rate, fuel price, remittance fees): the user enters those rates instead.
