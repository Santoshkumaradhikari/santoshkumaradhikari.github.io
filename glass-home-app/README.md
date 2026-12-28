# Glass Home 0.9.0 Public Preview
An independent Android home launcher inspired by frosted glass. Original design and icons; not affiliated with OnePlus or Samsung. No Google account, ads, overlaid screens or unrestricted app-list permission. The internet is used only for live news and exchange rates, and only after the owner turns them on. App titles, icons and choices stay on the phone and in the current profile.

## Launcher styles
Settings → Launcher style, or hold an empty part of Home. The first page changes; pages, dock, folders and widgets are kept for when you change back. `Modes.java` holds the four that are not Classic.
- Classic: pages of apps, folders and widgets with a dock.
- One hand: favourites near the bottom, then every app from A to Z in one list, with letters to slide along.
- Smart: apps sorted into groups by themselves, most used on top.
- Dashboard: the widget page's cards as Home.
- Minimal: names only, one page, and All apps as a list of names.

The colour can be taken from the phone's own wallpaper.

## Home (Classic)
- As many pages as the owner wants. Swipe left; after the last page there is always one more to add to. Only the pages near the one on screen are built, so many pages cost little. Empty pages disappear.
- Each page is a grid (4 × 5, 4 × 6, 5 × 6 or 5 × 7) where anything can go in any cell. Apps can cover up to 2 × 2 cells, folders up to 4 rows, widgets any size. Large folders open their apps directly. `Desk.java` holds this logic without Android, and `tests/ModelTest.java` runs thousands of random changes on it.
- Hold something for its menu. Keep the finger down and move to drag it: to another cell, onto an app for a folder, to the dock, to Remove, or to the screen edge for the next page. Apps can be dragged out of All apps and out of folders.
- Hold an empty place for apps, widgets, wallpaper, style, layout lock and page order.
- App menus show the app's own shortcuts, once Glass Home is the chosen Home app. "Add to Home screen" in browsers works through `PinActivity`.
- Three styles, eight colours led by Nepal Red, eight original wallpapers or the phone's own, five page effects, three speeds.
- An app keeps its place while it is being updated, and is only forgotten when it is removed or missing for ten minutes.

## All apps
- Swipe up. Pages, Grid, List, Compact, Categories or A to Z; 4, 5 or 6 across; by name, most used or newest. Suggestions are counted on the phone only.
- Search finds apps and phone settings, and offers the web and Google Play. The words go only to the browser or Play, and only when that button is tapped.
- Icons: original artwork for the phone's own apps, theme colour (using the maker's one-colour icon where there is one), each app's original, or an installed icon pack in the common format. Any app can have its own name and icon.

## Widgets
- Any installed widget, plus Glass Home's own: clock with next alarm, Nepali date, Nepali calendar, festivals, two clocks, website, Canon chapter, battery, quick tools, most used, note. On any Home page or on the widget page (swipe right).
- Nepali dates cover 2080 to 2110 BS. From 2080 to 2095 BS each day has everything on the website's Patro page. `tools/almanac.py` makes that file from the page itself; run it again after the website's Patro changes.

## Live news, rates, calendar and sync
- `Live.java` is the only code that uses the internet. It is off until the owner taps "Turn on live news and rates", works only while Glass Home is on the screen, and sends nothing about the owner. Turning it off clears what was saved.
- Headlines: first the website's collected list (`patro-news-data/latest.json`). When that is over 40 minutes old, the 20 publishers' own feeds are read directly (`Feeds.java`, the same publishers and rules as `patro/news/sources.json` and `scripts/patro_news_refresh.py`; keep them in step). Titles and links only. Links must lead to the publisher's own site over HTTPS. A time the publisher did not give is shown as "found", never invented.
- Exchange rates: `/patro/forex.json` on the website, from Nepal Rastra Bank.
- My calendar: the coming week from the phone's own calendar, which Google, Samsung or Outlook already syncs. Needs calendar permission, asked for only from that card.
- `Sync.java` keeps the note, favourites, launcher style, colours and choices the same on several phones through one file the owner picks, for example in Google Drive. The newest choices win. A note changed on both phones keeps both texts. Pages, folders and the dock are not synced. A file that is not a Glass Home sync file is never written to.

## Permissions
- `INTERNET`: live news and exchange rates only. `READ_CALENDAR`: the My calendar card only.
- `EXPAND_STATUS_BAR`: swipe down for notifications or Quick Settings. `REQUEST_DELETE_PACKAGES`: opens Android's own uninstall question; without it Uninstall does nothing. `SET_WALLPAPER`: "Use on my lock screen too".
- Off until the owner turns them on in Android Settings: notification access for dots (`Dots`, which keeps app names only) and an accessibility service for double tap to lock (`LockService`, which asks for no events and cannot read the screen). **Google Play asks for a declaration for the accessibility service.** Remove `LockService` from the manifest, and Lock screen from Gestures, if that is not wanted in a Play release.

## Not possible or not done
- A Home app cannot change Quick Settings, the notification shade, the lock screen clock, Always-On Display, recent apps or side buttons.
- Work profile and private space apps are not shown. Widgets cannot be stacked. Weather needs another app's widget.
- Built and checked on Android 10 and 14 emulators, dragging by slow touches on Android 14 only.

## Build
JDK 17, Gradle 9.3.1, AGP 9.1.1, Android SDK platform 37. Android 8 and newer; target 35.
`gradle :app:assembleRelease :app:lintRelease` produces an unsigned non-debug APK. `bash tests/run.sh` checks matching, page layouts and the calendar on the JVM.
Preview package `np.com.santoshkumaradhikari.glasshome.publicpreview` is separate from any eventual stable app. Do not distribute an unsigned build.

## Phone checks before calling it device-tested
On Samsung, open as a normal app, rotate portrait/landscape, search with keyboard open, launch a real app, swipe up/down, add and remove Home and dock apps, try each wallpaper and both icon styles, switch theme, request Android Home assignment, press Home, and switch back to One UI Home. Check TalkBack labels, system navigation insets and large font size.
