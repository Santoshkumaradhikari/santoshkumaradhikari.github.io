package np.com.santoshkumaradhikari.ask;

import java.util.ArrayList;
import java.util.List;

/** Explicitly configured providers only; never invent credentials, change tiers, or retry a refusal. */
final class FreeRouting {
    static final String GROQ="https://api.groq.com/openai/v1";
    static final String ROUTER="https://openrouter.ai/api/v1";
    static final String GROQ_MODEL="openai/gpt-oss-120b";
    static final String ROUTER_MODEL="openrouter/free";
    static final String GEMINI_MODEL="models/gemini-2.5-flash-lite";
    static List<String> order(boolean gemini,boolean groq,boolean router,boolean custom,boolean fallback){
        List<String> p=new ArrayList<>();
        if(gemini)p.add("gemini");if(groq)p.add("groq");if(router)p.add("router");if(custom&&p.isEmpty())p.add("custom");
        if(!fallback&&p.size()>1)return new ArrayList<>(p.subList(0,1));return p;
    }
    static boolean retryable(int status){return status==401||status==402||status==403||status==404||status==408||status==429||status>=500&&status<=599;}
    static boolean refusal(String finish){return "SAFETY".equalsIgnoreCase(finish)||"content_filter".equalsIgnoreCase(finish)||"PROHIBITED_CONTENT".equalsIgnoreCase(finish)||"BLOCKLIST".equalsIgnoreCase(finish)||"RECITATION".equalsIgnoreCase(finish)||"SPII".equalsIgnoreCase(finish);}
}
