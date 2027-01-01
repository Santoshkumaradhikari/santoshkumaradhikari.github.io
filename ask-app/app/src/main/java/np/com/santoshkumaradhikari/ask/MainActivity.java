package np.com.santoshkumaradhikari.ask;

import android.app.Activity;
import android.content.ActivityNotFoundException;
import android.content.ClipData;
import android.content.ClipboardManager;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.graphics.Color;
import android.net.ConnectivityManager;
import android.net.NetworkCapabilities;
import android.net.Uri;
import android.os.Bundle;
import android.speech.RecognizerIntent;
import android.text.InputType;
import android.text.method.LinkMovementMethod;
import android.view.Gravity;
import android.view.View;
import android.view.WindowInsets;
import android.view.inputmethod.EditorInfo;
import android.widget.EditText;
import android.widget.HorizontalScrollView;
import android.widget.ImageButton;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;

/**
 * The chat. Every answer is shown here, in the app. Each question goes, in order, to:
 *  1. Knowledge (instant, offline): maths, Nepali dates and festivals, built-in facts, the Canon glossary;
 *  2. online, inside the app: the user's free Gemini key (with Google Search) or other AI service, else Wikipedia;
 *  3. the on-phone AI model, downloaded automatically on Wi-Fi (offline), and answers saved from earlier online questions;
 *  4. as a last resort, a website the user picks (Google AI Mode, ChatGPT, Perplexity, Copilot, DuckDuckGo AI).
 */
public class MainActivity extends Activity {
    private static final int REQ_VOICE = 7;
    private static final int MAX_SAVED = 200;

    private Ui ui;
    private SharedPreferences prefs, keys;
    private OnlineAi net;
    private Memory memory;
    private final android.os.Handler tick = new android.os.Handler(android.os.Looper.getMainLooper());
    private boolean asking;
    private Knowledge knowledge;
    private LocalAi ai;
    private LinearLayout list;
    private ScrollView scroll;
    private EditText input;
    private TextView status;
    private final JSONArray history = new JSONArray();

    @Override protected void onCreate(Bundle b) {
        super.onCreate(b);
        ui = new Ui(this);
        prefs = getSharedPreferences("ask", MODE_PRIVATE);
        Net.configure(this);
        ai = LocalAi.get(this);
        keys = getSharedPreferences("keys", MODE_PRIVATE);
        net = new OnlineAi(keys);
        memory = new Memory(getFilesDir());
        try {
            NepaliDate nd = new NepaliDate(new JSONObject(asset("patro.json")));
            knowledge = new Knowledge(new JSONArray(asset("facts.json")), new JSONArray(asset("glossary.json")), nd);
        } catch (Exception e) {
            Toast.makeText(this, "Offline knowledge could not load: " + e.getMessage(), Toast.LENGTH_LONG).show();
        }
        build();
        restore();
        handleShare(getIntent());
        autoModel();
    }

    @Override protected void onResume() {
        super.onResume();
        new Thread(() -> { ModelFetcher.check(this); runOnUiThread(this::updateStatus); }).start();
        updateStatus();
    }

    @Override protected void onPause() { super.onPause(); tick.removeCallbacksAndMessages(null); }

    /** Downloads the offline AI only if the user turned on automatic download in Settings (off by default). */
    private void autoModel() {
        if (ai.installed() || ModelFetcher.pending(this) || !prefs.getBoolean("autoModel", false) || !online()) return;
        int tries = prefs.getInt("modelTries", 0);
        if (tries >= 3) return;
        boolean mobile = prefs.getBoolean("modelMobile", false);
        new Thread(() -> {
            String r = ModelFetcher.autoStart(this, mobile);
            if (!"pending".equals(r) && !"installed".equals(r)) prefs.edit().putInt("modelTries", tries + 1).apply();
            runOnUiThread(this::updateStatus);
        }).start();
    }

    @Override protected void onNewIntent(Intent i) { super.onNewIntent(i); handleShare(i); }

    private void handleShare(Intent i) {
        if (i == null) return;
        String t = null;
        if (Intent.ACTION_SEND.equals(i.getAction())) t = i.getStringExtra(Intent.EXTRA_TEXT);
        else if (Intent.ACTION_PROCESS_TEXT.equals(i.getAction())) {
            CharSequence cs = i.getCharSequenceExtra(Intent.EXTRA_PROCESS_TEXT);
            if (cs != null) t = cs.toString();
        }
        if (t != null && !t.trim().isEmpty()) { input.setText(t.trim()); input.setSelection(input.length()); }
    }

    // ------------------------------------------------------------------ layout

    private void build() {
        getWindow().setStatusBarColor(ui.bg);
        getWindow().setNavigationBarColor(ui.surface);
        if (!ui.dark) getWindow().getDecorView().setSystemUiVisibility(View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR | View.SYSTEM_UI_FLAG_LIGHT_NAVIGATION_BAR);

        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setBackgroundColor(ui.bg);
        root.setOnApplyWindowInsetsListener((v, ins) -> {
            int ime = android.os.Build.VERSION.SDK_INT >= 30 ? ins.getInsets(WindowInsets.Type.ime() | WindowInsets.Type.systemBars()).bottom : ins.getSystemWindowInsetBottom();
            int top = android.os.Build.VERSION.SDK_INT >= 30 ? ins.getInsets(WindowInsets.Type.systemBars()).top : ins.getSystemWindowInsetTop();
            v.setPadding(0, top, 0, ime);
            return ins;
        });

        // Header
        LinearLayout head = new LinearLayout(this);
        head.setGravity(Gravity.CENTER_VERTICAL);
        head.setPadding(ui.dp(18), ui.dp(10), ui.dp(8), ui.dp(10));
        LinearLayout titles = new LinearLayout(this);
        titles.setOrientation(LinearLayout.VERTICAL);
        TextView title = ui.text("Nepal Ask", 21, ui.ink, true);
        status = ui.text("", 12.5f, ui.muted, false);
        titles.addView(title);
        titles.addView(status);
        head.addView(titles, new LinearLayout.LayoutParams(0, -2, 1));
        head.addView(iconButton(android.R.drawable.ic_menu_manage, "Settings", v -> startActivity(new Intent(this, SettingsActivity.class))));
        root.addView(head);

        View bar = new View(this);
        bar.setBackgroundColor(ui.accent);
        root.addView(bar, new LinearLayout.LayoutParams(-1, ui.dp(2)));

        scroll = new ScrollView(this);
        scroll.setFillViewport(true);
        list = new LinearLayout(this);
        list.setOrientation(LinearLayout.VERTICAL);
        list.setPadding(ui.dp(12), ui.dp(12), ui.dp(12), ui.dp(16));
        scroll.addView(list);
        root.addView(scroll, new LinearLayout.LayoutParams(-1, 0, 1));

        // Input row
        LinearLayout row = new LinearLayout(this);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setBackgroundColor(ui.surface);
        row.setPadding(ui.dp(10), ui.dp(8), ui.dp(8), ui.dp(8));
        input = new EditText(this);
        input.setHint("Ask anything… / केही सोध्नुहोस्…");
        input.setHintTextColor(ui.muted);
        input.setTextColor(ui.ink);
        input.setTextSize(16);
        input.setMaxLines(5);
        input.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_MULTI_LINE | InputType.TYPE_TEXT_FLAG_CAP_SENTENCES);
        input.setImeOptions(EditorInfo.IME_ACTION_SEND);
        input.setBackground(ui.round(ui.surface2, 22, ui.line));
        input.setPadding(ui.dp(16), ui.dp(10), ui.dp(16), ui.dp(10));
        input.setOnEditorActionListener((v, id, e) -> { if (id == EditorInfo.IME_ACTION_SEND) { send(); return true; } return false; });
        row.addView(input, new LinearLayout.LayoutParams(0, -2, 1));
        row.addView(iconButton(android.R.drawable.ic_btn_speak_now, "Speak your question", v -> voice()));
        ImageButton go = iconButton(android.R.drawable.ic_menu_send, "Send", v -> send());
        go.setColorFilter(ui.onAccent);
        go.setBackground(ui.round(ui.accent, 22, 0));
        LinearLayout.LayoutParams gp = new LinearLayout.LayoutParams(ui.dp(44), ui.dp(44));
        gp.leftMargin = ui.dp(4);
        row.addView(go, gp);
        root.addView(row);

        setContentView(root);
    }

    private ImageButton iconButton(int icon, String label, View.OnClickListener l) {
        ImageButton b = new ImageButton(this);
        b.setImageResource(icon);
        b.setColorFilter(ui.ink);
        b.setBackgroundColor(Color.TRANSPARENT);
        b.setContentDescription(label);
        b.setOnClickListener(l);
        b.setPadding(ui.dp(10), ui.dp(10), ui.dp(10), ui.dp(10));
        return b;
    }

    private void updateStatus() {
        boolean on = online();
        String d = ModelFetcher.describe(this);
        String m = d!=null ? d : ai.installed() ? "On-device model installed" : "On-device AI not added";
        status.setText(offlineOnly() ? "⦸ Offline only · app network blocked · " + m
                : (on ? "● Online allowed · " + net.aiName() : "○ No connection") + " · " + m);
        tick.removeCallbacksAndMessages(null);
        if (ModelFetcher.pending(this)) tick.postDelayed(() -> new Thread(()->{ModelFetcher.check(this);runOnUiThread(this::updateStatus);}).start(), 3000);
    }

    // ------------------------------------------------------------------ asking

    private void send() {
        String q = input.getText().toString().trim();
        if (q.isEmpty()) return;
        if(q.length()>16000){Toast.makeText(this,"Question is too long (maximum 16,000 characters).",Toast.LENGTH_LONG).show();return;}
        if (asking || ai.busy()) { Toast.makeText(this, "Wait for the current answer, please.", Toast.LENGTH_SHORT).show(); return; }
        input.setText("");
        addUser(q, true);
        route(q);
    }

    private void route(String q) {
        if(q.startsWith("```nepal-visual") && !ResearchVisual.extract(q).isEmpty()){addBot(q,"Local visual from your supplied data. Verify its provenance.\n"+q,"On-device data renderer",null,true);return;}
        Knowledge.Hit h = knowledge == null ? null : knowledge.answer(q);
        if (h != null) { addBot(q, h.text, "Built-in · " + h.source, null, true); return; }

        if (online()) {
            if (net.hasAi()) { askOnline(q); return; }
            if (ai.installed() && !needsLive(q)) { askLocal(q, true); return; }
            askWiki(q);
            return;
        }
        Memory.Saved m = memory.find(q);
        if (m != null) {
            String when = java.text.DateFormat.getDateInstance(java.text.DateFormat.MEDIUM).format(new java.util.Date(m.at));
            addBot(q, m.text, "Saved online answer from " + when + " (shown from this phone; it may be out of date) · " + m.source, null, true);
            return;
        }
        if (ai.installed()) { askLocal(q, false); return; }
        String d = ModelFetcher.describe(this);
        addBot(q, (offlineOnly() ? "Offline only is on, so I didn't go online, and I can't answer this from the phone yet.\n\n"
                        : "You're offline, and I can't answer this from the phone yet.\n\n")
                + (d != null ? "• " + d + ". When it's ready, I can answer many questions without internet.\n" : "• You can add the on-device AI in Settings ⚙ (a 0.6–1.6 GB download, only when you choose).\n")
                + (offlineOnly() ? "• Or turn off Offline only in Settings ⚙." : "• Or connect to the internet and ask again."), "Built-in · Nepal Ask", null, true);
    }

    /**
     * Context for follow-up questions: the last few questions and answers. Online requests get it only
     * when the user turned on "Send earlier messages with online questions" (off by default).
     */
    private java.util.List<OnlineAi.Turn> context(boolean forOnline) {
        java.util.List<OnlineAi.Turn> out = new ArrayList<>();
        if (forOnline && !prefs.getBoolean("shareHistory", false)) return out;
        for (int i = history.length() - 1; i >= 0 && out.size() < 3; i--) {
            JSONObject o = history.optJSONObject(i);
            if (o != null && "b".equals(o.optString("r")) && !o.optString("q").isEmpty() && !o.optString("t").startsWith("⚠"))
                out.add(0, new OnlineAi.Turn(o.optString("q"), o.optString("t")));
        }
        return out;
    }

    private String today() {
        Knowledge.Hit h = knowledge == null ? null : knowledge.answer("today's nepali date");
        String ad = java.time.ZonedDateTime.now(java.time.ZoneId.of("Asia/Kathmandu")).format(java.time.format.DateTimeFormatter.ofPattern("EEEE d MMMM yyyy, HH:mm", java.util.Locale.ENGLISH));
        return ad + " Nepal time" + (h == null ? "" : " (" + h.text.replace("Today in Nepal:", "").replace('\n', ' ').trim() + ")");
    }

    private View thinking(String q, String text) {
        View b = botBubble(q, text, "", false, null, null);
        list.addView(b);
        scrollDown();
        return b;
    }

    private void askOnline(String q) {
        if(!online()){route(q);return;}
        final long epoch=prefs.getLong("clearEpoch",0);
        asking = true;
        View wait = thinking(q, needsLive(q) ? "Checking available research sources…" : "Thinking…");
        net.ask(q, context(true), today(), new OnlineAi.Callback() {
            @Override public void onAnswer(OnlineAi.Answer a) {
                asking = false;
                list.removeView(wait);
                if(epoch!=prefs.getLong("clearEpoch",0))return;
                if(!online()){route(q);return;}
                addBot(q, a.text, "Online · " + a.source, a.links, true);
                memory.put(q, a.text, a.source);
            }
            @Override public void onFail(String why, boolean keyProblem) {
                asking = false;
                list.removeView(wait);
                if(epoch!=prefs.getLong("clearEpoch",0))return;
                if(!online()){route(q);return;}
                addBot(q, "⚠ " + why + (keyProblem ? "\n\nOpen Settings ⚙ to check your online AI." : ""), "Nepal Ask", null, true);
                if (why.startsWith("Provider declined:")) return;
                if (needsLive(q)) askWiki(q);
                else if (ai.installed()) askLocal(q, false);
                else askWiki(q);
            }
        });
    }

    private void askWiki(String q) {
        if(!online()){route(q);return;}
        final long epoch=prefs.getLong("clearEpoch",0);
        asking = true;
        View wait = thinking(q, "Looking it up…");
        net.wiki(q, new OnlineAi.Callback() {
            @Override public void onAnswer(OnlineAi.Answer a) {
                asking = false;
                list.removeView(wait);
                if(epoch!=prefs.getLong("clearEpoch",0))return;
                if(!online()){route(q);return;}
                String tip = net.hasAi() ? "" : "\n\nFor a full answer to any question, add your free Google Gemini key in Settings ⚙.";
                addBot(q, a.text + tip, "Online · " + a.source, a.links, true);
                memory.put(q, a.text, a.source);
            }
            @Override public void onFail(String why, boolean keyProblem) {
                asking = false;
                list.removeView(wait);
                if(epoch!=prefs.getLong("clearEpoch",0))return;
                if(!online()){route(q);return;}
                addPicker(q, net.hasAi() ? "I couldn't get an answer online. You can ask one of these websites:"
                        : "I don't have a good free answer for this. Turn on full AI answers inside the app (free Google key, 1 minute), or ask a website:", true);
            }
        });
    }

    private void askLocal(String q, boolean wikiIfUnsure) {
        final long epoch=prefs.getLong("clearEpoch",0);
        TextView[] holder = new TextView[1];
        View bubble = botBubble(q, "Thinking on your phone…", "On-device AI", false, holder, null);
        boolean[] stopped = {false};
        String[] partial = {""};
        ((LinearLayout) bubble).addView(action("Stop", v -> {
            if (stopped[0]||epoch!=prefs.getLong("clearEpoch",0)) return;
            stopped[0] = true;
            ai.stop();
            list.removeView(bubble);
            addBot(q, partial[0].isEmpty() ? "Stopped." : partial[0] + "\n\n(stopped)", "On-device AI · on your phone, may make mistakes", null, true);
        }));
        list.addView(bubble);
        scrollDown();
        boolean gpu = prefs.getBoolean("gpu", false);
        ai.ask(q, context(false), today(), gpu, new LocalAi.Listener() {
            @Override public void onText(String soFar) { if (stopped[0]||epoch!=prefs.getLong("clearEpoch",0)) return; partial[0] = soFar; holder[0].setText(Md.render(soFar)); scrollDown(); }
            @Override public void onDone(String full, boolean unsure) {
                if (stopped[0]||epoch!=prefs.getLong("clearEpoch",0)) return;
                list.removeView(bubble);
                if (!unsure) { addBot(q, full, "On-device AI · on your phone, may make mistakes", null, true); return; }
                if (wikiIfUnsure && online()) { askWiki(q); return; }
                if (online()) addPicker(q, "The offline AI isn't sure about this. Turn on full AI answers in Settings, or ask a website:", true);
                else addBot(q, "The on-device AI isn't sure about this" + (offlineOnly() ? ", and Offline only is on, so I didn't go online." : ", and you're offline. Connect to the internet and ask again."), "On-device AI", null, true);
            }
            @Override public void onError(String message) {
                if (stopped[0]||epoch!=prefs.getLong("clearEpoch",0)) return;
                list.removeView(bubble);
                if (online()) { if (wikiIfUnsure) askWiki(q); else addPicker(q, "The offline AI couldn't run (" + message + "). Ask a website:", true); }
                else addBot(q, "The on-device AI couldn't run: " + message + "\nTry turning GPU off in Settings" + (offlineOnly() ? "." : ", or connect to the internet."), "On-device AI", null, true);
            }
        });
    }

    /** Questions that need today's information go straight online when the phone is connected. */
    static boolean needsLive(String q) {
        String s = Knowledge.norm(q);
        return s.matches(".*\\b(news|latest|today s news|current|right now|live|score|result|results|weather|forecast|price|prices|rate|rates|"
                + "share price|stock price|exchange rate|gold price|petrol price|election|who won|trending|this week|yesterday s|"
                + "samachar|bhau|mausam|halko)\\b.*")
                || q.matches(".*(समाचार|भाउ|मौसम|ताजा|नतिजा|मूल्य|दर).*");
    }

    // ------------------------------------------------------------------ bubbles

    private void addUser(String q, boolean save) {
        TextView t = ui.text(q, 16, ui.onAccent, false);
        t.setTextIsSelectable(true);
        t.setBackground(ui.round(ui.accent, 18, 0));
        t.setPadding(ui.dp(14), ui.dp(10), ui.dp(14), ui.dp(10));
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-2, -2);
        lp.gravity = Gravity.END;
        lp.leftMargin = ui.dp(48);
        lp.topMargin = ui.dp(10);
        t.setLayoutParams(lp);
        list.addView(t);
        if (save) save("u", q, "", "", null);
        scrollDown();
    }

    private void addBot(String q, String text, String source, java.util.List<String[]> links, boolean save) {
        list.addView(botBubble(q, text, source, true, null, links));
        if (save) save("b", text, source, q, links);
        scrollDown();
    }

    private View botBubble(String q, String text, String source, boolean withEngines, TextView[] holder, java.util.List<String[]> links) {
        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setBackground(ui.round(ui.surface, 18, ui.line));
        box.setPadding(ui.dp(14), ui.dp(10), ui.dp(14), ui.dp(10));
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-1, -2);
        lp.rightMargin = ui.dp(28);
        lp.topMargin = ui.dp(10);
        box.setLayoutParams(lp);

        TextView t = ui.text(Md.render(holder == null ? ResearchVisual.plain(text) : text), 16, ui.ink, false);
        t.setTextIsSelectable(true);
        t.setLineSpacing(0, 1.15f);
        t.setLinkTextColor(ui.accent);
        t.setMovementMethod(LinkMovementMethod.getInstance());
        t.setOnLongClickListener(v -> { copy(t.getText().toString()); return true; });
        box.addView(t);
        if (holder != null) holder[0] = t;
        else for(ResearchVisual visual:ResearchVisual.extract(text)) box.addView(VisualViews.card(this,ui,visual));

        if (links != null && !links.isEmpty()) {
            TextView lab = ui.text("Sources", 12, ui.muted, true);
            lab.setPadding(0, ui.dp(8), 0, ui.dp(2));
            box.addView(lab);
            for (String[] l : links) {
                TextView lk = ui.text("↗ " + l[0], 13.5f, ui.accent, false);
                lk.setPadding(0, ui.dp(4), 0, ui.dp(4));
                lk.setSingleLine(true);
                lk.setEllipsize(android.text.TextUtils.TruncateAt.END);
                lk.setOnClickListener(v -> openUrl(l[1], l[0]));
                box.addView(lk);
            }
        }

        if (!source.isEmpty()) {
            TextView src = ui.text(source, 12, ui.muted, false);
            src.setPadding(0, ui.dp(6), 0, 0);
            box.addView(src);
        }

        if (withEngines && q != null && !q.isEmpty()) {
            LinearLayout acts = new LinearLayout(this);
            acts.setPadding(0, ui.dp(6), 0, 0);
            acts.addView(action("Copy", v -> copy(text)));
            acts.addView(action("Share", v -> share(q, text, source)));
            if (text.startsWith("⚠")) acts.addView(action("Ask again", v -> { if (!asking && !ai.busy()) { addUser(q, true); route(q); } }));
            box.addView(acts);
        }
        if (withEngines && q != null && !q.isEmpty()) {
            TextView lab = ui.text("Open on a website:", 12, ui.muted, true);
            lab.setPadding(0, ui.dp(8), 0, ui.dp(4));
            box.addView(lab);
            HorizontalScrollView hs = new HorizontalScrollView(this);
            hs.setHorizontalScrollBarEnabled(false);
            LinearLayout chips = new LinearLayout(this);
            for (Engines.Engine e : Engines.ALL) {
                TextView c = ui.text(e.name, 13, e.color, true);
                c.setBackground(ui.round(ui.surface2, 16, ui.line));
                c.setPadding(ui.dp(12), ui.dp(6), ui.dp(12), ui.dp(6));
                c.setOnClickListener(v -> open(e, q));
                LinearLayout.LayoutParams cp = new LinearLayout.LayoutParams(-2, -2);
                cp.rightMargin = ui.dp(6);
                chips.addView(c, cp);
            }
            hs.addView(chips);
            box.addView(hs);
        }
        return box;
    }

    private void addPicker(String q, String message, boolean save) {
        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setBackground(ui.round(ui.surface, 18, ui.line));
        box.setPadding(ui.dp(14), ui.dp(12), ui.dp(14), ui.dp(12));
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-1, -2);
        lp.rightMargin = ui.dp(28);
        lp.topMargin = ui.dp(10);
        box.setLayoutParams(lp);
        TextView m = ui.text(message, 16, ui.ink, false);
        m.setPadding(0, 0, 0, ui.dp(8));
        box.addView(m);
        if (!net.hasAi()) {
            android.widget.Button setup = ui.button("Answer everything inside the app (free)", true);
            setup.setOnClickListener(v -> startActivity(new Intent(this, SettingsActivity.class).putExtra("focus", "online")));
            box.addView(setup, new LinearLayout.LayoutParams(-1, -2));
        }
        String last = prefs.getString("lastEngine", "");
        for (Engines.Engine e : Engines.ALL) {
            LinearLayout b = new LinearLayout(this);
            b.setOrientation(LinearLayout.VERTICAL);
            b.setBackground(ui.round(ui.surface2, 14, e.id.equals(last) ? e.color : ui.line));
            b.setPadding(ui.dp(14), ui.dp(10), ui.dp(14), ui.dp(10));
            TextView n = ui.text(e.name + (e.id.equals(last) ? "  · last used" : ""), 15.5f, e.color, true);
            TextView d = ui.text(e.note, 12.5f, ui.muted, false);
            b.addView(n);
            b.addView(d);
            b.setOnClickListener(v -> open(e, q));
            b.setContentDescription("Search with " + e.name);
            LinearLayout.LayoutParams bp = new LinearLayout.LayoutParams(-1, -2);
            bp.topMargin = ui.dp(6);
            box.addView(b, bp);
        }
        list.addView(box);
        if (save) save("p", message, "", q, null);
        scrollDown();
    }

    private boolean blockedOffline() {
        if (!offlineOnly()) return false;
        Toast.makeText(this, "Offline only is on, so websites can't be opened. Turn it off in Settings ⚙.", Toast.LENGTH_LONG).show();
        return true;
    }

    private void open(Engines.Engine e, String q) {
        if (blockedOffline()) return;
        prefs.edit().putString("lastEngine", e.id).apply();
        String url = e.urlFor(q);
        if (prefs.getBoolean("browser", false)) {
            try { startActivity(new Intent(Intent.ACTION_VIEW, Uri.parse(url))); return; }
            catch (ActivityNotFoundException ignored) {}
        }
        startActivity(new Intent(this, WebActivity.class).putExtra("url", url).putExtra("title", e.name).putExtra("color", e.color));
    }

    private void openUrl(String url, String title) {
        if (blockedOffline()) return;
        if(!Net.https(url)){Toast.makeText(this,"Only HTTPS links are allowed.",Toast.LENGTH_SHORT).show();return;}
        if (prefs.getBoolean("browser", false)) {
            try { startActivity(new Intent(Intent.ACTION_VIEW, Uri.parse(url))); return; }
            catch (ActivityNotFoundException ignored) {}
        }
        startActivity(new Intent(this, WebActivity.class).putExtra("url", url).putExtra("title", title).putExtra("color", ui.accent));
    }

    // ------------------------------------------------------------------ voice

    private void voice() {
        if(offlineOnly()){Toast.makeText(this,"System voice recognition may use internet. Turn off Offline only to use it, or type the question.",Toast.LENGTH_LONG).show();return;}
        Intent i = new Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH);
        i.putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM);
        String lang = prefs.getString("voiceLang", "");
        if (!lang.isEmpty()) i.putExtra(RecognizerIntent.EXTRA_LANGUAGE, lang);
        i.putExtra(RecognizerIntent.EXTRA_PROMPT, "Ask your question");
        try { startActivityForResult(i, REQ_VOICE); }
        catch (ActivityNotFoundException e) { Toast.makeText(this, "This phone has no voice typing app.", Toast.LENGTH_LONG).show(); }
    }

    @Override protected void onActivityResult(int req, int res, Intent data) {
        super.onActivityResult(req, res, data);
        if (req == REQ_VOICE && res == RESULT_OK && data != null) {
            ArrayList<String> r = data.getStringArrayListExtra(RecognizerIntent.EXTRA_RESULTS);
            if (r != null && !r.isEmpty()) { input.setText(r.get(0));input.setSelection(input.length()); }
        }
    }

    // ------------------------------------------------------------------ history

    private void save(String role, String text, String source, String q, java.util.List<String[]> links) {
        try {
            JSONObject o = new JSONObject().put("r", role).put("t", text).put("s", source).put("q", q);
            if (links != null && !links.isEmpty()) {
                JSONArray l = new JSONArray();
                for (String[] x : links) l.put(new JSONArray().put(x[0]).put(x[1]));
                o.put("l", l);
            }
            history.put(o);
            while (history.length() > MAX_SAVED) history.remove(0);
            prefs.edit().putString("chat", history.toString()).apply();
        } catch (Exception ignored) {}
    }

    private void restore() {
        String saved = prefs.getString("chat", null);
        if (saved == null || "[]".equals(saved)) { welcome(); return; }
        try {
            JSONArray a = new JSONArray(saved);
            for (int i = 0; i < a.length(); i++) {
                JSONObject o = a.getJSONObject(i);
                history.put(o);
                switch (o.optString("r")) {
                    case "u": addUser(o.optString("t"), false); break;
                    case "b": {
                        java.util.List<String[]> links = new ArrayList<>();
                        JSONArray l = o.optJSONArray("l");
                        if (l != null) for (int k = 0; k < l.length(); k++) { JSONArray x = l.optJSONArray(k); if (x != null) links.add(new String[]{x.optString(0), x.optString(1)}); }
                        addBot(o.optString("q"), o.optString("t"), o.optString("s"), links, false);
                        break;
                    }
                    case "p": addPicker(o.optString("q"), o.optString("t"), false); break;
                }
            }
        } catch (Exception e) { welcome(); }
    }

    private void welcome() {
        list.addView(botBubble(null,
                "Namaste! 🙏 I'm **Nepal Ask**. Ask me anything, in English or Nepali.\n\n"
                        + "• **Offline:** maths, units (ropani, tola…), Nepali dates and festivals, basic facts and share-market terms, instantly.\n"
                        + "• **On-device AI:** " + (ai.installed() ? "ready, for many questions without internet." : "optional; add it in Settings ⚙ (0.6–1.6 GB, downloads only when you choose).") + "\n"
                        + "• **Online:** " + (net.hasAi() ? net.aiName() + " answers here; current facts require available search sources." : "short answers from Wikipedia. Add a free Google Gemini key in Settings ⚙ for full answers to anything, here in the app.") + "\n"
                        + "• Answers I find online are saved on this phone, so I can repeat them offline.\n"
                        + "• Each answer is labelled **Built-in**, **On-device AI** or **Online**. Turn on **Offline only** in Settings ⚙ to block online questions, downloads, and website searches in this app; the phone keyboard and explicit sharing remain outside this setting.\n\n"
                        + "Try: \"today's Nepali date\", \"when is Dashain?\", \"5 ropani in sq ft\", \"what is EPS?\"",
                "Nepal Ask", false, null, null));
    }

    void clearChat() {
        prefs.edit().remove("chat").putLong("clearEpoch",prefs.getLong("clearEpoch",0)+1).apply();
        Net.cancelAll();
        if (prefs.getBoolean("clearMemory", false)) { prefs.edit().remove("clearMemory").apply(); memory.clear(); }
        while (history.length() > 0) history.remove(0);
        list.removeAllViews();
        welcome();
    }

    @Override protected void onRestart() {
        super.onRestart();
        if (prefs.getBoolean("cleared", false)) { prefs.edit().remove("cleared").apply(); clearChat(); }
    }

    // ------------------------------------------------------------------ utils

    /** Offline only: nothing is sent from the phone, whatever the connection. */
    boolean offlineOnly() { return prefs.getBoolean("offlineOnly", false); }

    /** True when answers may use the internet: connected and Offline only is off. */
    private boolean online() { return !offlineOnly() && connected(); }

    private boolean connected() {
        ConnectivityManager cm = (ConnectivityManager) getSystemService(Context.CONNECTIVITY_SERVICE);
        if (cm == null) return false;
        NetworkCapabilities nc = cm.getNetworkCapabilities(cm.getActiveNetwork());
        return nc != null && nc.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET) && nc.hasCapability(NetworkCapabilities.NET_CAPABILITY_VALIDATED);
    }

    private void copy(String s) {
        ClipboardManager cb = (ClipboardManager) getSystemService(CLIPBOARD_SERVICE);
        cb.setPrimaryClip(ClipData.newPlainText("Answer", s));
        Toast.makeText(this, "Copied", Toast.LENGTH_SHORT).show();
    }

    private TextView action(String label, View.OnClickListener l) {
        TextView b = ui.text(label, 13.5f, ui.accent, true);
        b.setPadding(0, ui.dp(8), ui.dp(18), ui.dp(8));
        b.setOnClickListener(l);
        return b;
    }

    private void share(String q, String text, String source) {
        Intent i = new Intent(Intent.ACTION_SEND).setType("text/plain")
                .putExtra(Intent.EXTRA_TEXT, "Q: " + q + "\n\n" + text + (source.isEmpty() ? "" : "\n\n— " + source) + "\n(Nepal Ask)");
        try { startActivity(Intent.createChooser(i, "Share answer")); } catch (ActivityNotFoundException ignored) { }
    }

    private void scrollDown() { scroll.post(() -> scroll.fullScroll(View.FOCUS_DOWN)); }

    private String asset(String name) throws Exception {
        try (InputStream in = getAssets().open(name)) {
            ByteArrayOutputStream o = new ByteArrayOutputStream();
            byte[] b = new byte[65536];
            int n;
            while ((n = in.read(b)) > 0) o.write(b, 0, n);
            return o.toString(StandardCharsets.UTF_8.name());
        }
    }
}
