# Nepal Browser: ad controls and creator segments

Candidate: GeckoView 0.3.17, build 20. This is a source and build candidate,
not a published or signed Android update. The existing Shields engine and
downloaded lists are unchanged.

## Controls

- Use Shields in the address bar to control website ads, trackers and pop-ups.
  Pro Max is strongest; Standard is less likely to break a site. The site
  switch and pause remain available. This does not guarantee ad-free playback.
- In a regular tab, go to Menu → Settings → YouTube, turn on SponsorBlock
  (off by default) and open **SponsorBlock categories, timeline colours and
  minimum length**. Each category offers Off, Mark only and Auto-skip, except
  Highlights, which are mark-only. Existing enabled users still get only paid
  sponsor skips unless they change the category choices. The minimum starts at
  one second and can be changed in half-second steps to ten seconds. It does
  not hide point highlights.
- Nine categories: paid sponsor, intro/intermission, endcards/credits,
  subscription reminders, self-promotion, non-music sections, previews/recaps,
  highlights, and filler. Coloured markers require a supported player layout.
  The browser doesn't alter a player's seekbar layout when it cannot draw a
  safe overlay. Rewind or use Shields → Replay sponsor to hear a skipped segment.
- In GeckoView, **Site styles and Firefox add-ons → Browse official ad and
  video add-ons** opens the Mozilla listings for uBlock Origin, DeArrow and
  SponsorBlock. Listing shortcuts do not install anything. Compatible Mozilla-
  signed files still require explicit opt-in and permission approval, and
  actual installs must be tested on a phone. Do not use two SponsorBlock
  implementations on the same player. DeArrow is for titles and thumbnails,
  not ad filtering. The native app does not include DeArrow or uBlock Origin.
- Existing video controls are independent of filtering. Direct Cast and the
  native player remain limited to supported public media links. There is no
  new media-source extraction or DRM support.

## Data and compatibility

SponsorBlock labels in-video ranges reported by the community. It isn't
YouTube's ad network. YouTube and Netflix controls cannot remove every
in-stream or server-inserted ad; masking an ad does not shorten it.
For enabled regular YouTube watch pages with Shields on, the lookup sends the
first four hexadecimal characters of the video ID's SHA-256 digest and the
chosen categories to sponsor.ajay.app. The service sees the connection IP.
The full video ID is matched locally; no private-tab lookups, submissions,
votes or viewed-segment tracking. The no-redirect, size and timeout limits
remain. [Privacy design](https://github.com/ajayyy/SponsorBlock/wiki/K-Anonymity).
Community data is attributed to [SponsorBlock](https://sponsor.ajay.app/) under
[CC BY-NC-SA 4.0](https://creativecommons.org/licenses/by-nc-sa/4.0/).
The service status link opens only on a tap and does not claim uptime.

## Verification

- Run sync-shared.py and make-panel.py after editing shared sources; this patch
  includes the regenerated GeckoView files.
- 255 media checks, 54 Ad Controls checks, 16 Shields checks, and 10 parser
  fixture checks passed. The parser fixture needs org.json on the JVM classpath
  plus the Android SDK and a BrowserActivity version stub.
- GeckoView candidate compiled and release lint passed. Marker fallback,
  wrong-video rejection, overlapping ranges, points, seek safety, replay and
  category choices were examined in fixtures; no physical Android, YouTube
  signed-in session, Chromecast receiver or Mozilla add-on install was verified.
