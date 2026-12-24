# Nepal FM Radio (web player)

`index.html` plays Nepali FM and online stations inside the page. The station list is inline in the page (`const ST = …`), so the page renders offline from the service-worker cache without fetching a catalogue.

Station fields: `id`, `n` name, `f` MHz (missing = online only), `p` place, `v` province (1 Koshi … 7 Sudurpashchim, 0 unknown), `g` group (`news`, `ktm`, `music`, `online`, `local`), `s` HTTPS streams in the order the player tries them, `o` the type of each link (1 official, 2 Zeno.FM, 3 directory), `w` the station's website if known.

A link is **official** when the stream is embedded on the station's own website (checked 20 Dec 2026 on the station sites listed by the old directory and OnlineRadioBox) or served from the broadcaster's own host (BBC, ekantipur). Official links are tried first. `streams.json` gives the type and evidence for every link.

Sources searched (20 Dec 2026): broadcaster websites, the earlier directory in this repo (17 Dec test record), `stream/repo/data/nepal-radio.json`, radio-browser.info, Zeno.FM's Nepal listings, OnlineRadioBox (`/np/`, all pages), NepalRadio.com station pages and Radio Artha Sarokar's partner-station list (`https://radio.arthasarokar.com/wp-json/ras/v1/stations`; its own live stream is the official link for Radio Artha Sarokar). Also checked on 20 Dec 2026: Live Online Radio (290 station pages; only links that clearly match a Nepali station were used, since many of its "Nepali" entries point to foreign stations), World's Radio (its stations are radio-browser's), TuneIn (returns only placeholder audio for Nepali stations outside Nepal), Streema and myTuner (no stream addresses in their pages).

The page's "More Nepali radio websites" section links to ten other Nepali radio sites, including Hamro Patro and Radio Garden. Linking to them is fine; of their relay streams only the Hamro Patro backups described below are used in the player.

Rules for streams:

- HTTPS only, so there are no mixed-content errors. HTTP-only links were retried as HTTPS and dropped if that failed.
- Each link must return MP3, AAC or Ogg audio (HLS followed to a segment) when opened. `streams.json` records the check date, every kept link and every dropped link with its reason.
- Relays on another radio or aggregator app's servers (Nepali Patro, Radio Garden) are not used. Exception, chosen by the site owner on 24 Dec 2026: 86 Hamro Patro links (`stationRelays`) are the last backup in the player, tried only after a station's own links. Many of them redirect to the station's own server, so they help only when Hamro Patro has a different address or route.

Links per station: besides the addresses found in directories, each stream's other genuine addresses are included when they play: Zeno.FM edge mirrors (stream.zeno.fm, stream.zenolive.com, surfernetwork edges) and other mount paths on the same server (iTech `/stream`, `/live`, `/;`; SoftNep `/stream`, `/;`, `/stream.mp3`). Same-server addresses help when a mount fails but not when that server is down. Stations with a single server and mount keep one link; nothing is padded. `o`, `b` (bitrate from `icy-br`) and `r` (browser can record: CORS allowed or unknown) are per link.

Recording: the ● button fetches the stream and saves the original bytes (no re-encoding) as MP3/AAC/Ogg, from the highest-bitrate recordable link, falling back to the next link if one gives no audio in 10 s.

Player: search (English or Devanagari digits), group and province filters, favourites and recently played in `localStorage` (`nfm-favs`, `nfm-recent`), next and previous, a mini player, Media Session (lock screen and headphone buttons), a sleep timer that fades out, keyboard shortcuts (`?` shows them), and automatic fall-through to a station's next link, then an offer to play the next station.

`sw.js` caches the page shell only (page, manifest, icons). It never caches audio or other parts of the site.

`config.js`, `auth.js` and `relay/` belong to the older page and are not loaded by the current one. `radios.json` is an older metadata-only export. The Android app is separate and unchanged.

Station pages (added 23 Dec 2026): the Websites dialog lists the station's own site, then its page on each directory in `stationDirectories`, then a Google search for directories with no matched page. Pages are in `stationDirectoryPages` (also `pages` in `streams.json`), matched by name and frequency. `stationRelays` holds Hamro Patro relay ids that gave audio on 23 Dec 2026; since 24 Dec 2026 they are the last backup in the player. Relays that carry Hamro Patro's shared placeholder stream (`nsxexttokuhvv`) were left out.

`links.html` lists every link for every station in one searchable page. It reads `station-links.json` (streams grouped by server, relays, website and directory pages), made 23 Dec 2026 from the same data as `streams.json`.

The links button on each station (24 Dec 2026, earlier called Websites) lists every link held for it: all its streams, its website, directory pages, the Hamro Patro reference link, then searches.
