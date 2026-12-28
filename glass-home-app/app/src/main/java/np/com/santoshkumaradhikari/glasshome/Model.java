package np.com.santoshkumaradhikari.glasshome;

import java.text.Normalizer;
import java.util.*;

final class Model {
    static final int MAX_DOCK = 5;
    /** Zero means no complete fixed-height row fits; never force two rows. */
    static int drawerRows(int available,int rowPixels){
        return Math.max(0,Math.min(6,available/Math.max(1,rowPixels)));
    }
    static boolean drawerUsesScroll(boolean focused,boolean query,int available,int rowPixels){
        return focused||query||drawerRows(available,rowPixels)==0;
    }
    static String fold(String s) {
        return Normalizer.normalize(s == null ? "" : s, Normalizer.Form.NFD)
            .replaceAll("(\\p{IsLatin})\\p{M}+", "$1").toLowerCase(Locale.ROOT).trim();
    }
    static boolean matches(String query,String label,String pkg) {
        String hay = fold(label+" "+pkg);
        return matchesKey(fold(query).split("\\s+"), hay);
    }
    static boolean matchesKey(String[] query,String key) {
        for (String word : query) if (!key.contains(word)) return false;
        return true;
    }
    /** Apps across in All apps. */
    static int cols(int n) { return n == 0 ? 4 : n == 2 ? 6 : 5; }
    static final String[] GRIDS={"4 × 5","4 × 6","5 × 6","5 × 7"};
    /** Columns and rows of a Home page. */
    static int[] grid(int n){return new int[][]{{4,5},{4,6},{5,6},{5,7}}[Math.max(0,Math.min(3,n))];}
    /** The dock with something put in at one place, or null when it is already full. */
    static List<String> dockPut(List<String> dock,String what,int at){
        List<String> out=new ArrayList<>(dock);int was=out.indexOf(what);
        if(was>=0){out.remove(was);if(was<at)at--;}
        if(out.size()>=MAX_DOCK)return null;
        out.add(Math.max(0,Math.min(out.size(),at)),what);return out;
    }
    /** The dock without an app, wherever it is. A folder left with one app turns back into that app. */
    static List<String> dockRemove(List<String> dock,String id){
        List<String> out=new ArrayList<>();
        for(String e:dock){
            if(e.equals(id))continue;
            if(!isFolder(e)){out.add(e);continue;}
            List<String> apps=folderApps(e);if(!apps.remove(id)){out.add(e);continue;}
            if(apps.size()==1)out.add(apps.get(0));else if(!apps.isEmpty())out.add(folder(folderName(e),apps));
        }
        return out;
    }

    // A Home entry is an app id, or a folder: "folder", its name and its app ids, split by tabs.
    static final String FOLDER = "folder\t";
    static boolean isFolder(String entry){return entry.startsWith(FOLDER);}
    static String folderName(String entry){return entry.split("\t",-1)[1];}
    static List<String> folderApps(String entry){
        String[] p=entry.split("\t",-1);List<String> out=new ArrayList<>();
        for(int i=2;i<p.length;i++)if(!p[i].isEmpty())out.add(p[i]);
        return out;
    }
    static String folder(String name,List<String> ids){
        String clean=name==null?"":name.replaceAll("[\\t\\r\\n]+"," ").trim();
        return FOLDER+(clean.isEmpty()?"Folder":clean)+"\t"+String.join("\t",new LinkedHashSet<>(ids));
    }
    /** What to keep when a note may have changed on both phones: never lose either. */
    static String mergeNote(String base,String here,String there){
        if(here.equals(there))return here;
        if(base!=null){if(here.equals(base))return there;if(there.equals(base))return here;}
        if(here.isEmpty()||there.contains(here))return there;
        if(there.isEmpty()||here.contains(there))return here;
        return there+"\n\n"+here;
    }
    /** The letter an app is filed under in the side bar. */
    static String letter(String title){
        String t=fold(title);if(t.isEmpty())return "#";
        int c=t.codePointAt(0);return Character.isLetter(c)?new String(Character.toChars(Character.toUpperCase(c))):"#";
    }

    static final String[] GROUPS={"Phone basics","Social & messages","Money","Shopping","Music & video","Photos & design","News & reading","Travel & maps","Health","Work & tools","Games","Other"};
    private static final String[][] WORDS={null,
        {"whatsapp","messenger","facebook","instagram","telegram","viber","snapchat","discord","twitter","tiktok","musically","signal","skype","imo.","reddit","pinterest","linkedin","mail"},
        {"bank","pay","wallet","klarna","esewa","khalti","revolut","monzo","starling","lloyds","barclays","hsbc","natwest","halifax","santander","finance","hmrc","invest","trading","meroshare"},
        {"shop","ebay","amazon.mshop","vinted","tesco","asda","aldi","lidl","daraz","temu","shein","argos"},
        {"music","video","youtube","netflix","spotify","radio","player","stream","primevideo","disney","iplayer","podcast","hotstar","google tv"},
        {"photo","gallery","camera","canva","snapseed","lightroom","creative","draw"},
        {"news","kindle","book","read","magazine","patro"},
        {"maps","uber","trainline","booking","flight","airbnb","waze","bus","rail","taxi"},
        {"health","fitness","workout","nhs","strava","fitbit"},
        {"office","docs","sheets","drive","notes","adobe","acrobat","scan","print","calendar","authenticator","bitwarden","password","chatgpt","openai","claude","anthropic","gemini","teams","zoom","browser","chrome","firefox","brave","files","translate","vpn","settings"},
        {"game","chess","ludo"}};
    /** Which group an app belongs to: the phone's own apps first, then what the app says it is, then its name. */
    static int group(String kind,int category,String pkg,String title){
        if(kind!=null)return kind.equals("music")?4:0;
        switch(category){      // values of ApplicationInfo.category
            case 0:return 10;case 1:case 2:return 4;case 3:return 5;case 5:return 6;case 6:return 7;
            default:break;
        }
        String s=fold(pkg+" "+title);
        for(int g=1;g<WORDS.length;g++)for(String w:WORDS[g])if(s.contains(w))return g;
        return category==4?1:category==7?9:11;
    }
}
