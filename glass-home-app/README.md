# Glass Home 0.6.0 Public Preview
An independent Android home launcher inspired by frosted glass. Original design and icon; not affiliated with OnePlus or Samsung. No Google account, ads, internet permission, overlaid screens, accessibility service, or unrestricted app-list permission. App titles, icons and pinned choices stay on-device and current profile only.

- Home shows the time, date, up to 15 apps or folders, a five-app dock and search. Three styles: Clean, Cards and Focus.
- Eight colour themes led by Nepal Red. Each colours the search bar, buttons, panels and the plain screens, and has a matching original wallpaper. Your own phone wallpaper can be used instead.
- Icons: original artwork for the phone's own apps, a theme-colour version of every icon, or each app's original; circle, rounded or leaf shape; three sizes.
- All apps follows the finger. Swipe up to open, down from the top of the list to close. Grid or list, with an alphabet bar. Hold an app to add, pin, hide, uninstall or see App info.
- On Home, hold an app and drop it on another to make a folder. Hold an empty area for settings.
- Widgets: any installed widget, plus Glass Home's own Nepali date, Nepali calendar, battery, quick tools, most used apps and note cards. Place them on Home or on the widget page (swipe right). Nepali dates cover 2080 to 2110 BS and work offline.
- The calendar shows any month, festivals, holidays and, for each day from 2080 to 2095 BS, everything on the website's Patro page: tithi, nakshatra, yoga, sun and moon times, Rahu Kaal, choghadiya and saait. tools/almanac.py makes that file from the page itself; run it again after the website's Patro changes.
- My website opens each section of santoshkumaradhikari.com.np, or the matching app if installed. Canon chapter suggests one chapter a day.
- All apps as side-swiping Pages, Grid, List, Compact, Categories or A to Z, with optional suggestions counted on the phone only.
- Icon packs in the common launcher format, read from the installed pack. Nothing is copied into this app.
- Swipe down on Home for notifications or search. Drag an app to the side of another to reorder, or onto it for a folder.
- Icons are made on a background thread and kept in memory; Home and All apps stay built, so moving between them only slides views.
- Artwork comes from tools/artwork.py. Run it from this folder after changing a shape or colour.
- No Quick Settings replacement, lock screen change, notification dots or private profile support.
- Built and checked on Android 10 and 14 emulators; not yet confirmed on a physical phone.

## Build
JDK 17, Gradle 9.3.1, AGP 9.1.1, Android SDK platform 37. Android 8 and newer; target 35.
`gradle :app:assembleRelease :app:lintRelease` produces an unsigned non-debug APK. `bash tests/run.sh` checks matching, grids and pins on the JVM.
Preview package `np.com.santoshkumaradhikari.glasshome.publicpreview` is separate from any eventual stable app. Do not distribute an unsigned build.

## Phone checks before calling it device-tested
On Samsung, open as a normal app, rotate portrait/landscape, search with keyboard open, launch a real app, swipe up/down, add and remove Home and dock apps, try each wallpaper and both icon styles, switch theme, request Android Home assignment, press Home, and switch back to One UI Home. Check TalkBack labels, system navigation insets and large font size.
