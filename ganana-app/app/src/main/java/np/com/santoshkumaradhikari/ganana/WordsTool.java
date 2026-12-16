package np.com.santoshkumaradhikari.ganana;

import android.content.ClipData;
import android.content.ClipboardManager;
import android.content.Context;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

import java.math.BigDecimal;

/** Amounts in words (for cheques and documents) in Nepali and English, and a BS date written out in words. */
class WordsTool extends Tool {
    EditText amt;
    TextView ne, en, grp, dateT;
    int n;

    @Override void build() {
        LinearLayout c = u.card(root);
        u.title(c, "Amount in words · अक्षरमा");
        u.sub(c, "For cheques, receipts and deeds. Uses lakh and crore, as in Nepal. Tap a line to copy it.");
        amt = u.field(c, "Amount (Rs)", "125050.50", this::calc);
        grp = u.heading(c, "");
        ne = u.para(c, "");
        ne.setTextSize(17);
        en = u.para(c, "");
        ne.setOnClickListener(v -> copy(ne.getText()));
        en.setOnClickListener(v -> copy(en.getText()));
        LinearLayout d = u.card(root);
        u.title(d, "Date in words · मिति अक्षरमा");
        n = p().nOf(todayNepal());
        u.button(d, "Pick a BS date", v -> Pickers.bs(a, p(), n, k -> { n = k; date(); }));
        dateT = u.para(d, "");
        dateT.setTextSize(17);
        dateT.setOnClickListener(v -> copy(dateT.getText()));
        calc();
        date();
    }

    void copy(CharSequence s) {
        ((ClipboardManager) a.getSystemService(Context.CLIPBOARD_SERVICE)).setPrimaryClip(ClipData.newPlainText("Ganana", s));
        Toast.makeText(a, "Copied", Toast.LENGTH_SHORT).show();
    }

    void calc() {
        if (en == null) return;
        String s = Nepali.ascii(amt.getText().toString()).replace(",", "").trim();
        try {
            BigDecimal b = new BigDecimal(s);
            if (b.signum() < 0 || b.compareTo(new BigDecimal("1e15")) >= 0) throw new NumberFormatException();
            grp.setText("Rs " + Nepali.group(b.doubleValue(), 2) + " · रु " + Nepali.digits(Nepali.group(b.doubleValue(), 2)));
            ne.setText(Nepali.rupeesNe(b));
            en.setText(Nepali.rupeesEn(b));
        } catch (Exception e) {
            grp.setText("");
            ne.setText("Enter an amount (up to 99 kharab).");
            en.setText("");
        }
    }

    void date() {
        Patro p = p();
        int[] b = p.fromN(n);
        String s = "विक्रम संवत् " + Nepali.wordsNe(b[0]) + " साल " + Patro.MONTH_NE[b[1] - 1] + " " + Nepali.wordsNe(b[2]) + " गते " + Patro.WEEK_NE[p.weekday(n)]
                + "\n(" + Nepali.digits(b[0]) + "/" + Nepali.digits(String.format(java.util.Locale.US, "%02d", b[1])) + "/" + Nepali.digits(String.format(java.util.Locale.US, "%02d", b[2])) + ")"
                + "\n\n" + "Bikram Sambat " + Nepali.wordsEn(b[0]) + ", " + Patro.MONTH_EN[b[1] - 1] + " " + Nepali.wordsEn(b[2]) + ", " + Patro.WEEK_EN[p.weekday(n)]
                + "\n= " + Patro.adText(p.ad(n));
        dateT.setText(s);
    }
}
