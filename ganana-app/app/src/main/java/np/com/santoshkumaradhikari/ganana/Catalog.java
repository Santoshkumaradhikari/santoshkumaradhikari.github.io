package np.com.santoshkumaradhikari.ganana;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** Every calculator, by category and group. Built once. */
final class Catalog {
    private Catalog() {}

    static final String FIN = "Financial", HEALTH = "Fitness & Health", MATH = "Math", OTHER = "Other";
    static final String[] CATS = {FIN, HEALTH, MATH, OTHER};
    static final String[] CAT_NE = {"वित्तीय", "स्वास्थ्य", "गणित", "अन्य"};
    static final String[] CAT_ICON = {"💹", "❤️", "➗", "🧰"};
    static final int[] CAT_TINT = {0xFF1F6F5C, 0xFFB23A48, 0xFF3F51B5, 0xFF6D5D2E};

    private static List<Calc> all;

    static synchronized List<Calc> all() {
        if (all == null) {
            all = new ArrayList<>();
            CalcFinance.add(all);
            CalcHealth.add(all);
            CalcMath.add(all);
            CalcOther.add(all);
        }
        return all;
    }

    static Calc get(String id) { for (Calc c : all()) if (c.id.equals(id)) return c; return null; }

    static int catIndex(String cat) { for (int i = 0; i < CATS.length; i++) if (CATS[i].equals(cat)) return i; return 0; }

    static Map<String, List<Calc>> groups(String cat) {
        Map<String, List<Calc>> m = new LinkedHashMap<>();
        for (Calc c : all()) if (c.cat.equals(cat)) m.computeIfAbsent(c.group, k -> new ArrayList<>()).add(c);
        return m;
    }

    static int count(String cat) { int n = 0; for (Calc c : all()) if (c.cat.equals(cat)) n++; return n; }

    /** Entry used by the tool screen's title bar. */
    static Tool.Entry entry(Calc c) {
        int i = catIndex(c.cat);
        return new Tool.Entry(c.cat, "calc:" + c.id, CAT_ICON[i], c.title, c.group + " · " + CAT_NE[i], CAT_TINT[i]);
    }
}
