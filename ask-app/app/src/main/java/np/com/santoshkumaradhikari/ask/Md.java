package np.com.santoshkumaradhikari.ask;

import android.graphics.Typeface;
import android.text.SpannableStringBuilder;
import android.text.Spanned;
import android.text.style.RelativeSizeSpan;
import android.text.style.StyleSpan;
import android.text.style.TypefaceSpan;
import android.text.style.URLSpan;
import android.text.util.Linkify;

import java.util.ArrayList;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** Shows the simple Markdown that AI answers use: headings, bold, italics, lists, code, tables and links. */
final class Md {
    private static final Pattern INLINE = Pattern.compile("\\*\\*(.+?)\\*\\*|__(.+?)__|`([^`]+)`|\\[([^\\]]+)]\\((https?://[^)\\s]+)\\)|(?<![\\w*])\\*(?!\\s)([^*\\n]+?)\\*(?![\\w*])");

    private Md() {}

    static CharSequence render(String src) {
        SpannableStringBuilder out = new SpannableStringBuilder();
        List<Object[]> links = new ArrayList<>(); // {start, end, url}
        boolean code = false;
        String[] lines = src.replace("\r", "").split("\n", -1);
        for (int i = 0; i < lines.length; i++) {
            String line = lines[i];
            if (line.trim().startsWith("```")) { code = !code; continue; }
            if (code) {
                int s = out.length();
                out.append(line);
                out.setSpan(new TypefaceSpan("monospace"), s, out.length(), Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
                out.append('\n');
                continue;
            }
            String t = line;
            if (t.matches("\\s*\\|?\\s*:?-{3,}.*")) continue; // table divider
            if (t.trim().startsWith("|")) t = t.trim().replaceAll("^\\||\\|$", "").replaceAll("\\s*\\|\\s*", "  ·  ");
            Matcher h = Pattern.compile("^\\s{0,3}(#{1,6})\\s+(.*)").matcher(t);
            if (h.matches()) {
                int s = out.length();
                inline(out, h.group(2).replaceAll("\\s*#+$", ""), links);
                out.setSpan(new StyleSpan(Typeface.BOLD), s, out.length(), Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
                if (h.group(1).length() <= 2) out.setSpan(new RelativeSizeSpan(1.12f), s, out.length(), Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
            } else if (t.matches("^\\s*[-*+]\\s+.*")) {
                int indent = t.indexOf(t.trim().charAt(0));
                out.append(indent >= 2 ? "    ◦ " : "• ");
                inline(out, t.trim().substring(1).trim(), links);
            } else if (t.matches("^\\s*(-{3,}|\\*{3,}|_{3,})\\s*$")) {
                out.append("────────");
            } else {
                inline(out, t.replaceAll("^\\s*>\\s?", ""), links);
            }
            if (i < lines.length - 1) out.append('\n');
        }
        // Collapse runs of blank lines.
        for (int i = out.length() - 1; i >= 2; i--) if (out.charAt(i) == '\n' && out.charAt(i - 1) == '\n' && out.charAt(i - 2) == '\n') out.delete(i, i + 1);
        while (out.length() > 0 && Character.isWhitespace(out.charAt(out.length() - 1))) out.delete(out.length() - 1, out.length());
        // Linkify drops existing links, so plain web addresses and phone numbers go first, Markdown links after.
        Linkify.addLinks(out, Linkify.WEB_URLS | Linkify.PHONE_NUMBERS);
        for (Object[] l : links) {
            int s = (int) l[0], e = (int) l[1];
            if (e <= out.length()) out.setSpan(new URLSpan((String) l[2]), s, e, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
        }
        return out;
    }

    private static void inline(SpannableStringBuilder out, String s, List<Object[]> links) {
        Matcher m = INLINE.matcher(s);
        int last = 0;
        while (m.find()) {
            out.append(s, last, m.start());
            int st = out.length();
            if (m.group(1) != null || m.group(2) != null) {
                out.append(m.group(1) != null ? m.group(1) : m.group(2));
                out.setSpan(new StyleSpan(Typeface.BOLD), st, out.length(), Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
            } else if (m.group(3) != null) {
                out.append(m.group(3));
                out.setSpan(new TypefaceSpan("monospace"), st, out.length(), Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
            } else if (m.group(4) != null) {
                out.append(m.group(4));
                links.add(new Object[]{st, out.length(), m.group(5)});
            } else {
                out.append(m.group(6));
                out.setSpan(new StyleSpan(Typeface.ITALIC), st, out.length(), Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
            }
            last = m.end();
        }
        out.append(s, last, s.length());
    }
}
