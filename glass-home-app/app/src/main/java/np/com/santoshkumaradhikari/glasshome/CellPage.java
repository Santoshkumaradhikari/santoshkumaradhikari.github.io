package np.com.santoshkumaradhikari.glasshome;

import android.annotation.SuppressLint;
import android.content.Context;
import android.graphics.*;
import android.view.*;

/** One page laid out in cells. A child can cover more than one. Holding or double tapping an empty cell is passed on. */
@SuppressLint("ViewConstructor")
final class CellPage extends ViewGroup {
    static final class At extends LayoutParams{final int x,y,w,h;At(int x,int y,int w,int h){super(MATCH_PARENT,MATCH_PARENT);this.x=x;this.y=y;this.w=w;this.h=h;}}
    interface Empty{void held(int x,int y);}
    final int cols,rows;private final float dp;
    private final Paint paint=new Paint(Paint.ANTI_ALIAS_FLAG);
    private RectF mark;private boolean joining;private int panel;
    private float touchX,touchY;private long tapped;
    CellPage(Context c,int cols,int rows){
        super(c);this.cols=Math.max(1,cols);this.rows=Math.max(1,rows);dp=c.getResources().getDisplayMetrics().density;
        setWillNotDraw(false);int side=Math.round(12*dp);setPadding(side,0,side,0);
    }
    @SuppressLint("ClickableViewAccessibility") void onEmpty(Empty held,Runnable twice){
        setOnTouchListener((v,e)->{if(e.getActionMasked()==MotionEvent.ACTION_DOWN){touchX=e.getX();touchY=e.getY();}return false;});
        setOnLongClickListener(v->{int[] at=cell(touchX,touchY);held.held(at[0],at[1]);return true;});
        setOnClickListener(v->{long now=android.os.SystemClock.uptimeMillis();if(now-tapped<ViewConfiguration.getDoubleTapTimeout()+60){tapped=0;twice.run();}else tapped=now;});
        setSoundEffectsEnabled(false);
    }
    void put(View v,int x,int y,int w,int h){addView(v,new At(x,y,w,h));}
    /** A frosted panel behind the rows that hold apps. */
    void panels(int colour){panel=colour;invalidate();}
    float cellW(){return (getWidth()-getPaddingLeft()-getPaddingRight())/(float)cols;}
    float cellH(){return getHeight()/(float)rows;}
    RectF rect(int x,int y,int w,int h){float cw=cellW(),ch=cellH(),l=getPaddingLeft();return new RectF(l+x*cw,y*ch,l+(x+w)*cw,(y+h)*ch);}
    int[] cell(float x,float y){return new int[]{Math.max(0,Math.min(cols-1,(int)((x-getPaddingLeft())/Math.max(1,cellW())))),Math.max(0,Math.min(rows-1,(int)(y/Math.max(1,cellH()))))};}
    /** Shows where a dragged tile will land. */
    void mark(RectF r,boolean join){if(java.util.Objects.equals(r,mark)&&join==joining)return;mark=r;joining=join;invalidate();}

    @Override protected void onMeasure(int ws,int hs){
        int w=MeasureSpec.getSize(ws),h=MeasureSpec.getSize(hs);setMeasuredDimension(w,h);
        float cw=(w-getPaddingLeft()-getPaddingRight())/(float)cols,ch=h/(float)rows;int in=Math.round(3*dp);
        for(int i=0;i<getChildCount();i++){
            View v=getChildAt(i);At a=(At)v.getLayoutParams();
            v.measure(MeasureSpec.makeMeasureSpec(Math.max(0,Math.round(cw*a.w)-2*in),MeasureSpec.EXACTLY),MeasureSpec.makeMeasureSpec(Math.max(0,Math.round(ch*a.h)-2*in),MeasureSpec.EXACTLY));
        }
    }
    @Override protected void onLayout(boolean changed,int l,int t,int r,int b){
        int in=Math.round(3*dp);
        for(int i=0;i<getChildCount();i++){
            View v=getChildAt(i);At a=(At)v.getLayoutParams();RectF q=rect(a.x,a.y,a.w,a.h);int x=Math.round(q.left)+in,y=Math.round(q.top)+in;
            v.layout(x,y,x+v.getMeasuredWidth(),y+v.getMeasuredHeight());
        }
    }
    @Override protected void onDraw(Canvas c){
        if(panel!=0){
            boolean[] on=new boolean[rows+1];
            for(int i=0;i<getChildCount();i++){At a=(At)getChildAt(i).getLayoutParams();if(!(getChildAt(i) instanceof WidgetBox))for(int y=a.y;y<a.y+a.h&&y<rows;y++)on[y]=true;}
            for(int i=0;i<getChildCount();i++){At a=(At)getChildAt(i).getLayoutParams();if(getChildAt(i) instanceof WidgetBox)for(int y=a.y;y<a.y+a.h&&y<rows;y++)on[y]=false;}
            for(int y=0,from=-1;y<=rows;y++){
                if(on[y]){if(from<0)from=y;continue;}
                if(from<0)continue;
                RectF r=rect(0,from,cols,y-from);r.inset(3*dp,1*dp);from=-1;
                paint.setStyle(Paint.Style.FILL);paint.setColor(panel);c.drawRoundRect(r,26*dp,26*dp,paint);
                paint.setStyle(Paint.Style.STROKE);paint.setStrokeWidth(dp);paint.setColor(0x33FFFFFF);c.drawRoundRect(r,26*dp,26*dp,paint);
            }
        }
        if(mark!=null){
            RectF r=new RectF(mark);r.inset(3*dp,3*dp);float round=22*dp;
            paint.setStyle(Paint.Style.FILL);paint.setColor(joining?0x66FFFFFF:0x33FFFFFF);c.drawRoundRect(r,round,round,paint);
            paint.setStyle(Paint.Style.STROKE);paint.setStrokeWidth(2*dp);paint.setColor(joining?0xFFFFFFFF:0x99FFFFFF);c.drawRoundRect(r,round,round,paint);
        }
    }
    @Override protected boolean checkLayoutParams(LayoutParams p){return p instanceof At;}
}
