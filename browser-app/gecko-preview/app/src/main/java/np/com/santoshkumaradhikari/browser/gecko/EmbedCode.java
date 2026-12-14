package np.com.santoshkumaradhikari.browser.gecko;

import java.util.Locale;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** Reads the video address out of pasted embed code (<iframe src="…">) for "Play a YouTube link". */
final class EmbedCode {
    private EmbedCode() { }

    /** Marks embed code whose src is missing or empty. */
    static final String EMPTY = "";

    private static final Pattern IFRAME = Pattern.compile("(?is)<\\s*iframe\\b");
    private static final Pattern SRC = Pattern.compile("(?is)\\ssrc\\s*=\\s*(\"([^\"]*)\"|'([^']*)'|([^\\s>\"']*))");

    static boolean looksLikeEmbed(String raw) { return raw != null && IFRAME.matcher(raw).find(); }

    /**
     * The address to play: for embed code, its src (empty string when there is none); otherwise the text unchanged.
     * youtube-nocookie.com and //-addresses become plain https://www.youtube.com, which the player accepts.
     */
    static String address(String raw) {
        if (raw == null) return null;
        String value = raw.trim();
        if (looksLikeEmbed(value)) {
            Matcher m = SRC.matcher(value);
            if (!m.find()) return EMPTY;
            value = m.group(2) != null ? m.group(2) : m.group(3) != null ? m.group(3) : m.group(4);
            value = value.trim().replace("&amp;", "&");
            // src= with nothing after it (the next attribute, such as width="560", is not an address)
            if (!value.contains("://") && !value.startsWith("//")) return EMPTY;
        }
        if (value.startsWith("//")) value = "https:" + value;
        String lower = value.toLowerCase(Locale.ROOT);
        for (String host : new String[]{"https://www.youtube-nocookie.com/", "https://youtube-nocookie.com/"})
            if (lower.startsWith(host)) value = "https://www.youtube.com/" + value.substring(host.length());
        return value;
    }
}
