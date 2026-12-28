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
    private static final String[] OWN={"patro","calendar","battery","tools","used","note"};
    private static final String[] OWN_NAMES={"Nepali date","Nepali calendar","Battery","Quick tools","Most used apps","Quick note"};
    private static final int[] TALL={96,176,280};
    private final HomeActivity h;
    private final AppWidgetHost host;
    private final AppWidgetManager manager;
    private final List<TextView> levels=new ArrayList<>();
    private final List<ImageView> torches=new ArrayList<>();
    private String battery="",charging="";
    private long day;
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
        if(!h.prefs.contains("board"+where))return new ArrayList<>(where==HOME?Arrays.asList("patro|0|1","battery|0|1"):Arrays.asList("calendar|0|0","tools|0|0","used|0|0","note|0|0"));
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
            case "battery":return power();
            case "tools":return tools();
            case "used":return used(half);
            case "note":return note();
            default:return null;
        }
    }
    private void patroPage(){try{h.startActivity(new Intent(Intent.ACTION_VIEW,Uri.parse("https://santoshkumaradhikari.com.np/patro/")));}catch(ActivityNotFoundException|SecurityException e){h.say("No browser found");}}
    private View date(){
        int[] n=Patro.date(day);LinearLayout b=body();b.setGravity(Gravity.CENTER_VERTICAL);
        if(n==null){b.addView(small("Date outside the calendar"));return b;}
        TextView top=big(Patro.digits(n[2])+" "+Patro.MONTHS[n[1]],25);top.setIncludeFontPadding(true);b.addView(top);
        b.addView(small(Patro.DAYS[Patro.weekday(day)]+", "+Patro.digits(n[0])));
        b.setContentDescription("Nepali date: "+n[2]+" "+Patro.MONTHS_EN[n[1]]+" "+n[0]);b.setOnClickListener(v->patroPage());return b;
    }
    private View month(){
        int[] n=Patro.date(day);LinearLayout b=body();
        if(n==null){b.addView(small("Date outside the calendar"));return b;}
        b.addView(big(Patro.MONTHS[n[1]]+" "+Patro.digits(n[0]),19));
        long first=day-n[2]+1;int lead=Patro.weekday(first),len=Patro.length(n[0],n[1]);
        LinearLayout names=h.horiz();for(int i=0;i<7;i++)names.addView(dayCell(Patro.SHORT[i],i==6?0xFFFF9AA6:0xCCFFFFFF,false),new LinearLayout.LayoutParams(0,h.d(28),1));
        h.add(b,names,6);
        for(int row=0;row*7<lead+len;row++){
            LinearLayout r=h.horiz();
            for(int c=0;c<7;c++){
                int d=row*7+c-lead+1;boolean on=d==n[2];
                r.addView(dayCell(d<1||d>len?"":Patro.digits(d),on?Tones.on(h.colour):c==6?0xFFFF9AA6:Color.WHITE,on),new LinearLayout.LayoutParams(0,h.d(32),1));
            }
            b.addView(r,new LinearLayout.LayoutParams(-1,-2));
        }
        b.setContentDescription("Nepali calendar, "+Patro.MONTHS_EN[n[1]]+" "+n[0]+", today is "+n[2]);b.setOnClickListener(v->patroPage());return b;
    }
    private View dayCell(String s,int ink,boolean on){
        FrameLayout f=new FrameLayout(h);TextView t=h.text(s,14,ink,on);t.setGravity(Gravity.CENTER);
        if(on)t.setBackground(h.glass(h.colour,16,0));f.addView(t,new FrameLayout.LayoutParams(h.d(32),-1,Gravity.CENTER));
        f.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO_HIDE_DESCENDANTS);return f;
    }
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
