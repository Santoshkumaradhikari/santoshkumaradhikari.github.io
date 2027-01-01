package np.com.santoshkumaradhikari.ask;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.RectF;
import android.view.View;
import android.widget.LinearLayout;
import android.widget.HorizontalScrollView;
import android.widget.TextView;

import java.util.List;
import java.util.ArrayList;

/** Native renderer, no script evaluation or remote chart service. Accessible tabular values under every chart. */
final class VisualViews {
    private static final int[] COLORS={0xff2479bb,0xffcf3154,0xff169c88,0xffd68c12,0xff846bd1,0xff4685ad,0xffcf6f30,0xff6c9d49};
    static View card(Context c,Ui ui,ResearchVisual v){
        LinearLayout box=new LinearLayout(c);box.setOrientation(LinearLayout.VERTICAL);box.setPadding(ui.dp(10),ui.dp(12),ui.dp(10),ui.dp(12));box.setBackground(ui.round(ui.surface2,14,ui.line));
        LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(-1,-2);lp.topMargin=ui.dp(8);box.setLayoutParams(lp);
        box.addView(ui.text(v.title,16,ui.ink,true));TextView note=ui.text(v.note,12,ui.muted,false);note.setPadding(0,ui.dp(4),0,ui.dp(6));box.addView(note);
        box.addView(ui.text("AI-supplied data · verify sources and units",11,ui.muted,false));
        switch(v.type){
            case "table": addTable(c,ui,box,v.labels,v.rows);break;
            case "diagram":for(int i=0;i<v.labels.size();i++){if(i>0)box.addView(ui.text("↓",18,ui.accent,true));TextView s=ui.text((i+1)+". "+v.labels.get(i),14,ui.ink,true);s.setBackground(ui.round(ui.surface,10,ui.line));s.setPadding(ui.dp(8),ui.dp(8),ui.dp(8),ui.dp(8));box.addView(s);}break;
            default:
                Plot plot=new Plot(c,ui,v);box.addView(plot,new LinearLayout.LayoutParams(-1,ui.dp(220)));
                List<List<String>> rows=new ArrayList<>();
                for(int i=0;i<v.labels.size();i++){List<String> r=new ArrayList<>();r.add(v.labels.get(i));if(v.type.equals("map")){r.add(Double.toString(v.lats.get(i)));r.add(Double.toString(v.lons.get(i)));}else {r.add(Double.toString(v.values.get(i)));if(v.type.equals("pie"))r.add(String.format(java.util.Locale.US,"%.2f%%",100*v.values.get(i)/v.total()));}rows.add(r);}
                if(v.type.equals("map"))box.addView(ui.text("Latitude/longitude plot, not a navigation map. Verify coordinates.",12,ui.muted,false));
                addTable(c,ui,box,v.type.equals("map")?java.util.Arrays.asList("Location","Latitude","Longitude"):v.type.equals("pie")?java.util.Arrays.asList("Category","Value","Share"):java.util.Arrays.asList("Category","Value"),rows);
        }
        return box;
    }
    private static void addTable(Context c,Ui ui,LinearLayout target,List<String> labels,List<List<String>> rows){
        HorizontalScrollView scroll=new HorizontalScrollView(c);LinearLayout body=new LinearLayout(c);body.setOrientation(LinearLayout.VERTICAL);
        row(c,ui,body,labels,true,0);for(int i=0;i<rows.size();i++)row(c,ui,body,rows.get(i),false,i);scroll.addView(body);target.addView(scroll);
    }
    private static void row(Context c,Ui ui,LinearLayout body,List<String> vals,boolean head,int index){
        LinearLayout r=new LinearLayout(c);r.setBackgroundColor(head?ui.line:index%2==0?ui.surface:ui.surface2);
        for(String s:vals){TextView t=ui.text(s,13,ui.ink,head);t.setPadding(ui.dp(8),ui.dp(7),ui.dp(8),ui.dp(7));t.setTextIsSelectable(!head);r.addView(t,new LinearLayout.LayoutParams(ui.dp(134),-2));}body.addView(r);
    }
    private static final class Plot extends View {
        final Paint p=new Paint(Paint.ANTI_ALIAS_FLAG);final Ui ui;final ResearchVisual v;
        Plot(Context c,Ui ui,ResearchVisual v){super(c);this.ui=ui;this.v=v;setContentDescription(v.title+". Exact data listed below.");}
        void color(int color){p.setColor(color);p.setStyle(Paint.Style.FILL);}
        @Override protected void onDraw(Canvas c){
            super.onDraw(c);float w=getWidth(),h=getHeight(),pad=ui.dp(20);float left=pad,right=w-pad,top=pad,bottom=h-pad;if(right<=left||bottom<=top)return;
            p.setStrokeWidth(ui.dp(1));color(ui.muted);p.setTextSize(ui.dp(10));
            if(v.type.equals("pie")){
                float d=Math.min(right-left,bottom-top);RectF r=new RectF((w-d)/2,(h-d)/2,(w+d)/2,(h+d)/2);float start=-90f;double sum=v.total();
                for(int i=0;i<v.values.size();i++){float a=(float)(360*v.values.get(i)/sum);color(COLORS[i%COLORS.length]);c.drawArc(r,start,a,true,p);start+=a;}return;
            }
            if(v.type.equals("map")){
                color(ui.line);for(int i=0;i<=6;i++){float x=left+(right-left)*i/6f;c.drawLine(x,top,x,bottom,p);}for(int i=0;i<=3;i++){float y=top+(bottom-top)*i/3f;c.drawLine(left,y,right,y,p);}
                color(ui.muted);c.drawText("-180°",left,bottom+ui.dp(12),p);c.drawText("+180°",right-ui.dp(29),bottom+ui.dp(12),p);
                for(int i=0;i<v.labels.size();i++){float x=(float)(left+(v.lons.get(i)+180)/360*(right-left)),y=(float)(bottom-(v.lats.get(i)+90)/180*(bottom-top));color(COLORS[i%COLORS.length]);c.drawCircle(x,y,ui.dp(4),p);c.drawText(Integer.toString(i+1),x+ui.dp(5),y,p);}return;
            }
            double min=0,max=0;for(double n:v.values){min=Math.min(min,n);max=Math.max(max,n);}if(min==max)max=min+1;
            float zero=(float)(bottom-(0-min)/(max-min)*(bottom-top));color(ui.muted);c.drawLine(left,zero,right,zero,p);
            float step=(right-left)/v.values.size(),px=0,py=0;
            for(int i=0;i<v.values.size();i++){float x=left+(i+.5f)*step,y=(float)(bottom-(v.values.get(i)-min)/(max-min)*(bottom-top));color(COLORS[i%COLORS.length]);if(v.type.equals("bar"))c.drawRect(x-step*.33f,Math.min(y,zero),x+step*.33f,Math.max(y,zero),p);else{p.setStrokeWidth(ui.dp(2));if(i>0)c.drawLine(px,py,x,y,p);c.drawCircle(x,y,ui.dp(3),p);}px=x;py=y;color(ui.muted);c.drawText(String.valueOf(i+1),x-ui.dp(3),bottom+ui.dp(12),p);}
            color(ui.muted);c.drawText("max "+Double.toString(max),left,top-ui.dp(3),p);
        }
    }
}
