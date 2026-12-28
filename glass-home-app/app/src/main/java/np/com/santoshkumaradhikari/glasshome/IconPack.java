package np.com.santoshkumaradhikari.glasshome;

import android.annotation.SuppressLint;
import android.content.*;
import android.content.pm.*;
import android.content.res.Resources;
import android.graphics.*;
import android.graphics.drawable.Drawable;
import java.io.InputStream;
import java.util.*;
import org.xmlpull.v1.*;

/** Reads icon packs the owner has installed, in the format most Android launchers share. Nothing is copied from them. */
final class IconPack {
    private static final String[] MARKS={"org.adw.launcher.THEMES","com.gau.go.launcherex.theme","com.novalauncher.THEME"};
    private final Resources res;private final String pkg;
    private final Map<String,String> names=new HashMap<>();

    /** Package names and titles of installed packs. */
    static List<String[]> installed(PackageManager pm){
        Map<String,String> found=new TreeMap<>();
        for(String mark:MARKS){
            try{for(ResolveInfo r:pm.queryIntentActivities(new Intent(mark),0))if(r.activityInfo!=null)found.put(r.activityInfo.packageName,String.valueOf(r.activityInfo.applicationInfo.loadLabel(pm)));}
            catch(RuntimeException ignored){}
        }
        List<String[]> out=new ArrayList<>();for(Map.Entry<String,String> e:found.entrySet())out.add(new String[]{e.getKey(),e.getValue()});
        return out;
    }
    static IconPack open(PackageManager pm,String pkg){
        try{IconPack p=new IconPack(pm.getResourcesForApplication(pkg),pkg);return p.names.isEmpty()?null:p;}
        catch(PackageManager.NameNotFoundException|RuntimeException e){return null;}
    }
    @SuppressLint("DiscouragedApi") private IconPack(Resources res,String pkg){
        this.res=res;this.pkg=pkg;
        try{
            int id=res.getIdentifier("appfilter","xml",pkg);
            if(id!=0)read(res.getXml(id));
            else try(InputStream in=res.getAssets().open("appfilter.xml")){
                XmlPullParser x=XmlPullParserFactory.newInstance().newPullParser();x.setInput(in,"UTF-8");read(x);
            }
        }catch(Exception ignored){}       // a broken pack simply has no icons
    }
    private void read(XmlPullParser x) throws Exception{
        for(int e=x.getEventType();e!=XmlPullParser.END_DOCUMENT;e=x.next()){
            if(e!=XmlPullParser.START_TAG||!"item".equals(x.getName()))continue;
            String c=x.getAttributeValue(null,"component"),d=x.getAttributeValue(null,"drawable");
            if(c==null||d==null)continue;
            int a=c.indexOf('{'),b=c.lastIndexOf('}');if(a<0||b<=a)continue;
            ComponentName cn=ComponentName.unflattenFromString(c.substring(a+1,b));
            if(cn!=null)names.putIfAbsent(cn.flattenToString(),d);
        }
    }
    @SuppressLint("DiscouragedApi") Drawable icon(ComponentName cn){
        String name=names.get(cn.flattenToString());if(name==null)return null;
        try{int id=res.getIdentifier(name,"drawable",pkg);return id==0?null:res.getDrawable(id,null);}catch(RuntimeException e){return null;}
    }
    /** The pack's icon as its artist drew it, with its own shape. */
    static Bitmap whole(Drawable icon,int size){
        Bitmap out=Bitmap.createBitmap(size,size,Bitmap.Config.ARGB_8888);icon.setBounds(0,0,size,size);icon.draw(new Canvas(out));return out;
    }
}
