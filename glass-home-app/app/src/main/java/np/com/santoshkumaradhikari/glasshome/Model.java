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
}
