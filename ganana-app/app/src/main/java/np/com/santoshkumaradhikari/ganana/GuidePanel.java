package np.com.santoshkumaradhikari.ganana;

import android.content.Context;
import android.view.View;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.TextView;

import java.io.IOException;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.LinkedHashMap;
import java.util.Map;

/** Optional detailed reading; no network, and no calculator inputs are copied into it. */
final class GuidePanel {
    private static Map<String, GuideBook.Guide> guides;
    private GuidePanel() {}

    private static synchronized GuideBook.Guide get(Context context, String id) {
        if (guides == null) {
            guides = new LinkedHashMap<>();
            for (String group : GuideBook.GROUPS) {
                try (InputStreamReader in = new InputStreamReader(
                        context.getAssets().open("ganana_guides_" + group + ".tsv"), StandardCharsets.UTF_8)) {
                    GuideBook.read(in, group, guides);
                } catch (IOException ex) {
                    android.util.Log.w("Ganana", "Unable to load bundled guide group: " + group);
                }
            }
        }
        return guides.get(id);
    }

    static void add(Context context, Ui u, LinearLayout parent, String id) {
        GuideBook.Guide guide = get(context, id);
        if (guide == null) return;
        LinearLayout card = u.card(parent);
        Button toggle = new Button(context);
        toggle.setAllCaps(false);
        toggle.setText("Show explanation and formula");
        toggle.setMinHeight(u.dp(48));
        card.addView(toggle, u.matchWrap());
        LinearLayout body = u.vbox(card);
        section(u, body, "What this means", guide.definition);
        section(u, body, "How the result is worked out", guide.method);
        section(u, body, "Worked example and limits", guide.example);
        body.setVisibility(View.GONE);
        toggle.setOnClickListener(v -> {
            boolean open = body.getVisibility() != View.VISIBLE;
            body.setVisibility(open ? View.VISIBLE : View.GONE);
            toggle.setText(open ? "Hide explanation and formula" : "Show explanation and formula");
        });
    }

    private static void section(Ui u, LinearLayout parent, String name, String explanation) {
        TextView heading = u.heading(parent, name);
        if (android.os.Build.VERSION.SDK_INT >= 28) heading.setAccessibilityHeading(true);
        TextView text = u.para(parent, explanation);
        text.setTextIsSelectable(true);
    }
}
