package np.com.santoshkumaradhikari.ganana;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.Reader;
import java.util.LinkedHashMap;
import java.util.Map;

/** Validates the bundled offline guides independently of Android and of calculator state. */
final class GuideBook {
    static final String[] GROUPS = {"core", "finance", "health", "math", "other"};

    static final class Guide {
        final String definition, method, example;
        Guide(String definition, String method, String example) {
            this.definition = definition;
            this.method = method;
            this.example = example;
        }
    }

    private GuideBook() {}

    static void read(Reader source, String group, Map<String, Guide> target) throws IOException {
        BufferedReader reader = new BufferedReader(source);
        Map<String, Guide> staged = new LinkedHashMap<>();
        int line = 0;
        for (String row; (row = reader.readLine()) != null;) {
            line++;
            if (row.trim().isEmpty()) continue;
            String[] v = row.split("\t", -1);
            if (v.length != 4 || !v[0].matches("[a-z0-9_:-]+") || v[1].trim().isEmpty()
                    || v[2].trim().isEmpty() || v[3].trim().isEmpty()) throw new IOException("Bad guide: " + group + ":" + line);
            String id = "core".equals(group) ? v[0] : "calc:" + v[0];
            if (target.containsKey(id) || staged.putIfAbsent(id, new Guide(v[1], v[2], v[3])) != null)
                throw new IOException("Duplicate guide: " + id);
        }
        target.putAll(staged);
    }
}
