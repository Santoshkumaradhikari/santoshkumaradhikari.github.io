package np.com.santoshkumaradhikari.battery;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/** Bounded, conditional estimates; never an independent calibration. */
public final class ScientificMetrics {
    private ScientificMetrics() {}
    public static final long MAX_GAP_MS=120000;
    public static double watts(double ma,double mv){
        return Double.isFinite(ma)&&Double.isFinite(mv)&&mv>=1000&&mv<=20000?ma*mv/1e6:Double.NaN;
    }
    public static double wh(double watts,long ms){
        return Double.isFinite(watts)&&ms>0?watts*ms/3600000.0:Double.NaN;
    }
    public static final class Edge {
        public final long t; public final int pct,plug;public final boolean charging,screen;public final double temp;
        public Edge(long t,int pct,int plug,boolean charging,boolean screen,double temp){this.t=t;this.pct=pct;this.plug=plug;this.charging=charging;this.screen=screen;this.temp=temp;}
    }
    public static final class Estimate {
        public long median=-1,low=-1,high=-1;public int observations;
    }
    /** Recent observed durations between successive SOC edges, grouped into ten-point bands.
     * A band needs at least three complete edges; no extrapolation through a missing band.
     * Low/high show the observed duration envelope, NOT a confidence interval. */
    public static Estimate curve(List<Edge> all,int level,int target,int plug,boolean screen,double temp){
        Estimate out=new Estimate();
        if(level<0||target>100||level>=target||plug<=0||!Double.isFinite(temp))return out;
        List<List<Long>> bands=new ArrayList<>();
        for(int i=0;i<10;i++)bands.add(new ArrayList<>());
        Edge prev=null; long edge=-1;int edgePct=-1;
        for(Edge s:all){
            boolean good=s.charging&&s.plug==plug&&s.screen==screen&&s.pct>=0&&s.pct<=100&&Double.isFinite(s.temp)&&Math.abs(s.temp-temp)<=5;
            if(!good||prev==null||s.t<=prev.t||s.t-prev.t>MAX_GAP_MS||s.pct<prev.pct||s.pct>prev.pct+1){edge=-1;edgePct=-1;}
            else if(s.pct==prev.pct+1){
                if(edge>=0&&s.pct==edgePct+1&&s.pct<100&&s.t-edge>=1000&&s.t-edge<=3600000) bands.get(Math.min(9,edgePct/10)).add(s.t-edge);
                edge=s.t;edgePct=s.pct;
            }
            prev=good?s:null;
        }
        long mid=0,lo=0,hi=0;
        for(int p=level;p<target;p++){
            List<Long> b=bands.get(Math.min(9,p/10));
            if(b.size()<3)return new Estimate();
            Collections.sort(b);mid+=b.get(b.size()/2);lo+=b.get(0);hi+=b.get(b.size()-1);
        }
        if(mid<=0||mid>72*3600000L)return new Estimate();
        for(int band=level/10;band<=(target-1)/10;band++)out.observations+=bands.get(Math.min(9,band)).size();
        out.median=mid;out.low=lo;out.high=hi;return out;
    }
}
