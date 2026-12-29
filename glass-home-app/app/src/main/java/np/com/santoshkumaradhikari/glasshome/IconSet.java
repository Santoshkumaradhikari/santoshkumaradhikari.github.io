package np.com.santoshkumaradhikari.glasshome;

import android.content.*;
import android.content.pm.*;
import android.graphics.*;
import android.graphics.drawable.*;
import android.net.Uri;
import android.provider.*;
import java.util.*;

/** Original icons for the phone's own apps. Every other app keeps its maker's icon, cut to a circle. */
final class IconSet {
    static final String[] FIRST_DOCK={"phone","messages","browser","camera"};
    static final String[] FIRST_HOME={"calendar","clock","gallery","weather","music","mail","contacts","calculator","files","settings"};
    /** Apps with well-known names keep their own icon even when they came with the phone. */
    private static final Set<String> KEEP=new HashSet<>(Arrays.asList("com.google.android.gm","com.android.chrome",
        "com.google.android.googlequicksearchbox","com.google.android.apps.maps","com.google.android.youtube",
        "com.google.android.apps.youtube.music","com.microsoft.office.outlook","com.microsoft.emmx"));

    /** Phone apps that do not answer Android's usual "which app is the clock?" questions, mostly Samsung's. */
    private static final Map<String,String> KNOWN=new HashMap<>();
    static{
        String[] k={"com.samsung.android.dialer","phone","com.samsung.android.messaging","messages","com.samsung.android.app.contacts","contacts",
            "com.sec.android.app.camera","camera","com.sec.android.gallery3d","gallery","com.sec.android.app.clockpackage","clock",
            "com.samsung.android.calendar","calendar","com.sec.android.app.popupcalculator","calculator","com.sec.android.app.myfiles","files",
            "com.samsung.android.email.provider","mail","com.sec.android.app.sbrowser","browser","com.sec.android.app.music","music",
            "com.sec.android.app.voicenote","recorder","com.sec.android.daemonapp","weather","com.android.settings","settings",
            "com.google.android.deskclock","clock","com.google.android.calendar","calendar","com.google.android.calculator","calculator"};
        for(int i=0;i<k.length;i+=2)KNOWN.put(k[i],k[i+1]);
    }
    static int drawable(String kind){
        switch(kind){
            case "phone":return R.drawable.app_phone;
            case "messages":return R.drawable.app_messages;
            case "contacts":return R.drawable.app_contacts;
            case "camera":return R.drawable.app_camera;
            case "gallery":return R.drawable.app_gallery;
            case "clock":return R.drawable.app_clock;
            case "calendar":return R.drawable.app_calendar;
            case "calculator":return R.drawable.app_calculator;
            case "files":return R.drawable.app_files;
            case "settings":return R.drawable.app_settings;
            case "mail":return R.drawable.app_mail;
            case "browser":return R.drawable.app_browser;
            case "music":return R.drawable.app_music;
            case "weather":return R.drawable.app_weather;
            case "recorder":return R.drawable.app_recorder;
            default:return 0;
        }
    }
    private static Intent app(String category){return new Intent(Intent.ACTION_MAIN).addCategory("android.intent.category."+category);}

    /** Package name to kind, for apps that came with the phone. Uses only apps Android already lets a launcher see. */
    static Map<String,String> find(PackageManager pm){
        Map<String,Intent> ask=new LinkedHashMap<>();
        ask.put("settings",new Intent(Settings.ACTION_SETTINGS));
        ask.put("phone",new Intent(Intent.ACTION_DIAL));
        ask.put("messages",new Intent(Intent.ACTION_SENDTO,Uri.parse("smsto:")));
        ask.put("camera",new Intent(MediaStore.INTENT_ACTION_STILL_IMAGE_CAMERA));
        ask.put("clock",new Intent(AlarmClock.ACTION_SHOW_ALARMS));
        ask.put("contacts",app("APP_CONTACTS"));
        ask.put("calendar",app("APP_CALENDAR"));
        ask.put("calculator",app("APP_CALCULATOR"));
        ask.put("gallery",app("APP_GALLERY"));
        ask.put("mail",app("APP_EMAIL"));
        ask.put("browser",app("APP_BROWSER"));
        ask.put("music",app("APP_MUSIC"));
        ask.put("files",app("APP_FILES"));
        ask.put("weather",app("APP_WEATHER"));
        ask.put("recorder",new Intent(MediaStore.Audio.Media.RECORD_SOUND_ACTION));
        Map<String,String> out=new HashMap<>(KNOWN);
        for(Map.Entry<String,Intent> e:ask.entrySet()){
            try{
                for(ResolveInfo r:pm.queryIntentActivities(e.getValue(),0)){
                    if(r.activityInfo==null||r.activityInfo.applicationInfo==null)continue;
                    String pkg=r.activityInfo.packageName;
                    boolean came=(r.activityInfo.applicationInfo.flags&ApplicationInfo.FLAG_SYSTEM)!=0;
                    if(came&&!KEEP.contains(pkg)&&!pkg.startsWith("com.facebook.")&&!pkg.startsWith("com.whatsapp"))out.putIfAbsent(pkg,e.getKey());
                }
            }catch(RuntimeException ignored){}
        }
        return out;
    }

    static final String[] SHAPES={"Circle","Rounded","Leaf"};
    static final int COLOURFUL=0,TINTED=1,ORIGINAL=2;

    /** Any icon cut to the chosen shape. Safe to call away from the main thread. */
    static Bitmap cut(Drawable icon,boolean ours,int size,int shape,boolean tint,int colour){
        Bitmap square=Bitmap.createBitmap(size,size,Bitmap.Config.ARGB_8888);
        try{
        Canvas canvas=new Canvas(square);
        canvas.drawColor(Color.WHITE);
        if(ours){icon.setBounds(0,0,size,size);icon.draw(canvas);}
        else if(icon instanceof AdaptiveIconDrawable){
            AdaptiveIconDrawable a=(AdaptiveIconDrawable)icon;
            // The outer part of each layer is spare room that Android trims away.
            int extra=Math.round(size*AdaptiveIconDrawable.getExtraInsetFraction());
            Drawable plain=tint&&android.os.Build.VERSION.SDK_INT>=33?a.getMonochrome():null;
            if(plain!=null){
                // The maker drew a one-colour version for exactly this.
                canvas.drawColor(Tones.mix(colour,Color.WHITE,.84f));plain=plain.mutate();plain.setTint(Tones.mix(colour,Color.BLACK,.3f));plain.setBounds(-extra,-extra,size+extra,size+extra);plain.draw(canvas);tint=false;
            }else for(Drawable layer:new Drawable[]{a.getBackground(),a.getForeground()})
                if(layer!=null){layer.setBounds(-extra,-extra,size+extra,size+extra);layer.draw(canvas);}
        }else{
            int in=Math.round(size*.15f);
            icon.setBounds(in,in,size-in,size-in);icon.draw(canvas);
        }
        Bitmap out=Bitmap.createBitmap(size,size,Bitmap.Config.ARGB_8888);
        Paint p=new Paint(Paint.ANTI_ALIAS_FLAG|Paint.FILTER_BITMAP_FLAG);
        p.setShader(new BitmapShader(square,Shader.TileMode.CLAMP,Shader.TileMode.CLAMP));
        if(tint)p.setColorFilter(new ColorMatrixColorFilter(tones(colour)));
        Path path=new Path();RectF all=new RectF(0,0,size,size);
        float big=size*.46f,small=size*.14f,round=size*.27f;
        if(shape==1)path.addRoundRect(all,round,round,Path.Direction.CW);
        else if(shape==2)path.addRoundRect(all,new float[]{big,big,small,small,big,big,small,small},Path.Direction.CW);
        else path.addOval(all,Path.Direction.CW);
        new Canvas(out).drawPath(path,p);
        return out;
        }finally{square.recycle();}
    }
    /** Maps dark parts of an icon to a deep version of the colour and light parts to near white. */
    private static ColorMatrix tones(int colour){
        int deep=Tones.mix(colour,Color.BLACK,.42f),pale=Tones.mix(colour,Color.WHITE,.93f);
        float[] m=new float[20];int[] shift={16,8,0};
        for(int c=0;c<3;c++){
            float lo=(deep>>shift[c])&255,hi=(pale>>shift[c])&255,k=(hi-lo)/255f*1.3f;      // a little extra contrast, or mid tones look faded
            m[c*5]=.299f*k;m[c*5+1]=.587f*k;m[c*5+2]=.114f*k;m[c*5+4]=lo-(hi-lo)*.24f;
        }
        m[18]=1;return new ColorMatrix(m);
    }
    private IconSet(){}
}
