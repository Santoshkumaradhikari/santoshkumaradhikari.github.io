# Nepal Browser Beta 28 • build 46

Signed APK SHA-256 `c7290b0d6412cffd57324455fefbe837c99f564d5e0c1e0686bce9345f55777b`

## YouTube Library and Google sign-in

From a regular tab, choose Menu → YouTube Library · Sign in. Pick the YouTube app or a supported browser that has the account you want. If asked, sign in there. Use the same choice on future visits. Android Back returns to Nepal Browser, whose own web session remains separate.

The previous dialog sent the user to a Google sign-in redirect in the first available browser. The new dialog lists installed handlers and prioritises the last one used in regular tabs. The Library shortcut opens a fixed HTTPS YouTube Library link. Recognised YouTube redirects use a validated destination. Generic Google account requests and OAuth consent remain with Google in the chosen browser. There is no generic chooser fallback into Nepal Browser.

The app stores the selected package name locally in regular mode. The shortcut is hidden in private mode. An external sign-in from a private page warns that the other app can retain activity. An app selection is required each time. No passwords, authentication cookies or tokens are copied back from the selected browser.

## Verification scope

The routing tests cover Library, history, watch links, Google OAuth, invalid hosts and unsupported destinations. No real account credentials were entered. Device-specific app resolution, authentication and access to a particular account's Library require a phone with that account.
