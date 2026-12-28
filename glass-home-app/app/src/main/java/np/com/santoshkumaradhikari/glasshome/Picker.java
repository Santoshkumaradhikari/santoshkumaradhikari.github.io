package np.com.santoshkumaradhikari.glasshome;

import android.text.*;
import android.view.*;
import android.widget.*;
import java.util.*;
import java.util.function.Consumer;

/** Choose several apps at once, to put on a page or in a folder. */
final class Picker {
    private final HomeActivity h;private final List<HomeActivity.Item> all=new ArrayList<>(),shown=new ArrayList<>();private final Set<String> chosen=new LinkedHashSet<>();
    private final String word;private TextView done;
    Picker(HomeActivity h,String title,String word,Set<String> skip,Consumer<List<String>> then){this(h,title,word,skip,Collections.emptyList(),then);}
    /** Some can be chosen already. They stay in the order they were chosen. */
    Picker(HomeActivity h,String title,String word,Set<String> skip,List<String> start,Consumer<List<String>> then){
        this.h=h;this.word=word;chosen.addAll(start);Set<String> hidden=new HashSet<>(h.saved("hidden"));
        for(HomeActivity.Item a:h.apps)if(!skip.contains(a.id)&&!hidden.contains(a.id))all.add(a);
        shown.addAll(all);
        LinearLayout box=Panel.page(h,title);EditText find=h.field("Search apps to add");h.add(box,find,2);
        if(all.isEmpty())h.add(box,h.text("Every app is already here.",15,h.sub(),false),16);
        GridView grid=new GridView(h);grid.setNumColumns(h.getResources().getConfiguration().screenWidthDp>520?6:4);grid.setVerticalScrollBarEnabled(false);grid.setSelector(new android.graphics.drawable.ColorDrawable(0));grid.setVerticalSpacing(h.d(4));
        BaseAdapter tiles=new BaseAdapter(){
            @Override public int getCount(){return shown.size();}
            @Override public Object getItem(int i){return shown.get(i);}
            @Override public long getItemId(int i){return i;}
            @Override public View getView(int i,View old,ViewGroup parent){
                h.plain();HomeActivity.Cell c;
                if(old!=null)c=(HomeActivity.Cell)old.getTag();
                else{c=h.cell(true,false);c.view.setTag(c);c.view.setPadding(0,h.d(8),0,h.d(8));c.view.setOnLongClickListener(null);c.view.setLongClickable(false);
                    // Each app takes its own tap. A list drops a tap when the next one follows quickly.
                    c.view.setOnClickListener(v->{HomeActivity.Cell on=(HomeActivity.Cell)v.getTag();if(!chosen.remove(on.item.id))chosen.add(on.item.id);paint(on);count();});}
                h.bind(c,shown.get(i));paint(c);return c.view;
            }
        };
        grid.setAdapter(tiles);
        find.addTextChangedListener(new TextWatcher(){
            public void beforeTextChanged(CharSequence s,int a,int b,int c){}
            public void onTextChanged(CharSequence s,int a,int b,int c){String[] words=Model.fold(s.toString()).split("\\s+");shown.clear();for(HomeActivity.Item x:all)if(Model.matchesKey(words,x.key))shown.add(x);tiles.notifyDataSetChanged();}
            public void afterTextChanged(Editable e){}
        });
        LinearLayout.LayoutParams q=new LinearLayout.LayoutParams(-1,0,1);q.topMargin=h.d(8);box.addView(grid,q);
        LinearLayout row=h.horiz();
        h.split(row,h.button("Choose all",()->{boolean full=chosen.size()>=all.size();chosen.clear();if(!full)for(HomeActivity.Item a:all)chosen.add(a.id);tiles.notifyDataSetChanged();count();}));
        done=h.pick(word,true,()->{List<String> out=new ArrayList<>(chosen);h.closePanel();then.accept(out);});h.split(row,done);h.add(box,row,8);count();
        h.open(box,null,Panel.TALL,null);
    }
    private void paint(HomeActivity.Cell c){
        boolean on=chosen.contains(c.item.id);c.view.setBackground(on?h.glass(h.alpha(h.colour,0x47),18,h.colour):null);c.view.setContentDescription(c.item.title+(on?", chosen":""));
    }
    private void count(){done.setText(chosen.isEmpty()?word:word+" "+chosen.size());done.setContentDescription(done.getText());done.setAlpha(chosen.isEmpty()?.55f:1);}
}
