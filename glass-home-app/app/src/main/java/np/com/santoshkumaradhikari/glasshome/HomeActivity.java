package np.com.santoshkumaradhikari.glasshome;

import android.app.*;
import android.app.role.RoleManager;
import android.content.*;
import android.content.pm.*;
import android.content.res.Configuration;
import android.graphics.Bitmap;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.Drawable;
import android.graphics.drawable.RippleDrawable;
import android.content.res.ColorStateList;
import android.os.*;
import android.provider.Settings;
import android.text.*;
import android.util.LruCache;
import android.view.*;
import android.view.inputmethod.*;
import android.widget.*;
import java.util.*;
import java.util.concurrent.*;

public final class HomeActivity extends Activity {
    private static final int HOME=0,DRAWER=1,OPTIONS=2,REQ_HOME=401;
    private final ExecutorService worker=Executors.newSingleThreadExecutor();
    private final Handler ui=new Handler(Looper.getMainLooper());
    private android.content.SharedPreferences prefs;
    private LinearLayout page;
    private GridView drawerGrid;
    private DrawerAdapter drawerAdapter;
    private EditText search;
    private TextView result;
    private List<Item> apps=new ArrayList<>();
    private boolean loaded,refreshFailed;
    private String drawerQuery="";
    private int screen=HOME, layout, tone, scene, generation;
    private boolean ownIcons,openKeyboard,plain;
    private Map<String,String> kinds=new HashMap<>();
    private ScrollView homeScroll;
    private AlphabetBar letters;
    private List<Integer> letterStarts=new ArrayList<>();
    private Dialog openFolder;
    private boolean dragging,redrawLater,packagesChanged;
    private String shownApps="";
    /** Redraws Home after apps change, waiting if a folder is open or an app is being dragged. */
    private void homeChanged(){
        if(isDestroyed()||screen!=HOME)return;
        if(dragging||openFolder!=null){redrawLater=true;return;}
        redrawLater=false;draw();
    }
    private void settle(){if(redrawLater)ui.post(this::homeChanged);}
    private GestureDetector swipes;
    private final LruCache<String,Bitmap> rounds=new LruCache<String,Bitmap>(16*1024){
        @Override protected int sizeOf(String key,Bitmap b){return Math.max(1,b.getByteCount()/1024);}
    };
    private boolean light;
    private int ink,sub,panel,edge,accent;
    private final BroadcastReceiver packages = new BroadcastReceiver() {
        @Override public void onReceive(Context context, Intent intent) {
            if(Intent.ACTION_PACKAGE_REMOVED.equals(intent.getAction())&&intent.getBooleanExtra(Intent.EXTRA_REPLACING,false))return;
            packagesChanged=true;refresh();
        }
    };
    private static final class Item{
        final ComponentName cn; final String id,title,key; final ResolveInfo ri;
        Item(ResolveInfo r, String t){ri=r;title=t;cn=new ComponentName(r.activityInfo.packageName,r.activityInfo.name);id=cn.flattenToString();key=Model.fold(t+" "+cn.getPackageName());}
    }
    private int d(float v){return (int)(v*getResources().getDisplayMetrics().density+.5f);}
    @Override public void onCreate(Bundle s){
        super.onCreate(s);
        prefs=getSharedPreferences("glass",MODE_PRIVATE);
        layout=Math.max(0,Math.min(2,prefs.getInt("layout",1)));
        tone=Math.max(0,Math.min(2,prefs.getInt("tone",0)));
        scene=Math.max(0,Math.min(Scenes.NAMES.length-1,prefs.getInt("scene",0)));
        ownIcons=prefs.getBoolean("ownIcons",true);
        swipes=new GestureDetector(this,new GestureDetector.SimpleOnGestureListener(){
            @Override public boolean onFling(MotionEvent from,MotionEvent to,float vx,float vy){
                if(from==null||to==null)return false;
                float dy=to.getY()-from.getY();
                if(Math.abs(dy)<d(70)||Math.abs(vy)<d(300)||Math.abs(vy)<Math.abs(vx)*1.4f)return false;
                if(screen==HOME&&dy<0&&(homeScroll==null||!homeScroll.canScrollVertically(1))){show(DRAWER);return true;}
                if(screen==DRAWER&&dy>0&&startedAtTop){show(HOME);return true;}
                return false;
            }
        });
        if(s!=null){screen=Math.max(HOME,Math.min(OPTIONS,s.getInt("screen",HOME)));drawerQuery=s.getString("query","");}
        IntentFilter filter = new IntentFilter();
        filter.addAction(Intent.ACTION_PACKAGE_ADDED); filter.addAction(Intent.ACTION_PACKAGE_REMOVED); filter.addAction(Intent.ACTION_PACKAGE_CHANGED);
        filter.addDataScheme("package");
        if(Build.VERSION.SDK_INT>=33) registerReceiver(packages,filter,Context.RECEIVER_NOT_EXPORTED); else registerReceiver(packages,filter);
        draw();
    }
    @Override protected void onResume(){super.onResume();if(screen==OPTIONS)draw();refresh();}
    @Override protected void onSaveInstanceState(Bundle out){super.onSaveInstanceState(out);out.putInt("screen",screen);out.putString("query",search==null?drawerQuery:search.getText().toString());}
    @Override protected void onDestroy(){generation++;closeFolder();worker.shutdownNow();ui.removeCallbacksAndMessages(null);unregisterReceiver(packages);super.onDestroy();}
    @Override protected void onNewIntent(Intent i){super.onNewIntent(i);setIntent(i);if(i.hasCategory(Intent.CATEGORY_HOME))show(HOME);}
    @SuppressWarnings("deprecation") @Override public void onBackPressed(){
        if(screen!=HOME){show(HOME);return;}
        // A normal preview is not the system launcher: Back must leave it.
        // The assigned HOME activity remains on its Home surface instead.
        if(!defaultHome())finish();
    }
    private boolean startedAtTop;
    private static boolean touches(View v,MotionEvent e){
        android.graphics.Rect r=new android.graphics.Rect();
        return v!=null&&v.getVisibility()==View.VISIBLE&&v.getGlobalVisibleRect(r)&&r.contains((int)e.getX(),(int)e.getY());
    }
    @Override public boolean dispatchTouchEvent(MotionEvent e){
        if(e.getActionMasked()==MotionEvent.ACTION_DOWN)startedAtTop=drawerGrid!=null&&!drawerGrid.canScrollVertically(-1)&&!touches(letters,e);
        if(swipes!=null&&swipes.onTouchEvent(e)&&e.getActionMasked()==MotionEvent.ACTION_UP){
            // The swipe already did its job, so the icon under the finger must not open too.
            MotionEvent stop=MotionEvent.obtain(e);stop.setAction(MotionEvent.ACTION_CANCEL);super.dispatchTouchEvent(stop);stop.recycle();
            return true;
        }
        return super.dispatchTouchEvent(e);
    }
    private boolean keyboardVisible(EditText field){
        if(Build.VERSION.SDK_INT>=30){
            WindowInsets insets=field.getRootWindowInsets();
            return insets!=null&&insets.isVisible(WindowInsets.Type.ime());
        }
        android.graphics.Rect frame=new android.graphics.Rect();
        field.getWindowVisibleDisplayFrame(frame);
        android.util.DisplayMetrics full=new android.util.DisplayMetrics();
        getWindowManager().getDefaultDisplay().getRealMetrics(full);
        // Legacy APIs lack a direct IME visibility query. A large bottom inset
        // is enough to restore keyboard only on the actively focused field.
        return full.heightPixels-frame.bottom>d(120);
    }
    @Override public void onConfigurationChanged(Configuration c){
        boolean focused=screen==DRAWER&&search!=null&&search.hasFocus();
        int selStart=focused?search.getSelectionStart():0,selEnd=focused?search.getSelectionEnd():0;
        boolean hadKeyboard=focused&&keyboardVisible(search);
        super.onConfigurationChanged(c);draw();
        if(!focused||search==null||screen!=DRAWER)return;
        EditText field=search;
        field.requestFocus();
        if(selStart>=0&&selEnd>=0)field.setSelection(Math.min(selStart,field.length()),Math.min(selEnd,field.length()));
        if(hadKeyboard)field.post(()->{
            if(isDestroyed()||screen!=DRAWER||search!=field||!field.hasFocus())return;
            InputMethodManager manager=(InputMethodManager)getSystemService(INPUT_METHOD_SERVICE);
            if(manager!=null)manager.showSoftInput(field,InputMethodManager.SHOW_IMPLICIT);
        });
    }

    private void refresh(){
        final int token=++generation;
        worker.execute(()->{
            List<Item> found=new ArrayList<>();
            Set<String> seen=new HashSet<>();
            final Map<String,String> kindsNow=new HashMap<>();
            PackageManager pm=getPackageManager();
            Intent req=new Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER);
            try {
                for(ResolveInfo r:pm.queryIntentActivities(req,0)){
                    if(r.activityInfo==null || getPackageName().equals(r.activityInfo.packageName) || !r.activityInfo.exported)continue;
                    CharSequence l=r.loadLabel(pm);
                    Item it=new Item(r,l==null?r.activityInfo.packageName:l.toString());
                    if(seen.add(it.id))found.add(it);
                }
                kindsNow.putAll(IconSet.find(pm));
                java.text.Collator coll=java.text.Collator.getInstance();
                found.sort((a,b)->{int k=coll.compare(a.title,b.title);return k!=0?k:a.id.compareTo(b.id);});
            } catch(RuntimeException ignored) {
                ui.post(()->{if(isDestroyed()||token!=generation)return;refreshFailed=true;if(screen==DRAWER&&search!=null)renderDrawer();else homeChanged();});
                return;
            }
            ui.post(()->{if(isDestroyed()||token!=generation)return;
                if(found.isEmpty()&&!apps.isEmpty()){refreshFailed=true;if(screen==DRAWER&&search!=null)renderDrawer();else homeChanged();return;}
                StringBuilder sign=new StringBuilder();
                for(Item a:found)sign.append(a.id).append('\t').append(a.title).append('\n');
                sign.append(new TreeMap<>(kindsNow));
                boolean same=loaded&&!refreshFailed&&!packagesChanged&&sign.toString().equals(shownApps);
                if(same)return;          // nothing new, so leave the screen alone
                shownApps=sign.toString();if(packagesChanged)rounds.evictAll();packagesChanged=false;
                apps=found;kinds=kindsNow;loaded=true;refreshFailed=false;
                firstLayout();
                List<String> oldPins=pins(),next=Model.prunePins(oldPins,seen);
                if(!oldPins.equals(next))save("pins",next);
                List<String> oldHome=saved("home"),nextHome=Model.pruneHome(oldHome,seen,Model.MAX_HOME);
                if(!oldHome.equals(nextHome))save("home",nextHome);
                if(screen==DRAWER && search!=null) renderDrawer(); else homeChanged();});
        });
    }

    private boolean followsLight(){return tone==1 || (tone==0 && (getResources().getConfiguration().uiMode&Configuration.UI_MODE_NIGHT_MASK)!=Configuration.UI_MODE_NIGHT_YES);}
    private GradientDrawable glass(int fill,float radius,int stroke){
        GradientDrawable g=new GradientDrawable();g.setColor(fill);g.setCornerRadius(d(radius));
        if(stroke!=0)g.setStroke(d(1),stroke);return g;
    }
    private Drawable pressable(Drawable shape,float radius){
        return new RippleDrawable(ColorStateList.valueOf(screen==HOME||!light?0x33FFFFFF:0x22102342),shape,glass(Color.WHITE,radius,0));
    }
    private LinearLayout column(){LinearLayout v=new LinearLayout(this);v.setOrientation(LinearLayout.VERTICAL);return v;}
    private TextView text(String value,float size,int color,boolean bold){
        TextView v=new TextView(this);v.setText(value);v.setTextSize(size);v.setTextColor(color);
        v.setFontFeatureSettings("kern"); if(bold)v.setTypeface(Typeface.create("sans-serif",Typeface.BOLD));
        v.setGravity(Gravity.CENTER_VERTICAL);return v;
    }
    private TextView button(String label,Runnable action) {
        TextView b=text(label,14,ink,true);b.setGravity(Gravity.CENTER);b.setMinHeight(d(48));b.setPadding(d(11),0,d(11),0);
        b.setBackground(pressable(glass(panel,24,edge),24));b.setOnClickListener(v->action.run());b.setFocusable(true);return b;
    }
    private void add(LinearLayout parent,View child,int margin){
        LinearLayout.LayoutParams p=new LinearLayout.LayoutParams(-1,-2);
        p.topMargin=d(margin);parent.addView(child,p);
    }
    private void space(LinearLayout parent){parent.addView(new View(this),new LinearLayout.LayoutParams(-1,0,1));}
    private LinearLayout horiz(){LinearLayout row=new LinearLayout(this);row.setOrientation(LinearLayout.HORIZONTAL);row.setGravity(Gravity.CENTER_VERTICAL);return row;}
    private void split(LinearLayout row,View v){LinearLayout.LayoutParams x=new LinearLayout.LayoutParams(0,-2,1);x.setMargins(d(3),0,d(3),0);row.addView(v,x);}
    /** An empty cell, as wide as split() makes a full one but with no height of its own. */
    private void gap(LinearLayout row){LinearLayout.LayoutParams x=new LinearLayout.LayoutParams(0,0,1);x.setMargins(d(3),0,d(3),0);row.addView(new View(this),x);}
    private void show(int which){
        if(search!=null){InputMethodManager m=(InputMethodManager)getSystemService(INPUT_METHOD_SERVICE);if(m!=null)m.hideSoftInputFromWindow(search.getWindowToken(),0);}
        if(which!=DRAWER)drawerQuery="";
        boolean moved=screen!=which;screen=which;draw();if(moved)arrive();
    }
    /** Slides a new screen's contents in. Android turns this off when the owner has turned animations off. */
    private void arrive(){
        float from=screen==HOME?-d(18):d(screen==DRAWER?64:28);
        for(int i=0;i<page.getChildCount();i++){
            View v=page.getChildAt(i);v.setAlpha(0);v.setTranslationY(from);
            v.animate().alpha(1).translationY(0).setDuration(220).setInterpolator(new android.view.animation.DecelerateInterpolator(1.8f)).start();
        }
    }
    @android.annotation.SuppressLint("ClickableViewAccessibility") private void springy(View v){
        // Only a visual press; the view still handles the tap itself.
        v.setOnTouchListener((w,e)->{
            int a=e.getActionMasked();
            if(a==MotionEvent.ACTION_DOWN)w.animate().scaleX(.9f).scaleY(.9f).setDuration(90).start();
            else if(a==MotionEvent.ACTION_UP||a==MotionEvent.ACTION_CANCEL)w.animate().scaleX(1).scaleY(1).setDuration(160).start();
            return false;
        });
    }
    private void draw(){
        if(screen==DRAWER&&search!=null)drawerQuery=search.getText().toString();
        light=followsLight();
        boolean picture=screen==HOME;          // white text over the wallpaper; the other screens are plain
        ink=picture?Color.WHITE:light?0xFF1D2740:0xFFF1F4FB;sub=picture?0xF2FFFFFF:light?0xFF55617A:0xFFB6C1D8;
        panel=light?0xFFFFFFFF:0xFF1C2740;edge=light?0xFFD5DBE8:0xFF33415F;accent=light?0xFFB0162F:0xFFFFB52E;
        boolean darkBars=!picture&&light;
        int bars=darkBars?View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR|View.SYSTEM_UI_FLAG_LIGHT_NAVIGATION_BAR:0;
        if(Build.VERSION.SDK_INT<35)bars|=View.SYSTEM_UI_FLAG_LAYOUT_STABLE|View.SYSTEM_UI_FLAG_LAYOUT_FULLSCREEN|View.SYSTEM_UI_FLAG_LAYOUT_HIDE_NAVIGATION;
        getWindow().getDecorView().setSystemUiVisibility(bars);
        if(Build.VERSION.SDK_INT>=30 && getWindow().getInsetsController()!=null){
            int mask=WindowInsetsController.APPEARANCE_LIGHT_STATUS_BARS|WindowInsetsController.APPEARANCE_LIGHT_NAVIGATION_BARS;
            getWindow().getInsetsController().setSystemBarsAppearance(darkBars?mask:0,mask);
        }
        getWindow().setSoftInputMode(WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE);
        page=column();page.setBackground(picture?new Scenery(scene,0):glass(light?0xFFF4F6FB:0xFF0F1626,0,0));page.setFocusableInTouchMode(true);
        page.setPadding(d(16),d(15),d(16),d(12));
        page.setOnApplyWindowInsetsListener((v,w)->{
            int left,top,right,bottom;
            if(Build.VERSION.SDK_INT>=30){android.graphics.Insets i=w.getInsets(WindowInsets.Type.systemBars()|WindowInsets.Type.displayCutout()|WindowInsets.Type.ime());left=i.left;top=i.top;right=i.right;bottom=i.bottom;}
            else{left=w.getSystemWindowInsetLeft();top=w.getSystemWindowInsetTop();right=w.getSystemWindowInsetRight();bottom=w.getSystemWindowInsetBottom();}
            v.setPadding(left+d(16),top+d(12),right+d(16),bottom+d(10));return w;
        });
        search=null;drawerGrid=null;homeScroll=null;letters=null;dragging=false;closeFolder();
        if(screen==DRAWER)drawer();else if(screen==OPTIONS)settings();else home();
        setContentView(page);page.requestApplyInsets();
    }
    private void header(String title,Runnable back){
        LinearLayout row=horiz();TextView label=text(title,25,ink,true);
        row.addView(label,new LinearLayout.LayoutParams(0,-2,1));TextView b=button("Home",back);row.addView(b,new LinearLayout.LayoutParams(d(82),-2));add(page,row,0);
    }
    private void shade(TextView v){v.setShadowLayer(d(2),0,d(1),0x99000000);}
    private void home(){
        homeScroll=new ScrollView(this);homeScroll.setFillViewport(true);homeScroll.setVerticalScrollBarEnabled(false);
        LinearLayout body=column();homeScroll.addView(body);
        page.addView(homeScroll,new LinearLayout.LayoutParams(-1,0,1));
        View.OnLongClickListener options=v->{show(OPTIONS);return true;};
        body.setOnLongClickListener(options);

        TextClock time=new TextClock(this);time.setTextSize(64);time.setTextColor(ink);time.setIncludeFontPadding(false);
        time.setFormat12Hour("h:mm");time.setTypeface(Typeface.create("sans-serif-light",Typeface.NORMAL));shade(time);
        LinearLayout clock=column();clock.setPadding(d(6),d(18),d(6),d(12));add(clock,time,0);
        TextClock date=new TextClock(this);date.setFormat12Hour("EEEE, d MMMM");date.setFormat24Hour("EEEE, d MMMM");
        date.setTextSize(18);date.setTextColor(sub);date.setTypeface(Typeface.create("sans-serif-medium",Typeface.NORMAL));shade(date);add(clock,date,4);
        clock.setOnClickListener(v->openKind("clock"));clock.setOnLongClickListener(options);
        add(body,clock,0);
        space(body);

        if(refreshFailed){
            TextView failed=text(loaded?"Couldn't refresh apps. Showing the last known list.":"Couldn't load apps.",14,sub,false);shade(failed);add(body,failed,15);
            // These sit on the wallpaper, so they need the plain screens' text colour.
            int keep=ink;ink=light?0xFF1D2740:0xFFF1F4FB;
            add(body,button("Retry app refresh",()->refresh()),4);
            add(body,button("Open Android Home settings",()->homeSettings(false)),4);
            ink=keep;
        }else if(!loaded){TextView wait=text("Loading apps…",14,sub,false);shade(wait);add(body,wait,15);}
        if(loaded&&apps.isEmpty()){TextView none=text("No launchable apps found in this profile.",14,sub,false);shade(none);add(body,none,15);}
        add(body,homeGrid(saved("home")),8);

        List<Item> pinned=pick(pins());
        if(!pinned.isEmpty()){LinearLayout dock=horiz();for(Item a:pinned)split(dock,tile(a,true));add(page,dock,10);}
        else if(loaded){TextView hint=text("Hold an app in All apps to add it here",14,sub,false);hint.setGravity(Gravity.CENTER);shade(hint);add(page,hint,10);}

        LinearLayout bar=horiz();bar.setPadding(d(6),0,d(4),0);bar.setMinimumHeight(d(52));
        bar.setBackground(pressable(glass(light?0xF2FFFFFF:0xF21C2740,26,0),26));
        int barInk=light?0xFF33415F:0xFFE4E9F2;
        ImageView glassIcon=new ImageView(this);glassIcon.setImageResource(R.drawable.ic_search);glassIcon.setColorFilter(barInk);glassIcon.setScaleType(ImageView.ScaleType.CENTER);
        bar.addView(glassIcon,new LinearLayout.LayoutParams(d(44),d(48)));
        TextView label=text("Search apps",16,barInk,false);bar.addView(label,new LinearLayout.LayoutParams(0,d(48),1));
        ImageView tune=new ImageView(this);tune.setImageResource(R.drawable.ic_tune);tune.setColorFilter(barInk);tune.setScaleType(ImageView.ScaleType.CENTER);
        tune.setContentDescription("Glass Home settings");tune.setOnClickListener(v->show(OPTIONS));tune.setFocusable(true);
        bar.addView(tune,new LinearLayout.LayoutParams(d(48),d(48)));
        bar.setContentDescription("Search apps");bar.setFocusable(true);bar.setOnClickListener(v->{openKeyboard=true;show(DRAWER);});
        add(page,bar,14);
    }
    private List<Item> pick(List<String> ids){
        List<Item> out=new ArrayList<>();
        for(String id:ids)for(Item a:apps)if(a.id.equals(id)){out.add(a);break;}
        return out;
    }
    private String kind(Item a){return kinds.get(a.cn.getPackageName());}
    private void openKind(String kind){for(Item a:apps)if(kind.equals(kind(a))){launch(a);return;}}
    /** The first time apps load, fill the home screen with the phone's own apps. Later it is up to the owner. */
    private void firstLayout(){
        if(prefs.getBoolean("arranged",false)||apps.isEmpty())return;
        SharedPreferences.Editor e=prefs.edit().putBoolean("arranged",true);
        if(pins().isEmpty())e.putString("pins",String.join("\n",first(IconSet.FIRST_DOCK)));
        if(saved("home").isEmpty())e.putString("home",String.join("\n",first(IconSet.FIRST_HOME)));
        e.apply();
    }
    private List<String> first(String[] wanted){
        List<String> out=new ArrayList<>();
        for(String k:wanted)for(Item a:apps)if(k.equals(kind(a))){out.add(a.id);break;}
        return out;
    }
    private Item find(String id){for(Item a:apps)if(a.id.equals(id))return a;return null;}
    private LinearLayout homeGrid(List<String> entries){
        List<View> tiles=new ArrayList<>();
        for(String e:entries){
            View v;
            if(Model.isFolder(e)){if(pick(Model.folderApps(e)).isEmpty())continue;v=folderTile(e);}
            else{Item a=find(e);if(a==null)continue;v=tile(a,false);v.setOnLongClickListener(w->lift(w,a));}
            v.setOnDragListener((w,event)->over(w,event,e));tiles.add(v);
        }
        return rows(tiles);
    }
    private LinearLayout rows(List<View> tiles){
        LinearLayout grid=column();int cols=Model.cols(layout);
        for(int i=0;i<tiles.size();i+=cols){
            LinearLayout row=horiz();row.setGravity(Gravity.TOP);
            for(int c=0;c<cols;c++){if(i+c<tiles.size())split(row,tiles.get(i+c));else gap(row);}
            add(grid,row,2);
        }
        return grid;
    }

    // ---- folders: hold an app on Home, then drop it on another app or folder ----
    private static final class Drag{final Item item;final View from;boolean left,used;Drag(Item i,View v){item=i;from=v;}}
    private boolean lift(View v,Item a){
        Drag drag=new Drag(a,v);
        boolean started=v.startDragAndDrop(ClipData.newPlainText("app",a.title),new View.DragShadowBuilder(v),drag,0);
        if(started){dragging=true;v.setAlpha(.35f);}else menu(a);      // TalkBack and keyboards cannot drag, so they get the menu
        return true;
    }
    private boolean over(View v,DragEvent e,String entry){
        if(!(e.getLocalState() instanceof Drag))return false;
        Drag drag=(Drag)e.getLocalState();
        switch(e.getAction()){
            case DragEvent.ACTION_DRAG_ENTERED:
                if(v!=drag.from)v.animate().scaleX(1.14f).scaleY(1.14f).setDuration(120).start();
                return true;
            case DragEvent.ACTION_DRAG_EXITED:
                if(v==drag.from)drag.left=true;else v.animate().scaleX(1).scaleY(1).setDuration(120).start();
                return true;
            case DragEvent.ACTION_DROP:
                drag.used=true;
                if(v==drag.from){if(!drag.left)ui.post(()->menu(drag.item));}
                else{save("home",Model.drop(saved("home"),drag.item.id,entry));ui.post(()->{if(!isDestroyed()&&screen==HOME)draw();});}
                return true;
            case DragEvent.ACTION_DRAG_ENDED:
                v.setScaleX(1);v.setScaleY(1);
                if(v==drag.from){dragging=false;settle();}
                if(v==drag.from){v.setAlpha(1);if(!drag.used&&!drag.left)ui.post(()->menu(drag.item));}
                return true;
            default:return true;
        }
    }
    private View folderTile(String entry){
        String name=Model.folderName(entry);List<Item> inside=pick(Model.folderApps(entry));
        LinearLayout b=column();b.setGravity(Gravity.CENTER_HORIZONTAL);b.setPadding(0,d(5),0,d(5));b.setMinimumHeight(d(80));
        int size=d(52),small=d(17),gap=d(2);
        LinearLayout disc=column();disc.setGravity(Gravity.CENTER);disc.setBackground(glass(light?0xB3FFFFFF:0xB31C2740,26,0));
        for(int r=0;r<2;r++){
            LinearLayout row=horiz();
            for(int c=0;c<2;c++){
                int n=r*2+c;LinearLayout.LayoutParams p=new LinearLayout.LayoutParams(small,small);p.setMargins(gap/2,gap/2,gap/2,gap/2);
                row.addView(n<inside.size()?icon(inside.get(n),small):new View(this),p);
            }
            disc.addView(row,new LinearLayout.LayoutParams(-2,-2));
        }
        disc.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO_HIDE_DESCENDANTS);
        b.addView(disc,new LinearLayout.LayoutParams(size,size));
        TextView label=text(name,12,ink,false);label.setMaxLines(1);label.setEllipsize(TextUtils.TruncateAt.END);label.setGravity(Gravity.CENTER);shade(label);add(b,label,5);
        b.setBackground(new RippleDrawable(ColorStateList.valueOf(0x33FFFFFF),null,glass(Color.WHITE,18,0)));
        b.setContentDescription(name+" folder, "+inside.size()+" apps");b.setFocusable(true);
        b.setOnClickListener(v->showFolder(entry));b.setOnLongClickListener(v->{showFolder(entry);return true;});springy(b);
        return b;
    }
    private void closeFolder(){if(openFolder!=null){Dialog old=openFolder;openFolder=null;old.dismiss();}}
    private void showFolder(String entry){
        closeFolder();
        Dialog box=new Dialog(this);box.requestWindowFeature(Window.FEATURE_NO_TITLE);
        int keepInk=ink;ink=light?0xFF1D2740:0xFFF1F4FB;plain=true;
        LinearLayout body=column();body.setPadding(d(18),d(16),d(18),d(18));body.setBackground(glass(light?0xFFF4F6FB:0xFF18223A,28,0));
        EditText name=new EditText(this);name.setText(Model.folderName(entry));name.setTextColor(ink);name.setTextSize(20);name.setSingleLine(true);
        name.setContentDescription("Folder name");name.setBackground(null);name.setPadding(d(4),0,d(4),0);name.setMinHeight(d(48));
        name.setInputType(android.text.InputType.TYPE_CLASS_TEXT|android.text.InputType.TYPE_TEXT_FLAG_CAP_SENTENCES);name.setImeOptions(EditorInfo.IME_ACTION_DONE);
        name.setFilters(new InputFilter[]{new InputFilter.LengthFilter(30)});add(body,name,0);
        List<View> tiles=new ArrayList<>();
        for(Item a:pick(Model.folderApps(entry))){
            View v=tile(a,false);v.setOnClickListener(w->{box.dismiss();launch(a);});
            v.setOnLongClickListener(w->{box.dismiss();menu(a);return true;});tiles.add(v);
        }
        ScrollView scroll=new ScrollView(this);scroll.addView(rows(tiles));body.addView(scroll,new LinearLayout.LayoutParams(-1,-2));
        ink=keepInk;plain=false;
        LinearLayout holder=column();holder.setPadding(d(16),0,d(16),0);holder.addView(body,new LinearLayout.LayoutParams(-1,-2));
        box.setContentView(holder);box.setCanceledOnTouchOutside(true);holder.setOnClickListener(v->box.dismiss());body.setClickable(true);
        box.setOnDismissListener(x->{
            if(openFolder==box)openFolder=null;
            settle();
            String now=name.getText().toString();List<String> home=saved("home");int at=home.indexOf(entry);
            if(at<0||now.trim().equals(Model.folderName(entry)))return;
            home.set(at,Model.folder(now,Model.folderApps(entry)));save("home",home);
            if(!isDestroyed()&&screen==HOME)ui.post(()->{if(!isDestroyed()&&screen==HOME)draw();});
        });
        Window w=box.getWindow();
        if(w!=null){w.setBackgroundDrawable(new android.graphics.drawable.ColorDrawable(Color.TRANSPARENT));w.setSoftInputMode(WindowManager.LayoutParams.SOFT_INPUT_STATE_ALWAYS_HIDDEN);}
        openFolder=box;box.show();
        if(w!=null)w.setLayout(-1,-2);
        body.setFocusableInTouchMode(true);body.requestFocus();
    }
    private View icon(Item a,int size){
        String kind=ownIcons?kind(a):null;int own=kind==null?0:IconSet.drawable(kind);
        FrameLayout frame=new FrameLayout(this);
        ImageView img=new ImageView(this);img.setScaleType(ImageView.ScaleType.FIT_CENTER);
        if(own!=0)img.setImageResource(own);
        else{
            Bitmap cut=rounds.get(a.id);
            if(cut==null)try{cut=IconSet.round(a.ri.loadIcon(getPackageManager()),size);rounds.put(a.id,cut);}catch(RuntimeException ignored){}
            if(cut!=null)img.setImageBitmap(cut);else img.setImageResource(R.drawable.glass_icon);
        }
        frame.addView(img,new FrameLayout.LayoutParams(size,size));
        if("calendar".equals(kind)){
            TextClock day=new TextClock(this);day.setFormat12Hour("d");day.setFormat24Hour("d");
            day.setTextSize(android.util.TypedValue.COMPLEX_UNIT_PX,size*.42f);day.setTextColor(0xFF1D2740);
            day.setTypeface(Typeface.create("sans-serif-medium",Typeface.NORMAL));day.setIncludeFontPadding(false);day.setGravity(Gravity.CENTER);
            FrameLayout.LayoutParams p=new FrameLayout.LayoutParams(size,Math.round(size*.62f));p.topMargin=Math.round(size*.32f);frame.addView(day,p);
        }
        frame.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO_HIDE_DESCENDANTS);
        return frame;
    }
    private View tile(Item a,boolean dock) {
        LinearLayout b=column(); b.setGravity(Gravity.CENTER_HORIZONTAL); b.setPadding(0,d(5),0,d(5));b.setMinimumHeight(d(dock?62:80));
        int size=d(52);b.addView(icon(a,size),new LinearLayout.LayoutParams(size,size));
        if(!dock){ TextView name=text(a.title,12,ink,false);name.setMaxLines(1);name.setEllipsize(TextUtils.TruncateAt.END);name.setGravity(Gravity.CENTER);if(screen==HOME&&!plain)shade(name);add(b,name,5); }
        b.setBackground(new RippleDrawable(ColorStateList.valueOf((screen==HOME&&!plain)||!light?0x33FFFFFF:0x22102342),null,glass(Color.WHITE,18,0)));
        b.setContentDescription(a.title);b.setFocusable(true);b.setOnClickListener(v->launch(a));
        b.setOnLongClickListener(v->{menu(a);return true;});springy(b);
        return b;
    }
    private void menu(Item a){
        if(isFinishing()||isDestroyed())return;
        new AlertDialog.Builder(this).setTitle(a.title).setItems(new String[]{
            Model.onHome(saved("home"),a.id)?"Remove from Home":"Add to Home",
            pins().contains(a.id)?"Remove from dock":"Pin to dock","App info"},(q,w)->{
                if(w==0)toggleHome(a);else if(w==1)toggle(a,"pins",Model.MAX_DOCK,"Dock");else info(a);
            }).show();
    }
    private void toggleHome(Item a){
        List<String> home=saved("home");boolean there=Model.onHome(home,a.id);
        if(!there&&home.size()>=Model.MAX_HOME){Toast.makeText(this,"Home is full. Remove an app or make a folder first.",Toast.LENGTH_SHORT).show();return;}
        if(there)home=Model.takeOff(home,a.id);else home.add(a.id);
        save("home",home);Toast.makeText(this,(there?"Removed from ":"Added to ")+"Home",Toast.LENGTH_SHORT).show();
        if(screen==HOME)draw();
    }
    private void info(Item a){
        try{startActivity(new Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS,android.net.Uri.fromParts("package",a.cn.getPackageName(),null)));}
        catch(ActivityNotFoundException|SecurityException ignored){Toast.makeText(this,"App info is not available",Toast.LENGTH_SHORT).show();}
    }
    private void launch(Item a){
        try{
             Intent i=new Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER).setComponent(a.cn);
             i.setFlags(Intent.FLAG_ACTIVITY_NEW_TASK|Intent.FLAG_ACTIVITY_RESET_TASK_IF_NEEDED);startActivity(i);
        }catch(ActivityNotFoundException|SecurityException ex){Toast.makeText(this,"App is no longer available",Toast.LENGTH_SHORT).show();refresh();}
    }
    private List<String> pins(){return saved("pins");}
    private List<String> saved(String key){
        String all=prefs.getString(key,"");if(all.isEmpty())return new ArrayList<>();return new ArrayList<>(Arrays.asList(all.split("\n")));
    }
    private void save(String key,List<String> ids){prefs.edit().putString(key,String.join("\n",ids)).apply();}
    private void toggle(Item item,String key,int max,String place){
        List<String> old=saved(key);
        if(loaded&&!refreshFailed){Set<String> available=new HashSet<>();for(Item a:apps)available.add(a.id);old=Model.prune(old,available,max);}
        if(old.size()>=max&&!old.contains(item.id)){Toast.makeText(this,place+" is full. Remove an app first.",Toast.LENGTH_SHORT).show();return;}
        List<String> next=Model.toggle(old,item.id,max);save(key,next);
        Toast.makeText(this,(next.contains(item.id)?"Added to ":"Removed from ")+place,Toast.LENGTH_SHORT).show();
        if(screen==HOME)draw();
    }
    private void drawer(){
        header("All apps",()->show(HOME));result=text("",13,sub,true);add(page,result,8);
        drawerGrid=new GridView(this);drawerGrid.setNumColumns(Model.cols(layout));drawerGrid.setVerticalSpacing(d(2));drawerGrid.setHorizontalSpacing(d(3));
        drawerGrid.setClipToPadding(false); drawerGrid.setPadding(0,d(8),0,0);
        drawerAdapter=new DrawerAdapter();drawerGrid.setAdapter(drawerAdapter);
        drawerGrid.setVerticalScrollBarEnabled(false);
        letters=new AlphabetBar(this,sub,accent,android.util.TypedValue.applyDimension(android.util.TypedValue.COMPLEX_UNIT_SP,11,getResources().getDisplayMetrics()),n->{if(drawerGrid!=null&&n<letterStarts.size())drawerGrid.setSelection(letterStarts.get(n));});
        LinearLayout list=horiz();list.addView(drawerGrid,new LinearLayout.LayoutParams(0,-1,1));list.addView(letters,new LinearLayout.LayoutParams(d(26),-1));
        page.addView(list,new LinearLayout.LayoutParams(-1,0,1));
        search=new EditText(this); search.setTextColor(ink);search.setHintTextColor(sub);search.setHint("Search installed apps");
        search.setContentDescription("Search installed apps");search.setSingleLine(true);search.setTextSize(16);
        search.setText(drawerQuery);search.setSelection(search.length());
        search.setImeOptions(EditorInfo.IME_ACTION_SEARCH);search.setInputType(android.text.InputType.TYPE_CLASS_TEXT);search.setPadding(d(17),0,d(14),0);
        search.setMinHeight(d(53));search.setBackground(glass(panel,25,edge));add(page,search,8);
        search.addTextChangedListener(new TextWatcher(){
           public void beforeTextChanged(CharSequence s,int start,int count,int after){}
           public void onTextChanged(CharSequence s,int start,int before,int count){drawerQuery=s.toString();renderDrawer();}
           public void afterTextChanged(Editable s){}
        }); renderDrawer();
        if(openKeyboard){
            openKeyboard=false;EditText field=search;field.requestFocus();
            field.postDelayed(()->{
                if(isDestroyed()||screen!=DRAWER||search!=field)return;
                InputMethodManager m=(InputMethodManager)getSystemService(INPUT_METHOD_SERVICE);if(m!=null)m.showSoftInput(field,InputMethodManager.SHOW_IMPLICIT);
            },120);
        }else page.requestFocus();
    }
    private void renderDrawer(){
        if(search==null||drawerAdapter==null)return;
        String[] words=Model.fold(search.getText().toString()).split("\\s+");
        List<Item> shown=new ArrayList<>();for(Item a:apps)if(Model.matchesKey(words,a.key))shown.add(a);
        result.setText(refreshFailed?(loaded?"Couldn't refresh · showing last known apps":"Couldn't load apps · return Home to retry"):
                !loaded?"Loading apps…":shown.isEmpty()?"No apps match your search.":shown.size()+(shown.size()==1?" app":" apps"));
        List<String> names=new ArrayList<>();letterStarts=new ArrayList<>();
        if(search.length()==0)for(int i=0;i<shown.size();i++){String l=Model.letter(shown.get(i).title);if(!names.contains(l)){names.add(l);letterStarts.add(i);}}
        if(letters!=null)letters.setLetters(names);
        drawerAdapter.items=shown;drawerAdapter.notifyDataSetChanged();drawerGrid.setSelection(0);
    }
    private final class DrawerAdapter extends BaseAdapter {
        List<Item> items=new ArrayList<>();
        @Override public int getCount(){return items.size();}
        @Override public Item getItem(int position){return items.get(position);}
        @Override public long getItemId(int position){return position;}
        @Override public View getView(int position,View old,ViewGroup parent){
            Item entry=getItem(position);
            if(old!=null&&old.getTag()==entry)return old;
            View row=tile(entry,false);row.setTag(entry);return row;
        }
    }
    private boolean defaultHome(){
        if(Build.VERSION.SDK_INT>=29){RoleManager r=getSystemService(RoleManager.class);if(r!=null&&r.isRoleAvailable(RoleManager.ROLE_HOME))return r.isRoleHeld(RoleManager.ROLE_HOME);}
        ResolveInfo resolved=getPackageManager().resolveActivity(new Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME),PackageManager.MATCH_DEFAULT_ONLY);
        return resolved!=null&&resolved.activityInfo!=null&&getPackageName().equals(resolved.activityInfo.packageName);
    }
    private void homeSettings(boolean ask){
        if(ask&&Build.VERSION.SDK_INT>=29&&!defaultHome()){
           RoleManager r=getSystemService(RoleManager.class);
           if(r!=null&&r.isRoleAvailable(RoleManager.ROLE_HOME)){try{startActivityForResult(r.createRequestRoleIntent(RoleManager.ROLE_HOME),REQ_HOME);return;}catch(ActivityNotFoundException|SecurityException ignored){}}
        }
        for(String action:new String[]{Settings.ACTION_HOME_SETTINGS,Settings.ACTION_MANAGE_DEFAULT_APPS_SETTINGS,Settings.ACTION_SETTINGS}){
            try{startActivity(new Intent(action));return;}catch(ActivityNotFoundException|SecurityException ignored){}
        }
        Toast.makeText(this,"Open Android Settings and choose Default apps → Home app.",Toast.LENGTH_LONG).show();
    }
    private void settings(){
        header("Glass Home settings",()->show(HOME));
        ScrollView scroll=new ScrollView(this);LinearLayout c=column();scroll.addView(c);
        page.addView(scroll,new LinearLayout.LayoutParams(-1,0,1));
        add(c,text("Appearance",18,ink,true),13);
        final String[] names={"System","Light","Dark"};LinearLayout themes=horiz();for(int i=0;i<3;i++){final int n=i;TextView b=button(names[i]+(tone==i?" ✓":""),()->{tone=n;prefs.edit().putInt("tone",n).apply();draw();});split(themes,b);}add(c,themes,6);
        add(c,text("Wallpaper",18,ink,true),18);
        for(int i=0;i<Scenes.NAMES.length;i+=2){
            LinearLayout row=horiz();
            for(int k=i;k<i+2;k++){
                if(k>=Scenes.NAMES.length){gap(row);continue;}
                final int n=k;TextView w=text(Scenes.NAMES[k]+(scene==k?" ✓":""),15,Color.WHITE,true);
                w.setGravity(Gravity.BOTTOM|Gravity.START);w.setPadding(d(14),0,d(10),d(10));w.setMinHeight(d(112));shade(w);
                w.setBackground(pressable(new Scenery(k,d(18)),18));w.setFocusable(true);
                w.setContentDescription(Scenes.NAMES[k]+" wallpaper"+(scene==k?", selected":""));
                w.setOnClickListener(v->{scene=n;prefs.edit().putInt("scene",n).apply();draw();});split(row,w);
            }
            add(c,row,6);
        }
        add(c,text("App icons",18,ink,true),18);
        LinearLayout icons=horiz();
        split(icons,button("Glass Home"+(ownIcons?" ✓":""),()->{ownIcons=true;prefs.edit().putBoolean("ownIcons",true).apply();draw();}));
        split(icons,button("Original"+(ownIcons?"":" ✓"),()->{ownIcons=false;prefs.edit().putBoolean("ownIcons",false).apply();draw();}));add(c,icons,6);
        add(c,text("Glass Home icons are used for your phone's own apps, such as Phone and Camera. Other apps keep their own icon.",14,sub,false),6);
        add(c,text("Apps in each row",18,ink,true),18);
        LinearLayout layouts=horiz();for(int i=0;i<2;i++){final int n=i;split(layouts,button((n==0?"4":"5")+(Model.cols(layout)==(n==0?4:5)?" ✓":""),()->{layout=n;prefs.edit().putInt("layout",n).apply();draw();}));}add(c,layouts,6);
        add(c,text("Default launcher",18,ink,true),18);
        add(c,text(defaultHome()?"Glass Home is your current Home app.":"Try Glass Home without changing your Home app.",14,sub,false),6);
        if(!defaultHome())add(c,button("Set Glass Home as Home",()->homeSettings(true)),7);
        add(c,button("Switch Home app in Android Settings",()->homeSettings(false)),8);
        add(c,text("To go back on Samsung, choose One UI Home in Default apps → Home app. Glass Home cannot change system Quick Settings, lock screen, Always-On Display or biometrics.",14,sub,false),8);
        add(c,text("Independent preview · No ads, accounts or internet access",13,accent,true),14);
    }
}
