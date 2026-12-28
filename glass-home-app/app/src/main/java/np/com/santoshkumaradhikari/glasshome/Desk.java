package np.com.santoshkumaradhikari.glasshome;

import java.util.*;

/** Home's pages: which app, folder or widget covers which cells. There is no limit on pages. No Android here, so it is tested on its own. */
final class Desk {
    static final class Tile {
        String what;int x,y,w,h;
        Tile(String what,int x,int y,int w,int h){this.what=what;this.x=x;this.y=y;this.w=Math.max(1,w);this.h=Math.max(1,h);}
        boolean meets(int ox,int oy,int ow,int oh){return ox<x+w&&ox+ow>x&&oy<y+h&&oy+oh>y;}
        Tile copy(){return new Tile(what,x,y,w,h);}
        @Override public String toString(){return x+","+y+","+w+","+h+" "+what;}
    }
    static final String CARD="c:",WIDGET="w:",LINK="s:";
    final int cols,rows;
    final List<List<Tile>> pages=new ArrayList<>();
    Desk(int cols,int rows){this.cols=Math.max(1,cols);this.rows=Math.max(1,rows);pages.add(new ArrayList<>());}

    static boolean isCard(String what){return what.startsWith(CARD)||what.startsWith(WIDGET);}
    /** Only apps and shortcuts can go inside a folder. */
    static boolean single(String what){return !isCard(what)&&!Model.isFolder(what);}

    // ---- saved as one line for each tile: page,x,y,w,h then what it is
    String write(){
        StringBuilder out=new StringBuilder();
        for(int p=0;p<pages.size();p++)for(Tile t:pages.get(p)){if(out.length()>0)out.append('\n');out.append(p).append(',').append(t);}
        return out.toString();
    }
    static Desk read(String all,int cols,int rows){
        Desk d=new Desk(cols,rows);
        for(String line:all.split("\n")){
            int cut=line.indexOf(' ');if(cut<0||cut==line.length()-1)continue;
            String[] n=line.substring(0,cut).split(",");if(n.length!=5)continue;
            try{
                int p=Integer.parseInt(n[0]);if(p<0||p>999)continue;
                while(d.pages.size()<=p)d.pages.add(new ArrayList<>());
                d.pages.get(p).add(new Tile(line.substring(cut+1),Integer.parseInt(n[1]),Integer.parseInt(n[2]),Integer.parseInt(n[3]),Integer.parseInt(n[4])));
            }catch(NumberFormatException ignored){}
        }
        d.mend();return d;
    }
    /** The same pages on a grid of another size. What no longer fits moves to the nearest page with room. */
    Desk fit(int newCols,int newRows){
        if(newCols==cols&&newRows==rows)return this;
        Desk d=new Desk(newCols,newRows);d.pages.clear();
        for(List<Tile> page:pages){List<Tile> next=new ArrayList<>();for(Tile t:page)next.add(t.copy());d.pages.add(next);}
        if(d.pages.isEmpty())d.pages.add(new ArrayList<>());
        d.mend();return d;
    }
    Desk flow(int newCols,int newRows){return flow(newCols,newRows,false);}
    /** For a phone held sideways: every page in reading order, on as many shorter pages as it needs. Never saved. The first page can be left empty, for styles that draw it themselves. */
    Desk flow(int newCols,int newRows,boolean skipFirst){
        Desk d=new Desk(newCols,newRows);int from=skipFirst?1:0;
        for(List<Tile> page:pages.subList(skipFirst?1:0,pages.size())){
            if(page.isEmpty())continue;
            for(Tile t:ordered(page))d.place(t.copy(),from);
            from=d.pages.size();
        }
        return d;
    }
    private static List<Tile> ordered(List<Tile> page){
        List<Tile> out=new ArrayList<>(page);out.sort((a,b)->a.y!=b.y?a.y-b.y:a.x-b.x);return out;
    }
    /** Puts right anything outside the grid, overlapping or saved twice. */
    private void mend(){
        Set<String> seen=new HashSet<>();List<Tile> lost=new ArrayList<>();List<Integer> from=new ArrayList<>();
        for(int p=0;p<pages.size();p++){
            List<Tile> keep=new ArrayList<>(),old=ordered(pages.get(p));pages.set(p,keep);
            for(Tile t:old){
                if(!once(t,seen))continue;
                t.w=Math.min(t.w,cols);t.h=Math.min(t.h,rows);
                if(t.x>=0&&t.y>=0&&t.x+t.w<=cols&&t.y+t.h<=rows&&free(p,t.x,t.y,t.w,t.h))keep.add(t);else{lost.add(t);from.add(p);}
            }
        }
        for(int i=0;i<lost.size();i++)place(lost.get(i),from.get(i));
        tidy();
    }
    private static boolean once(Tile t,Set<String> seen){
        if(!Model.isFolder(t.what))return seen.add(t.what);
        List<String> apps=new ArrayList<>();for(String id:Model.folderApps(t.what))if(single(id)&&seen.add(id))apps.add(id);
        return become(t,apps);
    }
    /** Sets a folder's contents. A folder left with one app turns back into that app. */
    private static boolean become(Tile t,List<String> apps){
        if(apps.isEmpty())return false;
        t.what=apps.size()==1?apps.get(0):Model.folder(Model.folderName(t.what),apps);
        return true;
    }

    // ---- looking
    boolean free(int page,int x,int y,int w,int h){for(Tile t:pages.get(page))if(t.meets(x,y,w,h))return false;return true;}
    Tile at(int page,int x,int y){if(page>=0&&page<pages.size())for(Tile t:pages.get(page))if(t.meets(x,y,1,1))return t;return null;}
    int pageOf(Tile t){for(int p=0;p<pages.size();p++)for(Tile o:pages.get(p))if(o==t)return p;return -1;}
    /** The tile that is this app, or the folder it is in. */
    Tile holding(String id){
        for(List<Tile> page:pages)for(Tile t:page)if(t.what.equals(id)||Model.isFolder(t.what)&&Model.folderApps(t.what).contains(id))return t;
        return null;
    }
    Tile exact(String what){for(List<Tile> page:pages)for(Tile t:page)if(t.what.equals(what))return t;return null;}
    boolean has(String id){return holding(id)!=null;}
    List<String> apps(){
        List<String> out=new ArrayList<>();
        for(List<Tile> page:pages)for(Tile t:page)if(Model.isFolder(t.what))out.addAll(Model.folderApps(t.what));else if(!isCard(t.what))out.add(t.what);
        return out;
    }
    /** The free place closest to a cell, or nothing when the page is full. */
    int[] nearest(int page,int w,int h,int x,int y){
        int[] best=null;int far=Integer.MAX_VALUE;
        for(int cy=0;cy+h<=rows;cy++)for(int cx=0;cx+w<=cols;cx++){
            int d=(cx-x)*(cx-x)+(cy-y)*(cy-y);
            if(d<far&&free(page,cx,cy,w,h)){far=d;best=new int[]{cx,cy};}
        }
        return best;
    }
    private int[] first(int page,int w,int h){
        for(int y=0;y+h<=rows;y++)for(int x=0;x+w<=cols;x++)if(free(page,x,y,w,h))return new int[]{x,y};
        return null;
    }

    // ---- changing
    /** Adds a tile to the first page with room, starting at one page. Makes a new page when all are full. */
    int place(Tile t,int from){
        t.w=Math.min(t.w,cols);t.h=Math.min(t.h,rows);
        for(int p=Math.max(0,from);;p++){
            while(pages.size()<=p)pages.add(new ArrayList<>());
            int[] at=first(p,t.w,t.h);if(at==null)continue;
            t.x=at[0];t.y=at[1];pages.get(p).add(t);return p;
        }
    }
    /** Puts a tile in exact cells. Whatever was there moves to the closest free cells, or on to the next page with room. */
    void put(Tile t,int page,int x,int y){
        for(List<Tile> p:pages)p.remove(t);
        while(pages.size()<=page)pages.add(new ArrayList<>());
        t.w=Math.min(t.w,cols);t.h=Math.min(t.h,rows);
        t.x=Math.max(0,Math.min(cols-t.w,x));t.y=Math.max(0,Math.min(rows-t.h,y));
        List<Tile> here=pages.get(page),moved=new ArrayList<>();
        for(Iterator<Tile> i=here.iterator();i.hasNext();){Tile o=i.next();if(o.meets(t.x,t.y,t.w,t.h)){i.remove();moved.add(o);}}
        here.add(t);
        moved.sort((a,b)->b.w*b.h-a.w*a.h);
        for(Tile o:moved){
            int[] at=nearest(page,o.w,o.h,o.x,o.y);
            if(at!=null){o.x=at[0];o.y=at[1];here.add(o);}else place(o,page+1);
        }
    }
    void size(Tile t,int w,int h){
        int page=pageOf(t);if(page<0)return;
        t.w=Math.max(1,Math.min(cols,w));t.h=Math.max(1,Math.min(rows,h));put(t,page,t.x,t.y);
    }
    /** Takes something off Home, wherever it is. */
    boolean remove(String id){
        for(List<Tile> page:pages)for(Iterator<Tile> i=page.iterator();i.hasNext();){
            Tile t=i.next();
            if(t.what.equals(id)){i.remove();return true;}
            if(!Model.isFolder(t.what))continue;
            List<String> apps=Model.folderApps(t.what);
            if(apps.remove(id)){if(!become(t,apps))i.remove();return true;}
        }
        return false;
    }
    /** Drops an app onto another app, which makes a folder, or into a folder already there. */
    boolean join(String id,Tile target){
        if(!single(id)||isCard(target.what)||target.what.equals(id))return false;
        boolean folder=Model.isFolder(target.what);
        if(folder&&Model.folderApps(target.what).contains(id))return false;
        remove(id);
        List<String> apps=folder?Model.folderApps(target.what):new ArrayList<>(Collections.singletonList(target.what));
        apps.add(id);target.what=Model.folder(folder?Model.folderName(target.what):"Folder",apps);return true;
    }
    /** Drops pages with nothing on them. The first page always stays. */
    void tidy(){for(int p=pages.size()-1;p>0;p--)if(pages.get(p).isEmpty())pages.remove(p);}

    /** How many cells one of Glass Home's own cards starts with. */
    static int[] cardSize(String kind,int cols){
        switch(kind){
            case "clock":return new int[]{cols,2};
            case "patro":case "battery":return new int[]{2,1};
            case "tools":case "world":return new int[]{cols,1};
            case "note":return new int[]{cols,1};
            case "canon":case "used":return new int[]{cols,2};
            case "festivals":case "events":case "rates":return new int[]{cols,3};
            default:return new int[]{cols,4};
        }
    }
    /** A first Home: cards at the top, apps at the bottom where a thumb reaches them. */
    static Desk start(int cols,int rows,List<String> cards,List<String> apps){
        Desk d=new Desk(cols,rows);int below=0;
        for(String c:cards){
            int[] s=c.startsWith(CARD)?cardSize(c.substring(CARD.length()),cols):new int[]{cols,2};
            Tile t=new Tile(c,0,0,s[0],s[1]);d.place(t,0);if(d.pageOf(t)==0)below=Math.max(below,t.y+t.h);
        }
        int lines=(apps.size()+cols-1)/cols,y=Math.max(below,rows-lines),i=0;
        for(String a:apps){
            int x=i%cols,line=y+i/cols;i++;Tile t=new Tile(a,x,line,1,1);
            if(line<rows&&d.free(0,x,line,1,1))d.pages.get(0).add(t);else d.place(t,1);
        }
        return d;
    }

    // ---- a pinned shortcut from another app: its app, its own name for it, and the title to show
    static String link(String pkg,String id,String title){return LINK+code(pkg)+":"+code(id)+":"+code(title);}
    static String[] linkParts(String what){
        String[] p=what.split(":",-1);if(p.length!=4||!what.startsWith(LINK))return null;
        try{String[] out=new String[3];for(int i=0;i<3;i++)out[i]=java.net.URLDecoder.decode(p[i+1],"UTF-8");return out;}
        catch(java.io.UnsupportedEncodingException|IllegalArgumentException e){return null;}
    }
    private static String code(String s){try{return java.net.URLEncoder.encode(s==null?"":s,"UTF-8");}catch(java.io.UnsupportedEncodingException e){return "";}}
}
