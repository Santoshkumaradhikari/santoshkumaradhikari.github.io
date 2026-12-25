package np.com.santoshkumaradhikari.flights;
import java.net.URI;
import java.util.Locale;
import java.util.Set;
import java.util.Arrays;
import java.util.HashSet;
import java.util.Collections;
final class LiveUrls {
 static final Set<String> HOSTS=Collections.unmodifiableSet(new HashSet<>(Arrays.asList("flights.booking.com","www.google.com","www.google.co.uk","www.skyscanner.net","www.kayak.co.uk","www.momondo.co.uk","uk.trip.com","www.expedia.co.uk","santoshkumaradhikari.com.np")));
 static boolean allowed(String url){try{if(url==null||url.length()>4096)return false;URI u=new URI(url);String host=u.getHost();if(!"https".equalsIgnoreCase(u.getScheme())||host==null||u.getUserInfo()!=null||(u.getPort()!=-1&&u.getPort()!=443)||!HOSTS.contains(host.toLowerCase(Locale.ROOT)))return false;if(host.equalsIgnoreCase("santoshkumaradhikari.com.np"))return "/flights/live-search.html".equals(u.getPath());if(host.equalsIgnoreCase("www.google.com")||host.equalsIgnoreCase("www.google.co.uk")){String p=u.getPath();return p!=null&&(p.equals("/travel/flights")||p.startsWith("/travel/flights/")||p.equals("/travel")||p.startsWith("/travel/"));}return true;}catch(Exception e){return false;}}
 static boolean externalHttps(String url){try{if(url==null||url.length()>4096)return false;URI u=new URI(url);return "https".equalsIgnoreCase(u.getScheme())&&u.getHost()!=null&&u.getUserInfo()==null&&(u.getPort()==-1||u.getPort()==443);}catch(Exception e){return false;}}
}
