package np.com.santoshkumaradhikari.budbridge;
final class LiveCadence {
    private LiveCadence(){}
    static final long CONTROL_SILENCE_MS=180_000;
    static boolean silent(long ageMs,int unanswered){return ageMs>=CONTROL_SILENCE_MS&&unanswered>=2;}
    static <T> T choose(java.util.Map<String,T> devices,String selected,String known){
        if(selected!=null)return devices.get(selected);
        if(known!=null && devices.containsKey(known))return devices.get(known);
        return devices.size()==1?devices.values().iterator().next():null;
    }
    static long refreshInterval(boolean visible,int unanswered) {
        long base=visible?10_000:30_000;
        return Math.min(120_000,base << Math.min(3,Math.max(0,unanswered)));
    }
    static long reconnectDelay(int failures) {
        long[] delays={350,1200,3000,10_000,30_000,120_000};
        return delays[Math.min(delays.length-1, Math.max(0,failures))];
    }
}
