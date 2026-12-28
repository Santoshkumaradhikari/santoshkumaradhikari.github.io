package np.com.santoshkumaradhikari.glasshome;

import android.app.Notification;
import android.content.*;
import android.os.*;
import android.service.notification.*;
import java.util.*;

/** Knows which apps have a notification waiting, for the dots on icons. It keeps app names only and never reads what a notification says. Off until the owner allows it in Android Settings. */
public final class Dots extends NotificationListenerService {
    static volatile Set<String> waiting=Collections.emptySet();
    static volatile Runnable changed;
    private void count(){
        Set<String> now=new HashSet<>();
        try{
            StatusBarNotification[] all=getActiveNotifications();RankingMap ranks=getCurrentRanking();
            if(all!=null)for(StatusBarNotification n:all){
                if(n.isOngoing()||(n.getNotification().flags&Notification.FLAG_GROUP_SUMMARY)!=0)continue;
                Ranking r=new Ranking();if(ranks!=null&&ranks.getRanking(n.getKey(),r)&&!r.canShowBadge())continue;
                now.add(n.getPackageName());
            }
        }catch(RuntimeException ignored){}
        tell(now);
    }
    private static void tell(Set<String> now){if(now.equals(waiting))return;waiting=now;Runnable r=changed;if(r!=null)new Handler(Looper.getMainLooper()).post(r);}
    @Override public void onListenerConnected(){count();}
    @Override public void onListenerDisconnected(){tell(Collections.emptySet());}
    @Override public void onNotificationPosted(StatusBarNotification n){count();}
    @Override public void onNotificationRemoved(StatusBarNotification n){count();}
    static boolean allowed(Context c){
        String on=android.provider.Settings.Secure.getString(c.getContentResolver(),"enabled_notification_listeners");
        if(on!=null)for(String s:on.split(":")){ComponentName n=ComponentName.unflattenFromString(s);if(n!=null&&n.getPackageName().equals(c.getPackageName()))return true;}
        return false;
    }
}
