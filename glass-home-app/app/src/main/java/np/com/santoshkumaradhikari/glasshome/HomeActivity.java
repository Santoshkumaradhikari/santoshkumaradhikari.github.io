package np.com.santoshkumaradhikari.glasshome;

import android.animation.*;
import android.app.*;
import android.app.role.RoleManager;
import android.content.*;
import android.content.pm.*;
import android.content.res.ColorStateList;
import android.content.res.Configuration;
import android.graphics.Bitmap;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.*;
import android.os.*;
import android.provider.Settings;
import android.text.*;
import android.util.LruCache;
import android.view.*;
import android.view.animation.DecelerateInterpolator;
import android.view.inputmethod.*;
import android.widget.*;
import java.util.*;
import java.util.concurrent.*;

/** Home, All apps and settings. Home and All apps stay built, so moving between them only slides views. */
public final class HomeActivity extends Activity {
    private static final int HOME=0,DRAWER=1,OPTIONS=2,SIDE=3,REQ_HOME=401;
    private static final int PACK=3;
    private static final int CLEAN=0,CARDS=1,FOCUS=2,OWN_WALLPAPER=-1;
    private static final String[] STYLES={"Clean","Cards","Focus"},LOOKS={"Colourful","Theme colour","Original","Icon pack"},SIZES={"Small","Medium","Large"},
        DRAWERS={"Pages","Grid","List","Compact","Categories","A to Z"},PULLS={"Notifications","Search","Nothing"};
    private static final int PAGES=0,GRID=1,LIST=2,COMPACT=3,GROUPS=4,LETTERS=5;
    private static final int[] SIZE_DP={46,52,60};
    private final ExecutorService worker=Executors.newSingleThreadExecutor();
    private final Handler ui=new Handler(Looper.getMainLooper());
    SharedPreferences prefs;

    private FrameLayout root;
    private LinearLayout homePane,drawerPane,optionsPane,sidePane;
    private ScrollView homeScroll,optionsScroll;
    private AbsListView drawerGrid;
    private LinearLayout suggested,dots;
    private Pager pager;
    private FrameLayout pagesBox;
    private String pagesShown="";
    private Board board;
    private volatile IconPack pack;
    private volatile String packLoaded="";
    private String packName="";
    private DrawerAdapter drawerAdapter;
    private EditText search;
    private TextView result;
    private AlphabetBar letters;
    private List<Integer> letterStarts=new ArrayList<>();
    private Dialog openFolder;

    private List<Item> apps=new ArrayList<>();
    private Map<String,String> kinds=new HashMap<>();
    private String shownApps="",drawerQuery="";
    private boolean loaded,refreshFailed,packagesChanged,dragging,touching,redrawLater;
    private int screen=HOME,generation;

    // choices
    private int layout,tone,scene,theme,style,look,shape,iconSize;
    private int drawerStyle,pull;
    private boolean names,suggest;
    // colours in use while building a screen
    private boolean light,onPicture;
    private int ink,sub,panel,edge,accent,surface;
    int colour;

    private final LruCache<String,Bitmap> icons=new LruCache<String,Bitmap>(28*1024){
        @Override protected int sizeOf(String key,Bitmap b){return Math.max(1,b.getByteCount()/1024);}
    };
    private final BroadcastReceiver packages=new BroadcastReceiver(){
        @Override public void onReceive(Context context,Intent intent){
            if(Intent.ACTION_PACKAGE_REMOVED.equals(intent.getAction())&&intent.getBooleanExtra(Intent.EXTRA_REPLACING,false))return;
            packagesChanged=true;refresh();
        }
    };
    static final class Item{
        final ComponentName cn;final String id,title,key;final ResolveInfo ri;
        Item(ResolveInfo r,String t){ri=r;title=t;cn=new ComponentName(r.activityInfo.packageName,r.activityInfo.name);id=cn.flattenToString();key=Model.fold(t+" "+cn.getPackageName());}
    }
    int d(float v){return (int)(v*getResources().getDisplayMetrics().density+.5f);}
    private int choice(String key,int fallback,int count){return Math.max(0,Math.min(count-1,prefs.getInt(key,fallback)));}

    // ---------------------------------------------------------------- life cycle
    @Override public void onCreate(Bundle s){
        super.onCreate(s);
        prefs=getSharedPreferences("glass",MODE_PRIVATE);
        layout=choice("layout",0,3);tone=choice("tone",0,3);theme=choice("theme",0,Tones.NAMES.length);
        scene=Math.max(OWN_WALLPAPER,Math.min(Scenes.NAMES.length-1,prefs.getInt("scene",Tones.SCENE[theme])));
        style=choice("style",CLEAN,STYLES.length);shape=choice("shape",0,IconSet.SHAPES.length);iconSize=choice("size",1,SIZES.length);
        look=choice("look",prefs.getBoolean("ownIcons",true)?IconSet.COLOURFUL:IconSet.ORIGINAL,LOOKS.length);
        names=prefs.getBoolean("names",true);drawerStyle=choice("allApps",PAGES,DRAWERS.length);
        pull=choice("pull",0,PULLS.length);suggest=prefs.getBoolean("suggest",true);packName=prefs.getString("pack","");
        board=new Board(this);worker.execute(board::read);
        if(s!=null){screen=Math.max(HOME,Math.min(SIDE,s.getInt("screen",HOME)));drawerQuery=s.getString("query","");}
        IntentFilter filter=new IntentFilter();
        filter.addAction(Intent.ACTION_PACKAGE_ADDED);filter.addAction(Intent.ACTION_PACKAGE_REMOVED);filter.addAction(Intent.ACTION_PACKAGE_CHANGED);
        filter.addDataScheme("package");
        if(Build.VERSION.SDK_INT>=33)registerReceiver(packages,filter,Context.RECEIVER_NOT_EXPORTED);else registerReceiver(packages,filter);
        build();
    }
    @Override protected void onStart(){super.onStart();board.start();}
    @Override protected void onStop(){board.stop();super.onStop();}
    @Override protected void onActivityResult(int request,int code,Intent data){super.onActivityResult(request,code,data);board.result(request,code);}
    /** Widgets were added, moved or removed, or the day changed. */
    void boardsChanged(){sideStale=true;homeChanged();}
    private boolean sideStale;
    @Override protected void onResume(){super.onResume();if(screen==OPTIONS)buildOptions();if(usedChanged){usedChanged=false;renderDrawer();if(prefs.getString("board0","").contains("used")||!prefs.contains("board1")||prefs.getString("board1","").contains("used"))homeChanged();}refresh();}
    @Override protected void onSaveInstanceState(Bundle out){super.onSaveInstanceState(out);out.putInt("screen",screen);out.putString("query",search==null?drawerQuery:search.getText().toString());}
    @Override protected void onDestroy(){generation++;if(slide!=null)slide.cancel();closeFolder();worker.shutdownNow();ui.removeCallbacksAndMessages(null);unregisterReceiver(packages);super.onDestroy();}
    @Override protected void onNewIntent(Intent i){
        super.onNewIntent(i);setIntent(i);
        if(!i.hasCategory(Intent.CATEGORY_HOME))return;
        closeFolder();
        if(screen!=HOME)show(HOME);else if(homeScroll!=null)homeScroll.smoothScrollTo(0,0);
    }
    @SuppressWarnings("deprecation") @Override public void onBackPressed(){
        if(screen!=HOME){show(HOME);return;}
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
        if(search==null)return;
        InputMethodManager m=(InputMethodManager)getSystemService(INPUT_METHOD_SERVICE);if(m!=null)m.hideSoftInputFromWindow(search.getWindowToken(),0);
        search.clearFocus();
    }

    // ---------------------------------------------------------------- apps
    private void refresh(){
        final int token=++generation;
        worker.execute(()->{
            List<Item> found=new ArrayList<>();
            Set<String> seen=new HashSet<>();
            final Map<String,String> kindsNow=new HashMap<>();
            PackageManager pm=getPackageManager();
            Intent req=new Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER);
            try{
                for(ResolveInfo r:pm.queryIntentActivities(req,0)){
                    if(r.activityInfo==null||getPackageName().equals(r.activityInfo.packageName)||!r.activityInfo.exported)continue;
                    CharSequence l=r.loadLabel(pm);
                    Item it=new Item(r,l==null?r.activityInfo.packageName:l.toString());
                    if(seen.add(it.id))found.add(it);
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
                if(loaded&&!refreshFailed&&!packagesChanged&&sign.toString().equals(shownApps))return;   // nothing new
                shownApps=sign.toString();if(packagesChanged)icons.evictAll();packagesChanged=false;
                apps=found;kinds=kindsNow;loaded=true;refreshFailed=false;
                firstLayout();
                List<String> oldPins=pins(),next=Model.prunePins(oldPins,seen);
                if(!oldPins.equals(next))save("pins",next);
                List<String> oldHome=saved("home"),nextHome=Model.pruneHome(oldHome,seen,Model.MAX_HOME);
                if(!oldHome.equals(nextHome))save("home",nextHome);
                prepareIcons();appsChanged();
            });
        });
    }
    private void appsChanged(){renderDrawer();homeChanged();}
    /** Rebuilds Home after apps change, waiting if a folder is open, an app is being dragged or the screen is moving. */
    private void homeChanged(){
        if(isDestroyed()||root==null)return;
        if(dragging||touching||openFolder!=null||sliding||slide!=null){redrawLater=true;return;}
        redrawLater=false;board.forget();buildHome();buildSide();sideStale=false;
    }
    private void settle(){if(redrawLater)ui.post(this::homeChanged);}

    // ---------------------------------------------------------------- icons, always made on the worker
    private String kind(Item a){return kinds.get(a.cn.getPackageName());}
    private int own(Item a){String k=look==IconSet.ORIGINAL?null:kind(a);return k==null?0:IconSet.drawable(k);}
    private String iconKey(Item a){return a.id+"|"+look+(look==PACK?packName:"")+"|"+shape+"|"+iconSize+"|"+(look==IconSet.TINTED?theme:0);}
    private Bitmap makeIcon(Item a,int own,int size,int theShape,boolean tint,int theColour,String usePack){
        try{
            if(!usePack.isEmpty()){
                if(!usePack.equals(packLoaded)){pack=IconPack.open(getPackageManager(),usePack);packLoaded=usePack;}
                IconPack now=pack;Drawable art=now==null?null:now.icon(a.cn);
                if(art!=null)return IconPack.whole(art,size);
            }
            Drawable src=own!=0?getDrawable(own):a.ri.loadIcon(getPackageManager());
            if(src!=null)return IconSet.cut(src,own!=0,size,theShape,tint,theColour);
        }catch(RuntimeException|OutOfMemoryError ignored){}
        return null;
    }
    private void prepareIcons(){for(Item a:apps)wantIcon(a,null);}
    private void wantIcon(Item a,Runnable ready){
        final String key=iconKey(a);final int own=own(a),size=d(SIZE_DP[iconSize]),theShape=shape,theColour=Tones.COLOURS[theme];final boolean tint=look==IconSet.TINTED;final String usePack=look==PACK?packName:"";
        try{
            worker.execute(()->{
                if(icons.get(key)==null){Bitmap b=makeIcon(a,own,size,theShape,tint,theColour,usePack);if(b!=null)icons.put(key,b);}
                if(ready!=null)ui.post(ready);
            });
        }catch(RejectedExecutionException ignored){}
    }
    private void setIcon(ImageView view,Item a){
        String key=iconKey(a);view.setTag(key);
        Bitmap b=icons.get(key);view.setImageBitmap(b);
        if(b==null)wantIcon(a,()->{
            if(isDestroyed()||!key.equals(view.getTag()))return;
            Bitmap made=icons.get(key);if(made==null){view.setImageResource(R.mipmap.ic_glass);return;}
            view.setImageBitmap(made);view.setAlpha(0f);view.animate().alpha(1).setDuration(120).start();
        });
    }

    // ---------------------------------------------------------------- colours and small parts
    private boolean followsLight(){return tone==1||(tone==0&&(getResources().getConfiguration().uiMode&Configuration.UI_MODE_NIGHT_MASK)!=Configuration.UI_MODE_NIGHT_YES);}
    /** Sets the colours for what is built next: white over the wallpaper, or the plain screens' colours. */
    private void palette(boolean picture){
        light=followsLight();onPicture=picture;colour=Tones.COLOURS[theme];
        surface=light?Tones.mix(colour,0xFFFFFFFF,.95f):Tones.mix(colour,0xFF0B0E16,.88f);
        panel=light?Tones.mix(colour,0xFFFFFFFF,.995f):Tones.mix(colour,0xFF181D2B,.80f);
        edge=light?Tones.mix(colour,0xFFFFFFFF,.80f):Tones.mix(colour,0xFF2C3448,.66f);
        accent=Tones.readable(colour,surface);
        ink=picture?Color.WHITE:light?0xFF1B1D2A:0xFFF4F4F8;
        sub=picture?0xF2FFFFFF:light?0xFF565A6B:0xFFBCC0CE;
    }
    private int alpha(int c,int a){return (c&0xFFFFFF)|(a<<24);}
    GradientDrawable glass(int fill,float radius,int stroke){
        GradientDrawable g=new GradientDrawable();g.setColor(fill);g.setCornerRadius(d(radius));
        if(stroke!=0)g.setStroke(d(1),stroke);return g;
    }
    private Drawable pressable(Drawable shape,float radius){
        return new RippleDrawable(ColorStateList.valueOf(onPicture||!light?0x33FFFFFF:alpha(colour,0x26)),shape,glass(Color.WHITE,radius,0));
    }
    LinearLayout column(){LinearLayout v=new LinearLayout(this);v.setOrientation(LinearLayout.VERTICAL);return v;}
    LinearLayout horiz(){LinearLayout row=new LinearLayout(this);row.setOrientation(LinearLayout.HORIZONTAL);row.setGravity(Gravity.CENTER_VERTICAL);return row;}
    TextView text(String value,float size,int color,boolean bold){
        TextView v=new TextView(this);v.setText(value);v.setTextSize(size);v.setTextColor(color);
        if(bold)v.setTypeface(Typeface.create("sans-serif",Typeface.BOLD));
        v.setGravity(Gravity.CENTER_VERTICAL);return v;
    }
    private void shade(TextView v){v.setShadowLayer(d(2),0,d(1),0x99000000);}
    private TextView button(String label,Runnable action){return pick(label,false,action);}
    /** A button that shows when it is the chosen one. */
    private TextView pick(String label,boolean chosen,Runnable action){
        int fill=chosen?colour:panel;
        TextView b=text(label,14,chosen?Tones.on(colour):onPicture?(light?0xFF1B1D2A:0xFFF4F4F8):ink,true);
        b.setGravity(Gravity.CENTER);b.setMinHeight(d(48));b.setPadding(d(10),d(4),d(10),d(4));
        b.setBackground(pressable(glass(fill,24,chosen?0:edge),24));b.setOnClickListener(v->action.run());b.setFocusable(true);b.setSelected(chosen);
        if(chosen)b.setContentDescription(label+", selected");
        return b;
    }
    void add(LinearLayout parent,View child,int margin){LinearLayout.LayoutParams p=new LinearLayout.LayoutParams(-1,-2);p.topMargin=d(margin);parent.addView(child,p);}
    private void space(LinearLayout parent){parent.addView(new View(this),new LinearLayout.LayoutParams(-1,0,1));}
    void split(LinearLayout row,View v){LinearLayout.LayoutParams x=new LinearLayout.LayoutParams(0,-2,1);x.setMargins(d(3),0,d(3),0);row.addView(v,x);}
    /** An empty cell, as wide as split() makes a full one but with no height of its own. */
    void gap(LinearLayout row){LinearLayout.LayoutParams x=new LinearLayout.LayoutParams(0,0,1);x.setMargins(d(3),0,d(3),0);row.addView(new View(this),x);}
    @android.annotation.SuppressLint("ClickableViewAccessibility") void springy(View v){
        // Only a visual press; the view still handles the tap itself.
        v.setOnTouchListener((w,e)->{
            int a=e.getActionMasked();
            if(a==MotionEvent.ACTION_DOWN)w.animate().scaleX(.9f).scaleY(.9f).setDuration(90).start();
            else if(a==MotionEvent.ACTION_UP||a==MotionEvent.ACTION_CANCEL)w.animate().scaleX(1).scaleY(1).setDuration(180).start();
            return false;
        });
    }

    // ---------------------------------------------------------------- screens
    private LinearLayout pane(boolean keyboard){
        LinearLayout p=column();p.setFocusableInTouchMode(true);p.setPadding(d(16),d(36),d(16),d(20));
        p.setOnApplyWindowInsetsListener((v,w)->{
            int left,top,right,bottom;
            if(Build.VERSION.SDK_INT>=30){
                android.graphics.Insets i=w.getInsets(WindowInsets.Type.systemBars()|WindowInsets.Type.displayCutout()|(keyboard?WindowInsets.Type.ime():0));
                left=i.left;top=i.top;right=i.right;bottom=i.bottom;
            }else{left=w.getSystemWindowInsetLeft();top=w.getSystemWindowInsetTop();right=w.getSystemWindowInsetRight();bottom=keyboard?w.getSystemWindowInsetBottom():Math.min(w.getSystemWindowInsetBottom(),d(56));}
            v.setPadding(left+d(16),top+d(12),right+d(16),bottom+d(10));return w;
        });
        return p;
    }
    /** Builds everything again: at the start, on rotation, and when colours change. */
    private void build(){
        if(slide!=null){slide.cancel();slide=null;}
        sliding=false;dragging=false;closeFolder();
        if(search!=null)drawerQuery=search.getText().toString();
        palette(false);
        if(optionsScroll!=null){optionsAt=screen==OPTIONS?optionsScroll.getScrollY():0;optionsScroll=null;}
        root=new FrameLayout(this);homePane=null;drawerPane=null;optionsPane=null;sidePane=null;board.forget();
        wallpaper();
        getWindow().setSoftInputMode(WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE);
        buildHome();buildSide();buildDrawer();
        reveal=screen==DRAWER?1:0;side=screen==SIDE?1:0;
        if(screen==OPTIONS)buildOptions();
        setContentView(root);place();bars();root.requestApplyInsets();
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
        boolean dark=light&&(screen==OPTIONS||reveal>.5f&&drawerStyle!=PAGES);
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
        homePane.setLayerType(View.LAYER_TYPE_HARDWARE,null);sidePane.setLayerType(View.LAYER_TYPE_HARDWARE,null);
        ValueAnimator a=ValueAnimator.ofFloat(side,open?1:0);slide=a;
        a.setDuration(Math.max(120,Math.round(300*Math.abs((open?1:0)-side))));a.setInterpolator(new DecelerateInterpolator(1.8f));
        a.addUpdateListener(x->setSide((Float)x.getAnimatedValue()));
        a.addListener(new AnimatorListenerAdapter(){
            private boolean stopped;
            @Override public void onAnimationCancel(Animator x){stopped=true;}
            @Override public void onAnimationEnd(Animator x){
                homePane.setLayerType(View.LAYER_TYPE_NONE,null);sidePane.setLayerType(View.LAYER_TYPE_NONE,null);
                if(slide==a)slide=null;
                if(stopped||isDestroyed())return;
                setSide(open?1:0);settle();
            }
        });
        screen=open?SIDE:HOME;a.start();
    }
    private void glide(float to,Runnable then){
        if(slide!=null)slide.cancel();
        final boolean open=to>0;
        homePane.setLayerType(View.LAYER_TYPE_HARDWARE,null);drawerPane.setLayerType(View.LAYER_TYPE_HARDWARE,null);
        ValueAnimator a=ValueAnimator.ofFloat(reveal,to);slide=a;
        a.setDuration(Math.max(120,Math.round(300*Math.abs(to-reveal))));a.setInterpolator(new DecelerateInterpolator(1.8f));
        a.addUpdateListener(x->setReveal((Float)x.getAnimatedValue()));
        a.addListener(new AnimatorListenerAdapter(){
            private boolean stopped;
            @Override public void onAnimationCancel(Animator x){stopped=true;}
            @Override public void onAnimationEnd(Animator x){
                homePane.setLayerType(View.LAYER_TYPE_NONE,null);drawerPane.setLayerType(View.LAYER_TYPE_NONE,null);
                if(slide==a)slide=null;
                if(stopped||isDestroyed())return;
                setReveal(open?1:0);
                if(!open&&search!=null){if(search.length()>0)search.setText("");drawerQuery="";drawerGrid.setSelection(0);if(pager!=null)pager.go(0,false);}
                if(then!=null)then.run();
                settle();
            }
        });
        screen=open?DRAWER:HOME;a.start();
    }
    private void show(int which){show(which,null);}
    private void show(int which,Runnable then){
        hideKeyboard();
        if(which==OPTIONS){
            if(screen==OPTIONS)return;
            screen=OPTIONS;buildOptions();
            optionsPane.setAlpha(0);optionsPane.setTranslationY(d(48));
            optionsPane.animate().alpha(1).translationY(0).setDuration(240).setInterpolator(new DecelerateInterpolator(1.8f)).withEndAction(()->{if(!isDestroyed()){place();bars();}}).start();
            homePane.animate().alpha(0).setDuration(140).start();side=0;if(sidePane!=null)sidePane.setVisibility(View.INVISIBLE);
            return;
        }
        if(screen==SIDE&&optionsPane==null&&which==HOME){glideSide(false);return;}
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
            if(c!=homeScroll&&c!=sideScroll&&(c.canScrollVertically(1)||c.canScrollVertically(-1)))return true;
            if(scrolls(c,e))return true;
        }
        return false;
    }
    @android.annotation.SuppressLint({"WrongConstant","PrivateApi"}) private void pullDown(){
        if(pull==1){show(DRAWER,()->{if(search!=null)typeIn(search);});return;}
        try{Object bar=getSystemService("statusbar");Class.forName("android.app.StatusBarManager").getMethod("expandNotificationsPanel").invoke(bar);}
        catch(ReflectiveOperationException|RuntimeException ignored){say("Swipe down from the very top of the screen for notifications");}
    }
    @Override public boolean dispatchTouchEvent(MotionEvent e){
        if(root==null)return super.dispatchTouchEvent(e);
        int act=e.getActionMasked();
        if(act==MotionEvent.ACTION_DOWN){
            downX=e.getX();downY=e.getY();sliding=false;touching=true;
            across=false;upOk=false;downOk=false;
            if(slide==null&&e.getPointerCount()==1){
                boolean widget=(screen==HOME||screen==SIDE)&&scrolls(screen==HOME?homePane:sidePane,e);   // a scrolling widget keeps its own swipes
                if(screen==HOME){upOk=!widget&&(!homeScroll.canScrollVertically(1)||!touches(homeScroll,e));downOk=!widget&&pull!=2&&!homeScroll.canScrollVertically(-1);}
                else if(screen==DRAWER)downOk=!drawerGrid.canScrollVertically(-1)&&!touches(letters,e)&&!touches(search,e);
            }
            maySlide=slide==null&&screen!=OPTIONS&&e.getPointerCount()==1;
            if(speed!=null)speed.recycle();speed=VelocityTracker.obtain();
        }
        if(speed!=null)speed.addMovement(e);
        if(act==MotionEvent.ACTION_POINTER_DOWN&&!sliding)maySlide=false;
        // A quick flick can arrive as little more than a touch and a lift, so the lift counts too.
        if((act==MotionEvent.ACTION_MOVE||act==MotionEvent.ACTION_UP)&&maySlide&&!sliding&&!dragging&&openFolder==null){
            float mx=e.getX()-downX,dx=Math.abs(mx),dy=e.getY()-downY;int slop=ViewConfiguration.get(this).getScaledTouchSlop();
            boolean sideways=dx>slop&&dx>Math.abs(dy)*1.2f;
            if(sideways&&(screen==HOME?mx>0:screen==SIDE&&mx<0)){
                takeOver(e);sliding=true;across=true;slideFrom=side;downX+=mx>0?slop:-slop;
                homePane.setLayerType(View.LAYER_TYPE_HARDWARE,null);sidePane.setLayerType(View.LAYER_TYPE_HARDWARE,null);
            }else if(sideways)maySlide=false;
            else if(Math.abs(dy)>slop){
                if(screen==HOME&&dy>0&&downOk){takeOver(e);maySlide=false;swallow=act==MotionEvent.ACTION_MOVE;pullDown();touching=!swallow?false:touching;return true;}
                if(screen==HOME?dy<0&&upOk:screen==DRAWER&&dy>0&&downOk){
                    takeOver(e);sliding=true;slideFrom=reveal;downY+=dy>0?slop:-slop;hideKeyboard();
                    homePane.setLayerType(View.LAYER_TYPE_HARDWARE,null);drawerPane.setLayerType(View.LAYER_TYPE_HARDWARE,null);
                }else maySlide=false;
            }
        }
        if(swallow){if(act==MotionEvent.ACTION_UP||act==MotionEvent.ACTION_CANCEL){swallow=false;touching=false;settle();}return true;}
        final boolean ours=sliding;
        if(sliding){
            if(act==MotionEvent.ACTION_MOVE){if(across)setSide(slideFrom+(e.getX()-downX)/Math.max(1,root.getWidth())*1.1f);else setReveal(slideFrom+(downY-e.getY())/travel()*1.15f);}
            else if(act==MotionEvent.ACTION_UP||act==MotionEvent.ACTION_CANCEL){
                sliding=false;maySlide=false;
                speed.computeCurrentVelocity(1000);float v=speed.getYVelocity();
                if(across){
                    float vx=speed.getXVelocity(),went=e.getX()-downX;
                    glideSide(Math.abs(vx)>d(380)?vx>0:slideFrom<.5f?went>d(80):went>-d(80));
                }else{
                float moved=downY-e.getY();   // up is positive
                boolean open=Math.abs(v)>d(420)?v<0:slideFrom<.5f?moved>d(90):moved>-d(90);
                glide(open?1:0,null);}
            }
        }
        if(act==MotionEvent.ACTION_UP||act==MotionEvent.ACTION_CANCEL){if(speed!=null){speed.recycle();speed=null;}touching=false;}
        boolean done=ours||super.dispatchTouchEvent(e);
        if(!touching)settle();
        return done;
    }

    // ---------------------------------------------------------------- home
    private void buildHome(){
        palette(true);
        LinearLayout p=pane(false);homeScroll=new ScrollView(this);homeScroll.setFillViewport(true);homeScroll.setVerticalScrollBarEnabled(false);homeScroll.setOverScrollMode(View.OVER_SCROLL_NEVER);
        LinearLayout body=column();homeScroll.addView(body);
        p.addView(homeScroll,new LinearLayout.LayoutParams(-1,0,1));
        View.OnLongClickListener options=v->{show(OPTIONS);return true;};
        body.setOnLongClickListener(options);
        add(body,clock(options),0);
        LinearLayout cards=board.build(Board.HOME);if(cards.getChildCount()>0)add(body,cards,4);
        space(body);

        if(refreshFailed){
            TextView failed=text(loaded?"Couldn't refresh apps. Showing the last known list.":"Couldn't load apps.",14,sub,false);shade(failed);add(body,failed,15);
            add(body,button("Retry app refresh",()->refresh()),4);
            add(body,button("Open Android Home settings",()->homeSettings(false)),4);
        }else if(!loaded){TextView wait=text("Loading apps…",14,sub,false);shade(wait);add(body,wait,15);}
        if(loaded&&apps.isEmpty()){TextView none=text("No launchable apps found in this profile.",14,sub,false);shade(none);add(body,none,15);}

        int card=light?0x59FFFFFF:0x59101420;
        if(style!=FOCUS){
            LinearLayout grid=homeGrid(saved("home"));
            if(style==CARDS&&grid.getChildCount()>0){grid.setBackground(glass(card,28,0x33FFFFFF));grid.setPadding(d(4),d(8),d(4),d(8));}
            add(body,grid,8);
        }
        List<Item> pinned=find(pins());
        if(!pinned.isEmpty()){
            LinearLayout dock=horiz();
            for(Item a:pinned){Cell c=cell(false,false);bind(c,a);split(dock,c.view);}
            if(style==CARDS){dock.setBackground(glass(card,28,0x33FFFFFF));dock.setPadding(d(4),d(2),d(4),d(2));}
            add(p,dock,10);
        }else if(loaded){TextView hint=text("Hold an app in All apps to add it here",14,sub,false);hint.setGravity(Gravity.CENTER);shade(hint);add(p,hint,10);}
        LinearLayout dots=horiz();dots.setGravity(Gravity.CENTER);
        for(int i=0;i<2;i++){View dot=new View(this);dot.setBackground(glass(i==1?0xFFFFFFFF:0x73FFFFFF,4,0));LinearLayout.LayoutParams q=new LinearLayout.LayoutParams(d(i==1?16:6),d(6));q.setMargins(d(3),0,d(3),0);dots.addView(dot,q);}
        dots.setPadding(0,d(8),0,d(8));dots.setContentDescription("Open the widget page");dots.setOnClickListener(v->show(SIDE));add(p,dots,4);
        add(p,searchBar(),4);

        int at=homePane==null?0:Math.max(0,root.indexOfChild(homePane));
        if(homePane!=null)root.removeView(homePane);
        homePane=p;root.addView(p,at,new FrameLayout.LayoutParams(-1,-1));
        if(drawerPane!=null){place();p.requestApplyInsets();}
    }
    private ScrollView sideScroll;
    private void buildSide(){
        palette(true);
        LinearLayout p=pane(false);p.setBackground(new ColorDrawable(0x40000000));
        LinearLayout top=horiz();TextView name=text("Widgets",25,ink,true);shade(name);top.addView(name,new LinearLayout.LayoutParams(0,-2,1));
        ImageView plus=new ImageView(this);plus.setImageResource(R.drawable.ic_plus);plus.setScaleType(ImageView.ScaleType.CENTER);plus.setColorFilter(Tones.on(colour));
        plus.setBackground(pressable(glass(colour,24,0),24));plus.setContentDescription("Add a widget");plus.setOnClickListener(v->board.choose(Board.PAGE));
        top.addView(plus,new LinearLayout.LayoutParams(d(48),d(48)));add(p,top,0);
        int at=sideScroll==null?0:sideScroll.getScrollY();
        ScrollView scroll=new ScrollView(this);scroll.setVerticalScrollBarEnabled(false);scroll.setOverScrollMode(View.OVER_SCROLL_NEVER);
        LinearLayout body=board.build(Board.PAGE);
        if(body.getChildCount()==0){TextView none=text("Tap + to add a widget.",15,sub,false);shade(none);body.addView(none);}
        else add(body,text("Hold a widget to move, resize or remove it.",13,sub,false),14);
        scroll.addView(body);p.addView(scroll,new LinearLayout.LayoutParams(-1,0,1));sideScroll=scroll;if(at>0)scroll.post(()->scroll.scrollTo(0,at));
        int index=sidePane==null?1:Math.max(0,root.indexOfChild(sidePane));if(sidePane!=null)root.removeView(sidePane);
        sidePane=p;root.addView(p,Math.min(index,root.getChildCount()),new FrameLayout.LayoutParams(-1,-1));
        if(drawerPane!=null){place();p.requestApplyInsets();}
    }
    /** Opens one of the owner's own apps if it is on this phone. */
    boolean openOwn(String part,String name){
        if(part.isEmpty())return false;String base="np.com.santoshkumaradhikari.",wanted=Model.fold(name);
        for(Item a:apps){String p=a.cn.getPackageName();if(p.startsWith(base+part)||p.startsWith("np.com.santoshkumaradhikari")&&Model.fold(a.title).startsWith(wanted)){launch(a);return true;}}
        return false;
    }
    /** Apps opened most often from here. Counted on this phone only. */
    List<Item> mostUsed(int max){
        SharedPreferences count=getSharedPreferences("used",MODE_PRIVATE);Set<String> hidden=new HashSet<>(saved("hidden"));
        List<Item> out=new ArrayList<>();for(Item a:apps)if(count.getInt(a.id,0)>0&&!hidden.contains(a.id))out.add(a);
        out.sort((a,b)->count.getInt(b.id,0)-count.getInt(a.id,0));return out.size()>max?new ArrayList<>(out.subList(0,max)):out;
    }
    private View clock(View.OnLongClickListener options){
        boolean cards=style==CARDS,focus=style==FOCUS;int on=cards?Tones.on(colour):ink;
        LinearLayout box=column();TextClock time=new TextClock(this);
        time.setTextSize(focus?84:cards?56:64);time.setTextColor(on);time.setIncludeFontPadding(false);time.setFormat12Hour("h:mm");
        time.setTypeface(Typeface.create(focus?"sans-serif-thin":cards?"sans-serif-medium":"sans-serif-light",Typeface.NORMAL));
        TextClock date=new TextClock(this);date.setFormat12Hour("EEEE, d MMMM");date.setFormat24Hour("EEEE, d MMMM");
        date.setTextSize(18);date.setTextColor(cards?on:sub);date.setTypeface(Typeface.create("sans-serif-medium",Typeface.NORMAL));
        if(!cards){shade(time);shade(date);}
        if(focus){time.setGravity(Gravity.CENTER);date.setGravity(Gravity.CENTER);}
        box.setPadding(d(cards?22:6),d(focus?64:18),d(cards?22:6),d(cards?20:12));
        add(box,time,0);add(box,date,4);
        if(cards)box.setBackground(pressable(glass(alpha(colour,0xE6),30,0),30));
        box.setContentDescription("Clock and date");box.setOnClickListener(v->openKind("clock"));box.setOnLongClickListener(options);
        return box;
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
        bar.setContentDescription("Search apps");bar.setFocusable(true);bar.setOnClickListener(v->show(DRAWER,()->{if(search!=null)typeIn(search);}));
        return bar;
    }
    private List<Item> find(List<String> ids){
        List<Item> out=new ArrayList<>();
        for(String id:ids){Item a=find(id);if(a!=null)out.add(a);}
        return out;
    }
    private Item find(String id){for(Item a:apps)if(a.id.equals(id))return a;return null;}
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
    private LinearLayout homeGrid(List<String> entries){
        List<View> tiles=new ArrayList<>();
        for(String e:entries){
            View v;
            if(Model.isFolder(e)){if(find(Model.folderApps(e)).isEmpty())continue;v=folderTile(e);}
            else{Item a=find(e);if(a==null)continue;Cell c=cell(names,false);bind(c,a);v=c.view;v.setOnLongClickListener(w->lift(w,a,a.id));}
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

    // ---------------------------------------------------------------- one app
    static final class Cell{LinearLayout view;ImageView icon;TextClock day;TextView name;Item item;}
    Cell cell(boolean named,boolean wide){
        Cell c=new Cell();int size=d(SIZE_DP[iconSize]);
        LinearLayout b=wide?horiz():column();c.view=b;
        if(wide){b.setPadding(d(8),d(6),d(8),d(6));b.setMinimumHeight(size+d(14));}
        else{b.setGravity(Gravity.CENTER_HORIZONTAL);b.setPadding(0,d(5),0,d(5));b.setMinimumHeight(size+d(named?28:10));}
        FrameLayout frame=new FrameLayout(this);frame.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO_HIDE_DESCENDANTS);
        c.icon=new ImageView(this);c.icon.setScaleType(ImageView.ScaleType.FIT_CENTER);frame.addView(c.icon,new FrameLayout.LayoutParams(size,size));
        c.day=new TextClock(this);c.day.setFormat12Hour("d");c.day.setFormat24Hour("d");c.day.setTextSize(android.util.TypedValue.COMPLEX_UNIT_PX,size*.42f);
        c.day.setTypeface(Typeface.create("sans-serif-medium",Typeface.NORMAL));c.day.setIncludeFontPadding(false);c.day.setGravity(Gravity.CENTER);c.day.setVisibility(View.GONE);
        FrameLayout.LayoutParams p=new FrameLayout.LayoutParams(size,Math.round(size*.62f));p.topMargin=Math.round(size*.32f);frame.addView(c.day,p);
        b.addView(frame,new LinearLayout.LayoutParams(size,size));
        if(named||wide){
            c.name=text("",wide?16:12,ink,false);c.name.setMaxLines(1);c.name.setEllipsize(TextUtils.TruncateAt.END);
            if(onPicture)shade(c.name);
            if(wide){LinearLayout.LayoutParams n=new LinearLayout.LayoutParams(0,-2,1);n.setMarginStart(d(16));b.addView(c.name,n);}
            else{c.name.setGravity(Gravity.CENTER);add(b,c.name,5);}
        }
        b.setBackground(pressable(null,18));b.setFocusable(true);
        b.setOnClickListener(v->{if(c.item!=null)launch(c.item);});
        b.setOnLongClickListener(v->{if(c.item!=null)menu(c.item);return true;});springy(b);
        return c;
    }
    void bind(Cell c,Item a){
        c.item=a;setIcon(c.icon,a);if(c.name!=null)c.name.setText(a.title);
        boolean day=look!=PACK&&own(a)!=0&&"calendar".equals(kind(a));c.day.setVisibility(day?View.VISIBLE:View.GONE);
        if(day)c.day.setTextColor(look==IconSet.TINTED?Tones.mix(colour,Color.BLACK,.35f):0xFF1D2740);
        c.view.setContentDescription(a.title);
    }
    private boolean usedChanged;
    private void launch(Item a){
        try{
             Intent i=new Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER).setComponent(a.cn);
             i.setFlags(Intent.FLAG_ACTIVITY_NEW_TASK|Intent.FLAG_ACTIVITY_RESET_TASK_IF_NEEDED);startActivity(i);
             SharedPreferences count=getSharedPreferences("used",MODE_PRIVATE);count.edit().putInt(a.id,count.getInt(a.id,0)+1).apply();usedChanged=true;
        }catch(ActivityNotFoundException|SecurityException ex){Toast.makeText(this,"App is no longer available",Toast.LENGTH_SHORT).show();refresh();}
    }
    private void menu(Item a){
        if(isFinishing()||isDestroyed())return;
        new AlertDialog.Builder(this).setTitle(a.title).setItems(new String[]{
            Model.onHome(saved("home"),a.id)?"Remove from Home":"Add to Home",
            pins().contains(a.id)?"Remove from dock":"Pin to dock","Hide from All apps","App info","Uninstall"},(q,w)->{
                if(w==0)toggleHome(a);else if(w==1)toggleDock(a);else if(w==2)hide(a);else if(w==3)info(a,Settings.ACTION_APPLICATION_DETAILS_SETTINGS);else info(a,Intent.ACTION_DELETE);
            }).show();
    }
    private void info(Item a,String action){
        try{startActivity(new Intent(action,android.net.Uri.fromParts("package",a.cn.getPackageName(),null)));}
        catch(ActivityNotFoundException|SecurityException ignored){Toast.makeText(this,"Not available for this app",Toast.LENGTH_SHORT).show();}
    }
    private List<String> pins(){return saved("pins");}
    List<String> saved(String key){String all=prefs.getString(key,"");return all.isEmpty()?new ArrayList<>():new ArrayList<>(Arrays.asList(all.split("\n")));}
    void save(String key,List<String> ids){prefs.edit().putString(key,String.join("\n",ids)).apply();}
    void say(String message){Toast.makeText(this,message,Toast.LENGTH_SHORT).show();}
    private void toggleHome(Item a){
        List<String> home=saved("home");boolean there=Model.onHome(home,a.id);
        if(!there&&home.size()>=Model.MAX_HOME){say("Home is full. Remove an app or make a folder first.");return;}
        if(there)home=Model.takeOff(home,a.id);else home.add(a.id);
        save("home",home);say((there?"Removed from ":"Added to ")+"Home");homeChanged();
    }
    private void toggleDock(Item a){
        List<String> old=pins();
        if(loaded&&!refreshFailed){Set<String> have=new HashSet<>();for(Item x:apps)have.add(x.id);old=Model.prunePins(old,have);}
        if(old.size()>=Model.MAX_DOCK&&!old.contains(a.id)){say("Dock is full. Remove an app first.");return;}
        List<String> next=Model.pin(old,a.id);save("pins",next);say(next.contains(a.id)?"Added to Dock":"Removed from Dock");homeChanged();
    }
    private void hide(Item a){
        List<String> hidden=saved("hidden");if(!hidden.contains(a.id))hidden.add(a.id);save("hidden",hidden);renderDrawer();
        say("Hidden. Bring it back in Glass Home settings.");
    }

    // ---------------------------------------------------------------- folders: hold an app on Home, then drop it on another
    private static final class Drag{final Item item;final String entry;final View from;boolean left,used;Drag(Item i,String e,View v){item=i;entry=e;from=v;}}
    private void still(Drag g){if(isDestroyed())return;if(g.item!=null)menu(g.item);else showFolder(g.entry);}
    private boolean lift(View v,Item a,String entry){
        Drag drag=new Drag(a,entry,v);
        boolean started=v.startDragAndDrop(ClipData.newPlainText("app",a==null?"Folder":a.title),new View.DragShadowBuilder(v),drag,0);
        if(started){dragging=true;v.setAlpha(.35f);}else still(drag);      // TalkBack and keyboards cannot drag, so they get the menu
        return true;
    }
    private static int zone(View v,DragEvent e,Drag g){float x=e.getX()/Math.max(1,v.getWidth());return g.item==null?(x<.5f?-1:1):x<.24f?-1:x>.76f?1:0;}
    private boolean over(View v,DragEvent e,String entry){
        if(!(e.getLocalState() instanceof Drag))return false;
        Drag drag=(Drag)e.getLocalState();
        switch(e.getAction()){
            case DragEvent.ACTION_DRAG_ENTERED:
                return true;
            case DragEvent.ACTION_DRAG_LOCATION:{
                if(v==drag.from)return true;
                int zone=zone(v,e,drag);if(Integer.valueOf(zone).equals(v.getTag()))return true;v.setTag(zone);
                // The middle joins the two apps. Either side makes room beside this one.
                v.animate().scaleX(zone==0?1.14f:.94f).scaleY(zone==0?1.14f:.94f).translationX(-zone*d(9)).setDuration(120).start();
                return true;}
            case DragEvent.ACTION_DRAG_EXITED:
                if(v==drag.from)drag.left=true;else{v.setTag(null);v.animate().scaleX(1).scaleY(1).translationX(0).setDuration(120).start();}
                return true;
            case DragEvent.ACTION_DROP:
                drag.used=true;
                if(v==drag.from){if(!drag.left)ui.post(()->still(drag));}
                else{
                    int zone=zone(v,e,drag);
                    save("home",zone==0?Model.drop(saved("home"),drag.entry,entry):Model.move(saved("home"),drag.entry,entry,zone>0));redrawLater=true;
                }
                return true;
            case DragEvent.ACTION_DRAG_ENDED:
                v.animate().cancel();v.setTag(null);v.setTranslationX(0);v.setScaleX(1);v.setScaleY(1);
                if(v==drag.from){dragging=false;v.setAlpha(1);if(!drag.used&&!drag.left)ui.post(()->still(drag));settle();}
                return true;
            default:return true;
        }
    }
    private View folderTile(String entry){
        String name=Model.folderName(entry);List<Item> inside=find(Model.folderApps(entry));
        int size=d(SIZE_DP[iconSize]),small=Math.round(size*.33f),gap=d(2);
        LinearLayout b=column();b.setGravity(Gravity.CENTER_HORIZONTAL);b.setPadding(0,d(5),0,d(5));b.setMinimumHeight(size+d(names?28:10));
        LinearLayout disc=column();disc.setGravity(Gravity.CENTER);disc.setBackground(glass(light?0xB3FFFFFF:0xB3181D2B,SIZE_DP[iconSize]*(shape==0?.5f:.27f),0));
        for(int r=0;r<2;r++){
            LinearLayout row=horiz();
            for(int c=0;c<2;c++){
                int n=r*2+c;LinearLayout.LayoutParams p=new LinearLayout.LayoutParams(small,small);p.setMargins(gap/2,gap/2,gap/2,gap/2);
                if(n<inside.size()){ImageView i=new ImageView(this);i.setScaleType(ImageView.ScaleType.FIT_CENTER);setIcon(i,inside.get(n));row.addView(i,p);}else row.addView(new View(this),p);
            }
            disc.addView(row,new LinearLayout.LayoutParams(-2,-2));
        }
        disc.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO_HIDE_DESCENDANTS);
        b.addView(disc,new LinearLayout.LayoutParams(size,size));
        if(names){TextView label=text(name,12,ink,false);label.setMaxLines(1);label.setEllipsize(TextUtils.TruncateAt.END);label.setGravity(Gravity.CENTER);shade(label);add(b,label,5);}
        b.setBackground(pressable(null,18));
        b.setContentDescription(name+" folder, "+inside.size()+" apps");b.setFocusable(true);
        b.setOnClickListener(v->showFolder(entry));b.setOnLongClickListener(v->lift(v,null,entry));springy(b);
        return b;
    }
    private void closeFolder(){if(openFolder!=null){Dialog old=openFolder;openFolder=null;old.dismiss();}}
    private void showFolder(String entry){
        closeFolder();
        Dialog box=new Dialog(this);box.requestWindowFeature(Window.FEATURE_NO_TITLE);
        palette(false);
        LinearLayout body=column();body.setPadding(d(18),d(16),d(18),d(18));body.setBackground(glass(surface,28,edge));
        EditText name=new EditText(this);name.setText(Model.folderName(entry));name.setTextColor(ink);name.setTextSize(20);name.setSingleLine(true);
        name.setContentDescription("Folder name");name.setBackground(null);name.setPadding(d(4),0,d(4),0);name.setMinHeight(d(48));
        name.setInputType(android.text.InputType.TYPE_CLASS_TEXT|android.text.InputType.TYPE_TEXT_FLAG_CAP_SENTENCES);name.setImeOptions(EditorInfo.IME_ACTION_DONE);
        name.setFilters(new InputFilter[]{new InputFilter.LengthFilter(30)});add(body,name,0);
        List<View> tiles=new ArrayList<>();
        for(Item a:find(Model.folderApps(entry))){
            Cell c=cell(true,false);bind(c,a);c.view.setOnClickListener(w->{box.dismiss();launch(a);});
            c.view.setOnLongClickListener(w->{box.dismiss();menu(a);return true;});tiles.add(c.view);
        }
        ScrollView scroll=new ScrollView(this);scroll.addView(rows(tiles));body.addView(scroll,new LinearLayout.LayoutParams(-1,-2));
        LinearLayout holder=column();holder.setPadding(d(16),0,d(16),0);holder.addView(body,new LinearLayout.LayoutParams(-1,-2));
        box.setContentView(holder);box.setCanceledOnTouchOutside(true);holder.setOnClickListener(v->box.dismiss());body.setClickable(true);
        box.setOnDismissListener(x->{
            if(openFolder==box)openFolder=null;
            String now=name.getText().toString();List<String> home=saved("home");int at=home.indexOf(entry);
            if(at>=0&&!now.trim().equals(Model.folderName(entry))){home.set(at,Model.folder(now,Model.folderApps(entry)));save("home",home);redrawLater=true;}
            if(!isDestroyed())settle();
        });
        Window w=box.getWindow();
        if(w!=null){w.setBackgroundDrawable(new ColorDrawable(Color.TRANSPARENT));w.setSoftInputMode(WindowManager.LayoutParams.SOFT_INPUT_STATE_ALWAYS_HIDDEN);}
        openFolder=box;box.show();
        if(w!=null)w.setLayout(-1,-2);
        body.setFocusableInTouchMode(true);body.requestFocus();
        body.setScaleX(.86f);body.setScaleY(.86f);body.setAlpha(0);body.animate().alpha(1).scaleX(1).scaleY(1).setDuration(200).setInterpolator(new DecelerateInterpolator(2)).start();
    }

    // ---------------------------------------------------------------- all apps
    private void header(LinearLayout p,String title){
        LinearLayout row=horiz();row.addView(text(title,25,ink,true),new LinearLayout.LayoutParams(0,-2,1));
        row.addView(button("Home",()->show(HOME)),new LinearLayout.LayoutParams(d(82),-2));add(p,row,0);
    }
    private void buildDrawer(){
        palette(false);
        LinearLayout p=pane(true);p.setClickable(true);pager=null;pagesBox=null;pagesShown="";
        boolean paged=drawerStyle==PAGES;
        if(paged)palette(true);
        // Pages sit on a dark glass layer, so the wallpaper glows through.
        p.setBackground(paged?new ColorDrawable(alpha(Tones.mix(colour,0xFF12141E,.90f),0xD9)):glass(surface,0,0));
        if(paged){
            LinearLayout top=horiz();result=text("",14,sub,true);top.addView(result,new LinearLayout.LayoutParams(0,-2,1));
            ImageView more=new ImageView(this);more.setImageResource(R.drawable.ic_tune);more.setColorFilter(Color.WHITE);more.setScaleType(ImageView.ScaleType.CENTER);more.setBackground(pressable(null,24));
            more.setContentDescription("All apps settings");more.setOnClickListener(v->show(OPTIONS));top.addView(more,new LinearLayout.LayoutParams(d(48),d(48)));p.setContentDescription("All apps");add(p,top,0);
        }else{header(p,"All apps");result=text("",13,sub,true);add(p,result,8);}
        suggested=column();add(p,suggested,0);
        if(drawerStyle==LETTERS){ListView l=new ListView(this);l.setDivider(null);drawerGrid=l;}
        else{GridView g=new GridView(this);g.setNumColumns(gridColumns());g.setVerticalSpacing(d(drawerStyle==GROUPS?10:2));g.setHorizontalSpacing(d(drawerStyle==GROUPS?10:3));drawerGrid=g;}
        drawerGrid.setClipToPadding(false);drawerGrid.setPadding(0,d(8),0,0);drawerGrid.setVerticalScrollBarEnabled(false);drawerGrid.setSelector(new ColorDrawable(Color.TRANSPARENT));
        drawerAdapter=new DrawerAdapter();drawerGrid.setAdapter(drawerAdapter);
        letters=new AlphabetBar(this,sub,accent,android.util.TypedValue.applyDimension(android.util.TypedValue.COMPLEX_UNIT_SP,11,getResources().getDisplayMetrics()),n->{if(n<letterStarts.size())drawerGrid.setSelection(letterStarts.get(n));});
        LinearLayout both=horiz();both.addView(drawerGrid,new LinearLayout.LayoutParams(0,-1,1));both.addView(letters,new LinearLayout.LayoutParams(d(26),-1));
        if(paged){
            pagesBox=new FrameLayout(this);p.addView(pagesBox,new LinearLayout.LayoutParams(-1,0,1));
            pagesBox.addOnLayoutChangeListener((v,l,t,r,b,ol,ot,or,ob)->{if(b-t!=ob-ot||r-l!=or-ol)v.post(this::renderPages);});
            dots=horiz();dots.setGravity(Gravity.CENTER);dots.setMinimumHeight(d(28));add(p,dots,2);
        }else p.addView(both,new LinearLayout.LayoutParams(-1,0,1));
        search=new EditText(this);search.setTextColor(ink);search.setHintTextColor(sub);search.setHint("Search installed apps");
        search.setContentDescription("Search installed apps");search.setSingleLine(true);search.setTextSize(16);
        search.setText(drawerQuery);search.setSelection(search.length());
        search.setImeOptions(EditorInfo.IME_ACTION_GO);search.setInputType(android.text.InputType.TYPE_CLASS_TEXT);search.setPadding(d(17),0,d(14),0);
        search.setMinHeight(d(53));search.setBackground(paged?glass(0x40000000,26,0x40FFFFFF):glass(panel,26,edge));
        if(paged){search.setHint("Search");search.setGravity(Gravity.CENTER);LinearLayout.LayoutParams q=new LinearLayout.LayoutParams(-1,-2);q.setMargins(d(52),d(6),d(52),0);p.addView(search,q);}else add(p,search,8);
        search.setOnEditorActionListener((v,id,event)->{
            if(id!=EditorInfo.IME_ACTION_GO||search.length()==0||drawerAdapter.shown.isEmpty())return false;
            launch(drawerAdapter.shown.get(0));return true;
        });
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
        List<Item> shown=drawerAdapter.shown;int cols=Model.cols(layout),rows=Math.max(2,Math.min(6,pagesBox.getHeight()/(d(SIZE_DP[iconSize])+d(50)))),per=cols*rows;
        StringBuilder sign=new StringBuilder().append(cols).append('x').append(rows).append('x').append(pagesBox.getWidth());for(Item a:shown)sign.append('|').append(a.id);
        if(sign.toString().equals(pagesShown))return;
        int at=pager!=null&&search.length()==0?pager.page():0;pagesShown=sign.toString();palette(true);
        Pager next=new Pager(this,this::paintDots);int count=Math.max(1,(shown.size()+per-1)/per);
        for(int n=0;n<count;n++){
            LinearLayout sheet=column();
            for(int r=0;r<rows;r++){
                LinearLayout row=horiz();row.setGravity(Gravity.CENTER);
                for(int c=0;c<cols;c++){int i=(n*rows+r)*cols+c;if(i<shown.size()){Cell cell=cell(true,false);bind(cell,shown.get(i));split(row,cell.view);}else gap(row);}
                sheet.addView(row,new LinearLayout.LayoutParams(-1,0,1));
            }
            next.addView(sheet);
        }
        pager=next;pagesBox.removeAllViews();pagesBox.addView(next,new FrameLayout.LayoutParams(-1,-1));
        dots.removeAllViews();
        for(int n=0;n<count&&count>1;n++){final int to=n;View dot=new View(this);FrameLayout hit=new FrameLayout(this);hit.addView(dot,new FrameLayout.LayoutParams(d(8),d(8),Gravity.CENTER));hit.setContentDescription("Page "+(n+1)+" of "+count);hit.setOnClickListener(v->pager.go(to,true));dots.addView(hit,new LinearLayout.LayoutParams(d(20),d(28)));}
        next.go(Math.min(at,count-1),false);
    }
    private void paintDots(int page){
        for(int i=0;i<dots.getChildCount();i++)((ViewGroup)dots.getChildAt(i)).getChildAt(0).setBackground(glass(i==page?0xFFFFFFFF:0x66FFFFFF,4,0));
    }
    private int gridColumns(){
        if(drawerStyle==GROUPS&&(search==null||search.length()==0))return getResources().getConfiguration().orientation==Configuration.ORIENTATION_LANDSCAPE?4:2;
        return drawerStyle==LIST?1:drawerStyle==COMPACT?Model.cols(layout)+1:Model.cols(layout);
    }
    private static final class Group{final String title;final List<Item> items=new ArrayList<>();Group(String t){title=t;}}
    private void renderDrawer(){
        if(search==null||drawerAdapter==null)return;
        boolean searching=search.length()>0;
        String[] words=Model.fold(search.getText().toString()).split("\\s+");
        Set<String> hidden=new HashSet<>(saved("hidden"));
        List<Item> shown=new ArrayList<>();for(Item a:apps)if(!hidden.contains(a.id)&&Model.matchesKey(words,a.key))shown.add(a);
        result.setText(refreshFailed?(loaded?"Couldn't refresh · showing last known apps":"Couldn't load apps · return Home to retry"):
            !loaded?"Loading apps…":shown.isEmpty()?"No apps match your search.":shown.size()+(shown.size()==1?" app":" apps"));

        drawerAdapter.shown=shown;
        if(drawerStyle==PAGES){letters.setLetters(new ArrayList<>());renderPages();return;}
        palette(false);suggested.removeAllViews();
        List<Item> top=suggest&&!searching?mostUsed(Model.cols(layout)):new ArrayList<>();
        if(top.size()>=2){
            LinearLayout row=horiz();for(int i=0;i<Model.cols(layout);i++){if(i<top.size()){Cell c=cell(true,false);bind(c,top.get(i));split(row,c.view);}else gap(row);}
            LinearLayout box=column();box.setBackground(glass(panel,24,edge));box.setPadding(d(4),d(8),d(4),d(4));
            TextView t=text("Suggested",13,accent,true);t.setPadding(d(12),0,0,0);box.addView(t);add(box,row,2);add(suggested,box,10);
        }

        List<String> found=new ArrayList<>();letterStarts=new ArrayList<>();List<Object> entries=new ArrayList<>();
        if(drawerStyle==GROUPS&&!searching){
            Group[] g=new Group[Model.GROUPS.length];
            for(Item a:shown){int n=Model.group(kind(a),a.ri.activityInfo.applicationInfo.category,a.cn.getPackageName(),a.title);if(g[n]==null)g[n]=new Group(Model.GROUPS[n]);g[n].items.add(a);}
            for(Group x:g)if(x!=null)entries.add(x);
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
            if(!searching)for(int i=0;i<shown.size();i++){String l=Model.letter(shown.get(i).title);if(!found.contains(l)){found.add(l);letterStarts.add(i);}}
        }
        letters.setLetters(found);letters.setVisibility(drawerStyle==GROUPS?View.GONE:letters.getVisibility());
        if(drawerGrid instanceof GridView&&((GridView)drawerGrid).getNumColumns()!=gridColumns())((GridView)drawerGrid).setNumColumns(gridColumns());
        drawerAdapter.shown=shown;drawerAdapter.entries=entries;drawerAdapter.notifyDataSetChanged();drawerGrid.setSelection(0);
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
            Object o=entries.get(position);palette(false);
            switch(getItemViewType(position)){
                case 0:{Cell c;if(old!=null)c=(Cell)old.getTag();else{c=cell(true,drawerStyle==LIST);c.view.setTag(c);}bind(c,(Item)o);return c.view;}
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
                box=column();box.setPadding(d(8),d(12),d(8),d(8));box.setBackground(pressable(glass(panel,26,edge),26));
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
    private void showGroup(Group g){
        closeFolder();Dialog box=new Dialog(this);box.requestWindowFeature(Window.FEATURE_NO_TITLE);palette(false);
        LinearLayout body=column();body.setPadding(d(18),d(18),d(18),d(18));body.setBackground(glass(surface,28,edge));body.addView(text(g.title,20,ink,true));
        List<View> tiles=new ArrayList<>();
        for(Item a:g.items){Cell c=cell(true,false);bind(c,a);c.view.setOnClickListener(w->{box.dismiss();launch(a);});c.view.setOnLongClickListener(w->{box.dismiss();menu(a);return true;});tiles.add(c.view);}
        ScrollView scroll=new ScrollView(this);scroll.addView(rows(tiles));LinearLayout.LayoutParams q=new LinearLayout.LayoutParams(-1,-2);q.topMargin=d(10);body.addView(scroll,q);
        LinearLayout holder=column();holder.setPadding(d(16),d(40),d(16),d(40));holder.addView(body,new LinearLayout.LayoutParams(-1,-2));box.setContentView(holder);holder.setOnClickListener(v->box.dismiss());body.setClickable(true);
        box.setOnDismissListener(x->{if(openFolder==box)openFolder=null;if(!isDestroyed())settle();});
        Window w=box.getWindow();if(w!=null)w.setBackgroundDrawable(new ColorDrawable(Color.TRANSPARENT));
        openFolder=box;box.show();if(w!=null)w.setLayout(-1,-2);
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

    // ---------------------------------------------------------------- settings
    private void title(LinearLayout c,String s){add(c,text(s,18,ink,true),22);}
    private void note(LinearLayout c,String s){add(c,text(s,14,sub,false),6);}
    private void set(String key,int value){prefs.edit().putInt(key,value).apply();}
    private void set(String key,boolean value){prefs.edit().putBoolean(key,value).apply();}
    /** After a choice: rebuild everything behind settings and stay at the same place in the list. */
    private void changed(){build();prepareIcons();}
    private interface Chosen{void at(int n);}
    private void choices(LinearLayout c,String[] labels,int now,Chosen then){
        int per=labels.length==4?2:3;
        for(int start=0;start<labels.length;start+=per){
            LinearLayout row=horiz();for(int i=start;i<Math.min(start+per,labels.length);i++){final int n=i;split(row,pick(labels[i],now==i,()->{then.at(n);changed();}));}add(c,row,8);
        }
    }
    private void buildOptions(){
        palette(false);int at=optionsScroll==null?optionsAt:optionsScroll.getScrollY();
        LinearLayout p=pane(false);p.setBackground(glass(surface,0,0));p.setClickable(true);
        header(p,"Glass Home settings");
        ScrollView scroll=new ScrollView(this);scroll.setVerticalScrollBarEnabled(false);LinearLayout c=column();scroll.addView(c);
        p.addView(scroll,new LinearLayout.LayoutParams(-1,0,1));

        title(c,"Colour");
        for(int i=0;i<Tones.NAMES.length;i+=4){
            LinearLayout row=horiz();row.setGravity(Gravity.TOP);
            for(int k=i;k<i+4&&k<Tones.NAMES.length;k++){
                final int n=k;LinearLayout b=column();b.setGravity(Gravity.CENTER_HORIZONTAL);b.setPadding(0,d(6),0,d(6));
                TextView dot=text(theme==k?"✓":"",22,Tones.on(Tones.COLOURS[k]),true);dot.setGravity(Gravity.CENTER);
                GradientDrawable g=glass(Tones.COLOURS[k],28,0);if(theme==k)g.setStroke(d(3),ink);dot.setBackground(g);
                b.addView(dot,new LinearLayout.LayoutParams(d(54),d(54)));
                TextView label=text(Tones.NAMES[k],12,ink,theme==k);label.setGravity(Gravity.CENTER);add(b,label,5);
                b.setBackground(pressable(null,18));b.setFocusable(true);b.setContentDescription(Tones.NAMES[k]+" colour"+(theme==k?", selected":""));springy(b);
                b.setOnClickListener(v->{theme=n;set("theme",n);if(scene!=OWN_WALLPAPER){scene=Tones.SCENE[n];set("scene",scene);}changed();});split(row,b);
            }
            add(c,row,6);
        }
        title(c,"Home style");choices(c,STYLES,style,n->{style=n;set("style",n);});
        note(c,style==CLEAN?"A light clock with your apps on the wallpaper.":style==CARDS?"A coloured clock card, with your apps on frosted panels.":"Just a large clock, the dock and search. Your Home apps are kept for the other styles.");
        title(c,"Widgets");
        LinearLayout w1=horiz();split(w1,button("Add to Home",()->board.choose(Board.HOME)));split(w1,button("Add to widget page",()->board.choose(Board.PAGE)));add(c,w1,8);
        add(c,button("Open the widget page",()->show(SIDE)),8);
        note(c,"You can also swipe right on Home. Hold a widget to move, resize or remove it.");
        title(c,"Light or dark");choices(c,new String[]{"System","Light","Dark"},tone,n->{tone=n;set("tone",n);});

        title(c,"Wallpaper");
        for(int i=0;i<Scenes.NAMES.length;i+=4){
            LinearLayout row=horiz();
            for(int k=i;k<i+4;k++){
                if(k>=Scenes.NAMES.length){gap(row);continue;}
                final int n=k;TextView w=text((scene==k?"✓ ":"")+Scenes.NAMES[k],11,Color.WHITE,true);
                w.setGravity(Gravity.BOTTOM|Gravity.START);w.setPadding(d(8),0,d(4),d(7));w.setMinHeight(d(118));w.setMaxLines(2);shade(w);
                w.setBackground(pressable(new Scenery(k,d(16)),16));w.setFocusable(true);springy(w);
                w.setContentDescription(Scenes.NAMES[k]+" wallpaper"+(scene==k?", selected":""));
                w.setOnClickListener(v->{scene=n;set("scene",n);changed();});split(row,w);
            }
            add(c,row,8);
        }
        LinearLayout mine=horiz();
        split(mine,pick("My phone wallpaper",scene==OWN_WALLPAPER,()->{scene=OWN_WALLPAPER;set("scene",scene);changed();}));
        split(mine,button("Change it",()->{
            try{startActivity(Intent.createChooser(new Intent(Intent.ACTION_SET_WALLPAPER),"Choose wallpaper"));}catch(ActivityNotFoundException|SecurityException e){say("Open Android Settings to change your wallpaper.");}
        }));add(c,mine,10);

        title(c,"Icon colours");choices(c,LOOKS,look,n->{look=n;set("look",n);});
        note(c,look==IconSet.TINTED?"Every icon in shades of your theme colour.":look==IconSet.ORIGINAL?"Every app's own icon.":look==PACK?"Uses an icon pack you have installed. Apps the pack does not cover get a Glass Home icon.":"Glass Home icons for your phone's own apps. Other apps keep their own icon.");
        if(look==PACK){
            List<String[]> packs=IconPack.installed(getPackageManager());
            if(packs.isEmpty())note(c,"No icon packs found on this phone.");
            for(String[] x:packs)add(c,pick(x[1],x[0].equals(packName),()->{packName=x[0];prefs.edit().putString("pack",packName).apply();changed();}),6);
            add(c,button("Find icon packs in Google Play",()->{
                try{startActivity(new Intent(Intent.ACTION_VIEW,android.net.Uri.parse("market://search?q=icon%20pack&c=apps")));}catch(ActivityNotFoundException|SecurityException e){say("Google Play is not available");}
            }),6);
        }
        title(c,"Icon shape");choices(c,IconSet.SHAPES,shape,n->{shape=n;set("shape",n);});
        title(c,"Icon size");choices(c,SIZES,iconSize,n->{iconSize=n;set("size",n);});
        title(c,"Apps in each row");choices(c,new String[]{"4 in a row","5 in a row"},Model.cols(layout)-4,n->{layout=n;set("layout",n);});
        title(c,"App names on Home");choices(c,new String[]{"Show names","Hide names"},names?0:1,n->{names=n==0;set("names",names);});
        title(c,"All apps layout");choices(c,DRAWERS,drawerStyle,n->{drawerStyle=n;set("allApps",n);});
        title(c,"Suggested apps");choices(c,new String[]{"Show","Hide"},suggest?0:1,n->{suggest=n==0;set("suggest",suggest);});
        note(c,"The apps you open most, at the top of All apps. Counted on this phone only.");
        title(c,"Swipe down on Home");choices(c,PULLS,pull,n->{pull=n;set("pull",n);});

        List<Item> hidden=find(saved("hidden"));
        title(c,"Hidden apps");
        if(hidden.isEmpty())note(c,"None. Hold an app in All apps to hide it. Hidden apps still work and are not locked.");
        else for(Item a:hidden)add(c,button("Show "+a.title,()->{List<String> h=saved("hidden");h.remove(a.id);save("hidden",h);renderDrawer();buildOptions();}),6);

        title(c,"Default launcher");
        note(c,defaultHome()?"Glass Home is your current Home app.":"Try Glass Home without changing your Home app.");
        if(!defaultHome())add(c,button("Set Glass Home as Home",()->homeSettings(true)),8);
        add(c,button("Switch Home app in Android Settings",()->homeSettings(false)),8);
        note(c,"To go back on Samsung, choose One UI Home in Default apps → Home app. Glass Home cannot change Quick Settings, the lock screen, Always-On Display or biometrics.");
        TextView foot=text("Independent preview · No ads, accounts or internet access",13,accent,true);foot.setPadding(0,0,0,d(24));add(c,foot,18);

        if(optionsPane!=null)root.removeView(optionsPane);
        optionsPane=p;optionsScroll=scroll;root.addView(p,new FrameLayout.LayoutParams(-1,-1));p.requestApplyInsets();
        optionsAt=0;if(at>0)scroll.post(()->scroll.scrollTo(0,at));
    }
    private int optionsAt;
}
