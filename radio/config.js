/* Nepal FM Radio settings.
   Both parts are optional. The radio works without them.
   Steps for each part are in radio/SETUP.md. */
window.NFM_CONFIG = {

  /* 1. HTTPS relay for old "http" stations.
     After you deploy radio/relay/worker.js on Cloudflare, put its address here, for example:
     relay: "https://nfm-relay.your-name.workers.dev",
     Left empty, those extra stations stay hidden. */
  relay: "",

  /* 2. Sign-in (Google, Facebook, Microsoft, GitHub, email).
     Paste the "firebaseConfig" object from your Firebase project here, for example:
     firebase: { apiKey: "...", authDomain: "...", projectId: "...", appId: "..." },
     Left as null, the Sign in button stays hidden. */
  firebase: null,

  /* Which sign-in buttons to show. Only list the ones you switched on in Firebase. */
  signIn: ["google", "facebook", "microsoft", "github", "email"]
};
