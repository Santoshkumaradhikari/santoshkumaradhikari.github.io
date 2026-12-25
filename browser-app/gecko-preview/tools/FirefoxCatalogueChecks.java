package np.com.santoshkumaradhikari.browser.gecko;
import java.util.HashSet;
final class FirefoxCatalogueChecks {
  static int n;
  static void check(boolean ok){if(!ok)throw new AssertionError("case "+(n+1));n++;}
  public static void main(String[] args){
    check(FirefoxCatalogue.ENTRIES.length==21);
    HashSet<String> ids=new HashSet<>(), slugs=new HashSet<>();
    int enabled=0;
    for(FirefoxCatalogue.Entry e:FirefoxCatalogue.ENTRIES){
      check(ids.add(e.guid));check(slugs.add(e.slug));
      check(e.listing().startsWith("https://addons.mozilla.org/en-US/android/addon/"));
      check(e.api().startsWith("https://addons.mozilla.org/api/v5/addons/addon/"));
      if(e.installable)enabled++;
    }
    check(enabled==20);check(FirefoxCatalogue.search("UBLOCK").size()==1);
    check(FirefoxCatalogue.search("privacy").size()>2);check(FirefoxCatalogue.search("none987654").isEmpty());
    check(FirefoxCatalogue.search(" ").size()==21);
    check(!FirefoxCatalogue.search("foxyproxy").get(0).installable);
    check(FirefoxCatalogue.packageUrl("https://addons.mozilla.org/firefox/downloads/file/123/a-1.2.xpi"));
    for(String u:new String[]{"http://addons.mozilla.org/firefox/downloads/file/123/a.xpi","https://evil.com/firefox/downloads/file/1/a.xpi","https://addons.mozilla.org.evil.com/firefox/downloads/file/123/a.xpi","https://addons.mozilla.org@evil.com/firefox/downloads/file/123/a.xpi","https://addons.mozilla.org/firefox/downloads/file/123/../a.xpi","https://addons.mozilla.org/firefox/downloads/file/1/a.xpi?x=1","file:///a.xpi"}) check(!FirefoxCatalogue.packageUrl(u));
    check(FirefoxCatalogue.supports162("128.0","*"));check(FirefoxCatalogue.supports162("162.0","162.*"));
    check(!FirefoxCatalogue.supports162("163.0","*"));check(!FirefoxCatalogue.supports162("128","161.*"));
    check(!FirefoxCatalogue.supports162("x","*"));check(!FirefoxCatalogue.supports162("128",""));check(!FirefoxCatalogue.supports162(null,"*"));
    check(FirefoxCatalogue.proxyPermission(new String[]{"tabs","proxy"}));check(!FirefoxCatalogue.proxyPermission(new String[]{"privacy","tabs"}));
    check(FirefoxCatalogue.optionsUrl("moz-extension://abcd-1234/","moz-extension://abcd-1234/options.html"));
    check(!FirefoxCatalogue.optionsUrl("moz-extension://abcd-1234/","https://example.com/options.html"));
    check(!FirefoxCatalogue.optionsUrl("moz-extension://abcd-1234/","moz-extension://abcd-5678/options.html"));
    check(!FirefoxCatalogue.optionsUrl("https://example.com/","https://example.com/options.html"));
    for(FirefoxCatalogue.Entry e:FirefoxCatalogue.ENTRIES){check(e.rank>=1&&e.rank<=5);check(e.label().contains(FirefoxCatalogue.rankLabel(e.rank)));check(!FirefoxCatalogue.advice(e).isEmpty());}
    check(FirefoxCatalogue.ranked("",FirefoxCatalogue.GROUPS[0],0).size()==21);
    check(FirefoxCatalogue.ranked("","Ads & trackers",0).size()==5);
    check(FirefoxCatalogue.ranked("","Ads & trackers",1).size()==2);
    check(FirefoxCatalogue.ranked("ublock","Ads & trackers",1).size()==1);
    check(FirefoxCatalogue.ranked("ublock","Video",0).isEmpty());
    check(FirefoxCatalogue.ranked("","Privacy & security",5).size()==1);
    check(!FirefoxCatalogue.ranked("","Privacy & security",5).get(0).installable);
    for(String group:FirefoxCatalogue.GROUPS) {
      if(group.equals(FirefoxCatalogue.GROUPS[0])) continue;
      int last=0;for(FirefoxCatalogue.Entry e:FirefoxCatalogue.ranked("",group,0)){check(e.rank>=last);last=e.rank;}
    }
    System.out.println("PASS "+n+" Firefox catalogue and safety checks");
  }
}
