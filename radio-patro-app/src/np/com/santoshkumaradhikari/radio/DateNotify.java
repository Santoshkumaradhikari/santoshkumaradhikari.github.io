package np.com.santoshkumaradhikari.radio;

import android.app.AlarmManager;
import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.content.Context;
import android.content.Intent;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Typeface;
import android.graphics.drawable.Icon;
import android.os.Build;
import android.text.SpannableStringBuilder;
import android.text.Spanned;
import android.text.style.ForegroundColorSpan;
import android.text.style.StyleSpan;
import android.view.View;
import android.widget.RemoteViews;

import java.util.List;

/**
 * Today's Nepali date as a quiet ongoing notification, refreshed at midnight.
 *
 * Collapsed (48dp): a small calendar tile with the day, weekday and full BS date, tithi and AD date
 * (today's festival in red when there is one).
 * Expanded (up to 252dp): big tile, BS date, weekday and AD date, tithi, today's festival or holiday,
 * this week as a strip of days (Saturdays and holidays in red, a dot on festival days),
 * how far into the month we are, and the next festivals with how many days to go.
 */
public final class DateNotify {
    static final int NOTE_ID = 8;
    static final String CH = "date";
    static final String A_TICK = "np.radio.DATE_TICK";

    /** Red that reads on both light and dark notification panels. */
    static final int RED = 0xFFE5374F;
    static final int WHITE = 0xFFFFFFFF;

    static final String[] WEEK_EN_LONG = {"Sunday", "Monday", "Tuesday", "Wednesday", "Thursday", "Friday", "Saturday"};
    static final String[] AD_MONTH_LONG = {"January", "February", "March", "April", "May", "June", "July", "August",
            "September", "October", "November", "December"};

    private DateNotify() { }

    public static void refresh(Context c) {
        Context ac = c.getApplicationContext();
        NotificationManager nm = (NotificationManager) ac.getSystemService(Context.NOTIFICATION_SERVICE);
        schedule(ac);
        if (!Patro.prefs(ac).getBoolean("date_notif", true)) { nm.cancel(NOTE_ID); return; }
        if (Build.VERSION.SDK_INT >= 33 && ac.checkSelfPermission("android.permission.POST_NOTIFICATIONS") != 0) return;
        nm.notify(NOTE_ID, build(ac));
    }

    /** Next refresh just after midnight (Nepal time or phone time, as chosen in Settings). */
    public static void schedule(Context c) {
        AlarmManager am = (AlarmManager) c.getSystemService(Context.ALARM_SERVICE);
        Intent i = new Intent(c, DateReceiver.class).setAction(A_TICK);
        int fl = PendingIntent.FLAG_UPDATE_CURRENT | (Build.VERSION.SDK_INT >= 23 ? PendingIntent.FLAG_IMMUTABLE : 0);
        PendingIntent pi = PendingIntent.getBroadcast(c, 41, i, fl);
        long at = System.currentTimeMillis() + Patro.msToMidnight(c);
        if (Build.VERSION.SDK_INT >= 23) am.setAndAllowWhileIdle(AlarmManager.RTC, at, pi);
        else am.set(AlarmManager.RTC, at, pi);
    }

    @SuppressWarnings("deprecation")
    public static Notification build(Context c) {
        if (Build.VERSION.SDK_INT >= 26) {
            NotificationChannel ch = new NotificationChannel(CH, "Today's Nepali date · आजको मिति", NotificationManager.IMPORTANCE_LOW);
            ch.setDescription("Shows today's Nepali date, tithi and coming festivals in the notification bar");
            ch.setShowBadge(false);
            ((NotificationManager) c.getSystemService(Context.NOTIFICATION_SERVICE)).createNotificationChannel(ch);
        }
        Patro p = Patro.get(c);
        int n = p.today(c);
        Notification.Builder b = Build.VERSION.SDK_INT >= 26 ? new Notification.Builder(c, CH) : new Notification.Builder(c);
        b.setOngoing(true).setShowWhen(false).setOnlyAlertOnce(true)
                .setColor(0xFFC8102E)
                .setVisibility(Notification.VISIBILITY_PUBLIC)
                .setContentIntent(MainActivity.open(c, "patro", 40));
        if (Build.VERSION.SDK_INT < 26) b.setPriority(Notification.PRIORITY_LOW);

        if (!p.inRange(n) || !p.inRange(n + 1)) {
            b.setSmallIcon(Res.id(c, "drawable", "ic_stat_date"))
                    .setContentTitle("Nepali Patro")
                    .setContentText("Update the app for this year's calendar");
            return b.build();
        }

        int[] bs = p.bs(n);
        int wd = p.weekday(n);
        int[] ad = p.ad(n);
        String tithi = p.tithi(n);
        String fest = p.event(n, true);
        boolean holiday = p.kind(n) == 'h';

        String title = Patro.WEEK_NE[wd] + " · " + p.bsText(n);
        String adLine = Patro.WEEK_EN[wd] + ", " + ad[2] + " " + Patro.AD_MONTH[ad[1] - 1] + " " + ad[0];
        String sub = (tithi.length() > 0 ? tithi + " · " : "") + adLine;

        if (Build.VERSION.SDK_INT >= 23) b.setSmallIcon(Icon.createWithBitmap(dayIcon(Patro.nd(bs[2]))));
        else b.setSmallIcon(Res.id(c, "drawable", "ic_stat_date"));

        // Plain text too: used by the lock screen on some phones, by smart watches and when custom views are off
        b.setContentTitle(title).setContentText(fest != null ? fest + " · " + sub : sub);

        RemoteViews small = smallView(c, p, n, bs, title, sub, fest);
        RemoteViews big = bigView(c, p, n, bs, wd, ad, tithi, fest, holiday);
        if (Build.VERSION.SDK_INT >= 24) {
            b.setStyle(new Notification.DecoratedCustomViewStyle());
            b.setCustomContentView(small);
            b.setCustomBigContentView(big);
            return b.build();
        }
        b.setContent(small);
        Notification nt = b.build();
        nt.bigContentView = big;
        return nt;
    }

    static RemoteViews smallView(Context c, Patro p, int n, int[] bs, String title, String sub, String fest) {
        RemoteViews v = new RemoteViews(c.getPackageName(), Res.id(c, "layout", "n_date_small"));
        v.setTextViewText(id(c, "n_tmon"), Patro.MONTH_NE[bs[1] - 1]);
        v.setTextViewText(id(c, "n_tday"), Patro.nd(bs[2]));
        v.setTextViewText(id(c, "n_title"), title);
        if (fest != null) {
            SpannableStringBuilder s = new SpannableStringBuilder(fest);
            s.setSpan(new ForegroundColorSpan(RED), 0, s.length(), Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
            s.setSpan(new StyleSpan(Typeface.BOLD), 0, s.length(), Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
            String tithi = p.tithi(n);
            if (tithi.length() > 0) s.append(" · ").append(tithi);
            v.setTextViewText(id(c, "n_sub"), s);
        } else {
            v.setTextViewText(id(c, "n_sub"), sub);
        }
        return v;
    }

    static final String[] CELL = {"n_c0", "n_c1", "n_c2", "n_c3", "n_c4", "n_c5", "n_c6"};
    static final String[] CELL_W = {"n_cw0", "n_cw1", "n_cw2", "n_cw3", "n_cw4", "n_cw5", "n_cw6"};
    static final String[] CELL_D = {"n_cd0", "n_cd1", "n_cd2", "n_cd3", "n_cd4", "n_cd5", "n_cd6"};
    static final String[] CELL_A = {"n_ca0", "n_ca1", "n_ca2", "n_ca3", "n_ca4", "n_ca5", "n_ca6"};
    static final String[] CELL_X = {"n_cx0", "n_cx1", "n_cx2", "n_cx3", "n_cx4", "n_cx5", "n_cx6"};
    static final String[] ROW = {"n_u0", "n_u1", "n_u2"};
    static final String[] ROW_X = {"n_ux0", "n_ux1", "n_ux2"};
    static final String[] ROW_D = {"n_ud0", "n_ud1", "n_ud2"};
    static final String[] ROW_N = {"n_un0", "n_un1", "n_un2"};
    static final String[] ROW_W = {"n_uw0", "n_uw1", "n_uw2"};

    static RemoteViews bigView(Context c, Patro p, int n, int[] bs, int wd, int[] ad, String tithi, String fest, boolean holiday) {
        RemoteViews v = new RemoteViews(c.getPackageName(), Res.id(c, "layout", "n_date_big"));
        v.setTextViewText(id(c, "n_tmon"), Patro.MONTH_NE[bs[1] - 1]);
        v.setTextViewText(id(c, "n_tday"), Patro.nd(bs[2]));
        v.setTextViewText(id(c, "n_title"), p.bsText(n));
        v.setTextViewText(id(c, "n_week"), Patro.WEEK_NE[wd] + " · " + WEEK_EN_LONG[wd] + ", " + ad[2] + " " + AD_MONTH_LONG[ad[1] - 1] + " " + ad[0]);
        v.setTextViewText(id(c, "n_tithi"), tithi.length() > 0 ? "तिथि: " + tithi : "");
        v.setViewVisibility(id(c, "n_tithi"), tithi.length() > 0 ? View.VISIBLE : View.GONE);

        // Today's festival or holiday
        if (fest != null) {
            v.setTextViewText(id(c, "n_today"), "आज: " + fest + (holiday ? " · सार्वजनिक बिदा" : ""));
            v.setViewVisibility(id(c, "n_today"), View.VISIBLE);
        } else if (wd == 6) {
            v.setTextViewText(id(c, "n_today"), "आज शनिबार · साप्ताहिक बिदा");
            v.setViewVisibility(id(c, "n_today"), View.VISIBLE);
        } else {
            v.setViewVisibility(id(c, "n_today"), View.GONE);
        }

        // This week, Sunday to Saturday, like the printed patro
        int start = n - wd;
        for (int k = 0; k < 7; k++) {
            int d = start + k;
            boolean ok = p.inRange(d);
            v.setViewVisibility(id(c, CELL[k]), ok ? View.VISIBLE : View.INVISIBLE);
            if (!ok) continue;
            int[] db = p.bs(d);
            int[] da = p.ad(d);
            v.setTextViewText(id(c, CELL_W[k]), Patro.WEEK_SHORT_NE[k]);
            v.setTextViewText(id(c, CELL_D[k]), Patro.nd(db[2]));
            v.setTextViewText(id(c, CELL_A[k]), db[2] == 1 ? Patro.MONTH_NE[db[1] - 1] : (da[2] == 1 ? Patro.AD_MONTH[da[1] - 1] : String.valueOf(da[2])));
            boolean hasEv = p.event(d, true) != null;
            if (d == n) {
                v.setInt(id(c, CELL[k]), "setBackgroundResource", Res.id(c, "drawable", "n_cell_today"));
                v.setTextColor(id(c, CELL_W[k]), WHITE);
                v.setTextColor(id(c, CELL_D[k]), WHITE);
                v.setTextColor(id(c, CELL_A[k]), WHITE);
                v.setImageViewResource(id(c, CELL_X[k]), Res.id(c, "drawable", "n_dot_white"));
            } else if (p.red(d)) {
                v.setTextColor(id(c, CELL_D[k]), RED);
                v.setTextColor(id(c, CELL_W[k]), RED);
            }
            v.setViewVisibility(id(c, CELL_X[k]), hasEv ? View.VISIBLE : View.INVISIBLE);
        }

        // How far into the month
        int len = p.monthLen(bs[0], bs[1]);
        int left = len - bs[2];
        v.setTextViewText(id(c, "n_month"), Patro.MONTH_NE[bs[1] - 1] + " " + Patro.nd(bs[2]) + "/" + Patro.nd(len)
                + (left > 0 ? " · महिना सकिन " + Patro.nd(left) + " दिन बाँकी" : " · महिनाको अन्तिम दिन")
                + " · " + Patro.MONTH_EN[bs[1] - 1] + " " + bs[2] + " of " + len);

        // Next festivals (today's is shown above)
        int rows = fest != null ? 2 : 3;
        List<Integer> up = p.upcoming(n + 1, rows);
        for (int k = 0; k < ROW.length; k++) {
            if (k >= up.size()) { v.setViewVisibility(id(c, ROW[k]), View.GONE); continue; }
            int d = up.get(k);
            int[] db = p.bs(d);
            v.setViewVisibility(id(c, ROW[k]), View.VISIBLE);
            v.setTextViewText(id(c, ROW_D[k]), Patro.MONTH_NE[db[1] - 1] + " " + Patro.nd(db[2]));
            v.setTextViewText(id(c, ROW_N[k]), p.event(d, true));
            v.setTextViewText(id(c, ROW_W[k]), Patro.when(d - n));
            boolean h = p.kind(d) == 'h';
            v.setViewVisibility(id(c, ROW_X[k]), h ? View.VISIBLE : View.INVISIBLE);
        }
        return v;
    }

    /** A view id by name (this app is built with Apktool, so there is no R class to compile against). */
    static int id(Context c, String name) { return Res.id(c, "id", name); }

    /** The day of the month as a status bar icon. */
    static Bitmap dayIcon(String day) {
        Bitmap bm = Bitmap.createBitmap(96, 96, Bitmap.Config.ARGB_8888);
        Canvas cv = new Canvas(bm);
        Paint pt = new Paint(Paint.ANTI_ALIAS_FLAG);
        pt.setColor(WHITE);
        pt.setTypeface(Typeface.DEFAULT_BOLD);
        pt.setTextAlign(Paint.Align.CENTER);
        pt.setTextSize(day.length() > 1 ? 66f : 84f);
        float w = pt.measureText(day);
        if (w > 92f) pt.setTextSize(pt.getTextSize() * 92f / w);
        float y = 48f - (pt.descent() + pt.ascent()) / 2f;
        cv.drawText(day, 48f, y, pt);
        return bm;
    }
}
