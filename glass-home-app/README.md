# Glass Home 0.3.0 Public Preview
An independent Android home launcher inspired by frosted glass. Original design and icon; not affiliated with OnePlus or Samsung. No Google account, ads, internet permission, overlaid screens, accessibility service, or unrestricted app-list permission. App titles, icons and pinned choices stay on-device and current profile only.

- Home shows the time, date, up to 15 chosen apps, a five-app dock and a search bar over an original mountain wallpaper. It is filled with the phone's own apps the first time.
- Swipe up for All apps, swipe down from the top of the list to go back. Tap the search bar to search. Hold an app to add it to Home or the dock, or open App info. On Home, hold an app and drop it on another to make a folder; tap the folder name to change it. Slide along the letters beside All apps to jump. Hold an empty area for settings.
- Fifteen original round icons for the phone's own apps, with a live date on Calendar. Other apps keep their maker's icon, cut to a circle. Choose Original in settings to turn the set off.
- Four original wallpapers drawn in code: Dawn, Rhododendron, Lake and Night. System, Light or Dark sets the All apps and settings screens.
- Artwork comes from tools/artwork.py. Run it from this folder after changing a shape or colour.
- No Quick Settings replacement, lock screen change, notification badges, widgets or private profile support.
- Built and checked on Android 10 and 14 emulators; not yet confirmed on a physical phone.

## Build
JDK 17, Gradle 9.3.1, AGP 9.1.1, Android SDK platform 37. Android 8 and newer; target 35.
`gradle :app:assembleRelease :app:lintRelease` produces an unsigned non-debug APK. `bash tests/run.sh` checks matching, grids and pins on the JVM.
Preview package `np.com.santoshkumaradhikari.glasshome.publicpreview` is separate from any eventual stable app. Do not distribute an unsigned build.

## Phone checks before calling it device-tested
On Samsung, open as a normal app, rotate portrait/landscape, search with keyboard open, launch a real app, swipe up/down, add and remove Home and dock apps, try each wallpaper and both icon styles, switch theme, request Android Home assignment, press Home, and switch back to One UI Home. Check TalkBack labels, system navigation insets and large font size.
