package np.com.santoshkumaradhikari.radio;

import android.app.AlarmManager;
import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.content.Context;
import android.content.Intent;
import android.os.Build;

import java.util.ArrayList;
import java.util.Calendar;
import java.util.List;
import java.util.TimeZone;

/**
 * Good-morning notification at 7:00 (Nepal time, or the phone's time): today's Nepali date and tithi,
 * today's and tomorrow's festivals and holidays, and the person's own saved days (birthdays and anniversaries
 * saved on the Patro page, "My days").
 */
public final class MorningNotify {
    static final int NOTE_ID = 9;
    static final String CH = "morning";
    public static final String A_MORNING = "np.radio.MORNING";
    static final TimeZone NPT = TimeZone.getTimeZone("Asia/Kathmandu");

    static boolean on(Context c) { return Patro.prefs(c).getBoolean("morning_notif", true); }
    static boolean nepalTime(Context c) { return Patro.prefs(c).getBoolean("morning_np", true); }
    static int hour(Context c) { return Math.max(4, Math.min(10, Patro.prefs(c).getInt("morning_hour", 7))); }

    /** The next 7:00 (in Nepal time or the phone's own time) in milliseconds. */
    static long nextAt(Context c, long now) {
        Calendar cal = Calendar.getInstance(nepalTime(c) ? NPT : TimeZone.getDefault());
        cal.setTimeInMillis(now);
        cal.set(Calendar.HOUR_OF_DAY, hour(c));
        cal.set(Calendar.MINUTE, 0);
        cal.set(Calendar.SECOND, 0);
        cal.set(Calendar.MILLISECOND, 0);
        if (cal.getTimeInMillis() <= now + 5000) cal.add(Calendar.DAY_OF_MONTH, 1);
        return cal.getTimeInMillis();
    }

    static PendingIntent pending(Context c) {
        Intent i = new Intent(c, DateReceiver.class).setAction(A_MORNING);
        int fl = PendingIntent.FLAG_UPDATE_CURRENT | (Build.VERSION.SDK_INT >= 23 ? PendingIntent.FLAG_IMMUTABLE : 0);
        return PendingIntent.getBroadcast(c, 42, i, fl);
    }

    /** Sets (or clears) tomorrow's alarm. Exact when Android allows it, so it comes at 7:00 and not later. */
    public static void schedule(Context c) {
        try {
            Context ac = c.getApplicationContext();
            AlarmManager am = (AlarmManager) ac.getSystemService(Context.ALARM_SERVICE);
            PendingIntent pi = pending(ac);
            if (!on(ac)) { am.cancel(pi); return; }
            long at = nextAt(ac, System.currentTimeMillis());
            if (Build.VERSION.SDK_INT >= 31 && !am.canScheduleExactAlarms()) am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, at, pi);
            else if (Build.VERSION.SDK_INT >= 23) am.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, at, pi);
            else am.setExact(AlarmManager.RTC_WAKEUP, at, pi);
        } catch (Throwable e) { CrashLog.note(c, "morning alarm: " + e); }
    }

    /** Today's day number in the calendar, for the place the notification is set to. */
    static int today(Context c, Patro p) {
        return p.todayIn(nepalTime(c) ? NPT : TimeZone.getDefault());
    }

    /** Saved days ("My days" on the Patro page) that fall on day n. */
    static List<String> myDays(Context c, Patro p, int n) {
        List<String> out = new ArrayList<String>();
        String js = Patro.prefs(c).getString("my_days", "");
        if (js == null || js.length() < 2 || !p.inRange(n)) return out;
        try {
            int[] b = p.bs(n);
            org.json.JSONArray a = new org.json.JSONArray(js);
            for (int i = 0; i < a.length() && i < 200; i++) {
                org.json.JSONObject e = a.optJSONObject(i);
                if (e == null) continue;
                String t = e.optString("t", "");
                int y = e.optInt("y", 0), m = e.optInt("m", 0), d = e.optInt("d", 0);
                boolean yearly = e.optBoolean("yearly", true);
                if (t.length() == 0 || m < 1 || m > 12 || d < 1 || d > 32) continue;
                if (yearly ? b[0] < y : b[0] != y) continue;
                if (b[1] != m) continue;
                int last = p.monthLen(b[0], m);
                if (b[2] == Math.min(d, last)) out.add(t);
            }
        } catch (Throwable ignored) { }
        return out;
    }

    public static void show(Context c) {
        Context ac = c.getApplicationContext();
        if (!on(ac)) return;
        if (Build.VERSION.SDK_INT >= 33 && ac.checkSelfPermission("android.permission.POST_NOTIFICATIONS") != 0) return;
        try {
            NotificationManager nm = (NotificationManager) ac.getSystemService(Context.NOTIFICATION_SERVICE);
            nm.notify(NOTE_ID, build(ac));
        } catch (Throwable e) { CrashLog.note(c, "morning notification: " + e); }
    }

    static Notification build(Context c) {
        if (Build.VERSION.SDK_INT >= 26) {
            NotificationChannel ch = new NotificationChannel(CH, "Good morning: festivals and my days · बिहानको सूचना", NotificationManager.IMPORTANCE_DEFAULT);
            ch.setDescription("Every morning at 7: today's Nepali date, tithi, festivals, holidays and your saved days");
            ((NotificationManager) c.getSystemService(Context.NOTIFICATION_SERVICE)).createNotificationChannel(ch);
        }
        Patro p = Patro.get(c);
        int n = today(c, p);
        Notification.Builder b = Build.VERSION.SDK_INT >= 26 ? new Notification.Builder(c, CH) : new Notification.Builder(c);
        String title, text;
        StringBuilder big = new StringBuilder();
        if (p.inRange(n)) {
            title = "शुभ प्रभात · " + Patro.WEEK_NE[p.weekday(n)] + ", " + p.bsText(n);
            text = p.tithi(n) + " · " + p.adText(n);
            big.append(text);
            String ev = p.event(n, true);
            if (ev != null) big.append("\nआज: ").append(ev);
            else if (p.weekday(n) == 6) big.append("\nआज: शनिबार, साप्ताहिक बिदा");
            for (String m : myDays(c, p, n)) big.append("\n★ आज: ").append(m);
            List<String> st = DailyData.sait(c, p, n);
            for (String s : st) big.append("\n🪔 आज: ").append(s);
            if (!st.isEmpty()) big.append(" (नेपाल पञ्चाङ्ग निर्णायक विकास समिति)");
            if (p.inRange(n + 1)) {
                String tm = p.event(n + 1, true);
                if (tm != null) big.append("\nभोलि: ").append(tm);
                for (String m : myDays(c, p, n + 1)) big.append("\n★ भोलि: ").append(m);
                for (String s : DailyData.sait(c, p, n + 1)) big.append("\n🪔 भोलि: ").append(s);
            }
            List<Integer> up = p.upcoming(n + 2, 1);
            for (int k : up) if (k - n <= 10) big.append("\n").append(Patro.when(k - n)).append(": ").append(p.event(k, true));
            String fx = DailyData.forexText(c);
            if (fx != null) big.append("\n").append(fx);
            if (ev != null) text = ev + " · " + p.tithi(n);
        } else {
            title = "Nepali Patro";
            text = "Update the app for this year's calendar";
            big.append(text);
        }
        b.setSmallIcon(Res.id(c, "drawable", "ic_stat_date"))
                .setContentTitle(title)
                .setContentText(text)
                .setStyle(new Notification.BigTextStyle().bigText(big.toString()))
                .setAutoCancel(true)
                .setShowWhen(true)
                .setColor(0xFFC8102E)
                .setCategory("reminder")
                .setVisibility(Notification.VISIBILITY_PUBLIC)
                .setContentIntent(MainActivity.open(c, "patro", 43));
        return b.build();
    }
}
