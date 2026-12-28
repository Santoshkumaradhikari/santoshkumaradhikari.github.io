package np.com.santoshkumaradhikari.glasshome;

import android.app.*;
import android.content.*;
import android.graphics.*;
import android.graphics.drawable.GradientDrawable;
import android.net.Uri;
import android.os.Build;
import android.provider.Settings;
import android.view.*;
import android.widget.*;
import java.util.*;

/** Everything in Glass Home settings: a short list of sections, then one section at a time. */
final class Options {
    static final String[] NAMES={"Launcher style","Colour and style","Wallpaper","Icons","Home screen","Widgets","Live news and sync","All apps","Gestures","Hidden apps","Backup and reset","Home app and about"};
    private static final int[] ICONS={R.drawable.ic_modes,R.drawable.ic_style,R.drawable.ic_wallpaper,R.drawable.ic_apps,R.drawable.ic_home,R.drawable.ic_widget,R.drawable.ic_again,R.drawable.ic_grid,R.drawable.ic_touch,R.drawable.ic_hide,R.drawable.ic_save,R.drawable.ic_info};
    private static final int HIDDEN=9;
    private final HomeActivity h;int section=-1;
    Options(HomeActivity h){this.h=h;}
    int find(String name){for(int i=0;i<NAMES.length;i++)if(NAMES[i].equals(name))return i;return -1;}

    void fill(LinearLayout c){
        switch(section){
            case 0:kinds(c);break;
            case 1:style(c);break;
            case 2:wallpaper(c);break;
            case 3:icons(c);break;
            case 4:home(c);break;
            case 5:widgets(c);break;
            case 6:live(c);break;
            case 7:drawer(c);break;
            case 8:gestures(c);break;
            case HIDDEN:hidden(c);break;
            case 10:backup(c);break;
            case 11:about(c);break;
            default:list(c);break;
        }
    }
    private void list(LinearLayout c){
        if(!h.defaultHome()){
            LinearLayout b=h.column();b.setPadding(h.d(18),h.d(16),h.d(18),h.d(16));b.setBackground(h.glass(h.colour,26,0));int on=Tones.on(h.colour);
            b.addView(h.text("Glass Home is not your Home app yet",16,on,true));h.add(b,h.text("App shortcuts and websites on Home need this. You can switch back at any time.",13,on,false),3);
            TextView go=h.text("Set Glass Home as Home",14,h.colour,true);go.setGravity(Gravity.CENTER);go.setMinHeight(h.d(46));go.setBackground(h.pressable(h.glass(0xFFFFFFFF,23,0),23));go.setTextColor(Tones.readable(h.colour,0xFFFFFFFF));go.setOnClickListener(v->h.homeSettings(true));h.add(b,go,12);h.add(c,b,14);
        }
        int hidden=h.find(h.saved("hidden")).size();int[] g=Model.grid(h.grid);
        String[] now={Modes.NAMES[h.mode],Tones.NAMES[h.theme]+" · "+HomeActivity.STYLES[h.style],h.scene==HomeActivity.OWN_WALLPAPER?"My phone wallpaper":Scenes.NAMES[h.scene],HomeActivity.LOOKS[h.look]+" · "+IconSet.SHAPES[h.shape],
            g[0]+" × "+g[1]+" · "+h.desk.pages.size()+(h.desk.pages.size()==1?" page":" pages")+(h.locked?" · Locked":""),"Add to Home or the widget page",(h.live.on()?"News on":"News off")+" · "+(h.sync.on()?"Sync on":"Sync off"),HomeActivity.DRAWERS[h.drawerStyle]+" · "+Model.cols(h.layout)+" across",
            "Swipe down: "+HomeActivity.PULLS[h.pull].toLowerCase(Locale.ENGLISH),hidden==0?"None":hidden==1?"1 app":hidden+" apps","Save your layout to a file","Version "+version()};
        LinearLayout box=h.column();box.setPadding(h.d(6),h.d(6),h.d(6),h.d(6));box.setBackground(h.glass(h.panelFill(),26,h.edge()));
        for(int i=0;i<NAMES.length;i++){
            final int n=i;android.graphics.drawable.Drawable d=h.getDrawable(ICONS[i]).mutate();d.setTint(h.accent());View r=Panel.line(h,d,26,NAMES[i],now[i],()->{if(n==HIDDEN&&h.prefs.getBoolean("hiddenLock",false))h.unlock(()->h.section(n));else h.section(n);});r.setMinimumHeight(h.d(60));box.addView(r);
        }
        h.add(c,box,14);
    }
    private String version(){try{return h.getPackageManager().getPackageInfo(h.getPackageName(),0).versionName;}catch(android.content.pm.PackageManager.NameNotFoundException e){return "";}}

    // ---------------------------------------------------------------- parts
    private void title(LinearLayout c,String s){h.add(c,h.text(s,18,h.ink(),true),22);}
    private void note(LinearLayout c,String s){h.add(c,h.text(s,14,h.sub(),false),6);}
    private void set(String key,int value){h.prefs.edit().putInt(key,value).apply();}
    private void set(String key,boolean value){h.prefs.edit().putBoolean(key,value).apply();}
    private interface Chosen{void at(int n);}
    private void choices(LinearLayout c,String[] labels,int now,Chosen then){
        int per=labels.length%3==0||labels.length==5?3:2;
        for(int start=0;start<labels.length;start+=per){
            LinearLayout row=h.horiz();for(int i=start;i<Math.min(start+per,labels.length);i++){final int n=i;h.split(row,h.pick(labels[i],now==i,()->{then.at(n);h.changed();}));}
            h.add(c,row,8);
        }
    }
    private void saved(LinearLayout c,String key,String[] labels,int now){choices(c,labels,now,n->set(key,n));}
    private void yes(LinearLayout c,String key,String on,String off,boolean now){choices(c,new String[]{on,off},now?0:1,n->set(key,n==0));}

    private void kinds(LinearLayout c){
        note(c,"Five ways for Home to work. Your pages, dock and folders are kept when you change.");
        for(int i=0;i<Modes.NAMES.length;i++){
            final int n=i;boolean on=h.mode==i;LinearLayout r=h.horiz();r.setPadding(h.d(14),h.d(14),h.d(14),h.d(14));GradientDrawable g=h.glass(h.panelFill(),26,h.edge());if(on)g.setStroke(h.d(3),h.accent());r.setBackground(h.pressable(g,26));
            View pic=new View(h);pic.setBackground(new Modes.Sketch(i,h.colour,h.d(1)));r.addView(pic,new LinearLayout.LayoutParams(h.d(66),h.d(124)));
            LinearLayout t=h.column();t.addView(h.text(Modes.NAMES[i]+(on?"  ✓":""),19,h.ink(),true));h.add(t,h.text(Modes.ABOUT[i],14,h.sub(),false),4);
            LinearLayout.LayoutParams q=new LinearLayout.LayoutParams(0,-2,1);q.setMarginStart(h.d(16));r.addView(t,q);
            r.setContentDescription(Modes.NAMES[i]+" style"+(on?", selected":""));r.setFocusable(true);r.setOnClickListener(v->{if(h.mode==n)h.show(HomeActivity.HOME);else{set("mode",n);h.changed();h.say(Modes.NAMES[n]+" is on. Press Home to see it.");}});h.add(c,r,10);
        }
        if(!h.docked()){title(c,"Favourites");h.add(c,h.button("Choose favourites",h::chooseFavs),8);note(c,"They show in the order you tap them. Hold one on Home to move it up or take it out.");}
    }
    /** Takes the main colour of the phone's own wallpaper, kept away from near black and near white. */
    private void ownColour(){
        if(Build.VERSION.SDK_INT<27){h.say("This needs Android 8.1 or newer");return;}
        android.app.WallpaperColors w=null;try{w=WallpaperManager.getInstance(h).getWallpaperColors(WallpaperManager.FLAG_SYSTEM);}catch(RuntimeException ignored){}
        if(w==null){h.say("This wallpaper does not share its colours");return;}
        int found=w.getPrimaryColor().toArgb()|0xFF000000;if(Tones.contrast(found,0xFFFFFFFF)<1.6)found=Tones.mix(found,0xFF000000,.4f);else if(Tones.contrast(found,0xFF000000)<2)found=Tones.mix(found,0xFFFFFFFF,.3f);
        set("ownColour",found);set("theme",Tones.OWN);h.changed();h.say("Colour taken from your wallpaper");
    }
    private void style(LinearLayout c){
        title(c,"Colour");
        for(int i=0;i<Tones.OWN;i+=4){
            LinearLayout row=h.horiz();row.setGravity(Gravity.TOP);
            for(int k=i;k<i+4&&k<Tones.OWN;k++){
                final int n=k;boolean on=h.theme==k;LinearLayout b=h.column();b.setGravity(Gravity.CENTER_HORIZONTAL);b.setPadding(0,h.d(6),0,h.d(6));
                TextView dot=h.text(on?"✓":"",22,Tones.on(Tones.COLOURS[k]),true);dot.setGravity(Gravity.CENTER);
                GradientDrawable g=h.glass(Tones.COLOURS[k],28,0);if(on)g.setStroke(h.d(3),h.ink());dot.setBackground(g);
                b.addView(dot,new LinearLayout.LayoutParams(h.d(54),h.d(54)));
                TextView label=h.text(Tones.NAMES[k],Tones.NAMES[k].length()>11?10:12,h.ink(),on);label.setMaxLines(1);label.setGravity(Gravity.CENTER);h.add(b,label,5);
                b.setBackground(h.press(18));b.setFocusable(true);b.setContentDescription(Tones.NAMES[k]+" colour"+(on?", selected":""));h.springy(b);
                b.setOnClickListener(v->{set("theme",n);if(h.scene!=HomeActivity.OWN_WALLPAPER)set("scene",Tones.SCENE[n]);h.changed();});h.split(row,b);
            }
            h.add(c,row,6);
        }
        h.add(c,h.pick(h.theme==Tones.OWN?"From my phone wallpaper ✓":"Take it from my phone wallpaper",h.theme==Tones.OWN,this::ownColour),10);
        if(h.mode==Modes.CLASSIC){title(c,"Home style");saved(c,"style",HomeActivity.STYLES,h.style);
        note(c,h.style==HomeActivity.CLEAN?"A light clock with your apps on the wallpaper.":h.style==HomeActivity.CARDS?"A coloured clock card, with your apps on frosted panels.":"The first page shows only a large clock. Your apps are kept, and the other pages stay as they are.");}
        title(c,"Light or dark");saved(c,"tone",new String[]{"System","Light","Dark"},h.tone);
    }
    private void wallpaper(LinearLayout c){
        title(c,"Glass Home wallpapers");
        for(int i=0;i<Scenes.NAMES.length;i+=4){
            LinearLayout row=h.horiz();
            for(int k=i;k<i+4;k++){
                if(k>=Scenes.NAMES.length){h.gap(row);continue;}
                final int n=k;TextView w=h.text((h.scene==k?"✓ ":"")+Scenes.NAMES[k],11,Color.WHITE,true);
                w.setGravity(Gravity.BOTTOM|Gravity.START);w.setPadding(h.d(8),0,h.d(4),h.d(7));w.setMinHeight(h.d(118));w.setMaxLines(2);h.shade(w);
                w.setBackground(h.pressable(new Scenery(k,h.d(16)),16));w.setFocusable(true);h.springy(w);
                w.setContentDescription(Scenes.NAMES[k]+" wallpaper"+(h.scene==k?", selected":""));
                w.setOnClickListener(v->{set("scene",n);h.changed();});h.split(row,w);
            }
            h.add(c,row,8);
        }
        if(h.scene!=HomeActivity.OWN_WALLPAPER){h.add(c,h.button("Use on my lock screen too",()->lockPicture(h.scene)),10);}
        title(c,"Your own picture");LinearLayout mine=h.horiz();
        h.split(mine,h.pick("My phone wallpaper",h.scene==HomeActivity.OWN_WALLPAPER,()->{set("scene",HomeActivity.OWN_WALLPAPER);h.changed();}));
        h.split(mine,h.button("Change it",()->{
            try{h.startActivity(Intent.createChooser(new Intent(Intent.ACTION_SET_WALLPAPER),"Choose wallpaper"));}catch(ActivityNotFoundException|SecurityException e){h.say("Open Android Settings to change your wallpaper.");}
        }));h.add(c,mine,8);
        note(c,"Uses the wallpaper you set in Android, moving ones included.");
    }
    /** Android gives the lock screen picture, not its clock or buttons, to other apps. */
    private void lockPicture(int scene){
        new AlertDialog.Builder(h).setTitle("Change the lock screen picture?").setMessage(Scenes.NAMES[scene]+" will replace the picture on your lock screen now.").setNegativeButton("Cancel",null).setPositiveButton("Change",(d,w)->h.work(()->{
            boolean ok=false;
            try{
                android.util.DisplayMetrics m=h.getResources().getDisplayMetrics();int wide=Math.min(m.widthPixels,m.heightPixels),high=Math.max(m.widthPixels,m.heightPixels);
                Bitmap b=Bitmap.createBitmap(wide,high,Bitmap.Config.ARGB_8888);Scenery s=new Scenery(scene,0);s.setBounds(0,0,wide,high);s.draw(new Canvas(b));
                WallpaperManager.getInstance(h).setBitmap(b,null,false,WallpaperManager.FLAG_LOCK);ok=true;
            }catch(java.io.IOException|RuntimeException|OutOfMemoryError ignored){}
            final boolean done=ok;h.runOnUiThread(()->h.say(done?"Lock screen picture changed":"This phone did not allow it"));
        })).show();
    }
    private void icons(LinearLayout c){
        title(c,"Icon colours");saved(c,"look",HomeActivity.LOOKS,h.look);
        note(c,h.look==IconSet.TINTED?"Every icon in shades of your theme colour.":h.look==IconSet.ORIGINAL?"Every app's own icon.":h.look==HomeActivity.PACK?"Uses an icon pack you have installed. Apps the pack does not cover get a Glass Home icon.":"Glass Home icons for your phone's own apps. Other apps keep their own icon.");
        if(h.look==HomeActivity.PACK){
            List<String[]> packs=IconPack.installed(h.getPackageManager());
            if(packs.isEmpty())note(c,"No icon packs found on this phone.");
            for(String[] x:packs)h.add(c,h.pick(x[1],x[0].equals(h.packName),()->{h.prefs.edit().putString("pack",x[0]).apply();h.changed();}),6);
            h.add(c,h.button("Find icon packs in Google Play",()->{
                try{h.startActivity(new Intent(Intent.ACTION_VIEW,Uri.parse("market://search?q=icon%20pack&c=apps")));}catch(ActivityNotFoundException|SecurityException e){h.say("Google Play is not available");}
            }),6);
        }
        title(c,"Icon shape");saved(c,"shape",IconSet.SHAPES,h.shape);
        title(c,"Icon size");saved(c,"size",HomeActivity.SIZES,h.iconSize);
        title(c,"Notification dots");
        boolean allowed=Dots.allowed(h),on=h.notes&&allowed;
        choices(c,new String[]{"Show","Hide"},on?0:1,n->{set("dots",n==0);if(n==0&&!allowed)askDots();});
        note(c,"A dot on apps with a notification waiting. Android asks you to allow notification access for this. Glass Home only looks at which app it is from, never at what it says.");
        note(c,"To change one app's name or icon, hold it and choose Edit.");
    }
    private void askDots(){
        new AlertDialog.Builder(h).setTitle("Allow notification access").setMessage("On the next screen, turn on Glass Home. If Android says the setting is restricted, open Glass Home's App info, tap the three dots at the top, choose Allow restricted settings, then try again.").setNegativeButton("Not now",null)
            .setPositiveButton("Open",(d,w)->{try{h.startActivity(new Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS));}catch(ActivityNotFoundException|SecurityException e){h.say("Open Android Settings, then Notifications, then Notification access");}}).show();
    }
    private void home(LinearLayout c){
        title(c,"Pages");LinearLayout row=h.horiz();h.split(row,h.button("Add apps",()->h.addApps()));h.split(row,h.button("Put all apps on Home",()->h.allOnHome()));h.add(c,row,8);
        note(c,"Swipe left on Home for more pages. There is always one more to add to.");
        title(c,"Grid, across × down");saved(c,"grid",Model.GRIDS,h.grid);
        int[] g=Model.grid(h.grid);if(h.desk.rows<g[1])note(c,"With these icons "+h.desk.rows+" rows fit on this screen. Smaller icons or hidden names make room for more.");
        title(c,"Layout");yes(c,"locked","Locked","Free to change",h.locked);
        title(c,"New apps");yes(c,"autoAdd","Add to Home","All apps only",h.autoAdd);
        title(c,"App names");yes(c,"names","Show names","Hide names",h.names);
        if(h.names)saved(c,"nameSize",HomeActivity.NAME_SIZES,h.nameSize);
        title(c,"Search bar on Home");yes(c,"bar","Show bar","Hide bar",h.bar);
        title(c,"Page effect");saved(c,"effect",Pager.EFFECTS,h.effect);
        title(c,"Movement");saved(c,"pace",HomeActivity.PACES,h.pace);
    }
    private void widgets(LinearLayout c){
        LinearLayout row=h.horiz();h.split(row,h.button("Add to Home",()->{h.show(HomeActivity.HOME);h.board.choose(Board.HOME);}));h.split(row,h.button("Add to widget page",()->h.board.choose(Board.PAGE)));h.add(c,row,14);
        h.add(c,h.button("Open the widget page",()->h.show(HomeActivity.SIDE)),8);
        note(c,h.mode==Modes.TEXT?"The Minimal style shows no widgets. They are kept for the other styles.":h.mode==Modes.DASH?"The Dashboard is your widget page. Hold any card to size, move or remove it.":"The widget page is one swipe right from the first Home page. Hold any widget to size, move or remove it.");
    }
    private void live(LinearLayout c){
        title(c,"Live news and exchange rates");choices(c,new String[]{"On","Off"},h.live.on()?0:1,n->{if(n==0)h.live.turnOn();else h.live.off();});
        note(c,"Headlines come from your website's list and, when that is not fresh, straight from the publishers. Rates are from Nepal Rastra Bank. This is the only thing Glass Home uses the internet for, and it sends nothing about you.");
        if(h.live.on()){
            title(c,"Update");for(int i=0;i<Live.PACES.length;i++){final int n=i;h.add(c,h.pick(Live.PACES[i],h.live.pace()==i,()->{set("livePace",n);h.buildOptions();}),6);}
            note(c,"Only while Glass Home is on the screen.");
            title(c,"News language");saved(c,"newsLang",new String[]{"All","नेपाली","English"},Math.max(0,Math.min(2,h.prefs.getInt("newsLang",0))));
            title(c,"Publishers");List<String> off=h.saved("newsOff");
            for(int i=0;i<Feeds.SOURCES.size();i+=2){LinearLayout row=h.horiz();for(int k=i;k<i+2;k++){if(k>=Feeds.SOURCES.size()){h.gap(row);continue;}final Feeds.Source s=Feeds.SOURCES.get(k);boolean on=!off.contains(s.id);TextView b=h.pick(s.name,on,()->{List<String> l=h.saved("newsOff");if(!l.remove(s.id))l.add(s.id);h.save("newsOff",l);h.buildOptions();h.boardsChanged();});b.setTextSize(13);h.split(row,b);}h.add(c,row,6);}
        }
        title(c,"Sync between your phones");
        if(!h.sync.on()){
            note(c,"Keeps your quick note, favourites, launcher style, colours and choices the same on each phone. It uses one file that you keep, for example in your own Google Drive. No Glass Home account.");
            h.add(c,h.button("First phone: make the sync file",()->h.askSync(true)),8);h.add(c,h.button("Another phone: open the sync file",()->h.askSync(false)),6);
        }else{
            long at=h.prefs.getLong("syncTime",0);note(c,!h.sync.trouble.isEmpty()?h.sync.trouble:at==0?"On. Not synced yet.":"On. Last synced "+Feeds.ago(at,System.currentTimeMillis())+".");
            LinearLayout row=h.horiz();h.split(row,h.button("Sync now",()->h.sync.run(true)));h.split(row,h.button("Stop syncing",()->{h.sync.stop();h.buildOptions();}));h.add(c,row,8);
        }
        note(c,"Pages, folders and the dock are not synced, as each phone has its own apps and size. Use Backup and reset to copy those.");
        title(c,"Calendar events");note(c,"Add the My calendar card to see events that Google, Samsung or Outlook already sync to this phone.");
    }
    private void drawer(LinearLayout c){
        if(h.mode==Modes.TEXT){note(c,"The Minimal style shows All apps as a list of names.");return;}
        title(c,"Layout");saved(c,"allApps",HomeActivity.DRAWERS,h.drawerStyle);
        title(c,"Apps in each row");saved(c,"layout",new String[]{"4 across","5 across","6 across"},h.layout);
        title(c,"Order");saved(c,"sort",HomeActivity.SORTS,h.sort);if(h.drawerStyle>HomeActivity.COMPACT)note(c,"Categories and A to Z keep their own order.");
        title(c,"Suggested apps");yes(c,"suggest","Show","Hide",h.suggest);
        note(c,"The apps you open most. On Pages they appear when you tap search. Counted on this phone only.");
    }
    private void gestures(LinearLayout c){
        title(c,"Swipe down on Home");saved(c,"pull",HomeActivity.PULLS,h.pull);
        title(c,"Double tap an empty part of Home");
        choices(c,HomeActivity.TWICE,h.twice,n->{set("twice",n);if(n==1&&!LockService.ready())explainLock();});
        title(c,"Always on");note(c,"Swipe up: All apps\nSwipe left: next Home page\nSwipe right on the first page: widget page\nHold an app: its menu, then move your finger to drag\nHold an empty part of Home: add, style and pages\nHome button: back to the first page");
    }
    void explainLock(){
        if(Build.VERSION.SDK_INT<28){h.say("This needs Android 9 or newer");return;}
        new AlertDialog.Builder(h).setTitle("Double tap to lock").setMessage("Android only lets an app lock the screen through its Accessibility settings. On the next screen, find Glass Home lock and turn it on. It asks for no other access and cannot see your screen.\n\nIf Android says the setting is restricted, open Glass Home's App info, tap the three dots at the top, choose Allow restricted settings, then try again.").setNegativeButton("Not now",null)
            .setPositiveButton("Open",(d,w)->{try{h.startActivity(new Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS));}catch(ActivityNotFoundException|SecurityException e){h.say("Open Android Settings, then Accessibility");}}).show();
    }
    private void hidden(LinearLayout c){
        List<HomeActivity.Item> hidden=h.find(h.saved("hidden"));
        if(hidden.isEmpty())note(c,"None. Hold an app in All apps and choose Hide.");
        else{
            h.add(c,h.button("Open hidden apps",()->h.showApps("Hidden apps",hidden,this::unhide)),14);
            for(HomeActivity.Item a:hidden)h.add(c,h.button("Show "+a.title+" again",()->unhide(a)),6);
        }
        title(c,"Ask for my phone lock");yes(c,"hiddenLock","Ask","Do not ask",h.prefs.getBoolean("hiddenLock",false));
        note(c,"Asks for your fingerprint, PIN or pattern before showing this page. Hidden apps can still be opened from Android Settings and other places; use your phone's own secure folder for anything private.");
    }
    private void unhide(HomeActivity.Item a){List<String> l=h.saved("hidden");l.remove(a.id);h.save("hidden",l);h.redrawApps();h.buildOptions();}
    private void backup(LinearLayout c){
        title(c,"Your layout");LinearLayout row=h.horiz();h.split(row,h.button("Save to a file",h::askSave));h.split(row,h.button("Load from a file",h::askLoad));h.add(c,row,8);
        note(c,"Keeps pages, folders, dock, colours, names and settings. Useful before removing Glass Home to install a new test version. Widgets from other apps have to be added again.");
        title(c,"Start again");h.add(c,h.button("Reset Home layout",()->new AlertDialog.Builder(h).setTitle("Reset Home?").setMessage("Pages, folders, dock and widgets go back to how they were on the first day. Your apps stay on the phone. This cannot be undone.").setNegativeButton("Cancel",null).setPositiveButton("Reset",(d,w)->{h.startAgain();h.show(HomeActivity.HOME);}).show()),8);
    }
    private void about(LinearLayout c){
        title(c,"Home app");
        note(c,h.defaultHome()?"Glass Home is your current Home app.":"Try Glass Home without changing your Home app.");
        if(!h.defaultHome())h.add(c,h.button("Set Glass Home as Home",()->h.homeSettings(true)),8);
        h.add(c,h.button("Switch Home app in Android Settings",()->h.homeSettings(false)),8);
        note(c,"To go back on Samsung, choose One UI Home in Default apps → Home app.");
        title(c,"What a Home app cannot change");note(c,"Quick Settings, the notification shade, the lock screen clock, Always-On Display, recent apps, side buttons and fingerprint. These belong to the phone's own system.");
        TextView foot=h.text("Glass Home "+version()+"\nIndependent preview · No ads or accounts · Internet only for live news and rates, when you turn them on",13,h.accent(),true);h.add(c,foot,18);
    }
}
