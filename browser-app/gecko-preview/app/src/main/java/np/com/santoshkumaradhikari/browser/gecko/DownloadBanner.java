// Copied from browser-app/src/.../DownloadBanner.java by tools/sync-shared.py. Edit the release file, then run the tool.
package np.com.santoshkumaradhikari.browser.gecko;

import android.app.Activity;
import android.app.DownloadManager;
import android.content.Intent;
import android.database.Cursor;
import android.graphics.drawable.GradientDrawable;
import android.os.Build;
import android.os.Handler;
import android.os.Looper;
import android.os.SystemClock;
import android.text.TextUtils;
import android.view.Gravity;
import android.view.View;
import android.widget.Button;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.ProgressBar;
import android.widget.TextView;

import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/** Foreground-only download card. It never owns, cancels, or opens a downloaded file. */
final class DownloadBanner {
    interface Gate { boolean allowed(); }
    interface Reader { Snapshot read(); }
    static final class Snapshot {
        final String name, detail;
        final int state, reason;
        final long done, total;
        Snapshot(String name,int state,long done,long total,int reason,String detail) {
            this.name=name;this.state=state;this.done=done;this.total=total;this.reason=reason;this.detail=detail;
        }
    }

    private final Activity activity;
    private final Gate gate;
    private final Handler ui = new Handler(Looper.getMainLooper());
    private final ExecutorService worker = Executors.newSingleThreadExecutor();
    private final Runnable next = this::poll;
    private Reader reader;
    private View card;
    private TextView name, detail;
    private ProgressBar bar;
    private String fallbackName;
    private long started, finishAt, rateAt, rateBase;
    private int generation;
    private boolean resumed, destroyed, querying;

    DownloadBanner(Activity a,Gate gate) { this.activity=a;this.gate=gate; }

    static Reader manager(DownloadManager manager,long id) {
        return () -> {
            try (Cursor c=manager.query(new DownloadManager.Query().setFilterById(id))) {
                if(c==null || !c.moveToFirst()) return null;
                return new Snapshot(c.getString(c.getColumnIndexOrThrow(DownloadManager.COLUMN_TITLE)),
                        c.getInt(c.getColumnIndexOrThrow(DownloadManager.COLUMN_STATUS)),
                        c.getLong(c.getColumnIndexOrThrow(DownloadManager.COLUMN_BYTES_DOWNLOADED_SO_FAR)),
                        c.getLong(c.getColumnIndexOrThrow(DownloadManager.COLUMN_TOTAL_SIZE_BYTES)),
                        c.getInt(c.getColumnIndexOrThrow(DownloadManager.COLUMN_REASON)), null);
            }
        };
    }

    void start(String filename,Reader source) {
        if (destroyed) return;
        dismiss();
        reader=source;fallbackName=filename;started=SystemClock.elapsedRealtime();rateAt=started;rateBase=0;
        refresh();
    }
    void resume() { resumed=true;refresh(); }
    void pause() { resumed=false;ui.removeCallbacks(next);detach(); }
    void destroy() { destroyed=true;dismiss();worker.shutdownNow(); }
    void refresh() {
        ui.removeCallbacks(next);
        if (!visible()) {detach();return;}
        if (finishAt > 0) {
            if (SystemClock.elapsedRealtime() >= finishAt) dismiss(); else ui.postAtTime(next,SystemClock.uptimeMillis()+finishAt-SystemClock.elapsedRealtime());
            return;
        }
        if (card == null) {
            mount();
            if (card != null) paint(new Snapshot(fallbackName,DownloadManager.STATUS_PENDING,0,-1,0,null));
        }
        poll();
    }
    private boolean visible() {
        return reader != null && resumed && !destroyed && !activity.isFinishing() && gate.allowed()
                && (Build.VERSION.SDK_INT < 24 || !activity.isInPictureInPictureMode());
    }
    private void poll() {
        if(!visible()) {detach();return;}
        if(finishAt > 0) {dismiss();return;}
        if(querying)return;
        Reader work=reader;int ticket=generation;querying=true;
        worker.execute(() -> {
            Snapshot result;
            try {result=work.read();} catch(RuntimeException ignored) {result=null;}
            final Snapshot snapshot=result;
            ui.post(() -> {
                querying=false;
                if(ticket!=generation || !visible()) {refresh();return;}
                long now=SystemClock.elapsedRealtime();
                Snapshot shown=snapshot;
                if(shown==null && now-started>=7000)
                    shown=new Snapshot(fallbackName,DownloadManager.STATUS_FAILED,-1,-1,0,"Progress unavailable · check Downloads");
                if(shown!=null) {
                    if(card==null)mount();
                    if(card!=null)paint(shown);
                    if(shown.state==DownloadManager.STATUS_FAILED || shown.state==DownloadManager.STATUS_SUCCESSFUL) {
                        finishAt=now+5200;ui.postDelayed(next,5200);return;
                    }
                }
                ui.postDelayed(next,400);
            });
        });
    }
    private void dismiss() {
        ++generation;reader=null;finishAt=0;ui.removeCallbacks(next);detach();
    }
    private void detach() {
        if(card!=null && card.getParent() instanceof FrameLayout) ((FrameLayout)card.getParent()).removeView(card);
        card=null;name=null;detail=null;bar=null;
    }
    private int dp(float n) {return Math.round(n*activity.getResources().getDisplayMetrics().density);}
    private void mount() {
        View root=activity.findViewById(android.R.id.content);
        if(!(root instanceof FrameLayout))return;
        LinearLayout box=new LinearLayout(activity);
        box.setOrientation(LinearLayout.VERTICAL);box.setPadding(dp(14),dp(10),dp(14),dp(7));
        GradientDrawable bg=new GradientDrawable();bg.setColor(0xff182333);bg.setCornerRadius(dp(15));bg.setStroke(dp(1),0xff557698);
        box.setBackground(bg);box.setElevation(dp(12));box.setClickable(true);
        name=new TextView(activity);name.setTextColor(0xfff4f8ff);name.setTextSize(15);
        name.setTypeface(null,android.graphics.Typeface.BOLD);name.setSingleLine(true);name.setEllipsize(TextUtils.TruncateAt.MIDDLE);
        detail=new TextView(activity);detail.setTextColor(0xffc9daec);detail.setTextSize(13);detail.setMaxLines(2);
        bar=new ProgressBar(activity,null,android.R.attr.progressBarStyleHorizontal);bar.setMax(100);
        bar.setProgressTintList(android.content.res.ColorStateList.valueOf(0xff80d9ff));
        bar.setIndeterminateTintList(android.content.res.ColorStateList.valueOf(0xff80d9ff));
        box.addView(name);box.addView(detail);box.addView(bar,new LinearLayout.LayoutParams(-1,dp(7)));
        LinearLayout actions=new LinearLayout(activity);actions.setGravity(Gravity.END);
        Button hide=new Button(activity,null,android.R.attr.borderlessButtonStyle);hide.setText("Hide");hide.setTextColor(0xffc9daec);
        hide.setOnClickListener(v -> dismiss());
        Button downloads=new Button(activity,null,android.R.attr.borderlessButtonStyle);downloads.setText("Downloads");downloads.setTextColor(0xff80d9ff);
        downloads.setOnClickListener(v -> { if(visible()) { dismiss();activity.startActivity(new Intent(activity,DownloadLibrary.class)); } });
        actions.addView(hide);actions.addView(downloads);box.addView(actions);
        int screen=activity.getResources().getDisplayMetrics().widthPixels;
        FrameLayout.LayoutParams p=new FrameLayout.LayoutParams(Math.min(dp(360),Math.max(dp(170),screen-dp(28))),-2,Gravity.BOTTOM|Gravity.END);
        p.setMargins(dp(10),0,dp(12),dp(62));
        ((FrameLayout)root).addView(box,p);card=box;
    }

    private void paint(Snapshot s) {
        name.setText(s.name==null||s.name.isEmpty()?fallbackName:s.name);
        String line=Downloads.bannerStatus(s.state,s.done,s.total,s.reason,s.detail);
        if (s.state == DownloadManager.STATUS_PAUSED) {
            rateAt = SystemClock.elapsedRealtime(); rateBase = Math.max(0, s.done);
            if (s.detail != null && !s.detail.isEmpty()) line = s.detail + " · " + Downloads.bytes(s.done) + (s.total > 0 ? " of " + Downloads.bytes(s.total) : "");
        }
        long elapsed = SystemClock.elapsedRealtime() - rateAt;
        if (s.state == DownloadManager.STATUS_RUNNING && elapsed >= 1000 && s.done > rateBase
                && Shields.prefs(activity).getBoolean("show_rate", true)) {
            long rate = (long) ((s.done - rateBase) * 1000.0 / elapsed);
            if (rate > 0) {
                line += " · avg " + Downloads.bytes(rate) + "/s";
                if (s.total > s.done) {
                    long seconds = 1 + (s.total - s.done - 1) / rate;
                    line += " · ~" + (seconds >= 60 ? (1 + (seconds - 1) / 60) + " min" : seconds + " s") + " left";
                }
            }
        }
        if (!line.contentEquals(detail.getText())) detail.setText(line);
        int percent=Downloads.percent(s.done,s.total);
        boolean saved=s.state==DownloadManager.STATUS_SUCCESSFUL;
        boolean running=s.state==DownloadManager.STATUS_PENDING || s.state==DownloadManager.STATUS_RUNNING;
        bar.setVisibility(s.state==DownloadManager.STATUS_FAILED ? View.GONE : View.VISIBLE);
        bar.setIndeterminate(running && percent<0);
        if(saved || percent>=0)bar.setProgress(saved?100:percent);
    }
}
