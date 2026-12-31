package np.com.santoshkumaradhikari.budbridge;

import java.util.HashMap;
import java.util.Map;

/** Per-connection command evidence: never infer an accepted command from a write or different report. */
final class ControlLedger {
    enum Status { NOT_TOUCHED, WAITING, MATCHED, DIFFERENT, NO_REPLY, WRITE_FAILED }
    static final class Attempt {
        final int token, first, second;
        Status status = Status.WAITING;
        boolean sawDifferent, sent;
        Attempt(int t,int a,int b){token=t;first=a;second=b;}
    }
    private final Map<Integer,Attempt> attempts = new HashMap<>();
    private int sequence;
    synchronized int request(int id,int first,int second){
        int token=++sequence;
        attempts.put(id,new Attempt(token,first,second));
        return token;
    }
    synchronized boolean pending(int id,int token){
        Attempt a=attempts.get(id);
        return a!=null&&a.token==token&&a.status==Status.WAITING;
    }
    synchronized boolean pending(int id){
        Attempt a=attempts.get(id);return a!=null&&a.status==Status.WAITING;
    }
    synchronized void wrote(int id,int token){ if(pending(id,token))attempts.get(id).sent=true; }
    synchronized boolean report(int id,int first,int second){
        Attempt a=attempts.get(id);
        if(a==null||a.status!=Status.WAITING||!a.sent)return false;
        // Only press-and-hold has a meaningful second byte in our implemented settings.
        if(a.first==first&&(id!=Aap.C_HOLD_MODE||a.second==second)){
            a.status=Status.MATCHED;return true;
        }
        a.sawDifferent=true;return false;
    }
    synchronized boolean timeout(int id,int token){
        if(!pending(id,token))return false;
        Attempt a=attempts.get(id);a.status=a.sawDifferent?Status.DIFFERENT:Status.NO_REPLY;return true;
    }
    synchronized boolean writeFailed(int id,int token){
        if(!pending(id,token))return false;
        attempts.get(id).status=Status.WRITE_FAILED;return true;
    }
    synchronized Status status(int id){
        Attempt a=attempts.get(id);return a==null?Status.NOT_TOUCHED:a.status;
    }
    synchronized void clear(){attempts.clear();}
    synchronized String detail(int id){
        switch(status(id)){
            case WAITING:return " · requested, waiting for matching report";
            case MATCHED:return " · last request matched a report (effect not independently measured)";
            case DIFFERENT:return " · earbud reported a different value";
            case NO_REPLY:return " · last request not confirmed";
            case WRITE_FAILED:return " · last write failed";
            default:return "";
        }
    }
}
