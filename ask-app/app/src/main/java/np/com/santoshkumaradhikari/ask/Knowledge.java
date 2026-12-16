package np.com.santoshkumaradhikari.ask;

import org.json.JSONArray;
import org.json.JSONObject;

import java.text.Normalizer;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;

/**
 * Instant offline answers: maths, Nepali dates, a hand-checked fact list (assets/facts.json)
 * and the Investor's Canon glossary (assets/glossary.json). It answers only when it is confident;
 * anything else goes to the on-phone AI or online.
 */
final class Knowledge {

    static final class Hit {
        final String text, source;
        Hit(String text, String source) { this.text = text; this.source = source; }
    }

    private static final class Fact {
        final List<Set<String>> patterns = new ArrayList<>();
        final List<String> raw = new ArrayList<>();
        String answer;
    }

    private static final Set<String> STOP = new HashSet<>(Arrays.asList(
            "a", "an", "the", "is", "are", "was", "were", "what", "whats", "which", "who", "whos", "when", "where", "how",
            "do", "does", "did", "of", "in", "on", "for", "to", "me", "tell", "please", "about", "can", "you", "i", "my",
            "and", "or", "it", "its", "this", "that", "be", "by", "with", "at", "as", "there", "know", "explain", "give",
            "ko", "ho", "ka", "ki", "ma", "le", "lai", "cha", "chha", "ke", "kun", "kasle", "bhaneko",
            "को", "हो", "का", "की", "मा", "ले", "लाई", "छ", "के", "कुन", "भनेको", "कति", "कहाँ"));

    private final List<Fact> facts = new ArrayList<>();
    private final List<JSONObject> glossary = new ArrayList<>();
    private final NepaliDate date;

    Knowledge(JSONArray factsJson, JSONArray glossaryJson, NepaliDate date) throws Exception {
        this.date = date;
        for (int i = 0; i < factsJson.length(); i++) {
            JSONObject o = factsJson.getJSONObject(i);
            Fact f = new Fact();
            JSONArray q = o.getJSONArray("q");
            for (int k = 0; k < q.length(); k++) {
                Set<String> t = tokens(q.getString(k));
                if (!t.isEmpty()) { f.patterns.add(t); f.raw.add(norm(q.getString(k))); }
            }
            f.answer = o.getString("a");
            facts.add(f);
        }
        for (int i = 0; i < glossaryJson.length(); i++) glossary.add(glossaryJson.getJSONObject(i));
    }

    Hit answer(String question) {
        String r;
        if ((r = Calc.answer(digits(question))) != null) return new Hit(r, "Calculator");
        if (date != null && (r = date.answer(question)) != null) return new Hit(r, "Nepali Patro");
        Hit h;
        if ((h = fact(question)) != null) return h;
        if ((h = term(question)) != null) return h;
        return null;
    }

    // ------------------------------------------------------------------ facts

    private Hit fact(String question) {
        Set<String> q = tokens(question);
        String nq = norm(question);
        if (q.isEmpty()) return null;
        double best = 0; Fact bestF = null;
        for (Fact f : facts) {
            for (int i = 0; i < f.patterns.size(); i++) {
                Set<String> p = f.patterns.get(i);
                if (nq.equals(f.raw.get(i))) { best = 2; bestF = f; break; }
                int both = 0;
                for (String t : p) if (q.contains(t)) both++;
                // Every word of the pattern must be asked about, and the question must not be mostly about something else.
                if (both < p.size()) continue;
                double score = (double) both / Math.max(p.size(), q.size());
                if (score > best) { best = score; bestF = f; }
            }
            if (best >= 2) break;
        }
        return best >= 0.6 ? new Hit(bestF.answer, "Built-in facts") : null;
    }

    // --------------------------------------------------------------- glossary

    private Hit term(String question) {
        String q = norm(question)
                .replaceAll("^(what is|what are|whats|define|definition of|meaning of|explain|tell me about|what does)\\s+(an?\\s+|the\\s+)?", "")
                .replaceAll("\\s+(mean|means|meaning|stand for|stands for|bhaneko ke ho|bhaneko k ho|ko artha|in nepse|in share market)$", "")
                .replaceAll("\\s*(भनेको के हो|को अर्थ|भनेको)\\s*$", "").trim();
        if (q.isEmpty() || q.split(" ").length > 6) return null;
        for (JSONObject t : glossary) {
            String term = norm(t.optString("term")), full = norm(t.optString("full")), ne = norm(t.optString("nepali")), id = t.optString("id").replace('-', ' ');
            String noParen = term.replaceAll("\\s*\\(.*\\)", "");
            if (q.equals(term) || q.equals(noParen) || (!full.isEmpty() && q.equals(full)) || (!ne.isEmpty() && q.equals(ne)) || q.equals(id)
                    || q.equals(noParen + "s") || q.equals(term + "s")) {
                StringBuilder s = new StringBuilder(t.optString("term"));
                if (!t.optString("full").isEmpty()) s.append(" (").append(t.optString("full")).append(")");
                if (!t.optString("nepali").isEmpty()) s.append(" · ").append(t.optString("nepali"));
                s.append("\n\n").append(t.optString("definition"));
                if (!t.optString("example").isEmpty()) s.append("\n\nExample: ").append(t.optString("example"));
                return new Hit(s.toString(), "Investor's Canon glossary");
            }
        }
        return null;
    }

    // ------------------------------------------------------------------ text

    /** Lowercase, Devanagari digits to ASCII, accents removed, punctuation to spaces. */
    static String norm(String s) {
        s = digits(s).toLowerCase(Locale.ROOT).replace("'", "").replace("’", "");
        s = ascii(s);
        return s.replaceAll("[^\\p{L}\\p{M}\\p{N}]+", " ").trim().replaceAll("\\s+", " ");
    }

    static Set<String> tokens(String s) {
        Set<String> out = new HashSet<>();
        for (String w : norm(s).split(" ")) {
            if (w.isEmpty() || STOP.contains(w)) continue;
            out.add(w.length() > 3 && w.endsWith("s") && !w.endsWith("ss") ? w.substring(0, w.length() - 1) : w);
        }
        return out;
    }

    static String digits(String s) {
        StringBuilder b = new StringBuilder(s.length());
        for (char c : s.toCharArray()) b.append(c >= '०' && c <= '९' ? (char) ('0' + (c - '०')) : c);
        return b.toString();
    }

    /** Strips Latin accents but leaves Devanagari untouched. */
    static String ascii(String s) {
        String d = Normalizer.normalize(s, Normalizer.Form.NFD);
        StringBuilder b = new StringBuilder(d.length());
        for (int i = 0; i < d.length(); i++) {
            char c = d.charAt(i);
            if (Character.getType(c) == Character.NON_SPACING_MARK && i > 0 && d.charAt(i - 1) < 0x250) continue;
            b.append(c);
        }
        return Normalizer.normalize(b.toString(), Normalizer.Form.NFC);
    }
}
