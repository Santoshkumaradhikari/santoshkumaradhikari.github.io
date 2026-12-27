# Glass Home 0.4.0 Public Preview
An independent Android home launcher inspired by frosted glass. Original design and icon; not affiliated with OnePlus or Samsung. No Google account, ads, internet permission, overlaid screens, accessibility service, or unrestricted app-list permission. App titles, icons and pinned choices stay on-device and current profile only.

- Home shows the time, date, up to 15 apps or folders, a five-app dock and search. Three styles: Clean, Cards and Focus.
- Eight colour themes led by Nepal Red. Each colours the search bar, buttons, panels and the plain screens, and has a matching original wallpaper. Your own phone wallpaper can be used instead.
- Icons: original artwork for the phone's own apps, a theme-colour version of every icon, or each app's original; circle, rounded or leaf shape; three sizes.
- All apps follows the finger. Swipe up to open, down from the top of the list to close. Grid or list, with an alphabet bar. Hold an app to add, pin, hide, uninstall or see App info.
- On Home, hold an app and drop it on another to make a folder. Hold an empty area for settings.
- Icons are made on a background thread and kept in memory; Home and All apps stay built, so moving between them only slides views.
- Artwork comes from tools/artwork.py. Run it from this folder after changing a shape or colour.
- No Quick Settings replacement, lock screen change, notification badges, widgets or private profile support.
- Built and checked on Android 10 and 14 emulators; not yet confirmed on a physical phone.

## Build
JDK 17, Gradle 9.3.1, AGP 9.1.1, Android SDK platform 37. Android 8 and newer; target 35.
`gradle :app:assembleRelease :app:lintRelease` produces an unsigned non-debug APK. `bash tests/run.sh` checks matching, grids and pins on the JVM.
Preview package `np.com.santoshkumaradhikari.glasshome.publicpreview` is separate from any eventual stable app. Do not distribute an unsigned build.

## Phone checks before calling it device-tested
On Samsung, open as a normal app, rotate portrait/landscape, search with keyboard open, launch a real app, swipe up/down, add and remove Home and dock apps, try each wallpaper and both icon styles, switch theme, request Android Home assignment, press Home, and switch back to One UI Home. Check TalkBack labels, system navigation insets and large font size.
