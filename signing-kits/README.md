# Signing kits (unsigned APKs: sign before installing)

Both apps use the original Nepal FM release key (`nepalfm.keystore`, certificate SHA-256
`1d0655e2b2e940ce23a5794670561392816230f751d561907a5b6bcfa9be43e5`). The key and its password
stay on your Mac; neither is in this repository or in GitHub secrets.

| Kit | Version | Unsigned SHA-256 |
|---|---|---|
| `browser-beta35/` | Nepal Browser 1.9.0 Beta 35, build 53, with the new icon | `98730ca39cd450cbfcd91ec58746d734b3570a8c075a73d40a20b3ff6f437678` |
| `Nepal-Radio-Patro-1.5.5-r4-Mac-Signing.zip` | Nepal Radio & Patro 1.5.5, build 16, rebuild 4 with the new icon | `1dca2d84e1e5bab7531707a07bf371acc559e6b2af6b674bd3bbe745b431befb` |

Sign: `bash sign-on-mac.sh /path/to/nepalfm.keystore` inside the kit folder (unzip the Radio kit first).
apksigner asks for the password. The script checks the unsigned checksum and refuses any other key,
so the result always updates installed copies. Run each kit's phone checks before publishing.

Built 21 Dec 2026. Browser: `browser-app/build-beta35.sh`, all of its checks passed; launched on an Android 15
emulator with a throwaway key. Radio: `kit-r4/build.sh` with Apktool 2.11.1 (SHA-256 matches Homebrew's pin),
24 station URL checks passed. Neither has been installed on a physical phone.

## Nepal Apps key (Scan, Print, Flight Finder, Video Player)

These four never had a permanent key, so no version could update the one before it. `nepal-apps/make-key.sh` makes one, once, on the owner's
Mac (`~/nepal-app-keys/nepal-apps.keystore`, alias `nepal-apps`); `nepal-apps/sign-on-mac.sh` signs the kits. The key and password stay there.
From 1.0.0-rc1 the app ids are permanent: `np.com.santoshkumaradhikari.scan` and `np.com.santoshkumaradhikari.print`. The older test apps have
other ids and stay on the phone; save their files before removing them.
