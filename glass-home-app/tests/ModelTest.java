package np.com.santoshkumaradhikari.glasshome;
import java.util.*;
public final class ModelTest {
    static int n; static void eq(Object expected,Object actual){n++;if(!Objects.equals(expected,actual))throw new AssertionError(expected+" != "+actual);}
    static List<Integer> box(int[] a){return List.of(a[0],a[1],a[2]);}
    static void feeds(){
        long now=java.time.Instant.parse("2026-12-28T08:00:00Z").toEpochMilli();Feeds.Source ok=Feeds.source("onlinekhabar"),en=Feeds.source("kathmandupost");
        eq(20,Feeds.SOURCES.size());for(Feeds.Source s:Feeds.SOURCES){eq(true,Feeds.theirs(s.feed,s));eq(true,s.lang.equals("ne")||s.lang.equals("en"));}
        eq("https://www.onlinekhabar.com/2026/12/1?p=3",Feeds.safe(" http://WWW.onlinekhabar.com/2026/12/1?utm_source=rss&p=3&fbclid=z#top ",ok));
        eq("https://www.onlinekhabar.com/%E0%A4%95",Feeds.safe("https://www.onlinekhabar.com/क",ok));
        for(String bad:new String[]{null,"","javascript:alert(1)","https://evil.com/onlinekhabar.com","https://onlinekhabar.com.evil.com/a","https://onlinekhabar.com@evil.com/a","https://www.onlinekhabar.com/","https://www.onlinekhabar.com:8443/a","ftp://www.onlinekhabar.com/a","https://user:pw@www.onlinekhabar.com/a"})eq(null,Feeds.safe(bad,ok));
        eq(java.time.Instant.parse("2026-12-28T01:15:00Z").toEpochMilli(),Feeds.date("Mon, 28 Dec 2026 07:00:00 +0545",now));eq(now,Feeds.date("2026-12-28T13:45:00+05:45",now));eq(-1L,Feeds.date("yesterday",now));eq(-1L,Feeds.date("Mon, 28 Dec 2030 07:00:00 +0000",now));eq(-1L,Feeds.date(null,now));
        eq("Tom & “Jerry” said it’s ok",Feeds.plain("<b>Tom</b> &amp;amp; &#8220;Jerry&rdquo; said\n it&#x2019;s  ok",220));eq("कखग",Feeds.plain("कखगघ",3));
        String feed="\ufeff\n<?xml version=\"1.0\" encoding=\"UTF-8\"?><rss version=\"2.0\" xmlns:dc=\"http://purl.org/dc/elements/1.1/\"><channel><title>Site</title><link>https://www.onlinekhabar.com/</link><image><title>x</title></image>"
            +"<item><title><![CDATA[सेयर बजार &#8216;उकालो&#8217;]]></title><link>https://www.onlinekhabar.com/2026/12/1</link><pubDate>Mon, 28 Dec 2026 07:00:00 +0545</pubDate><category><![CDATA[अर्थ]]></category></item>"
            +"<item><title>Cricket win</title><link>https://www.onlinekhabar.com/2026/12/2</link></item><item><title>Copied</title><link>https://www.onlinekhabar.com/2026/12/2</link></item>"
            +"<item><title>Old</title><link>https://www.onlinekhabar.com/2026/1/2</link><dc:date>2026-01-02T00:00:00Z</dc:date></item><item><title>Elsewhere</title><link>https://ads.example.com/a</link></item><item><title></title><link>https://www.onlinekhabar.com/9</link></item></channel></rss>";
        try{
            Feeds.Story was=new Feeds.Story("onlinekhabar","Cricket win","https://www.onlinekhabar.com/2026/12/2","ne","sports",now-3600_000,false);
            List<Feeds.Story> got=Feeds.rss(feed.getBytes(java.nio.charset.StandardCharsets.UTF_8),ok,now,Map.of(was.url,was));eq(2,got.size());
            eq("सेयर बजार ‘उकालो’",got.get(0).title);eq("business",got.get(0).topic);eq(true,got.get(0).dated);eq("sports",got.get(1).topic);eq(false,got.get(1).dated);eq(now-3600_000,got.get(1).time);
            List<Feeds.Story> fresh=Feeds.rss(feed.getBytes(java.nio.charset.StandardCharsets.UTF_8),ok,now,Map.of());eq(now-1000,fresh.get(1).time);
            String atom="<feed xmlns=\"http://www.w3.org/2005/Atom\"><entry><title type=\"html\">New &amp;#8211; road</title><link rel=\"self\" href=\"https://kathmandupost.com/self\"/><link href=\"https://kathmandupost.com/national/1\"/><updated>2026-12-28T06:00:00Z</updated></entry></feed>";
            List<Feeds.Story> two=Feeds.rss(atom.getBytes(java.nio.charset.StandardCharsets.UTF_8),en,now,Map.of());eq("New – road",two.get(0).title);eq("https://kathmandupost.com/national/1",two.get(0).url);
            List<Feeds.Story> all=Feeds.merge(now,got,two,got);eq(3,all.size());eq("https://www.onlinekhabar.com/2026/12/2",all.get(0).url);
            eq(0,Feeds.merge(now+6*86_400_000L,all).size());
        }catch(java.io.IOException e){throw new AssertionError(e);}
        for(String bad:new String[]{"<!DOCTYPE rss [<!ENTITY x SYSTEM \"file:///etc/passwd\">]><rss><channel><item><title>&x;</title></item></channel></rss>","<html>not closed","","{}"})try{Feeds.rss(bad.getBytes(),ok,now,Map.of());throw new AssertionError("accepted "+bad);}catch(java.io.IOException expected){n++;}
        List<Feeds.Story> many=new ArrayList<>();for(int i=0;i<30;i++)many.add(new Feeds.Story(i<20?"setopati":"annapurna","t"+i,"u"+i,"ne","general",now-i,true));eq(4,Feeds.mix(many,7).size());
        eq("just now",Feeds.ago(now,now));eq("5 min ago",Feeds.ago(now-300_000,now));eq("1 hour ago",Feeds.ago(now-3600_000,now));eq("3 days ago",Feeds.ago(now-3*86_400_000L,now));
        // Notes changed on two phones
        eq("new",Model.mergeNote("old","old","new"));eq("new",Model.mergeNote("old","new","old"));eq("theirs\n\nmine",Model.mergeNote("old","mine","theirs"));eq("theirs",Model.mergeNote(null,"","theirs"));eq("mine",Model.mergeNote(null,"mine",""));eq("milk, eggs",Model.mergeNote("old","milk","milk, eggs"));eq("",Model.mergeNote("old","old",""));
    }
    /** Nothing overlaps, sticks out or appears twice, and no page after the first is empty. */
    static void sound(Desk d){
        Set<String> all=new HashSet<>();
        for(int p=0;p<d.pages.size();p++){
            List<Desk.Tile> page=d.pages.get(p);if(p>0&&page.isEmpty())throw new AssertionError("empty page "+p);
            for(Desk.Tile t:page){
                if(t.x<0||t.y<0||t.x+t.w>d.cols||t.y+t.h>d.rows)throw new AssertionError("outside: "+t);
                for(Desk.Tile o:page)if(o!=t&&o.meets(t.x,t.y,t.w,t.h))throw new AssertionError("overlap: "+t+" / "+o);
                if(!Model.isFolder(t.what)&&Desk.isCard(t.what)&&!all.add(t.what))throw new AssertionError("twice: "+t);
            }
        }
        for(String a:d.apps())if(!all.add(a))throw new AssertionError("twice: "+a);
        n++;
    }
    static void desk(){
        Desk d=Desk.start(4,6,List.of("c:clock","c:patro","c:battery"),List.of("a","b","c","d","e","f","g","h","i","j"));sound(d);eq(1,d.pages.size());
        eq(0,d.exact("c:clock").y);eq(2,d.exact("c:patro").y);eq(2,d.exact("c:battery").x);eq(3,d.exact("a").y);eq(5,d.exact("j").y);
        // Page after page, with no limit
        for(int i=0;i<1000;i++)d.place(new Desk.Tile("app"+i,0,0,1,1),1);sound(d);eq(1+(1000+23)/24,d.pages.size());eq(1010,d.apps().size());
        eq(d.write(),Desk.read(d.write(),4,6).write());
        // Only the pages that are used are kept
        for(int i=24;i<48;i++)eq(true,d.remove("app"+i));d.tidy();sound(d);eq(1+(1000+23)/24-1,d.pages.size());
        // Folders
        d=new Desk(4,6);for(String a:List.of("a","b","c"))d.place(new Desk.Tile(a,0,0,1,1),0);
        eq(true,d.join("a",d.exact("b")));Desk.Tile f=d.holding("a");eq(Model.folder("Folder",List.of("b","a")),f.what);eq(1,f.x);eq(true,d.join("c",f));eq(3,Model.folderApps(f.what).size());
        eq(false,d.join("c",f));eq(true,d.remove("a"));eq(true,d.remove("b"));eq("c",f.what);eq(false,d.has("a"));
        d.place(new Desk.Tile("c:web",0,0,4,4),0);eq(false,d.join("c",d.exact("c:web")));eq(false,d.join("c:web",f));
        // Dropping on a full page moves one app on, and swapping keeps everything
        d=new Desk(4,5);for(int i=0;i<20;i++)d.place(new Desk.Tile("p"+i,0,0,1,1),0);Desk.Tile extra=new Desk.Tile("x",0,0,1,1);
        d.put(extra,0,2,3);sound(d);eq(2,d.pages.size());eq("x",d.at(0,2,3).what);eq("p14",d.at(1,0,0).what);
        d.put(d.exact("p0"),0,3,4);eq("p0",d.at(0,3,4).what);eq("p19",d.at(0,0,0).what);sound(d);
        d.size(extra,2,2);sound(d);eq(2,extra.w);eq(22,d.apps().size()+1);d.size(extra,9,9);eq(4,extra.w);eq(5,extra.h);sound(d);
        // A widget wider than the phone's new grid is made to fit
        d=Desk.read("0,0,0,5,2 w:7\n0,4,6,1,1 a\n0,4,6,1,1 b\n1,0,0,1,1 a\nrubbish\n5,x,0,1,1 c\n2,-3,0,1,1 "+Desk.link("com.x","id\t1:2","My | site"),4,6);sound(d);
        eq(4,d.exact("w:7").w);eq(true,d.has("a")&&d.has("b"));eq(4,d.apps().size()+1);
        String link=Desk.link("com.x","id\t1:2","My | site");eq(List.of("com.x","id\t1:2","My | site"),List.of(Desk.linkParts(link)));eq(true,d.has(link));eq(null,Desk.linkParts("s:broken"));
        // Anything at all, thousands of times
        Random r=new Random(7);d=new Desk(4,6);int made=0;
        for(int step=0;step<6000;step++){
            List<Desk.Tile> tiles=new ArrayList<>();for(List<Desk.Tile> p:d.pages)tiles.addAll(p);Set<String> before=new HashSet<>(d.apps());
            Desk.Tile t=tiles.isEmpty()?null:tiles.get(r.nextInt(tiles.size())),o=tiles.isEmpty()?null:tiles.get(r.nextInt(tiles.size()));String gone=null;
            switch(r.nextInt(7)){
                case 0:case 1:d.place(new Desk.Tile((r.nextInt(6)==0?"c:":"")+"n"+made++,0,0,1+r.nextInt(2),1+r.nextInt(2)),r.nextInt(d.pages.size()+1));break;
                case 2:case 3:if(t!=null)d.put(t,r.nextInt(d.pages.size()+1),r.nextInt(6)-1,r.nextInt(8)-1);break;
                case 4:if(t!=null)d.size(t,1+r.nextInt(5),1+r.nextInt(6));break;
                case 5:if(t!=null&&t!=o)d.join(t.what,o);break;
                default:if(t!=null&&tiles.size()>40){List<String> in=Model.isFolder(t.what)?Model.folderApps(t.what):List.of(t.what);gone=in.get(0);d.remove(gone);}break;
            }
            d.tidy();sound(d);Set<String> after=new HashSet<>(d.apps());before.remove(gone);if(!after.containsAll(before))throw new AssertionError("lost an app at step "+step);
            if(step%50==0){Desk turned=d.flow(8,2);sound(turned);eq(after,new HashSet<>(turned.apps()));Desk rest=d.flow(8,2,true);sound(rest);eq(true,rest.pages.get(0).isEmpty());Set<String> first=new HashSet<>();for(Desk.Tile q:d.pages.get(0))if(Model.isFolder(q.what))first.addAll(Model.folderApps(q.what));else if(!Desk.isCard(q.what))first.add(q.what);eq(after.size()-first.size(),rest.apps().size());Desk other=Desk.read(d.write(),5,7).fit(4,5).fit(4,6);sound(other);eq(after,new HashSet<>(other.apps()));}
        }
    }
    static void motion(){
        eq(0,MotionTiming.duration(0,0,1));
        eq(300,MotionTiming.duration(1,0,1));
        eq(true,MotionTiming.duration(1,5,1)<MotionTiming.duration(1,0,1));
        eq(true,MotionTiming.duration(.1f,0,1)<MotionTiming.duration(1,0,1));
        eq(true,MotionTiming.duration(1,0,.62f)<MotionTiming.duration(1,0,1.45f));
        eq(-100f,MotionTiming.resisted(-10000,3000,1000));
        eq(3100f,MotionTiming.resisted(10000,3000,1000));
        eq(789.25f,MotionTiming.resisted(789.25f,3000,1000));
        eq(1,MotionTiming.nearest(510,1000,3));eq(0,MotionTiming.nearest(-2000,1000,3));
        eq(3,MotionTiming.nearest(9000,1000,3));
        eq(1,MotionTiming.target(200,1000,3,0,-220,-1000,320));
        eq(0,MotionTiming.target(90,1000,3,0,-90,-100,320));
        eq(0,MotionTiming.target(0,1000,3,0,300,1000,320));
        eq(2,MotionTiming.target(2400,1000,3,3,500,1000,320));
        eq(3,MotionTiming.target(3100,1000,3,3,-600,-1000,320));
        eq(0,MotionTiming.target(5,0,3,0,-10,-1000,320));
    }
    public static void main(String[] args){
        motion();
        eq(true,Model.matches("CAFE","Café","np.cafe"));
        eq(true,Model.matches("cam google","Camera","com.google.cam"));
        eq(false,Model.matches("offline","Camera","com.google.camera"));
        eq(true,Model.matches("  ","Camera","camera"));
        eq("music",Model.fold(" MUSIC  "));
        eq(true,Model.matches("काठमण","काठमण्डु","np.kathmandu"));
        eq(4,Model.cols(0));eq(5,Model.cols(1));for(int i=0;i<Model.GRIDS.length;i++)eq(Model.GRIDS[i],Model.grid(i)[0]+" × "+Model.grid(i)[1]);
        eq(6,Model.cols(2));eq(List.of("b","a"),Model.dockPut(List.of("a","b"),"a",2));eq(List.of("c","a","b"),Model.dockPut(List.of("a","b"),"c",0));eq(List.of("a","b","c"),Model.dockPut(List.of("a","b"),"c",9));
        eq(null,Model.dockPut(List.of("a","b","c","d","e"),"f",1));eq(List.of("b","c","d","a","e"),Model.dockPut(List.of("a","b","c","d","e"),"a",4));
        String f=Model.folder(" My\tapps ",List.of("a","b"));
        eq("My apps",Model.folderName(f));eq(List.of("a","b"),Model.folderApps(f));eq("Folder",Model.folderName(Model.folder("  ",List.of("a","b"))));
        eq(List.of("b","c"),Model.dockRemove(List.of(f,"c"),"a"));eq(List.of(f),Model.dockRemove(List.of(f,"c"),"c"));
        for(int row:new int[]{80,104,150,220}){
            for(int h=0;h<1200;h++){
                int rows=Model.drawerRows(h,row);
                eq(true,rows>=0&&rows<=6&&rows*row<=h);
                eq(h<row,Model.drawerUsesScroll(false,false,h,row));
                eq(true,Model.drawerUsesScroll(true,false,h,row));
                eq(true,Model.drawerUsesScroll(false,true,h,row));
            }
        }
        desk();feeds();
        eq("C",Model.letter("café"));eq("E",Model.letter("Éclair"));eq("#",Model.letter("7 days"));eq("#",Model.letter(""));
        eq(Tones.NAMES.length,Tones.COLOURS.length);eq(Tones.NAMES.length,Tones.SCENE.length);
        for(int i=0;i<Tones.COLOURS.length;i++){
            int c=Tones.COLOURS[i];eq(true,Tones.SCENE[i]<Scenes.NAMES.length);eq(true,Tones.contrast(c,Tones.on(c))>=4);
            for(int surface:new int[]{Tones.mix(c,0xFF0B0E16,.88f),Tones.mix(c,0xFFFFFFFF,.95f)})eq(true,Tones.contrast(Tones.readable(c,surface),surface)>=4.5);
        }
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
