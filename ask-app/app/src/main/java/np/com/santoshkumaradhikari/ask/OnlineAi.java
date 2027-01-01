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
        final boolean keyProblem,retryable,refusal;
        Fail(String m, boolean keyProblem) { this(m,keyProblem,false,false); }
        Fail(String m, boolean keyProblem,boolean retryable,boolean refusal) { super(m); this.keyProblem=keyProblem;this.retryable=retryable;this.refusal=refusal; }
    }

    static final String GEMINI = "https://generativelanguage.googleapis.com/v1beta/";
    static final String GEMINI_KEY_PAGE = "https://aistudio.google.com/apikey";
    private static final String FALLBACK_MODEL = FreeRouting.GEMINI_MODEL;

    private final SharedPreferences keys;
    private final ExecutorService worker = Executors.newSingleThreadExecutor();
    private final Handler main = new Handler(Looper.getMainLooper());

    OnlineAi(SharedPreferences keys) { this.keys = keys; }

    static boolean hasGemini(SharedPreferences k) { return !SecretStore.get(k,"gemini").isEmpty(); }

    static boolean hasCustom(SharedPreferences k) {
        return !k.getString("customUrl", "").isEmpty() && !SecretStore.get(k,"customKey").isEmpty() && !k.getString("customModel", "").isEmpty();
    }

    /** True when a full AI answer is possible online (otherwise only Wikipedia). */
    static boolean hasGroq(SharedPreferences k){return !SecretStore.get(k,"groq").isEmpty();}
    static boolean hasRouter(SharedPreferences k){return !SecretStore.get(k,"router").isEmpty();}
    boolean hasAi() { return hasGemini(keys) || hasGroq(keys)||hasRouter(keys)||hasCustom(keys); }

    String aiName() {
        if (hasGemini(keys)) return "Google Gemini";
        if (hasGroq(keys)) return "Groq";
        if (hasRouter(keys)) return "OpenRouter free";
        if (hasCustom(keys)) return keys.getString("customName", "Online AI");
        return "Wikipedia";
    }

    /** Asks the AI the user set up. Falls back to Wikipedia only when no AI is set up. */
    void ask(String q, List<Turn> context, String today, Callback cb) {
        worker.execute(() -> {
            try {
                Net.requireOnline();
                List<String> providers=FreeRouting.order(hasGemini(keys),hasGroq(keys),hasRouter(keys),hasCustom(keys),keys.getBoolean("multiFallback",false));
                Answer a=null;Fail last=null;boolean backedUp=false;
                for(String provider:providers){
                    Net.requireOnline();
                    try{
                        switch(provider){
                            case "gemini":a=gemini(q,context,today);break;
                            case "groq":a=compatible(q,context,today,FreeRouting.GROQ,SecretStore.get(keys,"groq"),FreeRouting.GROQ_MODEL,"Groq",true);break;
                            case "router":a=compatible(q,context,today,FreeRouting.ROUTER,SecretStore.get(keys,"router"),FreeRouting.ROUTER_MODEL,"OpenRouter free",true);break;
                            default:a=custom(q,context,today);
                        }
                        if(a!=null)break;
                    }catch(Fail f){if(!f.retryable||f.refusal)throw f;last=f;backedUp=true;}
                    catch(java.net.SocketTimeoutException|java.net.UnknownHostException e){last=new Fail("The provider could not be reached.",false,true,false);backedUp=true;}
                }
                if(a==null){
                    if(last!=null)throw last;
                    a=researchQuery(q)?crossref(q):wikipedia(q);if(a==null)throw new Fail("No Wikipedia article matches this question.",false);
                }
                Answer done = backedUp?new Answer(a.text,a.source+" · automatic backup provider",a.links):a;
                main.post(() -> {if(Net.allowed())cb.onAnswer(done);else cb.onFail("Offline only: request cancelled.",false);});
            } catch (Fail f) {
                main.post(() -> cb.onFail((f.refusal?"Provider declined: ":"")+f.getMessage(), f.keyProblem));
            } catch (java.net.UnknownHostException | java.net.SocketTimeoutException e) {
                main.post(() -> cb.onFail("The internet connection is too slow or not working.", false));
            } catch (Exception e) {
                String m = "Online provider or network error ("+e.getClass().getSimpleName()+").";
                main.post(() -> cb.onFail(m, false));
            }
        });
    }

    /** Wikipedia only, for use when the AI failed or is not set up. */
    void wiki(String q, Callback cb) {
        worker.execute(() -> {
            try {
                Net.requireOnline();
                Answer a = researchQuery(q)?crossref(q):wikipedia(q);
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
                + "Use available search tools for changing facts; if no verified search results are available, explicitly say the answer is not current. Prefer primary Nepalese and international sources.\n"
                + "Reply in the language of the question (Nepali in Devanagari when asked in Nepali or Romanised Nepali).\n"
                + "Start with the direct answer. Keep it short unless detail is needed; use short paragraphs or bullet lists. "
                + "Show the steps for calculations. Use NPR for money in Nepal and metric units.\n"
                + "For health, legal or money decisions give useful general information and say when to see a professional. "
                + "If you are not sure, say so. Never invent facts, numbers, names or links." + ResearchVisual.PROMPT;
    }

    // ------------------------------------------------------------------ Gemini

    Answer gemini(String q, List<Turn> context, String today) throws Exception {
        String key = SecretStore.get(keys,"gemini").trim();
        String model = FALLBACK_MODEL; // explicit free-tier-eligible model; provider project must remain unbilled
        JSONObject body = new JSONObject();
        body.put("systemInstruction", new JSONObject().put("parts", new JSONArray().put(new JSONObject().put("text", system(today)))));
        JSONArray contents = new JSONArray();
        for (Turn t : context) {
            contents.put(msg("user", t.q));
            contents.put(msg("model", t.a));
        }
        contents.put(msg("user", q));
        body.put("contents", contents);
        body.put("generationConfig", new JSONObject().put("temperature", 0.2).put("maxOutputTokens",4096));
        JSONObject withSearch = new JSONObject(body.toString()).put("tools", new JSONArray().put(new JSONObject().put("google_search", new JSONObject())));

        Map<String, String> h = Collections.singletonMap("x-goog-api-key", key);
        Net.Reply r = Net.postJson(GEMINI + model + ":generateContent", h, keys.getBoolean("geminiGrounding",true)?withSearch.toString():body.toString());
        if (keys.getBoolean("geminiGrounding",true) && !r.ok() && (r.code == 400 || r.code == 403) && !isKeyError(r.body)) {
            // Search grounding not available for this key or model: answer without it.
            r = Net.postJson(GEMINI + model + ":generateContent", h, body.toString());
        }
        if (r.code == 404) { keys.edit().remove("geminiModel").apply(); }
        if (!r.ok()) throw geminiFail(r);

        JSONObject j = new JSONObject(r.body);
        JSONArray cands = j.optJSONArray("candidates");
        if (cands == null || cands.length() == 0) {
            String block = j.optJSONObject("promptFeedback") != null ? j.optJSONObject("promptFeedback").optString("blockReason", "") : "";
            throw new Fail(block.isEmpty() ? "Gemini gave no answer. Try asking in a different way." : "Gemini would not answer this question (" + block.toLowerCase(Locale.ROOT) + ").", false,false,!block.isEmpty());
        }
        JSONObject c = cands.getJSONObject(0);
        if(FreeRouting.refusal(c.optString("finishReason")))throw new Fail("Gemini declined to answer.",false,false,true);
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
        return new Answer(text, "Google Gemini (" + name + ")" + (links.isEmpty() ? " · no verified live sources returned" : " · Google Search sources returned") + " · check important facts", links);
    }

    private static JSONObject msg(String role, String text) throws Exception {
        return new JSONObject().put("role", role).put("parts", new JSONArray().put(new JSONObject().put("text", text)));
    }

    private static boolean isKeyError(String body) {
        return body != null && (body.contains("API_KEY_INVALID") || body.contains("API key not valid") || body.contains("API_KEY_SERVICE_BLOCKED"));
    }

    private static Fail geminiFail(Net.Reply r) {
        if(isKeyError(r.body))return new Fail("Your Gemini key is not valid. Check Settings.",true,true,false);
        return new Fail("Gemini HTTP "+r.code+(r.code==429?" · provider quota reached":" · provider request unsuccessful"),r.code==401||r.code==403||r.code==429,FreeRouting.retryable(r.code),false);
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
        JSONArray models=new JSONObject(r.body).optJSONArray("models");
        if(models!=null)for(int i=0;i<models.length();i++)if(FALLBACK_MODEL.equals(models.optJSONObject(i).optString("name")))return FALLBACK_MODEL;
        throw new Fail("Free-tier model not listed by this key.",true);
    }

    // ------------------------------------------------------------------ OpenAI-compatible

    Answer custom(String q, List<Turn> context, String today) throws Exception {
        String base = keys.getString("customUrl", "").trim().replaceAll("/+$", "");
        String key = SecretStore.get(keys,"customKey").trim();
        String model = keys.getString("customModel", "").trim();
        return compatible(q,context,today,base,key,model,keys.getString("customName","Online AI"),false);
    }

    private Answer compatible(String q,List<Turn> context,String today,String base,String key,String model,String name,boolean preset)throws Exception{
        JSONArray msgs = new JSONArray();
        msgs.put(new JSONObject().put("role", "system").put("content", system(today)
                + "\nYou cannot browse the web: if the question needs live information, say that it may be out of date."));
        for (Turn t : context) {
            msgs.put(new JSONObject().put("role", "user").put("content", t.q));
            msgs.put(new JSONObject().put("role", "assistant").put("content", t.a));
        }
        msgs.put(new JSONObject().put("role", "user").put("content", q));
        JSONObject body = new JSONObject().put("model", model).put("messages", msgs).put("temperature", 0.2).put("max_tokens",4096);
        Map<String, String> h = new HashMap<>();
        h.put("Authorization", "Bearer " + key);
        Net.Reply r = Net.postJson(base + "/chat/completions", h, body.toString());
        if(!r.ok())throw new Fail(name+" HTTP "+r.code+(r.code==429?" · provider quota reached":" · provider request unsuccessful"),r.code==401||r.code==402||r.code==403||r.code==429,FreeRouting.retryable(r.code),false);
        JSONObject j = new JSONObject(r.body);
        JSONObject choice=j.getJSONArray("choices").getJSONObject(0);
        if(FreeRouting.refusal(choice.optString("finish_reason")))throw new Fail(name+" declined to answer.",false,false,true);
        String text=choice.getJSONObject("message").optString("content","");
        text = text.replaceAll("(?s)<think>.*?</think>", "").trim();
        if (text.isEmpty()) throw new Fail(name + " gave an empty answer. Please ask again.", false);
        return new Answer(text, name + " (" + j.optString("model", model) + ") · not live web-verified", new ArrayList<>());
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

    static boolean researchQuery(String q){return q.toLowerCase(Locale.ROOT).matches("(?s).*\\b(research papers?|peer.reviewed|systematic review|academic studies|doi|scientific papers?)\\b.*");}

    /** Metadata from the scholarly DOI registry, NOT a synthesized review or verification of the paper. */
    static Answer crossref(String q)throws Exception{
        Net.Reply r=Net.get("https://api.crossref.org/works?rows=5&query.bibliographic="+Net.enc(q)+"&select=DOI,title,published,container-title,type",null);
        if(!r.ok())return null;
        JSONObject message=new JSONObject(r.body).optJSONObject("message");
        JSONArray items=message==null?null:message.optJSONArray("items");
        if(items==null||items.length()==0)return null;
        StringBuilder out=new StringBuilder("Scholarly search matches (metadata only). Read each paper and assess its methods before using it as evidence.\n");
        List<String[]> links=new ArrayList<>();
        for(int i=0;i<items.length();i++){
            JSONObject x=items.optJSONObject(i);if(x==null)continue;
            String doi=x.optString("DOI","");JSONArray titles=x.optJSONArray("title");
            if(doi.isEmpty()||!doi.matches("10\\.[0-9]{4,9}/[^\\s]+")||titles==null||titles.length()==0)continue;
            String title=titles.optString(0,"");JSONArray journal=x.optJSONArray("container-title");JSONObject pub=x.optJSONObject("published");
            String year="undated";try{year=pub.getJSONArray("date-parts").getJSONArray(0).getString(0);}catch(Exception e){try{year=String.valueOf(pub.getJSONArray("date-parts").getJSONArray(0).getInt(0));}catch(Exception ignored){}}
            out.append("\n• ").append(title).append(" (").append(year).append(") · ").append(journal==null?"":journal.optString(0,"")).append(" · ").append(x.optString("type",""));
            links.add(new String[]{title,"https://doi.org/"+doi});
        }
        return links.isEmpty()?null:new Answer(out.toString(),"Crossref DOI metadata · relevance and peer review not verified",links);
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
