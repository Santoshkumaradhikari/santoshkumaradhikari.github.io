/* Nepal FM Radio – optional sign-in (Google, Facebook, Microsoft, GitHub, email)

   It does nothing until radio/config.js has a Firebase config.
   When signed in, favourite and recent stations are saved in Firestore at users/<uid>,
   so they follow the listener to every device. Listening never needs an account. */

const CFG = window.NFM_CONFIG || {};
const FB = CFG.firebase;
const $ = id => document.getElementById(id);

if (FB && FB.apiKey && FB.projectId) start().catch(err => console.warn("Sign-in could not start:", err));

async function start() {
  const V = "10.12.2";
  const app = await import(`https://www.gstatic.com/firebasejs/${V}/firebase-app.js`);
  const A = await import(`https://www.gstatic.com/firebasejs/${V}/firebase-auth.js`);
  const F = await import(`https://www.gstatic.com/firebasejs/${V}/firebase-firestore.js`);

  const fbApp = app.initializeApp(FB);
  const auth = A.getAuth(fbApp);
  const db = F.getFirestore(fbApp);
  try { await A.getRedirectResult(auth); } catch (e) { showErr(e); }

  const want = (CFG.signIn && CFG.signIn.length ? CFG.signIn : ["google", "email"]).map(s => s.toLowerCase());
  const PROVIDERS = {
    google:    { label: "Continue with Google",    cls: "gg", make: () => new A.GoogleAuthProvider() },
    facebook:  { label: "Continue with Facebook",  cls: "fb", make: () => new A.FacebookAuthProvider() },
    microsoft: { label: "Continue with Microsoft", cls: "ms", make: () => new A.OAuthProvider("microsoft.com") },
    github:    { label: "Continue with GitHub",    cls: "gh", make: () => new A.GithubAuthProvider() },
  };
  const arrow = '<svg viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2.4" stroke-linecap="round" stroke-linejoin="round" aria-hidden="true"><path d="M15 3h4a2 2 0 0 1 2 2v14a2 2 0 0 1-2 2h-4M10 17l5-5-5-5M15 12H3"/></svg>';
  $("authProviders").innerHTML = want.filter(k => PROVIDERS[k])
    .map(k => `<button type="button" class="${PROVIDERS[k].cls}" data-provider="${k}">${arrow}${PROVIDERS[k].label}</button>`).join("");
  const emailOn = want.includes("email");
  $("authForm").hidden = !emailOn;
  $("authOr").hidden = !emailOn || !want.some(k => PROVIDERS[k]);
  $("authNote") && ($("authNote").hidden = false);

  /* ---------- Dialog ---------- */
  let mode = "signin";
  const open = () => { $("authModal").hidden = false; $("authErr").textContent = ""; setTimeout(() => { const b = $("authModal").querySelector("button[data-provider], #authEmail"); b && b.focus(); }, 30); };
  const close = () => { $("authModal").hidden = true; };
  $("signBtn").hidden = false;
  $("signBtn").onclick = open;
  $("authClose").onclick = close;
  $("authModal").addEventListener("click", e => { if (e.target === $("authModal")) close(); });
  document.addEventListener("keydown", e => { if (e.key === "Escape") { close(); $("userMenu").hidden = true; } });

  $("authSwitch").onclick = () => {
    mode = mode === "signin" ? "signup" : "signin";
    $("authName").hidden = mode !== "signup";
    $("authGo").textContent = mode === "signup" ? "Create account" : "Sign in";
    $("authSwitch").textContent = mode === "signup" ? "Have an account? Sign in" : "New here? Create an account";
    $("authPass").autocomplete = mode === "signup" ? "new-password" : "current-password";
    $("authErr").textContent = "";
  };

  $("authProviders").addEventListener("click", async e => {
    const b = e.target.closest("[data-provider]"); if (!b) return;
    const provider = PROVIDERS[b.dataset.provider].make();
    $("authErr").textContent = "";
    try {
      await A.signInWithPopup(auth, provider);
    } catch (err) {
      // If the browser blocks the sign-in window, go to the provider's page and come back instead.
      if (["auth/popup-blocked", "auth/operation-not-supported-in-this-environment", "auth/cancelled-popup-request"].includes(err.code)) {
        try { await A.signInWithRedirect(auth, provider); } catch (e2) { showErr(e2); }
      } else if (err.code !== "auth/popup-closed-by-user") showErr(err);
    }
  });

  $("authForm").addEventListener("submit", async e => {
    e.preventDefault();
    const email = $("authEmail").value.trim(), pass = $("authPass").value;
    $("authGo").disabled = true; $("authErr").textContent = "";
    try {
      if (mode === "signup") {
        const cred = await A.createUserWithEmailAndPassword(auth, email, pass);
        const name = $("authName").value.trim();
        if (name) await A.updateProfile(cred.user, { displayName: name });
      } else {
        await A.signInWithEmailAndPassword(auth, email, pass);
      }
    } catch (err) { showErr(err); }
    $("authGo").disabled = false;
  });

  $("authForgot").onclick = async () => {
    const email = $("authEmail").value.trim();
    if (!email) { $("authErr").textContent = "Type your email address first, then tap “Forgot password?” again."; return; }
    try { await A.sendPasswordResetEmail(auth, email); $("authErr").textContent = "We sent a reset link to " + email + ". Check your inbox."; }
    catch (err) { showErr(err); }
  };

  /* ---------- Account button and menu ---------- */
  $("userBtn").onclick = e => { e.stopPropagation(); $("userMenu").hidden = !$("userMenu").hidden; };
  document.addEventListener("click", e => { if (!e.target.closest("#userMenu,#userBtn")) $("userMenu").hidden = true; });

  /* ---------- Saving favourites to the account ---------- */
  let ref = null, timer = null;
  const push = () => {
    if (!ref) return;
    clearTimeout(timer);
    timer = setTimeout(() => {
      F.setDoc(ref, { favs: window.NFM.favs(), recent: window.NFM.recent(), updated: F.serverTimestamp() }, { merge: true })
        .catch(err => console.warn("Could not save favourites:", err));
    }, 1200);
  };

  A.onAuthStateChanged(auth, async user => {
    if (!user) {
      ref = null; window.NFM_onChange = null;
      $("signBtn").hidden = false; $("userBtn").hidden = true; $("userMenu").hidden = true;
      return;
    }
    close();
    $("signBtn").hidden = true; $("userBtn").hidden = false;
    const name = user.displayName || (user.email || "Listener").split("@")[0];
    $("userBtn").innerHTML = user.photoURL
      ? `<img src="${escAttr(user.photoURL)}" alt="" referrerpolicy="no-referrer">`
      : esc(name.trim()[0] || "U").toUpperCase();
    $("userMenu").innerHTML = `<b>${esc(name)}</b><small>${esc(user.email || "")}</small>
      <p>Your favourite and recent stations are saved to this account.</p>
      <button type="button" id="signOutBtn">Sign out</button>`;
    $("signOutBtn").onclick = async () => { await A.signOut(auth); window.NFM.toast("Signed out"); };

    ref = F.doc(db, "users", user.uid);
    try {
      const snap = await F.getDoc(ref);
      const d = snap.exists() ? snap.data() : {};
      window.NFM.merge(d.favs || [], d.recent || []);
      window.NFM_onChange = push;
      push();
      window.NFM.toast("Signed in as " + name);
    } catch (err) {
      console.warn("Could not load saved stations:", err);
      window.NFM_onChange = push;
    }
  });

  function showErr(err) {
    const M = {
      "auth/invalid-credential": "Email or password is not right.",
      "auth/wrong-password": "Email or password is not right.",
      "auth/user-not-found": "No account uses that email. Tap “Create an account”.",
      "auth/email-already-in-use": "An account already uses this email. Sign in instead.",
      "auth/weak-password": "Please use a password of 6 or more characters.",
      "auth/invalid-email": "That email address does not look right.",
      "auth/too-many-requests": "Too many tries. Please wait a minute and try again.",
      "auth/account-exists-with-different-credential": "This email already signed in another way (for example Google). Please use that button.",
      "auth/unauthorized-domain": "This website is not yet allowed in Firebase. Add it under Authentication → Settings → Authorized domains.",
      "auth/operation-not-allowed": "This sign-in method is not switched on yet in Firebase.",
      "auth/network-request-failed": "No internet connection. Please try again.",
    };
    $("authErr").textContent = M[err && err.code] || "Sign-in did not work. Please try again.";
    console.warn(err);
  }
}

function esc(s) { return String(s).replace(/[&<>"']/g, c => ({ "&": "&amp;", "<": "&lt;", ">": "&gt;", '"': "&quot;", "'": "&#39;" }[c])); }
function escAttr(s) { return /^https:\/\//.test(s) ? esc(s) : ""; }
