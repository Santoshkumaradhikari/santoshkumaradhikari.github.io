package np.com.santoshkumaradhikari.ask;

import android.app.Activity;
import android.app.AlertDialog;
import android.app.DownloadManager;
import android.content.ActivityNotFoundException;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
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

/** Offline AI model, online search options, voice, chat history and about. */
public class SettingsActivity extends Activity {
    private static final int REQ_IMPORT = 11;
    private static final String MODEL_PAGE = "https://huggingface.co/litert-community";

    private Ui ui;
    private SharedPreferences prefs;
    private TextView modelState;
    private ProgressBar bar;
    private final Handler main = new Handler(Looper.getMainLooper());
    private long downloadId = -1;

    @Override protected void onCreate(Bundle b) {
        super.onCreate(b);
        ui = new Ui(this);
        prefs = getSharedPreferences("ask", MODE_PRIVATE);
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

        // ---- Offline AI
        LinearLayout card = card(col, "Offline AI (on your phone)");
        card.addView(para("An AI model that runs on your phone, with no internet. It understands almost any question, "
                + "but small models can make mistakes. It needs a 64-bit phone with at least 6 GB of RAM, and the model file takes 0.5–3 GB of storage."));
        modelState = ui.text("", 15, ui.ink, true);
        modelState.setPadding(0, ui.dp(8), 0, ui.dp(4));
        card.addView(modelState);
        bar = new ProgressBar(this, null, android.R.attr.progressBarStyleHorizontal);
        bar.setVisibility(View.GONE);
        card.addView(bar);
        card.addView(para("How to add one:\n1. Tap \"Find a model\". On that page, open a model such as Gemma 3 1B (about 550 MB, fast) "
                + "or Qwen 2.5 1.5B (about 1.5 GB, better answers), accept its licence if asked, and download the file that ends in .task.\n"
                + "2. Tap \"Import model file\" and choose the file you downloaded.\n"
                + "Or paste a direct download link to a .task file below."));
        card.addView(btn("Find a model (opens website)", false, v -> openLink(MODEL_PAGE)));
        card.addView(btn("Import model file", true, v -> pickFile()));
        EditText link = new EditText(this);
        link.setHint("https://…/model.task");
        link.setHintTextColor(ui.muted);
        link.setTextColor(ui.ink);
        link.setSingleLine(true);
        link.setInputType(InputType.TYPE_TEXT_VARIATION_URI);
        card.addView(link);
        card.addView(btn("Download from link", false, v -> download(link.getText().toString().trim())));
        card.addView(toggle("Use the phone's graphics chip (GPU). Faster on newer phones; turn off if answers fail.", "gpu", false));
        card.addView(btn("Remove model", false, v -> removeModel()));

        // ---- Online
        LinearLayout on = card(col, "Online answers");
        on.addView(para("When I can't answer offline, you choose where to search each time: Google AI Mode, ChatGPT, Perplexity, "
                + "Microsoft Copilot or DuckDuckGo AI. They are free websites run by those companies; your question is sent "
                + "to the one you pick, and their own terms, privacy policy, sign-in and daily limits apply."));
        on.addView(toggle("Open answers in my own browser instead of inside this app", "browser", false));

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
        ch.addView(para("Your questions and answers are saved only on this phone (the last 200)."));
        ch.addView(btn("Clear chat history", false, v -> new AlertDialog.Builder(this)
                .setMessage("Delete all saved questions and answers?")
                .setPositiveButton("Delete", (d, w) -> { prefs.edit().remove("chat").putBoolean("cleared", true).apply(); Toast.makeText(this, "Cleared", Toast.LENGTH_SHORT).show(); })
                .setNegativeButton("Cancel", null).show()));

        // ---- About
        LinearLayout ab = card(col, "About");
        String ver = "";
        try { ver = getPackageManager().getPackageInfo(getPackageName(), 0).versionName; } catch (Exception ignored) {}
        ab.addView(para("Nepal Ask " + ver + " by Santosh Kumar Adhikari. Free, no account, no ads, collects nothing.\n\n"
                + "Offline knowledge: Nepali dates and festivals from the Nepali Patro, and share-market terms from The Investor's Canon "
                + "(santoshkumaradhikari.com.np). Built-in answers are checked by hand, but always confirm important facts.\n\n"
                + "Uses MediaPipe LLM Inference by Google (Apache License 2.0). AI models you add come with their own licences.\n\n"
                + "Google, ChatGPT, Perplexity, Microsoft Copilot and DuckDuckGo are trademarks of their owners. "
                + "Nepal Ask is not made by, endorsed by or affiliated with them."));
        ab.addView(btn("Website and updates", false, v -> openLink("https://santoshkumaradhikari.com.np/ask/")));

        setContentView(sv);
        refreshModel();
    }

    @Override protected void onDestroy() { super.onDestroy(); try { unregisterReceiver(done); } catch (Exception ignored) {} }

    // ------------------------------------------------------------------ model

    private void refreshModel() {
        File f = LocalAi.model(this);
        modelState.setText(f == null ? "No model added yet" : "✓ " + f.getName() + " · " + size(f.length()));
    }

    private void pickFile() {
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
        long total = fileSize(u);
        File tmp = new File(LocalAi.modelDir(this), name + ".part");
        bar.setVisibility(View.VISIBLE);
        bar.setProgress(0);
        modelState.setText("Copying " + name + "…");
        new Thread(() -> {
            try (InputStream in = getContentResolver().openInputStream(u); OutputStream out = new FileOutputStream(tmp)) {
                byte[] buf = new byte[1 << 20];
                long done = 0; int n;
                while ((n = in.read(buf)) > 0) {
                    out.write(buf, 0, n);
                    done += n;
                    if (total > 0) { int p = (int) (done * 100 / total); main.post(() -> bar.setProgress(p)); }
                }
                main.post(() -> install(tmp, name));
            } catch (Exception e) {
                tmp.delete();
                main.post(() -> { bar.setVisibility(View.GONE); refreshModel(); Toast.makeText(this, "Could not copy: " + e.getMessage(), Toast.LENGTH_LONG).show(); });
            }
        }).start();
    }

    private void install(File part, String name) {
        LocalAi.get(this).unload();
        File[] old = LocalAi.modelDir(this).listFiles();
        if (old != null) for (File f : old) if (!f.equals(part)) f.delete();
        File dest = new File(LocalAi.modelDir(this), name);
        if (!part.renameTo(dest)) { Toast.makeText(this, "Could not save the model.", Toast.LENGTH_LONG).show(); return; }
        bar.setVisibility(View.GONE);
        refreshModel();
        Toast.makeText(this, "Offline AI added. Ask your first question!", Toast.LENGTH_LONG).show();
    }

    private void download(String url) {
        Uri u = Uri.parse(url);
        String last = u.getLastPathSegment() == null ? "" : u.getLastPathSegment();
        if (!"https".equals(u.getScheme()) || !(last.endsWith(".task") || last.endsWith(".litertlm"))) {
            Toast.makeText(this, "Paste an https link that ends in .task", Toast.LENGTH_LONG).show();
            return;
        }
        File dir = getExternalFilesDir("download");
        if (dir == null) { Toast.makeText(this, "No storage available.", Toast.LENGTH_LONG).show(); return; }
        DownloadManager dm = (DownloadManager) getSystemService(DOWNLOAD_SERVICE);
        DownloadManager.Request r = new DownloadManager.Request(u)
                .setTitle("Nepal Ask offline AI")
                .setDescription(last)
                .setNotificationVisibility(DownloadManager.Request.VISIBILITY_VISIBLE_NOTIFY_COMPLETED)
                .setDestinationInExternalFilesDir(this, "download", last);
        downloadId = dm.enqueue(r);
        if (Build.VERSION.SDK_INT >= 33) registerReceiver(done, new IntentFilter(DownloadManager.ACTION_DOWNLOAD_COMPLETE), Context.RECEIVER_EXPORTED);
        else registerReceiver(done, new IntentFilter(DownloadManager.ACTION_DOWNLOAD_COMPLETE));
        modelState.setText("Downloading " + last + "… (see the notification)");
    }

    private final BroadcastReceiver done = new BroadcastReceiver() {
        @Override public void onReceive(Context c, Intent i) {
            if (i.getLongExtra(DownloadManager.EXTRA_DOWNLOAD_ID, -2) != downloadId) return;
            DownloadManager dm = (DownloadManager) getSystemService(DOWNLOAD_SERVICE);
            try (Cursor cur = dm.query(new DownloadManager.Query().setFilterById(downloadId))) {
                if (cur != null && cur.moveToFirst() && cur.getInt(cur.getColumnIndexOrThrow(DownloadManager.COLUMN_STATUS)) == DownloadManager.STATUS_SUCCESSFUL) {
                    Uri local = Uri.parse(cur.getString(cur.getColumnIndexOrThrow(DownloadManager.COLUMN_LOCAL_URI)));
                    File f = new File(local.getPath());
                    File part = new File(LocalAi.modelDir(SettingsActivity.this), f.getName() + ".part");
                    new Thread(() -> {
                        boolean ok = f.renameTo(part) || copy(f, part);
                        main.post(() -> { if (ok) install(part, f.getName()); else Toast.makeText(SettingsActivity.this, "Could not save the model.", Toast.LENGTH_LONG).show(); });
                    }).start();
                } else {
                    modelState.setText("Download failed. Check the link and try again.");
                }
            }
        }
    };

    private static boolean copy(File from, File to) {
        try (InputStream in = new java.io.FileInputStream(from); OutputStream out = new FileOutputStream(to)) {
            byte[] b = new byte[1 << 20]; int n;
            while ((n = in.read(b)) > 0) out.write(b, 0, n);
            from.delete();
            return true;
        } catch (Exception e) { to.delete(); return false; }
    }

    private void removeModel() {
        File f = LocalAi.model(this);
        if (f == null) return;
        new AlertDialog.Builder(this).setMessage("Remove " + f.getName() + " (" + size(f.length()) + ")?")
                .setPositiveButton("Remove", (d, w) -> { LocalAi.get(this).unload(); f.delete(); refreshModel(); })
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
            if ("gpu".equals(key)) LocalAi.get(this).unload();
        });
        return s;
    }

    private void openLink(String url) {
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
