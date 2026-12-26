# Nepal Browser 0.4.0 (build 65)

One source for two apps: **Nepal Browser (Gecko)** updates the GeckoView app 0.3.26–0.3.43, and **Nepal Browser Lab** updates Lab 0.3.49. Same signing key. Tabs, bookmarks and settings stay. The older WebView edition (Beta 35) is a separate app and does not change.

## Fixed
- YouTube Shorts and other videos that fill the screen came back from the floating window with part of the picture cut off. The page measured its player while the video was still pinned to the small window. It is now asked to measure again when the video is back in place, and the size it had before is restored if it still comes out different.
- The blue Cast button covered YouTube's own button on Shorts. On Shorts, Reels and TikTok it now sits on the left, above the name.
- After a restart, tabs were listed by address only. They keep their names, and the browser opens the tab you used last even if you were on an empty or private tab.
- A page that stopped is reloaded with its back list, scroll place and form text.
- A counter in the privacy report also went up for links cleaned in private tabs. Private tabs no longer count.
- A link opened from another app could be lost when Android rebuilt the screen during the very first start.
- "Check for signed update" looked only at the 40 newest releases of the whole site, so releases of other apps pushed the browser's own out of sight and it found nothing. It now asks for the browser's versions only.

## New: sleeping tabs
Pages you have not used for a while are closed inside and only remembered (15 stay awake, 5 on phones with little memory; fewer when Android says memory is short). They load again where you left them. Never the tab on screen, private tabs, sound or video, or while a file is being saved. What is remembered beyond the address and name stays in memory and is gone when the app closes.
Settings: turn off "Let background tabs sleep" to stop this; low memory still puts tabs to sleep.

## Release rule
The release is made only if every automatic check passes, including the app itself on an Android 14 emulator: floating window and back on three kinds of player, turning the phone, 24 tabs with a low-memory signal, a restart, and 4,500 random taps without a crash. `device-results.md` in the release lists the results.

## Limits
Not tested on every phone, nor with a signed-in YouTube, Facebook or bank account. No browser can promise zero ads or that nobody can identify you.
