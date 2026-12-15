package np.com.santoshkumaradhikari.ember;

import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.content.pm.ResolveInfo;
import android.content.res.XmlResourceParser;

import org.xmlpull.v1.XmlPullParser;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/** Reads the pack's own appfilter/drawable lists and compares them with the apps on this phone. */
final class Pack {
    private Pack() {}

    /** component flattened ("pkg/cls") -> drawable name */
    static Map<String, String> appfilter(Context c) {
        Map<String, String> m = new HashMap<>();
        try (XmlResourceParser x = c.getResources().getXml(R.xml.appfilter)) {
            for (int e = x.getEventType(); e != XmlPullParser.END_DOCUMENT; e = x.next()) {
                if (e == XmlPullParser.START_TAG && "item".equals(x.getName())) {
                    String comp = x.getAttributeValue(null, "component");
                    String d = x.getAttributeValue(null, "drawable");
                    if (comp != null && d != null && comp.startsWith("ComponentInfo{") && comp.endsWith("}")) {
                        m.put(comp.substring(14, comp.length() - 1), d);
                    }
                }
            }
        } catch (Exception ignored) { }
        return m;
    }

    static List<String> drawables(Context c) {
        List<String> out = new ArrayList<>();
        try (XmlResourceParser x = c.getResources().getXml(R.xml.drawable)) {
            for (int e = x.getEventType(); e != XmlPullParser.END_DOCUMENT; e = x.next()) {
                if (e == XmlPullParser.START_TAG && "item".equals(x.getName())) {
                    String d = x.getAttributeValue(null, "drawable");
                    if (d != null) out.add(d);
                }
            }
        } catch (Exception ignored) { }
        return out;
    }

    static int id(Context c, String drawable) {
        return c.getResources().getIdentifier(drawable, "drawable", c.getPackageName());
    }

    static final class App {
        final String label; final ComponentName cn; final String drawable;
        App(String label, ComponentName cn, String drawable) { this.label = label; this.cn = cn; this.drawable = drawable; }
    }

    /** Every launcher entry on the phone, themed ones first. */
    static List<App> installed(Context c) {
        PackageManager pm = c.getPackageManager();
        Map<String, String> filter = appfilter(c);
        Intent i = new Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER);
        List<ResolveInfo> ris = pm.queryIntentActivities(i, 0);
        List<App> out = new ArrayList<>();
        Set<String> seen = new HashSet<>();
        for (ResolveInfo ri : ris) {
            ComponentName cn = new ComponentName(ri.activityInfo.packageName, ri.activityInfo.name);
            if (cn.getPackageName().equals(c.getPackageName()) || !seen.add(cn.flattenToString())) continue;
            String key = cn.getPackageName() + "/" + cn.getClassName();
            out.add(new App(String.valueOf(ri.loadLabel(pm)), cn, filter.get(key)));
        }
        Collections.sort(out, (a, b) -> {
            if ((a.drawable == null) != (b.drawable == null)) return a.drawable == null ? 1 : -1;
            return a.label.compareToIgnoreCase(b.label);
        });
        return out;
    }
}
