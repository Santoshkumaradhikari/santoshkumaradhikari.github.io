# In-app station player 1.5.5 candidate

**Unsigned. Not the live Android release.** The 1.5.4 download stays live until three things happen: the candidate is signed with the original release key, installed over 1.5.4 on a real phone, and the checks in [PHONE-TEST-1.5.5.md](./PHONE-TEST-1.5.5.md) pass. Never publish an unsigned APK, or one signed with a different key, as an update.

- [Mac signing kit](./Nepal-Radio-Patro-1.5.5-Mac-Signing.zip): the unsigned APK, `sign-on-mac.sh`, sources and the phone test. Run `bash sign-on-mac.sh /path/to/nepalfm.keystore`. The script refuses any key other than the live app's.
- [Source archive](./in-app-player-1.5.5-source.zip): the same files without the APK.

Build 16, package `np.com.santoshkumaradhikari.radio`. Unsigned SHA-256: `bc3e30f394b8e60092c22cc4a29f216eda574b230eb831390bb4973733926230`. Required signer: `1d0655e2…43e5`.

## What changes from 1.5.4

When you tap a station link, 1.5.4 opens it in your phone's browser. 1.5.5 opens it in a station panel instead:

- The panel names the page: **Official live page**, **Official website · may not have a live player**, or **Other listening page**.
- **Next source** cycles through the station's listed sources without losing your place in the directory.
- **Open in browser** is always available. After a failure, **Retry** and **Report link** appear.
- Plain messages for no internet, an unreachable site, possible country or network restriction (401/403/451), a missing page (404/410), and server or certificate errors.
- No native bridge, no stream extraction or relay. Links to other sites, downloads and pop-ups are blocked.
- **Back to radio** closes the panel and stops its sound. Screen-off play and lock-screen controls are **not** promised for station pages, and this is not the old background player.

Patro assets are byte-for-byte the same as 1.5.4. 24 automated URL, source and message checks passed. No phone or emulator test has been done yet.
