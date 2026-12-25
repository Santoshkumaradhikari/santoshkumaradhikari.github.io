package np.com.santoshkumaradhikari.battery;

import android.service.dreams.DreamService;
import android.os.Handler;
import android.os.Looper;

/** Android, not a background activity, starts this screensaver when charging and idle. */
public final class ChargingDream extends DreamService {
    private Handler handler;
    private ChargingDashboard dashboard;
    private Prefs prefs;
    private final Runnable tick=new Runnable(){
        @Override public void run(){
            if(dashboard==null)return;
            Calibrator cal=Calibrator.load(prefs.s(Prefs.CAL,null));
            BatteryReader.Snap s=BatteryReader.readView(ChargingDream.this,cal);
            if(!prefs.b(Prefs.CHARGE_SCREEN,true)||!s.isPlugged()){finish();return;}
            dashboard.refresh(s,cal);
            handler.postDelayed(this,5000);
        }
    };
    @Override public void onAttachedToWindow(){
        super.onAttachedToWindow();
        prefs=new Prefs(this);handler=new Handler(Looper.getMainLooper());
        setInteractive(false);setFullscreen(true);setScreenBright(false);
        dashboard=new ChargingDashboard(this,true);setContentView(dashboard);
    }
    @Override public void onDreamingStarted(){super.onDreamingStarted();handler.removeCallbacks(tick);handler.post(tick);}
    @Override public void onDreamingStopped(){if(handler!=null)handler.removeCallbacks(tick);super.onDreamingStopped();}
    @Override public void onDetachedFromWindow(){if(handler!=null)handler.removeCallbacks(tick);dashboard=null;super.onDetachedFromWindow();}
}
