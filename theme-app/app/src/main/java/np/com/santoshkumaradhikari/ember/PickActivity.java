package np.com.santoshkumaradhikari.ember;

import android.app.Activity;
import android.content.Intent;
import android.content.res.Configuration;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.os.Bundle;
import android.text.Editable;
import android.text.TextWatcher;
import android.view.Gravity;
import android.view.View;
import android.widget.EditText;
import android.widget.GridLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * Every Ember icon, with its name and a search box.
 * Opened by a launcher (long-press an app → Edit → Ember): tapping an icon returns it.
 * Opened from the Ember app ("Browse all icons"): tapping shows the icon's name.
 */
public class PickActivity extends Activity {
    static final String EXTRA_BROWSE = "browse";
    private final List<View> cells = new ArrayList<>();
    private final List<String> labels = new ArrayList<>();
    private TextView count;

    @Override
    protected void onCreate(Bundle b) {
        super.onCreate(b);
        boolean browse = getIntent().getBooleanExtra(EXTRA_BROWSE, false);
        boolean dark = (getResources().getConfiguration().uiMode & Configuration.UI_MODE_NIGHT_MASK) == Configuration.UI_MODE_NIGHT_YES;
        int fg = dark ? 0xFFF2F2F4 : 0xFF1C1E24, muted = dark ? 0xFFA0A0A8 : 0xFF5A5C66, bg = dark ? 0xFF111114 : 0xFFF5F3F1;
        float dp = getResources().getDisplayMetrics().density;
        int pad = (int) (12 * dp);

        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setBackgroundColor(bg);
        root.setFitsSystemWindows(true);
        root.setPadding(pad, pad, pad, 0);

        TextView title = new TextView(this);
        title.setText(browse ? "All Ember icons" : getString(R.string.pick_title));
        title.setTextSize(22);
        title.setTextColor(fg);
        title.setTypeface(android.graphics.Typeface.DEFAULT_BOLD);
        root.addView(title);
        count = new TextView(this);
        count.setTextColor(muted);
        count.setTextSize(13);
        root.addView(count);

        EditText search = new EditText(this);
        search.setHint("Search icons");
        search.setSingleLine(true);
        search.setTextColor(fg);
        search.setHintTextColor(muted);
        root.addView(search);

        int cols = Math.max(4, Math.round(getResources().getDisplayMetrics().widthPixels / dp / 92f));
        GridLayout grid = new GridLayout(this);
        grid.setColumnCount(cols);
        int size = (getResources().getDisplayMetrics().widthPixels - 2 * pad) / cols;
        for (String n : Pack.drawables(this)) {
            int id = Pack.id(this, n);
            if (id == 0) continue;
            String label = n.replace("ember_", "").replace('_', ' ');
            LinearLayout cell = new LinearLayout(this);
            cell.setOrientation(LinearLayout.VERTICAL);
            cell.setGravity(Gravity.CENTER_HORIZONTAL);
            ImageView iv = new ImageView(this);
            iv.setImageResource(id);
            int p = (int) (8 * dp);
            iv.setPadding(p, p, p, p / 2);
            cell.addView(iv, new LinearLayout.LayoutParams(size, size - (int) (18 * dp)));
            TextView t = new TextView(this);
            t.setText(label);
            t.setTextSize(11);
            t.setTextColor(muted);
            t.setSingleLine(true);
            t.setEllipsize(android.text.TextUtils.TruncateAt.END);
            t.setGravity(Gravity.CENTER);
            cell.addView(t, new LinearLayout.LayoutParams(size, (int) (18 * dp)));
            cell.setContentDescription(label);
            cell.setOnClickListener(v -> {
                if (browse) Toast.makeText(this, label, Toast.LENGTH_SHORT).show();
                else pick(id);
            });
            grid.addView(cell, new GridLayout.LayoutParams(new android.view.ViewGroup.LayoutParams(size, size)));
            cells.add(cell);
            labels.add(label.toLowerCase(Locale.ROOT));
        }
        count.setText(cells.size() + " icons");

        search.addTextChangedListener(new TextWatcher() {
            @Override public void beforeTextChanged(CharSequence s, int a, int b2, int c) { }
            @Override public void onTextChanged(CharSequence s, int a, int b2, int c) { }
            @Override public void afterTextChanged(Editable e) {
                String q = e.toString().trim().toLowerCase(Locale.ROOT);
                int shown = 0;
                for (int i = 0; i < cells.size(); i++) {
                    boolean on = q.isEmpty() || labels.get(i).contains(q);
                    cells.get(i).setVisibility(on ? View.VISIBLE : View.GONE);
                    if (on) shown++;
                }
                count.setText(q.isEmpty() ? cells.size() + " icons" : shown + " of " + cells.size() + " icons");
            }
        });

        ScrollView sv = new ScrollView(this);
        sv.addView(grid);
        root.addView(sv, new LinearLayout.LayoutParams(-1, 0, 1));
        setContentView(root);
    }

    private void pick(int id) {
        Intent r = new Intent();
        Bitmap bm = BitmapFactory.decodeResource(getResources(), id);
        if (bm != null) {
            // Keep the Binder transaction small: launchers only need a launcher-sized icon.
            if (bm.getWidth() > 192) bm = Bitmap.createScaledBitmap(bm, 192, 192 * bm.getHeight() / bm.getWidth(), true);
            r.putExtra("icon", bm);
        }
        r.putExtra(Intent.EXTRA_SHORTCUT_ICON_RESOURCE, Intent.ShortcutIconResource.fromContext(this, id));
        r.setData(android.net.Uri.parse("android.resource://" + getPackageName() + "/" + id));
        setResult(RESULT_OK, r);
        finish();
    }
}
