// Copied from browser-app/src/.../NativePlayback.java by tools/sync-shared.py. Edit the release file, then run the tool.
package np.com.santoshkumaradhikari.browser.gecko;

import android.app.Activity;
import android.app.PictureInPictureParams;
import android.content.res.Configuration;
import android.content.res.ColorStateList;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.media.AudioManager;
import android.net.Uri;
import android.media.session.MediaSession;
import android.media.session.PlaybackState;
import android.os.Build;
import android.os.Bundle;
import android.view.*;
import android.widget.*;
import com.google.android.exoplayer2.*;
import com.google.android.exoplayer2.audio.AudioAttributes;
import com.google.android.exoplayer2.source.MediaSource;
import com.google.android.exoplayer2.source.ProgressiveMediaSource;
import com.google.android.exoplayer2.source.hls.HlsMediaSource;
import com.google.android.exoplayer2.upstream.*;
import com.google.android.exoplayer2.video.VideoListener;
import com.google.android.exoplayer2.source.dash.DashMediaSource;
import com.google.android.exoplayer2.source.TrackGroupArray;
import com.google.android.exoplayer2.trackselection.DefaultTrackSelector;
import com.google.android.exoplayer2.trackselection.MappingTrackSelector.MappedTrackInfo;

/** Local, non-exported phone UI over SmartTube's ExoPlayer core and HLS sources. */
public final class NativePlayback extends Activity {
    private FrameLayout root;
    private SurfaceView screen;
    private View header;
    private LinearLayout controls;
    private SeekBar timeline;
    private TextView elapsed, duration, feedback;
    private Button playButton;
    private AudioManager audio;
    private boolean scrubbing, scrubCancelled;
    private static final int TIMELINE_STEPS=10000, ACCENT=0xFF5EEAD4, MUTED=0xFFB8C6D7;
    private static final long SKIP_MS=10000, HOLD_MS=1000;
    private SimpleExoPlayer player;
    private DefaultTrackSelector selector;
    private TextView subtitles;
    private android.app.AlertDialog tracksDialog;
    private void tracks(int type,String title){
        if(player==null || selector==null || pip || isFinishing()) return;
        MappedTrackInfo info=selector.getCurrentMappedTrackInfo();
        if(info==null){Toast.makeText(this,"Wait for playback to start",Toast.LENGTH_SHORT).show();return;}
        java.util.ArrayList<String> labels=new java.util.ArrayList<>();
        java.util.ArrayList<int[]> options=new java.util.ArrayList<>();
        labels.add("Automatic"); options.add(null);
        if(type==C.TRACK_TYPE_TEXT){labels.add("Off"); options.add(null);}
        int defaults=labels.size();
        for(int r=0;r<info.getRendererCount();r++){
            if(info.getRendererType(r)!=type) continue;
            TrackGroupArray groups=info.getTrackGroups(r);
            for(int g=0;g<groups.length;g++) for(int i=0;i<groups.get(g).length;i++){
                if(info.getTrackSupport(r,g,i)!=RendererCapabilities.FORMAT_HANDLED) continue;
                Format f=groups.get(g).getFormat(i);
                if(type==C.TRACK_TYPE_TEXT && f.sampleMimeType!=null &&
                    (f.sampleMimeType.contains("pgs") || f.sampleMimeType.contains("dvbsubs"))) continue;
                String label=TrackLabel.describe(f.width,f.height,f.bitrate,f.language,f.label,f.channelCount,options.size()-defaults+1);
                labels.add(label); options.add(new int[]{r,g,i});
            }
        }
        if(labels.size()==defaults){
            Toast.makeText(this,"No supported "+title.toLowerCase(java.util.Locale.ROOT)+" tracks",Toast.LENGTH_SHORT).show();return;
        }
        tracksDialog=new android.app.AlertDialog.Builder(this).setTitle(title)
            .setItems(labels.toArray(new String[0]),(d,index)->{
                if(player==null || selector.getCurrentMappedTrackInfo()!=info || isFinishing()) return;
                int[] item=options.get(index);
                boolean off=type==C.TRACK_TYPE_TEXT && index==1;
                DefaultTrackSelector.ParametersBuilder settings=selector.buildUponParameters();
                for(int r=0;r<info.getRendererCount();r++) if(info.getRendererType(r)==type){
                    settings.clearSelectionOverrides(r).setRendererDisabled(r,off || (item!=null && item[0]!=r));
                    if(item!=null && item[0]==r) settings.setSelectionOverride(r,info.getTrackGroups(r),
                        new DefaultTrackSelector.SelectionOverride(item[1],item[2]));
                }
                if(type==C.TRACK_TYPE_TEXT) { subtitles.setText(""); applyCaptionStyle(); }
                selector.setParameters(settings.build());
            }).setNegativeButton("Cancel",null).show();
    }
    private MediaSession session;
    private float aspect=16f/9, scale=1;
    private boolean pip, failed, youtube, rendered;
    private int pictureMode, pictureRatio, captionSize=1, captionBackdrop;
    private static final String[] PICTURES={"Fit","Crop","Stretch"};
    private static final String[] RATIO_NAMES={"Original","4:3","16:9","16:10","21:9","5:4"};
    private static final float[] RATIOS={0,4f/3,16f/9,16f/10,21f/9,5f/4};
    private static final int[] CAPTION_SP={14,18,22,26};
    private static final int[] CAPTION_BG={Color.TRANSPARENT,0x80000000,0xD9000000};
    private final String[] rateLabels={"0.25×","0.5×","0.75×","1×","1.25×","1.5×","1.75×","2×"};
    private final Runnable startupTimeout=()->{if(!rendered && !isDestroyed() && !isFinishing()) failure();};
    @Override public void finish(){
        if(youtube) setResult(RESULT_OK,new android.content.Intent()
            .putExtra("ms",rendered? (long)getCurrentPosition():-1L)
            .putExtra("retry",failed && !pip && !rendered));
        super.finish();
    }
    private Button fit, rate;
    private void showTracks(){
            if(player==null || pip || isFinishing()) return;
            hide.run();
            tracksDialog=new android.app.AlertDialog.Builder(this).setTitle("Video tracks")
                .setItems(new String[]{"Quality","Audio","Subtitles (CC)","Caption appearance"},(d,i)->{
                    if(i==0) tracks(C.TRACK_TYPE_VIDEO,"Quality");
                    else if(i==1) tracks(C.TRACK_TYPE_AUDIO,"Audio");
                    else if(i==2) tracks(C.TRACK_TYPE_TEXT,"Subtitles");
                    else showCaptionStyle();
                }).setNegativeButton("Cancel",null).show();
    }
    @Override public boolean onKeyDown(int code, KeyEvent e){
        if(code==KeyEvent.KEYCODE_CAPTIONS && !pip && player!=null){
            if(e.getRepeatCount()==0) showTracks();
            return true;
        }
        return super.onKeyDown(code,e);
    }
    private int rateIndex=3;
    private final float[] rates={.25f,.5f,.75f,1f,1.25f,1.5f,1.75f,2f};

    private interface Choice { void accept(int index); }
    private void choose(String title,String[] options,int selected,Choice change) {
        if(player==null||pip||isFinishing()||isDestroyed()) return;
        hide.run();
        tracksDialog=new android.app.AlertDialog.Builder(this).setTitle(title)
            .setSingleChoiceItems(options,selected,(d,i)->{d.dismiss(); change.accept(i); reveal();})
            .setNegativeButton("Cancel",null).show();
    }
    private void showRate() {
        choose("Playback speed",rateLabels,rateIndex,i->{
            if(player==null) return;
            rateIndex=i;
            player.setPlaybackParameters(new PlaybackParameters(rates[i]));
            rate.setText(rateLabels[i]);
        });
    }
    private void showPicture() {
        if(player==null||pip||isFinishing()) return;
        hide.run();
        tracksDialog=new android.app.AlertDialog.Builder(this).setTitle("Picture")
            .setItems(new String[]{"Display · "+PICTURES[pictureMode],"Aspect ratio · "+RATIO_NAMES[pictureRatio],"Reset picture"},(d,i)->{
                if(i==0) choose("Display",PICTURES,pictureMode,n->{pictureMode=n;scale=1;size();});
                else if(i==1) {
                    if(pictureMode==2) {Toast.makeText(this,"Choose Fit or Crop to set an aspect ratio",Toast.LENGTH_SHORT).show();reveal();}
                    else choose("Aspect ratio",RATIO_NAMES,pictureRatio,n->{pictureRatio=n;scale=1;size();});
                }
                else {pictureMode=0;pictureRatio=0;scale=1;size();reveal();}
            }).setNegativeButton("Close",null).show();
    }
    private void showCaptionMenu() {
        if(player==null||pip||isFinishing()) return;
        hide.run();
        tracksDialog=new android.app.AlertDialog.Builder(this).setTitle("Captions")
            .setItems(new String[]{"Subtitle tracks","Caption appearance"},(d,i)->{
                if(i==0) tracks(C.TRACK_TYPE_TEXT,"Subtitles"); else showCaptionStyle();
            }).setNegativeButton("Close",null).show();
    }
    private void showCaptionStyle() {
        if(player==null||pip||isFinishing()) return;
        tracksDialog=new android.app.AlertDialog.Builder(this).setTitle("Caption appearance")
            .setItems(new String[]{"Text size","Background"},(d,i)->{
                if(i==0) choose("Caption size",new String[]{"Small","Normal","Large","Extra large"},captionSize,n->{captionSize=n;applyCaptionStyle();});
                else choose("Caption background",new String[]{"None","Dim","Dark"},captionBackdrop,n->{captionBackdrop=n;applyCaptionStyle();});
            }).setNegativeButton("Close",null).show();
    }
    private void applyCaptionStyle() {
        if(subtitles==null)return;
        subtitles.setTextSize(pip?11:CAPTION_SP[captionSize]);
        subtitles.setBackgroundColor(CAPTION_BG[captionBackdrop]);
        subtitles.setVisibility(subtitles.length()>0?View.VISIBLE:View.INVISIBLE);
    }


    @Override protected void onCreate(Bundle state) {
        super.onCreate(state);
        String url=getIntent().getStringExtra("source");
        long downloadId=getIntent().getLongExtra("downloadId",-1);
        youtube=getIntent().getBooleanExtra("youtube",false);
        Uri downloaded=null;
        long geckoDownloadId=getIntent().getLongExtra("geckoDownloadId",-1);
        if(geckoDownloadId>=0){
            DownloadStore.load(this);
            DownloadStore.Entry entry=DownloadStore.live(geckoDownloadId);
            downloaded=entry!=null && entry.state==android.app.DownloadManager.STATUS_SUCCESSFUL
                ? LegacyDownloads.resolve(this,entry.uri) : null;
            if(!DownloadActions.readable(this,downloaded)){failure();return;}
        }else if(downloadId>=0){
            try{
                android.app.DownloadManager dm=(android.app.DownloadManager)getSystemService(DOWNLOAD_SERVICE);
                downloaded=dm.getUriForDownloadedFile(downloadId);
                if(downloaded==null || !"content".equals(downloaded.getScheme()))throw new IllegalStateException();
            }catch(RuntimeException unavailable){failure();return;}
        }else if (youtube ? !MediaPolicy.youtubeProgressive(url) : !MediaPolicy.directStream(url)) { finish(); return; }
        getWindow().setBackgroundDrawable(new android.graphics.drawable.ColorDrawable(Color.BLACK));
        getWindow().setFlags(WindowManager.LayoutParams.FLAG_FULLSCREEN,WindowManager.LayoutParams.FLAG_FULLSCREEN);
        if(Build.VERSION.SDK_INT>=28){
            WindowManager.LayoutParams window=getWindow().getAttributes();
            window.layoutInDisplayCutoutMode=WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES;
            getWindow().setAttributes(window);
        }
        if(Build.VERSION.SDK_INT>=30)getWindow().setDecorFitsSystemWindows(false);
        root=new FrameLayout(this);
        root.setBackgroundColor(Color.BLACK);
        screen=new SurfaceView(this);
        root.addView(screen,new FrameLayout.LayoutParams(-1,-1,Gravity.CENTER));
        subtitles=new TextView(this);
        subtitles.setTextColor(Color.WHITE);
        subtitles.setShadowLayer(5,1,2,Color.BLACK);
        if(state!=null){
            pictureMode=Math.max(0,Math.min(PICTURES.length-1,state.getInt("pictureMode",0)));
            pictureRatio=Math.max(0,Math.min(RATIOS.length-1,state.getInt("pictureRatio",0)));
            captionSize=Math.max(0,Math.min(CAPTION_SP.length-1,state.getInt("captionSize",1)));
            captionBackdrop=Math.max(0,Math.min(CAPTION_BG.length-1,state.getInt("captionBackdrop",0)));
            rateIndex=Math.max(0,Math.min(rates.length-1,state.getInt("rateIndex",3)));
            scale=VideoSize.limit(state.getFloat("pictureScale",1));
        }
        applyCaptionStyle();
        subtitles.setGravity(Gravity.CENTER);
        subtitles.setMaxLines(4);
        FrameLayout.LayoutParams cc=new FrameLayout.LayoutParams(-1,-2,Gravity.BOTTOM);
        cc.bottomMargin=(int)(24*getResources().getDisplayMetrics().density);
        root.addView(subtitles,cc);
        setContentView(root);
        immersivePlayer();
        audio=(AudioManager)getSystemService(AUDIO_SERVICE);
        setVolumeControlStream(AudioManager.STREAM_MUSIC);
        buildControls();
        wireGestures();
        root.addOnLayoutChangeListener((v,l,t,r,b,ol,ot,or,ob)->size());
        try {
            selector=new DefaultTrackSelector();
            player=ExoPlayerFactory.newSimpleInstance(this,selector);
            player.addTextOutput(cues->{
                StringBuilder text=new StringBuilder();
                for(com.google.android.exoplayer2.text.Cue cue:cues) if(cue.text!=null){
                    if(text.length()>0) text.append('\n');
                    text.append(cue.text);
                }
                subtitles.setText(text.toString());
                applyCaptionStyle();
            });
            player.setAudioAttributes(AudioAttributes.DEFAULT,true);
            player.setVideoSurfaceView(screen);
            session=new MediaSession(this,"Nepal Browser native video");
            session.setCallback(new MediaSession.Callback(){
                @Override public void onPlay(){ start(); }
                @Override public void onPause(){ pause(); }
                @Override public void onStop(){ pause(); finish(); }
                @Override public void onSeekTo(long ms){ seekTo(ms); }
                @Override public void onFastForward(){ seekRelative(SKIP_MS); }
                @Override public void onRewind(){ seekRelative(-SKIP_MS); }
            });
            session.setFlags(MediaSession.FLAG_HANDLES_MEDIA_BUTTONS|MediaSession.FLAG_HANDLES_TRANSPORT_CONTROLS);
            session.setActive(true);
            player.addVideoListener(new VideoListener(){
                @Override public void onRenderedFirstFrame(){ rendered=true; root.removeCallbacks(startupTimeout); }
                @Override public void onVideoSizeChanged(int width,int height,int rotation,float ratio){
                    if(width>0 && height>0 && ratio>0) {
                        aspect=width*ratio/height;
                        if(rotation==90 || rotation==270) aspect=1/aspect;
                        if(!hasVideo && !pip && Shields.prefs(NativePlayback.this).getBoolean("auto_rotate",true)){
                            try {setRequestedOrientation(android.content.pm.ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE);}
                            catch(IllegalStateException ignored){ }
                        }
                        hasVideo=true; refreshPip();
                        size();
                    }
                }
            });
            player.addListener(new Player.EventListener(){
                @Override public void onPositionDiscontinuity(int reason){ publish(); refreshTimeline(); }
                @Override public void onTimelineChanged(Timeline t,Object manifest,int reason){ refreshTimeline(); }
                @Override public void onPlaybackParametersChanged(PlaybackParameters p){ publish(); }
                @Override public void onPlayerError(ExoPlaybackException e){ failure(); }
                @Override public void onPlayerStateChanged(boolean play,int status){
                    screen.setKeepScreenOn(play && status!=Player.STATE_ENDED && status!=Player.STATE_IDLE);
                    publish();
                    refreshPip();
                    refreshTimeline();
                    if(status==Player.STATE_ENDED || !play) reveal();
                }
            });
            MediaSource source;
            if(downloaded!=null){
                DataSource.Factory local=()->new ContentDataSource(getApplicationContext());
                source=new ProgressiveMediaSource.Factory(local).createMediaSource(downloaded);
            } else {
            Uri uri=Uri.parse(url);
            DefaultHttpDataSourceFactory upstream=new DefaultHttpDataSourceFactory("NepalBrowser/"+GeckoBrowserActivity.VERSION);
            String site=SiteDomains.canonical(uri.getHost());
            DataSource.Factory http=()->new DataSource(){
                final DataSource inner=upstream.createDataSource();
                public long open(DataSpec spec) throws java.io.IOException {
                    String host=SiteDomains.canonical(spec.uri.getHost());
                    if(Shields.onFor(NativePlayback.this,site) &&
                            Shields.decide(Shields.level(NativePlayback.this),site,host,spec.uri.toString(),Filters.MEDIA)!=0)
                        throw new java.io.IOException("Blocked by Shields");
                    return inner.open(spec);
                }
                public int read(byte[] b,int start,int count)throws java.io.IOException{return inner.read(b,start,count);}
                public Uri getUri(){return inner.getUri();}
                public java.util.Map<String,java.util.List<String>> getResponseHeaders(){return inner.getResponseHeaders();}
                public void addTransferListener(TransferListener l){inner.addTransferListener(l);}
                public void close()throws java.io.IOException{inner.close();}
            };
            String path=uri.getPath().toLowerCase(java.util.Locale.ROOT);
            source=path.endsWith(".mpd") ? new DashMediaSource.Factory(http).createMediaSource(uri)
                : path.endsWith(".m3u8")
                ? new HlsMediaSource.Factory(http).createMediaSource(uri)
                : new ProgressiveMediaSource.Factory(http).createMediaSource(uri);
            }
            if(youtube) root.postDelayed(startupTimeout,12000);
            player.prepare(source);
            player.setPlaybackParameters(new PlaybackParameters(rates[rateIndex]));
            long pos=state!=null?state.getLong("pos"):getIntent().getLongExtra("position",0);
            if(pos>0 && source instanceof ProgressiveMediaSource) player.seekTo(pos);
            player.setPlayWhenReady(state==null || state.getBoolean("play"));
            root.post(this::reveal);
        } catch(RuntimeException | LinkageError unsupported){ failure(); }
    }

    private void publish(){
        if(session==null || player==null) return;
        long actions=PlaybackState.ACTION_PLAY|PlaybackState.ACTION_PAUSE|PlaybackState.ACTION_PLAY_PAUSE|PlaybackState.ACTION_STOP;
        if(canSeekForward()) actions|=PlaybackState.ACTION_SEEK_TO|PlaybackState.ACTION_FAST_FORWARD|PlaybackState.ACTION_REWIND;
        int state=!isPlaying()?PlaybackState.STATE_PAUSED:player.getPlaybackState()==Player.STATE_BUFFERING?
            PlaybackState.STATE_BUFFERING:PlaybackState.STATE_PLAYING;
        session.setPlaybackState(new PlaybackState.Builder().setActions(actions)
            .setState(state,getCurrentPosition(),isPlaying()?player.getPlaybackParameters().speed:0f).build());
    }

    private void failure(){
        if(failed || isFinishing()) return;
        failed=true;
        Toast.makeText(this,(getIntent().hasExtra("downloadId") || getIntent().hasExtra("geckoDownloadId"))?"Cannot play this file. Try Open with in Downloads.":"Cannot play this source natively. Try the site’s web player or official app.",Toast.LENGTH_LONG).show();
        finish();
    }

    private int dp(float value){return Math.round(getResources().getDisplayMetrics().density*value);}

    private GradientDrawable pill(int color,int radius){
        GradientDrawable bg=new GradientDrawable();
        bg.setColor(color);
        bg.setCornerRadius(dp(radius));
        return bg;
    }

    private TextView textLabel(String label,int sp,int color){
        TextView view=new TextView(this);
        view.setText(label);
        view.setTextSize(sp);
        view.setTextColor(color);
        view.setGravity(Gravity.CENTER_VERTICAL);
        return view;
    }

    private LinearLayout row(){
        LinearLayout row=new LinearLayout(this);
        row.setGravity(Gravity.CENTER_VERTICAL);
        return row;
    }

    private Button button(LinearLayout row,String label,View.OnClickListener action){
        Button b=new Button(this);
        b.setAllCaps(false);
        b.setText(label);
        b.setTextSize(13);
        b.setSingleLine(true);
        b.setTextColor(Color.WHITE);
        b.setMinimumWidth(dp(48)); b.setMinWidth(dp(48));
        b.setPadding(dp(12),0,dp(12),0);
        b.setBackground(new android.graphics.drawable.RippleDrawable(
            ColorStateList.valueOf(0x44FFFFFF),pill(0xAB17283D,14),null));
        LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(-2,dp(48));
        lp.setMargins(dp(3),0,dp(3),0);
        row.addView(b,lp);
        b.setOnClickListener(v->{reveal();action.onClick(v);});
        return b;
    }

    private void buildControls(){
        LinearLayout top=row();
        top.setPadding(dp(10),dp(6),dp(10),dp(12));
        top.setBackground(new GradientDrawable(GradientDrawable.Orientation.TOP_BOTTOM,
            new int[]{0xE608111D,0x0008111D}));
        button(top,"‹ Back",v->finish());
        TextView title=textLabel("NEPAL BROWSER  /  VIDEO",12,ACCENT);
        title.setTypeface(Typeface.DEFAULT,Typeface.BOLD);
        title.setSingleLine(true);
        title.setEllipsize(android.text.TextUtils.TruncateAt.END);
        title.setPadding(dp(8),0,dp(8),0);
        top.addView(title,new LinearLayout.LayoutParams(0,-2,1));
        button(top,"Gestures",v->showGestureHelp());
        root.addView(top,new FrameLayout.LayoutParams(-1,-2,Gravity.TOP));
        header=top;

        controls=new LinearLayout(this);
        controls.setOrientation(LinearLayout.VERTICAL);
        controls.setLayoutDirection(View.LAYOUT_DIRECTION_LTR);
        controls.setPadding(dp(12),dp(4),dp(12),dp(8));
        controls.setBackground(new GradientDrawable(GradientDrawable.Orientation.TOP_BOTTOM,
            new int[]{0xAA08111D,0xF5070F1B}));
        timeline=new androidx.appcompat.widget.AppCompatSeekBar(new android.view.ContextThemeWrapper(this, androidx.appcompat.R.style.Theme_AppCompat_NoActionBar)){
            @Override public boolean onTouchEvent(MotionEvent e){
                if(e.getActionMasked()==MotionEvent.ACTION_DOWN) scrubCancelled=false;
                if(e.getActionMasked()==MotionEvent.ACTION_CANCEL) scrubCancelled=true;
                return super.onTouchEvent(e);
            }
        };
        timeline.setContentDescription("Video progress");
        timeline.setMax(TIMELINE_STEPS);
        timeline.setProgressTintList(ColorStateList.valueOf(ACCENT));
        timeline.setThumbTintList(ColorStateList.valueOf(ACCENT));
        timeline.setProgressBackgroundTintList(ColorStateList.valueOf(0x668D9EB4));
        timeline.setSecondaryProgressTintList(ColorStateList.valueOf(0xAA8294A9));
        controls.addView(timeline,new LinearLayout.LayoutParams(-1,dp(48)));
        timeline.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener(){
            @Override public void onStartTrackingTouch(SeekBar bar){
                scrubbing=true;
                root.removeCallbacks(hide);
            }
            @Override public void onProgressChanged(SeekBar bar,int value,boolean fromUser){
                if(!fromUser || !canSeekForward()) return;
                long target=scrubPosition(value,getDuration());
                elapsed.setText(timestamp(target));
                if(!scrubbing){seekTo(target);reveal();}
            }
            @Override public void onStopTrackingTouch(SeekBar bar){
                scrubbing=false;
                if(!scrubCancelled && canSeekForward()) seekTo(scrubPosition(bar.getProgress(),getDuration()));
                reveal();
            }
        });

        LinearLayout transport=row();
        elapsed=textLabel("0:00",13,ACCENT);
        duration=textLabel("—",13,MUTED);
        duration.setGravity(Gravity.END|Gravity.CENTER_VERTICAL);
        elapsed.setTypeface(Typeface.MONOSPACE);
        duration.setTypeface(Typeface.MONOSPACE);
        elapsed.setSingleLine(true);
        duration.setSingleLine(true);
        transport.addView(elapsed,new LinearLayout.LayoutParams(0,-2,1));
        button(transport,"−10s",v->seekRelative(-SKIP_MS)).setContentDescription("Rewind 10 seconds");
        playButton=button(transport,"Pause",v->{if(isPlaying())pause();else start();reveal();});
        playButton.setTextColor(ACCENT);
        button(transport,"+10s",v->seekRelative(SKIP_MS)).setContentDescription("Forward 10 seconds");
        transport.addView(duration,new LinearLayout.LayoutParams(0,-2,1));
        controls.addView(transport,new LinearLayout.LayoutParams(-1,dp(48)));

        HorizontalScrollView tools=new HorizontalScrollView(this);
        tools.setFillViewport(true);
        tools.setHorizontalScrollBarEnabled(false);
        LinearLayout extras=row();
        tools.addView(extras);
        fit=button(extras,"Picture",v->showPicture());
        rate=button(extras,rateLabels[rateIndex],v->showRate());
        button(extras,"Quality",v->tracks(C.TRACK_TYPE_VIDEO,"Quality"));
        button(extras,"Audio",v->tracks(C.TRACK_TYPE_AUDIO,"Audio"));
        button(extras,"CC",v->showCaptionMenu()).setContentDescription("Captions and appearance");
        if(Build.VERSION.SDK_INT>=26 && floatingVideoEnabled()
                && getPackageManager().hasSystemFeature("android.software.picture_in_picture"))
            button(extras,"PiP",v->enterVideoPip()).setContentDescription("Picture in picture");
        if(Shields.prefs(this).getBoolean("cast_controls",false))
            button(extras,"Cast",v->{openingCast=true;refreshPip();ScreenCast.show(this);});
        LinearLayout.LayoutParams extraLp=new LinearLayout.LayoutParams(-1,-2);
        extraLp.topMargin=dp(6);
        controls.addView(tools,extraLp);
        root.addView(controls,new FrameLayout.LayoutParams(-1,-2,Gravity.BOTTOM));
        controls.addOnLayoutChangeListener((v,l,t,r,b,ol,ot,or,ob)->positionCaptions());
        feedback=textLabel("",16,Color.WHITE);
        feedback.setGravity(Gravity.CENTER);
        feedback.setPadding(dp(18),dp(10),dp(18),dp(10));
        feedback.setBackground(pill(0xE617283D,18));
        feedback.setVisibility(View.GONE);
        root.addView(feedback,new FrameLayout.LayoutParams(-2,-2,Gravity.CENTER));
        hide.run();
    }

    static long scrubPosition(int progress,long duration){
        return Math.round(Math.max(0,duration)*(Math.max(0,Math.min(TIMELINE_STEPS,progress))/(double)TIMELINE_STEPS));
    }

    private static String timestamp(long ms){
        long sec=Math.max(0,ms/1000);
        return sec>=3600
            ?String.format(java.util.Locale.ROOT,"%d:%02d:%02d",sec/3600,sec/60%60,sec%60)
            :String.format(java.util.Locale.ROOT,"%d:%02d",sec/60,sec%60);
    }

    private void refreshTimeline(){
        if(timeline==null || player==null || controls.getVisibility()!=View.VISIBLE) return;
        int length=getDuration();
        timeline.setEnabled(canSeekForward());
        if(!scrubbing){
            int position=getCurrentPosition();
            elapsed.setText(timestamp(position));
            timeline.setProgress(length>0?(int)Math.min(TIMELINE_STEPS,(long)position*TIMELINE_STEPS/length):0);
        }
        duration.setText(length>0?timestamp(length):"—");
        timeline.setSecondaryProgress(Math.max(0,Math.min(100,getBufferPercentage()))*TIMELINE_STEPS/100);
        playButton.setText(isPlaying()?"Pause":"Play");
    }

    private void positionCaptions(){
        if(subtitles==null)return;
        FrameLayout.LayoutParams lp=(FrameLayout.LayoutParams)subtitles.getLayoutParams();
        int margin=dp(pip?8:24);
        if(!pip && controls!=null && controls.getVisibility()==View.VISIBLE) margin+=controls.getHeight();
        if(lp.bottomMargin!=margin){lp.bottomMargin=margin;subtitles.setLayoutParams(lp);}
    }

    private final Runnable clearFeedback=()->{if(feedback!=null)feedback.setVisibility(View.GONE);};
    private void showFeedback(String message){
        if(pip || isFinishing())return;
        feedback.setText(message);
        feedback.setVisibility(View.VISIBLE);
        root.removeCallbacks(clearFeedback);
        root.postDelayed(clearFeedback,900);
    }

    private void showGestureHelp(){
        hide.run();
        tracksDialog=new android.app.AlertDialog.Builder(this).setTitle("Video gestures")
            .setMessage("Tap or drag the timeline to jump. Double-tap left or right for 10 seconds back or forward. Hold either side to keep seeking. Swipe up or down on the left for brightness, and on the right for media volume. Pinch to zoom.")
            .setNeutralButton("Reset brightness",(d,i)->{setBrightness(-1f);reveal();})
            .setPositiveButton("OK",(d,i)->reveal()).show();
    }

    private void setBrightness(float value){
        WindowManager.LayoutParams lp=getWindow().getAttributes();
        lp.screenBrightness=value;
        getWindow().setAttributes(lp);
    }
    private float readBrightness(){
        float value=getWindow().getAttributes().screenBrightness;
        if(value>=0)return value;
        try {
            return android.provider.Settings.System.getInt(getContentResolver(),
                android.provider.Settings.System.SCREEN_BRIGHTNESS,128)/255f;
        }catch(RuntimeException ignored){return .5f;}
    }

    private int holdDirection;
    private final Runnable repeatSeek=new Runnable(){
        @Override public void run(){
            if(holdDirection==0 || pip || !hasWindowFocus() || !canSeekForward()) return;
            long current=getCurrentPosition();
            long target=boundedSeek(getDuration(),current+holdDirection*HOLD_MS);
            if(current!=target)seekTo(target);
            showFeedback((holdDirection<0?"Rewind  ":"Forward  ")+timestamp(getCurrentPosition())+"  /  "+timestamp(getDuration()));
            root.postDelayed(this,500);
        }
    };
    private void stopHold(){
        holdDirection=0;
        if(root!=null)root.removeCallbacks(repeatSeek);
    }

    private void wireGestures(){
        final ScaleGestureDetector pinch=new ScaleGestureDetector(this,new ScaleGestureDetector.SimpleOnScaleGestureListener(){
            @Override public boolean onScale(ScaleGestureDetector d){
                if(!pip && VideoSize.validStep(d.getScaleFactor())){
                    scale=VideoSize.limit(scale*d.getScaleFactor());
                    size();
                    showFeedback("Zoom  "+Math.round(scale*100)+"%");
                }
                return true;
            }
        });
        pinch.setQuickScaleEnabled(false);
        final int slop=ViewConfiguration.get(this).getScaledTouchSlop();
        final GestureDetector gestures=new GestureDetector(this,new GestureDetector.SimpleOnGestureListener(){
            private boolean adjusted, vertical, left;
            private float brightness;
            private int initialVolume;
            @Override public boolean onDown(MotionEvent e){
                adjusted=false; vertical=false; left=e.getX()<root.getWidth()/2f;
                return true;
            }
            @Override public boolean onSingleTapConfirmed(MotionEvent e){
                if(pip || !hasWindowFocus())return false;
                if(controls.getVisibility()==View.VISIBLE)hide.run();else reveal();
                return true;
            }
            private boolean doubleLeft;
            @Override public boolean onDoubleTap(MotionEvent first){
                doubleLeft=first.getX()<root.getWidth()/2f;
                return true;
            }
            @Override public boolean onDoubleTapEvent(MotionEvent e){
                if(!pip && e.getActionMasked()==MotionEvent.ACTION_DOWN && doubleLeft==(e.getX()<root.getWidth()/2f)){
                    if(seekRelative(doubleLeft?-SKIP_MS:SKIP_MS))
                        showFeedback((doubleLeft?"−10 s  ":"+10 s  ")+timestamp(getCurrentPosition()));
                }
                return true;
            }
            @Override public void onLongPress(MotionEvent e){
                if(!pip && !adjusted && canSeekForward()){
                    holdDirection=left?-1:1;
                    repeatSeek.run();
                }
            }
            @Override public boolean onScroll(MotionEvent from,MotionEvent to,float dx,float dy){
                if(pip || from==null || holdDirection!=0)return false;
                float totalY=from.getY()-to.getY();
                if(!adjusted){
                    float totalX=Math.abs(from.getX()-to.getX());
                    if(Math.max(Math.abs(totalY),totalX)<slop)return true;
                    adjusted=true;
                    vertical=Math.abs(totalY)>totalX;
                    if(!vertical)return true;
                    brightness=readBrightness();
                    initialVolume=audio==null?0:audio.getStreamVolume(AudioManager.STREAM_MUSIC);
                }
                if(!vertical)return true;
                float shift=totalY/Math.max(dp(120),root.getHeight()*.70f);
                if(left){
                    float changed=Math.max(.03f,Math.min(1f,brightness+shift));
                    setBrightness(changed);
                    showFeedback("Brightness  "+Math.round(changed*100)+"%");
                }else if(audio!=null){
                    int max=audio.getStreamMaxVolume(AudioManager.STREAM_MUSIC);
                    if(max<=0 || audio.isVolumeFixed())return true;
                    int min=Build.VERSION.SDK_INT>=28?audio.getStreamMinVolume(AudioManager.STREAM_MUSIC):0;
                    int level=Math.max(min,Math.min(max,initialVolume+Math.round(shift*(max-min))));
                    try {
                        if(level!=audio.getStreamVolume(AudioManager.STREAM_MUSIC))
                            audio.setStreamVolume(AudioManager.STREAM_MUSIC,level,0);
                        showFeedback("Media volume  "+Math.round(100f*audio.getStreamVolume(AudioManager.STREAM_MUSIC)/max)+"%");
                    }catch(SecurityException unavailable){showFeedback("Use the phone’s volume buttons");}
                }
                return true;
            }
        });
        root.setOnTouchListener(new View.OnTouchListener(){
            private boolean multi;
            @Override public boolean onTouch(View view,MotionEvent e){
                int action=e.getActionMasked();
                if(action==MotionEvent.ACTION_DOWN){multi=false;stopHold();}
                if(pip)return false;
                if(action==MotionEvent.ACTION_POINTER_DOWN && !multi){
                    multi=true;stopHold();
                    MotionEvent cancel=MotionEvent.obtain(e);
                    cancel.setAction(MotionEvent.ACTION_CANCEL);
                    gestures.onTouchEvent(cancel);
                    cancel.recycle();
                }
                pinch.onTouchEvent(e);
                if(!multi)gestures.onTouchEvent(e);
                if(action==MotionEvent.ACTION_UP || action==MotionEvent.ACTION_CANCEL)stopHold();
                return true;
            }
        });
    }

    @Override public void onWindowFocusChanged(boolean hasFocus){
        super.onWindowFocusChanged(hasFocus);
        if(!hasFocus)stopHold(); else immersivePlayer();
    }

    private void immersivePlayer(){
        if(pip || root==null || isFinishing() || isDestroyed())return;
        if(Build.VERSION.SDK_INT>=30){
            WindowInsetsController controller=getWindow().getDecorView().getWindowInsetsController();
            if(controller!=null){
                controller.setSystemBarsBehavior(WindowInsetsController.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE);
                controller.hide(WindowInsets.Type.systemBars());
                return;
            }
        }
        getWindow().getDecorView().setSystemUiVisibility(View.SYSTEM_UI_FLAG_LAYOUT_STABLE
            |View.SYSTEM_UI_FLAG_LAYOUT_FULLSCREEN|View.SYSTEM_UI_FLAG_LAYOUT_HIDE_NAVIGATION
            |View.SYSTEM_UI_FLAG_FULLSCREEN|View.SYSTEM_UI_FLAG_HIDE_NAVIGATION|View.SYSTEM_UI_FLAG_IMMERSIVE_STICKY);
    }

    private void size(){
        int w=root.getWidth(),h=root.getHeight();
        if(w<=0 || h<=0 || aspect<=0) return;
        float shape=(pip||pictureRatio==0)?aspect:RATIOS[pictureRatio];
        float height=(pictureMode==1 && !pip?Math.max(h,w/shape):Math.min(h,w/shape))*(pip?1:scale);
        int width=Math.max(1,Math.round(height*shape)), high=Math.max(1,Math.round(height));
        if(pictureMode==2&&!pip){width=Math.max(1,Math.round(w*scale));high=Math.max(1,Math.round(h*scale));}
        if(screen.getLayoutParams().width!=width || screen.getLayoutParams().height!=high)
            screen.setLayoutParams(new FrameLayout.LayoutParams(width,high,Gravity.CENTER));
        if(fit!=null) fit.setText(scale==1?PICTURES[pictureMode]:Math.round(scale*100)+"%");
    }

    private final Runnable tick=new Runnable(){
        @Override public void run(){
            if(controls==null || controls.getVisibility()!=View.VISIBLE || pip)return;
            refreshTimeline();
            root.postDelayed(this,250);
        }
    };
    private final Runnable hide=()->{
        if(root==null)return;
        root.removeCallbacks(tick);
        root.removeCallbacks(clearFeedback);
        clearFeedback.run();
        if(header!=null)header.setVisibility(View.GONE);
        if(controls!=null)controls.setVisibility(View.GONE);
        positionCaptions();
    };

    private void reveal(){
        if(pip || isFinishing() || isDestroyed() || player==null || !root.isAttachedToWindow())return;
        header.setVisibility(View.VISIBLE);
        controls.setVisibility(View.VISIBLE);
        positionCaptions();
        root.removeCallbacks(hide);
        root.removeCallbacks(tick);
        tick.run();
        android.view.accessibility.AccessibilityManager a=(android.view.accessibility.AccessibilityManager)getSystemService(ACCESSIBILITY_SERVICE);
        if(!scrubbing && isPlaying() && (a==null || !a.isTouchExplorationEnabled()))root.postDelayed(hide,5500);
    }

    @Override public void onPictureInPictureModeChanged(boolean value,Configuration c){
        super.onPictureInPictureModeChanged(value,c);
        pip=value;
        if(pip && tracksDialog!=null) tracksDialog.dismiss();
        applyCaptionStyle();
        if(pip) {stopHold();hide.run();} else {immersivePlayer();reveal();}
        if(root!=null)size();
    }
    @Override protected void onSaveInstanceState(Bundle b){
        b.putLong("pos",getCurrentPosition()); b.putBoolean("play",isPlaying());
        b.putInt("pictureMode",pictureMode);b.putInt("pictureRatio",pictureRatio);b.putFloat("pictureScale",scale);
        b.putInt("captionSize",captionSize);b.putInt("captionBackdrop",captionBackdrop);b.putInt("rateIndex",rateIndex);
        super.onSaveInstanceState(b);
    }
    private boolean hasVideo, openingCast;
    private boolean floatingVideoEnabled() { return Shields.prefs(this).getBoolean("pip",true); }
    private boolean autoVideoPip(){
        return player!=null && !openingCast && !failed && !isFinishing() && !isDestroyed()
            && MediaPolicy.autoPip(floatingVideoEnabled(),
                player.getPlaybackState()==Player.STATE_READY || player.getPlaybackState()==Player.STATE_BUFFERING,
                player.getPlayWhenReady(),hasVideo);
    }
    private PictureInPictureParams videoParams(){
        PictureInPictureParams.Builder b=new PictureInPictureParams.Builder();
        if(hasVideo) b.setAspectRatio(new android.util.Rational(Math.max(42,Math.min(238,Math.round(aspect*100))),100));
        if(Build.VERSION.SDK_INT>=31) b.setAutoEnterEnabled(autoVideoPip()).setSeamlessResizeEnabled(true);
        return b.build();
    }
    private void refreshPip(){
        if(Build.VERSION.SDK_INT>=26 && !isDestroyed() && !isFinishing()
                && getPackageManager().hasSystemFeature("android.software.picture_in_picture"))
            try { setPictureInPictureParams(videoParams()); } catch(RuntimeException ignored){}
    }
    private void enterVideoPip(){
        if(Build.VERSION.SDK_INT<26 || !floatingVideoEnabled() || pip || openingCast || !hasVideo || failed || isFinishing() || isDestroyed()) return;
        try { hide.run(); if(enterPictureInPictureMode(videoParams())) return; }
        catch(RuntimeException ignored){}
        reveal();
    }
    @Override protected void onUserLeaveHint(){
        super.onUserLeaveHint();
        if(Build.VERSION.SDK_INT>=26 && Build.VERSION.SDK_INT<31 && autoVideoPip()) enterVideoPip();
    }
    @Override protected void onResume(){
        super.onResume();
        openingCast=false; refreshPip();
    }
    @Override protected void onStart(){
        super.onStart();
        if(session!=null) session.setActive(true);
    }
    @Override protected void onStop(){
        if(session!=null) session.setActive(false);
        stopHold();
        hide.run();
        pause();
        super.onStop();
    }
    @Override protected void onDestroy(){
        if(root!=null) { root.removeCallbacks(hide); root.removeCallbacks(startupTimeout); }
        stopHold();
        hide.run();
        if(tracksDialog!=null) tracksDialog.dismiss();
        if(session!=null){session.release();session=null;}
        if(player!=null){player.release();player=null;}
        super.onDestroy();
    }
    public void start(){if(player!=null){if(player.getPlaybackState()==Player.STATE_ENDED) player.seekTo(0);player.setPlayWhenReady(true);}}
    public void pause(){if(player!=null) player.setPlayWhenReady(false);}
    public boolean isPlaying(){return player!=null && player.getPlayWhenReady() && player.getPlaybackState()!=Player.STATE_ENDED;}
    public int getDuration(){return player==null || player.getDuration()<=0 ? 0:(int)Math.min(Integer.MAX_VALUE,player.getDuration());}
    public int getCurrentPosition(){return player==null?0:(int)Math.min(Integer.MAX_VALUE,player.getCurrentPosition());}
    public int getBufferPercentage(){return player==null?0:player.getBufferedPercentage();}
    static long boundedSeek(long duration,long target){
        return Math.max(0,Math.min(duration,target));
    }
    public void seekTo(long ms){if(canSeekForward())player.seekTo(boundedSeek(getDuration(),ms));}
    private boolean seekRelative(long offsetMs){
        if(!canSeekForward())return false;
        seekTo((long)getCurrentPosition()+offsetMs);
        return true;
    }
    public boolean canPause(){return true;}
    public boolean canSeekBackward(){return canSeekForward();}
    public boolean canSeekForward(){return player!=null && getDuration()>0 && player.isCurrentWindowSeekable();}
    public int getAudioSessionId(){return 0;}
}
