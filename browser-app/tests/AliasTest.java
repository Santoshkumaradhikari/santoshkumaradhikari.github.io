package np.com.santoshkumaradhikari.browser;
import java.io.*;
class AliasTest {
 public static void main(String[] args) throws Exception {
  String file=args[0];
  if (!Shields.validList(new FileInputStream(file),true)) throw new AssertionError("rejected");
  Shields.Fp domains=new Shields.Fp();
  Filters rules=new Filters();
  int count=Shields.read(new FileInputStream(file),domains,rules);
  String host="clickmail.stubhub.com", url="https://"+host+"/x";
  if (count<10000 || rules.check(url,host,"stubhub.com",false,Filters.IMAGE)!=1
     ||rules.check(url,host,"stubhub.com",false,Filters.SCRIPT)!=1
     ||rules.check(url,host,"stubhub.com",false,Filters.MEDIA)!=0) throw new AssertionError();
  System.out.println("Brave alias list valid, parsed domain lines "+count+", network rules "+rules.network);
 }
}
