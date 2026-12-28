package np.com.santoshkumaradhikari.glasshome;
import java.util.*;
public final class ModelTest {
    static int n; static void eq(Object expected,Object actual){n++;if(!Objects.equals(expected,actual))throw new AssertionError(expected+" != "+actual);}
    static List<Integer> box(int[] a){return List.of(a[0],a[1],a[2]);}
    public static void main(String[] args){
        eq(true,Model.matches("CAFE","Café","np.cafe"));
        eq(true,Model.matches("cam google","Camera","com.google.cam"));
        eq(false,Model.matches("offline","Camera","com.google.camera"));
        eq(true,Model.matches("  ","Camera","camera"));
        eq("music",Model.fold(" MUSIC  "));
        eq(true,Model.matches("काठमण","काठमण्डु","np.kathmandu"));
        eq(4,Model.cols(0));eq(5,Model.cols(1));eq(5,Model.cols(2));
        eq(6,Model.rows(0));eq(6,Model.rows(1));eq(7,Model.rows(2));
        eq(List.of("b"),Model.pin(List.of("a","b","a"),"a"));
        eq(List.of("a","b"),Model.pin(List.of("a"),"b"));
        eq(List.of("a","b","c","d","e"),Model.pin(List.of("a","b","c","d","e"),"f"));
        eq(List.of("b","d"),Model.prunePins(List.of("a","b","b","d","old"),Set.of("b","d")));
        eq(List.of(),Model.prunePins(List.of("old"),Set.of("new")));
        eq(List.of("a","b","c","d","e"),Model.prunePins(List.of("a","b","c","d","e","f"),Set.of("a","b","c","d","e","f")));
        List<String> full=new ArrayList<>();for(int i=0;i<Model.MAX_HOME;i++)full.add("a"+i);
        eq(full,Model.toggle(full,"extra",Model.MAX_HOME));
        eq(Model.MAX_HOME-1,Model.toggle(full,"a3",Model.MAX_HOME).size());
        eq(6,Model.prune(List.of("a","b","c","d","e","f"),Set.of("a","b","c","d","e","f"),Model.MAX_HOME).size());
        String f=Model.folder(" My\tapps ",List.of("a","b"));
        eq("My apps",Model.folderName(f));eq(List.of("a","b"),Model.folderApps(f));eq("Folder",Model.folderName(Model.folder("  ",List.of("a","b"))));
        eq(List.of(Model.folder("Folder",List.of("b","a")),"c"),Model.drop(List.of("a","b","c"),"a","b"));
        eq(List.of(Model.folder("My apps",List.of("a","b","c"))),Model.drop(List.of(f,"c"),"c",f));
        eq(List.of("a","b"),Model.drop(List.of("a","b"),"a","a"));eq(List.of(f),Model.drop(List.of(f),"a",f));
        eq(List.of("a"),Model.drop(List.of("a"),"b","gone"));
        eq(List.of("b","c"),Model.takeOff(List.of(f,"c"),"a"));eq(true,Model.onHome(List.of(f),"b"));eq(false,Model.onHome(List.of(f),"c"));
        eq(List.of("b"),Model.pruneHome(List.of(f,"b","old"),Set.of("b"),15));eq(List.of(),Model.pruneHome(List.of(f),Set.of("x"),15));
        eq(List.of(f),Model.pruneHome(List.of(f,"a"),Set.of("a","b"),15));
        eq("C",Model.letter("café"));eq("E",Model.letter("Éclair"));eq("#",Model.letter("7 days"));eq("#",Model.letter(""));
        eq(Tones.NAMES.length,Tones.COLOURS.length);eq(Tones.NAMES.length,Tones.SCENE.length);
        for(int i=0;i<Tones.COLOURS.length;i++){
            int c=Tones.COLOURS[i];eq(true,Tones.SCENE[i]<Scenes.NAMES.length);eq(true,Tones.contrast(c,Tones.on(c))>=4);
            for(int surface:new int[]{Tones.mix(c,0xFF0B0E16,.88f),Tones.mix(c,0xFFFFFFFF,.95f)})eq(true,Tones.contrast(Tones.readable(c,surface),surface)>=4.5);
        }
        eq(List.of("b","a","c"),Model.move(List.of("a","b","c"),"a","b",true));eq(List.of("c","a","b"),Model.move(List.of("a","b","c"),"c","a",false));
        eq(List.of("a","b"),Model.move(List.of("a","b"),"a","gone",true));
        eq(0,Model.group("clock",-1,"x","Clock"));eq(2,Model.group(null,-1,"com.grppl.android.shell.CMBlloydsTSB73","Lloyds"));eq(3,Model.group(null,-1,"com.ebay.mobile","eBay"));
        eq(10,Model.group(null,0,"com.x","Ludo"));eq(11,Model.group(null,-1,"com.x","Zzz"));eq(1,Model.group(null,4,"com.whatsapp","WhatsApp"));
        eq(List.of(2083,8,13),box(Patro.date(java.time.LocalDate.of(2026,12,28).toEpochDay())));eq(List.of(2083,0,1),box(Patro.date(java.time.LocalDate.of(2026,4,14).toEpochDay())));
        eq(1,Patro.weekday(java.time.LocalDate.of(2026,12,28).toEpochDay()));eq("२०८३",Patro.digits(2083));eq(null,Patro.date(0));
        for(int y=Patro.FIRST;y<=Patro.LAST;y++){int t=0;for(int m=0;m<12;m++)t+=Patro.length(y,m);eq(true,t==365||t==366);}
        try{
            Almanac al=new Almanac(new java.io.FileInputStream("app/src/main/assets/almanac.txt"));long d=java.time.LocalDate.of(2026,12,28).toEpochDay();Almanac.Day x=al.day(d);
            eq("पौष कृष्ण पञ्चमी",x.text(Almanac.TITHI_NE));eq("06:53",Almanac.clock(x.time(Almanac.SUNRISE)));eq("17:17",Almanac.clock(x.time(Almanac.SUNSET)));
            // The website showed Labh from 01:47 to 03:29 on this Nepal night (which began on 27 December).
            List<int[]> night=Almanac.choghadiya(Patro.weekday(d-1),al.day(d-1).time(Almanac.SUNRISE),al.day(d-1).time(Almanac.SUNSET),x.time(Almanac.SUNRISE));
            boolean labh=false;for(int[] q:night)labh|=Almanac.part(q[0]).startsWith("Labh")&&Almanac.clock(Math.floorMod(q[1],1440)).equals("01:47")&&Almanac.clock(Math.floorMod(q[2],1440)).equals("03:29");eq(true,labh);
            Almanac.Day ny=al.day(java.time.LocalDate.of(2026,4,14).toEpochDay());eq('h',ny.kind);eq(true,ny.main().get(0).en.startsWith("Nepali New Year"));
            long k=java.time.LocalDate.of(2023,4,14).toEpochDay();int days=0;while(al.day(k+days)!=null){eq(true,Patro.date(k+days)!=null);days++;}eq(5844,days);
        }catch(java.io.IOException e){throw new AssertionError(e);}
        System.out.println(n+" model checks passed");
    }
}
