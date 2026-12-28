# Nepal FM Radio (web player)

`index.html` plays Nepali FM and online stations inside the page. The station list is inline in the page (`const ST = …`), so the page renders offline from the service-worker cache without fetching a catalogue.

Station fields: `id`, `n` name, `f` MHz (missing = online only), `p` place, `v` province (1 Koshi … 7 Sudurpashchim, 0 unknown), `g` group (`news`, `ktm`, `music`, `online`, `local`), `s` HTTPS streams in the order the player tries them, `o` the type of each link (1 official, 2 Zeno.FM, 3 directory), `w` the station's website if known.

A link is **official** when the stream is embedded on the station's own website (checked 20 Dec 2026 on the station sites listed by the old directory and OnlineRadioBox) or served from the broadcaster's own host (BBC, ekantipur). Official links are tried first. `streams.json` gives the type and evidence for every link.

Sources searched (20 Dec 2026): broadcaster websites, the earlier directory in this repo (17 Dec test record), `stream/repo/data/nepal-radio.json`, radio-browser.info, Zeno.FM's Nepal listings, OnlineRadioBox (`/np/`, all pages), NepalRadio.com station pages and Radio Artha Sarokar's partner-station list (`https://radio.arthasarokar.com/wp-json/ras/v1/stations`; its own live stream is the official link for Radio Artha Sarokar). Also checked on 20 Dec 2026: Live Online Radio (290 station pages; only links that clearly match a Nepali station were used, since many of its "Nepali" entries point to foreign stations), World's Radio (its stations are radio-browser's), TuneIn (returns only placeholder audio for Nepali stations outside Nepal), Streema and myTuner (no stream addresses in their pages).

The page's "More Nepali radio websites" section links to ten other Nepali radio sites, including Hamro Patro and Radio Garden. Linking to them is fine; their relay streams are still not used in the player.

Rules for streams:

- HTTPS only, so there are no mixed-content errors. HTTP-only links were retried as HTTPS and dropped if that failed.
- Each link must return MP3, AAC or Ogg audio (HLS followed to a segment) when opened. `streams.json` records the check date, every kept link and every dropped link with its reason.
- Relays on another radio or aggregator app's servers (Hamro Patro, Nepali Patro, Radio Garden) are not used. Hamro Patro was tried as a last backup on 24 Dec 2026 and taken out the same day: its server refuses audio requests that name another website, so using it needs Hamro Patro's permission.

Links per station: besides the addresses found in directories, each stream's other genuine addresses are included when they play: Zeno.FM edge mirrors (stream.zeno.fm, stream.zenolive.com, surfernetwork edges) and other mount paths on the same server (iTech `/stream`, `/live`, `/;`; SoftNep `/stream`, `/;`, `/stream.mp3`). Same-server addresses help when a mount fails but not when that server is down. Stations with a single server and mount keep one link; nothing is padded. `o`, `b` (bitrate from `icy-br`) and `r` (deprecated historical CORS eligibility; zero in current website, not rights) are per link.

Recording is unavailable pending verified broadcaster permission. Historical CORS measurements are not authorisation to save or redistribute audio.

Player: search (English or Devanagari digits), group and province filters, favourites and recently played in `localStorage` (`nfm-favs`, `nfm-recent`), next and previous, a mini player, Media Session (lock screen and headphone buttons), a sleep timer that fades out, keyboard shortcuts (`?` shows them), and automatic fall-through to a station's next link, then an offer to play the next station.

`sw.js` caches the page shell only (page, manifest, icons). It never caches audio or other parts of the site.

`config.js`, `auth.js` and `relay/` belong to the older page and are not loaded by the current one. `radios.json` is an older metadata-only export. The Android release is separate; old installed copies may still expose legacy features until upgraded.

Station pages (added 23 Dec 2026): the Websites dialog lists the station's own site, then its page on each directory in `stationDirectories`, then a Google search for directories with no matched page. Pages are in `stationDirectoryPages` (also `pages` in `streams.json`), matched by name and frequency. `stationRelays` holds Hamro Patro relay ids that gave audio on 23 Dec 2026; they open as links only and are still not used in the player. Relays that carry Hamro Patro's shared placeholder stream (`nsxexttokuhvv`) were left out.

`links.html` lists every link for every station in one searchable page. It reads `station-links.json` (streams grouped by server, relays, website and directory pages), made 23 Dec 2026 from the same data as `streams.json`.

The links button on each station (24 Dec 2026, earlier called Websites) lists every link held for it: all its streams, its website, directory pages, the Hamro Patro reference link, then searches.

28 Dec 2026: every stream was tested by listening (`scripts/radio_check.py`, workflow **Radio stream check**, report on the `radio-check-data` branch) and the result was put in with `scripts/radio_apply.py`. Of 612 entries 228 play in the page: 20 are new, 207 answered with sound, and 21 did not answer (`q:1`, shown as "may be off air", skipped by Next). Eight entries lost their stream because it announced another station. The other 384 had no stream we could confirm. Some more stations exist only over plain HTTP, which browsers block on an HTTPS page. A station can be tested by hand by adding `[id, url]` to `scripts/radio_review.json`.

Playback: tapping a stream under Sources plays it at once. If a link fails, each other link is tried once, wrapping round from the last to the first. The link that last played is remembered on the device (`nfm-good`) and tried first. In the Android app the native player does the same, from the station list this page gives it, so the app needs no new version when streams change.

Stations with only an http stream (28 Dec 2026): `http-streams.json`, the same as `HTTP` in the page and `STREAMS` in `relay/worker.js`. The Android app plays them directly. The website uses the relay `nepal-radio-relay` on the owner's Cloudflare account (free plan: 100,000 station starts a day). After changing `relay/worker.js`, deploy it again (`wrangler deploy` in `relay/`). To switch it off, empty `RELAY` in the page; to drop a station, remove it from all three places. The relay reaches only the listed streams and refuses other websites. Test: workflow **Radio relay test**.

Every station, confirmed or not (29 Dec 2026, Nepal time): the owner asked for every station and link on his lists (newest: `nepal-radio-634-stations-2026-12-09-v8.csv`) to be in the page whether or not it works. The page now has 651 entries: the 612 before, 37 from his lists that were missing, and two more Radio Nepal provincial channels. His 634 rows contain 13 second spellings of a station already listed; those names are in `aliases`, so searching for them still works.

- `q:2` = no link has ever answered our test ("Not confirmed" on the card; Next skips it; the mark goes away on a device once the station has played there). `q:1` = played before, silent in the last check.
- `u` = how many links at the end of a station's list did not answer. They can be chosen under Sources but are not tried by themselves while there are confirmed ones (`reach`).
- The relay was deployed again on 28 Dec 2026 (20:52 UTC) with 20 more http-only stations, 40 in all. `HTTP_UNSURE` in the page = 18 of them that no test has heard yet (`q:2`). In the app, streams on servers outside its `SitePolicy` list go through the relay too.
- Stations without a stream of their own open the Sources dialog when tapped, with their Hamro Patro link where there is one. Hamro Patro and Nepali Patro relays are still not used in the player.
- Still left out: addresses that announced another station, foreign stations with a similar name, web pages, and addresses with a broken certificate (no browser opens those).

Wider search (night of 28 Dec 2026): the owner asked for every Nepali, mother-tongue, culture and festival station that can be found. The page went from 651 to 882 entries. Read: Zeno.FM, Online Radio Box, Radio Browser, NepalRadio.com and other directories, open station lists on GitHub, Wikipedia's FM table and the member list of the community radio association ACORAB (`ACORAB` in the page). 231 new entries: 27 heard playing, the others with a link that did not answer (`q:2`) or with name, frequency and town only. 60 listed stations got more links.

- `LANGS` = language per station (shown on the card), `TOPICS` = the filter buttons Mother tongues, Bhajan & faith, Folk & old songs and Abroad, with the words search finds them by. A station can be in more than one.
- The relay was deployed again on 28 Dec 2026 (22:36 UTC) with 24 more http-only stations, 64 in all; three of the 24 have been heard (Bodhi FM, Janata Radio, Triveni Times FM), the others are in `HTTP_UNSURE`. `HTTP_WAIT` is for http-only stations put in the page before the relay has them: the app plays them, the website shows "In the app".
- Sky FM 106.6 lost the link that announces "Websoft IT Nepal Online Radio"; that is its own entry now.
- Left out: streams that announce another station, foreign stations with a similar name (Classic FM UK, Radio Everest Italy, Shakthi FM, Radio San Diego and others), and online radios whose server name no longer exists and that have no frequency.
- No station only for Dashain, Tihar or another festival was found.

Direct buttons in the player (28 Dec 2026): the owner asked for every link to play inside the player instead of opening other websites. `#plinks` is a row of buttons in the player: each stream, then each radio directory whose page uses a stream we hold (`stationPlays`, 300 buttons for 130 stations). They play our copy of the address, straight from the station's server; buttons on the same stream light up together. Sources shows the same under "Play here" and folds other websites away. `stationPlays` numbers point into `ST[].s`, so rebuild it when a station's links change: run `scripts/radio_page_sources.py` (workflow **Radio page sources**) and match by server and port. Radio Browser and World's Radio list Hamro Patro relays for about 50 stations; those, and pages of Streema, myTuner, TuneIn, Radio Garden and Hamro Patro, stay as outside links. Hamro Patro also forbids showing its pages in a frame (`X-Frame-Options: SAMEORIGIN`). The `proxy.liveonbd.com` address of Radio Kantipur was another website's relay and was removed.
