package np.com.santoshkumaradhikari.glasshome;

import android.animation.*;
import android.app.*;
import android.app.role.RoleManager;
import android.content.*;
import android.content.pm.*;
import android.content.res.ColorStateList;
import android.content.res.Configuration;
import android.graphics.*;
import android.graphics.drawable.*;
import android.net.Uri;
import android.os.*;
import android.provider.Settings;
import android.text.*;
import android.util.LruCache;
import android.util.TypedValue;
import android.view.*;
import android.view.animation.DecelerateInterpolator;
import android.view.inputmethod.*;
import android.widget.*;
import java.lang.ref.WeakReference;
import java.util.*;
import java.util.concurrent.*;
import java.util.function.Consumer;

/** Home's pages, All apps and the widget page. All three stay built, so moving between them only slides views. */
public final class HomeActivity extends Activity {
    static final int HOME=0,DRAWER=1,OPTIONS=2,SIDE=3;
    private static final int REQ_HOME=401,REQ_SAVE=405,REQ_LOAD=406,REQ_UNLOCK=407,REQ_SYNC_NEW=409,REQ_SYNC_OPEN=410;
    static final int PACK=3,CLEAN=0,CARDS=1,FOCUS=2,OWN_WALLPAPER=-1;
    static final String[] STYLES={"Clean","Cards","Focus"},LOOKS={"Colourful","Theme colour","Original","Icon pack"},SIZES={"Small","Medium","Large","Extra large"},
        DRAWERS={"Pages","Grid","List","Compact","Categories","A to Z"},PULLS={"Notifications","Search","Nothing","Quick settings"},
        TWICE={"Nothing","Lock screen","Search","All apps","Home settings"},SORTS={"Name","Most used","Newest"},NAME_SIZES={"Small","Medium","Large"},PACES={"Relaxed","Normal","Fast"};
    static final int PAGES=0,GRID=1,LIST=2,COMPACT=3,GROUPS=4,LETTERS=5;
    static final int[] SIZE_DP={46,52,60,68};
    private static final int[] NAME_SP={11,12,14};private static final float[] PACE={1.45f,1,.62f};
    private final ExecutorService worker=Executors.newSingleThreadExecutor();
    private final Handler ui=new Handler(Looper.getMainLooper());
    SharedPreferences prefs,edits;

    private FrameLayout root;
    private LinearLayout homePane,drawerPane,optionsPane;private Bleed sidePane;
    private ScrollView optionsScroll;
    private AbsListView drawerGrid;
    private LinearLayout suggested,dots;
    private Pager pager;
    private FrameLayout pagesBox;
    private View pagedGrid;
    private HorizontalScrollView dotStrip;
    private boolean drawerScroll;
    private String pagesShown="";
    Board board;Live live;Sync sync;
    private Options options;
    /** Which kind of first page, from Modes. */
    int mode;private Modes modes;
    private volatile IconPack pack;
    private volatile String packLoaded="";
    String packName="";
    private DrawerAdapter drawerAdapter;
    private EditText search;
    private TextView result;
    private AlphabetBar letters;
    private List<Integer> letterStarts=new ArrayList<>();
    private Panel panel;

    List<Item> apps=new ArrayList<>();
    private Map<String,Item> byId=new HashMap<>();
    private Map<String,String> kinds=new HashMap<>();
    private String shownApps="",drawerQuery="";
    private boolean loaded,refreshFailed,packagesChanged,touching,redrawLater;
    private final Set<String> removed=new HashSet<>(),added=new HashSet<>();
    private int screen=HOME,generation;

    // choices
    int layout,tone,scene,theme,style,look,shape,iconSize,drawerStyle,pull,grid,effect,pace,twice,nameSize,sort;
    boolean names,suggest,locked,autoAdd,notes,bar;
    // colours in use while building a screen
    private boolean light,onPicture;
    private int ink,sub,panelFill,edge,accent,surface;
    int colour;

    private final LruCache<String,Bitmap> icons=new LruCache<String,Bitmap>(Math.max(4*1024,Math.min(16*1024,(int)(Runtime.getRuntime().maxMemory()/1024/12)))){
        @Override protected int sizeOf(String key,Bitmap b){return Math.max(1,(b.getAllocationByteCount()+1023)/1024);}
    };
    private final BroadcastReceiver packages=new BroadcastReceiver(){
        @Override public void onReceive(Context context,Intent intent){
            boolean again=intent.getBooleanExtra(Intent.EXTRA_REPLACING,false);Uri at=intent.getData();String pkg=at==null?null:at.getSchemeSpecificPart();
            if(Intent.ACTION_PACKAGE_REMOVED.equals(intent.getAction())){if(again)return;if(pkg!=null)removed.add(pkg);}
            else if(Intent.ACTION_PACKAGE_ADDED.equals(intent.getAction())&&pkg!=null){removed.remove(pkg);if(!again)added.add(pkg);}
            packagesChanged=true;refresh();
        }
    };
    static final class Item{
        final ComponentName cn;final String id,title,key;final ResolveInfo ri;final String link;long installed;
        Item(ResolveInfo r,String t){ri=r;title=t;link=null;cn=new ComponentName(r.activityInfo.packageName,r.activityInfo.name);id=cn.flattenToString();key=Model.fold(t+" "+cn.getPackageName());}
        /** A shortcut another app put on Home, such as a website. */
        Item(String what,String[] parts){ri=null;title=parts[2];link=parts[1];cn=new ComponentName(parts[0],"shortcut");id=what;key=Model.fold(title);}
        boolean system(){return ri==null||(ri.activityInfo.applicationInfo.flags&ApplicationInfo.FLAG_SYSTEM)!=0;}
    }
    int d(float v){return (int)(v*getResources().getDisplayMetrics().density+.5f);}
    private int choice(String key,int fallback,int count){return Math.max(0,Math.min(count-1,prefs.getInt(key,fallback)));}
    void readChoices(){
        layout=choice("layout",0,3);tone=choice("tone",0,3);theme=choice("theme",0,Tones.NAMES.length);
        scene=Math.max(OWN_WALLPAPER,Math.min(Scenes.NAMES.length-1,prefs.getInt("scene",Tones.SCENE[theme])));
        style=choice("style",CLEAN,STYLES.length);shape=choice("shape",0,IconSet.SHAPES.length);iconSize=choice("size",1,SIZES.length);
        look=choice("look",prefs.getBoolean("ownIcons",true)?IconSet.COLOURFUL:IconSet.ORIGINAL,LOOKS.length);
        mode=choice("mode",Modes.CLASSIC,Modes.NAMES.length);Tones.COLOURS[Tones.OWN]=prefs.getInt("ownColour",0xFF5B6CB0)|0xFF000000;
        names=prefs.getBoolean("names",true);nameSize=choice("nameSize",1,NAME_SP.length);drawerStyle=mode==Modes.TEXT?LIST:choice("allApps",PAGES,DRAWERS.length);sort=choice("sort",0,SORTS.length);
        pull=choice("pull",0,PULLS.length);twice=choice("twice",0,TWICE.length);suggest=prefs.getBoolean("suggest",true);packName=prefs.getString("pack","");
        grid=choice("grid",1,Model.GRIDS.length);effect=choice("effect",0,Pager.EFFECTS.length);pace=choice("pace",1,PACES.length);
        locked=prefs.getBoolean("locked",false);autoAdd=prefs.getBoolean("autoAdd",false);notes=prefs.getBoolean("dots",true);bar=prefs.getBoolean("bar",true);
        int[] g=Model.grid(grid);desk=Desk.read(prefs.getString("desk",""),g[0],Math.max(3,Math.min(g[1],prefs.getInt("rows",g[1]))));
    }

    // ---------------------------------------------------------------- life cycle
    @Override public void onCreate(Bundle s){
        super.onCreate(s);
        prefs=getSharedPreferences("glass",MODE_PRIVATE);edits=getSharedPreferences("edits",MODE_PRIVATE);readChoices();
        board=new Board(this);live=new Live(this);sync=new Sync(this);board.offerLive();options=new Options(this);modes=new Modes(this);worker.execute(board::read);
        if(s!=null){screen=Math.max(HOME,Math.min(SIDE,s.getInt("screen",HOME)));drawerQuery=s.getString("query","");homeAt=s.getInt("page",0);options.section=s.getInt("section",-1);}
        IntentFilter filter=new IntentFilter();
        filter.addAction(Intent.ACTION_PACKAGE_ADDED);filter.addAction(Intent.ACTION_PACKAGE_REMOVED);filter.addAction(Intent.ACTION_PACKAGE_CHANGED);
        filter.addDataScheme("package");
        if(Build.VERSION.SDK_INT>=33)registerReceiver(packages,filter,Context.RECEIVER_NOT_EXPORTED);else registerReceiver(packages,filter);
        Dots.changed=this::paintNotes;
        build();
    }
    @Override protected void onStart(){super.onStart();board.start();}
    @Override protected void onStop(){letGo(false);board.stop();sync.soon();super.onStop();}
    @Override public void onRequestPermissionsResult(int request,String[] which,int[] given){
        super.onRequestPermissionsResult(request,which,given);if(request==LiveCards.REQ_CALENDAR){board.cards.readEvents();homeChanged();}
    }
    void syncDone(){if(screen==OPTIONS)buildOptions();}
    void askSync(boolean fresh){
        Intent i=new Intent(fresh?Intent.ACTION_CREATE_DOCUMENT:Intent.ACTION_OPEN_DOCUMENT).addCategory(Intent.CATEGORY_OPENABLE).setType(fresh?"application/json":"*/*").addFlags(Intent.FLAG_GRANT_PERSISTABLE_URI_PERMISSION|Intent.FLAG_GRANT_READ_URI_PERMISSION|Intent.FLAG_GRANT_WRITE_URI_PERMISSION);
        if(fresh)i.putExtra(Intent.EXTRA_TITLE,"glass-home-sync.json");
        try{startActivityForResult(i,fresh?REQ_SYNC_NEW:REQ_SYNC_OPEN);}catch(ActivityNotFoundException|SecurityException e){say("This phone has no file picker");}
    }
    @Override protected void onActivityResult(int request,int code,Intent data){
        super.onActivityResult(request,code,data);
        if(request==REQ_SAVE||request==REQ_LOAD){if(code==RESULT_OK&&data!=null&&data.getData()!=null){if(request==REQ_SAVE)saveTo(data.getData());else loadFrom(data.getData());}}
        else if(request==REQ_SYNC_NEW||request==REQ_SYNC_OPEN){if(code==RESULT_OK&&data!=null&&data.getData()!=null)sync.start(data.getData());}
        else if(request==REQ_UNLOCK){Runnable go=unlocked;unlocked=null;if(code==RESULT_OK&&go!=null)go.run();}
        else board.result(request,code);
    }
    /** Widgets were added, moved or removed, or the day changed. */
    void boardsChanged(){homeChanged();}
    @Override protected void onResume(){
        super.onResume();if(screen==OPTIONS)buildOptions();
        if(usedChanged){
            usedChanged=false;
            // Leave the returning app's system transition alone. The usage
            // list affects suggestions/sort, not the contents of Home.
            ui.removeCallbacks(refreshUsage);ui.postDelayed(refreshUsage,400);
        }
        arrivals();paintNotes();refresh();live.tick();board.cards.paint();board.cards.readEvents();sync.soon();
    }
    @Override protected void onSaveInstanceState(Bundle out){super.onSaveInstanceState(out);out.putInt("screen",screen);out.putInt("page",homeAt);out.putInt("section",options.section);out.putString("query",search==null?drawerQuery:search.getText().toString());}
    @Override public void onTrimMemory(int level){
        super.onTrimMemory(level);
        if(level>=android.content.ComponentCallbacks2.TRIM_MEMORY_RUNNING_LOW){
            icons.evictAll();Scenery.trimWallpaper();if(board!=null)board.trimPreviews();
        }
    }
    @Override public void onLowMemory(){
        super.onLowMemory();icons.evictAll();Scenery.trimWallpaper();if(board!=null)board.trimPreviews();
    }
    @Override protected void onDestroy(){generation++;Dots.changed=null;live.end();if(slide!=null)slide.cancel();worker.shutdownNow();ui.removeCallbacksAndMessages(null);icons.evictAll();Scenery.trimWallpaper();board.trimPreviews();unregisterReceiver(packages);super.onDestroy();}
    @Override protected void onNewIntent(Intent i){
        super.onNewIntent(i);setIntent(i);
        if(!i.hasCategory(Intent.CATEGORY_HOME))return;
        letGo(false);closePanel();
        if(screen!=HOME)show(HOME);else if(homePager!=null){if(homeAt==0)modes.top();homePager.go(0,true);}
    }
    @SuppressWarnings("deprecation") @Override public void onBackPressed(){
        if(panel!=null){closePanel();return;}
        if(screen==OPTIONS&&options.section>=0){section(-1);return;}
        if(screen!=HOME){show(HOME);return;}
        if(homeAt>0&&homePager!=null){homePager.go(0,true);return;}
        if(mode!=Modes.CLASSIC&&modes.top())return;
        // A normal preview is not the system launcher: Back must leave it.
        // The assigned HOME activity remains on its Home surface instead.
        if(!defaultHome())finish();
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
        super.onConfigurationChanged(c);build();
        if(!focused||search==null||screen!=DRAWER)return;
        EditText field=search;
        field.requestFocus();
        if(selStart>=0&&selEnd>=0)field.setSelection(Math.min(selStart,field.length()),Math.min(selEnd,field.length()));
        if(hadKeyboard)typeIn(field);
    }
    private void typeIn(EditText field){
        field.requestFocus();
        field.postDelayed(()->{
            if(isDestroyed()||screen!=DRAWER||search!=field)return;
            InputMethodManager m=(InputMethodManager)getSystemService(INPUT_METHOD_SERVICE);if(m!=null)m.showSoftInput(field,InputMethodManager.SHOW_IMPLICIT);
        },60);
    }
    private void hideKeyboard(){
        if(search==null||!search.hasFocus())return;
        InputMethodManager m=(InputMethodManager)getSystemService(INPUT_METHOD_SERVICE);if(m!=null)m.hideSoftInputFromWindow(search.getWindowToken(),0);
        if(drawerPane!=null)drawerPane.requestFocus();else search.clearFocus();
    }

    // ---------------------------------------------------------------- apps
    void work(Runnable r){try{worker.execute(r);}catch(RejectedExecutionException ignored){}}
    private void refresh(){
        final int token=++generation;
        work(()->{
            List<Item> found=new ArrayList<>();
            Set<String> seen=new HashSet<>();
            final Map<String,String> kindsNow=new HashMap<>();
            PackageManager pm=getPackageManager();
            Intent req=new Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER);
            try{
                for(ResolveInfo r:pm.queryIntentActivities(req,0)){
                    if(r.activityInfo==null||getPackageName().equals(r.activityInfo.packageName)||!r.activityInfo.exported)continue;
                    CharSequence l=r.loadLabel(pm);
                    String own=edits.getString("name:"+new ComponentName(r.activityInfo.packageName,r.activityInfo.name).flattenToString(),null);
                    Item it=new Item(r,own!=null?own:l==null?r.activityInfo.packageName:l.toString());
                    if(!seen.add(it.id))continue;
                    try{it.installed=pm.getPackageInfo(it.cn.getPackageName(),0).firstInstallTime;}catch(PackageManager.NameNotFoundException ignored){}
                    found.add(it);
                }
                kindsNow.putAll(IconSet.find(pm));
                java.text.Collator coll=java.text.Collator.getInstance();
                found.sort((a,b)->{int k=coll.compare(a.title,b.title);return k!=0?k:a.id.compareTo(b.id);});
            }catch(RuntimeException ignored){
                ui.post(()->{if(isDestroyed()||token!=generation)return;refreshFailed=true;appsChanged();});
                return;
            }
            ui.post(()->{
                if(isDestroyed()||token!=generation)return;
                if(found.isEmpty()&&!apps.isEmpty()){refreshFailed=true;appsChanged();return;}
                StringBuilder sign=new StringBuilder();
                for(Item a:found)sign.append(a.id).append('\t').append(a.title).append('\n');
                sign.append(new TreeMap<>(kindsNow));
                boolean tidied=loaded&&clean(seen);
                if(loaded&&!refreshFailed&&!packagesChanged&&sign.toString().equals(shownApps)){if(tidied)homeChanged();return;}   // nothing new
                shownApps=sign.toString();if(packagesChanged)icons.evictAll();packagesChanged=false;
                apps=found;kinds=kindsNow;byId=new HashMap<>();for(Item a:found)byId.put(a.id,a);
                if(!loaded){loaded=true;clean(seen);}
                refreshFailed=false;
                if(autoAdd&&!added.isEmpty()&&prefs.contains("desk")){boolean any=false;for(Item a:apps)if(added.contains(a.cn.getPackageName())&&!desk.has(a.id)&&!pins().contains(a.id)){desk.place(new Desk.Tile(a.id,0,0,1,1),1);any=true;}if(any)saveDesk();}
                added.clear();
                arrange();prepareIcons();appsChanged();
            });
        });
    }
    /** Forgets apps that are really gone. An app that is only being updated disappears for a moment, and must keep its place. */
    private boolean clean(Set<String> seen){
        Map<String,Long> gone=new HashMap<>();for(String l:saved("gone")){int t=l.lastIndexOf('\t');if(t>0)try{gone.put(l.substring(0,t),Long.parseLong(l.substring(t+1)));}catch(NumberFormatException ignored){}}
        Set<String> all=new LinkedHashSet<>(desk.apps());
        for(String e:pins())if(Model.isFolder(e))all.addAll(Model.folderApps(e));else all.add(e);
        List<String> still=new ArrayList<>();long now=System.currentTimeMillis();boolean changed=false;
        for(String id:all){
            boolean link=id.startsWith(Desk.LINK);String[] parts=link?Desk.linkParts(id):null;ComponentName cn=link?null:ComponentName.unflattenFromString(id);
            String pkg=link?parts==null?"":parts[0]:cn==null?"":cn.getPackageName();
            if(!pkg.isEmpty()&&!removed.contains(pkg)&&(link||seen.contains(id)))continue;
            Long since=gone.get(id);
            if(pkg.isEmpty()||removed.contains(pkg)||since!=null&&now-since>10*60_000L){desk.remove(id);save("pins",Model.dockRemove(pins(),id));changed=true;}
            else still.add(id+"\t"+(since==null?now:since));
        }
        removed.clear();if(!saved("gone").equals(still))save("gone",still);
        if(changed){desk.tidy();saveDesk();}
        return changed;
    }
    private final Runnable deferredApps=new Runnable(){
        public void run(){
            if(isDestroyed())return;
            if(touching||sliding||slide!=null||pager!=null&&!pager.still()||homePager!=null&&!homePager.still()){ui.postDelayed(this,160);return;}
            renderDrawer();homeChanged();
        }
    };
    private void appsChanged(){ui.removeCallbacks(deferredApps);deferredApps.run();}
    /** Redraws Home after apps change, waiting if a menu is open, an app is being dragged or the screen is moving. */
    void homeChanged(){
        if(isDestroyed()||root==null)return;
        if(carry!=null||touching||panel!=null||sliding||slide!=null){redrawLater=true;return;}
        if(homePager!=null&&!homePager.still()){redrawLater=true;ui.postDelayed(this::settle,220);return;}
        redrawLater=false;renderHome();buildSide();
    }
    private void settle(){if(redrawLater)ui.post(this::homeChanged);}

    // ---------------------------------------------------------------- icons, always made on the worker
    private String kind(Item a){return a.link!=null?null:kinds.get(a.cn.getPackageName());}
    private int own(Item a){
        if(a.link!=null)return 0;String chosen=edits.getString("icon:"+a.id,null);
        if(chosen!=null)return chosen.equals("original")?0:IconSet.drawable(chosen);
        String k=look==IconSet.ORIGINAL?null:kind(a);return k==null?0:IconSet.drawable(k);
    }
    /** The usual icon size, made smaller only when that many would not fit across. */
    int iconPx(){android.util.DisplayMetrics m=getResources().getDisplayMetrics();return Math.max(1,Math.min(d(SIZE_DP[iconSize]),(Math.min(m.widthPixels,m.heightPixels)-d(24))/Math.max(desk.cols,Model.cols(layout))-d(9)));}
    private String iconKey(Item a,int size){return a.id+"|"+look+(look==PACK?packName:"")+"|"+shape+"|"+size+"|"+(look==IconSet.TINTED?Tones.COLOURS[theme]:0)+"|"+edits.getString("icon:"+a.id,"");}
    private Bitmap makeIcon(Item a,int own,int size,int theShape,boolean tint,int theColour,String usePack){
        try{
            if(!usePack.isEmpty()&&a.link==null){
                if(!usePack.equals(packLoaded)){pack=IconPack.open(getPackageManager(),usePack);packLoaded=usePack;}
                IconPack now=pack;Drawable art=now==null?null:now.icon(a.cn);
                if(art!=null)return IconPack.whole(art,size);
            }
            Drawable src=own!=0?getDrawable(own):a.link!=null?linkIcon(a):a.ri.loadIcon(getPackageManager());
            if(src!=null)return IconSet.cut(src,own!=0,size,theShape,tint,theColour);
        }catch(RuntimeException|OutOfMemoryError ignored){}
        return null;
    }
    private void prepareIcons(){int size=iconPx();for(Item a:apps)wantIcon(a,size,null);}
    private void wantIcon(Item a,int size,Runnable ready){
        final String key=iconKey(a,size);final int own=own(a),theShape=shape,theColour=Tones.COLOURS[theme];final boolean tint=look==IconSet.TINTED;
        final String usePack=look==PACK&&!edits.contains("icon:"+a.id)?packName:"";
        work(()->{
            if(icons.get(key)==null){Bitmap b=makeIcon(a,own,size,theShape,tint,theColour,usePack);if(b!=null)icons.put(key,b);}
            if(ready!=null)ui.post(ready);
        });
    }
    private void setIcon(ImageView view,Item a){setIcon(view,a,iconPx());}
    void setIcon(ImageView view,Item a,int size){
        String key=iconKey(a,size);view.animate().cancel();view.setAlpha(1f);view.setTag(key);
        Bitmap b=icons.get(key);view.setImageBitmap(b);
        if(b==null){
            // A delayed icon job must not keep an entire discarded screen
            // alive when a user quickly changes colours, layout or wallpaper.
            WeakReference<ImageView> target=new WeakReference<>(view);
            wantIcon(a,size,()->{
                ImageView v=target.get();
                if(v==null||isDestroyed()||!key.equals(v.getTag()))return;
                Bitmap made=icons.get(key);if(made==null){v.setImageResource(R.mipmap.ic_glass);return;}
                v.setImageBitmap(made);v.setAlpha(1f);
            });
        }
    }

    // ---------------------------------------------------------------- colours and small parts
    private boolean followsLight(){return tone==1||(tone==0&&(getResources().getConfiguration().uiMode&Configuration.UI_MODE_NIGHT_MASK)!=Configuration.UI_MODE_NIGHT_YES);}
    /** Sets the colours for what is built next: white over the wallpaper, or the plain screens' colours. */
    void plain(){palette(false);}
    void overPicture(){palette(true);}
    int surface(){return surface;}
    int edge(){return edge;}
    int ink(){return ink;}
    int sub(){return sub;}
    int accent(){return accent;}
    int panelFill(){return panelFill;}
    Drawable press(float radius){return pressable(null,radius);}
    private void palette(boolean picture){
        light=followsLight();onPicture=picture;colour=Tones.COLOURS[theme];
        surface=light?Tones.mix(colour,0xFFFFFFFF,.95f):Tones.mix(colour,0xFF0B0E16,.88f);
        panelFill=light?Tones.mix(colour,0xFFFFFFFF,.995f):Tones.mix(colour,0xFF181D2B,.80f);
        edge=light?Tones.mix(colour,0xFFFFFFFF,.80f):Tones.mix(colour,0xFF2C3448,.66f);
        accent=Tones.readable(colour,surface);
        ink=picture?Color.WHITE:light?0xFF1B1D2A:0xFFF4F4F8;
        sub=picture?0xF2FFFFFF:light?0xFF565A6B:0xFFBCC0CE;
    }
    int alpha(int c,int a){return (c&0xFFFFFF)|(a<<24);}
    GradientDrawable glass(int fill,float radius,int stroke){
        GradientDrawable g=new GradientDrawable();g.setColor(fill);g.setCornerRadius(d(radius));
        if(stroke!=0)g.setStroke(d(1),stroke);return g;
    }
    Drawable pressable(Drawable shape,float radius){
        return new RippleDrawable(ColorStateList.valueOf(onPicture||!light?0x33FFFFFF:alpha(colour,0x26)),shape,glass(Color.WHITE,radius,0));
    }
    LinearLayout column(){LinearLayout v=new LinearLayout(this);v.setOrientation(LinearLayout.VERTICAL);return v;}
    LinearLayout horiz(){LinearLayout row=new LinearLayout(this);row.setOrientation(LinearLayout.HORIZONTAL);row.setGravity(Gravity.CENTER_VERTICAL);return row;}
    TextView text(String value,float size,int color,boolean bold){
        TextView v=new TextView(this);v.setText(value);v.setTextSize(size);v.setTextColor(color);
        if(bold)v.setTypeface(Typeface.create("sans-serif",Typeface.BOLD));
        v.setGravity(Gravity.CENTER_VERTICAL);return v;
    }
    void shade(TextView v){v.setShadowLayer(d(2),0,d(1),0x99000000);}
    TextView button(String label,Runnable action){return pick(label,false,action);}
    /** A button that shows when it is the chosen one. */
    TextView pick(String label,boolean chosen,Runnable action){
        int fill=chosen?colour:panelFill;
        TextView b=text(label,14,chosen?Tones.on(colour):onPicture?(light?0xFF1B1D2A:0xFFF4F4F8):ink,true);
        b.setGravity(Gravity.CENTER);b.setMinHeight(d(48));b.setPadding(d(10),d(4),d(10),d(4));
        b.setBackground(pressable(glass(fill,24,chosen?0:edge),24));b.setOnClickListener(v->action.run());b.setFocusable(true);b.setSelected(chosen);
        if(chosen)b.setContentDescription(label+", selected");
        return b;
    }
    /** A one-line text box. Nothing can be dropped into it. */
    EditText field(String hint){
        EditText f=new EditText(this){@Override public boolean onDragEvent(DragEvent e){return false;}};
        f.setHint(hint);f.setContentDescription(hint);f.setTextColor(ink);f.setHintTextColor(sub);f.setTextSize(16);f.setSingleLine(true);f.setInputType(InputType.TYPE_CLASS_TEXT|InputType.TYPE_TEXT_FLAG_CAP_SENTENCES);
        f.setImeOptions(EditorInfo.IME_ACTION_DONE);f.setPadding(d(17),0,d(14),0);f.setMinHeight(d(50));f.setBackground(glass(panelFill,25,edge));return f;
    }
    void add(LinearLayout parent,View child,int margin){LinearLayout.LayoutParams p=new LinearLayout.LayoutParams(-1,-2);p.topMargin=d(margin);parent.addView(child,p);}
    void split(LinearLayout row,View v){LinearLayout.LayoutParams x=new LinearLayout.LayoutParams(0,-2,1);x.setMargins(d(3),0,d(3),0);row.addView(v,x);}
    /** An empty cell, as wide as split() makes a full one but with no height of its own. */
    void gap(LinearLayout row){LinearLayout.LayoutParams x=new LinearLayout.LayoutParams(0,0,1);x.setMargins(d(3),0,d(3),0);row.addView(new View(this),x);}
    @android.annotation.SuppressLint("ClickableViewAccessibility") void springy(View v){
        // Only a visual press; the view still handles the tap itself.
        v.setOnTouchListener((w,e)->{
            int a=e.getActionMasked();
            if(!ValueAnimator.areAnimatorsEnabled())return false;
            if(a==MotionEvent.ACTION_DOWN)w.animate().scaleX(.96f).scaleY(.96f).setDuration(70).start();
            else if(a==MotionEvent.ACTION_UP||a==MotionEvent.ACTION_CANCEL)w.animate().scaleX(1).scaleY(1).setDuration(110).start();
            return false;
        });
    }

    // ---------------------------------------------------------------- screens
    private LinearLayout pane(boolean keyboard){return pane(keyboard,16);}
    /** One full screen, clear of the phone's bars. Pages use a side of 0, so they slide right to the edges. */
    private LinearLayout pane(boolean keyboard,int side){return pane(keyboard,side,null);}
    /** What is in under scrolls on behind the bottom bar, so nothing is cut off above it. */
    private LinearLayout pane(boolean keyboard,int side,ViewGroup under){
        LinearLayout p=column();p.setFocusableInTouchMode(true);p.setPadding(d(side),d(36),d(side),d(20));
        p.setOnApplyWindowInsetsListener((v,w)->{
            int left,top,right,bottom;
            if(Build.VERSION.SDK_INT>=30){
                android.graphics.Insets i=w.getInsets(WindowInsets.Type.systemBars()|WindowInsets.Type.displayCutout()|(keyboard?WindowInsets.Type.ime():0));
                left=i.left;top=i.top;right=i.right;bottom=i.bottom;
            }else{left=w.getSystemWindowInsetLeft();top=w.getSystemWindowInsetTop();right=w.getSystemWindowInsetRight();bottom=keyboard?w.getSystemWindowInsetBottom():Math.min(w.getSystemWindowInsetBottom(),d(56));}
            v.setPadding(left+d(side),top+d(12),right+d(side),under!=null?0:bottom+d(10));if(under!=null){under.setClipToPadding(false);under.setPadding(0,0,0,bottom+d(20));}return w;
        });
        return p;
    }
    /** Builds everything again: at the start, on rotation, and when colours change. */
    void build(){
        if(slide!=null){slide.cancel();slide=null;}
        sliding=false;letGo(false);if(panel!=null){Panel old=panel;panel=null;old.setVisibility(View.GONE);}
        if(search!=null)drawerQuery=search.getText().toString();
        palette(false);
        if(optionsScroll!=null){optionsAt=screen==OPTIONS?optionsScroll.getScrollY():0;optionsScroll=null;}
        root=new FrameLayout(this);homePane=null;drawerPane=null;optionsPane=null;sidePane=null;homePager=null;sheets.clear();signs.clear();
        wallpaper();
        getWindow().setSoftInputMode(WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE);
        buildHome();buildSide();buildDrawer();renderHome();
        reveal=screen==DRAWER?1:0;side=screen==SIDE?1:0;
        if(screen==OPTIONS)buildOptions();
        setContentView(root);place();bars();if(screen==DRAWER&&search!=null&&search.length()==0)drawerPane.requestFocus();root.requestApplyInsets();
    }
    private void wallpaper(){
        Window w=getWindow();
        if(scene==OWN_WALLPAPER){
            w.addFlags(WindowManager.LayoutParams.FLAG_SHOW_WALLPAPER);w.setBackgroundDrawable(new ColorDrawable(Color.TRANSPARENT));
            // Keeps white text readable over any photo.
            root.setBackground(new GradientDrawable(GradientDrawable.Orientation.TOP_BOTTOM,new int[]{0x73000000,0x26000000,0x33000000,0x80000000}));
        }else{
            w.clearFlags(WindowManager.LayoutParams.FLAG_SHOW_WALLPAPER);w.setBackgroundDrawable(new ColorDrawable(Scenes.HILLS[scene][3]));
            root.setBackground(new Scenery(scene,0));
        }
    }
    @SuppressWarnings("deprecation") private void bars(){
        boolean dark=followsLight()&&(screen==OPTIONS||reveal>.5f&&drawerStyle!=PAGES||panel!=null&&panel.full());
        View now=getWindow().getDecorView();if(root!=null&&root.getTag() instanceof Boolean&&(Boolean)root.getTag()==dark)return;
        if(root!=null)root.setTag(dark);
        int flags=dark?View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR|View.SYSTEM_UI_FLAG_LIGHT_NAVIGATION_BAR:0;
        if(Build.VERSION.SDK_INT<35)flags|=View.SYSTEM_UI_FLAG_LAYOUT_STABLE|View.SYSTEM_UI_FLAG_LAYOUT_FULLSCREEN|View.SYSTEM_UI_FLAG_LAYOUT_HIDE_NAVIGATION;
        if(now.getSystemUiVisibility()!=flags)now.setSystemUiVisibility(flags);
        if(Build.VERSION.SDK_INT>=30&&getWindow().getInsetsController()!=null){
            int mask=WindowInsetsController.APPEARANCE_LIGHT_STATUS_BARS|WindowInsetsController.APPEARANCE_LIGHT_NAVIGATION_BARS;
            getWindow().getInsetsController().setSystemBarsAppearance(dark?mask:0,mask);
        }
    }

    // ---------------------------------------------------------------- moving between screens
    private float reveal;              // how far All apps is open, 0 to 1
    private boolean sliding,maySlide,across,upOk,downOk;
    private float downX,downY,slideFrom;
    private ValueAnimator slide;
    private VelocityTracker speed;
    private float travel(){return Math.max(1,root.getHeight());}
    private void setReveal(float r){reveal=Math.max(0,Math.min(1,r));place();bars();}
    private float side;                // how far the widget page is in, 0 to 1
    private void setSide(float r){side=Math.max(0,Math.min(1,r));place();}
    private void place(){
        boolean options=optionsPane!=null&&screen==OPTIONS;
        int w=root.getWidth()>0?root.getWidth():getResources().getDisplayMetrics().widthPixels;
        homePane.setVisibility(options||reveal>=1||side>=1?View.INVISIBLE:View.VISIBLE);
        drawerPane.setVisibility(options||reveal<=0?View.INVISIBLE:View.VISIBLE);
        drawerPane.setTranslationY((1-reveal)*(root.getHeight()>0?root.getHeight():getResources().getDisplayMetrics().heightPixels));
        homePane.setAlpha(Math.max(0,1-reveal*1.7f-side*1.3f));
        float s=1-.07f*reveal;homePane.setScaleX(s);homePane.setScaleY(s);homePane.setTranslationX(side*w*.55f);
        if(sidePane!=null){sidePane.setVisibility(options||side<=0?View.INVISIBLE:View.VISIBLE);sidePane.setTranslationX((side-1)*w);}
    }
    private void glideSide(boolean open){
        if(slide!=null)slide.cancel();

        ValueAnimator a=ValueAnimator.ofFloat(side,open?1:0);slide=a;
        a.setDuration(MotionTiming.duration((open?1:0)-side,0,PACE[pace]));a.setInterpolator(new DecelerateInterpolator(1.8f));
        a.addUpdateListener(x->setSide((Float)x.getAnimatedValue()));
        a.addListener(new AnimatorListenerAdapter(){
            private boolean stopped;
            @Override public void onAnimationCancel(Animator x){stopped=true;}
            @Override public void onAnimationEnd(Animator x){

                if(slide==a)slide=null;
                if(stopped||isDestroyed())return;
                setSide(open?1:0);if(!open&&sideScroll!=null)sideScroll.scrollTo(0,0);settle();
            }
        });
        screen=open?SIDE:HOME;a.start();
    }
    private void glide(float to,Runnable then){
        if(slide!=null)slide.cancel();
        final boolean open=to>0;

        ValueAnimator a=ValueAnimator.ofFloat(reveal,to);slide=a;
        a.setDuration(MotionTiming.duration(to-reveal,0,PACE[pace]));a.setInterpolator(new DecelerateInterpolator(1.8f));
        a.addUpdateListener(x->setReveal((Float)x.getAnimatedValue()));
        a.addListener(new AnimatorListenerAdapter(){
            private boolean stopped;
            @Override public void onAnimationCancel(Animator x){stopped=true;}
            @Override public void onAnimationEnd(Animator x){

                if(slide==a)slide=null;
                if(stopped||isDestroyed())return;
                setReveal(open?1:0);
                if(!open&&search!=null){if(search.length()>0)search.setText("");drawerQuery="";drawerGrid.setSelection(0);if(pager!=null)pager.go(0,false);}
                // A plain swipe into All apps must not acquire EditText focus.
                // Only the search shortcut or an explicit tap enters scroll-search mode.
                if(open&&then==null&&search!=null&&search.length()==0&&search.hasFocus())drawerPane.requestFocus();
                if(then!=null)then.run();
                settle();
            }
        });
        screen=open?DRAWER:HOME;a.start();
    }
    void show(int which){show(which,null);}
    private void show(int which,Runnable then){
        hideKeyboard();closePanel();
        if(which==OPTIONS){
            if(screen==OPTIONS)return;
            screen=OPTIONS;buildOptions();
            optionsPane.setAlpha(0);optionsPane.setTranslationY(d(48));
            optionsPane.animate().alpha(1).translationY(0).setDuration(240).setInterpolator(new DecelerateInterpolator(1.8f)).withEndAction(()->{if(!isDestroyed()){place();bars();}}).start();
            homePane.animate().alpha(0).setDuration(140).start();side=0;if(sidePane!=null)sidePane.setVisibility(View.INVISIBLE);
            return;
        }
        if(screen==SIDE&&optionsPane==null&&which==HOME){glideSide(false);return;}
        if(which==SIDE&&mode==Modes.DASH)which=HOME;      // the dashboard is that page already
        if(which==SIDE){if(optionsPane!=null)root.removeView(optionsPane);optionsPane=null;optionsScroll=null;reveal=0;bars();glideSide(true);return;}
        if(screen==OPTIONS&&optionsPane!=null){
            LinearLayout old=optionsPane;optionsPane=null;optionsScroll=null;screen=which;reveal=which==DRAWER?1:0;place();bars();
            old.animate().alpha(0).translationY(d(48)).setDuration(180).withEndAction(()->{if(old.getParent()!=null)((ViewGroup)old.getParent()).removeView(old);}).start();
            settle();if(then!=null)then.run();return;
        }
        glide(which==DRAWER?1:0,then);
    }
    private static boolean touches(View v,MotionEvent e){
        android.graphics.Rect r=new android.graphics.Rect();
        return v!=null&&v.isShown()&&v.getGlobalVisibleRect(r)&&r.contains((int)e.getX(),(int)e.getY());
    }
    /** All apps follows the finger: up from Home, or down when the list is already at the top. */
    private boolean swallow;
    /** Takes over from whatever is under the finger, so it does not open too. */
    private void takeOver(MotionEvent e){MotionEvent stop=MotionEvent.obtain(e);stop.setAction(MotionEvent.ACTION_CANCEL);super.dispatchTouchEvent(stop);stop.recycle();}
    private boolean scrolls(View v,MotionEvent e){
        if(!(v instanceof ViewGroup)||!touches(v,e))return false;
        ViewGroup g=(ViewGroup)v;
        for(int i=0;i<g.getChildCount();i++){
            View c=g.getChildAt(i);if(!touches(c,e))continue;
            if(c!=sideScroll&&(c.canScrollVertically(1)||c.canScrollVertically(-1)))return true;
            if(scrolls(c,e))return true;
        }
        return false;
    }
    @android.annotation.SuppressLint({"WrongConstant","PrivateApi"}) private void pullDown(){
        if(pull==1){searchApps();return;}
        try{Object bar=getSystemService("statusbar");Class.forName("android.app.StatusBarManager").getMethod(pull==3?"expandSettingsPanel":"expandNotificationsPanel").invoke(bar);}
        catch(ReflectiveOperationException|RuntimeException ignored){say("Swipe down from the very top of the screen for notifications");}
    }
    void searchApps(){show(DRAWER,()->{if(search!=null)typeIn(search);});}
    @Override public boolean dispatchTouchEvent(MotionEvent e){
        if(root==null)return super.dispatchTouchEvent(e);
        int act=e.getActionMasked();nowX=e.getX();nowY=e.getY();
        if(carry!=null){if(act==MotionEvent.ACTION_DOWN)letGo(false);else{carried(act);return true;}}
        if(act==MotionEvent.ACTION_DOWN){
            downX=e.getX();downY=e.getY();sliding=false;swallow=false;touching=true;
            across=false;upOk=false;downOk=false;boolean onBar=false;
            if(slide==null&&e.getPointerCount()==1){
                boolean widget=(screen==HOME||screen==SIDE)&&scrolls(screen==HOME?homePane:sidePane,e);   // a scrolling widget keeps its own swipes
                if(screen==HOME&&mode!=Modes.CLASSIC&&homeAt==0){
                    // The first page scrolls by itself. All apps opens from its end, or from below it.
                    boolean on=touches(modes.inner,e),inside=on&&modes.inner instanceof ScrollView&&scrolls(modes.inner.getChildAt(0),e);onBar=touches(modes.bar,e);
                    upOk=!onBar&&!inside&&(!on||mode!=Modes.LIST&&!modes.inner.canScrollVertically(1));downOk=!onBar&&!inside&&pull!=2&&(!on||!modes.inner.canScrollVertically(-1));
                }else if(screen==HOME){upOk=!widget;downOk=!widget&&pull!=2;}
                else if(screen==DRAWER)downOk=(drawerStyle==PAGES&&!drawerScroll||!drawerGrid.canScrollVertically(-1))&&!touches(letters,e)&&!touches(search,e);
            }
            maySlide=slide==null&&screen!=OPTIONS&&e.getPointerCount()==1&&!onBar;
            if(speed!=null)speed.recycle();speed=VelocityTracker.obtain();
        }
        if(speed!=null)speed.addMovement(e);
        if(act==MotionEvent.ACTION_POINTER_DOWN&&!sliding)maySlide=false;
        // A quick flick can arrive as little more than a touch and a lift, so the lift counts too.
        if((act==MotionEvent.ACTION_MOVE||act==MotionEvent.ACTION_UP)&&maySlide&&!sliding&&panel==null){
            float mx=e.getX()-downX,dx=Math.abs(mx),dy=e.getY()-downY;int slop=ViewConfiguration.get(this).getScaledTouchSlop();
            boolean sideways=dx>slop&&dx>Math.abs(dy)*1.2f;
            if(sideways&&(screen==HOME?mx>0&&homeAt==0&&mode!=Modes.DASH&&mode!=Modes.TEXT:screen==SIDE&&mx<0)){
                takeOver(e);sliding=true;across=true;slideFrom=side;downX+=mx>0?slop:-slop;

            }else if(sideways)maySlide=false;
            else if(Math.abs(dy)>slop){
                if(screen==HOME&&dy>0&&downOk){takeOver(e);maySlide=false;swallow=act==MotionEvent.ACTION_MOVE;pullDown();touching=!swallow?false:touching;return true;}
                if(screen==HOME?dy<0&&upOk:screen==DRAWER&&dy>0&&downOk){
                    takeOver(e);sliding=true;slideFrom=reveal;downY+=dy>0?slop:-slop;hideKeyboard();

                }else maySlide=false;
            }
        }
        if(swallow){if(act==MotionEvent.ACTION_UP||act==MotionEvent.ACTION_CANCEL){swallow=false;touching=false;settle();}return true;}
        final boolean ours=sliding;
        if(sliding){
            if(act==MotionEvent.ACTION_MOVE){if(across)setSide(slideFrom+(e.getX()-downX)/Math.max(1,root.getWidth())*1.1f);else setReveal(slideFrom+(downY-e.getY())/travel()*1.15f);}
            else if(act==MotionEvent.ACTION_UP||act==MotionEvent.ACTION_CANCEL){
                sliding=false;maySlide=false;
                if(speed!=null)speed.computeCurrentVelocity(1000);float v=speed==null?0:speed.getYVelocity();
                if(act==MotionEvent.ACTION_CANCEL){
                    if(across)glideSide(slideFrom>=.5f);else glide(slideFrom>=.5f?1:0,null);
                }else
                if(across){
                    float vx=speed==null?0:speed.getXVelocity(),went=e.getX()-downX;
                    glideSide(Math.abs(vx)>d(380)?vx>0:slideFrom<.5f?went>d(80):went>-d(80));
                }else{
                float moved=downY-e.getY();   // up is positive
                boolean open=Math.abs(v)>d(420)?v<0:slideFrom<.5f?moved>d(90):moved>-d(90);
                glide(open?1:0,null);}
            }
        }
        if(act==MotionEvent.ACTION_UP||act==MotionEvent.ACTION_CANCEL){if(speed!=null){speed.recycle();speed=null;}if(ours)touching=false;}
        boolean done=ours||super.dispatchTouchEvent(e);
        if(act==MotionEvent.ACTION_UP||act==MotionEvent.ACTION_CANCEL)touching=false;
        if(!touching)settle();
        return done;
    }

    // ---------------------------------------------------------------- home
    Desk desk;                                       // the owner's pages, as arranged with the phone upright
    private Desk shown=new Desk(4,6);                // what is on screen: the same, or repacked for a phone held sideways
    private Pager homePager;private FrameLayout homeBox;private LinearLayout dock,homeDots,notice;
    private final List<CellPage> sheets=new ArrayList<>();private final List<String> signs=new ArrayList<>();private final Set<CellPage> filled=new HashSet<>();
    private int homeAt;
    /** Sideways or sharing the screen: pages are repacked to fit and cannot be rearranged. */
    private boolean wide(){return isInMultiWindowMode()||getResources().getConfiguration().orientation==Configuration.ORIENTATION_LANDSCAPE;}
    private int nameHeight(){return names?d(5)+Math.round(TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_SP,NAME_SP[nameSize]*1.34f,getResources().getDisplayMetrics())):0;}
    private int rowNeed(){return iconPx()+nameHeight()+d(12);}
    /** One cell's width and height in pixels. */
    int[] cellSize(){
        if(!sheets.isEmpty()&&sheets.get(0).getWidth()>0&&!wide())return new int[]{Math.round(sheets.get(0).cellW()),Math.round(sheets.get(0).cellH())};
        return new int[]{(getResources().getDisplayMetrics().widthPixels-d(24))/desk.cols,rowNeed()};
    }
    void saveDesk(){prefs.edit().putString("desk",desk.write()).apply();}
    private void addEdge(LinearLayout parent,View v,int margin){LinearLayout.LayoutParams p=new LinearLayout.LayoutParams(-1,-2);p.setMargins(d(16),d(margin),d(16),0);parent.addView(v,p);}
    private void buildHome(){
        palette(true);
        LinearLayout p=pane(false,0);
        homeBox=new FrameLayout(this);p.addView(homeBox,new LinearLayout.LayoutParams(-1,0,1));
        homeBox.addOnLayoutChangeListener((v,l,t,r,b,ol,ot,or,ob)->{if(b-t!=ob-ot||r-l!=or-ol)v.post(this::renderDesk);});
        homePager=new Pager(this,this::turned);homePager.style(effect,PACE[pace]);homeBox.addView(homePager,new FrameLayout.LayoutParams(-1,-1));
        // Messages lie over the page, so they never change how many rows fit.
        notice=column();FrameLayout.LayoutParams n=new FrameLayout.LayoutParams(-1,-2,Gravity.BOTTOM);n.setMargins(d(16),0,d(16),0);homeBox.addView(notice,n);
        homeDots=horiz();homeDots.setGravity(Gravity.CENTER);homeDots.setMinimumHeight(d(26));addEdge(p,homeDots,0);
        dock=horiz();addEdge(p,dock,2);
        if(bar&&mode!=Modes.TEXT)addEdge(p,searchBar(),8);
        dock.setVisibility(docked()?View.VISIBLE:View.GONE);if(mode==Modes.TEXT){homeDots.setVisibility(View.GONE);p.setBackgroundColor(0xBF000000);}
        homePane=p;root.addView(p,0,new FrameLayout.LayoutParams(-1,-1));
    }
    /** One hand and Minimal have favourites in place of a dock. */
    boolean docked(){return mode!=Modes.LIST&&mode!=Modes.TEXT;}
    /** The first page that apps can be put on. Some styles draw the first page themselves. */
    int firstPage(){return mode==Modes.CLASSIC&&style!=FOCUS?0:1;}
    int appsStamp(){return shownApps.hashCode()*31+prefs.getString("hidden","").hashCode();}
    /** Favourites for the styles that list them. At first, what is in the dock and on the first page. */
    List<String> favs(){
        if(prefs.contains("favs"))return saved("favs");
        List<String> out=new ArrayList<>();for(String e:pins())if(Desk.single(e))out.add(e);
        for(Desk.Tile t:desk.pages.get(0))if(Desk.single(t.what)&&out.size()<7&&!out.contains(t.what))out.add(t.what);
        return out;
    }
    void chooseFavs(){
        new Picker(this,"Choose favourites","Save",Collections.emptySet(),favs(),chosen->{save("favs",chosen);if(screen==OPTIONS)buildOptions();homeChanged();});
    }
    private void renderHome(){
        if(homeBox==null)return;
        palette(true);notice.removeAllViews();notice.setBackground(refreshFailed?glass(0xE6101420,24,0x40FFFFFF):null);notice.setPadding(d(12),d(8),d(12),d(8));
        if(refreshFailed){
            TextView failed=text(loaded?"Couldn't refresh apps. Showing the last known list.":"Couldn't load apps.",14,sub,false);shade(failed);add(notice,failed,4);
            add(notice,button("Retry app refresh",()->refresh()),4);
            add(notice,button("Open Android Home settings",()->homeSettings(false)),4);
        }else if(!loaded||apps.isEmpty()){TextView wait=text(loaded?"No launchable apps found in this profile.":"Loading apps…",14,sub,false);shade(wait);add(notice,wait,4);}
        renderDesk();renderDock();
    }
    /** How many rows fit is worked out once for each choice of grid and sizes, so a keyboard or a banner never moves apps about. */
    private void countRows(){
        android.util.DisplayMetrics m=getResources().getDisplayMetrics();
        String key=mode+"|"+grid+"|"+iconPx()+"|"+nameHeight()+"|"+bar+"|"+m.heightPixels+"|"+m.density;
        int[] g=Model.grid(grid);int rows=prefs.getInt("rows",g[1]);
        if(!key.equals(prefs.getString("rowsFor",""))){rows=Math.max(3,Math.min(g[1],homeBox.getHeight()/Math.max(1,rowNeed())));prefs.edit().putInt("rows",rows).putString("rowsFor",key).apply();}
        if(rows==desk.rows&&g[0]==desk.cols)return;
        // Worked out afresh from what was last arranged, so trying a smaller grid and going back moves nothing.
        desk=prefs.contains("desk")?Desk.read(prefs.getString("desk",""),g[0],rows):desk.fit(g[0],rows);
    }
    private void renderDesk(){
        if(homeBox==null||homeBox.getWidth()<=0||homeBox.getHeight()<=0||isDestroyed()||carry!=null&&carry.moving)return;
        palette(true);boolean wide=wide();
        if(!wide)countRows();
        arrange();if(!wide)shown=desk;
        else shown=desk.flow(Math.max(desk.cols,Math.min(9,(homeBox.getWidth()-d(24))/Math.max(1,rowNeed()+d(8)))),Math.max(1,homeBox.getHeight()/rowNeed()),mode!=Modes.CLASSIC);
        boolean spare=!locked&&!wide&&loaded&&mode!=Modes.TEXT;int real=mode==Modes.TEXT?1:shown.pages.size(),count=real+(spare?1:0);
        String base=shown.cols+"x"+shown.rows+"|"+homeBox.getWidth()+"x"+homeBox.getHeight()+"|"+style+light+colour+look+packName+shape+iconPx()+names+nameSize+wide+loaded;
        while(sheets.size()>count){int n=sheets.size()-1;filled.remove(sheets.get(n));homePager.removeViewAt(n);sheets.remove(n);signs.remove(n);}
        for(int n=0;n<count;n++){
            String sign=base+(n==0&&mode!=Modes.CLASSIC?modes.sign():n<real?sign(shown.pages.get(n)):"|spare");
            if(n<sheets.size()&&signs.get(n).equals(sign))continue;
            CellPage sheet=new CellPage(this,shown.cols,shown.rows);final int page=n;sheet.onEmpty((x,y)->homeMenu(page),this::tappedTwice);
            sheet.setContentDescription(null);
            if(n<sheets.size()){filled.remove(sheets.get(n));homePager.removeViewAt(n);sheets.set(n,sheet);signs.set(n,sign);}else{sheets.add(sheet);signs.add(sign);}
            homePager.addView(sheet,n,new ViewGroup.LayoutParams(-1,-1));
        }
        renderDots(count,spare);homePager.go(Math.min(homeAt,count-1),false);
    }
    private String sign(List<Desk.Tile> page){
        StringBuilder s=new StringBuilder();
        for(Desk.Tile t:page){
            s.append('|').append(t).append(board.stamp(t.what));
            if(Desk.isCard(t.what))continue;
            for(String id:Model.isFolder(t.what)?Model.folderApps(t.what):Collections.singletonList(t.what)){Item a=find(id);s.append(a==null?"?":a.title+iconKey(a,0));}
        }
        return s.toString();
    }
    /** Called when a page comes to the front. Only pages near it are filled, however many there are. */
    private void turned(int page){
        homeAt=page;paintHomeDots();fill(page);
        // Prepare neighbours as soon as the current transition is settled,
        // instead of leaving a blank page for a quarter of a second.
        ui.removeCallbacks(warmNeighbours);ui.post(warmNeighbours);
    }
    private final Runnable warmNeighbours=new Runnable(){
        public void run(){
            if(isDestroyed()||homePager==null)return;
            if(touching||sliding||slide!=null||!homePager.still()){ui.postDelayed(this,80);return;}
            for(int n:new int[]{homeAt+1,homeAt-1})if(n>=0&&n<sheets.size())fill(n);
        }
    };
    private void fill(int n){
        if(n<0||n>=sheets.size()||homeBox.getWidth()<=0)return;
        CellPage s=sheets.get(n);if(!filled.add(s))return;
        palette(true);
        if(n>=shown.pages.size()){s.put(spare(n),0,0,s.cols,s.rows);return;}
        if(n==0&&mode!=Modes.CLASSIC){s.setPadding(0,0,0,0);s.put(modes.build(homeBox.getHeight()-d(6)),0,0,s.cols,s.rows);return;}
        if(style==CARDS)s.panels(light?0x59FFFFFF:0x59101420);
        float cw=(homeBox.getWidth()-d(24))/(float)s.cols,ch=homeBox.getHeight()/(float)s.rows;
        for(Desk.Tile t:shown.pages.get(n)){
            boolean clock=t.what.equals("c:clock");
            if(style==FOCUS&&n==0&&!clock)continue;
            View v=tile(t,Math.round(cw*t.w)-d(6),Math.round(ch*t.h)-d(6));if(v!=null)s.put(v,t.x,t.y,t.w,t.h);
        }
    }
    private View tile(Desk.Tile t,int w,int h){
        if(Desk.isCard(t.what)){WidgetBox b=board.tile(t,w,h);b.onHold(()->hold(b,t.what,t,HOME));return b;}
        if(Model.isFolder(t.what))return find(Model.folderApps(t.what)).isEmpty()?null:folderTile(t.what,t,w,h);
        Item a=find(t.what);if(a==null)return null;
        if(t.w*t.h>1)return bigApp(a,t,w,h);
        Cell c=cell(names,false);c.view.setGravity(Gravity.CENTER);bind(c,a);c.view.setOnLongClickListener(v->hold(v,t.what,t,HOME));return c.view;
    }
    /** The page after the last one: always there to add to. */
    private View spare(int page){
        LinearLayout b=column();b.setGravity(Gravity.CENTER);
        ImageView plus=new ImageView(this);plus.setImageResource(R.drawable.ic_plus);plus.setColorFilter(Tones.on(colour));plus.setScaleType(ImageView.ScaleType.CENTER);plus.setBackground(pressable(glass(colour,34,0),34));
        plus.setContentDescription("Add apps to a new page");plus.setOnClickListener(v->addApps(page));LinearLayout.LayoutParams p=new LinearLayout.LayoutParams(d(68),d(68));p.gravity=Gravity.CENTER_HORIZONTAL;b.addView(plus,p);
        TextView t=text("New page",20,ink,true);t.setGravity(Gravity.CENTER);shade(t);add(b,t,14);
        TextView more=text("Add apps here and another page follows.",14,sub,false);more.setGravity(Gravity.CENTER);shade(more);add(b,more,4);
        LinearLayout row=horiz();row.setGravity(Gravity.CENTER);
        for(TextView x:new TextView[]{button("Add apps",()->addApps(page)),button("Add a widget",()->board.choose(Board.HOME))}){LinearLayout.LayoutParams q=new LinearLayout.LayoutParams(d(140),-2);q.setMargins(d(5),0,d(5),0);row.addView(x,q);}
        add(b,row,18);TextView all=button("Put all my apps on Home",this::allOnHome);LinearLayout.LayoutParams q=new LinearLayout.LayoutParams(d(290),-2);q.gravity=Gravity.CENTER_HORIZONTAL;q.topMargin=d(10);b.addView(all,q);
        b.setOnLongClickListener(v->{homeMenu(page);return true;});return b;
    }
    private void renderDots(int count,boolean spare){
        homeDots.removeAllViews();int first=mode==Modes.DASH?0:-1,each=Math.min(d(20),(getResources().getDisplayMetrics().widthPixels-d(40))/(count+1));
        for(int n=first;n<count;n++){
            final int to=n;boolean last=spare&&n==count-1;FrameLayout hit=new FrameLayout(this);View dot;
            if(last){ImageView i=new ImageView(this);i.setImageResource(R.drawable.ic_plus);i.setScaleType(ImageView.ScaleType.FIT_CENTER);dot=i;}else dot=new View(this);
            int w=n<0?d(10):last?d(13):d(8);hit.addView(dot,new FrameLayout.LayoutParams(Math.min(w,each-d(1)),n<0?d(5):last?d(13):d(8),Gravity.CENTER));
            hit.setContentDescription(n<0?"Open the widget page":last?"Add a page":"Home page "+(n+1)+" of "+(spare?count-1:count));
            hit.setOnClickListener(v->{if(to<0)show(SIDE);else homePager.go(to,true);});hit.setTag(n);homeDots.addView(hit,new LinearLayout.LayoutParams(each,d(26)));
        }
        paintHomeDots();
    }
    private void paintHomeDots(){
        for(int i=0;i<homeDots.getChildCount();i++){
            FrameLayout hit=(FrameLayout)homeDots.getChildAt(i);View dot=hit.getChildAt(0);boolean on=((Integer)hit.getTag())==homeAt;hit.setSelected(on);
            if(dot instanceof ImageView)((ImageView)dot).setColorFilter(on?0xFFFFFFFF:0x80FFFFFF);else dot.setBackground(glass(on?0xFFFFFFFF:0x66FFFFFF,4,0));
        }
    }
    private void renderDock(){
        dock.removeAllViews();dock.setBackground(style==CARDS?glass(light?0x59FFFFFF:0x59101420,28,0x33FFFFFF):null);if(style==CARDS)dock.setPadding(d(4),d(2),d(4),d(2));
        for(String e:pins()){
            View v;
            if(Model.isFolder(e)){if(find(Model.folderApps(e)).isEmpty())continue;v=folderTile(e,null,0,0);}
            else{Item a=find(e);if(a==null)continue;Cell c=cell(false,false);bind(c,a);v=c.view;v.setOnLongClickListener(w->hold(w,e,null,DOCK));}
            split(dock,v);
        }
        if(dock.getChildCount()==0&&loaded){TextView hint=text("Drag an app here to keep it on every page",14,sub,false);hint.setGravity(Gravity.CENTER);hint.setMinHeight(d(52));shade(hint);split(dock,hint);}
    }
    private ScrollView sideScroll;
    private void buildSide(){
        palette(true);
        // The whole page scrolls, title and all, from the very top of the screen to the very bottom.
        Bleed p=new Bleed(this);LinearLayout top=horiz();TextView name=text("Widgets",25,ink,true);shade(name);top.addView(name,new LinearLayout.LayoutParams(0,-2,1));
        ImageView plus=new ImageView(this);plus.setImageResource(R.drawable.ic_plus);plus.setScaleType(ImageView.ScaleType.CENTER);plus.setColorFilter(Tones.on(colour));
        plus.setBackground(pressable(glass(colour,24,0),24));plus.setContentDescription("Add a widget");plus.setOnClickListener(v->board.choose(Board.PAGE));
        top.addView(plus,new LinearLayout.LayoutParams(d(48),d(48)));top.setPadding(d(8),0,d(5),0);
        int at=sideScroll==null?0:sideScroll.getScrollY();
        ScrollView scroll=new ScrollView(this);scroll.setVerticalScrollBarEnabled(false);scroll.setOverScrollMode(View.OVER_SCROLL_NEVER);
        LinearLayout body=mode==Modes.DASH?column():board.build();
        if(body.getChildCount()==0){TextView none=text("Tap + to add a widget.",15,sub,false);shade(none);body.addView(none);}
        else add(body,text("Hold a widget to move, resize or remove it.",13,sub,false),14);
        body.addView(top,0);scroll.addView(body);p.fill(scroll);sideScroll=scroll;if(at>0)scroll.post(()->scroll.scrollTo(0,at));
        int index=sidePane==null?1:Math.max(0,root.indexOfChild(sidePane));if(sidePane!=null)root.removeView(sidePane);
        sidePane=p;root.addView(p,Math.min(index,root.getChildCount()),new FrameLayout.LayoutParams(-1,-1));
        if(drawerPane!=null){place();p.requestApplyInsets();}
    }
    /** Opens one of the owner's own apps if it is on this phone. */
    boolean openOwn(String part,String name){
        if(part.isEmpty())return false;String base="np.com.santoshkumaradhikari.",wanted=Model.fold(name);
        for(Item a:apps){String p=a.cn.getPackageName();if(p.startsWith(base+part)||p.startsWith("np.com.santoshkumaradhikari")&&Model.fold(a.title).startsWith(wanted)){launch(a,null);return true;}}
        return false;
    }
    /** Apps opened most often from here. Counted on this phone only. */
    List<Item> mostUsed(int max){
        SharedPreferences count=getSharedPreferences("used",MODE_PRIVATE);Set<String> hidden=new HashSet<>(saved("hidden"));
        List<Item> out=new ArrayList<>();for(Item a:apps)if(count.getInt(a.id,0)>0&&!hidden.contains(a.id))out.add(a);
        out.sort((a,b)->Integer.compare(count.getInt(b.id,0),count.getInt(a.id,0)));return out.size()>max?new ArrayList<>(out.subList(0,max)):out;
    }
    /** The clock, in the chosen Home style. Sizes are in pixels; 0 means as big as it likes. */
    View clock(int wide,int high){
        boolean cards=style==CARDS,small=high>0&&(high<d(120)||wide<d(230)),focus=style==FOCUS&&!small;palette(true);int on=cards?Tones.on(colour):ink;
        LinearLayout box=column();box.setGravity(focus?Gravity.CENTER:Gravity.CENTER_VERTICAL);TextClock time=new TextClock(this);
        time.setTextSize(small?34:focus?80:cards?52:62);time.setTextColor(on);time.setIncludeFontPadding(false);time.setFormat12Hour("h:mm");time.setMaxLines(1);
        time.setTypeface(Typeface.create(focus?"sans-serif-thin":cards?"sans-serif-medium":"sans-serif-light",Typeface.NORMAL));
        TextClock date=new TextClock(this);String format=small?"EEE d MMM":"EEEE, d MMMM";date.setFormat12Hour(format);date.setFormat24Hour(format);
        date.setTextSize(small?14:18);date.setTextColor(cards?on:sub);date.setTypeface(Typeface.create("sans-serif-medium",Typeface.NORMAL));date.setMaxLines(1);
        if(!cards){shade(time);shade(date);}
        if(focus){time.setGravity(Gravity.CENTER);date.setGravity(Gravity.CENTER);}
        box.setPadding(d(cards?20:8),d(4),d(cards?20:8),d(4));
        add(box,time,0);add(box,date,small?1:4);
        String next=board.alarm();
        if(!next.isEmpty()&&!small){TextView a=text(next,14,cards?on:sub,false);if(!cards)shade(a);a.setMaxLines(1);if(focus)a.setGravity(Gravity.CENTER);add(box,a,3);}
        if(cards)box.setBackground(pressable(glass(alpha(colour,0xE6),30,0),30));
        box.setContentDescription("Clock and date");box.setOnClickListener(v->openKind("clock"));return box;
    }
    private View searchBar(){
        LinearLayout bar=horiz();bar.setPadding(d(6),0,d(4),0);bar.setMinimumHeight(d(52));
        int fill=light?0xFFFFFFFF:Tones.mix(colour,0xFF181D2B,.80f),mark=Tones.readable(colour,fill);
        bar.setBackground(pressable(glass(alpha(fill,0xF2),26,0),26));
        ImageView lens=new ImageView(this);lens.setImageResource(R.drawable.ic_search);lens.setColorFilter(mark);lens.setScaleType(ImageView.ScaleType.CENTER);
        bar.addView(lens,new LinearLayout.LayoutParams(d(44),d(48)));
        bar.addView(text("Search apps",16,light?0xFF3A3E4E:0xFFE6E8F0,false),new LinearLayout.LayoutParams(0,d(48),1));
        ImageView tune=new ImageView(this);tune.setImageResource(R.drawable.ic_tune);tune.setColorFilter(mark);tune.setScaleType(ImageView.ScaleType.CENTER);
        tune.setContentDescription("Glass Home settings");tune.setOnClickListener(v->show(OPTIONS));tune.setFocusable(true);
        bar.addView(tune,new LinearLayout.LayoutParams(d(48),d(48)));
        bar.setContentDescription("Search apps");bar.setFocusable(true);bar.setOnClickListener(v->searchApps());
        return bar;
    }
    List<Item> find(List<String> ids){
        List<Item> out=new ArrayList<>();
        for(String id:ids){Item a=find(id);if(a!=null)out.add(a);}
        return out;
    }
    Item find(String id){
        Item a=byId.get(id);if(a!=null||!id.startsWith(Desk.LINK))return a;
        String[] p=Desk.linkParts(id);if(p==null)return null;a=new Item(id,p);byId.put(id,a);return a;
    }
    Item kindItem(String kind){for(Item a:apps)if(kind.equals(kind(a)))return a;return null;}
    void openKind(String kind){Item a=kindItem(kind);if(a!=null)launch(a,null);}
    /** The first time apps load, fill Home with the phone's own apps, or with what an older version kept. Later it is up to the owner. */
    private void arrange(){
        if(prefs.contains("desk")||!loaded||apps.isEmpty())return;
        List<String> cards=new ArrayList<>(Collections.singletonList("c:clock")),old=saved("home"),widgets=prefs.contains("board0")?saved("board0"):Arrays.asList("patro|0|1","battery|0|1");
        for(String e:widgets){String k=e.split("\\|",-1)[0];if(!k.isEmpty())cards.add(k.startsWith(Desk.WIDGET)?k:Desk.CARD+k);}
        SharedPreferences.Editor e=prefs.edit();
        if(!prefs.contains("pins"))e.putString("pins",String.join("\n",first(IconSet.FIRST_DOCK)));
        desk=Desk.start(desk.cols,desk.rows,cards,old.isEmpty()?first(IconSet.FIRST_HOME):old);
        e.putString("desk",desk.write()).remove("home").remove("board0").remove("arranged").apply();ui.post(()->{if(!isDestroyed()){palette(true);renderDock();}});
    }
    private List<String> first(String[] wanted){
        List<String> out=new ArrayList<>();
        for(String k:wanted){
            Item hit=null;for(Item a:apps)if(k.equals(kind(a))){hit=a;break;}
            if(hit==null&&k.equals("browser")){      // no maker's browser: use the one the owner chose
                ResolveInfo r=getPackageManager().resolveActivity(new Intent(Intent.ACTION_VIEW,android.net.Uri.parse("https://example.com")),PackageManager.MATCH_DEFAULT_ONLY);
                if(r!=null&&r.activityInfo!=null)for(Item a:apps)if(a.cn.getPackageName().equals(r.activityInfo.packageName)){hit=a;break;}
            }
            if(hit!=null)out.add(hit.id);
        }
        return out;
    }
    private LinearLayout rows(List<View> tiles,int cols){
        LinearLayout box=column();
        for(int i=0;i<tiles.size();i+=cols){
            LinearLayout row=horiz();row.setGravity(Gravity.TOP);
            for(int c=0;c<cols;c++){if(i+c<tiles.size())split(row,tiles.get(i+c));else gap(row);}
            add(box,row,2);
        }
        return box;
    }

    // ---------------------------------------------------------------- adding to Home
    /** Adds something to the page being looked at, or the next one with room. */
    void addTile(String what,int w,int h){
        if(!Desk.isCard(what)&&desk.has(what))return;
        int page=desk.place(new Desk.Tile(what,0,0,w,h),Math.max(firstPage(),wide()?0:homeAt));saveDesk();homeAt=page;
        if(Desk.isCard(what))say("Added to Home, page "+(page+1)+". Hold it to move or resize it.");
        homeChanged();
    }
    private void addApps(int page){
        Set<String> there=new HashSet<>(desk.apps());
        new Picker(this,"Add apps to Home","Add",there,chosen->{
            int first=-1;for(String id:chosen){int at=desk.place(new Desk.Tile(id,0,0,1,1),Math.max(firstPage(),page));if(first<0)first=at;}
            if(first<0)return;desk.tidy();saveDesk();homeAt=Math.min(first,desk.pages.size()-1);say(chosen.size()==1?"1 app added":chosen.size()+" apps added");homeChanged();
        });
    }
    void addApps(){if(screen!=HOME)show(HOME);addApps(Math.min(homeAt,desk.pages.size()));}
    /** Every app that is not on Home or in the dock yet, in order, on as many pages as it takes. */
    void allOnHome(){
        Set<String> hidden=new HashSet<>(saved("hidden"));List<String> dock=pins();int n=0;
        for(Item a:apps)if(!hidden.contains(a.id)&&!desk.has(a.id)&&!dock.contains(a.id)){desk.place(new Desk.Tile(a.id,0,0,1,1),1);n++;}
        saveDesk();say(n==0?"Every app is already on Home":n+" apps added on "+(desk.pages.size()-1)+" pages");if(screen!=HOME)show(HOME);homeAt=Math.min(1,desk.pages.size()-1);homeChanged();
    }
    /** Shortcuts that browsers and other apps asked to put on Home. */
    private void arrivals(){
        List<String> in=saved("arriving");if(in.isEmpty()||!prefs.contains("desk"))return;
        for(String e:in)if(Desk.linkParts(e)!=null&&!desk.has(e))desk.place(new Desk.Tile(e,0,0,1,1),firstPage());
        prefs.edit().remove("arriving").apply();saveDesk();homeChanged();
    }
    void startAgain(){
        for(List<Desk.Tile> p:desk.pages)for(Desk.Tile t:p)board.delete(t.what);for(String e:board.entries())board.delete(e.split("\\|",-1)[0]);
        prefs.edit().remove("desk").remove("pins").remove("board1").remove("home").remove("board0").apply();homeAt=0;readChoices();build();
    }
    private void tappedTwice(){
        if(twice==1){
            if(LockService.ready())LockService.lock();else options.explainLock();
        }else if(twice==2)searchApps();else if(twice==3)show(DRAWER);else if(twice==4)show(OPTIONS);
    }
    /** Held on an empty part of Home. */
    void homeMenu(int page){
        LinearLayout box=Panel.box(this,"Home");List<Panel.Act> acts=new ArrayList<>();boolean real=page<desk.pages.size()&&!wide();
        acts.add(new Panel.Act(R.drawable.ic_modes,"Launcher style",()->openSection("Launcher style")));
        if(!docked()){acts.add(new Panel.Act(R.drawable.ic_star,"Favourites",this::chooseFavs));}
        if(mode!=Modes.TEXT){
        acts.add(new Panel.Act(R.drawable.ic_apps,"Add apps",()->addApps(page)));
        acts.add(new Panel.Act(R.drawable.ic_widget,"Widgets",()->board.choose(mode==Modes.DASH&&page==0?Board.PAGE:Board.HOME)));}
        acts.add(new Panel.Act(R.drawable.ic_wallpaper,"Wallpaper",()->openSection("Wallpaper")));
        acts.add(new Panel.Act(R.drawable.ic_style,"Colours",()->openSection("Colour and style")));
        acts.add(new Panel.Act(R.drawable.ic_grid,"Layout",()->openSection("Home screen")));
        acts.add(new Panel.Act(R.drawable.ic_lock,locked?"Unlock layout":"Lock layout",()->{locked=!locked;prefs.edit().putBoolean("locked",locked).apply();say(locked?"Layout locked. Nothing can be moved by accident.":"Layout unlocked");homeChanged();}));
        if(mode==Modes.TEXT)real=false;
        if(real&&page>1)acts.add(new Panel.Act(R.drawable.web_back,"Page left",()->movePage(page,page-1)));
        if(real&&page>0&&page+1<desk.pages.size())acts.add(new Panel.Act(R.drawable.web_next,"Page right",()->movePage(page,page+1)));
        if(real&&page>0)acts.add(new Panel.Act(R.drawable.ic_remove,"Remove page",()->removePage(page)));
        acts.add(new Panel.Act(R.drawable.ic_tune,"All settings",()->openSection(null)));
        Panel.acts(this,box,acts,this::closePanel);open(box,null,Panel.BOTTOM,null);
    }
    private void movePage(int from,int to){desk.pages.add(to,desk.pages.remove(from));homeAt=to;saveDesk();homeChanged();}
    private void removePage(int page){
        new AlertDialog.Builder(this).setTitle("Remove this page?").setMessage("Its apps stay on the phone and in All apps. Widgets on it are removed.").setPositiveButton("Remove",(x,w)->{
            if(page>=desk.pages.size())return;for(Desk.Tile t:desk.pages.remove(page))board.delete(t.what);homeAt=page-1;saveDesk();homeChanged();}).setNegativeButton("Cancel",null).show();
    }
    void openSection(String name){options.section=name==null?-1:options.find(name);if(screen==OPTIONS)buildOptions();else show(OPTIONS);}
    void section(int n){options.section=n;optionsAt=0;optionsScroll=null;buildOptions();}

    // ---------------------------------------------------------------- menus and boxes over the screen
    Panel open(View box,Rect beside,int place,Runnable closed){
        closePanel();hideKeyboard();Panel p=new Panel(this,box,beside,place,closed);panel=p;bars();behind(View.IMPORTANT_FOR_ACCESSIBILITY_NO_HIDE_DESCENDANTS);p.open(root);return p;
    }
    void closePanel(){if(panel!=null)panel.close();}
    void panelClosed(Panel p){if(panel!=p)return;panel=null;bars();behind(View.IMPORTANT_FOR_ACCESSIBILITY_AUTO);ui.post(this::settle);}
    /** While a menu is open, TalkBack reads only the menu. */
    private void behind(int how){for(View v:new View[]{homePane,sidePane,drawerPane,optionsPane})if(v!=null)v.setImportantForAccessibility(how);}
    private static Rect where(View v){int[] at=new int[2];v.getLocationInWindow(at);return new Rect(at[0],at[1],at[0]+v.getWidth(),at[1]+v.getHeight());}
    void menu(String title,View beside,List<Panel.Act> acts){
        LinearLayout box=Panel.box(this,title);Panel.acts(this,box,acts,this::closePanel);open(box,where(beside),Panel.CENTRE,null);
    }

    // ---------------------------------------------------------------- holding and dragging
    private static final int DOCK=10,FOLDER=11,DOCK_FOLDER=12;
    /** What is under the finger after a long press, and where it came from. */
    private static final class Carry{String what;Desk.Tile tile;int from;boolean moving,told;View view;float x,y,grabX,grabY;Bitmap picture;ImageView ghost;int w=1,h=1;CellPage over;RectF cell;Desk.Tile onto;int col,row,dockAt=-1,bin=-1;}
    private Carry carry;private float nowX,nowY;private LinearLayout bin;private boolean turning;
    /** Shows the menu for something. Moving the finger before lifting it turns the menu into a drag. */
    boolean hold(View v,String what,Desk.Tile tile,int from){
        if(isFinishing()||isDestroyed()||carry!=null)return true;
        Rect menu=where(v);View pic=from==DRAWER&&v.getWidth()>d(150)&&v instanceof ViewGroup?((ViewGroup)v).getChildAt(0):v;Rect at=where(pic);Carry c=new Carry();c.what=what;c.tile=tile;c.from=from;c.view=v;if(tile!=null){c.w=tile.w;c.h=tile.h;}
        if(touching&&pic.getWidth()>0&&pic.getHeight()>0){
            try{c.picture=Bitmap.createBitmap(pic.getWidth(),pic.getHeight(),Bitmap.Config.ARGB_8888);pic.draw(new Canvas(c.picture));}catch(RuntimeException|OutOfMemoryError e){c.picture=null;}
            c.x=nowX;c.y=nowY;c.grabX=pic==v?nowX-at.left:at.width()/2f;c.grabY=pic==v?nowY-at.top:at.height()/2f;
            MotionEvent stop=MotionEvent.obtain(0,SystemClock.uptimeMillis(),MotionEvent.ACTION_CANCEL,nowX,nowY,0);super.dispatchTouchEvent(stop);stop.recycle();
            maySlide=false;sliding=false;if(speed!=null){speed.recycle();speed=null;}
            carry=c;
        }
        menuFor(c,menu);return true;
    }
    private void carried(int act){
        Carry c=carry;
        if(act==MotionEvent.ACTION_MOVE){
            if(!c.moving&&Math.hypot(nowX-c.x,nowY-c.y)>ViewConfiguration.get(this).getScaledTouchSlop()*1.5f&&c.picture!=null){
                if(mode==Modes.TEXT)return;
                if(locked||wide()||c.from==HOME&&homeAt<firstPage()){if(!c.told){c.told=true;say(locked?"Home is locked. Hold an empty area to unlock it.":wide()?"Use the whole screen, upright, to move things":"The Focus style keeps this page clear");}return;}
                lift(c);
            }
            if(c.moving)moved(c);
        }else if(act==MotionEvent.ACTION_UP)letGo(true);else if(act==MotionEvent.ACTION_CANCEL)letGo(false);
    }
    private void lift(Carry c){
        closePanel();c.moving=true;c.view.setAlpha(.25f);
        c.ghost=new ImageView(this);c.ghost.setImageBitmap(c.picture);root.addView(c.ghost,new FrameLayout.LayoutParams(c.picture.getWidth(),c.picture.getHeight()));c.ghost.setElevation(d(12));c.ghost.setAlpha(.94f);
        c.ghost.animate().scaleX(1.08f).scaleY(1.08f).setDuration(120).start();
        // Where to drop something to take it off Home
        bin=horiz();bin.setGravity(Gravity.CENTER);List<String> labels=new ArrayList<>();labels.add(c.from==DRAWER?"Cancel":"Remove");Item a=find(c.what);if(a!=null&&a.link==null&&!a.system())labels.add("Uninstall");
        for(String l:labels){TextView t=text(l,15,Color.WHITE,true);t.setGravity(Gravity.CENTER);t.setBackground(glass(0xB3101420,24,0x40FFFFFF));LinearLayout.LayoutParams q=new LinearLayout.LayoutParams(0,d(48),1);q.setMargins(d(5),0,d(5),0);bin.addView(t,q);}
        FrameLayout.LayoutParams q=new FrameLayout.LayoutParams(-1,-2,Gravity.TOP);q.setMargins(d(24),homePane.getPaddingTop(),d(24),0);root.addView(bin,q);bin.setAlpha(0);bin.animate().alpha(1).setDuration(150).start();
        if(screen==DRAWER)show(HOME);else if(screen==SIDE)show(HOME);
    }
    private void moved(Carry c){
        float left=nowX-c.grabX,top=nowY-c.grabY;c.ghost.setTranslationX(left);c.ghost.setTranslationY(top);
        int was=c.bin;c.bin=-1;c.dockAt=-1;c.onto=null;RectF cell=null;CellPage over=null;boolean join=false;
        for(int i=0;i<bin.getChildCount();i++)if(where(bin.getChildAt(i)).contains((int)nowX,(int)nowY))c.bin=i;
        if(was!=c.bin)for(int i=0;i<bin.getChildCount();i++)bin.getChildAt(i).setBackground(glass(i==c.bin?colour:0xB3101420,24,0x40FFFFFF));
        Rect box=where(homeBox),low=where(dock);
        if(c.bin<0&&dock.isShown()&&nowY>=low.top-d(14)&&!Desk.isCard(c.what)){
            c.dockAt=0;for(int i=0;i<dock.getChildCount();i++)if(where(dock.getChildAt(i)).exactCenterX()<nowX&&dock.getChildAt(i).isClickable())c.dockAt=i+1;
        }else if(c.bin<0&&homeAt<sheets.size()&&homeAt>=firstPage()){
            over=sheets.get(homeAt);float cw=over.cellW(),ch=over.cellH(),mx=left-box.left+c.picture.getWidth()/2f-over.getPaddingLeft(),my=top-box.top+c.picture.getHeight()/2f;
            c.col=Math.max(0,Math.min(desk.cols-c.w,Math.round(mx/cw-c.w/2f)));c.row=Math.max(0,Math.min(desk.rows-c.h,Math.round(my/ch-c.h/2f)));cell=over.rect(c.col,c.row,c.w,c.h);
            if(Desk.single(c.what)&&c.w*c.h==1){
                Desk.Tile t=desk.at(homeAt,c.col,c.row);
                if(t!=null&&t!=c.tile&&!Desk.isCard(t.what)&&!t.what.equals(c.what)){
                    // The middle of an app joins the two. Nearer its edge moves it aside.
                    boolean big=t.w*t.h>1;float dx=Math.abs(mx/cw-(t.x+t.w/2f)),dy=Math.abs(my/ch-(t.y+t.h/2f));
                    if(dx<(big?t.w*.45f:.3f)&&dy<(big?t.h*.45f:.34f)){join=true;c.onto=t;cell=over.rect(t.x,t.y,t.w,t.h);}
                }
            }
        }
        if(c.over!=null&&c.over!=over)c.over.mark(null,false);c.over=over;c.cell=cell;if(over!=null)over.mark(cell,join);
        dock.setBackground(c.dockAt>=0?glass(0x40FFFFFF,28,0x66FFFFFF):style==CARDS?glass(light?0x59FFFFFF:0x59101420,28,0x33FFFFFF):null);
        boolean edge=c.dockAt<0&&c.bin<0&&(nowX<d(26)&&homeAt>0||nowX>root.getWidth()-d(26)&&homeAt<sheets.size()-1);
        if(edge&&!turning){turning=true;ui.postDelayed(turn,480);}else if(!edge&&turning){turning=false;ui.removeCallbacks(turn);}
    }
    private final Runnable turn=()->{
        turning=false;if(carry==null||!carry.moving||screen!=HOME)return;
        int to=homeAt+(nowX<root.getWidth()/2f?-1:1);if(to<0||to>=sheets.size())return;
        root.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK);homePager.go(to,true);ui.postDelayed(()->{if(carry!=null&&carry.moving)moved(carry);},420);
    };
    /** The finger has lifted. Places what was being dragged, unless it was only being held. */
    private void letGo(boolean place){
        Carry c=carry;if(c==null)return;carry=null;touching=false;turning=false;ui.removeCallbacks(turn);
        if(!c.moving){settle();return;}
        if(c.over!=null)c.over.mark(null,false);
        if(bin!=null){root.removeView(bin);bin=null;}
        ImageView ghost=c.ghost;ghost.animate().alpha(0).scaleX(.9f).scaleY(.9f).setDuration(130).withEndAction(()->{if(ghost.getParent()!=null)((ViewGroup)ghost.getParent()).removeView(ghost);}).start();
        c.view.setAlpha(1);
        if(place)dropped(c);
        redrawLater=true;settle();ui.post(()->{if(!isDestroyed()&&dock!=null){palette(true);renderDock();}});
    }
    private void dropped(Carry c){
        if(c.bin==0){if(c.from!=DRAWER)take(c);return;}
        if(c.bin==1){Item a=find(c.what);if(a!=null)info(a,Intent.ACTION_DELETE);return;}
        if(c.dockAt>=0){
            List<String> next=Model.dockPut(c.from==DOCK_FOLDER?Model.dockRemove(pins(),c.what):pins(),c.what,c.dockAt);if(next==null){say("The dock is full. Take an app out of it first.");return;}
            if(c.from==HOME||c.from==FOLDER){desk.remove(c.what);desk.tidy();saveDesk();}
            save("pins",next);return;
        }
        if(c.cell==null)return;
        Desk.Tile on=c.onto;
        if(on!=null){if(!desk.join(c.what,on))return;}
        else{
            Desk.Tile t=c.tile;
            if(t==null){t=desk.exact(c.what);if(t==null){desk.remove(c.what);t=new Desk.Tile(c.what,0,0,1,1);}else{t.w=1;t.h=1;}}
            desk.put(t,homeAt,c.col,c.row);on=t;
        }
        if(c.from==DOCK||c.from==DOCK_FOLDER)save("pins",Model.dockRemove(pins(),c.what));
        desk.tidy();homeAt=Math.max(0,desk.pageOf(on));saveDesk();
    }
    private void take(Carry c){
        if(c.from==DOCK||c.from==DOCK_FOLDER){save("pins",Model.dockRemove(pins(),c.what));palette(true);renderDock();}
        else{desk.remove(c.what);board.delete(c.what);desk.tidy();homeAt=Math.min(homeAt,desk.pages.size()-1);saveDesk();}
    }

    // ---------------------------------------------------------------- one app
    static final class Cell{LinearLayout view;ImageView icon;TextClock day;TextView name;View note;Item item;}
    /** Notification marks on screen, each with the apps it stands for. */
    private final Map<View,Set<String>> marks=new WeakHashMap<>();
    private View mark(FrameLayout on){
        View m=new View(this);m.setBackground(glass(colour,7,0xE6FFFFFF));m.setVisibility(View.GONE);on.addView(m,new FrameLayout.LayoutParams(d(13),d(13),Gravity.TOP|Gravity.END));return m;
    }
    private void mark(View m,Set<String> pkgs){marks.put(m,pkgs);m.setVisibility(notes&&!Collections.disjoint(Dots.waiting,pkgs)?View.VISIBLE:View.GONE);}
    private void paintNotes(){for(Map.Entry<View,Set<String>> e:new ArrayList<>(marks.entrySet()))if(e.getKey()!=null)e.getKey().setVisibility(notes&&!Collections.disjoint(Dots.waiting,e.getValue())?View.VISIBLE:View.GONE);}
    Cell cell(boolean named,boolean wide){
        Cell c=new Cell();int size=iconPx();
        LinearLayout b=wide?horiz():column();c.view=b;
        if(wide){b.setPadding(d(8),d(6),d(8),d(6));b.setMinimumHeight(size+d(14));}
        else{b.setGravity(Gravity.CENTER_HORIZONTAL);b.setPadding(0,d(5),0,d(5));b.setMinimumHeight(size+(named?nameHeight()+d(8):d(10)));}
        FrameLayout frame=new FrameLayout(this);frame.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO_HIDE_DESCENDANTS);
        c.icon=new ImageView(this);c.icon.setScaleType(ImageView.ScaleType.FIT_CENTER);frame.addView(c.icon,new FrameLayout.LayoutParams(size,size));
        c.day=new TextClock(this);c.day.setFormat12Hour("d");c.day.setFormat24Hour("d");c.day.setTextSize(android.util.TypedValue.COMPLEX_UNIT_PX,size*.42f);
        c.day.setTypeface(Typeface.create("sans-serif-medium",Typeface.NORMAL));c.day.setIncludeFontPadding(false);c.day.setGravity(Gravity.CENTER);c.day.setVisibility(View.GONE);
        FrameLayout.LayoutParams p=new FrameLayout.LayoutParams(size,Math.round(size*.62f));p.topMargin=Math.round(size*.32f);frame.addView(c.day,p);
        c.note=mark(frame);b.addView(frame,new LinearLayout.LayoutParams(size,size));
        if(named||wide){
            c.name=text("",wide?16:NAME_SP[nameSize],ink,false);c.name.setMaxLines(1);c.name.setEllipsize(TextUtils.TruncateAt.END);
            if(onPicture)shade(c.name);
            if(wide){LinearLayout.LayoutParams n=new LinearLayout.LayoutParams(0,-2,1);n.setMarginStart(d(16));b.addView(c.name,n);}
            else{c.name.setGravity(Gravity.CENTER);add(b,c.name,5);}
        }
        b.setBackground(pressable(null,18));b.setFocusable(true);
        b.setOnClickListener(v->{if(c.item!=null)launch(c.item,c.icon);});
        b.setOnLongClickListener(v->c.item==null||hold(v,c.item.id,null,DRAWER));springy(b);
        return c;
    }
    void bind(Cell c,Item a){
        c.item=a;setIcon(c.icon,a);if(c.name!=null)c.name.setText(a.title);
        boolean day=look!=PACK&&own(a)!=0&&"calendar".equals(kind(a));c.day.setVisibility(day?View.VISIBLE:View.GONE);
        if(day)c.day.setTextColor(look==IconSet.TINTED?Tones.mix(colour,Color.BLACK,.35f):0xFF1D2740);
        c.view.setContentDescription(a.title);mark(c.note,Collections.singleton(a.link!=null?"":a.cn.getPackageName()));
    }
    private boolean usedChanged;
    private final Runnable refreshUsage=new Runnable(){
        public void run(){
            if(isDestroyed()||root==null)return;
            if(touching||sliding||slide!=null||pager!=null&&!pager.still()||homePager!=null&&!homePager.still()){ui.postDelayed(this,180);return;}
            if(sort==1||suggest)renderDrawer();
            if(mode!=Modes.CLASSIC)homeChanged();
        }
    };
    /** Opens an app, growing from where it was tapped. */
    void launch(Item a,View from){
        Rect bounds=null;
        if(from!=null&&from.isShown()&&from.getWidth()>0&&from.getHeight()>0){
            int[] at=new int[2];from.getLocationOnScreen(at);
            bounds=new Rect(at[0],at[1],at[0]+from.getWidth(),at[1]+from.getHeight());
        }
        // On Android 12 and newer, allow the OS to coordinate app launch /
        // splash and gesture navigation; clip-reveal competes with that.
        Bundle options=Build.VERSION.SDK_INT<31&&bounds!=null&&ValueAnimator.areAnimatorsEnabled()
            ?ActivityOptions.makeScaleUpAnimation(from,0,0,from.getWidth(),from.getHeight()).toBundle():null;
        if(screen==DRAWER)hideKeyboard();
        try{
            if(a.link!=null){getSystemService(LauncherApps.class).startShortcut(a.cn.getPackageName(),a.link,bounds,options,android.os.Process.myUserHandle());return;}
            Intent i=new Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER).setComponent(a.cn);
            if(bounds!=null)i.setSourceBounds(bounds);
            i.setFlags(Intent.FLAG_ACTIVITY_NEW_TASK|Intent.FLAG_ACTIVITY_RESET_TASK_IF_NEEDED);startActivity(i,options);
            SharedPreferences count=getSharedPreferences("used",MODE_PRIVATE);count.edit().putInt(a.id,(int)Math.min(Integer.MAX_VALUE,(long)count.getInt(a.id,0)+1)).apply();usedChanged=true;
        }catch(ActivityNotFoundException|SecurityException|IllegalStateException ex){say(a.link!=null?"This shortcut needs Glass Home to be your Home app, or has been removed":"App is no longer available");refresh();}
    }
    private Drawable linkIcon(Item a){
        LauncherApps la=getSystemService(LauncherApps.class);if(la==null||!la.hasShortcutHostPermission())return null;
        LauncherApps.ShortcutQuery q=new LauncherApps.ShortcutQuery().setPackage(a.cn.getPackageName()).setShortcutIds(Collections.singletonList(a.link))
            .setQueryFlags(LauncherApps.ShortcutQuery.FLAG_MATCH_PINNED|LauncherApps.ShortcutQuery.FLAG_MATCH_DYNAMIC|LauncherApps.ShortcutQuery.FLAG_MATCH_MANIFEST);
        List<ShortcutInfo> found=la.getShortcuts(q,android.os.Process.myUserHandle());
        return found==null||found.isEmpty()?null:la.getShortcutIconDrawable(found.get(0),getResources().getDisplayMetrics().densityDpi);
    }
    private interface Shortcuts{void ready(List<ShortcutInfo> list,List<Drawable> icons);}
    /** What an app offers when held, such as "New message". Android gives this only to the phone's chosen Home app. */
    private void shortcuts(String pkg,int max,Shortcuts then){
        work(()->{
            List<ShortcutInfo> list=new ArrayList<>();List<Drawable> icons=new ArrayList<>();
            try{
                LauncherApps la=getSystemService(LauncherApps.class);if(la==null||!la.hasShortcutHostPermission())return;
                List<ShortcutInfo> all=la.getShortcuts(new LauncherApps.ShortcutQuery().setPackage(pkg).setQueryFlags(LauncherApps.ShortcutQuery.FLAG_MATCH_DYNAMIC|LauncherApps.ShortcutQuery.FLAG_MATCH_MANIFEST),android.os.Process.myUserHandle());
                if(all==null)return;all=new ArrayList<>(all);all.sort((a,b)->a.isDeclaredInManifest()!=b.isDeclaredInManifest()?a.isDeclaredInManifest()?-1:1:a.getRank()-b.getRank());
                for(ShortcutInfo s:all){if(!s.isEnabled()||s.getShortLabel()==null||list.size()>=max)continue;list.add(s);Drawable d=la.getShortcutIconDrawable(s,getResources().getDisplayMetrics().densityDpi);icons.add(d==null?getDrawable(R.drawable.ic_apps):d);}
            }catch(RuntimeException ignored){return;}
            if(!list.isEmpty())ui.post(()->{if(!isDestroyed())then.ready(list,icons);});
        });
    }
    private void startShortcut(ShortcutInfo s){
        try{getSystemService(LauncherApps.class).startShortcut(s,null,null);}catch(ActivityNotFoundException|SecurityException|IllegalStateException e){say("This shortcut is not available");}
    }
    /** An app given more than one cell: its icon and name on glass, with its own shortcuts when there is room. */
    private View bigApp(Item a,Desk.Tile t,int w,int h){
        boolean flat=w>h*1.25f;LinearLayout b=flat?horiz():column();b.setGravity(Gravity.CENTER);b.setPadding(d(10),d(6),d(10),d(6));b.setBackground(pressable(glass(light?0x8CFFFFFF:0x8C101420,26,0x33FFFFFF),26));
        int on=light?0xFF1B1D2A:Color.WHITE,size=Math.min(d(84),Math.round(Math.min(w,h)*(t.w>1&&t.h>1?.46f:.62f)));
        ImageView i=new ImageView(this);i.setScaleType(ImageView.ScaleType.FIT_CENTER);setIcon(i,a,size);FrameLayout frame=new FrameLayout(this);frame.addView(i,new FrameLayout.LayoutParams(size,size));mark(mark(frame),Collections.singleton(a.cn.getPackageName()));
        b.addView(frame,new LinearLayout.LayoutParams(size,size));TextView n=text(a.title,14,on,true);n.setMaxLines(flat?2:1);n.setEllipsize(TextUtils.TruncateAt.END);
        if(flat){LinearLayout.LayoutParams q=new LinearLayout.LayoutParams(0,-2,1);q.setMarginStart(d(10));b.addView(n,q);}else{n.setGravity(Gravity.CENTER);add(b,n,6);}
        if(t.w>1&&t.h>1&&a.link==null){
            LinearLayout quick=horiz();quick.setGravity(Gravity.CENTER);b.addView(quick,new LinearLayout.LayoutParams(-1,-2));
            shortcuts(a.cn.getPackageName(),3,(list,icons)->{
                for(int k=0;k<list.size();k++){
                    final ShortcutInfo s=list.get(k);ImageView v=new ImageView(this);v.setImageDrawable(icons.get(k));v.setScaleType(ImageView.ScaleType.FIT_CENTER);v.setPadding(d(4),d(4),d(4),d(4));v.setContentDescription(s.getShortLabel());v.setBackground(pressable(null,20));
                    v.setOnClickListener(x->startShortcut(s));v.setOnLongClickListener(x->hold(b,t.what,t,HOME));LinearLayout.LayoutParams q=new LinearLayout.LayoutParams(d(40),d(40));q.setMargins(d(3),d(6),d(3),0);quick.addView(v,q);
                }
            });
        }
        b.setContentDescription(a.title);b.setFocusable(true);b.setOnClickListener(v->launch(a,i));b.setOnLongClickListener(v->hold(v,t.what,t,HOME));springy(b);return b;
    }

    // ---------------------------------------------------------------- what can be done with something held
    private void menuFor(Carry c,Rect at){
        List<Panel.Act> acts=new ArrayList<>();Item a=Desk.isCard(c.what)||Model.isFolder(c.what)?null:find(c.what);boolean folder=Model.isFolder(c.what),card=Desk.isCard(c.what);
        LinearLayout box=Panel.box(this,a!=null?a.title:folder?Model.folderName(c.what):"Widget"),quick=column();box.addView(quick);
        if(c.from==DRAWER&&a!=null){
            boolean there=desk.has(a.id),docked=pins().contains(a.id);
            if(!docked()&&a.link==null){
                List<String> favs=favs();int at0=favs.indexOf(a.id);
                acts.add(new Panel.Act(R.drawable.ic_star,at0<0?"Add to favourites":"Not a favourite",()->{if(at0<0)favs.add(a.id);else favs.remove(at0);save("favs",favs);say(at0<0?"Added to favourites":"Removed from favourites");homeChanged();}));
                if(at0>0)acts.add(new Panel.Act(R.drawable.ic_up,"Move up",()->{Collections.swap(favs,at0,at0-1);save("favs",favs);homeChanged();}));
            }
            if(mode!=Modes.TEXT)acts.add(new Panel.Act(there?R.drawable.ic_remove:R.drawable.ic_home,there?"Remove from Home":"Add to Home",()->{if(there){desk.remove(a.id);desk.tidy();saveDesk();say("Removed from Home");homeChanged();}else{int p=desk.place(new Desk.Tile(a.id,0,0,1,1),firstPage());saveDesk();say("Added to Home, page "+(p+1));homeChanged();}}));
            if(docked())acts.add(new Panel.Act(R.drawable.ic_dock,docked?"Remove from dock":"Add to dock",()->toDock(a.id)));
        }else{
            if(folder)acts.add(new Panel.Act(R.drawable.ic_apps,"Add apps",()->fillFolder(c.what)));
            if(folder)acts.add(new Panel.Act(R.drawable.ic_edit,"Rename",()->showFolder(c.what,true)));
            if(c.tile!=null&&!locked&&!wide())acts.add(new Panel.Act(R.drawable.ic_size,"Size",()->sizes(c.tile)));
            if(!card&&docked()&&c.from!=DOCK&&c.from!=DOCK_FOLDER)acts.add(new Panel.Act(R.drawable.ic_dock,"Move to dock",()->{
                List<String> next=Model.dockPut(pins(),c.what,Model.MAX_DOCK);if(next==null){say("The dock is full. Take an app out of it first.");return;}
                desk.remove(c.what);desk.tidy();saveDesk();save("pins",next);homeChanged();}));
            if(card){board.setUpAct(c.what,acts);if(!c.what.equals("c:clock"))acts.add(new Panel.Act(R.drawable.ic_widget,"Move to widget page",()->board.toPage(c.what)));}
            acts.add(new Panel.Act(R.drawable.ic_remove,c.from==FOLDER||c.from==DOCK_FOLDER?"Take out":"Remove",()->{
                if(c.from==FOLDER||c.from==DOCK_FOLDER){desk.remove(c.what);save("pins",Model.dockRemove(pins(),c.what));desk.place(new Desk.Tile(c.what,0,0,1,1),Math.max(firstPage(),Math.min(homeAt,desk.pages.size()-1)));saveDesk();}else take(c);
                homeChanged();}));
        }
        if(a!=null&&a.link==null){
            acts.add(new Panel.Act(R.drawable.ic_edit,"Edit",()->edit(a)));
            if(c.from==DRAWER)acts.add(new Panel.Act(R.drawable.ic_hide,"Hide",()->hide(a)));
            acts.add(new Panel.Act(R.drawable.ic_info,"App info",()->info(a,Settings.ACTION_APPLICATION_DETAILS_SETTINGS)));
            if(!a.system())acts.add(new Panel.Act(R.drawable.ic_delete,"Uninstall",()->info(a,Intent.ACTION_DELETE)));
        }
        Panel.acts(this,box,acts,this::closePanel);Panel p=open(box,at,Panel.CENTRE,null);
        if(a!=null&&a.link==null)shortcuts(a.cn.getPackageName(),4,(list,icons)->{
            if(panel!=p)return;plain();
            for(int i=0;i<list.size();i++){final ShortcutInfo s=list.get(i);quick.addView(Panel.line(this,icons.get(i),30,String.valueOf(s.getShortLabel()),null,()->{closePanel();startShortcut(s);}));}
        });
    }
    private void toDock(String id){
        List<String> dock=pins();if(dock.contains(id)){save("pins",Model.dockRemove(dock,id));say("Removed from the dock");homeChanged();return;}
        List<String> next=Model.dockPut(dock,id,Model.MAX_DOCK);if(next==null){say("The dock is full. Take an app out of it first.");return;}
        save("pins",next);say("Added to the dock");homeChanged();
    }
    /** Changes how many cells something covers, and shows it straight away. */
    private void sizes(Desk.Tile t){
        int page=desk.pageOf(t);if(page<0)return;boolean card=Desk.isCard(t.what),folder=Model.isFolder(t.what);int maxW=card||folder?desk.cols:2,maxH=card?desk.rows:folder?4:2;
        LinearLayout box=Panel.box(this,"Size");TextView now=text(t.w+" × "+t.h,26,ink,true);now.setGravity(Gravity.CENTER);add(box,now,0);
        TextView note=text("Across × down. Other things on the page move to make room.",13,sub,false);note.setGravity(Gravity.CENTER);add(box,note,2);
        String[] names={"Narrower","Wider","Shorter","Taller"};int[][] by={{-1,0},{1,0},{0,-1},{0,1}};
        for(int r=0;r<2;r++){
            LinearLayout row=horiz();
            for(int k=r*2;k<r*2+2;k++){
                final int[] b=by[k];split(row,button(names[k],()->{
                    int w=Math.max(1,Math.min(maxW,t.w+b[0])),h=Math.max(1,Math.min(maxH,t.h+b[1]));if(w==t.w&&h==t.h){say("That is as far as it goes");return;}
                    desk.size(t,w,h);saveDesk();homeAt=desk.pageOf(t);renderDesk();plain();now.setText(t.w+" × "+t.h);
                }));
            }
            add(box,row,8);
        }
        add(box,pick("Done",true,this::closePanel),10);
        Panel p=open(box,null,t.y+t.h/2f>desk.rows/2f?Panel.TOP:Panel.BOTTOM,()->{desk.tidy();saveDesk();redrawLater=true;});p.setBackgroundColor(0x14000000);
    }
    private static final String[] ICON_KINDS={"phone","messages","contacts","camera","gallery","clock","calendar","calculator","files","settings","mail","browser","music","weather","recorder"};
    /** An app's own name and icon, as shown here only. */
    private void edit(Item a){
        LinearLayout box=Panel.page(this,"Edit "+a.title);EditText name=field("Name");name.setText(a.title);name.setFilters(new InputFilter[]{new InputFilter.LengthFilter(40)});add(box,name,2);
        TextView t=text("Icon",14,sub,true);t.setPadding(d(8),d(12),0,d(2));box.addView(t);
        String[] chosen={edits.getString("icon:"+a.id,"")};List<View> tiles=new ArrayList<>();List<String> kinds=new ArrayList<>(Arrays.asList("","original"));kinds.addAll(Arrays.asList(ICON_KINDS));
        for(String k:kinds){
            LinearLayout b=column();b.setGravity(Gravity.CENTER);b.setPadding(d(4),d(6),d(4),d(6));b.setTag(k);ImageView i=new ImageView(this);i.setScaleType(ImageView.ScaleType.FIT_CENTER);
            if(k.isEmpty()||k.equals("original"))try{i.setImageDrawable(getPackageManager().getActivityIcon(a.cn));}catch(PackageManager.NameNotFoundException ignored){}
            else i.setImageBitmap(IconSet.cut(getDrawable(IconSet.drawable(k)),true,d(44),shape,look==IconSet.TINTED,colour));
            b.addView(i,new LinearLayout.LayoutParams(d(44),d(44)));String label=k.isEmpty()?"Usual":k.equals("original")?"Original":k.substring(0,1).toUpperCase(Locale.ROOT)+k.substring(1);
            TextView n=text(label,11,ink,false);n.setMaxLines(1);n.setGravity(Gravity.CENTER);add(b,n,3);b.setContentDescription(label+" icon");b.setFocusable(true);
            b.setBackground(k.equals(chosen[0])?glass(alpha(colour,0x40),16,colour):null);
            b.setOnClickListener(v->{chosen[0]=k;for(View x:tiles)x.setBackground(x.getTag().equals(k)?glass(alpha(colour,0x40),16,colour):null);});tiles.add(b);
        }
        ScrollView s=new ScrollView(this);s.addView(rows(tiles,5));box.addView(s,new LinearLayout.LayoutParams(-1,0,1));
        LinearLayout row=horiz();split(row,button("Reset",()->{edits.edit().remove("name:"+a.id).remove("icon:"+a.id).apply();closePanel();packagesChanged=true;refresh();}));
        split(row,pick("Save",true,()->{
            SharedPreferences.Editor e=edits.edit();String now=name.getText().toString().trim();if(!now.isEmpty()&&!now.equals(a.title))e.putString("name:"+a.id,now);
            if(chosen[0].isEmpty())e.remove("icon:"+a.id);else e.putString("icon:"+a.id,chosen[0]);e.apply();closePanel();packagesChanged=true;refresh();}));
        add(box,row,10);open(box,null,Panel.TALL,null);
    }
    void info(Item a,String action){
        try{startActivity(new Intent(action,android.net.Uri.fromParts("package",a.cn.getPackageName(),null)));}
        catch(ActivityNotFoundException|SecurityException ignored){Toast.makeText(this,"Not available for this app",Toast.LENGTH_SHORT).show();}
    }
    List<String> pins(){return saved("pins");}
    List<String> saved(String key){String all=prefs.getString(key,"");return all.isEmpty()?new ArrayList<>():new ArrayList<>(Arrays.asList(all.split("\n")));}
    void save(String key,List<String> ids){prefs.edit().putString(key,String.join("\n",ids)).apply();}
    void say(String message){Toast.makeText(this,message,Toast.LENGTH_SHORT).show();}
    private void hide(Item a){
        List<String> hidden=saved("hidden");if(!hidden.contains(a.id))hidden.add(a.id);save("hidden",hidden);renderDrawer();
        say("Hidden. Find it in settings, under Hidden apps.");
    }


    // ---------------------------------------------------------------- folders
    /** A folder in one cell, or a larger one whose apps open straight away. */
    private View folderTile(String entry,Desk.Tile t,int w,int h){
        String name=Model.folderName(entry);List<Item> inside=find(Model.folderApps(entry));boolean big=t!=null&&t.w*t.h>1,named=names&&t!=null;
        LinearLayout b=column();b.setGravity(Gravity.CENTER);Set<String> pkgs=new HashSet<>();for(Item a:inside)pkgs.add(a.cn.getPackageName());
        View.OnLongClickListener held=v->hold(b,entry,t,t==null?DOCK:HOME);
        if(big){
            int cols=t.w==1?1:Math.round(t.w*1.5f),rows=t.h==1?1:Math.round(t.h*1.5f),tall=h-(named?nameHeight():0),slots=cols*rows;boolean more=inside.size()>slots;
            int size=Math.min(iconPx(),Math.min((w-d(16))/cols,(tall-d(12))/rows)-d(7));
            LinearLayout glass=column();glass.setGravity(Gravity.CENTER);glass.setBackground(glass(light?0x8CFFFFFF:0x8C101420,26,0x33FFFFFF));glass.setPadding(d(8),d(6),d(8),d(6));
            for(int r=0;r<rows;r++){
                LinearLayout row=horiz();row.setGravity(Gravity.CENTER);
                for(int c=0;c<cols;c++){
                    int n=r*cols+c;FrameLayout f=new FrameLayout(this);
                    if(more&&n==slots-1){TextView x=text("+"+(inside.size()-n),14,light?0xFF1B1D2A:Color.WHITE,true);x.setGravity(Gravity.CENTER);x.setBackground(pressable(glass(0x33FFFFFF,size/getResources().getDisplayMetrics().density/2,0),size));x.setContentDescription("Open "+name+" folder");x.setOnClickListener(v->showFolder(entry,false));x.setOnLongClickListener(held);f.addView(x,new FrameLayout.LayoutParams(size,size,Gravity.CENTER));}
                    else if(n<inside.size()){Item a=inside.get(n);ImageView i=new ImageView(this);i.setScaleType(ImageView.ScaleType.FIT_CENTER);setIcon(i,a,size);i.setContentDescription(a.title);i.setOnClickListener(v->launch(a,v));i.setOnLongClickListener(held);springy(i);f.addView(i,new FrameLayout.LayoutParams(size,size,Gravity.CENTER));}
                    row.addView(f,new LinearLayout.LayoutParams(0,-1,1));
                }
                glass.addView(row,new LinearLayout.LayoutParams(-1,0,1));
            }
            b.addView(glass,new LinearLayout.LayoutParams(-1,0,1));
        }else{
            int size=iconPx(),small=Math.round(size*.33f),gap=d(2);FrameLayout frame=new FrameLayout(this);
            LinearLayout disc=column();disc.setGravity(Gravity.CENTER);disc.setBackground(glass(light?0xB3FFFFFF:0xB3181D2B,size/getResources().getDisplayMetrics().density*(shape==0?.5f:.27f),0));
            for(int r=0;r<2;r++){
                LinearLayout row=horiz();
                for(int c=0;c<2;c++){
                    int n=r*2+c;LinearLayout.LayoutParams p=new LinearLayout.LayoutParams(small,small);p.setMargins(gap/2,gap/2,gap/2,gap/2);
                    if(n<inside.size()){ImageView i=new ImageView(this);i.setScaleType(ImageView.ScaleType.FIT_CENTER);setIcon(i,inside.get(n));row.addView(i,p);}else row.addView(new View(this),p);
                }
                disc.addView(row,new LinearLayout.LayoutParams(-2,-2));
            }
            disc.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO_HIDE_DESCENDANTS);
            frame.addView(disc,new FrameLayout.LayoutParams(size,size));mark(mark(frame),pkgs);b.addView(frame,new LinearLayout.LayoutParams(size,size));
            b.setMinimumHeight(size+(named?nameHeight()+d(8):d(10)));springy(b);
        }
        if(named){TextView label=text(name,NAME_SP[nameSize],ink,false);label.setMaxLines(1);label.setEllipsize(TextUtils.TruncateAt.END);label.setGravity(Gravity.CENTER);shade(label);add(b,label,big?3:5);}
        b.setBackground(big?null:pressable(null,18));
        b.setContentDescription(name+" folder, "+inside.size()+" apps");b.setFocusable(true);
        b.setOnClickListener(v->showFolder(entry,false));b.setOnLongClickListener(held);
        return b;
    }
    /** Swaps a folder for a changed one, on Home or in the dock. */
    private void replaceFolder(String old,String now){
        Desk.Tile t=desk.exact(old);if(t!=null){t.what=now;saveDesk();}
        List<String> dock=pins();int at=dock.indexOf(old);if(at>=0){dock.set(at,now);save("pins",dock);}
        redrawLater=true;
    }
    private void fillFolder(String entry){
        Set<String> there=new HashSet<>(Model.folderApps(entry));
        new Picker(this,"Add apps to "+Model.folderName(entry),"Add",there,chosen->{
            if(chosen.isEmpty())return;List<String> in=Model.folderApps(entry);in.addAll(chosen);
            // An app moves here from wherever else it was on Home.
            for(String id:chosen)desk.remove(id);replaceFolder(entry,Model.folder(Model.folderName(entry),in));desk.tidy();homeAt=Math.min(homeAt,desk.pages.size()-1);saveDesk();homeChanged();
        });
    }
    private void showFolder(String entry,boolean rename){
        LinearLayout body=Panel.box(this,null);body.setPadding(d(16),d(12),d(16),d(14));boolean docked=desk.exact(entry)==null;
        EditText name=field("Folder name");name.setText(Model.folderName(entry));name.setTextSize(20);name.setBackground(null);name.setPadding(d(4),0,d(4),0);
        name.setFilters(new InputFilter[]{new InputFilter.LengthFilter(30)});add(body,name,0);
        List<View> tiles=new ArrayList<>();int cols=wide()?6:4;
        for(Item a:find(Model.folderApps(entry))){
            Cell c=cell(true,false);bind(c,a);c.view.setOnClickListener(w->{closePanel();launch(a,null);});
            c.view.setOnLongClickListener(w->hold(w,a.id,null,docked?DOCK_FOLDER:FOLDER));tiles.add(c.view);
        }
        ScrollView scroll=new ScrollView(this);scroll.addView(rows(tiles,cols));body.addView(scroll,new LinearLayout.LayoutParams(-1,-2,1));
        String[] now={entry};add(body,button("Add apps",()->{closePanel();fillFolder(now[0]);}),8);
        open(body,null,Panel.CENTRE,()->{
            String called=name.getText().toString();if(!called.trim().equals(Model.folderName(entry))){now[0]=Model.folder(called,Model.folderApps(entry));replaceFolder(entry,now[0]);}
        });
        if(rename){name.selectAll();name.requestFocus();name.postDelayed(()->{InputMethodManager m=getSystemService(InputMethodManager.class);if(m!=null&&name.isAttachedToWindow())m.showSoftInput(name,InputMethodManager.SHOW_IMPLICIT);},150);}
    }

    // ---------------------------------------------------------------- all apps
    void header(LinearLayout p,String title){
        LinearLayout row=horiz();row.addView(text(title,25,ink,true),new LinearLayout.LayoutParams(0,-2,1));
        row.addView(button("Home",()->show(HOME)),new LinearLayout.LayoutParams(d(82),-2));add(p,row,0);
    }
    private void buildDrawer(){
        palette(false);
        boolean paged=drawerStyle==PAGES;
        LinearLayout p=pane(true,paged?0:16);p.setClickable(true);pager=null;pagesBox=null;pagedGrid=null;dotStrip=null;drawerScroll=false;pagesShown="";
        if(paged)palette(true);
        // Pages sit on a dark glass layer, so the wallpaper glows through.
        p.setBackground(paged?new ColorDrawable(alpha(Tones.mix(colour,0xFF12141E,.90f),0xD9)):glass(surface,0,0));
        if(paged){
            LinearLayout top=horiz();result=text("",14,sub,true);top.addView(result,new LinearLayout.LayoutParams(0,-2,1));
            ImageView more=new ImageView(this);more.setImageResource(R.drawable.ic_tune);more.setColorFilter(Color.WHITE);more.setScaleType(ImageView.ScaleType.CENTER);more.setBackground(pressable(null,24));
            more.setContentDescription("All apps settings");more.setOnClickListener(v->openSection("All apps"));top.addView(more,new LinearLayout.LayoutParams(d(48),d(48)));p.setContentDescription("All apps");addEdge(p,top,0);
        }else{header(p,"All apps");result=text("",13,sub,true);add(p,result,8);}
        suggested=column();if(paged)addEdge(p,suggested,0);else add(p,suggested,0);
        if(drawerStyle==LETTERS){ListView l=new ListView(this);l.setDivider(null);drawerGrid=l;}
        else{GridView g=new GridView(this);g.setNumColumns(gridColumns());g.setVerticalSpacing(d(drawerStyle==GROUPS?10:2));g.setHorizontalSpacing(d(drawerStyle==GROUPS?10:3));drawerGrid=g;}
        drawerGrid.setClipToPadding(false);drawerGrid.setPadding(0,d(8),0,0);drawerGrid.setVerticalScrollBarEnabled(false);drawerGrid.setSelector(new ColorDrawable(Color.TRANSPARENT));
        drawerAdapter=new DrawerAdapter();drawerGrid.setAdapter(drawerAdapter);
        letters=new AlphabetBar(this,sub,accent,android.util.TypedValue.applyDimension(android.util.TypedValue.COMPLEX_UNIT_SP,11,getResources().getDisplayMetrics()),n->{if(n<letterStarts.size())drawerGrid.setSelection(letterStarts.get(n));});
        LinearLayout both=horiz();both.addView(drawerGrid,new LinearLayout.LayoutParams(0,-1,1));both.addView(letters,new LinearLayout.LayoutParams(d(26),-1));
        if(paged){
            pagesBox=new FrameLayout(this);p.addView(pagesBox,new LinearLayout.LayoutParams(-1,0,1));
            drawerGrid.setContentDescription("Scrollable app results");pagedGrid=both;pagesBox.addView(both,new FrameLayout.LayoutParams(-1,-1));both.setVisibility(View.GONE);
            pagesBox.addOnLayoutChangeListener((v,l,t,r,b,ol,ot,or,ob)->{if(b-t!=ob-ot||r-l!=or-ol)v.post(()->{if(pagesBox==v)renderPages();});});
            dots=horiz();dots.setGravity(Gravity.CENTER);dots.setMinimumHeight(d(28));
            dotStrip=new HorizontalScrollView(this);dotStrip.setHorizontalScrollBarEnabled(false);dotStrip.setFillViewport(true);
            dotStrip.addView(dots,new FrameLayout.LayoutParams(-2,-2));add(p,dotStrip,2);
        }else p.addView(both,new LinearLayout.LayoutParams(-1,0,1));
        search=field("Search installed apps");
        search.setText(drawerQuery);search.setSelection(search.length());
        search.setImeOptions(EditorInfo.IME_ACTION_GO);search.setInputType(android.text.InputType.TYPE_CLASS_TEXT);search.setSingleLine(true);search.setPadding(d(17),0,d(14),0);
        search.setMinHeight(d(53));search.setBackground(paged?glass(0x40000000,26,0x40FFFFFF):glass(panelFill,26,edge));
        if(paged){search.setHint("Search");search.setGravity(Gravity.CENTER);LinearLayout.LayoutParams q=new LinearLayout.LayoutParams(-1,-2);q.setMargins(d(52),d(6),d(52),0);p.addView(search,q);}else add(p,search,8);
        search.setOnEditorActionListener((v,id,event)->{
            if(id!=EditorInfo.IME_ACTION_GO||search.length()==0)return false;
            if(drawerAdapter.shown.isEmpty()){say("No installed app matches. Choose Search the web to search online.");return true;}launch(drawerAdapter.shown.get(0),null);return true;
        });
        search.setOnFocusChangeListener((v,on)->ui.post(()->{if(!isDestroyed()&&search==v)renderDrawer();}));
        search.addTextChangedListener(new TextWatcher(){
            public void beforeTextChanged(CharSequence s,int start,int count,int after){}
            public void onTextChanged(CharSequence s,int start,int before,int count){drawerQuery=s.toString();renderDrawer();}
            public void afterTextChanged(Editable s){}
        });
        drawerPane=p;root.addView(p,new FrameLayout.LayoutParams(-1,-1));renderDrawer();
    }
    /** Lays the apps out page by page, as many rows as fit. */
    private void renderPages(){
        if(pagesBox==null||isDestroyed()||pagesBox.getHeight()<=0)return;
        // Keep complete cells. The IME shrinks the viewport, so switch to a
        // recycling, vertically scrollable grid rather than forcing two rows.
        int label=Math.round(TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_SP,NAME_SP[nameSize]*1.5f,getResources().getDisplayMetrics()));
        int rowPixels=iconPx()+label+d(24);
        int rows=Model.drawerRows(pagesBox.getHeight(),rowPixels);
        boolean compact=Model.drawerUsesScroll(search.hasFocus(),search.length()>0,pagesBox.getHeight(),rowPixels);
        if(compact!=drawerScroll){drawerScroll=compact;pagesShown="";drawerGrid.setSelection(0);}
        pagedGrid.setVisibility(compact?View.VISIBLE:View.GONE);
        // Keep the indicator's height reserved to prevent a layout oscillation
        // at the one-row threshold, while not displaying inactive page dots.
        dotStrip.setVisibility(compact?View.INVISIBLE:View.VISIBLE);
        if(pager!=null)pager.setVisibility(compact?View.GONE:View.VISIBLE);
        if(compact)return;
        List<Item> shown=drawerAdapter.shown;int cols=Model.cols(layout),per=cols*rows;
        StringBuilder sign=new StringBuilder().append(cols).append('x').append(rows).append('x').append(pagesBox.getWidth());for(Item a:shown)sign.append('|').append(a.title.length()).append(':').append(a.title).append(iconKey(a,0));
        if(sign.toString().equals(pagesShown))return;
        int at=pager!=null&&search.length()==0?pager.page():0;pagesShown=sign.toString();palette(true);
        Pager next=new Pager(this,this::paintDots);next.style(effect,PACE[pace]);int count=Math.max(1,(shown.size()+per-1)/per);
        for(int n=0;n<count;n++){
            CellPage sheet=new CellPage(this,cols,rows);
            for(int i=n*per;i<Math.min(shown.size(),(n+1)*per);i++){Cell c=cell(true,false);c.view.setGravity(Gravity.CENTER);bind(c,shown.get(i));sheet.put(c.view,i%per%cols,i%per/cols,1,1);}
            next.addView(sheet,new ViewGroup.LayoutParams(-1,-1));
        }
        if(pager!=null)pagesBox.removeView(pager);pager=next;pagesBox.addView(next,new FrameLayout.LayoutParams(-1,-1));
        dots.removeAllViews();
        for(int n=0;n<count&&count>1;n++){final int to=n;View dot=new View(this);FrameLayout hit=new FrameLayout(this);hit.addView(dot,new FrameLayout.LayoutParams(d(8),d(8),Gravity.CENTER));hit.setContentDescription("Page "+(n+1)+" of "+count);hit.setOnClickListener(v->pager.go(to,true));dots.addView(hit,new LinearLayout.LayoutParams(d(20),d(28)));}
        next.go(Math.min(at,count-1),false);
    }
    private void paintDots(int page){
        if(dots==null)return;
        for(int i=0;i<dots.getChildCount();i++)((ViewGroup)dots.getChildAt(i)).getChildAt(0).setBackground(glass(i==page?0xFFFFFFFF:0x66FFFFFF,4,0));
        if(dotStrip!=null&&page>=0&&page<dots.getChildCount()){
            View hit=dots.getChildAt(page);HorizontalScrollView strip=dotStrip;
            strip.post(()->{if(dotStrip==strip&&hit.getParent()==dots)strip.smoothScrollTo(Math.max(0,hit.getLeft()-strip.getWidth()/2+hit.getWidth()/2),0);});
        }
    }
    private int gridColumns(){
        if(drawerStyle==GROUPS&&(search==null||search.length()==0))return getResources().getConfiguration().orientation==Configuration.ORIENTATION_LANDSCAPE?4:2;
        return drawerStyle==LIST?1:drawerStyle==COMPACT?Math.min(6,Model.cols(layout)+1):Model.cols(layout);
    }
    static final class Group{final String title;final List<Item> items=new ArrayList<>();Group(String t){title=t;}}
    List<Group> groups(List<Item> from){
        Group[] g=new Group[Model.GROUPS.length];List<Group> out=new ArrayList<>();
        for(Item a:from){int n=Model.group(kind(a),a.ri.activityInfo.applicationInfo.category,a.cn.getPackageName(),a.title);if(g[n]==null)g[n]=new Group(Model.GROUPS[n]);g[n].items.add(a);}
        for(Group x:g)if(x!=null)out.add(x);
        return out;
    }
    private void renderDrawer(){
        if(search==null||drawerAdapter==null)return;
        boolean searching=search.length()>0, focused=search.hasFocus();
        String[] words=Model.fold(search.getText().toString()).split("\\s+");
        Set<String> hidden=new HashSet<>(saved("hidden"));
        List<Item> shown=new ArrayList<>();for(Item a:apps)if(!hidden.contains(a.id)&&Model.matchesKey(words,a.key))shown.add(a);
        if(!searching&&drawerStyle<=COMPACT){
            if(sort==1){SharedPreferences count=getSharedPreferences("used",MODE_PRIVATE);shown.sort((a,b)->Integer.compare(count.getInt(b.id,0),count.getInt(a.id,0)));}
            else if(sort==2)shown.sort((a,b)->Long.compare(b.installed,a.installed));
        }
        // Suggested apps are surfaced first, once each, in the scrollable
        // search grid; they must not take two fixed rows above the keyboard.
        boolean paged=drawerStyle==PAGES;
        if(paged&&focused&&!searching&&suggest&&mode!=Modes.TEXT){
            List<Item> top=mostUsed(Model.cols(layout)*2);
            shown.removeAll(top);shown.addAll(0,top);
        }
        result.setText(refreshFailed?(loaded?"Couldn't refresh · showing last known apps":"Couldn't load apps · return Home to retry"):
            !loaded?"Loading apps…":shown.isEmpty()?"No apps match your search.":shown.size()+(shown.size()==1?" app":" apps"));

        drawerAdapter.shown=shown;
        palette(paged);suggested.removeAllViews();if(searching)elsewhere(search.getText().toString().trim(),words);
        // Non-paged drawers only show a single suggested row outside search.
        List<Item> top=suggest&&mode!=Modes.TEXT&&!searching&&!paged&&!focused&&getResources().getConfiguration().orientation!=Configuration.ORIENTATION_LANDSCAPE?mostUsed(Model.cols(layout)):new ArrayList<>();
        if(top.size()>=2){
            LinearLayout box=column();box.setBackground(paged?glass(0x33FFFFFF,24,0):glass(panelFill,24,edge));box.setPadding(d(4),d(8),d(4),d(4));
            TextView t=text("Suggested",13,paged?ink:accent,true);t.setPadding(d(12),0,0,0);box.addView(t);List<View> tiles=new ArrayList<>();
            for(Item a:top){Cell c=cell(true,false);bind(c,a);tiles.add(c.view);}
            add(box,rows(tiles,Model.cols(layout)),2);add(suggested,box,10);
        }
        if(paged){
            letters.setLetters(new ArrayList<>());letters.setVisibility(View.GONE);
            drawerAdapter.entries=new ArrayList<Object>(shown);drawerAdapter.notifyDataSetChanged();drawerGrid.setSelection(0);
            renderPages();return;
        }

        List<String> found=new ArrayList<>();letterStarts=new ArrayList<>();List<Object> entries=new ArrayList<>();
        if(drawerStyle==GROUPS&&!searching){
            entries.addAll(groups(shown));
        }else if(drawerStyle==LETTERS){
            // Sorted by letter first, so each letter appears once whatever language the names are in.
            Map<String,List<Item>> by=new LinkedHashMap<>();for(Item a:shown)by.computeIfAbsent(searching?"":Model.letter(a.title),k->new ArrayList<>()).add(a);
            int cols=Model.cols(layout);
            for(Map.Entry<String,List<Item>> e:by.entrySet()){
                if(!searching){found.add(e.getKey());letterStarts.add(entries.size());entries.add(e.getKey());}
                for(int i=0;i<e.getValue().size();i+=cols)entries.add(e.getValue().subList(i,Math.min(i+cols,e.getValue().size())));
            }
        }else{
            entries.addAll(shown);
            if(!searching&&sort==0)for(int i=0;i<shown.size();i++){String l=Model.letter(shown.get(i).title);if(!found.contains(l)){found.add(l);letterStarts.add(i);}}
        }
        letters.setLetters(found);letters.setVisibility(drawerStyle==GROUPS?View.GONE:letters.getVisibility());
        if(drawerGrid instanceof GridView&&((GridView)drawerGrid).getNumColumns()!=gridColumns())((GridView)drawerGrid).setNumColumns(gridColumns());
        drawerAdapter.shown=shown;drawerAdapter.entries=entries;drawerAdapter.notifyDataSetChanged();drawerGrid.setSelection(0);
    }
    private static final String[][] PHONE={{"Wi-Fi internet network","android.settings.WIFI_SETTINGS","Wi-Fi"},{"Bluetooth earbuds","android.settings.BLUETOOTH_SETTINGS","Bluetooth"},{"Display brightness screen dark","android.settings.DISPLAY_SETTINGS","Display"},
        {"Sound volume ringtone vibrate","android.settings.SOUND_SETTINGS","Sound"},{"Battery saver power","android.intent.action.POWER_USAGE_SUMMARY","Battery"},{"Storage space memory","android.settings.INTERNAL_STORAGE_SETTINGS","Storage"},
        {"Apps permissions","android.settings.APPLICATION_SETTINGS","App settings"},{"Location gps","android.settings.LOCATION_SOURCE_SETTINGS","Location"},{"Security lock fingerprint face","android.settings.SECURITY_SETTINGS","Security"},
        {"Language keyboard input","android.settings.INPUT_METHOD_SETTINGS","Keyboards"},{"Date time zone","android.settings.DATE_SETTINGS","Date and time"},{"Accessibility","android.settings.ACCESSIBILITY_SETTINGS","Accessibility"},
        {"Mobile data roaming sim","android.settings.DATA_ROAMING_SETTINGS","Mobile data"},{"Aeroplane airplane flight mode","android.settings.AIRPLANE_MODE_SETTINGS","Flight mode"},{"About phone software version","android.settings.DEVICE_INFO_SETTINGS","About phone"}};
    /** Other places to look for what was typed: the phone's own settings, the web and Google Play. */
    private void elsewhere(String query,String[] words){
        HorizontalScrollView slide=new HorizontalScrollView(this);slide.setHorizontalScrollBarEnabled(false);LinearLayout row=horiz();slide.addView(row);
        List<TextView> chips=new ArrayList<>();
        chips.add(button("Search the web",()->web(query)));chips.add(button("Google Play",()->{try{startActivity(new Intent(Intent.ACTION_VIEW,Uri.parse("market://search?c=apps&q="+Uri.encode(query))));}catch(ActivityNotFoundException|SecurityException e){say("Google Play is not available");}}));
        int n=0;for(String[] p:PHONE)if(query.length()>1&&n<4&&Model.matchesKey(words,Model.fold(p[0]))){n++;chips.add(0,button(p[2]+" settings",()->{try{startActivity(new Intent(p[1]));}catch(ActivityNotFoundException|SecurityException e){try{startActivity(new Intent(Settings.ACTION_SETTINGS));}catch(ActivityNotFoundException ignored){}}}));}
        for(TextView c:chips){c.setPadding(d(16),0,d(16),0);LinearLayout.LayoutParams q=new LinearLayout.LayoutParams(-2,-2);q.setMarginEnd(d(8));row.addView(c,q);}
        add(suggested,slide,8);
    }
    private void web(String query){
        try{startActivity(new Intent(Intent.ACTION_VIEW,Uri.parse("https://www.google.com/search?q="+Uri.encode(query.trim()))));}catch(ActivityNotFoundException|SecurityException e){say("No browser found");}
    }
    private final class DrawerAdapter extends BaseAdapter{
        List<Item> shown=new ArrayList<>();List<Object> entries=new ArrayList<>();
        @Override public int getCount(){return entries.size();}
        @Override public Object getItem(int position){return entries.get(position);}
        @Override public long getItemId(int position){return position;}
        @Override public int getViewTypeCount(){return 4;}
        @Override public int getItemViewType(int position){Object o=entries.get(position);return o instanceof Item?0:o instanceof Group?1:o instanceof String?2:3;}
        @Override public boolean areAllItemsEnabled(){return true;}
        @SuppressWarnings("unchecked") @Override public View getView(int position,View old,ViewGroup parent){
            Object o=entries.get(position);palette(drawerStyle==PAGES);
            switch(getItemViewType(position)){
                case 0:{Cell c;if(old!=null)c=(Cell)old.getTag();else{c=cell(true,drawerStyle==LIST);c.view.setTag(c);if(mode==Modes.TEXT){((View)c.icon.getParent()).setVisibility(View.GONE);c.name.setTextSize(21);c.name.setTypeface(Typeface.create("sans-serif-light",Typeface.NORMAL));}}bind(c,(Item)o);return c.view;}
                case 1:return card((Group)o,old);
                case 2:{
                    TextView t=old!=null?(TextView)old:text("",17,accent,true);t.setPadding(d(10),d(14),0,d(4));t.setText((String)o);return t;}
                default:{
                    LinearLayout row=(LinearLayout)old;int cols=Model.cols(layout);
                    if(row==null){row=horiz();row.setGravity(Gravity.TOP);Cell[] cells=new Cell[cols];for(int i=0;i<cols;i++){cells[i]=cell(true,false);split(row,cells[i].view);}row.setTag(cells);}
                    Cell[] cells=(Cell[])row.getTag();List<Item> items=(List<Item>)o;
                    for(int i=0;i<cells.length;i++){boolean has=i<items.size();cells[i].view.setVisibility(has?View.VISIBLE:View.INVISIBLE);if(has)bind(cells[i],items.get(i));}
                    return row;}
            }
        }
        /** A category: four apps to open straight away, and the rest behind its title. */
        private View card(Group g,View old){
            LinearLayout box=(LinearLayout)old;
            if(box==null){
                box=column();box.setPadding(d(8),d(12),d(8),d(8));box.setBackground(pressable(glass(panelFill,26,edge),26));
                Cell[] cells=new Cell[4];
                for(int r=0;r<2;r++){LinearLayout row=horiz();for(int c=0;c<2;c++){cells[r*2+c]=cell(false,false);split(row,cells[r*2+c].view);}add(box,row,0);}
                TextView t=text("",13,ink,true);t.setGravity(Gravity.CENTER);t.setMaxLines(1);t.setEllipsize(TextUtils.TruncateAt.END);add(box,t,4);
                box.setTag(new Object[]{cells,t});
            }
            Object[] parts=(Object[])box.getTag();Cell[] cells=(Cell[])parts[0];
            for(int i=0;i<4;i++){boolean has=i<g.items.size();cells[i].view.setVisibility(has?View.VISIBLE:View.INVISIBLE);if(has)bind(cells[i],g.items.get(i));}
            ((TextView)parts[1]).setText(g.items.size()>4?g.title+"  +"+(g.items.size()-4):g.title);
            box.setContentDescription(g.title+", "+g.items.size()+" apps");box.setOnClickListener(v->showGroup(g));return box;
        }
    }
    private void showGroup(Group g){showApps(g.title,g.items,null);}
    /** Some apps in a box, opened from a category or from Hidden apps. */
    void showApps(String title,List<Item> items,Consumer<Item> held){
        LinearLayout body=Panel.box(this,title);List<View> tiles=new ArrayList<>();
        for(Item a:items){Cell c=cell(true,false);bind(c,a);c.view.setOnClickListener(w->{closePanel();launch(a,null);});if(held!=null)c.view.setOnLongClickListener(w->{closePanel();held.accept(a);return true;});tiles.add(c.view);}
        ScrollView scroll=new ScrollView(this);scroll.addView(rows(tiles,wide()?6:4));LinearLayout.LayoutParams q=new LinearLayout.LayoutParams(-1,-2,1);q.topMargin=d(6);body.addView(scroll,q);open(body,null,Panel.CENTRE,null);
    }

    boolean defaultHome(){
        if(Build.VERSION.SDK_INT>=29){RoleManager r=getSystemService(RoleManager.class);if(r!=null&&r.isRoleAvailable(RoleManager.ROLE_HOME))return r.isRoleHeld(RoleManager.ROLE_HOME);}
        ResolveInfo resolved=getPackageManager().resolveActivity(new Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME),PackageManager.MATCH_DEFAULT_ONLY);
        return resolved!=null&&resolved.activityInfo!=null&&getPackageName().equals(resolved.activityInfo.packageName);
    }
    void homeSettings(boolean ask){
        if(ask&&Build.VERSION.SDK_INT>=29&&!defaultHome()){
           RoleManager r=getSystemService(RoleManager.class);
           if(r!=null&&r.isRoleAvailable(RoleManager.ROLE_HOME)){try{startActivityForResult(r.createRequestRoleIntent(RoleManager.ROLE_HOME),REQ_HOME);return;}catch(ActivityNotFoundException|SecurityException ignored){}}
        }
        for(String action:new String[]{Settings.ACTION_HOME_SETTINGS,Settings.ACTION_MANAGE_DEFAULT_APPS_SETTINGS,Settings.ACTION_SETTINGS}){
            try{startActivity(new Intent(action));return;}catch(ActivityNotFoundException|SecurityException ignored){}
        }
        Toast.makeText(this,"Open Android Settings and choose Default apps → Home app.",Toast.LENGTH_LONG).show();
    }

    // ---------------------------------------------------------------- settings
    /** After a choice: rebuild everything behind settings and stay at the same place in the list. */
    void changed(){readChoices();build();prepareIcons();}
    void redrawApps(){renderDrawer();}
    private int optionsAt;
    void buildOptions(){
        palette(false);int at=optionsScroll==null?optionsAt:optionsScroll.getScrollY();
        ScrollView scroll=new ScrollView(this);LinearLayout p=pane(false,16,scroll);p.setBackground(glass(surface,0,0));p.setClickable(true);
        LinearLayout row=horiz();
        if(options.section>=0){ImageView back=new ImageView(this);back.setImageResource(R.drawable.web_back);back.setColorFilter(ink);back.setScaleType(ImageView.ScaleType.CENTER);back.setBackground(press(24));back.setContentDescription("All settings");back.setOnClickListener(v->section(-1));row.addView(back,new LinearLayout.LayoutParams(d(44),d(48)));}
        row.addView(text(options.section<0?"Glass Home settings":Options.NAMES[options.section],24,ink,true),new LinearLayout.LayoutParams(0,-2,1));
        row.addView(button("Home",()->show(HOME)),new LinearLayout.LayoutParams(d(82),-2));add(p,row,0);
        scroll.setVerticalScrollBarEnabled(false);LinearLayout c=column();scroll.addView(c);
        p.addView(scroll,new LinearLayout.LayoutParams(-1,0,1));options.fill(c);
        if(optionsPane!=null)root.removeView(optionsPane);
        optionsPane=p;optionsScroll=scroll;root.addView(p,new FrameLayout.LayoutParams(-1,-1));p.requestApplyInsets();
        optionsAt=0;if(at>0)scroll.post(()->scroll.scrollTo(0,at));
    }
    private Runnable unlocked;
    /** Runs something after the phone's own fingerprint, PIN or pattern check. */
    @SuppressWarnings("deprecation") void unlock(Runnable then){
        KeyguardManager k=getSystemService(KeyguardManager.class);Intent ask=k==null||!k.isDeviceSecure()?null:k.createConfirmDeviceCredentialIntent("Hidden apps","Unlock to see your hidden apps");
        if(ask==null){then.run();return;}
        unlocked=then;try{startActivityForResult(ask,REQ_UNLOCK);}catch(ActivityNotFoundException|SecurityException e){unlocked=null;say("This phone could not ask for your lock");}
    }
    void askSave(){
        try{startActivityForResult(new Intent(Intent.ACTION_CREATE_DOCUMENT).addCategory(Intent.CATEGORY_OPENABLE).setType("application/json").putExtra(Intent.EXTRA_TITLE,"glass-home-layout.json"),REQ_SAVE);}catch(ActivityNotFoundException|SecurityException e){say("This phone has no file picker");}
    }
    void askLoad(){
        try{startActivityForResult(new Intent(Intent.ACTION_OPEN_DOCUMENT).addCategory(Intent.CATEGORY_OPENABLE).setType("*/*"),REQ_LOAD);}catch(ActivityNotFoundException|SecurityException e){say("This phone has no file picker");}
    }
    private void saveTo(Uri at){
        work(()->{
            boolean ok=false;
            try(java.io.OutputStream o=getContentResolver().openOutputStream(at,"wt")){if(o!=null){o.write(Backup.write(prefs,edits).getBytes(java.nio.charset.StandardCharsets.UTF_8));ok=true;}}catch(java.io.IOException|org.json.JSONException|RuntimeException ignored){}
            final boolean done=ok;ui.post(()->{if(!isDestroyed())say(done?"Layout saved":"The file could not be written");});
        });
    }
    private void loadFrom(Uri at){
        work(()->{
            String text=null;
            try(java.io.InputStream in=getContentResolver().openInputStream(at)){
                if(in!=null){java.io.ByteArrayOutputStream all=new java.io.ByteArrayOutputStream();byte[] part=new byte[8192];int n;while((n=in.read(part))>0&&all.size()<=Backup.LIMIT)all.write(part,0,n);if(all.size()<=Backup.LIMIT)text=new String(all.toByteArray(),java.nio.charset.StandardCharsets.UTF_8);}
            }catch(java.io.IOException|RuntimeException ignored){}
            final String found=text;ui.post(()->{
                if(isDestroyed())return;
                if(found==null||!Backup.read(found,prefs,edits)){say("That is not a Glass Home layout file");return;}
                homeAt=0;prefs.edit().remove("rowsFor").apply();board.offerLive();packagesChanged=true;changed();refresh();say("Layout loaded. Add widgets from other apps again.");
            });
        });
    }
}
