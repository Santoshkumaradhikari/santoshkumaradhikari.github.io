# Ganana (गणना) — Nepali calendar and calculators (Android)

Native Java, no libraries. Package `np.com.santoshkumaradhikari.ganana`, minSdk 26, targetSdk 35. Download page: `/ganana/`.
Everything works offline except the NRB exchange rates (the only use of the INTERNET permission).

[0.3.1 release audit, source references and distribution limits](RELEASE-AUDIT-0.3.1.md).

## Build

```bash
export ANDROID_HOME=~/Library/Android/sdk
export GANANA_KEYSTORE=~/nepal-browser-keys/ganana.jks
export GANANA_KEYSTORE_PASSWORD="$(cat ~/nepal-browser-keys/ganana-password.txt)"
gradle --no-daemon assembleRelease testDebugUnitTest lintVitalRelease  # JDK 17, Gradle 9.3.1, SDK 35
```

Never regenerate the key (alias `ganana`, cert SHA-256 cdae406958f6e6d8e1458184360d0270c22f9bdaffa72885196c72224fe8731d).
Bump `versionCode`/`versionName` for each release, and copy the APK to `ganana/ganana.apk` and `ganana/versions/ganana-<ver>.apk`.

## Data

- `app/src/main/assets/patro.txt` is made from the website's `patro/data.js` (the same calendar as `/patro/`):
  `python3 tools/gendata.py ../patro/data.js app/src/main/assets/patro.txt`. Re-run it when the website's data changes.
- BS 2000–2083 month lengths are checked by `PatroTest` against `src/test/resources/bs_reference.csv`
  (the independent table of the MIT-licensed npm package nepali-date-converter 3.4.2; see [upstream notice](app/src/test/resources/NEPALI-DATE-CONVERTER-LICENSE.txt)). From 2084 the months are calculated
  (Surya Siddhanta) and the app marks them.
- `Astro.java` is a port of the website's panchang code (Surya Siddhanta sun and moon, NOAA sunrise).
- Tax and fees are scenario estimates. Key defaults are in `Money.java`; not every default is editable. See the release audit for current sources and gaps.

## Code

- `Patro`, `Astro`, `Money`, `Measures`, `Nepali`: pure Java, unit-tested in `src/test`.
- `MainActivity` (home), `ToolActivity` (hosts one `Tool`), one class per tool (`CalendarTool`, `MeterByajTool`, …).
- `Ui` builds the cards and fields in code. `tools/IconGen.java` draws the website icons (same design as the adaptive icon).
