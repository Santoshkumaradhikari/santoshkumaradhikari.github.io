package np.com.santoshkumaradhikari.budbridge;

/** Per-component display policy: never merge an unrelated nearby device into a connected one. */
final class BatteryDisplay {
    static boolean hasLevel(PodState s) { return FeatureEvidence.level(s.left) || FeatureEvidence.level(s.right) || FeatureEvidence.level(s.caseLevel); }
    private static boolean preferBroadcast(int exact, boolean charging, long at, int estimate, boolean estimateCharging, long bt, long now, boolean stale) {
        return FeatureEvidence.level(estimate) && ReadingPolicy.fresh(bt,now,ReadingPolicy.BLE_TTL_MS)
            && (!FeatureEvidence.level(exact) || stale || (bt>at && (!ReadingPolicy.fresh(at,now,ReadingPolicy.LIVE_MS) || charging!=estimateCharging)));
    }
    static PodState withOwnBroadcast(PodState state, PodState nearby, long now) {
        PodState d = state.clone();
        if (state.source == PodState.Source.SIMULATED) return d;
        ReadingPolicy.ageParts(d, now);
        long l=ReadingPolicy.stamp(d.leftSeen,d.batterySeen), r=ReadingPolicy.stamp(d.rightSeen,d.batterySeen), c=ReadingPolicy.stamp(d.caseSeen,d.batterySeen);
        boolean own=nearby.ours && (state.address==null || nearby.address==null || state.address.equals(nearby.address))
            && ReadingPolicy.fresh(nearby.batterySeen,now,ReadingPolicy.BLE_TTL_MS);
        if (own && (state.source==PodState.Source.AAP || state.aapConnected)) {
            long bl=ReadingPolicy.stamp(nearby.leftSeen,nearby.batterySeen),br=ReadingPolicy.stamp(nearby.rightSeen,nearby.batterySeen),bc=ReadingPolicy.stamp(nearby.caseSeen,nearby.batterySeen);
            if (preferBroadcast(d.left,d.leftCharging,l,nearby.left,nearby.leftCharging,bl,now,false)) {
                d.left=nearby.left; d.leftCharging=nearby.leftCharging; d.leftEstimated=true; d.leftSeen=l=bl;
            }
            if (preferBroadcast(d.right,d.rightCharging,r,nearby.right,nearby.rightCharging,br,now,false)) {
                d.right=nearby.right; d.rightCharging=nearby.rightCharging; d.rightEstimated=true; d.rightSeen=r=br;
            }
            if (!nearby.caseStale && preferBroadcast(d.caseLevel,d.caseCharging,c,nearby.caseLevel,nearby.caseCharging,bc,now,d.caseStale)) {
                d.caseLevel=nearby.caseLevel; d.caseCharging=nearby.caseCharging; d.caseEstimated=true; d.caseStale=false; d.caseSeen=c=bc;
            }
            if (d.model==Models.UNKNOWN_MODEL) d.model=nearby.model;
            if (d.source==PodState.Source.NONE && hasLevel(d)) d.source=PodState.Source.AAP;
        }
        d.leftSeen=l; d.rightSeen=r; d.caseSeen=c;
        d.leftRecent=d.left>=0&&!ReadingPolicy.fresh(l,now,ReadingPolicy.LIVE_MS);
        d.rightRecent=d.right>=0&&!ReadingPolicy.fresh(r,now,ReadingPolicy.LIVE_MS);
        d.caseRecent=d.caseLevel>=0&&(d.caseStale||!ReadingPolicy.fresh(c,now,ReadingPolicy.LIVE_MS));
        if(d.leftRecent)d.leftCharging=false;
        if(d.left<0)d.leftDelta=PodState.UNKNOWN_DELTA;
        if(d.right<0)d.rightDelta=PodState.UNKNOWN_DELTA;
        if(d.caseLevel<0)d.caseDelta=PodState.UNKNOWN_DELTA;
        if(d.rightRecent)d.rightCharging=false;
        if(d.caseRecent)d.caseCharging=false;
        return d;
    }
    static PodState choose(PodState state, PodState nearby, long now) {
        if (state.source==PodState.Source.SIMULATED) return state.clone();
        if (state.source==PodState.Source.AAP || state.aapConnected) {
            PodState d=withOwnBroadcast(state,nearby,now);
            // A nearby estimate may be shown separately before the first control report; never as the connected device.
            if (hasLevel(d)) return d;
            if (state.aapConnected) return d;
        }
        if (ReadingPolicy.fresh(nearby.batterySeen,now,ReadingPolicy.BLE_TTL_MS) && hasLevel(nearby)) {
            PodState d=nearby.clone();
            d.leftSeen=ReadingPolicy.stamp(d.leftSeen,d.batterySeen); d.rightSeen=ReadingPolicy.stamp(d.rightSeen,d.batterySeen);
            d.leftEstimated=d.left>=0;d.rightEstimated=d.right>=0;d.caseEstimated=d.caseLevel>=0;
            d.caseRecent=d.caseStale; if(d.caseRecent)d.caseCharging=false;
            return d;
        }
        PodState display=state.clone();
        if (!ReadingPolicy.fresh(display.batterySeen,now,ReadingPolicy.BLE_TTL_MS)) ReadingPolicy.clearBattery(display);
        return display;
    }
    static int delta(int previous,int next,long previousAt,long now) {
        return FeatureEvidence.level(previous)&&FeatureEvidence.level(next)&&ReadingPolicy.fresh(previousAt,now,ReadingPolicy.CONTROL_TTL_MS)
            ?next-previous:PodState.UNKNOWN_DELTA;
    }
    static String direction(PodState b){
        String l=change("Left",b.leftDelta,b.leftRecent||b.leftEstimated),r=change("Right",b.rightDelta,b.rightRecent||b.rightEstimated),
            c=change("Case",b.caseDelta,b.caseRecent||b.caseEstimated);
        String text=String.join(" · ",java.util.Arrays.asList(l,r,c).stream().filter(x->!x.isEmpty()).toArray(String[]::new));
        return text.isEmpty()?"No new level change reported":"Last reported level change: "+text;
    }
    private static String change(String name,int value,boolean unavailable){
        if(unavailable||value==PodState.UNKNOWN_DELTA||value==0)return "";
        return name+" "+(value>0?"+":"")+value+" pts";
    }
    static String age(long at,long now) {
        if(at<=0||at>now)return "No report";
        long sec=(now-at)/1000;
        return sec<5?"Just received":sec<60?sec+"s ago":sec/60+"m ago";
    }
    static String summary(PodState b,long now) {
        if(b.source==PodState.Source.SIMULATED)return "Demo • not real readings";
        return part("L",b.left,b.leftCharging,b.leftEstimated,b.leftRecent,b.leftSeen,now)
            +"  •  "+part("R",b.right,b.rightCharging,b.rightEstimated,b.rightRecent,b.rightSeen,now)
            +(b.model.has(Models.CASE)?"\n"+part("Case",b.caseLevel,b.caseCharging,b.caseEstimated,b.caseRecent,b.caseSeen,now):"");
    }
    private static String part(String name,int v,boolean ch,boolean estimated,boolean recent,long at,long now) {
        return name+": "+(v<0?"Not reported":(estimated?"≈":"")+v+"% · "+(recent?"Last seen":ch?"Charging":"Not charging")+" · "+age(at,now));
    }
}
