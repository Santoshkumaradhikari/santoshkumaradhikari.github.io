package np.com.santoshkumaradhikari.glasshome;

import android.annotation.SuppressLint;
import android.graphics.*;
import android.os.Build;
import android.view.*;
import android.widget.*;

/** A screen whose content scrolls edge to edge, behind both of the phone's bars. A soft shade keeps the clock and signal icons readable. */
@SuppressLint("ViewConstructor")
final class Bleed extends FrameLayout {
    private final HomeActivity h;private final Paint shade=new Paint();private ScrollView scroll;private int top;
    Bleed(HomeActivity h){super(h);this.h=h;setBackgroundColor(0x40000000);setOnApplyWindowInsetsListener((v,w)->{
        if(Build.VERSION.SDK_INT>=30){Insets i=w.getInsets(WindowInsets.Type.systemBars()|WindowInsets.Type.displayCutout());clear(i.left,i.top,i.right,i.bottom);}else old(w);
        return w;
    });}
    @SuppressWarnings("deprecation") private void old(WindowInsets w){clear(w.getSystemWindowInsetLeft(),w.getSystemWindowInsetTop(),w.getSystemWindowInsetRight(),Math.min(w.getSystemWindowInsetBottom(),h.d(56)));}
    void fill(ScrollView s){scroll=s;s.setClipToPadding(false);s.setPadding(h.d(9),h.d(36),h.d(9),h.d(40));addView(s,new LayoutParams(-1,-1));}
    private void clear(int l,int t,int r,int b){
        top=t;shade.setShader(t<=0?null:new LinearGradient(0,0,0,t*1.35f,new int[]{0xB3000000,0x80000000,0},new float[]{0,.6f,1},Shader.TileMode.CLAMP));
        if(scroll!=null)scroll.setPadding(l+h.d(9),t+h.d(10),r+h.d(9),b+h.d(24));invalidate();
    }
    @Override protected void dispatchDraw(Canvas c){
        super.dispatchDraw(c);
        if(top>0&&scroll!=null&&scroll.getScrollY()>0)c.drawRect(0,0,getWidth(),top*1.35f,shade);
    }
}
