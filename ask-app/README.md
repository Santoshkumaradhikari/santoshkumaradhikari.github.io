# Nepal Ask (Android) — offline and online answers

Native Java app. Package `np.com.santoshkumaradhikari.ask`, minSdk 26, targetSdk 35, 64-bit ARM only
(the on-phone AI engine ships native code for arm64-v8a). Download page: `/ask/`.

## How a question is answered (all answers appear inside the app)

1. **`Knowledge`** (instant, offline). In order: `Calc` (arithmetic, percentages, leap years, units including
   ropani/aana/bigha/kattha/dhur and tola), `NepaliDate` (today, BS ↔ AD, tithi, next festival dates),
   `assets/facts.json` (hand-checked facts), and `assets/glossary.json` (The Investor's Canon glossary).
   It answers only when it is confident; anything else falls through.
2. **Online, in the app** (`OnlineAi`):
   - **Google Gemini** with Google Search grounding, using the user's own free key from Google AI Studio
     (Settings → "Get a free key"). The app picks the newest stable `gemini-*-flash` model the key can use, sends the
     last 3 questions and answers so follow-ups work, and shows the search sources as links.
   - or any **OpenAI-compatible** service the user enters (Groq, OpenRouter…), without web search;
   - with no key: a short **Wikipedia** summary (MediaWiki API, no key; CC BY-SA, linked to the article).
   Keys stay in app-private storage (`allowBackup=false`) and go only to their own service.
3. **`LocalAi`** (offline): MediaPipe LLM Inference (`com.google.mediapipe:tasks-genai`, Apache-2.0).
   `ModelFetcher` downloads a model **by itself** on first start, through Android's DownloadManager, on Wi-Fi only
   unless the user allows mobile data: Qwen 2.5 1.5B Instruct (phones with 6 GB+ RAM) or 0.5B (4–5 GB), from
   `huggingface.co/litert-community`, choosing the 8-bit `.task` file from the Hugging Face file list at download time.
   `ModelReceiver` moves the finished file into place. Users can still import or link another `.task` model.
   When the model says `[ONLINE]` (unsure) the app tries Wikipedia if online.
4. **`Memory`**: every online answer is saved on the phone (last 400) and reused, with its date, when the same question is asked offline.
5. Last resort: open the question on a website (`Engines`: Google AI Mode, ChatGPT, Perplexity, Copilot, DuckDuckGo AI).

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
- Gemini answers with a real key, and the Wikipedia lookups (those hosts were not reachable from the build machine;
  the request and response formats follow the public documentation).
- The automatic model download: the Hugging Face repositories `litert-community/Qwen2.5-1.5B-Instruct` and
  `…-0.5B-Instruct` and their file names could not be checked from the build machine. If a download fails, Settings shows why,
  and a model can still be imported by hand.
- Whether each website keeps accepting its `?q=` link and loads inside a WebView. If one stops, update its URL
  in `Engines.java`; the browser button is the fallback.

## 0.4.0 Research Studio
Gemini Flash-Lite, Groq GPT-OSS and OpenRouter free routing use separate, user-created keys stored in Android Keystore. Automatic fallback is opt-in and excluded for custom services and provider refusals. Keep projects unbilled: the app cannot check billing, and free limits and model availability change. No shared credential or automatic charge. Online answers distinguish search metadata from unverified model output; Crossref DOI lookup retrieves scholarly metadata, not validation. Data-only visuals support native tables, bar/line/pie plots, coordinate plots and flow diagrams. Pasted fenced nepal-visual JSON can be rendered locally. Existing offline tools remain.
