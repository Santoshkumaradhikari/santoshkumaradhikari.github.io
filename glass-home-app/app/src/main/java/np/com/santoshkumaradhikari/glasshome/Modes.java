package np.com.santoshkumaradhikari.glasshome;

import android.graphics.*;
import android.graphics.drawable.Drawable;
import android.text.TextUtils;
import android.view.*;
import android.widget.*;
import java.util.*;

/** The five kinds of first page. Classic is the grid of cells in HomeActivity; the other four are built here. */
final class Modes {
    static final int CLASSIC=0,LIST=1,SMART=2,DASH=3,TEXT=4;
    static final String[] NAMES={"Classic","One hand","Smart","Dashboard","Minimal"};
    static final String[] ABOUT={"Pages of apps, folders and widgets, with a dock. Swipe up for All apps.",
        "One tall list by your thumb: favourites first, then every app. Slide down the letters to jump.",
        "Your apps sorted into groups by themselves, with the ones you use most on top.",
        "Calendar, festivals, notes and more on one scrolling page.",
        "Just names. No icons, no dots, no pages. For a calmer phone."};
    private final HomeActivity h;
    /** What scrolls on the page, and the letters beside it. Either can be missing. */
    ViewGroup inner;AlphabetBar bar;
    Modes(HomeActivity h){this.h=h;}

    /** Changes whenever the page would look different. */
    String sign(){
        StringBuilder s=new StringBuilder("|mode").append(h.mode).append(h.board.alarm()).append(h.favs()).append(h.appsStamp()).append(part());
        for(HomeActivity.Item a:h.mostUsed(5))s.append(a.id);
        if(h.mode==DASH)for(String e:h.board.entries()){String k=e.split("\\|",-1)[0];s.append(e).append(h.board.stamp(k.startsWith(Desk.WIDGET)?k:Desk.CARD+k));}
        return s.append(h.board.stamp("c:patro")).toString();
    }
    private int built=-1;
    /** Builds the page, keeping the place it was scrolled to when only its contents have changed. */
    View build(int high){
        int was=built!=h.mode||inner==null?0:inner instanceof ListView?((ListView)inner).getFirstVisiblePosition():inner.getScrollY();
        View v=make(high);built=h.mode;final ViewGroup now=inner;
        if(was>0&&now!=null){if(now instanceof ListView)((ListView)now).setSelection(was);else now.post(()->now.scrollTo(0,was));}
        return v;
    }
    private View make(int high){
        inner=null;bar=null;
        switch(h.mode){
            case LIST:return list(high);
            case SMART:return smart();
            case DASH:return dash();
            default:return text(high);
        }
    }
    /** Back to the top. Says whether it had to move. */
    boolean top(){
        if(inner==null||!inner.canScrollVertically(-1))return false;
        if(inner instanceof ListView)((ListView)inner).setSelection(0);else ((ScrollView)inner).smoothScrollTo(0,0);
        return true;
    }

    // ---------------------------------------------------------------- shared parts
    private static int part(){int t=Calendar.getInstance().get(Calendar.HOUR_OF_DAY);return t<5?3:t<12?0:t<17?1:t<22?2:3;}
    private TextClock clock(float size,String face,String h12,String h24,int colour){
        TextClock t=new TextClock(h);t.setFormat12Hour(h12);t.setFormat24Hour(h24);t.setTextSize(size);t.setTextColor(colour);t.setIncludeFontPadding(false);t.setMaxLines(1);t.setTypeface(Typeface.create(face,Typeface.NORMAL));h.shade(t);return t;
    }
    /** Time, date and Nepali date, to the left. */
    private LinearLayout head(float size,String face,String above){
        LinearLayout b=h.column();
        if(above!=null){TextView t=h.text(above,20,Color.WHITE,true);h.shade(t);b.addView(t);}
        TextClock time=clock(size,face,"h:mm","HH:mm",Color.WHITE);h.add(b,time,above==null?0:2);
        h.add(b,clock(18,"sans-serif-medium","EEEE, d MMMM","EEEE, d MMMM",0xF2FFFFFF),5);
        String line=h.board.today(),alarm=h.board.alarm();
        TextView n=h.text(alarm.isEmpty()?line:line+"  ·  "+alarm,14,0xE6FFFFFF,false);h.shade(n);n.setMaxLines(1);n.setEllipsize(TextUtils.TruncateAt.END);h.add(b,n,3);
        b.setContentDescription("Clock and date");b.setOnClickListener(v->h.openKind("clock"));b.setOnLongClickListener(v->{h.homeMenu(0);return true;});return b;
    }
    private ScrollView scroll(LinearLayout body){
        ScrollView s=new ScrollView(h);s.setVerticalScrollBarEnabled(false);s.setOverScrollMode(View.OVER_SCROLL_NEVER);s.setVerticalFadingEdgeEnabled(true);s.setFadingEdgeLength(h.d(22));s.setFillViewport(true);
        body.setPadding(h.mode==TEXT?0:h.d(10),h.d(8),h.mode==TEXT?0:h.d(10),h.d(20));body.setOnLongClickListener(v->{h.homeMenu(0);return true;});s.addView(body);inner=s;return s;
    }
    private void used(LinearLayout into){
        List<HomeActivity.Item> top=h.mostUsed(5);if(top.size()<2)return;
        LinearLayout row=h.horiz();for(int i=0;i<5;i++){if(i<top.size()){HomeActivity.Cell c=h.cell(true,false);h.bind(c,top.get(i));h.split(row,c.view);}else h.gap(row);}
        LinearLayout box=h.column();box.setPadding(h.d(6),h.d(10),h.d(6),h.d(6));box.setBackground(h.glass(0x73101420,26,0x26FFFFFF));
        TextView t=h.text("Most used",13,0xE6FFFFFF,true);t.setPadding(h.d(10),0,0,h.d(2));box.addView(t);box.addView(row);h.add(into,box,18);
    }

    // ---------------------------------------------------------------- one hand
    private View list(int high){
        FrameLayout box=new FrameLayout(h);ListView l=new ListView(h);inner=l;
        l.setDivider(null);l.setSelector(new android.graphics.drawable.ColorDrawable(0));l.setVerticalScrollBarEnabled(false);l.setOverScrollMode(View.OVER_SCROLL_NEVER);l.setVerticalFadingEdgeEnabled(true);l.setFadingEdgeLength(h.d(22));
        List<HomeActivity.Item> favs=h.find(h.favs());List<Object> rows=new ArrayList<>();rows.add(0);rows.addAll(favs);
        List<String> marks=new ArrayList<>(Collections.singletonList("★"));List<Integer> starts=new ArrayList<>(Collections.singletonList(0));
        Set<String> hidden=new HashSet<>(h.saved("hidden"));Map<String,List<HomeActivity.Item>> by=new LinkedHashMap<>();
        for(HomeActivity.Item a:h.apps)if(!hidden.contains(a.id))by.computeIfAbsent(Model.letter(a.title),k->new ArrayList<>()).add(a);
        for(Map.Entry<String,List<HomeActivity.Item>> e:by.entrySet()){marks.add(e.getKey());starts.add(rows.size());rows.add(e.getKey());rows.addAll(e.getValue());}
        // The favourites sit at the bottom of the first view, where a thumb reaches them.
        int rowHigh=h.iconPx()+h.d(12),headHigh=Math.max(h.d(154),high-Math.max(1,favs.size())*rowHigh-h.d(10));
        l.setAdapter(new BaseAdapter(){
            @Override public int getCount(){return rows.size();}
            @Override public Object getItem(int i){return rows.get(i);}
            @Override public long getItemId(int i){return i;}
            @Override public int getViewTypeCount(){return 3;}
            @Override public int getItemViewType(int i){Object o=rows.get(i);return o instanceof HomeActivity.Item?1:o instanceof String?2:0;}
            @Override public boolean isEnabled(int i){return false;}
            @Override public View getView(int i,View old,ViewGroup parent){
                Object o=rows.get(i);h.overPicture();
                if(o instanceof HomeActivity.Item){
                    HomeActivity.Cell c;
                    if(old!=null)c=(HomeActivity.Cell)old.getTag();
                    else{c=h.cell(true,true);c.name.setTextSize(19);c.name.setTypeface(Typeface.create("sans-serif-medium",Typeface.NORMAL));c.view.setTag(c);c.view.setLayoutParams(new AbsListView.LayoutParams(-1,rowHigh));}
                    h.bind(c,(HomeActivity.Item)o);return c.view;
                }
                if(o instanceof String){
                    TextView t=old!=null?(TextView)old:h.text("",16,Color.WHITE,true);t.setPadding(h.d(14),h.d(16),0,h.d(4));h.shade(t);t.setText((String)o);return t;
                }
                LinearLayout b=h.column();b.setGravity(Gravity.TOP);b.setPadding(h.d(8),h.d(10),0,0);b.setLayoutParams(new AbsListView.LayoutParams(-1,headHigh));b.addView(head(66,"sans-serif-light",null));
                View space=new View(h);space.setOnLongClickListener(v->{h.homeMenu(0);return true;});b.addView(space,new LinearLayout.LayoutParams(-1,0,1));
                if(favs.isEmpty()){TextView pick=h.button("Choose favourites",h::chooseFavs);LinearLayout.LayoutParams q=new LinearLayout.LayoutParams(h.d(200),-2);q.bottomMargin=h.d(8);b.addView(pick,q);}
                return b;
            }
        });
        FrameLayout.LayoutParams lp=new FrameLayout.LayoutParams(-1,-1);lp.setMarginStart(h.d(10));lp.setMarginEnd(h.d(44));box.addView(l,lp);
        TextView big=h.text("",38,Tones.on(h.colour),true);big.setGravity(Gravity.CENTER);big.setBackground(h.glass(h.colour,38,0));big.setVisibility(View.GONE);
        FrameLayout.LayoutParams at=new FrameLayout.LayoutParams(h.d(76),h.d(76),Gravity.END|Gravity.TOP);at.setMarginEnd(h.d(62));box.addView(big,at);
        float text=android.util.TypedValue.applyDimension(android.util.TypedValue.COMPLEX_UNIT_SP,13,h.getResources().getDisplayMetrics());
        bar=new AlphabetBar(h,0xE6FFFFFF,Color.WHITE,text,n->{if(n<starts.size())l.setSelection(starts.get(n));});
        bar.onTouch((letter,y)->{if(letter==null){big.setVisibility(View.GONE);return;}big.setText(letter);big.setVisibility(View.VISIBLE);big.setTranslationY(Math.max(0,Math.min(box.getHeight()-h.d(76),bar.getTop()+y-h.d(38))));});
        bar.shade();bar.setLetters(marks);FrameLayout.LayoutParams b=new FrameLayout.LayoutParams(h.d(44),Math.round(high*.82f),Gravity.END|Gravity.BOTTOM);box.addView(bar,b);
        return box;
    }

    // ---------------------------------------------------------------- smart
    private View smart(){
        LinearLayout body=h.column();body.addView(head(56,"sans-serif-light",null));used(body);
        Set<String> hidden=new HashSet<>(h.saved("hidden"));List<HomeActivity.Item> all=new ArrayList<>();for(HomeActivity.Item a:h.apps)if(!hidden.contains(a.id))all.add(a);
        List<HomeActivity.Group> groups=h.groups(all);int across=h.getResources().getConfiguration().screenWidthDp>520?4:2;LinearLayout row=null;
        for(int i=0;i<groups.size();i++){
            if(i%across==0){row=h.horiz();row.setGravity(Gravity.TOP);h.add(body,row,i==0?14:8);}
            h.split(row,group(groups.get(i)));
        }
        if(row!=null)for(int i=groups.size();i%across!=0;i++)h.gap(row);
        return scroll(body);
    }
    /** Three apps to open straight away, and the rest behind the fourth place. */
    private View group(HomeActivity.Group g){
        LinearLayout box=h.column();box.setPadding(h.d(10),h.d(12),h.d(10),h.d(8));box.setBackground(h.pressable(h.glass(0x80101420,26,0x26FFFFFF),26));
        TextView t=h.text(g.title,14,Color.WHITE,true);t.setPadding(h.d(6),0,0,h.d(4));t.setMaxLines(1);t.setEllipsize(TextUtils.TruncateAt.END);box.addView(t);
        Runnable open=()->h.showApps(g.title,g.items,null);
        for(int r=0;r<2;r++){
            LinearLayout row=h.horiz();
            for(int c=0;c<2;c++){
                int n=r*2+c;
                if(n==3&&g.items.size()>4){
                    LinearLayout more=h.column();more.setGravity(Gravity.CENTER);TextView x=h.text("+"+(g.items.size()-3),16,Color.WHITE,true);x.setGravity(Gravity.CENTER);x.setBackground(h.glass(0x33FFFFFF,h.iconPx()/h.getResources().getDisplayMetrics().density/2,0));
                    more.addView(x,new LinearLayout.LayoutParams(h.iconPx(),h.iconPx()));more.setMinimumHeight(h.iconPx()+h.d(10));more.setContentDescription("All "+g.items.size()+" in "+g.title);more.setOnClickListener(v->open.run());h.split(row,more);
                }else if(n<g.items.size()){HomeActivity.Cell cell=h.cell(false,false);h.bind(cell,g.items.get(n));h.split(row,cell.view);}
                else h.gap(row);
            }
            row.setMinimumHeight(h.iconPx()+h.d(10));box.addView(row,new LinearLayout.LayoutParams(-1,-2));
        }
        box.setContentDescription(g.title+", "+g.items.size()+" apps");box.setOnClickListener(v->open.run());return box;
    }

    // ---------------------------------------------------------------- dashboard
    private View dash(){
        LinearLayout body=h.column();body.addView(head(52,"sans-serif-medium",new String[]{"Good morning","Good afternoon","Good evening","Good night"}[part()]));used(body);
        LinearLayout cards=h.board.build();h.add(body,cards,6);
        TextView more=h.button("Add a card or widget",()->h.board.choose(Board.PAGE));h.add(body,more,14);
        TextView tip=h.text("Hold a card to move, resize or remove it.",13,0xE6FFFFFF,false);tip.setGravity(Gravity.CENTER);h.shade(tip);h.add(body,tip,8);
        return scroll(body);
    }

    // ---------------------------------------------------------------- minimal
    private View text(int high){
        LinearLayout all=h.column();all.setPadding(h.d(28),h.d(24),h.d(28),h.d(4));all.addView(head(76,"sans-serif-thin",null));
        LinearLayout names=h.column();names.setGravity(Gravity.BOTTOM);
        final HomeActivity.Item phone=h.kindItem("phone"),camera=h.kindItem("camera");
        for(HomeActivity.Item a:h.find(h.favs()))if(a!=phone&&a!=camera)names.addView(word(a.title,27,()->h.launch(a,null),v->h.hold(v,a.id,null,HomeActivity.DRAWER)),new LinearLayout.LayoutParams(-1,-2));
        if(names.getChildCount()==0)names.addView(word("Choose your apps",22,h::chooseFavs,v->true));
        ScrollView s=scroll(names);all.addView(s,new LinearLayout.LayoutParams(-1,0,1));
        LinearLayout low=h.horiz();
        TextView left=word(phone==null?"":"Phone",17,()->{if(phone!=null)h.launch(phone,null);},v->true),mid=word("All apps",17,()->h.show(HomeActivity.DRAWER),v->true),right=word(camera==null?"":"Camera",17,()->{if(camera!=null)h.launch(camera,null);},v->true);
        mid.setGravity(Gravity.CENTER);right.setGravity(Gravity.CENTER_VERTICAL|Gravity.END);
        for(TextView t:new TextView[]{left,mid,right})low.addView(t,new LinearLayout.LayoutParams(0,-2,1));
        all.addView(low,new LinearLayout.LayoutParams(-1,-2));return all;
    }
    private TextView word(String s,float size,Runnable go,View.OnLongClickListener held){
        TextView t=h.text(s,size,Color.WHITE,false);t.setTypeface(Typeface.create("sans-serif-light",Typeface.NORMAL));t.setMinHeight(h.d(size>20?56:52));t.setMaxLines(1);t.setEllipsize(TextUtils.TruncateAt.END);
        t.setBackground(h.press(14));t.setFocusable(true);t.setOnClickListener(v->go.run());t.setOnLongClickListener(held);return t;
    }

    /** A small drawing of each style, for choosing one. */
    static final class Sketch extends Drawable {
        private final int mode,colour;private final float dp;private final Paint p=new Paint(Paint.ANTI_ALIAS_FLAG);
        Sketch(int mode,int colour,float dp){this.mode=mode;this.colour=colour;this.dp=dp;}
        private void bar(Canvas c,float x,float y,float w,float t,int col){p.setColor(col);c.drawRoundRect(new RectF(x,y,x+w,y+t),t/2,t/2,p);}
        private void block(Canvas c,float x,float y,float w,float t,int col){p.setColor(col);c.drawRoundRect(new RectF(x,y,x+w,y+t),3*dp,3*dp,p);}
        private void dot(Canvas c,float x,float y,float r,int col){p.setColor(col);c.drawCircle(x,y,r,p);}
        @Override public void draw(Canvas c){
            Rect b=getBounds();float w=b.width(),t=b.height(),l=b.left,o=b.top,s=w/20;int white=0xF2FFFFFF,soft=0x73FFFFFF,glass=0x40FFFFFF;
            p.setColor(mode==TEXT?0xFF15161C:Tones.mix(colour,0xFF0B0E16,.45f));c.drawRoundRect(new RectF(b),9*dp,9*dp,p);
            switch(mode){
                case CLASSIC:
                    bar(c,l+2*s,o+t*.10f,8*s,t*.06f,white);block(c,l+2*s,o+t*.23f,7.5f*s,t*.11f,glass);block(c,l+10.5f*s,o+t*.23f,7.5f*s,t*.11f,glass);
                    for(int r=0;r<3;r++)for(int k=0;k<4;k++)dot(c,l+(3.4f+k*4.4f)*s,o+t*(.45f+r*.13f),1.45f*s,soft);
                    block(c,l+1.4f*s,o+t*.83f,17.2f*s,t*.12f,glass);for(int k=0;k<4;k++)dot(c,l+(3.4f+k*4.4f)*s,o+t*.89f,1.35f*s,white);break;
                case LIST:
                    bar(c,l+2*s,o+t*.10f,8*s,t*.06f,white);
                    for(int r=0;r<5;r++){dot(c,l+3.4f*s,o+t*(.40f+r*.12f),1.4f*s,r==0?white:soft);bar(c,l+6*s,o+t*(.385f+r*.12f),(r%2==0?7.5f:5.5f)*s,t*.03f,white);}
                    for(int r=0;r<9;r++)dot(c,l+17.8f*s,o+t*(.34f+r*.066f),.42f*s,white);break;
                case SMART:
                    bar(c,l+2*s,o+t*.08f,8*s,t*.055f,white);
                    for(int r=0;r<3;r++)for(int k=0;k<2;k++){float x=l+(1.6f+k*8.6f)*s,y=o+t*(.2f+r*.26f);block(c,x,y,8*s,t*.235f,glass);for(int q=0;q<4;q++)dot(c,x+(2.4f+(q%2)*3.2f)*s,y+t*(.07f+(q/2)*.1f),1.2f*s,q==0?white:soft);}break;
                case DASH:
                    bar(c,l+2*s,o+t*.08f,10*s,t*.055f,white);block(c,l+1.6f*s,o+t*.19f,16.8f*s,t*.34f,glass);
                    for(int r=0;r<4;r++)for(int k=0;k<7;k++)dot(c,l+(3.1f+k*2.3f)*s,o+t*(.25f+r*.075f),.5f*s,r==1&&k==3?white:soft);
                    block(c,l+1.6f*s,o+t*.56f,8.1f*s,t*.16f,glass);block(c,l+10.3f*s,o+t*.56f,8.1f*s,t*.16f,glass);block(c,l+1.6f*s,o+t*.75f,16.8f*s,t*.18f,glass);for(int r=0;r<2;r++)bar(c,l+3*s,o+t*(.79f+r*.06f),(11-r*3)*s,t*.025f,soft);break;
                default:
                    bar(c,l+2.4f*s,o+t*.12f,9*s,t*.055f,white);for(int r=0;r<5;r++)bar(c,l+2.4f*s,o+t*(.44f+r*.095f),new float[]{7,9.5f,6,8,5.5f}[r]*s,t*.03f,soft);
            }
        }
        @Override public void setAlpha(int a){}
        @Override public void setColorFilter(ColorFilter f){}
        @SuppressWarnings("deprecation") @Override public int getOpacity(){return PixelFormat.TRANSLUCENT;}
    }
}
