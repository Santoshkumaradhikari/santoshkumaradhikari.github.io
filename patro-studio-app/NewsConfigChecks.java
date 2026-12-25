package np.com.santoshkumaradhikari.patropreview;
import java.util.*;
public class NewsConfigChecks {
 static void ok(boolean v){if(!v)throw new AssertionError();}
 public static void main(String[] args){
 ok(NewsConfig.SOURCE_IDS.length==20);ok(new HashSet<>(Arrays.asList(NewsConfig.SOURCE_IDS)).size()==20);ok(NewsConfig.CAT_IDS.length==13);
 ok(NewsConfig.matches("onlinekhabar","sports",Set.of("onlinekhabar"),Set.of("sports")));ok(!NewsConfig.matches("onlinekhabar","world",Set.of("onlinekhabar"),Set.of("sports")));ok(!NewsConfig.matches("fake","sports",Set.of("fake"),Set.of("sports")));
 String a="0123456789abcdef01234567",b="abcdef0123456789abcdef01";ok(NewsConfig.id(a));ok(!NewsConfig.id("javascript:"));ok(NewsConfig.remember(List.of(a,a,b),Set.of(a)).size()==2);
 List<String> many=new ArrayList<>();for(int i=0;i<4000;i++)many.add(String.format("%024x",i));ok(NewsConfig.remember(many,Set.of()).size()==3000);
 System.out.println("10 native alert configuration checks passed");
 }
}
