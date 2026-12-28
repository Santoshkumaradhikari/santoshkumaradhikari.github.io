package np.com.santoshkumaradhikari.glasshome;

import android.accessibilityservice.AccessibilityService;
import android.os.Build;
import android.view.accessibility.AccessibilityEvent;

/** Turns the screen off for "double tap to lock". It asks Android for no events and cannot see the screen. Off until the owner allows it in Android Settings. */
public final class LockService extends AccessibilityService {
    private static LockService on;
    @Override protected void onServiceConnected(){on=this;}
    @Override public boolean onUnbind(android.content.Intent i){on=null;return super.onUnbind(i);}
    @Override public void onDestroy(){on=null;super.onDestroy();}
    @Override public void onAccessibilityEvent(AccessibilityEvent e){}
    @Override public void onInterrupt(){}
    static boolean ready(){return on!=null&&Build.VERSION.SDK_INT>=28;}
    static boolean lock(){return Build.VERSION.SDK_INT>=28&&on!=null&&on.performGlobalAction(GLOBAL_ACTION_LOCK_SCREEN);}
}
