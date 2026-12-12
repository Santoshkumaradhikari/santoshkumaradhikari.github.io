# Nepal Browser 1.9.0 Beta 15 · Build 33

APK SHA-256 is ff60960705391b2752274e3aa8e0b449a49cc93771e1a3fbb397c7e6fa4f2ff7.

## What changed

Built-in domains are ready before the first page and remain enabled while lists reload. There are 282 unique bundled entries. Standard keeps the site's own requests. Aggressive adds selected first-party advertising paths. Maximum and higher use supported filter syntax and exceptions. Extreme modes no longer block stats and metrics by name alone. The native player checks each initial media or playlist resource request against the direct stream host's Shields policy. HTTP redirects within a request and ads mixed into programme content can still pass.

The loader permits up to 32 MiB for AdGuard Tracking Protection and URLhaus and 16 MiB for other lists. It skips at most 128 lines over 16 KiB and rejects excessive input. Only restricted uBlock filenames resolve against a fixed HTTPS directory, with no include redirects, depth above three or more than 24 referenced files. Last valid lists survive failed downloads. URLhaus host and exact path entries are stored as compact fingerprints. A path rule cannot block the entire shared CDN. Unsupported scriptlets, regex and resource types remain unsupported.

YouTube automatic Skip defaults on with Shields, respects saved choices and requires a visible enabled button. PiP is eligible but an invisible button cannot be clicked. YouTube Music and top-level privacy-enhanced player hosts are included. Embedded third-party frames are not guaranteed. Netflix recognition is experimental and depends on a visible numeric countdown in a known player container. The helper releases a stuck marker after a 45-second timer. An unmute is respected. This does not remove ad time.

## Test boundaries

The same 29 provider snapshots used for the Build 32 audit were replayed with 12 downloaded include files through the Java intake and rule parser. 29 passed offline versus 24 previously. A list passing validation does not mean every rule is supported. The host JVM used a 192 MiB heap limit. Actual phone memory, list versions, network failures and browser rendering can change results. Prior list versions can remain cached until refreshed.

The same 33 illustrative URLs across six enabled levels produced 198 decisions. Eight additional blocks and five fewer false positives occurred in this sample. No percentage of real ads blocked can be inferred. Source counters at Pro Max were 490,181 domain hashes, 61,114 network rules, 142,235 cosmetic entries and 2,221 selected TrackerDB hashes. Counts overlap. Run bash browser-app/verify-release.sh using the README prerequisites for packaged regression checks.

Physical Android, signed-in YouTube and Netflix, PiP visibility and native streaming remain unverified. On a phone, compare normal and private pages, login, consent, ad breaks and PiP with Shields off and on. Check that playback and sound return, that intentional mute persists and that toggling protection works. Roll back filtering with the per-site switch if necessary.

## Snapshot record

| Source | SHA-256 | Intake |
|---|---|---|
| easylist | adf747f4253aeb58c1c9ef0e8924f1c9d4ff681a07b1cf11bbcd1fdbb377fdf7 | OK |
| easyprivacy | 2e67d1d5dfdb9ff00e2a6da617899dd66f9aa4348fd251182b6830e0f6db4d4e | OK |
| adguard | bf0cbc4bf4dddf1944338525e2f0088971ac1b708d47f710160e5a782626350d | OK |
| adguardmobile | 5a1aaf9a4c9a06ca3deba0ccada8b738dc77c8318edff0f3d1ba0fdbdf06c6c9 | OK |
| indian | a2f610ab587064c89d50c32663c2ec70c34e3e8f1c0d3d4a99dfd5ad8c4cab23 | OK |
| hagezi | eaadb0e37c314b80e87c16ce6474c08cc49269b6ff5d5b3d63bb37befc06f614 | OK |
| steven | b5ad17b21644f43ea6812e81d13315ce3805e71c02dd5b6ba7ab743a4c7a90d1 | OK |
| oisd | b88b28e88c3d9d909b6e03044cc3792a9cabe18e075cfdb7d8720364ae6ea633 | OK |
| adaway | 8c925c37a5eaa5e1c582c76e12301797861addee5ad0fa0e6e46c9dd0136fe55 | OK |
| anudeep | 4cbe4ca57d726b9964f5b782cc7c211243cd7f7fa4b5947af3a2b3ec3560477e | OK |
| agdns | a77dc859085f808bcca7564da1b8d9d230d507a1f81817e905781f2901500d1f | OK |
| agtrack | 92da9bec09663ab5b9fb29df42f49ca332c1a28891459f52340d5adc1f49bfb2 | OK |
| agsocial | c6192a2698c00d1ca83ce1378265be695a21eaafd51eeced6b9f2942fc1a453a | OK |
| agcookies | c25d51891d7d88884124d690abb4e9f2e1a31ef8e5c0acadadf4438b0bbb00c1 | OK |
| agpopups | 6187206a50c006ea4993eac476ba6000b9930bb71bedea2a6371c65607b13121 | OK |
| agappbanners | 7a415aa518a46327b2f53a8597738859f6b1af46737a30311288cd2e549ea9c0 | OK |
| agother | 25000d7fb4734caf4cc453cd88fd28034acd240eb40e2e653932c9797d46cc1d | OK |
| agwidgets | df1856d394ce0e2e382c2b2e0fd5622452ba79f46e2dfa99be772eebbf4c2cb9 | OK |
| ubo | 1cab5cf7b057db0f81403c5e020fabbc88dc8cf68c94b46d7f1cdcf550e65d44 | OK |
| uboprivacy | e0ea222bef59c775041cc3763a6a7b7f41c12b6799aa37a69062935b08cefe04 | OK |
| ubobadware | 2ae484f9a208cbcaa01de4c31ccf0831ca3526e4b00adfd9d1e84ec1859b687b | OK |
| uboquick | 23259b845fc83f34d72a28d9efe3050469a78f7a63b11a10b4c5a170117f517e | OK |
| ubounbreak | 7331db50c658883e8b8d09a9a3e6575fc638c7c8be204dae5c21790796438be5 | OK |
| uboannoy | f6b99bdd54bd011d982ece7dd3774fbc33ea000d7977c5f0c3bdc06665dd1b63 | OK |
| plowe | c33294146eb19ec51976213413ca60d45f5bdc74885e7fc0dc3dd30484969aea | OK |
| urlhaus | 22c27dddffd69b68a873f798a1e2112e67287d26d485255b69772138cb5f92a0 | OK |
| bravefp | 3c921ef9feffc085e81475f54047085fefe15b2e4e00dd880f28912512029f5f | OK |
| braveunbreak | 2107873f2a1d26d051ec3aeb50837c9ca3965ce5693917864bd59837749c8ece | OK |
| trackerdb | ac9cd3e518ca368a54c19e7ab8921d6e937cdb53ba8a8ab6a77466f2444e307d | OK |

## Changed decisions

| Level | Page | Resource sample | Result |
|---|---|---|---|
| 2 | news.example | news.example/ads/banner.js | Blocked |
| 2 | m.youtube.com | www.youtube.com/api/stats/ads | Blocked |
| 2 | m.youtube.com | www.youtube.com/pagead/interaction/ | Blocked |
| 2 | www.netflix.com | ads.netflix.com/example | Blocked |
| 3 | news.example | news.example/ads/banner.js | Blocked |
| 4 | news.example | news.example/ads/banner.js | Blocked |
| 4 | news.example | stats.sports.example/cricket.json | Allowed |
| 5 | news.example | news.example/ads/banner.js | Blocked |
| 5 | news.example | stats.news.example/cricket.json | Allowed |
| 5 | news.example | stats.sports.example/cricket.json | Allowed |
| 6 | news.example | news.example/ads/banner.js | Blocked |
| 6 | news.example | stats.news.example/cricket.json | Allowed |
| 6 | news.example | stats.sports.example/cricket.json | Allowed |
