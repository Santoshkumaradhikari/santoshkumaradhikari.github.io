# 1.5.5 phone test: do this before replacing 1.5.4

Use a Samsung and a Pixel if you can, and at least one phone on Android 8–10. Note the phone model and Android version for each result. Each step should take about 30 seconds.

## A. Upgrade keeps your data (required)

1. On a phone that already has **1.5.4 from the website**, open the app. Save 3 favourites (♡), open 2 stations so they show in Recently opened, and change 2 settings: the Nepali date notification and Nepal time. Add a widget, and add one ★ My day in Patro.
2. Install `Nepal-Radio-Patro-1.5.5-signed.apk` over it. Android must say **Update**, not "App not installed" or "conflicts with an existing package".
3. Open the app. Settings → About shows 1.5.5. Favourites, Recently opened, settings, the widget and My days are all still there.
4. Turn on aeroplane mode and open the app. Patro opens and the date is correct, and the widget still updates.
5. Still offline, open Patro: the notes near the bottom show **Data version 2026-12-17.83ec8f96**. Go to Bhadra 2083. Gaura Parva is on 19 Bhadra (4 Sep 2026, with Janmashtami), not on Constitution Day. Poush 10 (Christmas) is red. The month widget shows the same red days as the page.

If any part of A fails, stop and keep 1.5.4 live.

## B. Listening (try these 5)

| Station | Tap | Expect |
|---|---|---|
| Radio Kantipur | Official live page | Header: *Official live page*. Tap the page's Play/Live and you hear sound |
| Radio Nepal | Official live page | Same as above |
| Radio Bheri | Official website | Header says *may not have a live player*. **Next source (1 of 2)** goes to the listening page |
| Any station with 2–3 sources | First source | Next source cycles 1 → 2 → 3 → 1; the directory list is in the same place after Back to radio |
| A third-party page (NepalRadio.com / Online Radio Box) | Link | Header: *Other listening page · provider*; links to other sites are stopped with a message |

For each: **Back to radio** stops the sound and returns you to the same card. The phone's Back button goes back inside the page first, then closes the panel.

## C. Controls and interruptions (record what happens)

Station pages are not the old background player. Record what happens; don't fix anything yet.

- Turn the screen off for 1 minute while playing: does it keep playing? (Not promised.)
- Wired or Bluetooth headphones: pause/play buttons, and unplugging (does it go quiet?).
- An incoming call: does audio pause, and does it resume afterwards?
- Lock screen or notification: is there a media control? (Not promised.)
- Switching to Patro or another app and back: is the panel still there?

## D. Failure messages

- Aeroplane mode, then tap a station: *No internet connection…* with **Retry**. Turn data back on → Retry plays.
- **Open in browser** opens the same page in Chrome or Samsung Internet.
- **Report link** (shown after an error) opens GitHub with the station name and link filled in.

## Publish only if

A passes on at least one phone, B works for at least 3 stations, and nothing crashes. Send back the signed APK so the checksum and certificate can be verified, together with notes from C. The website and release notes describe only what passed.
