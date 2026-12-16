package np.com.santoshkumaradhikari.browser;

import android.app.*;
import android.content.*;
import android.database.Cursor;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.net.Uri;
import android.os.*;
import android.text.*;
import android.view.*;
import android.widget.*;
import java.util.*;
import java.util.concurrent.*;
import static android.app.DownloadManager.*;
import static np.com.santoshkumaradhikari.browser.Downloads.*;

/** Non-exported view of this application's DownloadManager records. */
public final class DownloadLibrary extends Activity {
    private static final int BG=0xff10141d, CARD=0xff1b2230, INK=0xfff4f7ff,
        MUTED=0xffb1bfd4, ACCENT=0xff89dfcc, WARN=0xffffa89e;
    private final String[] sections={"All","Active","Videos","Audio","Images","Files","Failed"};
    private final String[] orders={"Newest","Oldest","Largest","Name"};
    private final ExecutorService io=Executors.newSingleThreadExecutor();
    private final Handler ui=new Handler(Looper.getMainLooper());
    private final Runnable refresh=this::read;
    private final ArrayList<Item> visible=new ArrayList<>();
    private final ArrayList<TextView> chips=new ArrayList<>();
    private List<Item> items=new ArrayList<>();
    private DownloadManager dm;
    private TextView summary,empty,sort;
    private EditText search;
    private ListView list;
    private Rows adapter;
    private int section,order;
    private boolean foreground,loading;
    private static class Item {
        long id,done,total,changed,rate,when;
        int state,why;
        String title,type,category;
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
        dm=(DownloadManager)getSystemService(DOWNLOAD_SERVICE);
        getWindow().setStatusBarColor(BG);getWindow().setNavigationBarColor(BG);
        LinearLayout root=new LinearLayout(this);root.setOrientation(LinearLayout.VERTICAL);
        root.setBackgroundColor(BG);root.setPadding(dp(14),dp(4),dp(14),0);
        LinearLayout top=line();
        top.addView(action("‹ Back",v->finish()));
        TextView title=text("Downloads",21,INK);title.setTypeface(Typeface.DEFAULT_BOLD);top.addView(title,flex());
        top.addView(action("Folder",v->DownloadActions.folder(this,false)));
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
    @Override protected void onDestroy(){io.shutdownNow();ui.removeCallbacksAndMessages(null);super.onDestroy();}

    private void read(){
        ui.removeCallbacks(refresh);
        if(!foreground || loading)return;
        loading=true;
        final List<Item> previous=items;
        io.execute(()->{
            Map<Long,Item> old=new HashMap<>();
            for(Item x:previous)if(x.active())old.put(x.id,x);
            List<Item> result=new ArrayList<>();
            try(Cursor c=dm.query(new Query())){
                if(c==null)throw new IllegalStateException();
                int id=c.getColumnIndexOrThrow(COLUMN_ID),name=c.getColumnIndexOrThrow(COLUMN_TITLE),
                    type=c.getColumnIndexOrThrow(COLUMN_MEDIA_TYPE),state=c.getColumnIndexOrThrow(COLUMN_STATUS),
                    done=c.getColumnIndexOrThrow(COLUMN_BYTES_DOWNLOADED_SO_FAR),size=c.getColumnIndexOrThrow(COLUMN_TOTAL_SIZE_BYTES),
                    changed=c.getColumnIndexOrThrow(COLUMN_LAST_MODIFIED_TIMESTAMP),why=c.getColumnIndexOrThrow(COLUMN_REASON);
                long now=SystemClock.elapsedRealtime();
                while(c.moveToNext() && !Thread.currentThread().isInterrupted()){
                    Item x=new Item();x.id=c.getLong(id);x.title=c.getString(name);
                    if(x.title==null || x.title.isEmpty())x.title="Untitled";
                    x.type=c.getString(type);x.category=kind(x.title,x.type);
                    x.done=c.getLong(done);x.total=c.getLong(size);x.state=c.getInt(state);
                    x.changed=c.getLong(changed);x.why=c.getInt(why);x.when=now;
                    Item prior=old.get(x.id);
                    if(prior!=null && x.state==STATUS_RUNNING && now>prior.when && x.done>prior.done)
                        x.rate=(long)((x.done-prior.done)*1000.0/(now-prior.when));
                    result.add(x);
                }
            }catch(RuntimeException e){
                ui.post(()->{loading=false;if(foreground)summary.setText("Downloads unavailable · tap ↻ to retry");});
                return;
            }
            ui.post(()->{
                loading=false;if(!foreground || isDestroyed())return;
                items=result;render();
                boolean busy=false;for(Item x:items)if(x.active()){busy=true;break;}
                if(busy)ui.postDelayed(refresh,1200);
            });
        });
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
            if(x.state==STATUS_PAUSED)label=reason(x.state,x.why);
            if(x.state==STATUS_FAILED)label+=" · "+reason(x.state,x.why);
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
    private boolean media(Item x){return "Videos".equals(x.category)||"Audio".equals(x.category);}
    private Uri fileUri(Item x) {
        try { return dm.getUriForDownloadedFile(x.id); }
        catch (RuntimeException error) { return null; }
    }
    private void open(Item x,boolean external,boolean share){
        Uri uri=fileUri(x);
        if(!external && !share && media(x)){
            if (!DownloadActions.readable(this,uri)) { DownloadActions.unavailable(this); return; }
            startActivity(new Intent(this,NativePlayback.class).putExtra("downloadId",x.id));return;
        }
        DownloadActions.open(this, uri, x.title, x.type, external, share);
    }
    private void menu(Item x){
        String[] choices=x.saved()?new String[]{media(x)?"Play":isApk(x.title,x.type)?"Install":"Open","Open with","Share","Details","Delete file"}:
            x.active()?new String[]{"Details","Cancel download"}:new String[]{"Retry","Details","Remove failed entry"};
        new AlertDialog.Builder(this).setTitle(x.title).setItems(choices,(d,i)->{
            String choice=choices[i];
            switch(choice){
                case "Play":case "Install":case "Open":open(x,false,false);break;
                case "Open with":open(x,true,false);break;
                case "Share":open(x,true,true);break;
                case "Details":
                    Uri uri=x.saved()?fileUri(x):null;
                    new AlertDialog.Builder(this).setTitle(x.title).setMessage(x.size()+"\n"+status(x.state,x.done,x.total)
                        +"\n"+DownloadActions.type(this,uri,x.title,x.type)+"\nUpdated "+java.text.DateFormat.getDateTimeInstance().format(new Date(x.changed))
                        +"\nAndroid Downloads"+(x.saved()&&!DownloadActions.readable(this,uri)?"\nFile is no longer available here.":"")+"\n"+reason(x.state,x.why)).setPositiveButton("OK",null).show();break;
                default:confirm(x,choice);
            }
        }).show();
    }
    private void confirm(Item x,String choice){
        boolean retry="Retry".equals(choice);
        String warning=retry?"Restart from the original link using your current network? No cookies are sent.":
            x.active()?"Cancel this transfer? A partial file will be removed. If it already finished, it will be kept.":
            x.saved()?"Permanently delete this file from Android Downloads?":"Remove this failed record and any partial data?";
        new AlertDialog.Builder(this).setTitle(x.title).setMessage(warning).setNegativeButton("Back",null)
            .setPositiveButton(choice,(dialog,i)->io.execute(()->{
                try(Cursor c=dm.query(new Query().setFilterById(x.id))){
                    if(c==null || !c.moveToFirst())throw new IllegalStateException();
                    int now=c.getInt(c.getColumnIndexOrThrow(COLUMN_STATUS));
                    if(now!=x.state && !(x.active() && (now==STATUS_RUNNING || now==STATUS_PENDING || now==STATUS_PAUSED)))
                        throw new IllegalStateException();
                    if(retry){
                        String url=c.getString(c.getColumnIndexOrThrow(COLUMN_URI));
                        if(now!=STATUS_FAILED || !NavigationPolicy.webDownload(url))throw new IllegalStateException();
                        String name=NavigationPolicy.filename(x.title);
                        Request r=new Request(Uri.parse(url)).setTitle(name)
                            .setDestinationInExternalPublicDir(Environment.DIRECTORY_DOWNLOADS,name)
                            .setNotificationVisibility(Request.VISIBILITY_VISIBLE_NOTIFY_COMPLETED);
                        String mime=DownloadActions.type(this,null,name,x.type);
                        if(!"*/*".equals(mime))r.setMimeType(mime);
                        if(dm.enqueue(r)<0)throw new IllegalStateException();
                    }else if(dm.remove(x.id)==0)throw new IllegalStateException();
                    ui.post(()->{if(foreground){note(retry?"New attempt queued":x.saved()?"File deleted":"Entry removed");read();}});
                }catch(RuntimeException e){ui.post(()->{if(foreground){note("File changed or action unavailable");read();}});}
            })).show();
    }
}
