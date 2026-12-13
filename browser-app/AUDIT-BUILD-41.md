# Nepal Browser 1.9.0 Beta 23 · build 41

13 December 2026 · Android · APK SHA-256 `3ce441a15daeeeb45731d11fffb836bcb55e4f43122162f16eedfb7978fe5601`

## Downloads

Open Menu → Downloads in a regular tab. The library lists this app's Android DownloadManager records, including previous downloads still tracked by Android. There is no 200-row cutoff. Files remain in public Downloads, so they can survive clearing browser history. Folder opens the system's downloads screen. The library does not scan other apps' storage, move old files or create a second copy.

- All, Active, Videos, Audio, Images, Files and Failed filter the list. Search matches names. Sort by newest or oldest request, largest total size or filename.
- Active rows refresh about every 1.2 seconds while visible. Bytes, percentage, total, rate and remaining time depend on Android and the server. Unknown totals use an indeterminate bar. Speed and ETA are estimates from successive byte counts. The saved total measures completed records, not free space or a filesystem audit.
- Tap a completed video or audio item to play it inside the app. Use the player controls to seek, change speed or enter PiP on supported devices. The download ID resolves to an Android content URI. The local player reads that URI without fetching the original web address. Unsupported codecs and damaged files may require another app.
- Use the three-dot menu for Details, Share, Open with, Cancel download, Retry or Delete file, depending on status. Sharing grants the receiving app read access. Deleting removes the public file after confirmation. Retry makes a fresh request without browser cookies and leaves the previous failure visible. Expired links, login-only downloads and name collisions may need a fresh download from the site.
- Android manages background transfer and automatic network retries. There is no manual pause/resume control. Private downloads and saving protected streaming sites remain disabled. Opening Downloads pauses current browser media to avoid overlapping sound.

## Checks

The regression suite covers classification, progress, unknown lengths, transfer estimates and error messages. Physical-device results may vary with Android version, media codecs and network conditions.
