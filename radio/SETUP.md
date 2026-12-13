# Nepal FM Radio – switching on the two extras

The radio page works as it is. These two extras are optional.
Each one needs a free account that only you can create, so the code is ready but switched off.

Both are switched on in one small file: `radio/config.js`.

---

## Part 1 – Sign in with Google, Facebook, Microsoft, GitHub or email

**What it gives listeners:** their favourite and recently played stations follow them to every device.
Think of it like a Hamro Patro login: the radio still plays without it.

**What it uses:** Google Firebase (free "Spark" plan). Firebase stores only the name, email,
profile picture and the list of saved station names.

### A. Make the Firebase project (about 10 minutes)

1. Go to <https://console.firebase.google.com> and sign in with your Google account.
2. Click **Create a project**. Name it `nepal-fm-radio`. You can turn Google Analytics off.
3. On the project page click the **</>** (Web) icon. Nickname: `radio`. Do not tick Firebase Hosting. Click **Register app**.
4. Firebase shows a block called `firebaseConfig`. Copy everything between the `{` and `}`.
5. Open `radio/config.js` and replace `firebase: null,` with:

   ```js
   firebase: { apiKey: "…", authDomain: "…", projectId: "…", storageBucket: "…", messagingSenderId: "…", appId: "…" },
   ```

   These values are meant to be public. Firebase's own security rules (step C) protect the data.

### B. Switch on the sign-in methods

In Firebase: **Build → Authentication → Get started → Sign-in method**.

| Method | What you do |
|---|---|
| **Google** | Click Google → Enable → pick your support email → Save. Done. |
| **Email/Password** | Click it → Enable → Save. Done. |
| **Facebook** | Needs a Facebook app. Go to <https://developers.facebook.com/apps> → Create app → "Authenticate and request data from users with Facebook Login". Copy its **App ID** and **App secret** into Firebase's Facebook panel. Copy the **OAuth redirect URI** Firebase shows into Facebook Login → Settings → Valid OAuth Redirect URIs. Switch the Facebook app to **Live**. |
| **Microsoft** | Needs an app in Microsoft Entra (Azure). <https://entra.microsoft.com> → App registrations → New registration → add Firebase's redirect URI as a Web redirect → make a client secret → paste the Application (client) ID and secret into Firebase. |
| **GitHub** | <https://github.com/settings/developers> → New OAuth App → Homepage `https://santoshkumaradhikari.com.np/radio/` → Callback URL = the one Firebase shows → paste Client ID and secret into Firebase. |

Then in `radio/config.js`, list only the methods you switched on, for example:
`signIn: ["google", "email"]`.

**Allowed websites:** Authentication → Settings → **Authorized domains** → Add domain →
`santoshkumaradhikari.com.np`.

### C. Save favourites safely (Firestore)

1. **Build → Firestore Database → Create database** → pick a location (asia-south1, Mumbai, is closest to Nepal) → **Production mode**.
2. Open the **Rules** tab, paste the rules below, and click **Publish**. They mean: each person can read and write only their own saved stations.

```
rules_version = '2';
service cloud.firestore {
  match /databases/{database}/documents {
    match /users/{userId} {
      allow read, write: if request.auth != null && request.auth.uid == userId;
    }
  }
}
```

### About the sign-in window

Google and Facebook do not allow their login box inside another website, for safety.
So when someone taps **Continue with Google**, Google opens its own small sign-in window.
If the browser blocks that window, the page sends the listener to Google's page and brings them back.
Email sign-in happens fully inside the page. Playing radio never opens any window.

---

## Part 2 – HTTPS relay for old "http" stations (adds about 107 stations)

**The problem:** about 6 in 10 Nepali stations still stream on old `http://` links.
Your site is secure (`https://`), and browsers will not play `http` audio on a secure page.

**The fix:** a tiny relay. It picks up the station's http audio and hands it on over https,
like a person who collects a parcel at the old post office and brings it to your door.
The file is `radio/relay/worker.js`. It only relays the stream servers on the station list.

### Steps (Cloudflare Workers, free plan)

1. Make a free account at <https://dash.cloudflare.com/sign-up>.
2. **Workers & Pages → Create → Create Worker**. Name it `nfm-relay` → **Deploy**.
3. Click **Edit code**. Delete what is there. Paste all of `radio/relay/worker.js`. Click **Deploy**.
4. Copy the Worker's address, for example `https://nfm-relay.your-name.workers.dev`.
   Open it in a browser. It should say "Nepal FM Radio relay is running."
5. In `radio/config.js` set `relay: "https://nfm-relay.your-name.workers.dev",` and push the site.

**Costs and limits to know:**

- Each listener on a relayed station uses about 16 KB per second (about 58 MB an hour) of the Worker.
- The free plan allows 100,000 requests a day. Each station start is one request.
- Cloudflare's free plan limits CPU time per request. Passing audio through uses very little,
  but if long listening gets cut off, the $5-a-month Workers Paid plan removes that limit.
- This relay has not been tested yet. Tell Claude the Worker address and the page can be tested with real stations.

The relay passes audio on unchanged. The streams still belong to their stations.
