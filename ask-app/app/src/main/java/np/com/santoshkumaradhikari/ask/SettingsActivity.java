package np.com.santoshkumaradhikari.ask;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.ActivityNotFoundException;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.database.Cursor;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.provider.OpenableColumns;
import android.text.InputType;
import android.view.Gravity;
import android.view.View;
import android.view.WindowInsets;
import android.widget.Button;
import android.widget.CompoundButton;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.ProgressBar;
import android.widget.ScrollView;
import android.widget.Switch;
import android.widget.TextView;
import android.widget.Toast;

import java.io.File;
import java.io.FileOutputStream;
import java.io.InputStream;
import java.io.OutputStream;
import java.util.Locale;

/** Online AI inside the app, offline AI model, voice, chat history and about. */
public class SettingsActivity extends Activity {
    private static final int REQ_IMPORT = 11;
    private static final String MODEL_PAGE = "https://huggingface.co/litert-community";

    private Ui ui;
    private SharedPreferences prefs, keys;
    private TextView keyState;
    private TextView modelState;
    private ProgressBar bar;
    private EditText manualSha;
    private volatile boolean importing;
    private final Handler main = new Handler(Looper.getMainLooper());
    private final Runnable poll = new Runnable() { @Override public void run() { refreshModel(); if (ModelFetcher.pending(SettingsActivity.this)) main.postDelayed(this, 2000); } };

    @Override protected void onCreate(Bundle b) {
        super.onCreate(b);
        ui = new Ui(this);
        prefs = getSharedPreferences("ask", MODE_PRIVATE);
        Net.configure(this);
        keys = getSharedPreferences("keys", MODE_PRIVATE);
        getWindow().setStatusBarColor(ui.bg);
        if (!ui.dark) getWindow().getDecorView().setSystemUiVisibility(View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR);

        ScrollView sv = new ScrollView(this);
        sv.setBackgroundColor(ui.bg);
        sv.setOnApplyWindowInsetsListener((v, ins) -> {
            int top = Build.VERSION.SDK_INT >= 30 ? ins.getInsets(WindowInsets.Type.systemBars()).top : ins.getSystemWindowInsetTop();
            int bottom = Build.VERSION.SDK_INT >= 30 ? ins.getInsets(WindowInsets.Type.systemBars()).bottom : ins.getSystemWindowInsetBottom();
            v.setPadding(0, top, 0, bottom);
            return ins;
        });
        LinearLayout col = new LinearLayout(this);
        col.setOrientation(LinearLayout.VERTICAL);
        col.setPadding(ui.dp(16), ui.dp(12), ui.dp(16), ui.dp(32));
        sv.addView(col);

        col.addView(ui.text("Settings", 24, ui.ink, true));

        // ---- Internet use
        LinearLayout use = card(col, "Internet use");
        use.addView(para("Every answer is labelled: Built-in (from the app's own data), On-device AI (runs on this phone) or Online "
                + "(sent to Wikipedia, Google Gemini or the AI service you set up)."));
        use.addView(toggle("Offline only: never send questions to the internet", "offlineOnly", false));
        use.addView(para("When this is on, questions are answered only from the built-in data, saved answers and the on-device AI. "
                + "It blocks this app's online questions, websites, key tests and model downloads, and cancels in-progress requests where possible. "
                + "System keyboard, file providers and explicit sharing are outside this app. The microphone button is disabled in Offline only."));
        use.addView(toggle("Send my earlier messages with online questions", "shareHistory", false));
        use.addView(para("Off (recommended): an online question is sent on its own. On: the last three questions and answers in this chat, "
                + "including answers made on this phone, are sent with it, so follow-ups like \"and in Pokhara?\" work."));

        // ---- Online AI
        LinearLayout on = card(col, "Online answers inside the app");
        on.addView(para("Use your own keys from free, unbilled provider projects. No public or bundled API key, no automatic paid upgrade. "
                + "Free quotas and models may change. If your account has billing enabled, providers may charge; Nepal Ask cannot inspect billing or guarantee a zero bill. "
                + "Each provider receives only the question (earlier chat only if enabled). Free services may process or retain your data; avoid private information."));
        on.addView(btn("Get a free key (opens your browser)", false, v -> openLink(OnlineAi.GEMINI_KEY_PAGE)));
        EditText key = field("Paste your Gemini API key", true);
        key.setText(SecretStore.get(keys,"gemini"));
        on.addView(key);
        keyState = ui.text("", 14, ui.muted, false);
        keyState.setPadding(0, ui.dp(6), 0, 0);
        on.addView(keyState);
        on.addView(btn("Save and test", true, v -> testKey(key.getText().toString().trim())));
        on.addView(btn("Remove key", false, v -> { SecretStore.remove(keys,"gemini");keys.edit().remove("geminiModel").apply(); key.setText(""); showKey(); }));
        showKey();

        on.addView(btn("Google Search grounding: toggle", false,v->{
            boolean enabled=!keys.getBoolean("geminiGrounding",true);keys.edit().putBoolean("geminiGrounding",enabled).apply();
            Toast.makeText(this,"Google Search grounding "+(enabled?"on":"off"),Toast.LENGTH_LONG).show();
        }));
        on.addView(para("Groq and OpenRouter are separate free-tier backup providers. They do not receive a question unless selected or automatic fallback is enabled. OpenRouter uses only its free-model router."));
        providerKey(on,"Groq","groq","https://console.groq.com/keys");
        providerKey(on,"OpenRouter free","router","https://openrouter.ai/keys");
        Switch fallback=new Switch(this);fallback.setText("Automatically try configured backup providers after quota or service failure");fallback.setChecked(keys.getBoolean("multiFallback",false));
        fallback.setOnCheckedChangeListener((buttonView,checked)->keys.edit().putBoolean("multiFallback",checked).apply());on.addView(fallback);
        on.addView(para("Priority: Gemini, Groq, OpenRouter free. No custom paid-service fallback. When all fail, local tools or clearly labelled Wikipedia lookup remain available. AI outputs are not independently scientifically verified."));
        TextView other = ui.text("Other AI service (optional)", 15, ui.ink, true);
        other.setPadding(0, ui.dp(16), 0, 0);
        on.addView(other);
        on.addView(para("Any service with an OpenAI-compatible API, such as Groq or OpenRouter (both have free keys). Used only when no preset provider is configured. Custom services may charge. "
                + "It can't search the web, so it may not know recent news."));
        EditText cName = field("Name, e.g. Groq", false); cName.setText(keys.getString("customName", ""));
        EditText cUrl = field("API address, e.g. https://api.groq.com/openai/v1", false); cUrl.setText(keys.getString("customUrl", ""));
        EditText cKey = field("API key", true); cKey.setText(SecretStore.get(keys,"customKey"));
        EditText cModel = field("Model name, from the service's website", false); cModel.setText(keys.getString("customModel", ""));
        on.addView(cName); on.addView(cUrl); on.addView(cKey); on.addView(cModel);
        on.addView(btn("Save other service", false, v -> {
            String u = cUrl.getText().toString().trim();
            if (!u.isEmpty() && !Net.https(u)) { Toast.makeText(this, "The API address must start with https://", Toast.LENGTH_LONG).show(); return; }
            if(!SecretStore.put(keys,"customKey",cKey.getText().toString().trim())){Toast.makeText(this,"Credential could not be saved securely.",Toast.LENGTH_LONG).show();return;}
            keys.edit().putString("customName", cName.getText().toString().trim().isEmpty() ? "Online AI" : cName.getText().toString().trim())
                    .putString("customUrl", u)
                    .putString("customModel", cModel.getText().toString().trim()).apply();
            Toast.makeText(this, "Saved", Toast.LENGTH_SHORT).show();
        }));
        on.addView(toggle("Open web links and websites in my own browser instead of inside this app", "browser", false));

        // ---- Offline AI
        LinearLayout card = card(col, "Offline AI (on your phone)");
        card.addView(para("An AI model that runs on your phone with no internet: Qwen 2.5 Instruct (Apache-2.0), about 0.6 GB on phones with "
                + "4–5 GB of memory and 1.6 GB on phones with 6 GB or more. It downloads only when you tap Download, or automatically on Wi-Fi if you turn that on below. "
                + "Small models can make mistakes, so check important answers online."));
        modelState = ui.text("", 15, ui.ink, true);
        modelState.setPadding(0, ui.dp(8), 0, ui.dp(4));
        card.addView(modelState);
        bar = new ProgressBar(this, null, android.R.attr.progressBarStyleHorizontal);
        bar.setVisibility(View.GONE);
        card.addView(bar);
        card.addView(btn("Download now (Wi-Fi)", true, v -> startDownload(false)));
        card.addView(btn("Download now, mobile data allowed", false, v -> startDownload(true)));
        card.addView(btn("Cancel download", false, v -> { ModelFetcher.cancel(this); refreshModel(); }));
        card.addView(toggle("Download it automatically on Wi-Fi (0.6–1.6 GB)", "autoModel", false));
        card.addView(toggle("Use the phone's graphics chip (GPU). Faster on newer phones; turn off if answers fail.", "gpu", false));
        card.addView(btn("Remove active offline AI", false, v -> removeModel()));
        card.addView(btn("Restore previous model",false,v->{if(!ModelFiles.restore(this))Toast.makeText(this,"No previous model is available.",Toast.LENGTH_SHORT).show();refreshModel();}));
        TextView more = ui.text("Other models", 15, ui.ink, true);
        more.setPadding(0, ui.dp(14), 0, 0);
        card.addView(more);
        card.addView(para("You can use another model made for MediaPipe (a .task file), such as Gemma 3 1B: download it from the "
                + "model site, then import it. Adding the publisher's SHA-256 checks the file; a direct HTTPS download needs it, with the exact byte count. Verified bytes do not guarantee phone compatibility."));
        card.addView(btn("Find a model (opens website)", false, v -> openLink(MODEL_PAGE)));
        manualSha=field("Publisher SHA-256 (optional for a file, needed for a link)",false);card.addView(manualSha);
        card.addView(btn("Import model file", false, v -> pickFile()));
        EditText link = field("https://…/model.task", false);
        link.setInputType(InputType.TYPE_TEXT_VARIATION_URI);
        card.addView(link);
        EditText exactBytes=field("Exact download size in bytes",false);exactBytes.setInputType(InputType.TYPE_CLASS_NUMBER);card.addView(exactBytes);
        card.addView(btn("Download from link", false, v -> {try{download(link.getText().toString().trim(),Long.parseLong(exactBytes.getText().toString().trim()),manualSha.getText().toString().trim());}catch(NumberFormatException e){Toast.makeText(this,"Enter the publisher's exact size in bytes.",Toast.LENGTH_LONG).show();}}));

        // ---- Voice
        LinearLayout vo = card(col, "Voice questions");
        vo.addView(para("Language for the 🎤 button (uses your phone's voice typing):"));
        LinearLayout langs = new LinearLayout(this);
        String[][] L = {{"", "Phone default"}, {"en-US", "English"}, {"ne-NP", "नेपाली"}};
        for (String[] l : L) {
            Button bt = ui.button(l[1], l[0].equals(prefs.getString("voiceLang", "")));
            bt.setOnClickListener(v -> { prefs.edit().putString("voiceLang", l[0]).apply(); recreate(); });
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, -2, 1);
            lp.rightMargin = ui.dp(6);
            langs.addView(bt, lp);
        }
        vo.addView(langs);

        // ---- Chat
        LinearLayout ch = card(col, "Chat history");
        ch.addView(para("Your chat (the last 200 messages) and answers found online (the last 400, so I can repeat them offline) are saved only on this phone."));
        ch.addView(btn("Clear chat and saved answers", false, v -> new AlertDialog.Builder(this)
                .setMessage("Delete all saved questions and answers?")
                .setPositiveButton("Delete", (d, w) -> { Net.cancelAll();prefs.edit().remove("chat").putBoolean("cleared",true).putBoolean("clearMemory",true).putLong("clearEpoch",prefs.getLong("clearEpoch",0)+1).apply();new Memory(getFilesDir()).clear(); Toast.makeText(this, "Cleared", Toast.LENGTH_SHORT).show(); })
                .setNegativeButton("Cancel", null).show()));

        // ---- About
        LinearLayout ab = card(col, "About");
        String ver = "";
        try { ver = getPackageManager().getPackageInfo(getPackageName(), 0).versionName; } catch (Exception ignored) {}
        ab.addView(para("Nepal Ask " + ver + " by Santosh Kumar Adhikari. Free, no account, no ads, collects nothing.\n\n"
                + "Offline knowledge: Nepali dates and festivals from the Nepali Patro, and share-market terms from The Investor's Canon "
                + "(santoshkumaradhikari.com.np). Built-in answers are checked by hand, but always confirm important facts.\n\n"
                + "Uses MediaPipe LLM Inference by Google (Apache License 2.0). The offline model is Qwen 2.5 Instruct by Alibaba Cloud "
                + "(Apache License 2.0), converted by the LiteRT community and downloaded from Hugging Face. Other models you add come with their own licences.\n\n"
                + "Online answers come from Google Gemini (using your own key, under Google's terms) or the service you set up, and from "
                + "Wikipedia (text under CC BY-SA 4.0; each answer links to its article).\n\n"
                + "Google, Gemini, ChatGPT, Perplexity, Microsoft Copilot and DuckDuckGo are trademarks of their owners. "
                + "Nepal Ask is not made by, endorsed by or affiliated with them."));
        ab.addView(btn("Website and updates", false, v -> openLink("https://santoshkumaradhikari.com.np/ask/")));

        setContentView(sv);
        refreshModel();
        if ("online".equals(getIntent().getStringExtra("focus"))) key.requestFocus();
    }

    @Override protected void onResume() { super.onResume(); main.post(poll); }
    @Override protected void onPause() { super.onPause(); main.removeCallbacks(poll); }

    // ------------------------------------------------------------------ online key

    private void showKey() {
        if (OnlineAi.hasGemini(keys)) {
            String m = keys.getString("geminiModel", "");
            keyState.setText("✓ Key saved" + (m.isEmpty() ? "" : " · using " + m.replace("models/", "")));
        } else keyState.setText("No Gemini key · "+new OnlineAi(keys).aiName());
    }

    private void testKey(String k) {
        if(!Net.allowed()){Toast.makeText(this,"Offline only blocks key tests.",Toast.LENGTH_SHORT).show();return;}
        if (k.isEmpty()) { Toast.makeText(this, "Paste your key first.", Toast.LENGTH_SHORT).show(); return; }
        keyState.setText("Testing…");
        OnlineAi o = new OnlineAi(keys);
        new Thread(() -> {
            try {
                String model = o.testGemini(k);
                if(!Net.allowed())return;
                if(!SecretStore.put(keys,"gemini",k))throw new java.io.IOException("Credential could not be saved securely.");
                keys.edit().putString("geminiModel", model).putLong("geminiModelAt", System.currentTimeMillis()).apply();
                main.post(() -> { showKey(); Toast.makeText(this, "Key accepted for model listing; live answers still depend on quota.", Toast.LENGTH_LONG).show(); });
            } catch (OnlineAi.Fail f) {
                main.post(() -> keyState.setText("✗ " + f.getMessage()));
            } catch (Exception e) {
                main.post(() -> keyState.setText("✗ Could not reach Google. Check your internet and try again."));
            }
        }).start();
    }

    private void providerKey(LinearLayout on,String label,String slot,String url){
        on.addView(btn("Get "+label+" key",false,v->openLink(url)));
        EditText input=field("Paste "+label+" API key",true);input.setText(SecretStore.get(keys,slot));on.addView(input);
        on.addView(btn("Save "+label+" securely",false,v->{
            String value=input.getText().toString().trim();
            if(value.isEmpty()||value.length()>2048){Toast.makeText(this,"Enter a valid key.",Toast.LENGTH_SHORT).show();return;}
            if(SecretStore.put(keys,slot,value))Toast.makeText(this,"Saved; actual availability checked when you ask.",Toast.LENGTH_LONG).show();
            else Toast.makeText(this,"Secure key storage failed.",Toast.LENGTH_LONG).show();
        }));
        on.addView(btn("Remove "+label+" key",false,v->{if(SecretStore.remove(keys,slot))input.setText("");}));
    }

    private EditText field(String hint, boolean secret) {
        EditText e = new EditText(this);
        e.setHint(hint);
        e.setHintTextColor(ui.muted);
        e.setTextColor(ui.ink);
        e.setSingleLine(true);
        e.setTextSize(15);
        e.setInputType(secret ? InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_PASSWORD : InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_URI);
        return e;
    }

    private void startDownload(boolean mobile) {
        if(!Net.allowed()){Toast.makeText(this,"Offline only blocks model downloads.",Toast.LENGTH_SHORT).show();return;}
        if (LocalAi.model(this) != null) { Toast.makeText(this, "The offline AI is already installed.", Toast.LENGTH_SHORT).show(); return; }
        prefs.edit().putBoolean("modelMobile", mobile).putInt("modelTries", 0).apply();
        modelState.setText("Starting…");
        new Thread(() -> {
            String r;
            try {
                if (ModelFetcher.pending(this)) { if (mobile) ModelFetcher.useMobileData(this); r = "pending"; }
                else r = ModelFetcher.autoStart(this, mobile);
            }catch(RuntimeException e){r="Could not start model download; check storage and settings.";}
            String res = r;
            main.post(() -> {
                if (!"pending".equals(res) && !"installed".equals(res)) Toast.makeText(this, res, Toast.LENGTH_LONG).show();
                refreshModel();
                main.removeCallbacks(poll);
                main.post(poll);
            });
        }).start();
    }

    // ------------------------------------------------------------------ model

    private void refreshModel() {
        File f = LocalAi.model(this);
        if (f != null&&!ModelFetcher.pending(this)) { modelState.setText("Installed model: " + f.getName() + " · " + size(f.length())+" · runtime compatibility checked when used"); bar.setVisibility(View.GONE); return; }
        long[] st = ModelFetcher.progress(this);
        String d = ModelFetcher.describe(this);
        modelState.setText(d != null ? d : "Not downloaded yet");
        if (st[0] >= 0 && st[2] > 0) { bar.setVisibility(View.VISIBLE); bar.setProgress((int) (st[1] * 100 / st[2])); }
        else if (st[0] < 0) bar.setVisibility(View.GONE);
        if (ModelFetcher.pending(this)) new Thread(() -> ModelFetcher.check(this)).start();
    }

    private void pickFile() {
        if(importing){Toast.makeText(this,"Model import already in progress.",Toast.LENGTH_SHORT).show();return;}
        Intent i = new Intent(Intent.ACTION_OPEN_DOCUMENT).addCategory(Intent.CATEGORY_OPENABLE).setType("*/*");
        startActivityForResult(i, REQ_IMPORT);
    }

    @Override protected void onActivityResult(int req, int res, Intent data) {
        super.onActivityResult(req, res, data);
        if (req != REQ_IMPORT || res != RESULT_OK || data == null || data.getData() == null) return;
        Uri u = data.getData();
        String name = displayName(u);
        if (!(name.endsWith(".task") || name.endsWith(".litertlm") || name.endsWith(".bin"))) {
            Toast.makeText(this, "Please choose a model file that ends in .task", Toast.LENGTH_LONG).show();
            return;
        }
        long total=fileSize(u);
        String sha=manualSha.getText().toString().trim();
        if(!ModelFiles.validName(name)||(!sha.isEmpty()&&!ModelFiles.validDigest(sha))||(total>=0&&!ModelFiles.validSize(total))){Toast.makeText(this,"Unsupported model, size or checksum.",Toast.LENGTH_LONG).show();return;}
        importing=true;ModelFetcher.cancel(this);bar.setVisibility(View.VISIBLE);bar.setIndeterminate(true);modelState.setText("Verifying model; the previous model stays installed…");
        new Thread(()->{
            File part=null;
            try{
                part=ModelFiles.stage(this,getContentResolver().openInputStream(u),total,sha,()->!isDestroyed());
                ModelFiles.publish(this,part,name,()->!isDestroyed());
                main.post(()->Toast.makeText(this,sha.isEmpty()?"Model installed without a checksum; checked on first use.":"Checksum verified and model installed; compatibility checked on first use.",Toast.LENGTH_LONG).show());
            }catch(Exception e){main.post(()->Toast.makeText(this,"Model not installed; previous model kept.",Toast.LENGTH_LONG).show());}
            finally{if(part!=null)part.delete();importing=false;main.post(()->{bar.setIndeterminate(false);refreshModel();});}
        }).start();
    }

    private void download(String url,long bytes,String digest) {
        if(!Net.allowed()){Toast.makeText(this,"Offline only blocks model downloads.",Toast.LENGTH_SHORT).show();return;}
        Uri u=Uri.parse(url);String last=u.getLastPathSegment();
        if(!Net.https(url)||last==null||!ModelFiles.validName(last)||!ModelFiles.validSize(bytes)||!ModelFiles.validDigest(digest)){
            Toast.makeText(this,"Enter a direct HTTPS model link, exact supported byte size and trusted SHA-256.",Toast.LENGTH_LONG).show();return;
        }
        try{ModelFetcher.cancel(this);ModelFetcher.enqueue(this,url,last,bytes,digest,last,prefs.getBoolean("modelMobile",false));}
        catch(RuntimeException e){Toast.makeText(this,"Could not start model download; check storage and settings.",Toast.LENGTH_LONG).show();return;}
        refreshModel();main.removeCallbacks(poll);main.post(poll);
        Toast.makeText(this,"Downloading. The model is installed only after verification when the app is open.",Toast.LENGTH_LONG).show();
    }

    private void removeModel() {
        File f = LocalAi.model(this);
        if (f == null) return;
        new AlertDialog.Builder(this).setMessage("Remove " + f.getName() + " (" + size(f.length()) + ")?")
                .setPositiveButton("Remove", (d, w) -> { LocalAi.get(this).unload(); ModelFetcher.prefs(this).edit().putString("activePath","").commit();f.delete(); prefs.edit().putBoolean("autoModel", false).apply(); refreshModel();
                    Toast.makeText(this, "Removed. Automatic download is now off.", Toast.LENGTH_LONG).show(); })
                .setNegativeButton("Cancel", null).show();
    }

    // ------------------------------------------------------------------ helpers

    private LinearLayout card(LinearLayout parent, String title) {
        LinearLayout c = new LinearLayout(this);
        c.setOrientation(LinearLayout.VERTICAL);
        c.setBackground(ui.round(ui.surface, 18, ui.line));
        c.setPadding(ui.dp(16), ui.dp(14), ui.dp(16), ui.dp(14));
        c.addView(ui.text(title, 17, ui.ink, true));
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-1, -2);
        lp.topMargin = ui.dp(14);
        parent.addView(c, lp);
        return c;
    }

    private TextView para(String s) {
        TextView t = ui.text(s, 14.5f, ui.muted, false);
        t.setLineSpacing(0, 1.15f);
        t.setPadding(0, ui.dp(6), 0, ui.dp(4));
        return t;
    }

    private Button btn(String s, boolean primary, View.OnClickListener l) {
        Button b = ui.button(s, primary);
        b.setOnClickListener(l);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-1, -2);
        lp.topMargin = ui.dp(8);
        b.setLayoutParams(lp);
        return b;
    }

    private Switch toggle(String label, String key, boolean def) {
        Switch s = new Switch(this);
        s.setText(label);
        s.setTextColor(ui.ink);
        s.setTextSize(14.5f);
        s.setChecked(prefs.getBoolean(key, def));
        s.setPadding(0, ui.dp(10), 0, ui.dp(4));
        s.setGravity(Gravity.CENTER_VERTICAL);
        s.setOnCheckedChangeListener((CompoundButton bt, boolean on) -> {
            prefs.edit().putBoolean(key, on).apply();
            if("offlineOnly".equals(key)&&on){Net.cancelAll();ModelFetcher.cancel(this);}
            if ("gpu".equals(key)) LocalAi.get(this).unload();
        });
        return s;
    }

    private void openLink(String url) {
        if(!Net.allowed()||!Net.https(url)){Toast.makeText(this,"Offline only blocks website links.",Toast.LENGTH_SHORT).show();return;}
        try { startActivity(new Intent(Intent.ACTION_VIEW, Uri.parse(url))); }
        catch (ActivityNotFoundException e) { Toast.makeText(this, "No browser found.", Toast.LENGTH_SHORT).show(); }
    }

    private String displayName(Uri u) {
        try (Cursor c = getContentResolver().query(u, new String[]{OpenableColumns.DISPLAY_NAME}, null, null, null)) {
            if (c != null && c.moveToFirst()) return c.getString(0).replaceAll("[^A-Za-z0-9._-]", "_");
        } catch (Exception ignored) {}
        return "model.task";
    }

    private long fileSize(Uri u) {
        try (Cursor c = getContentResolver().query(u, new String[]{OpenableColumns.SIZE}, null, null, null)) {
            if (c != null && c.moveToFirst() && !c.isNull(0)) return c.getLong(0);
        } catch (Exception ignored) {}
        return -1;
    }

    static String size(long b) {
        return b >= 1L << 30 ? String.format(Locale.ROOT, "%.1f GB", b / (double) (1L << 30)) : String.format(Locale.ROOT, "%d MB", b >> 20);
    }
}
