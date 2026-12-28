package np.com.santoshkumaradhikari.glasshome;

import android.Manifest;
import android.content.*;
import android.content.pm.PackageManager;
import android.database.Cursor;
import android.graphics.Color;
import android.net.Uri;
import android.provider.CalendarContract;
import android.text.TextUtils;
import android.view.*;
import android.widget.*;
import java.text.DecimalFormat;
import java.util.*;

/** Cards that change by themselves: live headlines, exchange rates and the phone's own calendar. */
final class LiveCards {
    static final int REQ_CALENDAR=408;
    private static final String[] LANGS={"All","नेपाली","English"};
    private final HomeActivity h;
    private final Set<TextView> lines=Collections.newSetFromMap(new WeakHashMap<>());       // "Updated 5 min ago"
    LiveCards(HomeActivity h){this.h=h;}

    // ---------------------------------------------------------------- headlines
    private int lang(){return Math.max(0,Math.min(2,h.prefs.getInt("newsLang",0)));}
    /** Headlines in the chosen language from the chosen publishers. */
    private List<Feeds.Story> chosen(String topic,String[] words){
        Set<String> off=new HashSet<>(h.saved("newsOff"));int lang=lang();List<Feeds.Story> out=new ArrayList<>();
        for(Feeds.Story s:h.live.stories)if(!off.contains(s.source)&&(lang==0||s.lang.equals(lang==1?"ne":"en"))&&(topic==null||s.topic.equals(topic))&&(words==null||Model.matchesKey(words,Model.fold(s.title+" "+publisher(s)))))out.add(s);
        return out;
    }
    private static String publisher(Feeds.Story s){Feeds.Source p=Feeds.source(s.source);return p==null?"":p.name;}
    private static String when(Feeds.Story s){return (s.dated?"":"found ")+Feeds.ago(s.time,System.currentTimeMillis());}
    String stamp(String kind){
        switch(kind){
            case "news":return h.live.on()+"/"+h.live.version+"/"+lang()+"/"+h.prefs.getString("newsOff","");
            case "rates":return h.live.on()+"/"+h.live.version;
            default:return allowed()+"/"+(events==null?0:events.hashCode()+1);
        }
    }
    private String line(){
        Live l=h.live;if(l.busy)return "Updating…";if(!l.trouble.isEmpty())return l.trouble;
        return l.storiesAt<=0?"":"Updated "+Feeds.ago(l.storiesAt,System.currentTimeMillis());
    }
    void paint(){for(TextView t:lines)t.setText(line());}
    private Runnable reading;      // refills the list of all headlines while it is open
    void arrived(){paint();if(reading!=null)reading.run();}
    private TextView follow(TextView t){t.setText(line());lines.add(t);return t;}
    private LinearLayout body(){LinearLayout b=h.column();b.setPadding(h.d(16),h.d(12),h.d(16),h.d(12));return b;}
    private TextView text(String s,float size,int colour,boolean bold){return h.text(s,size,colour,bold);}
    private TextView chip(String s,boolean on,Runnable go){
        TextView t=text(s,14,on?Tones.on(h.colour):Color.WHITE,true);t.setGravity(Gravity.CENTER);t.setMinHeight(h.d(40));t.setPadding(h.d(14),0,h.d(14),0);t.setBackground(h.glass(on?h.colour:0x26FFFFFF,20,0));t.setOnClickListener(v->go.run());t.setFocusable(true);t.setSelected(on);if(on)t.setContentDescription(s+", selected");return t;
    }
    private ImageView again(int ink){
        ImageView i=new ImageView(h);i.setImageResource(R.drawable.ic_again);i.setColorFilter(ink);i.setScaleType(ImageView.ScaleType.CENTER);i.setContentDescription("Update now");i.setFocusable(true);h.springy(i);
        i.setOnClickListener(v->{if(h.live.busy)h.say("Already updating");else h.live.refresh();});return i;
    }
    /** Shown until the owner agrees to use the internet. */
    private View ask(String title,String about){
        LinearLayout b=body();b.addView(text(title,17,Color.WHITE,true));h.add(b,text(about,14,0xE6FFFFFF,false),4);
        TextView go=chip("Turn on live news and rates",true,h.live::turnOn);h.add(b,go,10);h.add(b,text("Glass Home uses the internet for this only, and sends nothing about you.",12,0xCCFFFFFF,false),8);return b;
    }
    View news(){
        if(!h.live.on())return ask("Nepali news","Live headlines from "+Feeds.SOURCES.size()+" Nepali publishers, in Nepali and English.");
        LinearLayout b=body(),top=h.horiz(),names=h.column();names.addView(text("Nepali news",17,Color.WHITE,true));names.addView(follow(text("",12,0xCCFFFFFF,false)));
        top.addView(names,new LinearLayout.LayoutParams(0,-2,1));top.addView(again(Color.WHITE),new LinearLayout.LayoutParams(h.d(44),h.d(44)));b.addView(top);
        LinearLayout pick=h.horiz();for(int i=0;i<3;i++){final int n=i;LinearLayout.LayoutParams q=new LinearLayout.LayoutParams(-2,-2);q.setMarginEnd(h.d(8));pick.addView(chip(LANGS[i],lang()==i,()->{h.prefs.edit().putInt("newsLang",n).apply();h.boardsChanged();}),q);}h.add(b,pick,8);
        List<Feeds.Story> all=chosen(null,null),few=Feeds.mix(all,7);
        for(Feeds.Story s:few)h.add(b,story(s,Color.WHITE,0xCCFFFFFF),6);
        if(few.isEmpty())h.add(b,text(h.live.busy?"Loading headlines…":"No headlines yet. Tap the arrows to try again.",14,0xE6FFFFFF,false),12);
        else h.add(b,chip("All "+all.size()+" headlines",false,this::page),12);
        return b;
    }
    private LinearLayout story(Feeds.Story s,int ink,int soft){
        LinearLayout r=h.column();r.setPadding(0,h.d(7),0,h.d(7));TextView t=text("",16,ink,true),u=text("",12,soft,false);t.setMaxLines(3);t.setEllipsize(TextUtils.TruncateAt.END);r.addView(t);h.add(r,u,2);
        r.setFocusable(true);r.setBackground(h.press(12));r.setTag(new TextView[]{t,u});bind(r,s);return r;
    }
    private void bind(LinearLayout r,Feeds.Story s){
        TextView[] t=(TextView[])r.getTag();t[0].setText(s.title);t[1].setText(publisher(s)+" · "+when(s));r.setContentDescription(s.title+", "+publisher(s)+", "+when(s));r.setOnClickListener(v->open(s.url));
    }
    private void open(String url){try{h.startActivity(new Intent(Intent.ACTION_VIEW,Uri.parse(url)));}catch(ActivityNotFoundException|SecurityException e){h.say("No browser found");}}

    /** Every headline, with topics and search. */
    private void page(){
        LinearLayout box=Panel.page(h,"Nepali news");LinearLayout top=h.horiz();TextView line=follow(text("",13,h.sub(),false));top.addView(line,new LinearLayout.LayoutParams(0,-2,1));top.addView(again(h.accent()),new LinearLayout.LayoutParams(h.d(44),h.d(40)));box.addView(top);
        EditText find=h.field("Search headlines");h.add(box,find,2);
        HorizontalScrollView slide=new HorizontalScrollView(h);slide.setHorizontalScrollBarEnabled(false);LinearLayout chips=h.horiz();slide.addView(chips);h.add(box,slide,8);
        ListView list=new ListView(h);list.setDivider(null);list.setVerticalScrollBarEnabled(false);list.setSelector(new android.graphics.drawable.ColorDrawable(0));
        List<Feeds.Story> shown=new ArrayList<>();String[] topic={null};
        BaseAdapter rows=new BaseAdapter(){
            @Override public int getCount(){return shown.size();}
            @Override public Object getItem(int i){return shown.get(i);}
            @Override public long getItemId(int i){return i;}
            @Override public boolean isEnabled(int i){return false;}
            @Override public View getView(int i,View old,ViewGroup parent){h.plain();if(old!=null){bind((LinearLayout)old,shown.get(i));return old;}return story(shown.get(i),h.ink(),h.sub());}
        };
        Runnable refill=()->{String q=find.getText().toString();shown.clear();shown.addAll(chosen(topic[0],q.trim().isEmpty()?null:Model.fold(q).split("\\s+")));rows.notifyDataSetChanged();},fill=()->{refill.run();list.setSelection(0);};
        List<TextView> marks=new ArrayList<>();
        for(int i=-1;i<Feeds.TOPICS.length;i++){
            final String t=i<0?null:Feeds.TOPICS[i];if(t!=null&&chosen(t,null).isEmpty())continue;
            TextView c=h.text(i<0?"All topics":Feeds.TOPIC_NAMES[i],14,h.ink(),true);c.setGravity(Gravity.CENTER);c.setMinHeight(h.d(40));c.setPadding(h.d(14),0,h.d(14),0);c.setFocusable(true);c.setTag(t);marks.add(c);LinearLayout.LayoutParams q=new LinearLayout.LayoutParams(-2,-2);q.setMarginEnd(h.d(8));chips.addView(c,q);
            c.setOnClickListener(v->{topic[0]=t;mark(marks,t);fill.run();});
        }
        mark(marks,null);list.setAdapter(rows);fill.run();
        find.addTextChangedListener(new android.text.TextWatcher(){
            public void beforeTextChanged(CharSequence s,int a,int b,int c){}
            public void onTextChanged(CharSequence s,int a,int b,int c){fill.run();}
            public void afterTextChanged(android.text.Editable e){}
        });
        LinearLayout.LayoutParams q=new LinearLayout.LayoutParams(-1,0,1);q.topMargin=h.d(4);box.addView(list,q);h.open(box,null,Panel.TALL,()->reading=null);reading=refill;
    }
    private void mark(List<TextView> marks,String topic){
        for(TextView c:marks){boolean on=Objects.equals(c.getTag(),topic);c.setSelected(on);c.setTextColor(on?Tones.on(h.colour):h.ink());c.setBackground(h.glass(on?h.colour:h.panelFill(),20,on?0:h.edge()));c.setContentDescription(c.getText()+(on?", selected":""));}
    }

    // ---------------------------------------------------------------- exchange rates
    private static final String[] FIRST={"GBP","USD","EUR","AUD","INR"};
    private static final DecimalFormat MONEY=new DecimalFormat("#,##0.00",java.text.DecimalFormatSymbols.getInstance(Locale.ENGLISH));
    View rates(){
        if(!h.live.on())return ask("Exchange rates","Today's rates for the Nepali rupee, from Nepal Rastra Bank.");
        LinearLayout b=body();b.addView(text("Nepali rupee today",17,Color.WHITE,true));List<Live.Rate> all=h.live.rates;
        if(all.isEmpty()){h.add(b,text(h.live.busy?"Loading rates…":"No rates yet.",14,0xE6FFFFFF,false),8);return b;}
        b.addView(text("Nepal Rastra Bank · "+h.live.ratesDay,12,0xCCFFFFFF,false));
        for(String k:FIRST)for(Live.Rate r:all)if(r.iso.equals(k))h.add(b,rate(r,Color.WHITE,0xCCFFFFFF),6);
        h.add(b,chip("All "+all.size()+" currencies",false,()->{
            LinearLayout box=Panel.page(h,"Exchange rates");box.addView(text("Buying and selling, in Nepali rupees. "+h.live.ratesDay+". Banks and money changers may differ a little.",13,h.sub(),false));
            LinearLayout in=h.column();for(Live.Rate r:h.live.rates)h.add(in,rate(r,h.ink(),h.sub()),10);ScrollView s=new ScrollView(h);s.addView(in);s.setVerticalScrollBarEnabled(false);LinearLayout.LayoutParams q=new LinearLayout.LayoutParams(-1,0,1);q.topMargin=h.d(8);box.addView(s,q);h.open(box,null,Panel.TALL,null);
        }),12);
        return b;
    }
    private View rate(Live.Rate r,int ink,int soft){
        LinearLayout row=h.horiz();row.setMinimumHeight(h.d(36));LinearLayout a=h.column();a.addView(text(r.unit+" "+r.iso,16,ink,true));a.addView(text(r.name,12,soft,false));row.addView(a,new LinearLayout.LayoutParams(0,-2,1));
        double move=r.buy-r.before;String arrow=Math.abs(move)<.005?"":move>0?"  ▲ "+MONEY.format(move):"  ▼ "+MONEY.format(-move);
        LinearLayout c=h.column();TextView v=text("Rs "+MONEY.format(r.buy)+arrow,16,ink,true),s=text("sell "+MONEY.format(r.sell),12,soft,false);v.setGravity(Gravity.END);s.setGravity(Gravity.END);c.addView(v,new LinearLayout.LayoutParams(-1,-2));c.addView(s,new LinearLayout.LayoutParams(-1,-2));row.addView(c,new LinearLayout.LayoutParams(-2,-2));return row;
    }

    // ---------------------------------------------------------------- the phone's own calendar, which Google, Samsung or Outlook already keeps the same on every device
    private static final class Event{final long id,begin,end;final String title,place;final boolean day;Event(long i,long b,long e,String t,String p,boolean d){id=i;begin=b;end=e;title=t;place=p;day=d;}
        @Override public int hashCode(){return Objects.hash(id,begin,end,title,place,day);}
        @Override public boolean equals(Object o){return o instanceof Event&&((Event)o).id==id&&((Event)o).begin==begin&&((Event)o).end==end&&((Event)o).title.equals(title)&&((Event)o).place.equals(place)&&((Event)o).day==day;}}
    private List<Event> events;private boolean asked;       // events is null until the calendar has been read
    boolean allowed(){return h.checkSelfPermission(Manifest.permission.READ_CALENDAR)==PackageManager.PERMISSION_GRANTED;}
    /** Reads the coming week again. The card is redrawn only if something is different. */
    void readEvents(){
        if(!h.board.uses("events")||!allowed())return;
        h.work(()->{
            List<Event> got=new ArrayList<>();long now=System.currentTimeMillis();
            Uri.Builder at=CalendarContract.Instances.CONTENT_URI.buildUpon();ContentUris.appendId(at,now-86_400_000L);ContentUris.appendId(at,now+8*86_400_000L);
            String[] want={CalendarContract.Instances.EVENT_ID,CalendarContract.Instances.BEGIN,CalendarContract.Instances.END,CalendarContract.Instances.TITLE,CalendarContract.Instances.EVENT_LOCATION,CalendarContract.Instances.ALL_DAY};
            try(Cursor c=h.getContentResolver().query(at.build(),want,CalendarContract.Instances.VISIBLE+"=1",null,CalendarContract.Instances.BEGIN+" ASC")){
                while(c!=null&&c.moveToNext()&&got.size()<8){
                    boolean day=c.getInt(5)==1;long begin=c.getLong(1),end=c.getLong(2);
                    if(day){long off=TimeZone.getDefault().getOffset(begin);begin-=off;end-=off;}       // all-day events are kept in UTC
                    if(end<=now&&end!=begin||begin<now-86_400_000L*30)continue;
                    got.add(new Event(c.getLong(0),begin,end,c.isNull(3)||c.getString(3).trim().isEmpty()?"(No title)":Feeds.plain(c.getString(3),120),c.isNull(4)?"":Feeds.plain(c.getString(4),80),day));
                }
            }catch(RuntimeException ignored){}
            h.runOnUiThread(()->{if(h.isDestroyed()||got.equals(events))return;events=got;h.boardsChanged();});
        });
    }
    View events(){
        LinearLayout b=body(),top=h.horiz();top.addView(text("My calendar",17,Color.WHITE,true),new LinearLayout.LayoutParams(0,-2,1));
        if(!allowed()){
            b.addView(top);h.add(b,text("The coming week from the calendar already on this phone. Events stay on the phone.",14,0xE6FFFFFF,false),4);
            h.add(b,chip("Show my events",true,()->{
                if(asked&&!h.shouldShowRequestPermissionRationale(Manifest.permission.READ_CALENDAR)){h.say("Allow Calendar under Permissions");try{h.startActivity(new Intent(android.provider.Settings.ACTION_APPLICATION_DETAILS_SETTINGS,Uri.fromParts("package",h.getPackageName(),null)));}catch(ActivityNotFoundException|SecurityException ignored){}}
                else{asked=true;h.requestPermissions(new String[]{Manifest.permission.READ_CALENDAR},REQ_CALENDAR);}
            }),10);return b;
        }
        ImageView plus=new ImageView(h);plus.setImageResource(R.drawable.ic_plus);plus.setColorFilter(Color.WHITE);plus.setScaleType(ImageView.ScaleType.CENTER);plus.setContentDescription("New event");plus.setFocusable(true);
        plus.setOnClickListener(v->{try{h.startActivity(new Intent(Intent.ACTION_INSERT,CalendarContract.Events.CONTENT_URI));}catch(ActivityNotFoundException|SecurityException e){h.say("No calendar app found");}});top.addView(plus,new LinearLayout.LayoutParams(h.d(44),h.d(40)));b.addView(top);
        if(events==null){h.add(b,text("Reading your calendar…",14,0xE6FFFFFF,false),4);readEvents();return b;}
        if(events.isEmpty())h.add(b,text("Nothing in the coming week.",14,0xE6FFFFFF,false),4);
        String last="";
        for(Event e:events){
            java.time.LocalDate d=java.time.Instant.ofEpochMilli(e.begin).atZone(java.time.ZoneId.systemDefault()).toLocalDate(),t=java.time.LocalDate.now();if(d.isBefore(t))d=t;
            long gap=d.toEpochDay()-t.toEpochDay();int[] n=Patro.date(d.toEpochDay());
            String day=(gap==0?"Today":gap==1?"Tomorrow":d.format(java.time.format.DateTimeFormatter.ofPattern("EEEE d MMM",Locale.ENGLISH)))+(n==null?"":" · "+Patro.digits(n[2])+" "+Patro.MONTHS[n[1]]);
            if(!day.equals(last)){h.add(b,text(day,13,0xFFFFD98A,true),10);last=day;}
            LinearLayout r=h.horiz();r.setMinimumHeight(h.d(42));r.setFocusable(true);r.setBackground(h.press(12));
            r.addView(text(e.day?"All day":android.text.format.DateFormat.getTimeFormat(h).format(new Date(e.begin)),14,0xE6FFFFFF,true),new LinearLayout.LayoutParams(h.d(74),-2));
            LinearLayout c=h.column();TextView name=text(e.title,15,Color.WHITE,false);name.setMaxLines(2);c.addView(name);if(!e.place.isEmpty()){TextView p=text(e.place,12,0xCCFFFFFF,false);p.setMaxLines(1);p.setEllipsize(TextUtils.TruncateAt.END);c.addView(p);}r.addView(c,new LinearLayout.LayoutParams(0,-2,1));
            r.setOnClickListener(v->{try{h.startActivity(new Intent(Intent.ACTION_VIEW,ContentUris.withAppendedId(CalendarContract.Events.CONTENT_URI,e.id)).putExtra(CalendarContract.EXTRA_EVENT_BEGIN_TIME,e.begin).putExtra(CalendarContract.EXTRA_EVENT_END_TIME,e.end));}catch(ActivityNotFoundException|SecurityException x){h.say("No calendar app found");}});
            h.add(b,r,2);
        }
        return b;
    }
}
