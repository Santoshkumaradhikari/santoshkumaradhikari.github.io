package np.com.santoshkumaradhikari.battery;

import android.content.Context;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.os.SystemClock;
import android.view.Gravity;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.TextView;
import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.Locale;
import java.util.Random;

/** Shared, read-only OLED charging dashboard. No access to unlocked activities from a dream. */
final class ChargingDashboard extends FrameLayout {
    private final Prefs prefs;
    private final LinearLayout content, gauge, details;
    private final TextView clock, date, source, current, watts, average, temp, volt, est, quality;
    private final Views.Ring ring;
    private final Random random = new Random();
    private long lastShift;
    private final int accent;
    private final boolean landscape;
    int dp(float v) { return Math.round(v * getResources().getDisplayMetrics().density); }
    ChargingDashboard(Context c, boolean dream) {
        super(c); prefs = new Prefs(c);
        setBackgroundColor(Color.BLACK);
        landscape = getResources().getConfiguration().orientation == android.content.res.Configuration.ORIENTATION_LANDSCAPE;
        int ci = Math.floorMod(prefs.i("aod_color",0), MainActivity.AOD_COLORS.length);
        accent = ci == 0 ? Views.PINK : MainActivity.AOD_COLORS[ci];
        content = new LinearLayout(c); content.setOrientation(LinearLayout.VERTICAL); content.setGravity(Gravity.CENTER);
        content.setPadding(dp(24),dp(12),dp(24),dp(12));
        addView(content,new LayoutParams(-1,-1));
        clock=label(landscape?30:48,0xFFF4F4F6);clock.setTypeface(Typeface.create("sans-serif-light",Typeface.NORMAL));content.addView(clock);
        date=label(13,0xFFC0C5CE);content.addView(date);
        LinearLayout body=new LinearLayout(c);body.setOrientation(landscape?LinearLayout.HORIZONTAL:LinearLayout.VERTICAL);body.setGravity(Gravity.CENTER);
        content.addView(body,new LinearLayout.LayoutParams(-1,0,1));
        gauge=new LinearLayout(c);gauge.setOrientation(LinearLayout.VERTICAL);gauge.setGravity(Gravity.CENTER);
        details=new LinearLayout(c);details.setOrientation(LinearLayout.VERTICAL);details.setGravity(Gravity.CENTER);
        body.addView(gauge,landscape?new LinearLayout.LayoutParams(0,-1,1):new LinearLayout.LayoutParams(-1,0,1));
        body.addView(details,landscape?new LinearLayout.LayoutParams(0,-1,1.35f):new LinearLayout.LayoutParams(-1,-2));
        ring=new Views.Ring(c).style(0xFF24282B,0xFFF5F5F5,0xFFBAC3C8,prefs.b("aod_ticks",true),300);
        if(ci==0)ring.colors(Views.CORAL,Views.PINK,Views.PURPLE);else ring.colors(accent,accent);
        gauge.addView(ring,new LinearLayout.LayoutParams(-1,0,1));
        source=label(14,accent);gauge.addView(source);
        LinearLayout first=row(); watts=tile(first,"Net battery power",accent);current=tile(first,"Instant current",0xFFD7F0E7);
        LinearLayout second=row();temp=tile(second,"Battery temp",0xFFF0D5A7);volt=tile(second,"Battery voltage",0xFFD2DDFB);
        LinearLayout third=row();est=tile(third,"Android time estimate",0xFFB9E2D7);average=tile(third,"Device avg. current",0xFFC9CBD0);
        quality=label(12,0xFFBBC4CB);quality.setPadding(0,dp(8),0,dp(4));details.addView(quality);
        TextView exit=label(12,0xFF9DA6AE);exit.setText(dream?"Tap to exit · Android controls screen lock":"Tap to close · lock stays protected");
        content.addView(exit);
    }
    private TextView label(int size,int color) {TextView v=new TextView(getContext());v.setTextSize(size);v.setTextColor(color);v.setGravity(Gravity.CENTER);return v;}
    private LinearLayout row(){LinearLayout r=new LinearLayout(getContext());r.setGravity(Gravity.CENTER);LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(-1,-2);lp.topMargin=dp(7);details.addView(r,lp);return r;}
    private TextView tile(LinearLayout row,String title,int color){
        LinearLayout card=new LinearLayout(getContext());card.setGravity(Gravity.CENTER);card.setOrientation(LinearLayout.VERTICAL);
        GradientDrawable bg=new GradientDrawable();bg.setColor(0xFF101416);bg.setCornerRadius(dp(14));bg.setStroke(dp(1),0xFF253035);card.setBackground(bg);
        card.setPadding(dp(5),dp(landscape?3:7),dp(5),dp(landscape?3:7));LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(0,-2,1);lp.setMargins(dp(4),0,dp(4),0);row.addView(card,lp);
        TextView val=label(landscape?14:16,color);val.setMaxLines(2);val.setTypeface(Typeface.create("sans-serif-medium",Typeface.NORMAL));card.addView(val);
        TextView t=label(11,0xFFBBC4CB);t.setText(title);card.addView(t);return val;
    }
    void refresh(BatteryReader.Snap s, Calibrator cal) {
        clock.setText(new SimpleDateFormat(prefs.b("aod_24",true)?"HH:mm":"h:mm a",Locale.getDefault()).format(new Date()));
        date.setText(new SimpleDateFormat("EEE, d MMM",Locale.getDefault()).format(new Date()));
        long now=SystemClock.elapsedRealtime();
        if(prefs.b("aod_shift",true)&&now-lastShift>=60000){lastShift=now;content.setTranslationX(dp(4)*(random.nextFloat()*2-1));content.setTranslationY(dp(4)*(random.nextFloat()*2-1));}
        boolean valid=s!=null&&ChargeDisplayValues.fresh(now,s.elapsed)&&s.present;
        if(!valid){ring.set(-1,false,-1,"—","Unavailable",null);source.setText("Waiting for battery readings");for(TextView v:new TextView[]{watts,current,average,temp,volt,est})v.setText("Unavailable");quality.setText("No recent valid poll");return;}
        String state=s.isFull()?"FULL":s.isCharging()&&s.isPlugged()?"CHARGING":s.isPlugged()?"PLUGGED · PAUSED":"ON BATTERY";
        ring.set(s.level,s.isCharging()&&s.isPlugged(),-1,s.level>=0?s.level+"%":"—",state,null);
        source.setText(s.plugLabel()+" · device reported");
        double avg=ChargeDisplayValues.avgMa(s.rawCurrentAvg,cal,s.isPlugged(),s.isCharging());
        watts.setText(ChargeDisplayValues.watts(s.powerW()));current.setText(ChargeDisplayValues.current(s.currentMa));average.setText(ChargeDisplayValues.current(avg));
        temp.setText(Double.isFinite(s.tempC)?Stats.f1(s.tempC)+" °C":"Unavailable");
        volt.setText(Double.isFinite(s.voltageMv)?Stats.f0(s.voltageMv)+" mV":"Unavailable");
        est.setText(s.isFull()?"Full":s.isCharging()&&s.isPlugged()&&s.chargeTimeRemainingMs>0?"≈ "+Stats.dur(s.chargeTimeRemainingMs):"Unavailable");
        quality.setText((ChargeDisplayValues.inconsistentZero(s.currentMa,avg)?"Instant sensor reports zero; average differs.\n":!Double.isFinite(s.currentMa)?"Instant current unavailable or unconfirmed.\n":"")+
           "Battery-side, not charger input · "+(cal.confident()?"unit/sign learned":"unit/sign unconfirmed")+"\nPolled just now; hardware sample age unknown");
    }
}
