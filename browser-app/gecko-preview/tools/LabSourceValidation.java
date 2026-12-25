package np.com.santoshkumaradhikari.browser.gecko;
import java.io.*; import java.util.*;
public final class LabSourceValidation {
 public static void main(String[] args) throws Exception {
  File dir=new File(args[0]); int n=0;
  for(File f:Objects.requireNonNull(dir.listFiles((d,name)->name.endsWith(".txt")))) {
   String id=f.getName().replaceFirst("[.]txt$","");
   String[] l=Shields.list(id);if(l==null||!LabFilterCatalogue.extra(l))throw new AssertionError(id);
   if(f.length()>Shields.limit(id))throw new AssertionError(id+" exceeds limit");
   boolean abp=l[4].equals("abp");
   if(!Shields.validList(new FileInputStream(f),abp,LabFilterCatalogue.minRules(l)))throw new AssertionError(id+" rejected by production validator");
   if(!abp){int count=Shields.read(new FileInputStream(f),new Shields.Fp(),null);if(count<25)throw new AssertionError(id+" too few accepted domains");}
   n++;
  }
  if(n!=40)throw new AssertionError("expected 40 sources: "+n);
  System.out.println("Production Java list validator passed for "+n+" freshly downloaded sources");
 }
}
