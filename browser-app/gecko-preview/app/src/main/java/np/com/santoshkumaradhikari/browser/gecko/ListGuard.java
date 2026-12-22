package np.com.santoshkumaradhikari.browser.gecko;

import android.content.Context;
import android.content.SharedPreferences;

import java.io.File;
import java.io.FileInputStream;
import java.util.ArrayList;
import java.util.List;

/**
 * Verified filter-list updates (0.3.42). Shields.fetch already checks each download (size, format, enough real rules)
 * and keeps the previous copy. ListGuard adds three more checks on top:
 *  1. Shrink guard: an update with less than 40% of the rules of the copy it replaces is treated as broken or
 *     tampered with; the previous copy comes back at once and updates for that list pause.
 *  2. Engine guard: if the Nepal Shield engine cannot be built from new lists, the lists that changed since the last
 *     engine that worked are rolled back the same way.
 *  3. Fingerprint: the SHA-256 of every list in use is recorded and shown in Shields, so you can compare it with the
 *     source.
 * Filter list authors (EasyList, uBlock Origin, AdGuard, Brave…) do not sign their lists, so the app cannot check an
 * author's signature; these checks stop broken, truncated or swapped downloads from replacing a working list.
 */
final class ListGuard {
    private ListGuard() { }

    /** After any download: refuse updates that shrank too much, then fingerprint every list. Returns rolled-back ids. */
    static synchronized List<String> check(Context c) {
        List<String> rolled = new ArrayList<>();
        SharedPreferences p = Shields.prefs(c);
        for (String[] l : Shields.LISTS) {
            String id = l[0];
            try {
                File cur = Shields.file(c, id), prev = Shields.previous(c, id);
                if (!cur.isFile()) continue;
                long at = p.getLong("at_" + id, 0);
                if (at == p.getLong("guard_at_" + id, -1) && p.contains("sha_" + id)) continue;   // nothing new
                int now = ListRules.rules(new FileInputStream(cur));
                if (prev.isFile()) {
                    int before = ListRules.rules(new FileInputStream(prev));
                    if (ListRules.shrankTooMuch(before, now) && Shields.undo(c, id)) {
                        p.edit().putString("err_" + id, "Update refused: " + now + " rules instead of " + before + ". Previous copy restored.")
                                .putString("guard_" + id, "rolled back").apply();
                        rolled.add(id);
                        cur = Shields.file(c, id);
                        now = ListRules.rules(new FileInputStream(cur));
                        at = p.getLong("at_" + id, 0);
                    }
                }
                p.edit().putString("sha_" + id, ListRules.sha256(new FileInputStream(cur))).putInt("rules_" + id, now)
                        .putLong("guard_at_" + id, at).apply();
            } catch (Throwable e) { CrashLog.note(c, "list check " + id + ": " + e.getClass().getSimpleName()); }
        }
        return rolled;
    }

    /**
     * The engine could not be built: roll back every list whose file changed since the last engine that worked.
     * good and bad are NepalShield signatures: "engine|id=length:mtime|…".
     */
    static synchronized List<String> engineFailed(Context c, String good, List<String[]> inputs) {
        List<String> rolled = new ArrayList<>();
        if (good == null || good.isEmpty()) return rolled;
        for (String[] x : inputs) {
            if (good.contains("|" + x[0] + "=" + x[2])) continue;          // unchanged since it last worked
            if (Shields.previous(c, x[0]).isFile() && Shields.undo(c, x[0])) {
                Shields.prefs(c).edit().putString("err_" + x[0], "Update refused: the ad-blocking engine could not use it. Previous copy restored.")
                        .putString("guard_" + x[0], "rolled back").apply();
                rolled.add(x[0]);
            }
        }
        return rolled;
    }
}
