# In-app station player 1.5.5 candidate

**Source only. Not the live Android release.** The Android 1.5.4 download is unchanged until an in-place upgrade can be signed with its original signing key. Do not use a different key or publish an unsigned APK as an update.

[The official-first directory](https://santoshkumaradhikari.com.np/radio/) is already live. Its reproducible base is Git commit `a465313c9de9cf5bcfd45b0472a128cb61167f77`.

The [reproducible source archive](./in-app-player-1.5.5-source.zip) includes Java, URL policy tests, the pinned directory snapshot, and the scripts used to build the unsigned candidate from the published 1.5.4 release. It does not contain an APK or signing credentials. Unpack it and read the build instructions.

The candidate opens an approved station or provider page in a separate player view without the main Radio & Patro native bridge. The station’s own controls remain intact. No raw audio is extracted or relayed. Returning to Radio closes the station panel and stops its audio. Screen-off playback in this mode is not confirmed.

Build, APK structure, and 11 URL checks passed. No physical-device playback test has been completed. The prepared release candidate is build 16, package `np.com.santoshkumaradhikari.radio`, unsigned SHA-256 `8948527e23d646c6230b2510f3caf106fd55fa7eda02802701e8017ee6b921d5`.
