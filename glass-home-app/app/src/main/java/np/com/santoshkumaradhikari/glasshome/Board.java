package np.com.santoshkumaradhikari.glasshome;

import android.annotation.SuppressLint;
import android.app.*;
import android.appwidget.*;
import android.content.*;
import android.graphics.*;
import android.hardware.camera2.*;
import android.net.Uri;
import android.os.*;
import android.provider.Settings;
import android.text.InputType;
import android.view.*;
import android.widget.*;
import java.util.*;

/** Widgets: Glass Home's own cards and those from other apps, on Home and on the widget page. */
final class Board {
    static final int HOME=0,PAGE=1,REQ_BIND=402,REQ_SET=403,HOST=7021;
    private static final String[] OWN={"patro","calendar","festivals","web","canon","battery","tools","used","note"};
    private static final String[] OWN_NAMES={"Nepali date","Nepali calendar","Coming festivals","My website","Canon chapter","Battery","Quick tools","Most used apps","Quick note"};
    private static final int[] TALL={96,176,280};
    private final HomeActivity h;
    private final AppWidgetHost host;
    private final AppWidgetManager manager;
    private final List<TextView> levels=new ArrayList<>();
    private final List<ImageView> torches=new ArrayList<>();
    private String battery="",charging="";
    private long day;
    private volatile Almanac almanac;
    private int shift;          // months away from this month in the calendar card
    private boolean torchOn,listening;
    private String torchId;

    private final BroadcastReceiver changes=new BroadcastReceiver(){
        @Override public void onReceive(Context c,Intent i){
            if(Intent.ACTION_BATTERY_CHANGED.equals(i.getAction())){
                int level=i.getIntExtra(BatteryManager.EXTRA_LEVEL,-1),scale=i.getIntExtra(BatteryManager.EXTRA_SCALE,100),state=i.getIntExtra(BatteryManager.EXTRA_STATUS,0);
                if(level<0||scale<=0)return;
                battery=(level*100/scale)+"%";
                charging=state==BatteryManager.BATTERY_STATUS_FULL?"Full":state==BatteryManager.BATTERY_STATUS_CHARGING?"Charging":level*100/scale<=20?"Low battery":"On battery";
                for(int n=0;n+1<levels.size();n+=2){levels.get(n).setText(battery);levels.get(n+1).setText(charging);}
            }else if(day!=Patro.today(System.currentTimeMillis()))h.boardsChanged();
        }
    };
    private final CameraManager.TorchCallback torch=new CameraManager.TorchCallback(){
        @Override public void onTorchModeChanged(String id,boolean on){if(id.equals(torchId)){torchOn=on;paintTorches();}}
    };

    Board(HomeActivity h){
        this.h=h;host=new AppWidgetHost(h.getApplicationContext(),HOST);manager=AppWidgetManager.getInstance(h);
        try{
            CameraManager cams=h.getSystemService(CameraManager.class);
            if(cams!=null)for(String id:cams.getCameraIdList())if(Boolean.TRUE.equals(cams.getCameraCharacteristics(id).get(CameraCharacteristics.FLASH_INFO_AVAILABLE))){torchId=id;break;}
        }catch(CameraAccessException|RuntimeException ignored){}
    }
    /** Reads the calendar file. Called on the worker thread. */
    void read(){
        if(almanac!=null)return;
        try{almanac=new Almanac(h.getAssets().open("almanac.txt"));}catch(java.io.IOException|RuntimeException e){return;}      // cards then show dates only
        new Handler(Looper.getMainLooper()).post(()->{if(!h.isDestroyed())h.boardsChanged();});
    }
    private Almanac.Day about(long n){Almanac a=almanac;return a==null?null:a.day(n);}
    void start(){
        if(listening)return;listening=true;
        try{host.startListening();}catch(RuntimeException ignored){}      // one broken widget must not stop the launcher
        IntentFilter f=new IntentFilter(Intent.ACTION_BATTERY_CHANGED);f.addAction(Intent.ACTION_TIME_TICK);f.addAction(Intent.ACTION_TIME_CHANGED);
        h.registerReceiver(changes,f);
        CameraManager cams=h.getSystemService(CameraManager.class);if(torchId!=null&&cams!=null)cams.registerTorchCallback(torch,null);
        if(day!=0&&day!=Patro.today(System.currentTimeMillis()))h.boardsChanged();
    }
    void stop(){
        if(!listening)return;listening=false;
        try{host.stopListening();}catch(RuntimeException ignored){}
        h.unregisterReceiver(changes);
        CameraManager cams=h.getSystemService(CameraManager.class);if(torchId!=null&&cams!=null)cams.unregisterTorchCallback(torch);
    }

    // Each entry is kind|height|half. The kind is one of OWN, or w: and a widget number.
    List<String> entries(int where){
        if(!h.prefs.contains("board"+where))return new ArrayList<>(where==HOME?Arrays.asList("patro|0|1","battery|0|1"):Arrays.asList("web|0|0","calendar|0|0","festivals|0|0","canon|0|0","tools|0|0","used|0|0","note|0|0"));
        return h.saved("board"+where);
    }
    private void save(int where,List<String> list){h.save("board"+where,list);h.boardsChanged();}
    private static String[] split(String e){String[] p=e.split("\\|");return p.length==3?p:new String[]{p[0],"0","0"};}
    private static int tall(String[] p){try{return Math.max(0,Math.min(2,Integer.parseInt(p[1])));}catch(NumberFormatException e){return 0;}}

    /** All cards for one place. Two half-width cards next to each other share a row. */
    LinearLayout build(int where){
        day=Patro.today(System.currentTimeMillis());
        LinearLayout all=h.column();LinearLayout open=null;
        List<String> list=entries(where);
        for(int i=0;i<list.size();i++){
            String e=list.get(i);String[] p=split(e);boolean half="1".equals(p[2]);
            View card=card(where,i,p,half);if(card==null)continue;
            if(half&&open!=null){h.split(open,card);open=null;}
            else{
                LinearLayout row=h.horiz();row.setGravity(Gravity.TOP);h.split(row,card);h.add(all,row,8);
                open=half?row:null;
            }
        }
        return all;
    }
    void forget(){levels.clear();torches.clear();}
    private View card(int where,int at,String[] p,boolean half){
        WidgetBox box=new WidgetBox(h,()->edit(where,at));View inside;int height=-2;
        if(p[0].startsWith("w:")){
            inside=appWidget(p,half);if(inside==null)return null;height=h.d(TALL[tall(p)]);
        }else{
            inside=own(p[0],half);if(inside==null)return null;
            inside.setBackground(h.glass(0x8C101420,24,0x26FFFFFF));if(half)height=h.d(TALL[0]);
        }
        box.addView(inside,new FrameLayout.LayoutParams(-1,height));
        return box;
    }
    private View appWidget(String[] p,boolean half){
        try{
            int id=Integer.parseInt(p[0].substring(2));AppWidgetProviderInfo info=manager.getAppWidgetInfo(id);
            if(info==null){TextView gone=h.text("This widget's app is not available. Hold to remove.",14,Color.WHITE,false);gone.setGravity(Gravity.CENTER);gone.setPadding(h.d(12),0,h.d(12),0);gone.setBackground(h.glass(0x8C101420,24,0));return gone;}
            AppWidgetHostView v=host.createView(h,id,info);v.setAppWidget(id,info);
            float dp=h.getResources().getDisplayMetrics().density;int w=Math.round(h.getResources().getDisplayMetrics().widthPixels/dp)-44;if(half)w=w/2;
            size(v,w,TALL[tall(p)]);
            return v;
        }catch(RuntimeException e){return null;}
    }
    @SuppressWarnings("deprecation") private static void size(AppWidgetHostView v,int w,int t){v.updateAppWidgetSize(null,w,t,w,t);}

    // ---------------------------------------------------------------- Glass Home's own cards
    private LinearLayout body(){LinearLayout b=h.column();b.setPadding(h.d(16),h.d(12),h.d(16),h.d(12));return b;}
    private TextView big(String s,float size){TextView t=h.text(s,size,Color.WHITE,true);t.setMaxLines(1);return t;}
    private TextView small(String s){TextView t=h.text(s,13,0xE6FFFFFF,false);t.setMaxLines(2);return t;}
    private View own(String kind,boolean half){
        switch(kind){
            case "patro":return date();
            case "calendar":return month();
            case "festivals":return festivals();
            case "web":return web();
            case "canon":return canon();
            case "battery":return power();
            case "tools":return tools();
            case "used":return used(half);
            case "note":return note();
            default:return null;
        }
    }
    private static final String SITE="https://santoshkumaradhikari.com.np";
    private void page(String path){try{h.startActivity(new Intent(Intent.ACTION_VIEW,Uri.parse(SITE+path)));}catch(ActivityNotFoundException|SecurityException e){h.say("No browser found");}}
    private View date(){
        int[] n=Patro.date(day);LinearLayout b=body();b.setGravity(Gravity.CENTER_VERTICAL);
        if(n==null){b.addView(small("Date outside the calendar"));return b;}
        TextView top=big(Patro.digits(n[2])+" "+Patro.MONTHS[n[1]],25);top.setIncludeFontPadding(true);b.addView(top);
        b.addView(small(Patro.DAYS[Patro.weekday(day)]+", "+Patro.digits(n[0])));
        Almanac.Day a=about(day);if(a!=null){TextView t=small(a.main().isEmpty()?a.text(Almanac.TITHI_NE):a.main().get(0).ne);t.setMaxLines(1);t.setEllipsize(android.text.TextUtils.TruncateAt.END);b.addView(t);}
        b.setContentDescription("Nepali date: "+n[2]+" "+Patro.MONTHS_EN[n[1]]+" "+n[0]);b.setOnClickListener(v->sheet(day));return b;
    }
    private View month(){LinearLayout b=body();fill(b);return b;}
    private ImageView arrow(int icon,String name,Runnable go){
        ImageView i=new ImageView(h);i.setImageResource(icon);i.setColorFilter(Color.WHITE);i.setScaleType(ImageView.ScaleType.CENTER);i.setBackground(h.glass(0x26FFFFFF,20,0));
        i.setContentDescription(name);i.setOnClickListener(v->go.run());i.setFocusable(true);return i;
    }
    /** The month, then everything about today. Changing month only redraws this card. */
    private void fill(LinearLayout b){
        b.removeAllViews();int[] t=Patro.date(day);if(t==null){b.addView(small("Date outside the calendar"));return;}
        int all=Math.max(0,Math.min((Patro.LAST-Patro.FIRST+1)*12-1,(t[0]-Patro.FIRST)*12+t[1]+shift));int year=Patro.FIRST+all/12,m=all%12;
        long first=day-t[2]+1;for(int k=(t[0]-Patro.FIRST)*12+t[1];k<all;k++)first+=Patro.length(Patro.FIRST+k/12,k%12);for(int k=(t[0]-Patro.FIRST)*12+t[1]-1;k>=all;k--)first-=Patro.length(Patro.FIRST+k/12,k%12);
        int len=Patro.length(year,m),lead=Patro.weekday(first);
        java.time.LocalDate from=java.time.LocalDate.ofEpochDay(first),to=from.plusDays(len-1);
        LinearLayout head=h.horiz(),names=h.column();names.addView(big(Patro.MONTHS[m]+" "+Patro.digits(year),20));
        String ad=short3(from)+(from.getYear()!=to.getYear()?" "+from.getYear():"")+" – "+short3(to)+" "+to.getYear();names.addView(small(ad));
        names.setOnClickListener(v->{shift=0;fill(b);});names.setContentDescription("Nepali calendar, "+Patro.MONTHS_EN[m]+" "+year+", "+ad+(shift==0?", today is "+t[2]:". Tap to return to this month"));
        head.addView(names,new LinearLayout.LayoutParams(0,-2,1));
        LinearLayout.LayoutParams q=new LinearLayout.LayoutParams(h.d(42),h.d(42));q.setMarginStart(h.d(8));
        head.addView(arrow(R.drawable.web_back,"Previous month",()->{shift--;fill(b);}),q);head.addView(arrow(R.drawable.web_next,"Next month",()->{shift++;fill(b);}),q);b.addView(head);
        LinearLayout week=h.horiz();for(int i=0;i<7;i++){TextView w=h.text(Patro.SHORT[i],13,i==6?0xFFFF9AA6:0xCCFFFFFF,true);w.setGravity(Gravity.CENTER);week.addView(w,new LinearLayout.LayoutParams(0,h.d(28),1));}h.add(b,week,6);
        for(int row=0;row*7<lead+len;row++){
            LinearLayout r=h.horiz();
            for(int c=0;c<7;c++){int d=row*7+c-lead+1;r.addView(d<1||d>len?new View(h):cell(first+d-1,d,c==6),new LinearLayout.LayoutParams(0,h.d(46),1));}
            b.addView(r,new LinearLayout.LayoutParams(-1,-2));
        }
        // What is on this month
        int shown=0;StringBuilder rest=new StringBuilder();
        for(int d=1;d<=len&&almanac!=null;d++){
            Almanac.Day a=about(first+d-1);if(a==null)continue;
            for(Almanac.Event e:a.main()){if(shown++<6)h.add(b,line(first+d-1,Patro.digits(d),e),shown==1?8:2);else rest.append(rest.length()>0?", ":"").append(Patro.digits(d)).append(" ").append(e.ne);}
        }
        if(rest.length()>0){TextView more=small("+ "+rest);more.setMaxLines(4);h.add(b,more,6);}
        if(shift==0){Almanac.Day a=about(day);if(a!=null){View now=today(a);now.setOnClickListener(v->sheet(day));h.add(b,now,10);}}
        TextView foot=h.text("Open Nepali Patro",14,Color.WHITE,true);foot.setGravity(Gravity.CENTER);foot.setMinHeight(h.d(44));foot.setBackground(h.glass(0x26FFFFFF,22,0));foot.setOnClickListener(v->page("/patro/"));h.add(b,foot,10);
    }
    private static String short3(java.time.LocalDate d){return d.getMonth().getDisplayName(java.time.format.TextStyle.SHORT,Locale.ENGLISH);}
    private View cell(long n,int d,boolean saturday){
        Almanac.Day a=about(n);boolean on=n==day,off=saturday||a!=null&&a.holiday();
        LinearLayout c=h.column();c.setGravity(Gravity.CENTER);
        TextView big=h.text(Patro.digits(d),16,on?Tones.on(h.colour):off?0xFFFF9AA6:Color.WHITE,true);big.setGravity(Gravity.CENTER);big.setIncludeFontPadding(false);
        boolean busy=a!=null&&!a.main().isEmpty();
        TextView ad=h.text((busy?"• ":"")+java.time.LocalDate.ofEpochDay(n).getDayOfMonth(),10,on?Tones.on(h.colour):0xCCFFFFFF,false);ad.setGravity(Gravity.CENTER);ad.setIncludeFontPadding(false);
        c.addView(big,new LinearLayout.LayoutParams(-1,-2));c.addView(ad,new LinearLayout.LayoutParams(-1,-2));
        if(on)c.setBackground(h.glass(h.colour,14,0));
        c.setContentDescription(Patro.digits(d)+(on?", today":"")+(busy?", "+a.main().get(0).en:""));c.setFocusable(true);c.setOnClickListener(v->sheet(n));return c;
    }
    private View line(long n,String when,Almanac.Event e){
        LinearLayout r=h.horiz();r.setMinimumHeight(h.d(34));TextView w=h.text(when,14,e.kind=='h'?0xFFFF9AA6:0xFFFFD98A,true);r.addView(w,new LinearLayout.LayoutParams(h.d(40),-2));
        TextView t=h.text(e.ne+" · "+e.en,14,Color.WHITE,false);t.setMaxLines(2);r.addView(t,new LinearLayout.LayoutParams(0,-2,1));r.setOnClickListener(v->sheet(n));return r;
    }
    private View today(Almanac.Day a){
        LinearLayout b=h.column();b.setPadding(h.d(12),h.d(10),h.d(12),h.d(10));b.setBackground(h.glass(0x26FFFFFF,18,0));
        TextView t=h.text(a.text(Almanac.TITHI_NE),15,Color.WHITE,true);b.addView(t);
        b.addView(small(a.text(Almanac.NEPAL_SAMBAT)));
        b.addView(small("Sunrise "+Almanac.clock(a.time(Almanac.SUNRISE))+" · Sunset "+Almanac.clock(a.time(Almanac.SUNSET))));
        b.addView(small("Rahu Kaal "+span(a,Almanac.RAHU)));
        int[] now=part(a);if(now!=null)b.addView(small("Now: "+Almanac.part(now[0])+", until "+Almanac.clock(now[2])));
        b.addView(small("Times are for Kathmandu. Tap for everything."));return b;
    }
    private static String span(Almanac.Day a,int i){return Almanac.clock(a.time(i))+" – "+Almanac.clock(a.time(i+1));}
    private static int nepalMinutes(){return (int)Math.floorMod((System.currentTimeMillis()+20700000L)/60000L,1440L);}
    private int[] part(Almanac.Day a){
        Almanac.Day next=about(a.day+1),before=about(a.day-1);if(next==null)return null;int now=nepalMinutes();
        for(int[] p:Almanac.choghadiya(Patro.weekday(a.day),a.time(Almanac.SUNRISE),a.time(Almanac.SUNSET),next.time(Almanac.SUNRISE)))if(now>=p[1]&&now<p[2])return p;
        if(before!=null)for(int[] p:Almanac.choghadiya(Patro.weekday(before.day),before.time(Almanac.SUNRISE),before.time(Almanac.SUNSET),a.time(Almanac.SUNRISE)))if(now+1440>=p[1]&&now+1440<p[2])return new int[]{p[0],p[1]-1440,p[2]-1440};
        return null;
    }
    private View festivals(){
        LinearLayout b=body();b.addView(big("Coming festivals",15));int n=0;
        for(long k=day;k<day+120&&n<6&&almanac!=null;k++){
            Almanac.Day a=about(k);if(a==null)break;int[] d=Patro.date(k);if(d==null)break;
            for(Almanac.Event e:a.main()){
                if(n++>=6)break;long gap=k-day;LinearLayout r=h.horiz();r.setMinimumHeight(h.d(44));final long at=k;
                TextView w=h.text(Patro.digits(d[2])+" "+Patro.MONTHS[d[1]],14,e.kind=='h'?0xFFFF9AA6:0xFFFFD98A,true);r.addView(w,new LinearLayout.LayoutParams(h.d(84),-2));
                LinearLayout c=h.column();TextView t=h.text(e.ne,15,Color.WHITE,false);t.setMaxLines(1);t.setEllipsize(android.text.TextUtils.TruncateAt.END);c.addView(t);
                TextView u=small(e.en+" · "+(gap==0?"today":gap==1?"tomorrow":"in "+gap+" days"));u.setMaxLines(2);c.addView(u);r.addView(c,new LinearLayout.LayoutParams(0,-2,1));
                r.setOnClickListener(v->sheet(at));h.add(b,r,4);
            }
        }
        if(n==0)h.add(b,small("Loading the calendar…"),4);
        return b;
    }

    /** Everything the website's Patro says about one day. */
    private void sheet(long n){
        int[] d=Patro.date(n);if(d==null||h.isFinishing())return;Almanac.Day a=about(n);
        LinearLayout c=h.column();c.setPadding(h.d(22),h.d(6),h.d(22),h.d(18));
        java.time.LocalDate ad=java.time.LocalDate.ofEpochDay(n);
        c.addView(h.text(ad.format(java.time.format.DateTimeFormatter.ofPattern("EEEE, d MMMM yyyy",Locale.ENGLISH)),15,0xFFD8DAE4,false));
        if(a==null)h.add(c,h.text("Tithi, festivals and times are available from 2080 to 2095 BS.",15,Color.WHITE,false),12);
        else{
            for(Almanac.Event e:a.events){
                h.add(c,h.text((e.kind=='h'?"● ":e.kind=='e'?"◐ ":"• ")+e.ne+" · "+e.en,16,e.kind=='h'?0xFFFF9AA6:0xFFFFD98A,true),12);
                if(!e.aboutEn.isEmpty())h.add(c,h.text(e.aboutEn,14,0xFFE6E8F0,false),2);if(!e.aboutNe.isEmpty())h.add(c,h.text(e.aboutNe,14,0xFFE6E8F0,false),2);
            }
            row(c,"Tithi",a.text(Almanac.TITHI_NE)+"\n"+a.text(Almanac.TITHI_EN)+until(a,Almanac.TITHI_END));
            row(c,"Nepal Sambat",a.text(Almanac.NEPAL_SAMBAT));
            row(c,"Nakshatra",a.text(Almanac.NAKSHATRA)+until(a,Almanac.NAKSHATRA_END));
            row(c,"Yoga",a.text(Almanac.YOGA)+until(a,Almanac.YOGA_END));row(c,"Karana",a.text(Almanac.KARANA));
            row(c,"Moon in",a.text(Almanac.MOON_IN));row(c,"Sun in",a.text(Almanac.SUN_IN));
            row(c,"Season",a.text(Almanac.SEASON)+"\n"+a.text(Almanac.AYANA));row(c,"Year name",a.text(Almanac.YEAR_NAME));
            row(c,"Sunrise, sunset",span(a,Almanac.SUNRISE));row(c,"Moonrise",Almanac.clock(a.time(Almanac.MOONRISE)));row(c,"Moonset",Almanac.clock(a.time(Almanac.MOONSET)));
            row(c,"Rahu Kaal",span(a,Almanac.RAHU));row(c,"Yamaganda",span(a,Almanac.YAMA));row(c,"Gulika",span(a,Almanac.GULIKA));
            row(c,"Abhijit",span(a,Almanac.ABHIJIT));row(c,"Brahma muhurta",span(a,Almanac.BRAHMA));
            StringBuilder bad=new StringBuilder();for(String x:a.raw(Almanac.DURMUHURTA).split("\\+")){String[] p=x.split("-");if(p.length==2)bad.append(bad.length()>0?"\n":"").append(Almanac.clock(Integer.parseInt(p[0]))).append(" – ").append(Almanac.clock(Integer.parseInt(p[1])));}
            if(bad.length()>0)row(c,"Durmuhurta",bad.toString());
            String pk=a.raw(Almanac.PANCHAK);if(pk.length()>1)row(c,"Panchak",(pk.charAt(0)=='n'?"Until ":"From ")+Almanac.clock(Math.floorMod(Integer.parseInt(pk.substring(1)),1440))+(Integer.parseInt(pk.substring(1))>=1440?", "+Integer.parseInt(pk.substring(1))/1440+" day(s) later":""));
            Almanac.Day next=about(n+1);
            if(next!=null){
                List<int[]> parts=Almanac.choghadiya(Patro.weekday(n),a.time(Almanac.SUNRISE),a.time(Almanac.SUNSET),next.time(Almanac.SUNRISE));int[] now=n==day?part(a):null;
                for(int half=0;half<2;half++){
                    h.add(c,h.text(half==0?"Choghadiya, day":"Choghadiya, night",16,Color.WHITE,true),16);
                    for(int[] p:parts.subList(half*8,half*8+8)){
                        boolean on=now!=null&&now[1]==p[1];int mood=Almanac.PART_MOOD[p[0]];
                        h.add(c,h.text(Almanac.clock(Math.floorMod(p[1],1440))+" – "+Almanac.clock(Math.floorMod(p[2],1440))+"   "+Almanac.part(p[0])+(on?"  ← now":""),14,mood>0?0xFF9FE3B8:mood<0?0xFFFF9AA6:0xFFE6E8F0,on),3);
                    }
                }
            }
            h.add(c,h.text("All times are Nepal time, for Kathmandu.",13,0xFFBCC0CE,false),14);
        }
        ScrollView s=new ScrollView(h);s.addView(c);
        AlertDialog.Builder box=new AlertDialog.Builder(h).setTitle(Patro.digits(d[2])+" "+Patro.MONTHS[d[1]]+" "+Patro.digits(d[0])+", "+Patro.DAYS[Patro.weekday(n)]).setView(s)
            .setPositiveButton("Close",null).setNeutralButton("Next day",(x,w)->sheet(n+1)).setNegativeButton("Day before",(x,w)->sheet(n-1));
        AlertDialog shown=box.show();Window w=shown.getWindow();if(w!=null)w.setBackgroundDrawable(h.glass(0xFF1B1D2A,26,0));
    }
    private static String until(Almanac.Day a,int i){int m=a.time(i);return m<0?"":", until "+(m<0?"":Almanac.clock(m));}
    private void row(LinearLayout c,String name,String value){
        LinearLayout r=h.horiz();r.setGravity(Gravity.TOP);r.addView(h.text(name,14,0xFFBCC0CE,false),new LinearLayout.LayoutParams(h.d(118),-2));r.addView(h.text(value,15,Color.WHITE,false),new LinearLayout.LayoutParams(0,-2,1));h.add(c,r,10);
    }

    // ---------------------------------------------------------------- the website
    /** Title, address, icon, colour, and the app that opens it when installed (blank if there is none). */
    private static final Object[][] WEB={
        {"Listen & watch",null},
        {"Nepal FM Radio","/radio/",R.drawable.web_radio,0xFFD3203F,"radio"},{"Nepal Stream","/stream/",R.drawable.web_tv,0xFF2F6FD8,"stream"},{"Nepal Video Player","/video-player/",R.drawable.web_play,0xFF7A4BC2,"videoplayer"},
        {"Investor’s Canon",null},
        {"Canon book","/investors-canon/",R.drawable.web_book,0xFFB7791F,"canon"},{"First Purchase","/investors-canon/first-purchase.html",R.drawable.web_flag,0xFF1B8A5A,""},{"Canon Score","/investors-canon/canon-score-engine.html",R.drawable.web_gauge,0xFF0E8596,""},{"Research","/research/",R.drawable.web_chart,0xFFC2410C,""},
        {"Everyday",null},
        {"Nepali Patro","/patro/",R.drawable.web_calendar,0xFFD3203F,""},{"Nepali news","/patro/news/",R.drawable.web_news,0xFF26427E,""},{"Flight Finder","/flights/",R.drawable.web_plane,0xFF2F8FE8,"flights"},{"Ganana","/ganana/",R.drawable.web_calc,0xFFB0102C,"ganana"},
        {"Nepal Ask","/ask/",R.drawable.web_chat,0xFF1B8A5A,"ask"},{"Nepal Scan","/scanner/",R.drawable.web_scan,0xFF59657D,"scan"},{"Nepal Print","/print/",R.drawable.web_print,0xFF164CD1,"print"},
        {"Browser & Android",null},
        {"Nepal Browser","/browser/",R.drawable.web_shield,0xFFC8102E,"browser"},{"Battery Monitor","/battery/",R.drawable.web_battery,0xFF1B8A5A,"battery"},{"BudBridge","/budbridge/",R.drawable.web_buds,0xFF7048D6,"budbridge"},{"Ember Icons","/ember/",R.drawable.web_flame,0xFFD97706,"ember"},
        {"About",null},
        {"Website","/",R.drawable.web_person,0xFF26427E,""},{"All apps","/#apps",R.drawable.web_apps,0xFF59657D,""},{"Contact","/#contact",R.drawable.web_mail,0xFFD6336C,""}};
    private View web(){
        LinearLayout b=body();b.addView(big("santoshkumaradhikari.com.np",15));LinearLayout row=null;int n=0;
        for(Object[] w:WEB){
            if(w[1]==null){finish(row,n);row=null;n=0;h.add(b,small((String)w[0]),12);continue;}
            if(row==null||n==4){finish(row,n);row=h.horiz();row.setGravity(Gravity.TOP);n=0;h.add(b,row,6);}
            String name=(String)w[0],path=(String)w[1],app=(String)w[4];
            LinearLayout c=h.column();c.setGravity(Gravity.CENTER_HORIZONTAL);ImageView i=new ImageView(h);i.setImageResource((Integer)w[2]);i.setScaleType(ImageView.ScaleType.CENTER);i.setBackground(h.glass((Integer)w[3],17,0));
            c.addView(i,new LinearLayout.LayoutParams(h.d(50),h.d(50)));TextView t=h.text(name,12,Color.WHITE,false);t.setGravity(Gravity.CENTER);t.setMaxLines(2);h.add(c,t,5);
            c.setContentDescription(name);c.setFocusable(true);h.springy(c);c.setOnClickListener(v->{if(!h.openOwn(app,name))page(path);});
            h.split(row,c);n++;
        }
        finish(row,n);h.add(b,small("Opens your app when it is installed, or the website."),12);return b;
    }
    private void finish(LinearLayout row,int n){if(row!=null)for(int i=n;i<4;i++)h.gap(row);}
    private View canon(){
        LinearLayout b=body();String[] c=null;
        try(java.io.BufferedReader r=new java.io.BufferedReader(new java.io.InputStreamReader(h.getAssets().open("canon.txt"),java.nio.charset.StandardCharsets.UTF_8))){
            List<String> all=new ArrayList<>();for(String s=r.readLine();s!=null;s=r.readLine())all.add(s);
            c=all.get((int)Math.floorMod(day+h.prefs.getInt("canonSkip",0),(long)all.size())).split("\t");
        }catch(java.io.IOException|RuntimeException ignored){}
        b.addView(small("The Investor’s Canon · chapter for today"));
        if(c==null||c.length<3){b.setOnClickListener(v->page("/investors-canon/"));return b;}
        final String slug=c[0];TextView t=h.text(c[1]+". "+c[2],17,Color.WHITE,true);h.add(b,t,4);
        LinearLayout acts=h.horiz();h.split(acts,chip("Read",()->page("/investors-canon/chapters/"+slug)));h.split(acts,chip("Another",()->{h.prefs.edit().putInt("canonSkip",h.prefs.getInt("canonSkip",0)+1).apply();h.boardsChanged();}));h.split(acts,chip("Contents",()->page("/investors-canon/")));h.add(b,acts,10);return b;
    }
    private View chip(String s,Runnable go){TextView t=h.text(s,14,Color.WHITE,true);t.setGravity(Gravity.CENTER);t.setMinHeight(h.d(44));t.setBackground(h.glass(0x26FFFFFF,22,0));t.setOnClickListener(v->go.run());t.setFocusable(true);return t;}
    private View power(){
        LinearLayout b=body();b.setGravity(Gravity.CENTER_VERTICAL);TextView top=big(battery,27),under=small(charging);
        b.addView(top);b.addView(under);levels.add(top);levels.add(under);
        b.setOnClickListener(v->open(Intent.ACTION_POWER_USAGE_SUMMARY));return b;
    }
    private void open(String action){
        try{h.startActivity(new Intent(action));}catch(ActivityNotFoundException|SecurityException e){try{h.startActivity(new Intent(Settings.ACTION_SETTINGS));}catch(ActivityNotFoundException ignored){}}
    }
    private View tools(){
        LinearLayout b=h.horiz();b.setPadding(h.d(8),h.d(12),h.d(8),h.d(12));
        boolean panels=Build.VERSION.SDK_INT>=29;
        if(torchId!=null){ImageView t=tool(b,"Torch",R.drawable.ic_torch,this::flipTorch);torches.add(t);paintTorches();}
        tool(b,"Wi-Fi",R.drawable.ic_wifi,()->open(panels?Settings.Panel.ACTION_WIFI:Settings.ACTION_WIFI_SETTINGS));
        tool(b,"Sound",R.drawable.ic_sound,()->open(panels?Settings.Panel.ACTION_VOLUME:Settings.ACTION_SOUND_SETTINGS));
        tool(b,"Display",R.drawable.ic_display,()->open(Settings.ACTION_DISPLAY_SETTINGS));
        tool(b,"Battery",R.drawable.ic_power,()->open(Intent.ACTION_POWER_USAGE_SUMMARY));
        return b;
    }
    private ImageView tool(LinearLayout row,String name,int icon,Runnable action){
        LinearLayout c=h.column();c.setGravity(Gravity.CENTER_HORIZONTAL);ImageView i=new ImageView(h);i.setImageResource(icon);i.setScaleType(ImageView.ScaleType.CENTER);
        i.setBackground(h.glass(0x33FFFFFF,24,0));c.addView(i,new LinearLayout.LayoutParams(h.d(48),h.d(48)));
        TextView t=h.text(name,12,Color.WHITE,false);t.setGravity(Gravity.CENTER);h.add(c,t,5);
        c.setContentDescription(name);c.setFocusable(true);c.setOnClickListener(v->action.run());h.springy(c);row.addView(c,new LinearLayout.LayoutParams(0,-2,1));return i;
    }
    private void flipTorch(){
        try{CameraManager cams=h.getSystemService(CameraManager.class);if(cams!=null)cams.setTorchMode(torchId,!torchOn);}
        catch(CameraAccessException|RuntimeException e){h.say("The torch is not available right now");}
    }
    private void paintTorches(){
        for(ImageView i:torches){i.setBackground(h.glass(torchOn?0xFFFFFFFF:0x33FFFFFF,24,0));i.setColorFilter(torchOn?0xFF1B1D2A:Color.WHITE);}
    }
    private View used(boolean half){
        LinearLayout b=body();b.addView(big("Most used",15));LinearLayout row=h.horiz();int n=half?2:5;
        List<HomeActivity.Item> top=h.mostUsed(n);
        if(top.isEmpty())h.add(b,small("Apps you open from Glass Home will appear here."),4);
        else{for(int i=0;i<n;i++){if(i<top.size()){HomeActivity.Cell c=h.cell(!half,false);h.bind(c,top.get(i));h.split(row,c.view);}else h.gap(row);}h.add(b,row,4);}
        return b;
    }
    private View note(){
        LinearLayout b=body();String s=h.prefs.getString("note","");
        TextView t=h.text(s.isEmpty()?"Tap to write a note":s,15,s.isEmpty()?0xE6FFFFFF:Color.WHITE,false);t.setMaxLines(6);t.setMinHeight(h.d(56));t.setGravity(Gravity.CENTER_VERTICAL);
        b.addView(t);b.setContentDescription("Quick note: "+t.getText());b.setOnClickListener(v->write());return b;
    }
    private void write(){
        EditText in=new EditText(h);in.setText(h.prefs.getString("note",""));in.setMinLines(3);in.setMaxLines(8);in.setHint("Your note stays on this phone");
        in.setInputType(InputType.TYPE_CLASS_TEXT|InputType.TYPE_TEXT_FLAG_MULTI_LINE|InputType.TYPE_TEXT_FLAG_CAP_SENTENCES);
        new AlertDialog.Builder(h).setTitle("Quick note").setView(in).setPositiveButton("Save",(d,w)->{h.prefs.edit().putString("note",in.getText().toString().trim()).apply();h.boardsChanged();}).setNegativeButton("Cancel",null).show();
    }

    // ---------------------------------------------------------------- arranging
    private void edit(int where,int at){
        List<String> list=entries(where);if(at>=list.size()||h.isFinishing())return;
        String[] p=split(list.get(at));boolean app=p[0].startsWith("w:"),half="1".equals(p[2]);
        List<String> labels=new ArrayList<>();List<Runnable> acts=new ArrayList<>();
        labels.add(half?"Make full width":"Make half width");acts.add(()->{list.set(at,p[0]+"|"+p[1]+"|"+(half?0:1));save(where,list);});
        if(app)for(int s=0;s<3;s++){if(s==tall(p))continue;final int n=s;labels.add(new String[]{"Short","Medium height","Tall"}[s]);acts.add(()->{list.set(at,p[0]+"|"+n+"|"+p[2]);save(where,list);});}
        if(at>0){labels.add("Move up");acts.add(()->{Collections.swap(list,at,at-1);save(where,list);});}
        if(at+1<list.size()){labels.add("Move down");acts.add(()->{Collections.swap(list,at,at+1);save(where,list);});}
        labels.add(where==HOME?"Move to the widget page":"Move to Home");acts.add(()->{
            String e=list.remove(at);h.save("board"+where,list);List<String> other=entries(1-where);other.add(e);save(1-where,other);});
        labels.add("Remove");acts.add(()->{list.remove(at);if(app)try{host.deleteAppWidgetId(Integer.parseInt(p[0].substring(2)));}catch(RuntimeException ignored){}save(where,list);});
        labels.add("Add another widget");acts.add(()->choose(where));
        new AlertDialog.Builder(h).setTitle("Widget").setItems(labels.toArray(new String[0]),(d,w)->acts.get(w).run()).show();
    }
    void choose(int where){
        List<String> labels=new ArrayList<>();List<Runnable> acts=new ArrayList<>();
        List<String> have=entries(where);
        for(int i=0;i<OWN.length;i++){
            final String k=OWN[i];boolean there=false;for(String e:have)there|=split(e)[0].equals(k);if(there)continue;
            labels.add(OWN_NAMES[i]);acts.add(()->{have.add(k+"|0|"+(k.equals("patro")||k.equals("battery")?1:0));save(where,have);});
        }
        List<Object[]> others=new ArrayList<>();
        try{
            for(AppWidgetProviderInfo info:manager.getInstalledProvidersForProfile(android.os.Process.myUserHandle())){
                CharSequence app;try{app=h.getPackageManager().getApplicationInfo(info.provider.getPackageName(),0).loadLabel(h.getPackageManager());}catch(android.content.pm.PackageManager.NameNotFoundException e){app=info.provider.getPackageName();}
                others.add(new Object[]{app+" · "+info.loadLabel(h.getPackageManager()),info});
            }
        }catch(RuntimeException ignored){}
        others.sort((a,b)->((String)a[0]).compareToIgnoreCase((String)b[0]));
        for(Object[] o:others){labels.add((String)o[0]);acts.add(()->take((AppWidgetProviderInfo)o[1],where));}
        new AlertDialog.Builder(h).setTitle(where==HOME?"Add to Home":"Add to the widget page").setItems(labels.toArray(new String[0]),(d,w)->acts.get(w).run()).setNegativeButton("Cancel",null).show();
    }
    private void take(AppWidgetProviderInfo info,int where){
        int id=host.allocateAppWidgetId();
        // Kept in storage because Android may close Glass Home while the widget's own setup screen is open.
        h.prefs.edit().putInt("waitingWidget",id).putInt("waitingPlace",where).apply();
        boolean allowed=false;try{allowed=manager.bindAppWidgetIdIfAllowed(id,info.getProfile(),info.provider,null);}catch(RuntimeException ignored){}
        if(allowed){set(id);return;}
        Intent ask=new Intent(AppWidgetManager.ACTION_APPWIDGET_BIND).putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID,id)
            .putExtra(AppWidgetManager.EXTRA_APPWIDGET_PROVIDER,info.provider).putExtra(AppWidgetManager.EXTRA_APPWIDGET_PROVIDER_PROFILE,info.getProfile());
        try{h.startActivityForResult(ask,REQ_BIND);}catch(ActivityNotFoundException|SecurityException e){drop();h.say("This phone did not allow the widget");}
    }
    private void set(int id){
        AppWidgetProviderInfo info=manager.getAppWidgetInfo(id);if(info==null){drop();return;}
        if(info.configure==null||(Build.VERSION.SDK_INT>=28&&(info.widgetFeatures&AppWidgetProviderInfo.WIDGET_FEATURE_CONFIGURATION_OPTIONAL)!=0)){keep();return;}
        try{host.startAppWidgetConfigureActivityForResult(h,id,0,REQ_SET,null);}catch(ActivityNotFoundException|SecurityException e){keep();}
    }
    void result(int request,int code){
        if(request!=REQ_BIND&&request!=REQ_SET)return;
        int id=h.prefs.getInt("waitingWidget",-1);if(id<0)return;
        if(code!=Activity.RESULT_OK)drop();else if(request==REQ_BIND)set(id);else keep();
    }
    private void drop(){int id=h.prefs.getInt("waitingWidget",-1);if(id>=0)try{host.deleteAppWidgetId(id);}catch(RuntimeException ignored){}h.prefs.edit().remove("waitingWidget").apply();}
    private void keep(){
        int id=h.prefs.getInt("waitingWidget",-1),where=h.prefs.getInt("waitingPlace",PAGE);if(id<0)return;
        AppWidgetProviderInfo info=manager.getAppWidgetInfo(id);float dp=h.getResources().getDisplayMetrics().density;
        int high=info==null?0:Math.round(info.minHeight/dp),wide=info==null?400:Math.round(info.minWidth/dp);
        List<String> list=entries(where);list.add("w:"+id+"|"+(high>190?2:high>100?1:0)+"|"+(wide<=150?1:0));
        h.prefs.edit().remove("waitingWidget").apply();save(where,list);h.say("Widget added. Hold it to change its size or place.");
    }
}
