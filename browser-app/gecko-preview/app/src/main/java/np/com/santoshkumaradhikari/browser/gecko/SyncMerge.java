package np.com.santoshkumaradhikari.browser.gecko;

import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * How two copies of a synced list come together. Pure Java, tested on a computer.
 *
 * Every entry has a key (a page address, or a setting's name), a value (a title, or a setting's value), the time it
 * last changed, and whether it was deleted. For each key the newest change wins; on the same millisecond a deletion
 * wins, so something removed on one phone does not come back from another. Deletions are kept as small markers for
 * 90 days so every phone can learn about them, then forgotten.
 */
final class SyncMerge {
    private SyncMerge() { }

    static final long KEEP_DELETED_MS = 90L * 86400000L;

    static final class Item {
        final String key, value;
        final long t;
        final boolean gone;
        Item(String key, String value, long t, boolean gone) {
            this.key = key; this.value = value == null ? "" : value; this.t = t; this.gone = gone;
        }
        boolean same(Item o) { return o != null && key.equals(o.key) && value.equals(o.value) && t == o.t && gone == o.gone; }
    }

    static Map<String, Item> merge(Map<String, Item> a, Map<String, Item> b, long now) {
        Map<String, Item> out = new LinkedHashMap<>();
        for (Map<String, Item> side : java.util.Arrays.asList(a, b)) {
            if (side == null) continue;
            for (Item x : side.values()) {
                if (x == null || x.key == null || x.key.isEmpty()) continue;
                Item y = out.get(x.key);
                if (y == null || newer(x, y)) out.put(x.key, x);
            }
        }
        out.values().removeIf(x -> x.gone && now - x.t > KEEP_DELETED_MS);
        return out;
    }

    private static boolean newer(Item x, Item y) {
        if (x.t != y.t) return x.t > y.t;
        if (x.gone != y.gone) return x.gone;
        return x.value.compareTo(y.value) > 0;          // same time, both alive: any fixed rule keeps phones equal
    }

    /** The entries that are not deleted, newest change first (the order the app shows bookmarks and history in). */
    static List<Item> alive(Map<String, Item> m, int max) {
        List<Item> r = new ArrayList<>();
        for (Item x : m.values()) if (!x.gone) r.add(x);
        Collections.sort(r, (p, q) -> Long.compare(q.t, p.t));
        return r.size() > max ? new ArrayList<>(r.subList(0, max)) : r;
    }

    static boolean equal(Map<String, Item> a, Map<String, Item> b) {
        if (a.size() != b.size()) return false;
        for (Item x : a.values()) if (!x.same(b.get(x.key))) return false;
        return true;
    }
}
