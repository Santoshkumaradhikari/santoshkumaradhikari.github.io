package np.com.santoshkumaradhikari.ask;

import android.content.SharedPreferences;
import android.os.Handler;
import android.os.Looper;

import org.json.JSONArray;
import org.json.JSONObject;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/**
 * Online answers shown inside the app.
 *  - Google Gemini with Google Search, using the user's own free API key (best: answers anything, including news and prices);
 *  - or any OpenAI-compatible service the user sets up (for example Groq or OpenRouter, also with free keys);
 *  - with no key: a short answer from Wikipedia (free, no key), for "what / who is …" questions.
 * Keys are stored only on the phone, in app-private storage, and sent only to the service they belong to.
 */
final class OnlineAi {
    static final class Turn { final String q, a; Turn(String q, String a) { this.q = q; this.a = a; } }

    static final class Answer {
        final String text, source;
        final List<String[]> links; // {title, url}
        Answer(String text, String source, List<String[]> links) { this.text = text; this.source = source; this.links = links; }
    }

    interface Callback {
        void onAnswer(Answer a);
        /** keyProblem: the saved key is wrong or out of free use, so the user should look at Settings. */
        void onFail(String why, boolean keyProblem);
    }

    static final class Fail extends Exception {
        final boolean keyProblem;
        Fail(String m, boolean keyProblem) { super(m); this.keyProblem = keyProblem; }
    }

    static final String GEMINI = "https://generativelanguage.googleapis.com/v1beta/";
    static final String GEMINI_KEY_PAGE = "https://aistudio.google.com/apikey";
    private static final String FALLBACK_MODEL = "models/gemini-2.5-flash";

    private final SharedPreferences keys;
    private final ExecutorService worker = Executors.newSingleThreadExecutor();
    private final Handler main = new Handler(Looper.getMainLooper());

    OnlineAi(SharedPreferences keys) { this.keys = keys; }

    static boolean hasGemini(SharedPreferences k) { return !SecretStore.get(k,"gemini").isEmpty(); }

    static boolean hasCustom(SharedPreferences k) {
        return !k.getString("customUrl", "").isEmpty() && !SecretStore.get(k,"customKey").isEmpty() && !k.getString("customModel", "").isEmpty();
    }

    /** True when a full AI answer is possible online (otherwise only Wikipedia). */
    boolean hasAi() { return hasGemini(keys) || hasCustom(keys); }

    String aiName() {
        if (hasGemini(keys)) return "Google Gemini";
        if (hasCustom(keys)) return keys.getString("customName", "Online AI");
        return "Wikipedia";
    }

    /** Asks the AI the user set up. Falls back to Wikipedia only when no AI is set up. */
    void ask(String q, List<Turn> context, String today, Callback cb) {
        worker.execute(() -> {
            try {
                Net.requireOnline();
                Answer a;
                if (hasGemini(keys)) a = gemini(q, context, today);
                else if (hasCustom(keys)) a = custom(q, context, today);
                else {
                    a = wikipedia(q);
                    if (a == null) throw new Fail("No Wikipedia article matches this question.", false);
                }
                Answer done = a;
                main.post(() -> {if(Net.allowed())cb.onAnswer(done);else cb.onFail("Offline only: request cancelled.",false);});
            } catch (Fail f) {
                main.post(() -> cb.onFail(f.getMessage(), f.keyProblem));
            } catch (java.net.UnknownHostException | java.net.SocketTimeoutException e) {
                main.post(() -> cb.onFail("The internet connection is too slow or not working.", false));
            } catch (Exception e) {
                String m = e.getMessage() == null ? e.getClass().getSimpleName() : e.getMessage();
                main.post(() -> cb.onFail(m, false));
            }
        });
    }

    /** Wikipedia only, for use when the AI failed or is not set up. */
    void wiki(String q, Callback cb) {
        worker.execute(() -> {
            try {
                Net.requireOnline();
                Answer a = wikipedia(q);
                main.post(() -> { if(!Net.allowed())cb.onFail("Offline only: request cancelled.",false); else if (a != null) cb.onAnswer(a); else cb.onFail("No Wikipedia article matches this question.", false); });
            } catch (Exception e) {
                main.post(() -> cb.onFail("Wikipedia could not be reached.", false));
            }
        });
    }

    private static String system(String today) {
        return "You are Nepal Ask, a helpful, accurate assistant inside an Android app used mostly by people in Nepal.\n"
                + (today == null || today.isEmpty() ? "" : "Today: " + today.replace('\n', ' ') + "\n")
                + "Answer any question well: facts, news, prices, how-to, studies, health, law, money, coding, writing, maths and reasoning.\n"
                + "Use Google Search for anything that may have changed recently, and prefer Nepali sources for Nepal topics.\n"
                + "Reply in the language of the question (Nepali in Devanagari when asked in Nepali or Romanised Nepali).\n"
                + "Start with the direct answer. Keep it short unless detail is needed; use short paragraphs or bullet lists. "
                + "Show the steps for calculations. Use NPR for money in Nepal and metric units.\n"
                + "For health, legal or money decisions give useful general information and say when to see a professional. "
                + "If you are not sure, say so. Never invent facts, numbers, names or links.";
    }

    // ------------------------------------------------------------------ Gemini

    Answer gemini(String q, List<Turn> context, String today) throws Exception {
        String key = SecretStore.get(keys,"gemini").trim();
        String model = geminiModel(key);
        JSONObject body = new JSONObject();
        body.put("systemInstruction", new JSONObject().put("parts", new JSONArray().put(new JSONObject().put("text", system(today)))));
        JSONArray contents = new JSONArray();
        for (Turn t : context) {
            contents.put(msg("user", t.q));
            contents.put(msg("model", t.a));
        }
        contents.put(msg("user", q));
        body.put("contents", contents);
        body.put("generationConfig", new JSONObject().put("temperature", 0.4));
        JSONObject withSearch = new JSONObject(body.toString()).put("tools", new JSONArray().put(new JSONObject().put("google_search", new JSONObject())));

        Map<String, String> h = Collections.singletonMap("x-goog-api-key", key);
        Net.Reply r = Net.postJson(GEMINI + model + ":generateContent", h, withSearch.toString());
        if (!r.ok() && (r.code == 400 || r.code == 403) && !isKeyError(r.body)) {
            // Search grounding not available for this key or model: answer without it.
            r = Net.postJson(GEMINI + model + ":generateContent", h, body.toString());
        }
        if (r.code == 404) { keys.edit().remove("geminiModel").apply(); }
        if (!r.ok()) throw geminiFail(r);

        JSONObject j = new JSONObject(r.body);
        JSONArray cands = j.optJSONArray("candidates");
        if (cands == null || cands.length() == 0) {
            String block = j.optJSONObject("promptFeedback") != null ? j.optJSONObject("promptFeedback").optString("blockReason", "") : "";
            throw new Fail(block.isEmpty() ? "Gemini gave no answer. Try asking in a different way." : "Gemini would not answer this question (" + block.toLowerCase(Locale.ROOT) + ").", false);
        }
        JSONObject c = cands.getJSONObject(0);
        StringBuilder sb = new StringBuilder();
        JSONObject content = c.optJSONObject("content");
        JSONArray parts = content == null ? null : content.optJSONArray("parts");
        if (parts != null) for (int i = 0; i < parts.length(); i++) {
            JSONObject p = parts.getJSONObject(i);
            if (p.optBoolean("thought", false)) continue;
            sb.append(p.optString("text", ""));
        }
        String text = sb.toString().trim();
        if (text.isEmpty()) {
            String why = c.optString("finishReason", "");
            throw new Fail("SAFETY".equals(why) ? "Gemini would not answer this question for safety reasons." : "Gemini gave an empty answer. Please ask again.", false);
        }
        List<String[]> links = new ArrayList<>();
        JSONObject gm = c.optJSONObject("groundingMetadata");
        JSONArray chunks = gm == null ? null : gm.optJSONArray("groundingChunks");
        if (chunks != null) {
            LinkedHashMap<String, String> seen = new LinkedHashMap<>();
            for (int i = 0; i < chunks.length() && seen.size() < 6; i++) {
                JSONObject w = chunks.getJSONObject(i).optJSONObject("web");
                if (w == null) continue;
                String uri = w.optString("uri", ""), title = w.optString("title", uri);
                if (uri.startsWith("https://") && !seen.containsValue(title)) seen.put(uri, title);
            }
            for (Map.Entry<String, String> e : seen.entrySet()) links.add(new String[]{e.getValue(), e.getKey()});
        }
        String name = model.replace("models/", "");
        return new Answer(text, "Google Gemini (" + name + ")" + (links.isEmpty() ? "" : " · with Google Search") + " · check important facts", links);
    }

    private static JSONObject msg(String role, String text) throws Exception {
        return new JSONObject().put("role", role).put("parts", new JSONArray().put(new JSONObject().put("text", text)));
    }

    private static boolean isKeyError(String body) {
        return body != null && (body.contains("API_KEY_INVALID") || body.contains("API key not valid") || body.contains("API_KEY_SERVICE_BLOCKED"));
    }

    private static Fail geminiFail(Net.Reply r) {
        if (isKeyError(r.body)) return new Fail("Your Gemini API key isn't valid. Check it in Settings.", true);
        if (r.code == 429) return new Fail("The free Gemini limit is used up for now. Try again later, or in a minute.", true);
        if (r.code == 403) return new Fail("Gemini refused the request (" + shortError(r.body) + "). Check your key in Settings.", true);
        if (r.code >= 500) return new Fail("Gemini is busy right now. Please try again.", false);
        return new Fail("Gemini error " + r.code + ": " + shortError(r.body), false);
    }

    private static String shortError(String body) {
        try {
            String m = new JSONObject(body).getJSONObject("error").optString("message", "");
            return m.length() > 160 ? m.substring(0, 160) + "…" : m;
        } catch (Exception e) { return "unknown"; }
    }

    /** Picks the newest stable "flash" model this key can use, and remembers it for a week. */
    String geminiModel(String key) throws Exception {
        String saved = keys.getString("geminiModel", "");
        long at = keys.getLong("geminiModelAt", 0);
        if (!saved.isEmpty() && System.currentTimeMillis() - at < 7L * 24 * 3600 * 1000) return saved;
        Net.Reply r = Net.get(GEMINI + "models?pageSize=1000", Collections.singletonMap("x-goog-api-key", key));
        if (!r.ok()) {
            if (isKeyError(r.body) || r.code == 403) throw geminiFail(r);
            return saved.isEmpty() ? FALLBACK_MODEL : saved;
        }
        String best = pickModel(new JSONObject(r.body).optJSONArray("models"));
        if (best == null) best = FALLBACK_MODEL;
        keys.edit().putString("geminiModel", best).putLong("geminiModelAt", System.currentTimeMillis()).apply();
        return best;
    }

    static String pickModel(JSONArray models) {
        if (models == null) return null;
        String best = null; double bestScore = -1;
        for (int i = 0; i < models.length(); i++) {
            JSONObject m = models.optJSONObject(i);
            if (m == null) continue;
            String n = m.optString("name", "");
            JSONArray methods = m.optJSONArray("supportedGenerationMethods");
            if (methods != null && !methods.toString().contains("\"generateContent\"")) continue;
            if (!n.matches("models/gemini-[0-9.]+-flash(-preview(-[0-9-]+)?|-latest|-[0-9]{3})?")) continue;
            double v;
            try { v = Double.parseDouble(n.replaceAll("models/gemini-([0-9.]+)-.*", "$1")); } catch (Exception e) { continue; }
            double score = v * 10 + (n.contains("preview") ? 0 : 5) + (n.endsWith("-flash") ? 1 : 0);
            if (score > bestScore) { bestScore = score; best = n; }
        }
        return best;
    }

    /** Checks a key by listing its models. Returns the model it will use, or throws Fail. */
    String testGemini(String key) throws Exception {
        keys.edit().remove("geminiModel").apply();
        Net.Reply r = Net.get(GEMINI + "models?pageSize=1000", Collections.singletonMap("x-goog-api-key", key.trim()));
        if (!r.ok()) throw geminiFail(r);
        String best = pickModel(new JSONObject(r.body).optJSONArray("models"));
        return best == null ? FALLBACK_MODEL : best;
    }

    // ------------------------------------------------------------------ OpenAI-compatible

    Answer custom(String q, List<Turn> context, String today) throws Exception {
        String base = keys.getString("customUrl", "").trim().replaceAll("/+$", "");
        String key = SecretStore.get(keys,"customKey").trim();
        String model = keys.getString("customModel", "").trim();
        JSONArray msgs = new JSONArray();
        msgs.put(new JSONObject().put("role", "system").put("content", system(today)
                + "\nYou cannot browse the web: if the question needs live information, say that it may be out of date."));
        for (Turn t : context) {
            msgs.put(new JSONObject().put("role", "user").put("content", t.q));
            msgs.put(new JSONObject().put("role", "assistant").put("content", t.a));
        }
        msgs.put(new JSONObject().put("role", "user").put("content", q));
        JSONObject body = new JSONObject().put("model", model).put("messages", msgs).put("temperature", 0.4);
        Map<String, String> h = new HashMap<>();
        h.put("Authorization", "Bearer " + key);
        Net.Reply r = Net.postJson(base + "/chat/completions", h, body.toString());
        String name = keys.getString("customName", "Online AI");
        if (r.code == 401 || r.code == 403) throw new Fail(name + " did not accept your key. Check it in Settings.", true);
        if (r.code == 429) throw new Fail("The free " + name + " limit is used up for now. Try again later.", true);
        if (!r.ok()) throw new Fail(name + " error " + r.code + ": " + shortError(r.body), false);
        JSONObject j = new JSONObject(r.body);
        String text = j.getJSONArray("choices").getJSONObject(0).getJSONObject("message").optString("content", "");
        text = text.replaceAll("(?s)<think>.*?</think>", "").trim();
        if (text.isEmpty()) throw new Fail(name + " gave an empty answer. Please ask again.", false);
        return new Answer(text, name + " (" + model + ") · check important facts", new ArrayList<>());
    }

    // ------------------------------------------------------------------ Wikipedia (no key)

    /** A short summary from the best-matching Wikipedia article, or null if nothing fits. */
    static Answer wikipedia(String q) throws Exception {
        boolean nepali = q.matches(".*[\\u0900-\\u097F].*");
        String term = searchTerm(q);
        if (term.isEmpty()) return null;
        String lang = nepali ? "ne" : "en";
        String url = "https://" + lang + ".wikipedia.org/w/api.php?action=query&format=json&formatversion=2&redirects=1"
                + "&generator=search&gsrlimit=3&gsrsearch=" + Net.enc(term)
                + "&prop=extracts%7Cinfo&exintro=1&explaintext=1&exchars=1100&inprop=url";
        Net.Reply r = Net.get(url, null);
        if (!r.ok()) return null;
        JSONObject query = new JSONObject(r.body).optJSONObject("query");
        JSONArray pages = query == null ? null : query.optJSONArray("pages");
        if (pages == null || pages.length() == 0) return null;
        List<JSONObject> list = new ArrayList<>();
        for (int i = 0; i < pages.length(); i++) list.add(pages.getJSONObject(i));
        list.sort((a, b) -> Integer.compare(a.optInt("index", 99), b.optInt("index", 99)));
        java.util.Set<String> want = Knowledge.tokens(term);
        for (JSONObject p : list) {
            String title = p.optString("title", "");
            String extract = p.optString("extract", "").trim();
            if (extract.isEmpty() || extract.contains("may refer to") || extract.contains("can refer to")) continue;
            if (!nepali) {
                boolean match = false;
                for (String t : Knowledge.tokens(title)) if (want.contains(t)) { match = true; break; }
                if (!match) continue;
            }
            List<String[]> links = new ArrayList<>();
            links.add(new String[]{"Wikipedia: " + title, p.optString("fullurl", "https://" + lang + ".wikipedia.org/wiki/" + Net.enc(title.replace(' ', '_')))});
            return new Answer(extract, "Wikipedia · " + title + " (CC BY-SA 4.0)", links);
        }
        return null;
    }

    /** "what is the capital of japan?" → "capital of japan". */
    static String searchTerm(String q) {
        String s = q.trim().replaceAll("[?？।!.]+$", "");
        s = s.replaceAll("(?i)^(please\\s+)?(tell me|explain|describe|define|search)\\s+(about\\s+)?", "");
        s = s.replaceAll("(?i)^(what|who|where|when|which|how)\\s+(is|are|was|were|did|does|do)\\s+(an?\\s+|the\\s+)?", "");
        s = s.replaceAll("(?i)^(what'?s|who'?s|where'?s)\\s+(an?\\s+|the\\s+)?", "");
        s = s.replaceAll("(?i)\\s+(meaning|in short)$", "");
        s = s.replaceAll("(भनेको के हो|के हो|को हो|कहाँ छ|कहाँ हो|बारे भन्नुहोस्)$", "").trim();
        return s.trim();
    }
}
