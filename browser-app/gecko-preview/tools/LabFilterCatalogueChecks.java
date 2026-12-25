package np.com.santoshkumaradhikari.browser.gecko;
import java.util.HashSet;
final class LabFilterCatalogueChecks {
 public static void main(String[] args){
  HashSet<String> ids=new HashSet<>(),urls=new HashSet<>();
  for(String[] l:LabFilterCatalogue.EXTRA) {
    if(!ids.add(l[0])||!urls.add(l[2])||!l[2].startsWith("https://")||!l[6].equals("manual")
      ||!LabFilterCatalogue.extra(l)||LabFilterCatalogue.minRules(l)<1) throw new AssertionError(l[0]);
  }
  if(ids.size()!=128||LabFilterCatalogue.append(new String[][]{{"base"}}).length!=129) throw new AssertionError("catalogue");
  if(!LabFilterCatalogue.withinBudget(0,48L*1024*1024)||LabFilterCatalogue.withinBudget(1,48L*1024*1024)) throw new AssertionError("storage budget");
  System.out.println("128 optional list definitions, manual activation, uniqueness and storage cap passed");
 }
}
