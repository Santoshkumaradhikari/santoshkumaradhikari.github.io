package np.com.santoshkumaradhikari.glasshome;

/** Pure bounds and timing calculations shared by touch and page transitions. */
final class MotionTiming {
    private MotionTiming(){}
    static float clamp(float n,float low,float high){return Math.max(low,Math.min(high,n));}
    static int duration(float pages,float screensPerSecond,float pace){
        float distance=Math.abs(pages);
        if(distance<.001f)return 0;
        float ms=95+205*Math.min(1f,distance);
        float speed=Math.abs(screensPerSecond);
        if(speed>1f)ms=Math.min(ms,1000f*distance/speed+65);
        return Math.round(clamp(ms*pace,70,440));
    }
    static float resisted(float scroll,int max,int width){
        float edge=Math.max(0,width)*.10f;
        if(scroll<0)return Math.max(-edge,scroll*.30f);
        if(scroll>max)return Math.min(max+edge,max+(scroll-max)*.30f);
        return scroll;
    }
    static int nearest(float scroll,int width,int last){
        if(width<=0)return 0;
        return Math.max(0,Math.min(last,Math.round(scroll/width)));
    }
    static int target(float scroll,int width,int last,int origin,float swipe,float velocity,float minVelocity){
        if(width<=0)return 0;
        int to=nearest(scroll,width,last);
        if(Math.abs(velocity)>minVelocity&&Math.signum(velocity)==Math.signum(swipe))to=origin+(velocity<0?1:-1);
        else if(Math.abs(swipe)>width*.22f)to=origin+(swipe<0?1:-1);
        return Math.max(0,Math.min(last,to));
    }
}
