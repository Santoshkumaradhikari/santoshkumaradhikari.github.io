package np.com.santoshkumaradhikari.ask;

import android.net.Uri;

/**
 * The free AI search services the user can pick from. Each one opens on its own website with the
 * question filled in, exactly as if the user typed it there: Nepal Ask never copies, re-hosts or
 * scrapes their answers, and their own terms, sign-in and limits apply.
 */
final class Engines {
    private Engines() {}

    static final class Engine {
        final String id, name, note, url;
        final int color;
        Engine(String id, String name, String note, int color, String url) { this.id = id; this.name = name; this.note = note; this.color = color; this.url = url; }
        String urlFor(String q) { return url.replace("{q}", Uri.encode(q)); }
    }

    static final Engine[] ALL = {
            new Engine("google", "Google AI Mode", "Google search with an AI answer", 0xFF1A73E8,
                    "https://www.google.com/search?udm=50&q={q}"),
            new Engine("chatgpt", "ChatGPT", "OpenAI · works without signing in", 0xFF10A37F,
                    "https://chatgpt.com/?q={q}"),
            new Engine("perplexity", "Perplexity", "Answers with sources", 0xFF20808D,
                    "https://www.perplexity.ai/search?q={q}"),
            new Engine("copilot", "Microsoft Copilot", "Microsoft · Bing search", 0xFF7A5AF8,
                    "https://copilot.microsoft.com/?q={q}"),
            new Engine("duckai", "DuckDuckGo AI", "Private · no sign-in", 0xFFDE5833,
                    "https://duckduckgo.com/?q={q}&ia=chat"),
    };

    static Engine byId(String id) {
        for (Engine e : ALL) if (e.id.equals(id)) return e;
        return null;
    }
}
