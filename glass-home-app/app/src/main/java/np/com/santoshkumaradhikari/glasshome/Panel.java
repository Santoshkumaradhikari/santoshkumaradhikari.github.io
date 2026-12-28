package np.com.santoshkumaradhikari.glasshome;

import android.annotation.SuppressLint;
import android.graphics.*;
import android.graphics.drawable.Drawable;
import android.os.Build;
import android.view.*;
import android.widget.*;
import java.util.*;

/** A menu beside what was held, or a box over the screen. It is part of Glass Home's own screen, so a finger can go straight from the menu to dragging. */
@SuppressLint("ViewConstructor")
final class Panel extends FrameLayout {
    static final int CENTRE=0,BOTTOM=1,TOP=2,TALL=3;
    static final class Act{final int icon;final String name;final Runnable go;Act(int icon,String name,Runnable go){this.icon=icon;this.name=name;this.go=go;}}
    private final HomeActivity h;private final View box;private final Rect beside;private final int place;
    private Runnable closed;private boolean closing;
    /** Beside is in window coordinates, or null for a box placed by itself. */
    Panel(HomeActivity h,View box,Rect beside,int place,Runnable closed){
        super(h);this.h=h;this.box=box;this.beside=beside;this.place=place;this.closed=closed;
        setBackgroundColor(beside!=null?0x40000000:0x73000000);setClickable(true);setSoundEffectsEnabled(false);setOnClickListener(v->close());
        box.setClickable(true);addView(box,new LayoutParams(-1,-2));
        setOnApplyWindowInsetsListener((v,w)->{
            if(Build.VERSION.SDK_INT>=30){android.graphics.Insets i=w.getInsets(WindowInsets.Type.systemBars()|WindowInsets.Type.displayCutout()|WindowInsets.Type.ime());v.setPadding(i.left,i.top,i.right,i.bottom);}
            else old(v,w);
            return w;
        });
    }
    @SuppressWarnings("deprecation") private static void old(View v,WindowInsets w){v.setPadding(w.getSystemWindowInsetLeft(),w.getSystemWindowInsetTop(),w.getSystemWindowInsetRight(),w.getSystemWindowInsetBottom());}
    @Override protected void onMeasure(int ws,int hs){
        int w=MeasureSpec.getSize(ws),t=MeasureSpec.getSize(hs),room=w-getPaddingLeft()-getPaddingRight()-h.d(28),high=t-getPaddingTop()-getPaddingBottom()-h.d(24);
        setMeasuredDimension(w,t);
        int wide=Math.min(room,h.d(beside!=null?292:520));
        box.measure(MeasureSpec.makeMeasureSpec(wide,MeasureSpec.EXACTLY),MeasureSpec.makeMeasureSpec(Math.max(0,high),place==TALL?MeasureSpec.EXACTLY:MeasureSpec.AT_MOST));
    }
    @Override protected void onLayout(boolean changed,int l,int t,int r,int b){
        int w=box.getMeasuredWidth(),t2=box.getMeasuredHeight(),gap=h.d(10),top=getPaddingTop()+gap,bottom=b-t-getPaddingBottom()-gap,x=(getPaddingLeft()+r-l-getPaddingRight()-w)/2,y;
        if(beside!=null){
            x=Math.max(getPaddingLeft()+gap,Math.min(r-l-getPaddingRight()-gap-w,beside.centerX()-w/2));
            y=beside.top-t2-gap>=top?beside.top-t2-gap:beside.bottom+gap+t2<=bottom?beside.bottom+gap:Math.max(top,bottom-t2);
            box.setPivotX(Math.max(0,Math.min(w,beside.centerX()-x)));box.setPivotY(y<beside.top?t2:0);
        }else y=place==BOTTOM?bottom-t2:place==TOP?top:Math.max(top,top+(bottom-top-t2)/2);
        box.layout(x,y,x+w,y+t2);
    }
    void open(ViewGroup root){
        root.addView(this,new LayoutParams(-1,-1));requestApplyInsets();
        setAlpha(0);animate().alpha(1).setDuration(130).start();
        box.setScaleX(.88f);box.setScaleY(.88f);box.animate().scaleX(1).scaleY(1).setDuration(190).setInterpolator(new android.view.animation.DecelerateInterpolator(2)).start();
        box.setFocusableInTouchMode(true);box.requestFocus();
    }
    void close(){
        if(closing)return;closing=true;setClickable(false);
        android.view.inputmethod.InputMethodManager m=h.getSystemService(android.view.inputmethod.InputMethodManager.class);if(m!=null)m.hideSoftInputFromWindow(getWindowToken(),0);
        Runnable then=closed;closed=null;h.panelClosed(this);
        animate().alpha(0).setDuration(110).withEndAction(()->{if(getParent()!=null)((ViewGroup)getParent()).removeView(this);}).start();
        if(then!=null)then.run();
    }
    @Override public boolean dispatchTouchEvent(MotionEvent e){return !closing&&super.dispatchTouchEvent(e);}

    // ---------------------------------------------------------------- what goes inside
    static LinearLayout box(HomeActivity h,String title){
        LinearLayout b=h.column();b.setPadding(h.d(12),h.d(12),h.d(12),h.d(12));h.plain();b.setBackground(h.glass(h.surface(),26,h.edge()));b.setElevation(h.d(8));
        if(title!=null){TextView t=h.text(title,17,h.ink(),true);t.setPadding(h.d(8),h.d(2),h.d(8),h.d(6));t.setMaxLines(1);t.setEllipsize(android.text.TextUtils.TruncateAt.END);b.addView(t);}
        return b;
    }
    /** One line with a picture, as wide as the box. */
    static View line(HomeActivity h,Drawable icon,int size,String name,String under,Runnable go){
        LinearLayout r=h.horiz();r.setPadding(h.d(8),h.d(4),h.d(8),h.d(4));r.setMinimumHeight(h.d(50));r.setBackground(h.press(16));r.setFocusable(true);
        ImageView i=new ImageView(h);i.setImageDrawable(icon);i.setScaleType(ImageView.ScaleType.FIT_CENTER);r.addView(i,new LinearLayout.LayoutParams(h.d(size),h.d(size)));
        LinearLayout c=h.column();TextView t=h.text(name,15,h.ink(),false);t.setMaxLines(2);t.setEllipsize(android.text.TextUtils.TruncateAt.END);c.addView(t);
        if(under!=null)c.addView(h.text(under,12,h.sub(),false));
        LinearLayout.LayoutParams p=new LinearLayout.LayoutParams(0,-2,1);p.setMarginStart(h.d(14));r.addView(c,p);r.setContentDescription(name);r.setOnClickListener(v->go.run());return r;
    }
    /** Actions as pictures with names, four across. */
    static void acts(HomeActivity h,LinearLayout into,List<Act> acts,Runnable first){
        LinearLayout row=null;int across=acts.size()==5||acts.size()==6||acts.size()==3?3:4;
        for(int n=0;n<acts.size();n++){
            if(n%across==0){row=h.horiz();row.setGravity(Gravity.TOP);h.add(into,row,4);}
            Act a=acts.get(n);LinearLayout c=h.column();c.setGravity(Gravity.CENTER_HORIZONTAL);c.setPadding(0,h.d(8),0,h.d(8));c.setMinimumHeight(h.d(66));c.setBackground(h.press(16));
            ImageView i=new ImageView(h);i.setImageResource(a.icon);i.setColorFilter(h.accent());i.setScaleType(ImageView.ScaleType.CENTER);c.addView(i,new LinearLayout.LayoutParams(h.d(28),h.d(28)));
            TextView t=h.text(a.name,12,h.ink(),false);t.setGravity(Gravity.CENTER);t.setMaxLines(2);h.add(c,t,3);
            c.setFocusable(true);c.setContentDescription(a.name);c.setOnClickListener(v->{first.run();a.go.run();});h.split(row,c);
        }
        if(row!=null)for(int n=acts.size();n%across!=0;n++)h.gap(row);
    }
}
