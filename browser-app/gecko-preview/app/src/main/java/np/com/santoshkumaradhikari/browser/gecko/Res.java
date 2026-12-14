// Copied from browser-app/src/.../Res.java by tools/sync-shared.py. Edit the release file, then run the tool.
package np.com.santoshkumaradhikari.browser.gecko;

import android.content.Context;

import java.util.HashMap;
import java.util.Map;

/** Looks up resource ids by name (the resources are compiled by apktool, so there is no R class). */
public final class Res {
    private static final Map<String, Integer> cache = new HashMap<String, Integer>();

    public static synchronized int id(Context c, String type, String name) {
        String k = type + "/" + name;
        Integer v = cache.get(k);
        if (v == null) {
            v = c.getResources().getIdentifier(name, type, c.getPackageName());
            cache.put(k, v);
        }
        return v;
    }
}
