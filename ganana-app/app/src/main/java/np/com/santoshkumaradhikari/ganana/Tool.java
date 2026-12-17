package np.com.santoshkumaradhikari.ganana;

import android.app.Activity;
import android.content.Context;
import android.widget.LinearLayout;

import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.time.LocalDate;
import java.time.ZoneId;

/** One screen of the app. Subclasses fill root and recalculate when an input changes. */
abstract class Tool {
    static final ZoneId NEPAL = ZoneId.of("Asia/Kathmandu");

    Ui u;
    Activity a;
    LinearLayout root;

    abstract void build();

    void init(Activity a, Ui u, LinearLayout root) { this.a = a; this.u = u; this.root = root; }

    static Patro patro;

    static synchronized Patro patro(Context c) {
        if (patro == null) {
            try (InputStream in = c.getAssets().open("patro.txt")) {
                ByteArrayOutputStream bo = new ByteArrayOutputStream();
                byte[] buf = new byte[16384];
                int r;
                while ((r = in.read(buf)) > 0) bo.write(buf, 0, r);
                long t0 = System.nanoTime();
                patro = new Patro(bo.toString("UTF-8"));
                android.util.Log.i("Ganana", "patro parsed in " + (System.nanoTime() - t0) / 1000000 + " ms");
            } catch (Exception e) { throw new RuntimeException(e); }
        }
        return patro;
    }

    Patro p() { return patro(a); }

    static LocalDate todayNepal() { return LocalDate.now(NEPAL); }

    static String money(double v) { return Double.isNaN(v) || Double.isInfinite(v) ? "—" : Nepali.rs(v); }
    static String pct(double v) { return Double.isNaN(v) ? "—" : Nepali.group(v, 2) + " %"; }
    static String n2(double v) { return Double.isNaN(v) ? "—" : Nepali.group(v, 2); }
    static String n4(double v) {
        if (Double.isNaN(v)) return "—";
        String s = Nepali.group(v, 4);
        if (s.contains(".")) { s = s.replaceAll("0+$", ""); if (s.endsWith(".")) s = s.substring(0, s.length() - 1); }
        return s;
    }

    // ---------- Registry ----------
    static final class Entry {
        final String id, icon, title, sub; final int tint; final String group;
        Entry(String group, String id, String icon, String title, String sub, int tint) { this.group = group; this.id = id; this.icon = icon; this.title = title; this.sub = sub; this.tint = tint; }
    }

    static final Entry[] ALL = {
            new Entry("Calendar · पात्रो", "calendar", "📅", "Patro", "BS calendar · पात्रो", 0xFF0E5C61),
            new Entry("Calendar · पात्रो", "convert", "🔁", "Date converter", "BS ↔ AD · मिति", 0xFF2F6FB0),
            new Entry("Calendar · पात्रो", "panchang", "🌙", "Panchang", "Tithi, nakshatra · पञ्चाङ्ग", 0xFF6B4FB3),
            new Entry("Calendar · पात्रो", "festivals", "🪔", "Festivals", "Holidays · चाडपर्व", 0xFFC4362C),
            new Entry("Calendar · पात्रो", "age", "🎂", "Age & days", "Age, date gap · उमेर", 0xFFB3478A),
            new Entry("Calendar · पात्रो", "datecalc", "🗓️", "Add days", "Working days · मिति हिसाब", 0xFF3D6A8A),
            new Entry("Calendar · पात्रो", "worldtime", "🌍", "World time", "Nepal & abroad · समय", 0xFF2C7A99),
            new Entry("Culture · संस्कृति", "fguide", "🪔", "Festival guide", "Stories, rituals · चाडपर्व", 0xFFB0102C),
            new Entry("Culture · संस्कृति", "rashifal", "♈", "Rashi & saait", "Chandra bal, Rahu kaal · राशि", 0xFF6B4FB3),
            new Entry("Culture · संस्कृति", "facts", "🏔️", "Nepal facts", "Provinces, symbols · नेपाल", 0xFF1C3F94),
            new Entry("Culture · संस्कृति", "ukhan", "📜", "Ukhan & words", "Proverbs, words · उखान", 0xFF8C5A1F),
            new Entry("Money · पैसा", "emi", "🏦", "Loan EMI", "Bank loan · किस्ता", 0xFF1F7A45),
            new Entry("Money · पैसा", "meter", "⚖️", "Meter byaj", "Village lending · मिटर ब्याज", 0xFFB5451B),
            new Entry("Money · पैसा", "salary", "💼", "Income tax", "Salary 2083/84 · आयकर", 0xFF7A3E9D),
            new Entry("Money · पैसा", "interest", "📈", "Interest", "Simple & compound · ब्याज", 0xFF2E7D8C),
            new Entry("Money · पैसा", "savings", "🐷", "Savings & SIP", "RD, monthly saving · बचत", 0xFFB0527A),
            new Entry("Money · पैसा", "fd", "💰", "Fixed deposit", "FD with TDS · मुद्दती", 0xFF8A6D1F),
            new Entry("Money · पैसा", "share", "📊", "Share & IPO", "NEPSE profit · सेयर", 0xFF2F4FB0),
            new Entry("Money · पैसा", "bonus", "🎁", "Bonus & dividend", "Book closure · लाभांश", 0xFF3B5CC4),
            new Entry("Money · पैसा", "vat", "🧾", "VAT 13 %", "Add or remove · भ्याट", 0xFF5E6670),
            new Entry("Money · पैसा", "forex", "💱", "Exchange rates", "NRB, live · विदेशी मुद्रा", 0xFF0F7B6C),
            new Entry("Money · पैसा", "percent", "🏷️", "Percent", "Discount, margin · प्रतिशत", 0xFF8C5A1F),
            new Entry("Home & health · घर र स्वास्थ्य", "nea", "💡", "Electricity bill", "NEA units · बिजुली", 0xFFB8860B),
            new Entry("Home & health · घर र स्वास्थ्य", "body", "🩺", "BMI & health", "Weight, energy · स्वास्थ्य", 0xFF2E8B57),
            new Entry("Home & health · घर र स्वास्थ्य", "pregnancy", "🤰", "Due date", "Pregnancy · गर्भ", 0xFFC2477A),
            new Entry("Home & health · घर र स्वास्थ्य", "gpa", "🎓", "GPA", "SEE & NEB · ग्रेड", 0xFF4B5DB5),
            new Entry("Measures · नापतौल", "land", "🏞️", "Land area", "Ropani · Bigha · जग्गा", 0xFF4E7A1F),
            new Entry("Measures · नापतौल", "gold", "🪙", "Gold & silver", "Tola, lal · सुन चाँदी", 0xFFC08A12),
            new Entry("Measures · नापतौल", "units", "📏", "Units", "Mana-pathi, length, °C · एकाइ", 0xFF8B5A2B),
            new Entry("Measures · नापतौल", "words", "🔤", "In words", "Numbers & dates · अक्षरमा", 0xFF7A4FB3),
    };

    static Entry entry(String id) {
        if (id.startsWith("calc:")) { Calc c = Catalog.get(id.substring(5)); if (c != null) return Catalog.entry(c); }
        if (id.startsWith("fest:")) { Culture.Fest f = Culture.fest(id.substring(5)); return new Entry("Culture · संस्कृति", id, f.icon, f.en, f.ne + " · Festival guide", 0xFFB0102C); }
        if (id.startsWith("cat:")) { String cat = id.substring(4); int i = Catalog.catIndex(cat); return new Entry(cat, id, Catalog.CAT_ICON[i], cat, Catalog.count(cat) + " calculators · " + Catalog.CAT_NE[i], Catalog.CAT_TINT[i]); }
        for (Entry e : ALL) if (e.id.equals(id)) return e;
        return ALL[0];
    }

    static Tool make(String id) {
        if (id.startsWith("calc:")) { Calc c = Catalog.get(id.substring(5)); if (c != null) return new CalcTool(c); }
        if (id.startsWith("cat:")) return new CatalogTool(id.substring(4));
        if (id.startsWith("fest:")) return new CultureTools.Detail(id.substring(5));
        switch (id) {
            case "fguide": return new CultureTools.Guide();
            case "rashifal": return new CultureTools.Rashi();
            case "facts": return new CultureTools.Facts();
            case "ukhan": return new CultureTools.Ukhan();
            case "convert": return new ConverterTool();
            case "panchang": return new PanchangTool();
            case "festivals": return new FestivalsTool();
            case "age": return new AgeTool();
            case "emi": return new EmiTool();
            case "meter": return new MeterByajTool();
            case "interest": return new InterestTool();
            case "fd": return new FdTool();
            case "share": return new ShareTool();
            case "vat": return new VatTool();
            case "forex": return new ForexTool();
            case "land": return new LandTool();
            case "gold": return new GoldTool();
            case "units": return new UnitsTool();
            case "words": return new WordsTool();
            case "datecalc": return new DateCalcTool();
            case "worldtime": return new WorldTimeTool();
            case "salary": return new SalaryTool();
            case "savings": return new SavingsTool();
            case "bonus": return new BonusTool();
            case "percent": return new PercentTool();
            case "nea": return new NeaTool();
            case "body": return new BodyTool();
            case "pregnancy": return new PregnancyTool();
            case "gpa": return new GpaTool();
            default: return new CalendarTool();
        }
    }
}
