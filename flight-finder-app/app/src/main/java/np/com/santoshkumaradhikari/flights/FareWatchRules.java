package np.com.santoshkumaradhikari.flights;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.time.Instant;
import java.time.temporal.ChronoUnit;

final class FareWatchRules {
 static final long MAX_AGE_MS=24L*60*60*1000;
 static boolean code(String s){return s!=null&&s.matches("[A-Z]{3}");}
 static LocalDate date(String s){try{return s!=null&&s.matches("\\d{4}-\\d{2}-\\d{2}")?LocalDate.parse(s):null;}catch(Exception e){return null;}}
 static LocalDate dep(String s){try{return OffsetDateTime.parse(s).toLocalDate();}catch(Exception e){return null;}}
 static boolean valid(String o,String d,String out,String back,int flex,int maxStops,int maxMinutes,double cap,LocalDate today){if(back==null||today==null)return false;LocalDate a=date(out),b=back.isEmpty()?null:date(back);return code(o)&&code(d)&&!o.equals(d)&&a!=null&&!a.isBefore(today)&&(back.isEmpty()||b!=null&&!b.isBefore(a))&&(flex==0||flex==3||flex==7||flex==14)&&maxStops>=-1&&maxStops<=6&&maxMinutes>=0&&maxMinutes<=6000&&Double.isFinite(cap)&&cap>=1&&cap<=100000;}
 static boolean fresh(String updated,long now){try{long ms=Instant.parse(updated).toEpochMilli();return ms<=now+600000&&ms>=now-MAX_AGE_MS;}catch(Exception e){return false;}}
 static boolean matches(String o,String d,String out,String back,int flex,int maxStops,int maxMinutes,double cap,String ro,String rd,String rOut,String rBack,int stops,int stopsBack,int minutes,int minutesBack,double price,LocalDate today){
  if(rBack==null||!valid(o,d,out,back,flex,maxStops,maxMinutes,cap,today)||!o.equals(ro)||!d.equals(rd)||!Double.isFinite(price)||price<=0||price>cap)return false;
  LocalDate x=dep(rOut),y=rBack.isEmpty()?null:dep(rBack);if(x==null||x.isBefore(today)||Math.abs(ChronoUnit.DAYS.between(date(out),x))>flex||back.isEmpty()!=rBack.isEmpty())return false;
  if(!back.isEmpty()&&(y==null||y.isBefore(x)||Math.abs(ChronoUnit.DAYS.between(date(back),y))>flex))return false;
  if(maxStops>=0&&(stops<0||stops>maxStops||!back.isEmpty()&&(stopsBack<0||stopsBack>maxStops)))return false;
  return maxMinutes==0||(minutes>0&&minutes<=maxMinutes&&(back.isEmpty()||minutesBack>0&&minutesBack<=maxMinutes));
 }
}
