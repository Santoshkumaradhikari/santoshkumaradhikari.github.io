package np.com.santoshkumaradhikari.glasshome;

import android.annotation.SuppressLint;
import android.content.Context;
import android.view.*;
import android.widget.FrameLayout;

/** Holds a widget and notices a long press anywhere on it, even where the widget handles taps itself. */
@SuppressLint("ViewConstructor")
final class WidgetBox extends FrameLayout {
    private final Runnable held;
    private float x,y;private boolean fired;
    WidgetBox(Context c,Runnable onHold){
        super(c);
        held=()->{fired=true;performHapticFeedback(HapticFeedbackConstants.LONG_PRESS);onHold.run();};
        // For TalkBack and keyboards, which cannot use the touch route below.
        setOnLongClickListener(v->{onHold.run();return true;});
    }
    @Override public boolean onInterceptTouchEvent(MotionEvent e){
        switch(e.getActionMasked()){
            case MotionEvent.ACTION_DOWN:x=e.getX();y=e.getY();fired=false;postDelayed(held,ViewConfiguration.getLongPressTimeout()+80);break;
            case MotionEvent.ACTION_MOVE:float slop=ViewConfiguration.get(getContext()).getScaledTouchSlop();if(Math.abs(e.getX()-x)>slop||Math.abs(e.getY()-y)>slop)removeCallbacks(held);break;
            case MotionEvent.ACTION_UP:case MotionEvent.ACTION_CANCEL:removeCallbacks(held);break;
            default:break;
        }
        return fired;
    }
    @SuppressLint("ClickableViewAccessibility") @Override public boolean onTouchEvent(MotionEvent e){
        int a=e.getActionMasked();
        if(a==MotionEvent.ACTION_UP||a==MotionEvent.ACTION_CANCEL)removeCallbacks(held);
        else if(a==MotionEvent.ACTION_MOVE&&(Math.abs(e.getX()-x)>24||Math.abs(e.getY()-y)>24))removeCallbacks(held);
        return true;
    }
    @Override protected void onDetachedFromWindow(){removeCallbacks(held);super.onDetachedFromWindow();}
}
