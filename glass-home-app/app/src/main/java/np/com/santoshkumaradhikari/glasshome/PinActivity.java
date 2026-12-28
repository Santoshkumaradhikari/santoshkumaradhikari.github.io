package np.com.santoshkumaradhikari.glasshome;

import android.app.*;
import android.content.*;
import android.content.pm.*;
import android.graphics.drawable.Drawable;
import android.os.Bundle;

/** Answers "Add to Home screen" from browsers and other apps. */
public final class PinActivity extends Activity {
    @Override protected void onCreate(Bundle s){
        super.onCreate(s);
        LauncherApps la=getSystemService(LauncherApps.class);LauncherApps.PinItemRequest ask=null;
        try{ask=la==null?null:la.getPinItemRequest(getIntent());}catch(RuntimeException ignored){}
        if(ask==null||!ask.isValid()||ask.getRequestType()!=LauncherApps.PinItemRequest.REQUEST_TYPE_SHORTCUT||ask.getShortcutInfo()==null){finish();return;}
        final LauncherApps.PinItemRequest request=ask;final ShortcutInfo info=ask.getShortcutInfo();
        CharSequence label=info.getShortLabel()!=null&&info.getShortLabel().length()>0?info.getShortLabel():info.getLongLabel();
        final String title=label==null?"Shortcut":label.toString();Drawable icon=null;
        try{icon=la.getShortcutIconDrawable(info,getResources().getDisplayMetrics().densityDpi);}catch(RuntimeException ignored){}
        new AlertDialog.Builder(this).setTitle("Add to Home?").setMessage(title).setIcon(icon).setPositiveButton("Add",(d,w)->{
            try{
                if(request.accept()){
                    // Kept as a request. Glass Home finds a place for it when it next shows Home.
                    SharedPreferences p=getSharedPreferences("glass",MODE_PRIVATE);String old=p.getString("arriving","");
                    p.edit().putString("arriving",(old.isEmpty()?"":old+"\n")+Desk.link(info.getPackage(),info.getId(),title)).commit();
                }
            }catch(RuntimeException ignored){}
        }).setNegativeButton("Cancel",null).setOnDismissListener(d->finish()).show();
    }
}
