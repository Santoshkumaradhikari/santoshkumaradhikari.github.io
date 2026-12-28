package np.com.santoshkumaradhikari.glasshome;

import java.io.*;
import java.nio.charset.StandardCharsets;
import java.util.*;

/** Every day from 2080 to 2095 BS as the website's Patro page works it out. The file is made by tools/almanac.py. */
final class Almanac {
    static final class Event{
        final String en,ne,aboutEn,aboutNe;final char kind;       // h holiday, p holiday for some, o festival, m vrat or world day, e eclipse, s saait
        Event(String line){String[] p=line.split("\t",-1);en=p[0];ne=p[1];aboutEn=p[2];aboutNe=p[3];kind=p[4].isEmpty()?'o':p[4].charAt(0);}
    }
    static final class Day{
        final long day;final char kind;final List<Event> events=new ArrayList<>();private final String[] v;private final Almanac a;
        Day(Almanac a,long day,String line){
            this.a=a;this.day=day;int cut=line.indexOf(';');v=line.substring(0,cut).split(",",-1);kind=v[0].charAt(0);
            for(String s:line.substring(cut+1).split(" "))if(!s.isEmpty())events.add(a.events[Integer.parseInt(s)]);
        }
        String text(int i){return a.strings[Integer.parseInt(v[i])];}
        /** Minutes after midnight in Nepal, or -1 if it does not happen that day. */
        int time(int i){return v[i].isEmpty()?-1:Integer.parseInt(v[i]);}
        String raw(int i){return v[i];}
        /** Festivals and holidays, without the many smaller days. */
        List<Event> main(){List<Event> out=new ArrayList<>();for(Event e:events)if(e.kind=='h'||e.kind=='p'||e.kind=='o'||e.kind=='e')out.add(e);return out;}
        boolean holiday(){return kind=='h';}
    }
    static final int TITHI_EN=1,TITHI_NE=2,NEPAL_SAMBAT=3,SUNRISE=4,SUNSET=5,MOONRISE=6,MOONSET=7,TITHI_END=8,NAKSHATRA=9,NAKSHATRA_END=10,YOGA=11,YOGA_END=12,KARANA=13,MOON_IN=14,
        RAHU=15,YAMA=17,GULIKA=19,ABHIJIT=21,SUN_IN=23,SEASON=24,AYANA=25,YEAR_NAME=26,BRAHMA=27,DURMUHURTA=29,PANCHAK=30;
    private final long first;private final String[] strings,days;private final Event[] events;

    Almanac(InputStream in) throws IOException{
        try(BufferedReader r=new BufferedReader(new InputStreamReader(in,StandardCharsets.UTF_8),1<<16)){
            String[] h=r.readLine().split(" ");first=Long.parseLong(h[0]);days=new String[Integer.parseInt(h[1])];strings=new String[Integer.parseInt(h[2])];events=new Event[Integer.parseInt(h[3])];
            for(int i=0;i<strings.length;i++)strings[i]=r.readLine();
            for(int i=0;i<events.length;i++)events[i]=new Event(r.readLine());
            for(int i=0;i<days.length;i++){days[i]=r.readLine();if(days[i]==null)throw new IOException("short file");}
        }
    }
    Day day(long n){long i=n-first;return i<0||i>=days.length?null:new Day(this,n,days[(int)i]);}

    static String clock(int m){
        if(m<0)return "—";
        String s=String.format(Locale.ROOT,"%02d:%02d",Math.floorMod(m,1440)/60,Math.floorMod(m,60));
        return m>=1440?s+" next day":s;
    }
    // Choghadiya: day and night each in eight parts. The first part depends on the weekday.
    private static final String[] PARTS={"Udveg · उद्वेग","Char · चर","Labh · लाभ","Amrit · अमृत","Kaal · काल","Shubh · शुभ","Rog · रोग"};
    /** 1 good, 0 neutral, -1 to avoid. */
    static final int[] PART_MOOD={-1,0,1,1,-1,1,-1};
    /** Sixteen parts: {name, from, to}. Night needs the next day's sunrise. */
    static List<int[]> choghadiya(int weekday,int rise,int set,int nextRise){
        int d0=new int[]{0,3,6,2,5,1,4}[weekday],n0=new int[]{5,1,4,0,3,6,2}[weekday];List<int[]> out=new ArrayList<>();
        double day=(set-rise)/8.0,night=(nextRise+1440-set)/8.0;
        for(int i=0;i<8;i++)out.add(new int[]{(d0+i)%7,(int)Math.round(rise+i*day),(int)Math.round(rise+(i+1)*day)});
        for(int i=0;i<8;i++)out.add(new int[]{Math.floorMod(n0-2*i,7),(int)Math.round(set+i*night),(int)Math.round(set+(i+1)*night)});
        return out;
    }
    static String part(int i){return PARTS[i];}
}
