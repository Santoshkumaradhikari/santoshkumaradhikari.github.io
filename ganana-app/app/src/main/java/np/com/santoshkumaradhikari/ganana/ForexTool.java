package np.com.santoshkumaradhikari.ganana;

import android.content.SharedPreferences;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.TextView;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;

/** Exchange rates fixed by Nepal Rastra Bank (public API), with a converter. The last rates are kept for offline use. */
class ForexTool extends Tool {
    static final String API = "https://www.nrb.org.np/api/forex/v1/rates?from=%s&to=%s&per_page=100&page=1";
    static final class Rate { String iso, name; int unit; double buy, sell; }

    List<Rate> rates = new ArrayList<>();
    String date = "", published = "";
    LinearLayout conv, list;
    TextView status;
    EditText amount;
    int pick;
    Ui.Seg dir;
    Ui.Table convT;

    @Override void build() {
        LinearLayout top = u.card(root);
        u.title(top, "Exchange rates · विनिमय दर");
        status = u.sub(top, "Loading from Nepal Rastra Bank…");
        u.button(top, "Refresh", v -> load());
        conv = u.card(root);
        u.title(conv, "Convert · रूपान्तरण");
        dir = u.seg(conv, new String[]{"Foreign → Rs", "Rs → foreign"}, 0, i -> calc());
        amount = u.field(conv, "Amount", "100", this::calc);
        convT = u.table(conv);
        list = u.card(root);
        LinearLayout n = u.card(root);
        u.sub(n, "Source: Nepal Rastra Bank's public forex API (nrb.org.np/forex). NRB fixes these rates every morning; banks and money changers may use slightly different ones. INR is per 100 rupees, JPY per 10 yen, and so on, as NRB lists them. The converter uses NRB's buying rate when you sell foreign money and the selling rate when you buy it.");
        SharedPreferences sp = a.getPreferences(0);
        String cached = sp.getString("fx", null);
        if (cached != null) { try { parse(new JSONObject(cached)); show(true); } catch (Exception ignored) {} }
        load();
    }

    void load() {
        status.setText("Loading from Nepal Rastra Bank…");
        LocalDate t = todayNepal();
        String url = String.format(API, t.minusDays(10), t);
        new Thread(() -> {
            HttpURLConnection c = null;
            try {
                c = (HttpURLConnection) new URL(url).openConnection();
                c.setConnectTimeout(15000); c.setReadTimeout(20000);
                c.setRequestProperty("Accept", "application/json");
                c.setRequestProperty("User-Agent", "Ganana-Android");
                try (InputStream in = c.getInputStream()) {
                    ByteArrayOutputStream bo = new ByteArrayOutputStream();
                    byte[] buf = new byte[8192]; int r;
                    while ((r = in.read(buf)) > 0) bo.write(buf, 0, r);
                    JSONObject o = new JSONObject(bo.toString("UTF-8"));
                    if (a.isFinishing()) return;
                    a.runOnUiThread(() -> {
                        try {
                            parse(o);
                            a.getPreferences(0).edit().putString("fx", o.toString()).apply();
                            show(false);
                        } catch (Exception e) { status.setText("NRB sent rates we could not read. " + (date.isEmpty() ? "" : "Showing " + date + ".")); }
                    });
                }
            } catch (Exception e) {
                if (!a.isFinishing()) a.runOnUiThread(() -> status.setText(rates.isEmpty() ? "No internet, or NRB's site is not answering. Try again later." : "Offline: showing the saved rates of " + date + "."));
            } finally {
                if (c != null) c.disconnect();
            }
        }).start();
    }

    void parse(JSONObject o) throws Exception {
        JSONArray days = o.getJSONObject("data").getJSONArray("payload");
        JSONObject last = null;
        for (int i = 0; i < days.length(); i++) {
            JSONObject d = days.getJSONObject(i);
            if (d.optJSONArray("rates") == null || d.getJSONArray("rates").length() == 0) continue;
            if (last == null || d.getString("date").compareTo(last.getString("date")) > 0) last = d;
        }
        if (last == null) throw new Exception("no rates");
        List<Rate> l = new ArrayList<>();
        JSONArray rs = last.getJSONArray("rates");
        for (int i = 0; i < rs.length(); i++) {
            JSONObject r = rs.getJSONObject(i), cur = r.getJSONObject("currency");
            Rate x = new Rate();
            try {
                x.iso = cur.getString("iso3"); x.name = cur.getString("name"); x.unit = Math.max(1, cur.getInt("unit"));
                x.buy = Double.parseDouble(r.getString("buy")); x.sell = Double.parseDouble(r.getString("sell"));
            } catch (Exception skip) { continue; } // one bad row should not hide the others
            if (x.buy > 0 && x.sell > 0) l.add(x);
        }
        if (l.isEmpty()) throw new Exception("no rates");
        rates = l;
        date = last.getString("date");
        published = last.optString("published_on", "");
    }

    void show(boolean cached) {
        LocalDate d = LocalDate.parse(date);
        Patro p = p();
        String bs = p.hasN(p.nOf(d)) ? " (" + p.bsText(p.nOf(d), true) + ")" : "";
        status.setText((cached ? "Saved rates for " : "Rates for ") + Patro.adText(d) + bs + (published.isEmpty() ? "" : "\nPublished by NRB " + published + " Nepal time"));
        list.removeAllViews();
        u.title(list, "All currencies");
        Ui.Table t = u.table(list);
        for (Rate r : rates) t.add(r.unit + " " + r.iso + " · " + r.name, "Buy " + n2(r.buy) + "\nSell " + n2(r.sell));
        String[] names = new String[rates.size()];
        int usd = 0;
        for (int i = 0; i < names.length; i++) { names[i] = rates.get(i).iso + " · " + rates.get(i).name; if ("USD".equals(rates.get(i).iso)) usd = i; }
        if (pick == 0) pick = usd;
        android.widget.Spinner sp = conv.findViewWithTag("cur");
        if (sp == null) {
            sp = new android.widget.Spinner(a);
            sp.setTag("cur");
            conv.addView(sp, 2, u.matchWrap());
            sp.setOnItemSelectedListener(new android.widget.AdapterView.OnItemSelectedListener() {
                public void onItemSelected(android.widget.AdapterView<?> av, android.view.View v, int pos, long id) { pick = pos; calc(); }
                public void onNothingSelected(android.widget.AdapterView<?> av) {}
            });
        }
        sp.setAdapter(new android.widget.ArrayAdapter<>(a, android.R.layout.simple_spinner_dropdown_item, names));
        sp.setSelection(Math.min(pick, names.length - 1));
        calc();
    }

    void calc() {
        if (convT == null) return;
        convT.clear();
        if (rates.isEmpty() || pick >= rates.size()) return;
        Rate r = rates.get(pick);
        double v = Ui.num0(amount);
        if (dir.sel == 0) {
            convT.add("You get when you sell (NRB buying)", money(v * r.buy / r.unit), true);
            convT.add("It costs when you buy (NRB selling)", money(v * r.sell / r.unit));
        } else {
            convT.add("Rs " + n2(v) + " buys (NRB selling)", n4(v / r.sell * r.unit) + " " + r.iso, true);
            convT.add("Selling " + r.iso + " for Rs " + n2(v) + " needs", n4(v / r.buy * r.unit) + " " + r.iso);
        }
        convT.note("Rates of " + date + " · " + r.unit + " " + r.iso + " = Rs " + n2(r.buy) + " / " + n2(r.sell));
    }
}
