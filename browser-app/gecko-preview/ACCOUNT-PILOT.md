# Nepal Browser Google account pilot

This is a source-only pilot, not an enabled feature in the public APK. The opt-in path is Settings → Nepal Browser account → Account test. It uses Android Credential Manager for Google consent and the test project's Supabase Auth to validate an ID token and a fresh nonce. The account activity is not exported and is unavailable from private tabs. The verified access token is held in memory for at most one hour, no refresh token or personal email is stored by the app. The current pilot also has separately opt-in encrypted sync code; it is not enabled or validated publicly. Without explicit sync opt-in no browsing data is uploaded. Sign out clears the active session from the device and requests session revocation.

## Project prerequisites

- Supabase test project: `https://atdgbsffredjogxcexqy.supabase.co`. Keep the Data API off and do not alter the older Supabase project.
- In Google Auth Platform, create Android and Web OAuth clients for the same testing app. Android package: `np.com.santoshkumaradhikari.browser.gecko`; existing preview signer SHA‑1: `C7:58:91:61:CC:4D:94:A6:28:13:B7:59:A4:BB:E2:95:89:A4:6D:62`. For a differently signed local APK register its actual signing SHA‑1 instead. Restrict access to approved test users.
- Configure the Google provider in the test project. Use the Web client ID first and the Android client ID as applicable. Keep nonce checking on. For OAuth configure `https://atdgbsffredjogxcexqy.supabase.co/auth/v1/callback` and keep the Web client secret in the provider dashboard. Never put the Web client secret or service-role key in Android.
- A controlled test build requires `NEPAL_ACCOUNT_PILOT=1`, `NEPAL_GOOGLE_WEB_CLIENT_ID`, and `NEPAL_SUPABASE_PUBLISHABLE_KEY`. Only the non-secret public identifiers are embedded by that chosen build. Default builds show a guest-first account-status explanation, never expose account sign-in or sync controls and do not call this project.
- Use the [Supabase Android Google guide](https://supabase.com/docs/guides/auth/social-sign-in/auth-google?platform=android&queryGroups=platform) and [Google's Credential Manager codelab](https://codelabs.developers.google.com/sign-in-with-google-android). Verify the released button and consent branding before public distribution.

## Validation before any account-enabled APK

Use a separate, consenting test account. Test picker cancellation, offline / denied provider errors, successful sign-in, closing and reopening Settings, sign-out, expiration, restart to guest, and private-tab exclusion. Confirm the expected client audience and a checked nonce on real-device sign-in; verify that no bookmarks or page data go to the backend. This draft does not enable email codes; Supabase currently requires custom SMTP for modifying email templates in this dashboard. Do not use a fake sign-in result or advertise this as live.

0.5.3 candidate: the welcome card is optional, can be dismissed and restored, is excluded from private tabs, and does not change any privacy choice. The pilot account screen retains provider consent, optional first-time account creation only if permitted by the configured service, and the ability to continue browsing without an account. No account service is enabled by this candidate.
