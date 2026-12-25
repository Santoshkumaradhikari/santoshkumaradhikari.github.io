package np.com.santoshkumaradhikari.battery;

import android.app.Activity;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.view.WindowManager;

/** User-launched preview/manual charging dashboard; never launched from a background receiver. */
public final class ChargingActivity extends Activity {
    private ChargingDashboard dashboard;
    private final Handler handler=new Handler(Looper.getMainLooper());
    private final Runnable poll=new Runnable(){
        @Override public void run(){
            Calibrator cal=Calibrator.load(new Prefs(ChargingActivity.this).s(Prefs.CAL,null));
            dashboard.refresh(BatteryReader.readView(ChargingActivity.this,cal),cal);
            handler.postDelayed(this,5000);
        }
    };
    @Override protected void onCreate(Bundle state){
        super.onCreate(state);
        getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
        dashboard=new ChargingDashboard(this,false);
        dashboard.setOnClickListener(v->finish());setContentView(dashboard);
    }
    @Override protected void onResume(){super.onResume();handler.removeCallbacks(poll);handler.post(poll);}
    @Override protected void onPause(){handler.removeCallbacks(poll);super.onPause();}
}
