package np.com.santoshkumaradhikari.ganana;

import android.app.Activity;
import android.app.AlertDialog;
import android.app.DatePickerDialog;
import android.view.Gravity;
import android.widget.LinearLayout;
import android.widget.NumberPicker;

import java.time.LocalDate;

/** BS date picker (three wheels) and the system AD date picker, both returning a day number. */
final class Pickers {
    private Pickers() {}

    interface OnDay { void on(int n); }

    static void bs(Activity a, Patro p, int n, OnDay cb) {
        int[] b = p.fromN(Math.max(0, Math.min(p.total - 1, n)));
        LinearLayout row = new LinearLayout(a);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(Gravity.CENTER);
        NumberPicker y = new NumberPicker(a), m = new NumberPicker(a), d = new NumberPicker(a);
        String[] years = new String[p.y1 - p.y0 + 1];
        for (int i = 0; i < years.length; i++) years[i] = Nepali.digits(p.y0 + i) + " (" + (p.y0 + i) + ")";
        y.setMinValue(0); y.setMaxValue(years.length - 1); y.setDisplayedValues(years); y.setValue(b[0] - p.y0);
        String[] months = new String[12];
        for (int i = 0; i < 12; i++) months[i] = Patro.MONTH_NE[i] + " " + Patro.MONTH_EN[i];
        m.setMinValue(1); m.setMaxValue(12); m.setDisplayedValues(months); m.setValue(b[1]);
        Runnable fix = () -> {
            int len = p.monthLength(p.y0 + y.getValue(), m.getValue());
            int cur = d.getValue();
            d.setMaxValue(len);
            d.setValue(Math.min(cur, len));
        };
        d.setMinValue(1); d.setMaxValue(p.monthLength(b[0], b[1])); d.setValue(b[2]);
        y.setOnValueChangedListener((v, o, nv) -> fix.run());
        m.setOnValueChangedListener((v, o, nv) -> fix.run());
        y.setWrapSelectorWheel(false);
        row.addView(y, new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1.3f));
        row.addView(m, new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1.5f));
        row.addView(d, new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 0.8f));
        new AlertDialog.Builder(a)
                .setTitle("Pick a BS date · मिति छान्नुहोस्")
                .setView(row)
                .setPositiveButton("OK", (dlg, w) -> cb.on(p.toN(p.y0 + y.getValue(), m.getValue(), d.getValue())))
                .setNegativeButton("Cancel", null)
                .show();
    }

    static void ad(Activity a, Patro p, int n, OnDay cb) {
        LocalDate d = p.ad(Math.max(0, Math.min(p.total - 1, n)));
        DatePickerDialog dlg = new DatePickerDialog(a, (v, yy, mm, dd) -> {
            int k = p.nOf(LocalDate.of(yy, mm + 1, dd));
            if (p.hasN(k)) cb.on(k);
        }, d.getYear(), d.getMonthValue() - 1, d.getDayOfMonth());
        dlg.getDatePicker().setMinDate(p.ad(0).toEpochDay() * 86400000L);
        dlg.getDatePicker().setMaxDate(p.ad(p.total - 1).toEpochDay() * 86400000L);
        dlg.show();
    }
}
