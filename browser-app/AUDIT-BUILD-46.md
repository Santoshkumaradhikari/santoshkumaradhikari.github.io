# Nepal Browser Beta 28 • build 46

Signed APK SHA-256 `f066abf1b34f03270070a503319335f17adb4162b875e8d6245473d6436eb26f`

## YouTube Library and Google sign-in

From a regular tab, choose Menu → YouTube Library · Sign in. Choose the YouTube app and tap You, or select a supported browser that has your Google account. If asked, sign in there. Use the same choice on future visits. Android Back returns to Nepal Browser, whose own web session remains separate.

The previous dialog sent the user to a Google sign-in redirect in the first available browser. The new dialog lists installed handlers and prioritises the last one used in regular tabs. For a browser the shortcut opens a fixed HTTPS Library link. The YouTube option opens the app launcher because the app can redirect Library web links to Chrome. Recognised YouTube redirects use a validated destination. Generic Google account requests and OAuth consent remain with Google in the chosen browser. There is no generic chooser fallback into Nepal Browser.

The app stores the selected package name locally in regular mode. The shortcut is hidden in private mode. An external sign-in from a private page warns that the other app can retain activity. An app selection is required each time. No passwords, authentication cookies or tokens are copied back from the selected browser.

## Verification scope

The routing tests cover Library, history, watch links, Google OAuth, invalid hosts and unsupported destinations. No real account credentials were entered. Device-specific app resolution, authentication and access to a particular account's Library require a phone with that account.

## Build 46 results

465 Java and ZIP checks, 250 media tests and 16 Shields panel checks passed. The clean rebuild matched all 39 payload files. The [Android 15 test](https://github.com/Santoshkumaradhikari/santoshkumaradhikari.github.io/actions/runs/49101859403) verified the menu shortcut, a simulated Google redirect to Library, cancellation and launch of YouTube and Chrome. YouTube displayed a first-run Android permission dialog and Chrome displayed its first-run screen. The test verified the target applications without granting permissions or signing in. No signed-in Library content was tested.
