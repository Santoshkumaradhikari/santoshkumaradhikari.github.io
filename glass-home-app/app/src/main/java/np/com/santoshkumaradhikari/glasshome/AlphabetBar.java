package np.com.santoshkumaradhikari.glasshome;

import android.annotation.SuppressLint;
import android.content.Context;
import android.graphics.*;
import android.view.*;
import java.util.*;
import java.util.function.IntConsumer;

/** Letters down the side of All apps. Touch or slide to jump. Search does the same job for TalkBack users. */
@SuppressLint("ViewConstructor")
final class AlphabetBar extends View {
    private final Paint paint=new Paint(Paint.ANTI_ALIAS_FLAG);
    private final IntConsumer jump;
    private final int quiet,strong;
    private final float text;
    private List<String> letters=new ArrayList<>();
    private int now=-1;
    interface Touch{void at(String letter,float y);}
    private Touch touch;
    /** Told which letter is under the finger, and nothing when it lifts. */
    void onTouch(Touch t){touch=t;}
    AlphabetBar(Context c,int quiet,int strong,float textPx,IntConsumer jump){
        super(c);this.quiet=quiet;this.strong=strong;this.text=textPx;this.jump=jump;
        paint.setTextAlign(Paint.Align.CENTER);
        setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_NO);
    }
    /** For letters over a wallpaper. */
    void shade(){paint.setShadowLayer(text*.25f,0,1,0xB3000000);}
    void setLetters(List<String> next){letters=next;now=-1;setVisibility(next.size()>2?VISIBLE:INVISIBLE);invalidate();}
    /** At the edge of the screen, a slide along the letters must not count as Android's Back swipe. */
    @Override protected void onLayout(boolean changed,int l,int t,int r,int b){
        super.onLayout(changed,l,t,r,b);if(android.os.Build.VERSION.SDK_INT>=29)setSystemGestureExclusionRects(Collections.singletonList(new Rect(0,0,r-l,b-t)));
    }
    private float step(){return Math.min(text*1.9f,(getHeight()-getPaddingTop()-getPaddingBottom())/(float)Math.max(1,letters.size()));}
    private float top(){return (getHeight()-step()*letters.size())/2f;}
    @Override protected void onDraw(Canvas canvas){
        float step=step(),y=top();
        // On a short screen show fewer letters rather than overlapping ones; sliding still reaches all of them.
        int every=Math.max(1,(int)Math.ceil(text*1.15f/Math.max(1f,step)));
        for(int i=0;i<letters.size();i++){
            boolean on=i==now;if(!on&&i%every!=0)continue;
            paint.setColor(on?strong:quiet);paint.setTextSize(on?text*1.35f:text);paint.setTypeface(on?Typeface.DEFAULT_BOLD:Typeface.DEFAULT);
            canvas.drawText(letters.get(i),getWidth()/2f,y+step*(i+.5f)-(paint.ascent()+paint.descent())/2f,paint);
        }
    }
    @SuppressLint("ClickableViewAccessibility") @Override public boolean onTouchEvent(MotionEvent e){
        if(letters.isEmpty()||getVisibility()!=VISIBLE)return false;
        int a=e.getActionMasked();
        if(a==MotionEvent.ACTION_UP||a==MotionEvent.ACTION_CANCEL){now=-1;invalidate();if(touch!=null)touch.at(null,0);return true;}
        if(a==MotionEvent.ACTION_DOWN&&getParent()!=null)getParent().requestDisallowInterceptTouchEvent(true);
        int i=Math.max(0,Math.min(letters.size()-1,(int)((e.getY()-top())/step())));
        if(touch!=null)touch.at(letters.get(i),e.getY());
        if(i!=now){now=i;performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK);jump.accept(i);invalidate();}
        return true;
    }
}
