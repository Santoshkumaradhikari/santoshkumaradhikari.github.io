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
    private VelocityTracker speed;private float downX,downY,lastX;private boolean dragging;private int page;
    static final String[] EFFECTS={"Slide","Fade","Depth","Cube","Zoom"};
    private int effect;private float pace=1;
    /** How pages change, and how long it takes compared with normal. */
    void style(int effect,float pace){this.effect=effect;this.pace=pace;shape();}
    Pager(Context c,IntConsumer changed){super(c);this.changed=changed;scroller=new OverScroller(c,new android.view.animation.DecelerateInterpolator(2f));slop=ViewConfiguration.get(c).getScaledTouchSlop();setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_YES);}
    int page(){return page;}
    /** Whether the page has come to rest. A page turning out of sight is not drawn, so its place is brought up to date here. */
    boolean still(){
        if(dragging)return false;if(scroller.isFinished())return true;
        scroller.computeScrollOffset();scrollTo(scroller.getCurrX(),0);return scroller.isFinished();
    }
    private int last(){return Math.max(0,getChildCount()-1);}
    void go(int to,boolean smooth){
        to=Math.max(0,Math.min(last(),to));int x=to*getWidth();
        if(smooth&&getWidth()>0){int d=x-getScrollX();scroller.startScroll(getScrollX(),0,d,0,Math.round(Math.min(420,180+Math.abs(d)*240/Math.max(1,getWidth()))*pace));postInvalidateOnAnimation();}
        else{scroller.forceFinished(true);scrollTo(x,0);}
        if(page!=to){page=to;}changed.accept(page);
    }
    @Override protected void onMeasure(int w,int h){
        int width=MeasureSpec.getSize(w),height=MeasureSpec.getSize(h);setMeasuredDimension(width,height);
        for(int i=0;i<getChildCount();i++)getChildAt(i).measure(MeasureSpec.makeMeasureSpec(width,MeasureSpec.EXACTLY),MeasureSpec.makeMeasureSpec(height,MeasureSpec.EXACTLY));
    }
    @Override protected void onLayout(boolean c,int l,int t,int r,int b){
        int w=r-l;for(int i=0;i<getChildCount();i++)getChildAt(i).layout(i*w,0,(i+1)*w,b-t);
        if(!dragging&&scroller.isFinished())scrollTo(Math.min(page,last())*w,0);
        shape();
    }
    @Override protected void onScrollChanged(int l,int t,int ol,int ot){super.onScrollChanged(l,t,ol,ot);shape();}
    /** Turns, fades or shrinks each page by how far it is from the middle. Pages out of sight are not drawn. */
    private void shape(){
        int w=getWidth();if(w<=0)return;
        for(int i=0;i<getChildCount();i++){
            View v=getChildAt(i);float p=(i*w-getScrollX())/(float)w,far=Math.min(1,Math.abs(p));
            int seen=far>=1?INVISIBLE:VISIBLE;if(v.getVisibility()!=seen)v.setVisibility(seen);if(seen!=VISIBLE)continue;
            float alpha=1,scale=1,turn=0,shift=0,pivot=w/2f;
            switch(far==0?0:effect){
                case 1:alpha=1-far;shift=-p*w*.8f;break;
                case 2:if(p<0){alpha=1-far;scale=1-.18f*far;shift=-p*w;}break;
                case 3:turn=p*70;pivot=p<0?w:0;break;
                case 4:scale=1-.16f*far;alpha=1-.4f*far;break;
                default:break;
            }
            v.setPivotX(pivot);v.setPivotY(getHeight()/2f);v.setCameraDistance(getResources().getDisplayMetrics().density*12000);
            v.setAlpha(alpha);v.setScaleX(scale);v.setScaleY(scale);v.setRotationY(turn);v.setTranslationX(shift);v.setTranslationZ(effect==2?-Math.max(0,-p):0);
        }
    }
    @Override public boolean shouldDelayChildPressedState(){return true;}
    private void track(MotionEvent e){if(speed==null)speed=VelocityTracker.obtain();MotionEvent c=MotionEvent.obtain(e);speed.addMovement(c);c.recycle();}
    private void done(){dragging=false;if(speed!=null){speed.recycle();speed=null;}}
    @Override public boolean onInterceptTouchEvent(MotionEvent e){
        switch(e.getActionMasked()){
            case MotionEvent.ACTION_DOWN:done();downX=lastX=e.getX();downY=e.getY();track(e);dragging=!scroller.isFinished();if(dragging)scroller.forceFinished(true);break;
            case MotionEvent.ACTION_MOVE:track(e);if(Math.abs(e.getX()-downX)>slop&&Math.abs(e.getX()-downX)>Math.abs(e.getY()-downY)){dragging=true;lastX=e.getX();}break;
            case MotionEvent.ACTION_UP:{
                // A quick flick can arrive as little more than a touch and a lift.
                float dx=e.getX()-downX;done();if(Math.abs(dx)>slop*2&&Math.abs(dx)>Math.abs(e.getY()-downY)*1.2f){go(page+(dx<0?1:-1),true);return true;}
                break;}
            case MotionEvent.ACTION_CANCEL:done();break;
            default:break;
        }
        return dragging;
    }
    @SuppressLint("ClickableViewAccessibility") @Override public boolean onTouchEvent(MotionEvent e){
        track(e);
        switch(e.getActionMasked()){
            case MotionEvent.ACTION_MOVE:
                if(!dragging&&Math.abs(e.getX()-downX)>slop&&Math.abs(e.getX()-downX)>Math.abs(e.getY()-downY)){dragging=true;lastX=e.getX();}
                if(dragging){
                    float dx=lastX-e.getX();lastX=e.getX();int max=last()*getWidth(),x=getScrollX();
                    if(x+dx<0||x+dx>max)dx*=.35f;            // a soft stop at each end
                    scrollBy(Math.round(dx),0);
                }
                return true;
            case MotionEvent.ACTION_UP:{
                if(dragging&&getWidth()>0){
                    speed.computeCurrentVelocity(1000);float v=speed.getXVelocity(),went=e.getX()-downX,density=getResources().getDisplayMetrics().density;
                    int to=Math.round(getScrollX()/(float)getWidth());
                    if(Math.abs(v)>320*density&&Math.signum(v)==Math.signum(went))to=page+(v<0?1:-1);else if(Math.abs(went)>getWidth()*.22f)to=page+(went<0?1:-1);
                    done();go(to,true);
                }else done();
                return true;}
            case MotionEvent.ACTION_CANCEL:done();go(page,true);return true;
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
