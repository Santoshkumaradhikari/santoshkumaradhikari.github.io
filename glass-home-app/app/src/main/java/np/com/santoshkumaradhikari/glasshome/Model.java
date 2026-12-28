package np.com.santoshkumaradhikari.glasshome;

import java.text.Normalizer;
import java.util.*;

final class Model {
    static final int MAX_DOCK = 5;
    static final int MAX_HOME = 15;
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
    static int cols(int n) { return n == 0 ? 4 : 5; }
    static int rows(int n) { return n == 2 ? 7 : 6; }
    static List<String> prunePins(List<String> saved,Set<String> available){return prune(saved,available,MAX_DOCK);}
    static List<String> prune(List<String> saved,Set<String> available,int max){
        List<String> out=new ArrayList<>();
        for(String id:new LinkedHashSet<>(saved))if(available.contains(id)&&out.size()<max)out.add(id);
        return out;
    }
    static List<String> pin(List<String> saved,String id) {return toggle(saved,id,MAX_DOCK);}
    static List<String> toggle(List<String> saved,String id,int max) {
       ArrayList<String> out=new ArrayList<>(new LinkedHashSet<>(saved));
       if(out.contains(id)) out.remove(id);
       else if(out.size()<max) out.add(id);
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
    static boolean onHome(List<String> home,String id){
        for(String e:home)if(isFolder(e)?folderApps(e).contains(id):e.equals(id))return true;
        return false;
    }
    /** Takes an app off Home wherever it is. A folder left with one app turns back into that app. */
    static List<String> takeOff(List<String> home,String id){
        List<String> out=new ArrayList<>();
        for(String e:home){
            if(!isFolder(e)){if(!e.equals(id))out.add(e);continue;}
            List<String> apps=folderApps(e);
            if(!apps.remove(id)){out.add(e);continue;}
            if(apps.size()==1)out.add(apps.get(0));else if(!apps.isEmpty())out.add(folder(folderName(e),apps));
        }
        return out;
    }
    /** Drops app `id` onto Home entry `target`: joins a folder, or makes one with the app already there. */
    static List<String> drop(List<String> home,String id,String target){
        if(id.equals(target)||isFolder(id)||!home.contains(target))return new ArrayList<>(home);
        if(isFolder(target)&&folderApps(target).contains(id))return new ArrayList<>(home);
        List<String> out=takeOff(home,id);
        int at=out.indexOf(target);if(at<0)return new ArrayList<>(home);
        List<String> apps=isFolder(target)?folderApps(target):new ArrayList<>(Collections.singletonList(target));
        apps.add(id);out.set(at,folder(isFolder(target)?folderName(target):"Folder",apps));
        return out;
    }
    static List<String> pruneHome(List<String> home,Set<String> available,int max){
        List<String> out=new ArrayList<>();Set<String> used=new HashSet<>();
        for(String e:home){
            if(out.size()>=max)break;
            if(!isFolder(e)){if(available.contains(e)&&used.add(e))out.add(e);continue;}
            List<String> apps=new ArrayList<>();for(String id:folderApps(e))if(available.contains(id)&&used.add(id))apps.add(id);
            if(apps.size()==1)out.add(apps.get(0));else if(!apps.isEmpty())out.add(folder(folderName(e),apps));
        }
        return out;
    }
    /** The letter an app is filed under in the side bar. */
    static String letter(String title){
        String t=fold(title);if(t.isEmpty())return "#";
        int c=t.codePointAt(0);return Character.isLetter(c)?new String(Character.toChars(Character.toUpperCase(c))):"#";
    }

    /** Puts a Home entry just before or after another one. */
    static List<String> move(List<String> home,String entry,String target,boolean after){
        List<String> out=new ArrayList<>(home);
        if(entry.equals(target)||!out.contains(target)||!out.remove(entry))return new ArrayList<>(home);
        out.add(out.indexOf(target)+(after?1:0),entry);return out;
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
