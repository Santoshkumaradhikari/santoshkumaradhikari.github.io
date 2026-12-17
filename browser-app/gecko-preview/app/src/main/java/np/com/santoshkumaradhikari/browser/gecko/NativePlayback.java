// Copied from browser-app/src/.../NativePlayback.java by tools/sync-shared.py. Edit the release file, then run the tool.
package np.com.santoshkumaradhikari.browser.gecko;

import android.app.Activity;
import android.app.PictureInPictureParams;
import android.content.res.Configuration;
import android.graphics.Color;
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
public final class NativePlayback extends Activity implements MediaController.MediaPlayerControl {
    private FrameLayout root;
    private SurfaceView screen;
    private HorizontalScrollView tools;
    private MediaController controls;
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
    private boolean pip, failed, moved, youtube, rendered;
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
            controls.hide();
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
        controls.hide();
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
        controls.hide();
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
        controls.hide();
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
    private final Runnable hide=()->{ if (tools!=null) tools.setVisibility(View.GONE); };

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
        getWindow().setFlags(WindowManager.LayoutParams.FLAG_FULLSCREEN,WindowManager.LayoutParams.FLAG_FULLSCREEN);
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
        tools=new HorizontalScrollView(this);
        LinearLayout row=new LinearLayout(this);
        tools.addView(row);
        root.addView(tools,new FrameLayout.LayoutParams(-2,-2,Gravity.TOP|Gravity.CENTER_HORIZONTAL));
        button(row,"Back",v->finish());
        fit=button(row,"Picture",v->showPicture());
        rate=button(row,rateLabels[rateIndex],v->showRate());
        button(row,"Quality",v->tracks(C.TRACK_TYPE_VIDEO,"Quality"));
        button(row,"Audio",v->tracks(C.TRACK_TYPE_AUDIO,"Audio"));
        button(row,"CC",v->showCaptionMenu());
        if(Build.VERSION.SDK_INT>=26 && floatingVideoEnabled()
                && getPackageManager().hasSystemFeature("android.software.picture_in_picture"))
            button(row,"PiP",v->enterVideoPip());
        if (Shields.prefs(this).getBoolean("cast_controls",false))
            button(row,"Cast",v->{openingCast=true; refreshPip(); ScreenCast.show(this);});
        button(row,"−10s",v->seekTo(getCurrentPosition()-10000));
        button(row,"+10s",v->seekTo((int)Math.min(getDuration()>0?getDuration():Integer.MAX_VALUE,(long)getCurrentPosition()+10000)));
        root.addOnLayoutChangeListener((v,l,t,r,b,ol,ot,or,ob)->size());
        ScaleGestureDetector pinch=new ScaleGestureDetector(this,new ScaleGestureDetector.SimpleOnScaleGestureListener(){
            @Override public boolean onScale(ScaleGestureDetector d){
                if(!pip && VideoSize.validStep(d.getScaleFactor())){
                    scale=VideoSize.limit(scale*d.getScaleFactor());
                    size();
                }
                return true;
            }
        });
        pinch.setQuickScaleEnabled(false);
        GestureDetector hold=new GestureDetector(this,new GestureDetector.SimpleOnGestureListener(){
            @Override public boolean onDown(MotionEvent event){return true;}
            @Override public void onLongPress(MotionEvent event){
                if(!moved && !pip){moved=true;showTracks();}
            }
        });
        root.setOnTouchListener((v,e)->{
            if(e.getActionMasked()==MotionEvent.ACTION_DOWN) moved=false;
            if(e.getPointerCount()>1) moved=true;
            hold.onTouchEvent(e);
            pinch.onTouchEvent(e);
            if(!moved && e.getActionMasked()==MotionEvent.ACTION_UP) reveal();
            return true;
        });
        controls=new MediaController(this);
        controls.setAnchorView(root);
        controls.setMediaPlayer(this);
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
                @Override public void onSeekTo(long ms){ seekTo((int)Math.min(Integer.MAX_VALUE,ms)); }
                @Override public void onFastForward(){ seekTo(getCurrentPosition()+10000); }
                @Override public void onRewind(){ seekTo(getCurrentPosition()-10000); }
            });
            session.setFlags(MediaSession.FLAG_HANDLES_MEDIA_BUTTONS|MediaSession.FLAG_HANDLES_TRANSPORT_CONTROLS);
            session.setActive(true);
            player.addVideoListener(new VideoListener(){
                @Override public void onRenderedFirstFrame(){ rendered=true; root.removeCallbacks(startupTimeout); }
                @Override public void onVideoSizeChanged(int width,int height,int rotation,float ratio){
                    if(width>0 && height>0 && ratio>0) {
                        aspect=width*ratio/height;
                        if(rotation==90 || rotation==270) aspect=1/aspect;
                        hasVideo=true; refreshPip();
                        size();
                    }
                }
            });
            player.addListener(new Player.EventListener(){
                @Override public void onPositionDiscontinuity(int reason){ publish(); }
                @Override public void onPlaybackParametersChanged(PlaybackParameters p){ publish(); }
                @Override public void onPlayerError(ExoPlaybackException e){ failure(); }
                @Override public void onPlayerStateChanged(boolean play,int status){
                    screen.setKeepScreenOn(play && status!=Player.STATE_ENDED && status!=Player.STATE_IDLE);
                    publish();
                    refreshPip();
                    if(status==Player.STATE_ENDED) reveal();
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
        Toast.makeText(this,(getIntent().hasExtra("downloadId") || getIntent().hasExtra("geckoDownloadId"))?"Cannot play this file. Try Open with in Downloads.":"Native playback unavailable. Continue in the web player.",Toast.LENGTH_LONG).show();
        finish();
    }

    private Button button(LinearLayout row,String label,View.OnClickListener action){
        Button b=new Button(this);
        b.setAllCaps(false);
        b.setText(label);
        b.setOnClickListener(v->{reveal();action.onClick(v);});
        row.addView(b);
        return b;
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

    private void reveal(){
        if(pip || isFinishing() || isDestroyed() || player==null || !root.isAttachedToWindow()) return;
        tools.setVisibility(View.VISIBLE);
        root.removeCallbacks(hide);
        root.postDelayed(hide,6500);
        controls.show(3500);
    }

    @Override public void onPictureInPictureModeChanged(boolean value,Configuration c){
        super.onPictureInPictureModeChanged(value,c);
        pip=value;
        if(pip && tracksDialog!=null) tracksDialog.dismiss();
        applyCaptionStyle();
        if(pip) {controls.hide();hide.run();} else reveal();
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
        try { controls.hide(); if(enterPictureInPictureMode(videoParams())) return; }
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
        if(controls!=null) controls.hide();
        pause();
        super.onStop();
    }
    @Override protected void onDestroy(){
        if(root!=null) { root.removeCallbacks(hide); root.removeCallbacks(startupTimeout); }
        if(controls!=null) controls.hide();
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
    public void seekTo(int ms){if(canSeekForward()) player.seekTo(Math.max(0,ms));}
    public boolean canPause(){return true;}
    public boolean canSeekBackward(){return canSeekForward();}
    public boolean canSeekForward(){return player!=null && player.isCurrentWindowSeekable();}
    public int getAudioSessionId(){return 0;}
}
