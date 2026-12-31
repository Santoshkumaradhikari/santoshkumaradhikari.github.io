package np.com.santoshkumaradhikari.ember;

import android.app.Activity;
import android.app.WallpaperManager;
import android.appwidget.AppWidgetManager;
import android.content.ActivityNotFoundException;
import android.content.ClipData;
import android.content.ClipboardManager;
import android.content.ComponentName;
import android.content.Intent;
import android.content.res.Configuration;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.view.Gravity;
import android.view.View;
import android.widget.Button;
import android.widget.GridLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;

import java.io.InputStream;
import java.util.List;

public class MainActivity extends Activity {
    static final String THEME_PARK = "com.samsung.android.themedesigner";
    static final String GOOD_LOCK = "com.samsung.android.goodlock";
    static final int ACCENT = 0xFFE0243A;

    private boolean dark;
    private float dp;
    private int fg, muted, card, line;
    private LinearLayout col;
    private TextView coverage;
    private LinearLayout missingBox;

    @Override
    protected void onCreate(Bundle b) {
        super.onCreate(b);
        dp = getResources().getDisplayMetrics().density;
        dark = (getResources().getConfiguration().uiMode & Configuration.UI_MODE_NIGHT_MASK) == Configuration.UI_MODE_NIGHT_YES;
        fg = dark ? 0xFFF2F2F4 : 0xFF1C1E24;
        muted = dark ? 0xFFA9ABB3 : 0xFF5E626C;
        card = dark ? 0xFF1C1C20 : 0xFFFFFFFF;
        line = dark ? 0xFF2A2A30 : 0xFFE7E3DF;

        ScrollView sv = new ScrollView(this);
        sv.setFitsSystemWindows(true);
        col = new LinearLayout(this);
        col.setOrientation(LinearLayout.VERTICAL);
        int p = px(16);
        col.setPadding(p, px(20), p, px(32));
        sv.addView(col);
        setContentView(sv);

        hero();
        preview();
        applyCard();
        wallpaperCard();
        coloursCard();
        lockCard();
        coverageCard();
        note();
    }

    @Override
    protected void onResume() {
        super.onResume();
        refreshCoverage();
    }

    // ---------- sections ----------

    private void hero() {
        LinearLayout row = new LinearLayout(this);
        row.setGravity(Gravity.CENTER_VERTICAL);
        ImageView iv = new ImageView(this);
        iv.setImageResource(R.mipmap.ic_launcher);
        row.addView(iv, new LinearLayout.LayoutParams(px(64), px(64)));
        LinearLayout t = new LinearLayout(this);
        t.setOrientation(LinearLayout.VERTICAL);
        t.setPadding(px(14), 0, 0, 0);
        TextView h = text("Ember", 30, fg, true);
        h.setTypeface(Typeface.create("sans-serif-light", Typeface.NORMAL));
        t.addView(h);
        t.addView(text("A clean, red-accent look for your Galaxy", 15, muted, false));
        row.addView(t);
        col.addView(row);
    }

    private void preview() {
        GridLayout g = new GridLayout(this);
        g.setColumnCount(6);
        String[] show = {"ember_phone", "ember_messages", "ember_camera", "ember_gallery", "ember_settings", "ember_clock",
                "ember_calendar", "ember_browser", "ember_store", "ember_notes", "ember_weather", "ember_files"};
        int w = (getResources().getDisplayMetrics().widthPixels - px(32) - px(24)) / 6;
        for (String n : show) {
            ImageView iv = new ImageView(this);
            iv.setImageResource(Pack.id(this, n));
            int ip = px(5);
            iv.setPadding(ip, ip, ip, ip);
            g.addView(iv, new GridLayout.LayoutParams(new android.view.ViewGroup.LayoutParams(w, w)));
        }
        LinearLayout c = card(null);
        c.addView(g);
        c.addView(text(Pack.drawables(this).size() + " original icons · light and dark wallpapers · clock widget", 13, muted, false));
    }

    private void applyCard() {
        LinearLayout c = card("1  Apply the icons");
        steps(c,
                "Install Good Lock from the Galaxy Store, then open it and install Theme Park from its list.",
                "In Theme Park open the Icon tab and tap Create new.",
                "Choose Icon pack (shown as \"Icon pack\" or \"Downloaded\"), pick Ember Icons, then tap Apply.",
                "Apps without an Ember drawing keep their own icon. The list at the bottom shows which ones.");
        boolean hasTp = installed(THEME_PARK), hasGl = installed(GOOD_LOCK);
        if (hasTp) {
            c.addView(button("Open Theme Park", true, v -> launch(THEME_PARK)));
        } else if (hasGl) {
            c.addView(button("Open Good Lock", true, v -> launch(GOOD_LOCK)));
        } else {
            c.addView(button("Get Good Lock (Galaxy Store)", true, v -> store(GOOD_LOCK)));
        }
        c.addView(text("Using Nova, Lawnchair or another launcher instead? Pick Ember Icons in its Icon pack setting.", 13, muted, false));
    }

    private void wallpaperCard() {
        LinearLayout c = card("2  Wallpaper");
        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.addView(wallColumn(R.drawable.ember_wall_light, "Light"), new LinearLayout.LayoutParams(0, -2, 1));
        View gap = new View(this);
        row.addView(gap, new LinearLayout.LayoutParams(px(12), 1));
        row.addView(wallColumn(R.drawable.ember_wall_dark, "Dark"), new LinearLayout.LayoutParams(0, -2, 1));
        c.addView(row);
    }

    private LinearLayout wallColumn(int res, String name) {
        LinearLayout v = new LinearLayout(this);
        v.setOrientation(LinearLayout.VERTICAL);
        ImageView iv = new ImageView(this);
        iv.setImageResource(res);
        iv.setScaleType(ImageView.ScaleType.CENTER_CROP);
        iv.setClipToOutline(true);
        GradientDrawable bg = new GradientDrawable();
        bg.setCornerRadius(px(14));
        iv.setBackground(bg);
        iv.setContentDescription(name + " wallpaper");
        v.addView(iv, new LinearLayout.LayoutParams(-1, px(220)));
        v.addView(button(name + ": both screens", true, x -> setWall(res, WallpaperManager.FLAG_SYSTEM | WallpaperManager.FLAG_LOCK)));
        v.addView(button("Home only", false, x -> setWall(res, WallpaperManager.FLAG_SYSTEM)));
        v.addView(button("Lock only", false, x -> setWall(res, WallpaperManager.FLAG_LOCK)));
        return v;
    }

    private void coloursCard() {
        LinearLayout c = card("3  Colours, quick panel and keyboard");
        steps(c,
                "Easiest: set an Ember wallpaper first, then Settings → Wallpaper and style → Colour palette and pick the reddest palette. One UI tints menus, toggles and the quick panel from it.",
                "For exact colours: Theme Park → Theme → Create new. Tap a colour, choose custom and type a value from below. Tap a value to copy it.",
                "Theme Park → Keyboard → Create new to give Samsung Keyboard the same colours.",
                "Settings → Display → Dark mode → Turn on as scheduled, so it switches between light and dark by itself.");
        String[][] sw = {
                {"Accent", "#E0243A"}, {"Accent, light", "#FF5A5F"}, {"Light background", "#F5F3F1"},
                {"Light card", "#FFFFFF"}, {"Dark background", "#111114"}, {"Dark card", "#1C1C20"},
                {"Text on light", "#1C1E24"}, {"Text on dark", "#F2F2F4"}};
        for (String[] s : sw) c.addView(swatch(s[0], s[1]));
    }

    private void lockCard() {
        LinearLayout c = card("4  Lock screen and clock");
        steps(c,
                "Long-press the lock screen (or Settings → Lock screen and AOD → Lock screen) and tap Edit.",
                "Tap the clock. Pick the plainest thin-number style and set its colour to white, or to red #E0243A.",
                "Remove the extra lock-screen shortcuts and widgets you don't use, to keep it clean.",
                "Always On Display: pick a thin digital clock and the same red.");
        c.addView(text("For the home screen there is the Ember clock widget: thin numbers, hours in white and minutes in red.", 14, fg, false));
        c.addView(button("Add the Ember clock to home screen", true, v -> pinClock()));
    }

    private void coverageCard() {
        LinearLayout c = card("Apps on this phone");
        coverage = text("", 14, fg, false);
        c.addView(coverage);
        missingBox = new LinearLayout(this);
        missingBox.setOrientation(LinearLayout.VERTICAL);
        c.addView(missingBox);
        c.addView(button("Browse all Ember icons", true, v -> startActivity(new Intent(this, PickActivity.class).putExtra(PickActivity.EXTRA_BROWSE, true))));
        c.addView(text("Icon requests can reveal which apps you use. Review and select only the apps you want to disclose; nothing is selected by default.",13,muted,false));
        c.addView(button("Review and copy missing icons", false, v -> copyMissing(false)));
        c.addView(button("Review and share icon request", false, v -> copyMissing(true)));
    }

    private void note() {
        TextView t = text("Ember is an original design. It is inspired by clean, minimal Android looks and is not made by or affiliated with OnePlus, OPPO or Samsung.", 12, muted, false);
        t.setPadding(px(4), px(16), px(4), 0);
        col.addView(t);
    }

    // ---------- actions ----------

    private void refreshCoverage() {
        if (coverage == null) return;
        coverage.setText("Checking the apps on this phone…");
        // Reading every app's label can take a moment on phones with many apps: do it off the main thread.
        new Thread(() -> {
            List<Pack.App> apps = Pack.installed(this);
            new Handler(Looper.getMainLooper()).post(() -> { if (!isFinishing()) showCoverage(apps); });
        }).start();
    }

    private void showCoverage(List<Pack.App> apps) {
        int themed = 0;
        for (Pack.App a : apps) if (a.drawable != null) themed++;
        coverage.setText(themed + " of " + apps.size() + " apps have an Ember icon. The others keep their own icon.");
        missingBox.removeAllViews();
        int shown = 0;
        for (Pack.App a : apps) {
            if (a.drawable != null) continue;
            if (shown++ >= 40) break;
            missingBox.addView(text("· " + a.label, 13, muted, false));
        }
    }

    private void copyMissing(boolean share) {
        // Resolve installed apps on a worker, and disclose only the entries chosen in this dialog.
        new Thread(()->{
            java.util.ArrayList<Pack.App> missing=new java.util.ArrayList<>();
            try{for(Pack.App a:Pack.installed(this))if(a.drawable==null)missing.add(a);}
            catch(RuntimeException ex){runOnUiThread(()->toast("Couldn't read the app list."));return;}
            runOnUiThread(()->{
                if(isFinishing()||isDestroyed())return;
                if(missing.isEmpty()){toast("No missing icons found.");return;}
                String[] labels=new String[missing.size()];boolean[] chosen=new boolean[missing.size()];
                for(int j=0;j<missing.size();j++){Pack.App a=missing.get(j);labels[j]=a.label+"\n"+a.cn.getPackageName()+"/"+a.cn.getClassName();}
                android.app.AlertDialog dialog=new android.app.AlertDialog.Builder(this)
                        .setTitle("Choose app details to disclose")
                        .setMultiChoiceItems(labels,chosen,(d,i,on)->chosen[i]=on)
                        .setNegativeButton("Cancel",null)
                        .setNeutralButton("Select all",null)
                        .setPositiveButton(share?"Share selected":"Copy selected",null).create();
                dialog.setOnShowListener(v->{
                    dialog.getButton(android.app.AlertDialog.BUTTON_NEUTRAL).setOnClickListener(w->{
                        boolean all=true;for(boolean b0:chosen)if(!b0){all=false;break;}
                        for(int j=0;j<chosen.length;j++){chosen[j]=!all;dialog.getListView().setItemChecked(j,!all);}
                        dialog.getButton(android.app.AlertDialog.BUTTON_NEUTRAL).setText(all?"Select all":"Clear all");
                    });
                    dialog.getButton(android.app.AlertDialog.BUTTON_POSITIVE).setOnClickListener(w->{
                        String[] names=new String[missing.size()],components=new String[missing.size()];
                        for(int j=0;j<missing.size();j++){Pack.App app=missing.get(j);names[j]=app.label;components[j]=app.cn.getPackageName()+"/"+app.cn.getClassName();}
                        String request;
                        try{request=IconRequest.build(names,components,chosen);}
                        catch(IllegalArgumentException ex){toast("Too many details. Select a smaller list.");return;}
                        if(request==null){toast("Select at least one app, or Cancel.");return;}
                        dialog.dismiss();
                        if(share){
                            Intent send=new Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_SUBJECT,"Ember Icons: icon request")
                                    .putExtra(Intent.EXTRA_TEXT,request);
                            try{startActivity(Intent.createChooser(send,"Share selected app details"));}catch(ActivityNotFoundException e){toast("No app to share with");}
                        }else{
                            ClipboardManager cm=getSystemService(ClipboardManager.class);
                            ClipData clip=ClipData.newPlainText("Ember selected missing icons",request);
                            if(Build.VERSION.SDK_INT>=33){android.os.PersistableBundle extras=new android.os.PersistableBundle();
                                extras.putBoolean("android.content.extra.IS_SENSITIVE",true);clip.getDescription().setExtras(extras);}
                            if(cm!=null)cm.setPrimaryClip(clip);
                            if(Build.VERSION.SDK_INT<33)toast("Copied selected app details");
                        }
                    });
                });
                dialog.show();
            });
        }).start();
    }

    private void setWall(int res, int which) {
        toast("Setting wallpaper…");
        new Thread(() -> {
            String msg;
            try (InputStream in = getResources().openRawResource(res)) {
                WallpaperManager.getInstance(this).setStream(in, null, true, which);
                msg = "Wallpaper set";
            } catch (Exception e) {
                msg = "Couldn't set the wallpaper: " + e.getMessage();
            }
            String m = msg;
            new Handler(Looper.getMainLooper()).post(() -> toast(m));
        }).start();
    }

    private void pinClock() {
        AppWidgetManager m = getSystemService(AppWidgetManager.class);
        if (m != null && m.isRequestPinAppWidgetSupported()) {
            m.requestPinAppWidget(new ComponentName(this, ClockWidget.class), null, null);
        } else {
            toast("Long-press the home screen → Widgets → Ember Icons → Ember clock");
        }
    }

    private boolean installed(String pkg) {
        try { getPackageManager().getPackageInfo(pkg, 0); return true; } catch (Exception e) { return false; }
    }

    private void launch(String pkg) {
        Intent i = getPackageManager().getLaunchIntentForPackage(pkg);
        if (i != null) startActivity(i); else store(pkg);
    }

    private void store(String pkg) {
        try {
            startActivity(new Intent(Intent.ACTION_VIEW, Uri.parse("samsungapps://ProductDetail/" + pkg)));
        } catch (ActivityNotFoundException e) {
            try {
                startActivity(new Intent(Intent.ACTION_VIEW, Uri.parse("https://galaxystore.samsung.com/detail/" + pkg)));
            } catch (ActivityNotFoundException e2) { toast("Galaxy Store isn't available"); }
        }
    }

    // ---------- views ----------

    private LinearLayout card(String title) {
        LinearLayout c = new LinearLayout(this);
        c.setOrientation(LinearLayout.VERTICAL);
        GradientDrawable bg = new GradientDrawable();
        bg.setColor(card);
        bg.setCornerRadius(px(24));
        bg.setStroke(Math.max(1, px(1) / 2), line);
        c.setBackground(bg);
        c.setPadding(px(18), px(16), px(18), px(16));
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-1, -2);
        lp.topMargin = px(14);
        col.addView(c, lp);
        if (title != null) {
            TextView t = text(title, 18, fg, true);
            t.setPadding(0, 0, 0, px(6));
            c.addView(t);
        }
        return c;
    }

    private void steps(LinearLayout c, String... s) {
        for (int i = 0; i < s.length; i++) {
            LinearLayout row = new LinearLayout(this);
            TextView n = text(String.valueOf(i + 1), 13, Color.WHITE, true);
            n.setGravity(Gravity.CENTER);
            GradientDrawable d = new GradientDrawable();
            d.setShape(GradientDrawable.OVAL);
            d.setColor(ACCENT);
            n.setBackground(d);
            LinearLayout.LayoutParams nl = new LinearLayout.LayoutParams(px(22), px(22));
            nl.topMargin = px(2);
            row.addView(n, nl);
            TextView t = text(s[i], 14, fg, false);
            t.setPadding(px(10), 0, 0, 0);
            row.addView(t, new LinearLayout.LayoutParams(0, -2, 1));
            row.setPadding(0, px(5), 0, px(5));
            c.addView(row);
        }
    }

    private View swatch(String name, String hex) {
        LinearLayout row = new LinearLayout(this);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setPadding(0, px(6), 0, px(6));
        View chip = new View(this);
        GradientDrawable d = new GradientDrawable();
        d.setColor(Color.parseColor(hex));
        d.setCornerRadius(px(10));
        d.setStroke(px(1), line);
        chip.setBackground(d);
        row.addView(chip, new LinearLayout.LayoutParams(px(32), px(32)));
        TextView t = text(name, 14, fg, false);
        t.setPadding(px(12), 0, 0, 0);
        row.addView(t, new LinearLayout.LayoutParams(0, -2, 1));
        TextView h = text(hex, 14, muted, false);
        h.setTypeface(Typeface.MONOSPACE);
        row.addView(h);
        row.setOnClickListener(v -> {
            getSystemService(ClipboardManager.class).setPrimaryClip(ClipData.newPlainText(name, hex));
            if (Build.VERSION.SDK_INT < 33) toast(hex + " copied");
        });
        return row;
    }

    private Button button(String label, boolean primary, View.OnClickListener l) {
        Button b = new Button(this);
        b.setText(label);
        b.setAllCaps(false);
        b.setTextSize(14);
        b.setTextColor(primary ? Color.WHITE : (dark ? 0xFFFF7A80 : ACCENT));
        GradientDrawable bg = new GradientDrawable();
        bg.setCornerRadius(px(999));
        if (primary) bg.setColor(ACCENT); else { bg.setColor(Color.TRANSPARENT); bg.setStroke(px(1), line); }
        b.setBackground(bg);
        b.setStateListAnimator(null);
        b.setOnClickListener(l);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-1, px(44));
        lp.topMargin = px(8);
        b.setLayoutParams(lp);
        return b;
    }

    private TextView text(String s, float sp, int color, boolean bold) {
        TextView t = new TextView(this);
        t.setText(s);
        t.setTextSize(sp);
        t.setTextColor(color);
        t.setLineSpacing(0, 1.15f);
        if (bold) t.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL));
        return t;
    }

    private void toast(String s) { Toast.makeText(this, s, Toast.LENGTH_SHORT).show(); }

    private int px(int v) { return Math.round(v * dp); }
}
