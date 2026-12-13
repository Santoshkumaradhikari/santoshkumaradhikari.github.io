# Nepal Browser 2.0 for Android · source preview

This is a separate Android development target. The production WebView app, signing configuration and download remain untouched. No Android APK has been built or tested for this target.

The preparation script checks out the complete tracked snapshots of [Brave's release repository](https://github.com/brave/brave-browser/tree/2ffae748e6be874a72acd83cc52465b574bd9dd2) and [Brave Core](https://github.com/brave/brave-core/tree/4760e2af3dc2b57220bb21f70fa26e9973aa71d5) at fixed commits. The latter uses Chromium 160.0.8195.35. Git history, release binaries, wiki and issues are outside the snapshots. Chromium and other dependencies are fetched separately by upstream init. Upstream license files and notices remain in each checkout. The Android core customizations are provided under MPL 2.0, subject to the upstream files' respective notices. See [MPL](https://github.com/brave/brave-core/blob/4760e2af3dc2b57220bb21f70fa26e9973aa71d5/LICENSE).

This applies Nepal Browser's existing icons, Android development labels and a separate development package ID, np.com.santoshkumaradhikari.browser.chromium, in the default Android channel. It seeds Shields custom filters and enables the experimental Android extension feature and its companion flags. Other upstream branding, endpoints and services remain. Release channels are unchanged. Do not distribute this development target as an official Brave build or a Nepal Browser update.

## What runs in the new target

* Use ordinary HTTPS tabs for Google and YouTube. Existing Beta 28 WebView code remains available in the parent project and is excluded from this build. The new target never reads passwords or imports account cookies. Website sign-in and persistence require live testing. Chrome account sync is outside this implementation.
* Personal and Work use separate installed apps with independent Android storage. Set `export NEPAL_PROFILE=work` for every preparation, build and verification command in a separate checkout. Personal is the default. There is no in-app profile switcher. Incognito uses upstream off-the-record storage. Downloads may remain visible across apps.
* The Chromium media pipeline and Brave YouTube PiP, background playback and fullscreen features replace the WebView bridge. Existing tests cover the old helper and panel only. The new engine needs device tests.
* Extensions are experimental. Upstream restrictions still apply. Do not enable untrusted extensions or assume Chrome Web Store compatibility.
* Run `node filters.cjs` to verify the shipped list against the old source. After reviewing source changes, regenerate with `node filters.cjs --write`. The 282 domains and 10 ad paths use third-party matching. 30 generic and 47 YouTube cosmetic rules hide ad containers. The custom-filter preference is editable. Saving an override replaces its default. Optional cookie rules hide prompts without granting consent. The 31 entries in sources.json document source URLs, original licence labels, format and level. They are not bundled subscriptions.
* Beta 28 download management, Cast, SponsorBlock integration, per-site settings, ad muting, advanced list parsers, bookmarks and local UI are preserved in source only. Review each against upstream equivalents before porting. Never duplicate video scripts or inject the old privileged bridge into Chromium.

## Device release checks

Use test accounts and verify a normal YouTube sign-in survives a cold start. Confirm Work and Incognito begin signed out. After closing every private tab, reopen one and check cookies, local storage and history. Test logout independently. Check PiP via Home and fullscreen on the S24 Ultra, move and resize for 60 seconds, then pause, resume, expand and exit. Confirm an intentional pause stays paused. Test a permitted extension, its removal and private access defaults. Compare Shields on and off with a controlled ad fixture and the same YouTube video. Verify unrelated player requests, search and sign-in remain functional. No zero-ad guarantee.

## Inspect the prepared source

From this directory use a dedicated empty directory outside the website repository. The commands below fetch the pinned snapshots and apply the 29-file overlay. They do not initialize Chromium.

```sh
python3 prepare.py "$HOME/nepal-source" prepare
python3 check.py "$HOME/nepal-source"
git -C "$HOME/nepal-source/src/brave" diff --stat
```

## Build on a separate Linux workstation

Init accepts a fresh path or the prepared checkout. It temporarily removes verified generated files and reapplies them after sync. Unrelated edits stop initialization. Follow [Brave Android setup](https://github.com/brave/brave-browser/wiki/Android-Development-Environment) and [Chromium Android prerequisites](https://chromium.googlesource.com/chromium/src/+/main/docs/android_build_instructions.md). Use x86-64 Linux, at least 100 GiB free before initialization with extra space for compilation, Git 2.41+, Node 26.13.1 or later in the 26.x series, and pnpm 11.28.11 or later as required by this snapshot. The following build sequence has not run on Linux.

```sh
root="$HOME/nepal-android"
python3 prepare.py "$root" init
(cd "$root/src" && ./build/install-build-deps.sh --android)
python3 prepare.py "$root" build
python3 check.py "$root"
```

The build action selects Static, ARM64 and APK. Inspect the resulting package ID with Android build tools before installation. Verify default browser intents, package authorities, icons, private data isolation, Shields updates, YouTube playback, intentional pause, full screen and PiP on a device. Review remaining brand assets, permissions, third-party services, update signing, license notices and corresponding source distribution before any public build. Nepal Browser bookmarks, local features, private profiles and preferences have no migration path yet. Never install over Beta 28 for testing.


## APK validation

Run `python3 verify_apk.py /absolute/path/to/output.apk "$ANDROID_HOME/build-tools/36.0.0"` on the development APK. It checks the signature, package, default label, ARM64 libraries and ZIP integrity. Compare the printed signer fingerprint against the expected development key separately. Passing these checks does not establish runtime compatibility.
