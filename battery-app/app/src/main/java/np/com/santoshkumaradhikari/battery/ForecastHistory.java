package np.com.santoshkumaradhikari.battery;
import android.content.Context;
import android.os.BatteryManager;
import android.os.SystemClock;
import java.util.*;
/** Shared estimate on every surface; refresh bounded history at most once per minute. */
final class ForecastHistory {
    private static long polled=-1;
    private static List<ScientificMetrics.Edge> edges=Collections.emptyList();
    static synchronized long full(Context c,BatteryReader.Snap s){
        if(!s.isCharging()||!s.isPlugged())return -1;
        long t=SystemClock.elapsedRealtime();
        if(polled<0||t<polled||t-polled>=60_000){
            List<ScientificMetrics.Edge> next=new ArrayList<>();
            long now=System.currentTimeMillis();
            for(Db.Sample x:Db.get(c).samples(now-3*Stats.DAY,now)){
                if(x.elapsed<=0)continue; // legacy imported samples lack a monotonic anchor
                next.add(new ScientificMetrics.Edge(x.ts,x.elapsed,x.level,x.plugged,x.status==BatteryManager.BATTERY_STATUS_CHARGING||(x.status==BatteryManager.BATTERY_STATUS_FULL&&x.level==100),x.screen,x.temp));
            }
            edges=next;polled=t;
        }
        return cachedFull(s);
    }
    static synchronized long cachedFull(BatteryReader.Snap s){
        if(polled<0||SystemClock.elapsedRealtime()-polled>120_000||!s.isCharging()||!s.isPlugged())return -1;
        return ScientificMetrics.curve(edges,s.level,100,s.plugged,s.screenOn,s.tempC).median;
    }
}
