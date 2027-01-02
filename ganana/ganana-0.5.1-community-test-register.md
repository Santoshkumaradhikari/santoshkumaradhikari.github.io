# Ganana 0.5.1 Community Test — 2 January 2027

- Candidate: 0.5.1-community-test (version code 11), isolated package `np.com.santoshkumaradhikari.ganana.communitytest`. Android 8+ (minimum API 26); target API 35.
- Purpose: community-oriented bilingual navigation and search, ten categories, favourites/recent entries, light/dark styles and clear distinctions between native tools and website workspaces.
- 261 directory entries: 233 native entries (30 everyday and 203 catalogue entries; some link to the same tool) and 28 website workspaces. Not 261 independent offline calculators. Website tools may need network access.
- Existing regular 0.4.6 calculation logic is preserved; the advanced exact scientific calculator remains a web workspace.
- [CI run 53222978348](https://github.com/Santoshkumaradhikari/santoshkumaradhikari.github.io/actions/runs/53222978348), all three jobs passed: build/unit/lint, Android 10 (API 29), Android 14 (API 34).
- 62 JVM tests, zero failures/errors/skips. Emulator checks: launch, tools, focused EMI search (2 results), favourites, recent, native loan calculator, cold relaunch persistence, all ten categories, website label, dark mode and crash log. APK and all four artifact ZIP checksums verified.
- Debug-signed research/test APK, not a regular update. Physical test on Samsung Android 17 remains pending; minimum API 26 and all individual calculations were not individually device-tested. Regular release signing and upgrade validation are pending. No academic accreditation or certification of medical, financial, engineering, cadastral or other results.
- APK SHA-256: `17897220684d56b954ff9c895253e61dbabf9e52e267b6a5b0bd0b35dd451c40`
- Test certificate SHA-256: `5dfa2eca9af8f093d30ced560f9e921ce2ccfc31d4536328ddc9ca583d143324`
- Source baseline: `d92541c152f388b3af2a51c3826f7221e6b5f253`. [Reviewed source patch](ganana-0.5.1-community-source.patch).
