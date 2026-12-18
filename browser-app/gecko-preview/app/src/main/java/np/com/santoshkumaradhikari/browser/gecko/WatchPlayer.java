// Copied from browser-app/src/.../WatchPlayer.java by tools/sync-shared.py. Edit the release file, then run the tool.
package np.com.santoshkumaradhikari.browser.gecko;

import android.app.Activity;
import android.app.PictureInPictureParams;
import android.content.res.Configuration;
import android.graphics.Color;
import android.os.Build;
import android.os.Bundle;
import android.view.*;
import android.webkit.*;
import android.widget.*;

/** Optional visible YouTube embed. No browser JS interface or injected media scripts. */
public final class WatchPlayer extends Activity {
    private WebView web;
    private FrameLayout root;
    private View fullscreen;
    private WebChromeClient.CustomViewCallback fullscreenCallback;
    private LinearLayout bar;
    private TextView status;
    private Button pip;
    private boolean playing, floating, enabled, stopped;
    private String id;
    private long start;
    private final Runnable timeout=()->state("timeout");

    @Override protected void onCreate(Bundle saved){
        super.onCreate(saved);
        id=SponsorSegments.video(getIntent().getStringExtra("watch"));
        if(id==null){finish();return;}
        start=Math.min(2147483L,Math.max(0L,getIntent().getLongExtra("start",0)));
        enabled=Build.VERSION.SDK_INT>=26 && getIntent().getBooleanExtra("pip",false)
            && getPackageManager().hasSystemFeature("android.software.picture_in_picture");
        LinearLayout column=new LinearLayout(this);
        column.setOrientation(LinearLayout.VERTICAL);
        column.setBackgroundColor(Color.BLACK);
        bar=new LinearLayout(this);
        column.addView(bar,new LinearLayout.LayoutParams(-1,-2));
        Button back=new Button(this);back.setText("Back");back.setOnClickListener(v->finish());bar.addView(back);
        Button retry=new Button(this);retry.setText("Retry");retry.setOnClickListener(v->load());bar.addView(retry);
        pip=new Button(this);pip.setText("PiP");pip.setEnabled(false);pip.setOnClickListener(v->enter());
        if(enabled)bar.addView(pip);
        status=new TextView(this);status.setTextColor(Color.WHITE);status.setGravity(Gravity.CENTER);
        column.addView(status,new LinearLayout.LayoutParams(-1,-2));
        web=new WebView(this);
        web.setBackgroundColor(Color.BLACK);
        column.addView(web,new LinearLayout.LayoutParams(-1,0,1));
        root=new FrameLayout(this);
        root.setBackgroundColor(Color.BLACK);
        root.addView(column,new FrameLayout.LayoutParams(-1,-1));
        setContentView(root);
        // Android 15 draws apps edge to edge when they target SDK 35 (the GeckoView preview does; this app targets 34):
        // keep the buttons out from under the status bar, the navigation bar and a camera cut-out.
        if(Build.VERSION.SDK_INT>=35 && getApplicationInfo().targetSdkVersion>=35)
            column.setOnApplyWindowInsetsListener((v,insets)->{
                android.graphics.Insets bars=insets.getInsets(android.view.WindowInsets.Type.systemBars()|android.view.WindowInsets.Type.displayCutout());
                v.setPadding(bars.left,bars.top,bars.right,bars.bottom);
                return insets;
            });
        WebSettings s=web.getSettings();
        s.setJavaScriptEnabled(true);
        s.setDomStorageEnabled(true);
        s.setAllowFileAccess(false);s.setAllowContentAccess(false);
        s.setMixedContentMode(WebSettings.MIXED_CONTENT_NEVER_ALLOW);
        s.setMediaPlaybackRequiresUserGesture(true);
        CookieManager.getInstance().setAcceptThirdPartyCookies(web,false);
        web.setWebViewClient(new WebViewClient(){
            @Override public boolean shouldOverrideUrlLoading(WebView w,WebResourceRequest req){
                if(!req.isForMainFrame())return !"https".equals(req.getUrl().getScheme());
                return true;
            }
            @Override public boolean shouldOverrideUrlLoading(WebView w,String url){
                return !url.startsWith("https://www.youtube.com/embed/");
            }
        });
        web.setWebChromeClient(new WebChromeClient(){
            @Override public void onShowCustomView(View view,CustomViewCallback callback){
                if(fullscreen!=null || floating || isFinishing() || isDestroyed()){
                    callback.onCustomViewHidden(); return;
                }
                fullscreen=view;
                fullscreenCallback=callback;
                column.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO_HIDE_DESCENDANTS);
                root.addView(view,new FrameLayout.LayoutParams(-1,-1));
                view.requestFocus();
                immersive(true);
            }
            @Override public void onHideCustomView(){exitPlayerFullscreen();}
            @Override public void onReceivedTitle(WebView w,String title){
                if(w==web && title!=null && title.startsWith("nb/")) state(title.substring(3));
            }
        });
        load();
    }
    private void immersive(boolean enabled){
        if(Build.VERSION.SDK_INT>=30){
            WindowInsetsController c=getWindow().getInsetsController();
            if(c!=null){
                if(enabled){
                    c.setSystemBarsBehavior(WindowInsetsController.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE);
                    c.hide(WindowInsets.Type.systemBars());
                }else c.show(WindowInsets.Type.systemBars());
                return;
            }
        }
        getWindow().getDecorView().setSystemUiVisibility(enabled ? View.SYSTEM_UI_FLAG_FULLSCREEN
            | View.SYSTEM_UI_FLAG_HIDE_NAVIGATION | View.SYSTEM_UI_FLAG_IMMERSIVE_STICKY : 0);
    }

    private void exitPlayerFullscreen(){
        if(fullscreen==null)return;
        View view=fullscreen;
        WebChromeClient.CustomViewCallback callback=fullscreenCallback;
        fullscreen=null;
        fullscreenCallback=null;
        root.removeView(view);
        root.getChildAt(0).setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_AUTO);
        if(!floating)immersive(false);
        if(callback!=null)callback.onCustomViewHidden();
    }

    @Override public void onBackPressed(){
        if(fullscreen!=null)exitPlayerFullscreen();
        else super.onBackPressed();
    }

    private void load(){
        exitPlayerFullscreen();
        state("loading");
        web.postDelayed(timeout,18000);
        String base="https://"+getPackageName()+"/";
        String html="<!doctype html><meta name=viewport content='width=device-width,initial-scale=1'>"+
            "<style>html,body,#player{border:0;margin:0;width:100%;height:100%;background:black;overflow:hidden}</style>"+
            "<div id=player></div><script>function mark(s){document.title='nb/'+s}"+
            "function onYouTubeIframeAPIReady(){window.p=new YT.Player('player',{videoId:'"+id+"',"+
            "playerVars:{start:"+start+",playsinline:1,fs:1,controls:1,origin:location.origin},"+
            "events:{onReady:function(e){e.target.getIframe().setAttribute('allowfullscreen','');mark('ready')},onStateChange:function(e){mark('s'+e.data)},"+
            "onError:function(e){mark('e'+e.data)}}})}</script>"+
            "<script src='https://www.youtube.com/iframe_api' onerror=\"mark('offline')\"></script>";
        web.loadDataWithBaseURL(base,html,"text/html","UTF-8",null);
    }
    private void state(String code){
        if(web==null || isFinishing() || isDestroyed())return;
        if(!"s-1".equals(code))web.removeCallbacks(timeout);
        playing="s1".equals(code) || ("s3".equals(code)&&playing);
        if(stopped && playing){pauseVideo();playing=false;}
        String message;
        switch(code){
            case "loading":message="Loading YouTube…";break;
            case "s1":message="Playing";break;
            case "s2":message="Paused";break;
            case "s3":message="Buffering";break;
            case "s0":message="Finished";break;
            case "s5":case "s-1":case "ready":message="Tap Play";break;
            case "e101":case "e150":message="Embedding disabled. Use Back for the watch page.";break;
            case "e153":message="YouTube could not verify the player. Use Back.";break;
            case "e100":message="Video unavailable or private. Use Back.";break;
            default:message="Player unavailable. Retry or go Back.";
        }
        status.setText(message);pip.setEnabled(playing);
        web.setKeepScreenOn(playing);
        if(enabled && Build.VERSION.SDK_INT>=31)try{setPictureInPictureParams(params());}catch(RuntimeException ignored){}
    }
    private PictureInPictureParams params(){
        PictureInPictureParams.Builder b=new PictureInPictureParams.Builder().setAspectRatio(new android.util.Rational(16,9));
        if(Build.VERSION.SDK_INT>=31)b.setAutoEnterEnabled(playing && !stopped && !isFinishing());
        return b.build();
    }
    private void enter(){
        if(!enabled || !playing || floating || stopped || isFinishing())return;
        try{if(enterPictureInPictureMode(params()))return;}catch(RuntimeException ignored){}
        Toast.makeText(this,"PiP unavailable",Toast.LENGTH_SHORT).show();
    }
    @Override protected void onUserLeaveHint(){
        super.onUserLeaveHint();if(Build.VERSION.SDK_INT<31)enter();
    }
    @Override public void onPictureInPictureModeChanged(boolean on,Configuration config){
        super.onPictureInPictureModeChanged(on,config);
        floating=on;
        if(!on)immersive(fullscreen!=null);
        bar.setVisibility(on?View.GONE:View.VISIBLE);status.setVisibility(on?View.GONE:View.VISIBLE);
    }
    private void pauseVideo(){web.evaluateJavascript("if(window.p&&p.pauseVideo)p.pauseVideo()",null);}
    @Override protected void onStart(){super.onStart();stopped=false;if(web!=null)web.onResume();}
    @Override protected void onStop(){
        stopped=true;
        if(web!=null){pauseVideo();state("s2");web.onPause();}
        super.onStop();
    }
    @Override protected void onDestroy(){
        exitPlayerFullscreen();
        if(web!=null){
            web.removeCallbacks(timeout);
            ((ViewGroup)web.getParent()).removeView(web);
            web.destroy();web=null;
        }
        super.onDestroy();
    }
}
