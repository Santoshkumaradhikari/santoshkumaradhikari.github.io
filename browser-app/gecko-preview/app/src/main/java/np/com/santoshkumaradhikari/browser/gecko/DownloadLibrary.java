package np.com.santoshkumaradhikari.browser.gecko;

import android.app.*;
import android.content.*;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.net.Uri;
import android.os.*;
import android.text.*;
import android.view.*;
import android.widget.*;
import java.util.*;
import static android.app.DownloadManager.*;
import static np.com.santoshkumaradhikari.browser.gecko.Downloads.*;

/**
 * The Downloads screen of the WebView release (same colours, chips, sorting and row menu),
 * reading the files GeckoView handed to this preview instead of Android's DownloadManager.
 */
public final class DownloadLibrary extends Activity {
    private static final int BG=0xff10141d, CARD=0xff1b2230, INK=0xfff4f7ff,
        MUTED=0xffb1bfd4, ACCENT=0xff89dfcc, WARN=0xffffa89e;
    private final String[] sections={"All","Active","Videos","Audio","Images","Files","Failed"};
    private final String[] orders={"Newest","Oldest","Largest","Name"};
    private final Handler ui=new Handler(Looper.getMainLooper());
    private final Runnable refresh=this::read;
    private final ArrayList<Item> visible=new ArrayList<>();
    private final ArrayList<TextView> chips=new ArrayList<>();
    private List<Item> items=new ArrayList<>();
    private TextView summary,empty,sort;
    private EditText search;
    private ListView list;
    private Rows adapter;
    private int section,order;
    private boolean foreground, rendered;
    private static class Item {
        long id,done,total,changed,rate,when;
        int state;
        String title,type,category,uri,error,hold;
        boolean steady,resumable;
        boolean saved(){return state==STATUS_SUCCESSFUL;}
        boolean active(){return !saved() && state!=STATUS_FAILED;}
        String size(){
            if(saved()) return bytes(total>0?total:done);
            return bytes(done)+" / "+bytes(total)+(rate>0?" · "+bytes(rate)+"/s"+eta(done,total,rate):"");
        }
    }

    private int dp(int v){return Math.round(v*getResources().getDisplayMetrics().density);}
    private GradientDrawable box(int color,int radius){
        GradientDrawable d=new GradientDrawable(); d.setColor(color); d.setCornerRadius(dp(radius));return d;
    }
    private TextView text(String value,int size,int color){
        TextView v=new TextView(this);v.setText(value);v.setTextColor(color);v.setTextSize(size);return v;
    }
    private LinearLayout line(){
        LinearLayout l=new LinearLayout(this);l.setGravity(Gravity.CENTER_VERTICAL);return l;
    }
    private TextView action(String value,View.OnClickListener listener){
        TextView v=text(value,14,ACCENT);v.setGravity(Gravity.CENTER);v.setMinHeight(dp(48));v.setMinWidth(dp(48));
        v.setPadding(dp(10),0,dp(10),0);v.setOnClickListener(listener);v.setFocusable(true);return v;
    }
    private void note(String s){Toast.makeText(this,s,Toast.LENGTH_SHORT).show();}
    private LinearLayout.LayoutParams flex(){return new LinearLayout.LayoutParams(0,-2,1);}

    @Override protected void onCreate(Bundle state){
        super.onCreate(state);
        getWindow().setStatusBarColor(BG);getWindow().setNavigationBarColor(BG);
        LinearLayout root=new LinearLayout(this);root.setOrientation(LinearLayout.VERTICAL);
        root.setBackgroundColor(BG);root.setPadding(dp(14),dp(4),dp(14),0);
        LinearLayout top=line();
        top.addView(action("‹ Back",v->finish()));
        TextView title=text("Downloads",21,INK);title.setTypeface(Typeface.DEFAULT_BOLD);top.addView(title,flex());
        top.addView(action("Folder",v->DownloadActions.folder(this,true)));
        root.addView(top);
        LinearLayout tools=line();
        search=new EditText(this);search.setHint("Search downloads");search.setSingleLine(true);
        search.setTextSize(16);search.setTextColor(INK);search.setHintTextColor(MUTED);
        search.setPadding(dp(14),0,dp(8),0);search.setMinHeight(dp(44));search.setBackground(box(CARD,14));
        tools.addView(search,flex());
        sort=action("Newest",v->new AlertDialog.Builder(this).setTitle("Sort downloads")
            .setItems(orders,(d,i)->{order=i;sort.setText(orders[i]);render();list.setSelection(0);}).show());
        tools.addView(sort);
        tools.addView(action("↻",v->read()));tools.getChildAt(2).setContentDescription("Refresh downloads");
        root.addView(tools);
        HorizontalScrollView scroll=new HorizontalScrollView(this);
        LinearLayout strip=line();
        for(int i=0;i<sections.length;i++){
            final int index=i;
            TextView chip=action(sections[i],v->{section=index;render();list.setSelection(0);});
            chips.add(chip);
            LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(-2,dp(48));
            lp.setMargins(0,dp(8),dp(6),dp(8));strip.addView(chip,lp);
        }
        scroll.addView(strip);scroll.setHorizontalScrollBarEnabled(false);root.addView(scroll);
        summary=text("Reading downloads…",13,MUTED);summary.setPadding(dp(4),0,0,dp(10));root.addView(summary);
        FrameLayout body=new FrameLayout(this);
        list=new ListView(this);list.setDivider(null);list.setDividerHeight(dp(9));
        list.setPadding(0,0,0,dp(14));list.setClipToPadding(false);
        empty=text("",16,MUTED);empty.setGravity(Gravity.CENTER);
        body.addView(empty);body.addView(list);list.setEmptyView(empty);
        adapter=new Rows();list.setAdapter(adapter);
        root.addView(body,new LinearLayout.LayoutParams(-1,0,1));setContentView(root);
        // Android 15 draws this app edge to edge (target SDK 35): keep the header out from under the status bar.
        if(android.os.Build.VERSION.SDK_INT>=30) root.setOnApplyWindowInsetsListener((v,insets)->{
            android.graphics.Insets bars=insets.getInsets(android.view.WindowInsets.Type.systemBars()|android.view.WindowInsets.Type.displayCutout());
            v.setPadding(dp(14)+bars.left,dp(4)+bars.top,dp(14)+bars.right,bars.bottom);
            return insets;
        });
        if(state!=null){
            section=state.getInt("section");order=state.getInt("order");
            sort.setText(orders[order]);search.setText(state.getString("query",""));
        }
        search.addTextChangedListener(new TextWatcher(){
            public void beforeTextChanged(CharSequence s,int a,int b,int c){}
            public void onTextChanged(CharSequence s,int a,int b,int c){render();list.setSelection(0);}
            public void afterTextChanged(Editable s){}
        });
        list.setOnItemClickListener((p,v,i,id)->{Item x=visible.get(i);if(x.saved())open(x,false,false);else menu(x);});
        list.setOnItemLongClickListener((p,v,i,id)->{menu(visible.get(i));return true;});
    }
    @Override protected void onActivityResult(int request, int result, Intent data) {
        super.onActivityResult(request, result, data);
        if (request == DownloadActions.PICK_FILE && result == RESULT_OK && data != null)
            DownloadActions.picked(this, data.getData());
    }
    @Override protected void onSaveInstanceState(Bundle state){
        state.putInt("section",section);state.putInt("order",order);state.putString("query",search.getText().toString());
        super.onSaveInstanceState(state);
    }
    @Override protected void onStart(){super.onStart();foreground=true;read();}
    @Override protected void onStop(){foreground=false;ui.removeCallbacks(refresh);super.onStop();}
    @Override protected void onDestroy(){ui.removeCallbacksAndMessages(null);super.onDestroy();}

    private void read(){
        ui.removeCallbacks(refresh);
        if(!foreground)return;
        Map<Long,Item> old=new HashMap<>();
        for(Item x:items)if(x.active())old.put(x.id,x);
        List<Item> result=new ArrayList<>();
        long now=SystemClock.elapsedRealtime();
        for(DownloadStore.Entry e:DownloadStore.all(this)){
            Item x=new Item();x.id=e.id;x.title=e.title==null||e.title.isEmpty()?"Untitled":e.title;
            x.type=e.type;x.category=kind(x.title,x.type);x.done=e.done;x.total=e.total;x.state=e.state;
            x.changed=e.when;x.uri=e.uri;x.error=e.error;x.when=now;x.hold=e.hold;x.steady=e.steady!=null;x.resumable=e.canResume && e.state==STATUS_FAILED;
            Item prior=old.get(x.id);
            if(prior!=null && x.state==STATUS_RUNNING && now>prior.when && x.done>prior.done)
                x.rate=(long)((x.done-prior.done)*1000.0/(now-prior.when));
            result.add(x);
        }
        boolean changed=!rendered || !sameRows(items,result);
        items=result;
        if(changed) { render(); rendered=true; }
        boolean busy=false;for(Item x:items)if(x.active()){busy=true;break;}
        if(busy)ui.postDelayed(refresh,1000);
    }
    // Do not invalidate layout/accessibility or replace active touch targets on
    // every timer tick when a held or stalled transfer has not changed.
    private static boolean sameRows(List<Item> a,List<Item> b){
        if(a.size()!=b.size())return false;
        for(int i=0;i<a.size();i++){
            Item x=a.get(i),y=b.get(i);
            if(x.id!=y.id||x.done!=y.done||x.total!=y.total||x.changed!=y.changed||x.rate!=y.rate
                ||x.state!=y.state||x.steady!=y.steady||x.resumable!=y.resumable
                ||!Objects.equals(x.title,y.title)||!Objects.equals(x.type,y.type)||!Objects.equals(x.category,y.category)
                ||!Objects.equals(x.uri,y.uri)||!Objects.equals(x.error,y.error)||!Objects.equals(x.hold,y.hold)) return false;
        }
        return true;
    }
    private void render(){
        for(int i=0;i<chips.size();i++){
            TextView v=chips.get(i);v.setSelected(section==i);
            v.setBackground(box(section==i?ACCENT:CARD,24));v.setTextColor(section==i?BG:INK);
        }
        String q=search.getText().toString().trim().toLowerCase(Locale.ROOT);
        int active=0;long saved=0;
        visible.clear();
        for(Item x:items){
            if(x.active())active++;
            if(x.saved())saved+=Math.max(0,x.total>0?x.total:x.done);
            if(section!=0 && !(section==1 && x.active()) && !(section==6 && x.state==STATUS_FAILED)
                && !sections[section].equals(x.category))continue;
            if(x.title.toLowerCase(Locale.ROOT).contains(q))visible.add(x);
        }
        Collections.sort(visible,(x,y)->{
            if(order==2)return Long.compare(y.total,x.total);
            if(order==3)return x.title.compareToIgnoreCase(y.title);
            return order==0?Long.compare(y.id,x.id):Long.compare(x.id,y.id);
        });
        summary.setText(visible.size()+" shown  ·  "+active+" active  ·  "+bytes(saved)+" saved overall");
        empty.setText(items.isEmpty()?"No browser downloads yet.\nNew files will appear here.":"No matching downloads");
        adapter.notifyDataSetChanged();
    }

    private final class Rows extends BaseAdapter {
        public int getCount(){return visible.size();}
        public Item getItem(int i){return visible.get(i);}
        public long getItemId(int i){return getItem(i).id;}
        public boolean hasStableIds(){return true;}
        public View getView(int i,View recycled,ViewGroup parent){
            Item x=getItem(i);
            LinearLayout row=(LinearLayout)recycled;
            if(row==null){
                row=line();row.setBackground(box(CARD,16));row.setPadding(dp(14),dp(12),dp(4),dp(12));
                LinearLayout detail=new LinearLayout(DownloadLibrary.this);detail.setOrientation(LinearLayout.VERTICAL);
                TextView name=text("",16,INK);name.setTypeface(Typeface.DEFAULT_BOLD);name.setMaxLines(2);
                name.setEllipsize(TextUtils.TruncateAt.MIDDLE);detail.addView(name);
                TextView state=text("",14,ACCENT);state.setPadding(0,dp(5),0,dp(4));detail.addView(state);
                ProgressBar bar=new ProgressBar(DownloadLibrary.this,null,android.R.attr.progressBarStyleHorizontal);
                bar.setProgressTintList(android.content.res.ColorStateList.valueOf(ACCENT));detail.addView(bar,-1,dp(10));
                detail.addView(text("",13,MUTED));row.addView(detail,flex());
                TextView more=action("⋮",null);more.setTextSize(26);more.setFocusable(false);row.addView(more);
            }
            LinearLayout detail=(LinearLayout)row.getChildAt(0);
            ((TextView)detail.getChildAt(0)).setText(x.title);
            TextView state=(TextView)detail.getChildAt(1);
            String label=status(x.state,x.done,x.total);
            if(x.active() && !x.hold.isEmpty()){int part=percent(x.done,x.total);label=x.hold+(part<0?"":" · "+part+"%");}
            if(x.resumable){int part=percent(x.done,x.total);label="Interrupted"+(part<=0?"":" at "+part+"%")+" · tap to resume";}
            else if(x.state==STATUS_FAILED)label+=" · "+(x.error==null||x.error.isEmpty()?"Download failed":x.error);
            state.setTextColor(x.state==STATUS_FAILED?WARN:ACCENT);
            state.setText(x.category+" · "+label+(x.saved()?(media(x)?" · ▶ Play":isApk(x.title,x.type)?" · Install":" · Open"):""));
            ProgressBar bar=(ProgressBar)detail.getChildAt(2);
            int p=percent(x.done,x.total);bar.setVisibility(x.active()?View.VISIBLE:View.GONE);
            bar.setIndeterminate(p<0);if(p>=0)bar.setProgress(p);
            ((TextView)detail.getChildAt(3)).setText(x.size()+(x.active()?"":" · "+android.text.format.DateFormat.getDateFormat(DownloadLibrary.this).format(new Date(x.changed))));
            View more=row.getChildAt(1);more.setContentDescription("Options for "+x.title);
            more.setOnClickListener(v->menu(x));return row;
        }
    }
    private Uri fileUri(Item x) { return LegacyDownloads.resolve(this, x.uri); }
    private boolean media(Item x) { return "Videos".equals(x.category) || "Audio".equals(x.category); }
    private void open(Item x,boolean external,boolean share){
        Uri uri=fileUri(x);
        if (!external && !share && media(x)) {
            if (!DownloadActions.readable(this,uri)) { DownloadActions.unavailable(this); return; }
            startActivity(new Intent(this,NativePlayback.class).putExtra("geckoDownloadId",x.id));
            return;
        }
        DownloadActions.open(this, uri, x.title, x.type, external, share);
    }
    private void menu(Item x){
        String[] choices=x.saved()?new String[]{media(x)?"Play":isApk(x.title,x.type)?"Install":"Open","Open with","Share","Details","Delete file"}:
            x.active()?activeChoices(x):x.resumable?new String[]{"Resume","Details","Remove failed entry"}:new String[]{"Details","Remove failed entry"};
        new AlertDialog.Builder(this).setTitle(x.title).setItems(choices,(d,i)->{
            String choice=choices[i];
            switch(choice){
                case "Play":case "Install":case "Open":open(x,false,false);break;
                case "Open with":open(x,true,false);break;
                case "Pause":hold(x,true);break;
                case "Resume":case "Try now":hold(x,false);break;
                case "Share":open(x,true,true);break;
                case "Details":
                    Uri uri=x.saved()?fileUri(x):null;
                    new AlertDialog.Builder(this).setTitle(x.title).setMessage(x.size()+"\n"+status(x.state,x.done,x.total)
                        +"\n"+DownloadActions.type(this,uri,x.title,x.type)+"\nUpdated "+java.text.DateFormat.getDateTimeInstance().format(new Date(x.changed))
                        +"\nDownloads/Nepal Browser"+(x.saved()&&!DownloadActions.readable(this,uri)?"\nFile is no longer available here.":"")+(x.error==null||x.error.isEmpty()?"":"\n"+x.error)).setPositiveButton("OK",null).show();break;
                default:confirm(x,choice);
            }
        }).show();
    }
    private static String[] activeChoices(Item x){
        if(!x.steady)return new String[]{"Details","Cancel download"};
        if(x.state!=STATUS_PAUSED)return new String[]{"Pause","Details","Cancel download"};
        return x.hold.startsWith("Reconnecting")?new String[]{"Try now","Pause","Details","Cancel download"}:new String[]{"Resume","Details","Cancel download"};
    }
    private void hold(Item x,boolean pause){
        if(x.resumable && !pause){
            String why=GeckoBrowserActivity.resumeKept(this,x.id);
            if(why!=null)note(why);
            ui.postDelayed(this::read,400);
            return;
        }
        DownloadStore.Entry e=DownloadStore.live(x.id);
        HeldBody s=e==null?null:e.steady;
        if(s==null)note("This download has already ended");
        else if(pause){s.pause();note("Pausing");}
        else s.resume();
        ui.postDelayed(this::read,400);
    }
    private void confirm(Item x,String choice){
        String warning=x.active()?"Cancel this transfer? Any partial file will be deleted.":
            x.saved()?"Permanently delete this file from Downloads?":x.resumable?"Remove this record and the part that is already saved?":"Remove this failed record?";
        new AlertDialog.Builder(this).setTitle(x.title).setMessage(warning).setNegativeButton("Back",null)
            .setPositiveButton(choice,(dialog,i)->{
                DownloadStore.Entry current=DownloadStore.live(x.id);
                if(current==null || current.state!=x.state && !(x.active() && (current.state==STATUS_RUNNING || current.state==STATUS_PAUSED))){
                    note("Download changed. Refresh and try again.");read();return;
                }
                if(x.active()){
                    current.cancel=true;
                    note("Cancelling");
                }else{
                    if(x.saved()){
                        Uri uri=fileUri(x);
                        int removed=0;
                        try { if(uri!=null)removed=getContentResolver().delete(uri,null,null); }
                        catch(RuntimeException ignored) { }
                        if(removed<=0){
                            new AlertDialog.Builder(this).setTitle("Could not delete the file")
                                .setMessage("The file may already be gone, or Android may require My Files to delete it. Keep this history entry, or remove only the entry without claiming the file was deleted.")
                                .setNegativeButton("Keep entry",null)
                                .setPositiveButton("Remove entry only",(d,j)->{DownloadStore.remove(this,x.id);read();}).show();
                            return;
                        }
                    }
                    DownloadStore.remove(this,x.id);note(x.saved()?"File deleted":"Entry removed");
                }
                ui.postDelayed(this::read,400);
            }).show();
    }
}
