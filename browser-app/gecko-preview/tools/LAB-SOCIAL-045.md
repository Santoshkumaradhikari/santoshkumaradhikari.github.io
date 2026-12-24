# Nepal Browser Lab 0.3.45 (build 60): ads inside feeds and players

Separate experimental app (np.com.santoshkumaradhikari.browser.gecko.lab). The regular GeckoView 0.3.43 and WebView Beta 35 do not change. Back up Lab bookmarks first.

## Faults in 0.3.44 and earlier that are fixed
- Rules such as "a post that contains the word Sponsored / प्रायोजित" were passed to the page as CSS. No browser accepts that CSS, so Facebook's and Instagram's sponsored-post rules did nothing. The page script now does the text test itself.
- The filter engine lost the backslashes in regular expressions inside hiding rules ("\w" became "w"), so Facebook's desktop rules never matched. They are now kept.
- Rules that begin with a page address, including the ones written for m.facebook.com, were skipped.
- Hiding stopped 90 seconds after a page opened, so ads came back in long feeds. It now continues, and slows down to save battery.
- A script rule on an inherited function (document.write, document.createElement and others) could leave that function missing for the whole page and break the site.

## New
- 23 more script actions from the uBlock Origin and AdGuard lists, among them: removing ads from the answers Facebook, X, Pinterest and TikTok send; ad pieces in HLS and DASH video lists; empty VAST ad lists; inline pop-up and ad-block-wall scripts; real addresses behind redirect links; tracker cookies.
- In a sample of 18 list files downloaded on 25 December 2026, 16,043 script rules are used instead of 13,755.
- YouTube: ad entries are also taken out of the home, search and "up next" lists.
- Empty frames a page makes for itself get the same cleaned functions.
- Bounce-tracking protection, and email-tracker blocking in private tabs, when the engine offers them.

Rules named "trusted-..." still never run, because they can put text or code from a list into a page. One name is accepted, trusted-prevent-dom-bypass: it carries no code and no value.

## Limits
No browser can promise zero ads or that nobody can identify you. Ads that YouTube joins into the video stream itself, paid promotion spoken in a video, and new formats can still appear until the lists catch up. Facebook, Google and others know the account you sign in with, and websites see your internet address unless you use Tor or a VPN.

## Tests
Chrome and Firefox pages with made-up answers in the shapes these sites use, the native engine with the real lists, and Java rule checks. Not tested on live signed-in accounts or on a physical phone.

Rule lists: uBlock Origin uAssets (GPL-3.0), AdGuard (GPL-3.0), Brave (MPL-2.0), EasyList. The script actions are written from their documented behaviour; no code is copied.
