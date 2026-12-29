package np.com.santoshkumaradhikari.glasshome;

import android.annotation.SuppressLint;
import android.content.Context;
import android.os.Bundle;
import android.view.*;
import android.view.accessibility.AccessibilityNodeInfo;
import android.widget.OverScroller;
import java.util.function.IntConsumer;

/** Full-width pages that follow the finger from side to side. */
@SuppressLint("ViewConstructor")
final class Pager extends ViewGroup {
    private final OverScroller scroller;private final IntConsumer changed;private final int slop;
    private VelocityTracker speed;private float downX,downY,startScroll,dragStartX;private boolean dragging,multi;private int page,gesturePage;
    private View firstShown,secondShown;
    static final String[] EFFECTS={"Slide","Fade","Depth","Cube","Zoom"};
    private int effect;private float pace=1;
    /** How pages change, and how long it takes compared with normal. */
    void style(int effect,float pace){this.effect=effect;this.pace=pace;shape(true);}
    Pager(Context c,IntConsumer changed){super(c);this.changed=changed;scroller=new OverScroller(c,new android.view.animation.DecelerateInterpolator(2f));slop=ViewConfiguration.get(c).getScaledTouchSlop();setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_YES);}
    int page(){return page;}
    /** Whether the page has come to rest. A page turning out of sight is not drawn, so its place is brought up to date here. */
    boolean still(){
        if(dragging)return false;if(scroller.isFinished())return true;
        scroller.computeScrollOffset();scrollTo(scroller.getCurrX(),0);return scroller.isFinished();
    }
    private int last(){return Math.max(0,getChildCount()-1);}
    void go(int to,boolean smooth){go(to,smooth,0);}
    private void go(int to,boolean smooth,float velocity){
        to=Math.max(0,Math.min(last(),to));int w=getWidth(),x=to*w,delta=x-getScrollX();
        boolean changedPage=page!=to;
        page=to;
        if(smooth&&w>0&&delta!=0&&android.animation.ValueAnimator.areAnimatorsEnabled()){
            scroller.startScroll(getScrollX(),0,delta,0,MotionTiming.duration(delta/(float)w,velocity/w,pace));postInvalidateOnAnimation();
        }else{scroller.forceFinished(true);scrollTo(x,0);shape(false);}
        // A rebuild invokes go(…, false) even on the same page to fill its cells.
        if(changedPage||!smooth)changed.accept(page);
    }
    @Override protected void onMeasure(int w,int h){
        int width=MeasureSpec.getSize(w),height=MeasureSpec.getSize(h);setMeasuredDimension(width,height);
        for(int i=0;i<getChildCount();i++)getChildAt(i).measure(MeasureSpec.makeMeasureSpec(width,MeasureSpec.EXACTLY),MeasureSpec.makeMeasureSpec(height,MeasureSpec.EXACTLY));
    }
    @Override protected void onLayout(boolean c,int l,int t,int r,int b){
        int w=r-l;for(int i=0;i<getChildCount();i++)getChildAt(i).layout(i*w,0,(i+1)*w,b-t);
        if(!dragging&&scroller.isFinished())scrollTo(Math.min(page,last())*w,0);
        shape(true);
    }
    @Override protected void onScrollChanged(int l,int t,int ol,int ot){super.onScrollChanged(l,t,ol,ot);shape(false);}
    /** Only the two pages intersecting the viewport need transform updates.
     *  Never traverse/reconfigure all app pages on every motion frame. */
    private void shape(boolean layout){
        int w=getWidth(),count=getChildCount();if(w<=0||count==0)return;
        int a=Math.max(0,Math.min(count-1,(int)Math.floor(getScrollX()/(double)w)));
        int b=getScrollX()>a*w&&a+1<count?a+1:-1;
        View one=getChildAt(a),two=b<0?null:getChildAt(b);
        if(layout){
            for(int i=0;i<count;i++){View v=getChildAt(i);v.setVisibility(v==one||v==two?VISIBLE:INVISIBLE);}
        }else{
            if(firstShown!=null&&firstShown!=one&&firstShown!=two)firstShown.setVisibility(INVISIBLE);
            if(secondShown!=null&&secondShown!=one&&secondShown!=two)secondShown.setVisibility(INVISIBLE);
        }
        transform(one,a,w,layout||one!=firstShown&&one!=secondShown);
        if(two!=null)transform(two,b,w,layout||two!=firstShown&&two!=secondShown);
        firstShown=one;secondShown=two;
    }
    private void transform(View v,int i,int w,boolean entered){
        if(v.getVisibility()!=VISIBLE)v.setVisibility(VISIBLE);
        // The normal slide uses the compositor's scrolling alone.
        if(effect==0&&!entered)return;
        float p=(i*w-getScrollX())/(float)w,far=Math.min(1,Math.abs(p));
        float alpha=1,scale=1,turn=0,shift=0,pivot=w/2f;
        switch(far==0?0:effect){
            case 1:alpha=1-far;shift=-p*w*.8f;break;
            case 2:if(p<0){alpha=1-far;scale=1-.18f*far;shift=-p*w;}break;
            case 3:turn=p*70;pivot=p<0?w:0;break;
            case 4:scale=1-.16f*far;alpha=1-.4f*far;break;
            default:break;
        }
        if(entered){v.setPivotY(getHeight()/2f);v.setCameraDistance(getResources().getDisplayMetrics().density*12000);}
        v.setPivotX(pivot);v.setAlpha(alpha);v.setScaleX(scale);v.setScaleY(scale);v.setRotationY(turn);v.setTranslationX(shift);v.setTranslationZ(effect==2?-Math.max(0,-p):0);
    }
    @Override public boolean shouldDelayChildPressedState(){return true;}
    private void track(MotionEvent e){if(speed==null)speed=VelocityTracker.obtain();speed.addMovement(e);}
    private void done(){dragging=false;multi=false;if(speed!=null){speed.recycle();speed=null;}}
    private void begin(MotionEvent e){
        done();downX=dragStartX=e.getX();downY=e.getY();startScroll=getScrollX();
        gesturePage=MotionTiming.nearest(startScroll,getWidth(),last());track(e);
        dragging=!scroller.isFinished();if(dragging)scroller.forceFinished(true);
    }
    private boolean startDrag(MotionEvent e){
        float dx=e.getX()-downX;
        if(Math.abs(dx)<=slop||Math.abs(dx)<=Math.abs(e.getY()-downY)*1.2f)return false;
        dragging=true;dragStartX=downX+Math.signum(dx)*slop;return true;
    }
    private void follow(MotionEvent e){
        float x=startScroll+dragStartX-e.getX();
        scrollTo(Math.round(MotionTiming.resisted(x,last()*getWidth(),getWidth())),0);
    }
    @Override public boolean onInterceptTouchEvent(MotionEvent e){
        switch(e.getActionMasked()){
            case MotionEvent.ACTION_DOWN:begin(e);break;
            case MotionEvent.ACTION_POINTER_DOWN:multi=true;break;
            case MotionEvent.ACTION_MOVE:if(!multi){track(e);if(!dragging)startDrag(e);}break;
            case MotionEvent.ACTION_UP:{
                float dx=e.getX()-downX;boolean flick=!multi&&Math.abs(dx)>slop*2&&Math.abs(dx)>Math.abs(e.getY()-downY)*1.2f;
                done();if(flick){go(gesturePage+(dx<0?1:-1),true);return true;}break;}
            case MotionEvent.ACTION_CANCEL:done();break;
            default:break;
        }
        return dragging;
    }
    @SuppressLint("ClickableViewAccessibility") @Override public boolean onTouchEvent(MotionEvent e){
        final int action=e.getActionMasked();
        if(action==MotionEvent.ACTION_DOWN&&speed==null)begin(e);else track(e);
        switch(action){
            case MotionEvent.ACTION_POINTER_DOWN:multi=true;return true;
            case MotionEvent.ACTION_MOVE:
                if(!multi){if(!dragging)startDrag(e);if(dragging)follow(e);}return true;
            case MotionEvent.ACTION_UP:{
                if(dragging&&getWidth()>0&&!multi){
                    follow(e);speed.computeCurrentVelocity(1000);float v=speed.getXVelocity(),went=e.getX()-downX,density=getResources().getDisplayMetrics().density;
                    int to=MotionTiming.target(getScrollX(),getWidth(),last(),gesturePage,went,v,320*density);
                    done();go(to,true,v);
                }else{boolean settle=dragging;done();if(settle)go(MotionTiming.nearest(getScrollX(),getWidth(),last()),true);}
                return true;}
            case MotionEvent.ACTION_CANCEL:done();go(MotionTiming.nearest(getScrollX(),getWidth(),last()),true);return true;
            default:return true;
        }
    }
    @Override public void computeScroll(){if(scroller.computeScrollOffset()){scrollTo(scroller.getCurrX(),0);postInvalidateOnAnimation();}}
    @Override public void onInitializeAccessibilityNodeInfo(AccessibilityNodeInfo n){
        super.onInitializeAccessibilityNodeInfo(n);n.setScrollable(last()>0);
        if(page<last())n.addAction(AccessibilityNodeInfo.AccessibilityAction.ACTION_SCROLL_FORWARD);if(page>0)n.addAction(AccessibilityNodeInfo.AccessibilityAction.ACTION_SCROLL_BACKWARD);
    }
    @Override public boolean performAccessibilityAction(int action,Bundle args){
        if(action==AccessibilityNodeInfo.ACTION_SCROLL_FORWARD&&page<last()){go(page+1,true);return true;}
        if(action==AccessibilityNodeInfo.ACTION_SCROLL_BACKWARD&&page>0){go(page-1,true);return true;}
        return super.performAccessibilityAction(action,args);
    }
}
