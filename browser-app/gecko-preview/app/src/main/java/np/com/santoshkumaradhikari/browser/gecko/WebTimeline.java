// Copied from browser-app/src/.../WebTimeline.java by tools/sync-shared.py. Edit the release file, then run the tool.
package np.com.santoshkumaradhikari.browser.gecko;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.res.ColorStateList;
import android.graphics.Typeface;
import android.os.Handler;
import android.os.Looper;
import android.os.SystemClock;
import android.view.Gravity;
import android.view.MotionEvent;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.SeekBar;
import android.widget.TextView;
import android.widget.Toast;
import java.util.Locale;
import org.json.JSONArray;

/** Controls the current on-page media element; the site still handles playback. */
final class WebTimeline {
    interface Reply { void accept(String response); }
    interface Bridge { void request(int operation,int token,int value,Reply reply); }

    private static final int SCALE=10000, ACCENT=0xFF5EEAD4;
    private final Handler ui=new Handler(Looper.getMainLooper());
    private final Activity owner;
    private final Bridge bridge;
    private AlertDialog dialog;
    private SeekBar bar;
    private TextView clock;
    private Button back,forward;
    private int token,length;
    private boolean busy, dragging, cancelled;
    private long lastMove;
    private final Runnable poll=()->send(1,0);
    private WebTimeline(Activity owner,Bridge bridge){this.owner=owner;this.bridge=bridge;}

    static void open(Activity owner,Bridge bridge){
        new WebTimeline(owner,bridge).send(0,0);
    }

    private void send(int op,int value){
        if(busy || owner.isFinishing() || owner.isDestroyed()
                || (op!=0 && (dialog==null || !dialog.isShowing())))return;
        if(op==1 && dragging){ui.postDelayed(poll,750);return;}
        ui.removeCallbacks(poll);
        busy=true;
        bridge.request(op,token,value,response->{
            busy=false;
            if(owner.isFinishing() || owner.isDestroyed() || (op!=0 && !dialog.isShowing()))return;
            try{
                JSONArray data=new JSONArray(response);
                int id=data.getInt(0), now=data.getInt(1), duration=data.getInt(2);
                if(id<=0 || duration<=0 || now<0 || (op!=0 && id!=token))throw new IllegalArgumentException();
                token=id;length=duration;
                if(dialog==null)construct();
                if(!dragging){
                    bar.setProgress((int)Math.min(SCALE,(long)now*SCALE/length));
                    clock.setText(time(now)+" / "+time(length));
                }
                ui.postDelayed(poll,750);
            }catch(Exception unsupported){
                if(dialog!=null)dialog.dismiss();
                Toast.makeText(owner,"Timeline unavailable. Use the site’s own controls.",Toast.LENGTH_SHORT).show();
            }
        });
    }

    private int dp(int v){return Math.round(v*owner.getResources().getDisplayMetrics().density);}
    private static String time(int ms){
        int sec=Math.max(0,ms/1000);
        return sec>=3600?String.format(Locale.ROOT,"%d:%02d:%02d",sec/3600,sec/60%60,sec%60)
            :String.format(Locale.ROOT,"%d:%02d",sec/60,sec%60);
    }

    private void construct(){
        LinearLayout panel=new LinearLayout(owner);
        panel.setOrientation(LinearLayout.VERTICAL);
        panel.setPadding(dp(20),dp(12),dp(20),dp(4));
        panel.setBackgroundColor(0xFF101C2A);
        clock=new TextView(owner);
        clock.setTextColor(ACCENT);
        clock.setTypeface(Typeface.MONOSPACE);
        clock.setTextSize(17);
        clock.setGravity(Gravity.CENTER);
        panel.addView(clock,new LinearLayout.LayoutParams(-1,-2));
        bar=new androidx.appcompat.widget.AppCompatSeekBar(new android.view.ContextThemeWrapper(owner, androidx.appcompat.R.style.Theme_AppCompat_NoActionBar)){
            @Override public boolean onTouchEvent(MotionEvent e){
                if(e.getActionMasked()==MotionEvent.ACTION_DOWN)cancelled=false;
                if(e.getActionMasked()==MotionEvent.ACTION_CANCEL)cancelled=true;
                return super.onTouchEvent(e);
            }
        };
        bar.setMax(SCALE);
        bar.setLayoutDirection(android.view.View.LAYOUT_DIRECTION_LTR);
        bar.setContentDescription("Video timeline");
        bar.setProgressTintList(ColorStateList.valueOf(ACCENT));
        bar.setThumbTintList(ColorStateList.valueOf(ACCENT));
        panel.addView(bar,new LinearLayout.LayoutParams(-1,dp(48)));
        bar.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener(){
            public void onStartTrackingTouch(SeekBar v){dragging=true;ui.removeCallbacks(poll);}
            public void onProgressChanged(SeekBar v,int progress,boolean user){
                if(!user)return;
                clock.setText(time((int)((long)length*progress/SCALE))+" / "+time(length));
                if(!dragging)send(2,progress);
            }
            public void onStopTrackingTouch(SeekBar v){
                dragging=false;
                if(cancelled){send(1,0);return;}
                int progress=v.getProgress();
                // A normal pointer-up may coincide with a pending refresh; do not lose the scrub.
                long move=lastMove=SystemClock.uptimeMillis();
                commitScrub(progress,move,0);
            }
        });
        LinearLayout buttons=new LinearLayout(owner);
        buttons.setGravity(Gravity.CENTER);
        back=new Button(owner);back.setText("−10 s");back.setContentDescription("Rewind ten seconds");
        forward=new Button(owner);forward.setText("+10 s");forward.setContentDescription("Forward ten seconds");
        back.setOnClickListener(v->send(3,-10));
        forward.setOnClickListener(v->send(3,10));
        buttons.addView(back);buttons.addView(forward);panel.addView(buttons);
        dialog=new AlertDialog.Builder(owner,android.R.style.Theme_Material_Dialog_Alert)
            .setTitle("Video timeline").setView(panel).setPositiveButton("Done",null).create();
        dialog.setOnDismissListener(d->ui.removeCallbacksAndMessages(null));
        dialog.show();
    }

    private void commitScrub(int progress,long move,int retries){
        if(dialog==null || !dialog.isShowing() || lastMove!=move || dragging)return;
        if(!busy){send(2,progress);return;}
        if(retries<24)ui.postDelayed(()->commitScrub(progress,move,retries+1),180);
    }
}
