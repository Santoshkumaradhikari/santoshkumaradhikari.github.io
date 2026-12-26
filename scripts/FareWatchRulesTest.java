package np.com.santoshkumaradhikari.flights;
import java.time.*;
public class FareWatchRulesTest {
 static int n;static void eq(boolean a,boolean b){if(a!=b)throw new AssertionError("case "+n+" expected "+b+" got "+a);n++;}
 static final LocalDate day=LocalDate.parse("2026-12-26");
 static boolean m(String o,String d,String dep,String back,int s,int sb,int t,int tb,double price){return FareWatchRules.matches("MAN","KTM","2027-02-23","2027-03-16",7,1,1080,750,o,d,dep,back,s,sb,t,tb,price,day);}
 public static void main(String[] args){
 String a="2027-02-23T08:00+00:00",b="2027-03-16T09:30+05:45";
 eq(m("MAN","KTM",a,b,1,1,800,900,749),true);eq(m("MAN","KTM",a,b,1,1,800,900,751),false);
 eq(m("LHR","KTM",a,b,1,1,800,900,700),false);eq(m("MAN","KTM",a,b,2,1,800,900,700),false);
 eq(m("MAN","KTM",a,b,1,-1,800,900,700),false);eq(m("MAN","KTM",a,b,1,1,1081,900,700),false);
 eq(m("MAN","KTM",a,b,1,1,800,-1,700),false);eq(m("MAN","KTM",a,"",1,1,800,900,700),false);
 eq(m("MAN","KTM","2027-03-04T08:00+00:00",b,1,1,800,900,700),false);
 eq(m("MAN","KTM","2027-02-28T08:00+00:00",b,1,1,800,900,700),true);
 eq(m("MAN","KTM",a,b,1,1,800,900,Double.NaN),false);eq(m("MAN","KTM","2027-02-23T08:00",b,1,1,800,900,700),false);
 long now=Instant.parse("2026-12-26T12:00:00Z").toEpochMilli();eq(FareWatchRules.fresh("2026-12-25T13:00:00Z",now),true);eq(FareWatchRules.fresh("2026-12-25T11:00:00Z",now),false);eq(FareWatchRules.fresh("2026-12-26T13:00:00Z",now),false);
 eq(FareWatchRules.valid("MAN","MAN","2027-02-23","",0,1,1080,750,day),false);eq(FareWatchRules.valid("MAN","KTM","2027-02-23","",0,1,1080,750,day),true);
 System.out.println(n+" cached watch rule checks passed");
 }
}
