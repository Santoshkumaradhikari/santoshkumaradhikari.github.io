package np.com.santoshkumaradhikari.budbridge;

import android.app.PendingIntent;
import android.appwidget.AppWidgetManager;
import android.appwidget.AppWidgetProvider;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.widget.RemoteViews;

/** Home-screen widget: earbud and case battery at a glance. Tapping it opens the app. */
public class PodWidget extends AppWidgetProvider {
    private static String lastKey;

    @Override public void onUpdate(Context c, AppWidgetManager m, int[] ids) {
        lastKey = null;
        push(c, Hub.get(c).snapshot(), m, ids);
    }

    /** Called on every state change; redraws only when what the widget shows changed. */
    static void update(Context c, PodState s) {
        AppWidgetManager m = AppWidgetManager.getInstance(c);
        int[] ids = m.getAppWidgetIds(new ComponentName(c, PodWidget.class));
        if (ids.length == 0) return;
        String key = s.displayName() + s.left + s.right + s.caseLevel + s.leftCharging + s.rightCharging + s.caseCharging + s.caseStale + (s.source == PodState.Source.NONE);
        if (key.equals(lastKey)) return;
        lastKey = key;
        push(c, s, m, ids);
    }

    static String level(int v, boolean charging) {
        if (v == PodState.UNKNOWN) return "–";
        return v + "%" + (charging ? " ⚡" : "");
    }

    private static void push(Context c, PodState s, AppWidgetManager m, int[] ids) {
        RemoteViews v = new RemoteViews(c.getPackageName(), R.layout.widget_pods);
        boolean none = s.source == PodState.Source.NONE;
        v.setTextViewText(R.id.w_name, none ? "No earbuds nearby" : s.displayName());
        v.setTextViewText(R.id.w_left, level(s.left, s.leftCharging));
        v.setTextViewText(R.id.w_right, level(s.right, s.rightCharging));
        v.setTextViewText(R.id.w_case, level(s.caseStale ? PodState.UNKNOWN : s.caseLevel, s.caseCharging));
        PendingIntent pi = PendingIntent.getActivity(c, 50, new Intent(c, MainActivity.class), PendingIntent.FLAG_IMMUTABLE | PendingIntent.FLAG_UPDATE_CURRENT);
        v.setOnClickPendingIntent(R.id.w_root, pi);
        try { m.updateAppWidget(ids, v); } catch (RuntimeException ignored) { }
    }
}
