# Nepal Ask (Android) — offline and online answers

Native Java app. Package `np.com.santoshkumaradhikari.ask`, minSdk 26, targetSdk 35, 64-bit ARM only
(the on-phone AI engine ships native code for arm64-v8a). Download page: `/ask/`.

## How a question is answered

1. **`Knowledge`** (instant, offline). In order: `Calc` (arithmetic, percentages, leap years, units including
   ropani/aana/bigha/kattha/dhur and tola), `NepaliDate` (today, BS ↔ AD, tithi, next festival dates),
   `assets/facts.json` (hand-checked facts), and `assets/glossary.json` (The Investor's Canon glossary).
   It answers only when it is confident; anything else falls through.
2. **`LocalAi`** (offline), if the user has added a model: MediaPipe LLM Inference (`com.google.mediapipe:tasks-genai`,
   Apache-2.0) runs a `.task` / `.litertlm` model on the phone. The prompt tells the model to reply `[ONLINE]` when the
   question needs live information or it is unsure; the app then offers online search instead of showing a guess.
3. **Online**, the user's choice each time (`Engines`): Google AI Mode, ChatGPT, Perplexity, Microsoft Copilot,
   DuckDuckGo AI. Each opens its own website with the question filled in (`WebActivity`, or the browser).
   The app never calls their private APIs, copies or stores their answers.
   Questions about news, prices, weather or results (`MainActivity.needsLive`) skip step 2 when the phone is online.

No account, no analytics. Chats are kept in SharedPreferences on the phone (last 200).

## Offline data

`python3 ask-app/tools/build-assets.py` (run from the repo root) rebuilds `glossary.json` and `patro.json` from
`investors-canon/data/glossary-terms.json` and `patro/data.js`. The workflow runs it before every build, so
the app always matches the website. `facts.json` is written by hand: keep to facts that do not change, and check
each one; anything that changes (prices, office holders, results) belongs online.

## Build and test

```bash
export ANDROID_HOME=~/Library/Android/sdk
cd ask-app
./gradlew --no-daemon testDebugUnitTest assembleDebug
```

`KnowledgeTest` asks the offline brain real questions (maths, dates, festivals, facts, glossary) and also checks that
open questions ("write a poem", "who is the prime minister") are *not* answered from the built-in list.

Signed release: set `ASK_KEYSTORE=~/nepal-browser-keys/nepal-ask.jks` and `ASK_KEYSTORE_PASSWORD`, then
`./gradlew assembleRelease`. The key never goes in the repository. Never regenerate it.
GitHub Actions (`.github/workflows/nepal-ask-apk.yml`) builds, tests, signs and publishes to Releases on every push
to `ask-app/`, once the two signing secrets are set. Bump `versionCode`/`versionName` in `app/build.gradle` for each release.

## Not yet tested

- The offline AI on real phones (no ARM device or emulator was available when it was written). Check: model import,
  first-answer load time, CPU vs GPU, and memory on 6 GB phones.
- Whether each online service keeps accepting its `?q=` link and loads inside a WebView. If one stops, update its URL
  in `Engines.java`; the browser button is the fallback.
