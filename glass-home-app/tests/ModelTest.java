package np.com.santoshkumaradhikari.glasshome;
import java.util.*;
public final class ModelTest {
    static int n; static void eq(Object expected,Object actual){n++;if(!Objects.equals(expected,actual))throw new AssertionError(expected+" != "+actual);}
    public static void main(String[] args){
        eq(true,Model.matches("CAFE","Café","np.cafe"));
        eq(true,Model.matches("cam google","Camera","com.google.cam"));
        eq(false,Model.matches("offline","Camera","com.google.camera"));
        eq(true,Model.matches("  ","Camera","camera"));
        eq("music",Model.fold(" MUSIC  "));
        eq(true,Model.matches("काठमण","काठमण्डु","np.kathmandu"));
        eq(4,Model.cols(0));eq(5,Model.cols(1));eq(5,Model.cols(2));
        eq(6,Model.rows(0));eq(6,Model.rows(1));eq(7,Model.rows(2));
        eq(List.of("b"),Model.pin(List.of("a","b","a"),"a"));
        eq(List.of("a","b"),Model.pin(List.of("a"),"b"));
        eq(List.of("a","b","c","d","e"),Model.pin(List.of("a","b","c","d","e"),"f"));
        eq(List.of("b","d"),Model.prunePins(List.of("a","b","b","d","old"),Set.of("b","d")));
        eq(List.of(),Model.prunePins(List.of("old"),Set.of("new")));
        eq(List.of("a","b","c","d","e"),Model.prunePins(List.of("a","b","c","d","e","f"),Set.of("a","b","c","d","e","f")));
        List<String> full=new ArrayList<>();for(int i=0;i<Model.MAX_HOME;i++)full.add("a"+i);
        eq(full,Model.toggle(full,"extra",Model.MAX_HOME));
        eq(Model.MAX_HOME-1,Model.toggle(full,"a3",Model.MAX_HOME).size());
        eq(6,Model.prune(List.of("a","b","c","d","e","f"),Set.of("a","b","c","d","e","f"),Model.MAX_HOME).size());
        System.out.println(n+" model checks passed");
    }
}
