package np.com.santoshkumaradhikari.patropreview;

import java.io.*;
import java.net.*;
import java.nio.charset.StandardCharsets;
import java.time.*;
import java.time.format.*;
import java.util.*;
import java.util.regex.*;
import javax.xml.parsers.*;
import org.xml.sax.*;
import org.xml.sax.helpers.DefaultHandler;

/** Reads headlines and links from publishers' own feeds, by the same rules as the website's news page. No article text or pictures. No Android here, so it is tested on its own. */
final class PublisherFeeds {
    static final int MAX_BYTES=2_500_000,PER_SOURCE=42;
    static final long AGE=5*86_400_000L;
    static final class Source{final String id,name,home,feed,lang,kind;Source(String[] s){id=s[0];name=s[1];home=s[2];feed=s[3];lang=s[4];kind=s[5];}}
    /** Dated is false when the publisher gave no time, and time is then when the headline was first seen. */
    static final class Story{final String source,title,url,lang,topic;final long time;final boolean dated;
        Story(String source,String title,String url,String lang,String topic,long time,boolean dated){this.source=source;this.title=title;this.url=url;this.lang=lang;this.topic=topic;this.time=time;this.dated=dated;}}
    // The same list as patro/news/sources.json on the website
    private static final String[][] TABLE={
        {"onlinekhabar","OnlineKhabar","https://www.onlinekhabar.com/","https://www.onlinekhabar.com/feed","ne","general"},
        {"onlinekhabar-en","OnlineKhabar English","https://english.onlinekhabar.com/","https://english.onlinekhabar.com/feed","en","general"},
        {"setopati","Setopati","https://www.setopati.com/","https://www.setopati.com/feed","ne","general"},
        {"nepalitimes","Nepali Times","https://nepalitimes.com/","https://nepalitimes.com/feed/","en","general"},
        {"khabarhub","Khabarhub","https://khabarhub.com/","https://khabarhub.com/feed/","ne","general"},
        {"khabarhub-en","Khabarhub English","https://english.khabarhub.com/","https://english.khabarhub.com/feed/","en","general"},
        {"nepalnews","Nepal News","https://nepalnews.com/","https://nepalnews.com/feed/","ne","general"},
        {"nepalnews-en","Nepal News English","https://english.nepalnews.com/","https://english.nepalnews.com/feed/","en","general"},
        {"business360","Business 360","https://www.b360nepal.com/","https://www.b360nepal.com/feed","en","business"},
        {"bizmandu","Bizmandu","https://bizmandu.com/","https://bizmandu.com/feed","ne","business"},
        {"arthasansar","Arthasansar","https://arthasansar.com/","https://arthasansar.com/feed","ne","business"},
        {"nepalekhabar","Nepal eKhabar","https://nepalekhabar.com/","https://nepalekhabar.com/feed","en","general"},
        {"nepalkhabar","Nepal Khabar","https://nepalkhabar.com/","https://nepalkhabar.com/rss/","ne","general"},
        {"kathmandupost","The Kathmandu Post","https://kathmandupost.com/","https://kathmandupost.com/rss","en","general"},
        {"annapurna","Annapurna Post","https://annapurnapost.com/","https://annapurnapost.com/rss/","ne","general"},
        {"risingnepal","The Rising Nepal","https://risingnepaldaily.com/","https://risingnepaldaily.com/rss","en","general"},
        {"gorkhapatra","Gorkhapatra","https://gorkhapatraonline.com/","https://gorkhapatraonline.com/rss","ne","general"},
        {"deshsanchar","Desh Sanchar","https://deshsanchar.com/","https://deshsanchar.com/feed/","ne","general"},
        {"news24","News24 Nepal","https://news24nepal.com/","https://www.news24nepal.com/feed","ne","general"},
        {"imagekhabar","Image Khabar","https://www.imagekhabar.com/","https://www.imagekhabar.com/feed/","ne","general"}};
    static final List<Source> SOURCES=new ArrayList<>();
    static{for(String[] s:TABLE)SOURCES.add(new Source(s));}
    static Source source(String id){for(Source s:SOURCES)if(s.id.equals(id))return s;return null;}

    static final String[] TOPICS={"general","politics","business","sports","world","local","health","education","technology","culture","travel","environment","society"};
    static final String[] TOPIC_NAMES={"General","Politics","Business","Sports","World","Local","Health","Education","Technology","Culture","Travel","Environment","Society"};
    private static final String[] WORDS={null,"politic|government|parliament|election|राजनीति|सरकार|संसद|निर्वाचन|मन्त्री|दल","econom|business|money|financ|market|share|trade|capital|bank|अर्थ|बिजनेस|व्यापार|बजार|सेयर|बैंक|वित्त",
        "sport|football|cricket|volleyball|खेलकुद|क्रिकेट|फुटबल|भलिबल","world|international|global|विदेश|विश्व|अन्तर्राष्ट्रिय","province|provincial|district|municipal|local|प्रदेश|स्थानीय|जिल्ला|पालिका",
        "health|medical|medicine|स्वास्थ्य|चिकित्सा|अस्पताल","education|school|university|शिक्षा|विद्यालय|विश्वविद्यालय","tech|science|digital|प्रविधि|विज्ञान|डिजिटल|सूचना प्रविधि",
        "culture|heritage|festival|\\barts?\\b|entertainment|lifestyle|संस्कृति|चाडपर्व|जात्रा|मनोरञ्जन|कला|सिनेमा","tourism|travel|destinations|aviation|पर्यटन|यात्रा|हवाई",
        "environment|climate|weather|disaster|वातावरण|जलवायु|मौसम|विपद्","society|community|crime|समाज|समुदाय|अपराध"};
    private static final Pattern[] MARKS=new Pattern[WORDS.length];
    static{for(int i=1;i<WORDS.length;i++)MARKS[i]=Pattern.compile(WORDS[i],Pattern.CASE_INSENSITIVE|Pattern.UNICODE_CASE);}
    static String topic(String title,String tags,String url,Source s){
        String path="";try{path=URLDecoder.decode(new URI(url).getRawPath(),"UTF-8").replace('-',' ');}catch(URISyntaxException|UnsupportedEncodingException|IllegalArgumentException|NullPointerException ignored){}
        for(String in:new String[]{tags+" "+path,title})for(int i=1;i<MARKS.length;i++)if(MARKS[i].matcher(in).find())return TOPICS[i];
        return s.kind.equals("business")?"business":"general";
    }

    static String host(String url){
        try{String h=new URI(url.trim()).getHost();h=h==null?"":h.toLowerCase(Locale.ROOT);return h.startsWith("www.")?h.substring(4):h;}catch(URISyntaxException e){return "";}
    }
    /** Whether an address is on the publisher's own site and safe to open. */
    static boolean theirs(String url,Source s){
        try{URI u=new URI(url.trim());return "https".equalsIgnoreCase(u.getScheme())&&u.getUserInfo()==null&&(u.getPort()==-1||u.getPort()==443)&&!host(url).isEmpty()&&(host(url).equals(host(s.home))||host(url).equals(host(s.feed)));}
        catch(URISyntaxException e){return false;}
    }
    /** A story's address without tracking parts, or null when it does not lead to the publisher. */
    static String safe(String link,Source s){
        if(link==null)return null;String u=link.trim();if(u.length()>1500)return null;
        if(u.regionMatches(true,0,"http://",0,7))u="https://"+u.substring(7).replaceFirst("^([^/:]+):80(?=/)","$1");
        int hash=u.indexOf('#');if(hash>=0)u=u.substring(0,hash);
        StringBuilder made=new StringBuilder();
        // Addresses often hold Nepali letters as they are
        for(int i=0;i<u.length();){int c=u.codePointAt(i);i+=Character.charCount(c);if(c>126||c<=32||"\"<>\\^`{|}".indexOf(c)>=0)for(byte b:new String(Character.toChars(c)).getBytes(StandardCharsets.UTF_8))made.append(String.format(Locale.ROOT,"%%%02X",b&255));else made.appendCodePoint(c);}
        u=made.toString();if(!theirs(u,s))return null;
        try{
            URI a=new URI(u);if(a.getRawPath()==null||a.getRawPath().isEmpty()||a.getRawPath().equals("/"))return null;
            StringBuilder q=new StringBuilder();
            if(a.getRawQuery()!=null)for(String part:a.getRawQuery().split("&")){String k=part.split("=",2)[0].toLowerCase(Locale.ROOT);try{k=URLDecoder.decode(k,"UTF-8");}catch(Exception ignored){}if(part.isEmpty()||k.startsWith("utm_")||k.equals("fbclid")||k.equals("gclid"))continue;q.append(q.length()==0?'?':'&').append(part);}
            return "https://"+a.getHost().toLowerCase(Locale.ROOT)+a.getRawPath()+q;
        }catch(URISyntaxException e){return null;}
    }
    /** The time a publisher gave, or -1. A time that cannot be right is never guessed at. */
    static long date(String v,long now){
        if(v==null||v.trim().isEmpty())return -1;long t=-1;v=v.trim();
        try{t=ZonedDateTime.parse(v,DateTimeFormatter.RFC_1123_DATE_TIME).toInstant().toEpochMilli();}
        catch(DateTimeException e){try{t=OffsetDateTime.parse(v).toInstant().toEpochMilli();}catch(DateTimeException x){return -1;}}
        return t>now+20*60_000L||t<946_684_800_000L?-1:t;
    }
    private static final Map<String,String> NAMED=new HashMap<>();
    static{String[] n={"amp","&","lt","<","gt",">","quot","\"","apos","'","nbsp"," ","ndash","–","mdash","—","lsquo","‘","rsquo","’","ldquo","“","rdquo","”","hellip","…"};for(int i=0;i<n.length;i+=2)NAMED.put(n[i],n[i+1]);}
    private static final Pattern CODE=Pattern.compile("&(#x?[0-9a-fA-F]{1,6}|[a-zA-Z]{2,8});");
    private static String open(String s){
        Matcher m=CODE.matcher(s);StringBuffer out=new StringBuffer();
        while(m.find()){
            String c=m.group(1),to=NAMED.get(c);
            if(c.charAt(0)=='#')try{int n=c.charAt(1)=='x'||c.charAt(1)=='X'?Integer.parseInt(c.substring(2),16):Integer.parseInt(c.substring(1));to=Character.isValidCodePoint(n)&&n>=32?new String(Character.toChars(n)):"";}catch(NumberFormatException e){to="";}
            m.appendReplacement(out,Matcher.quoteReplacement(to==null?m.group():to));
        }
        m.appendTail(out);return out.toString();
    }
    static String plain(String v,int limit){
        if(v==null)return "";String s=open(open(v).replaceAll("<[^>]{0,2000}>"," ")).replaceAll("[\\s\\u00a0\\p{Cc}]+"," ").trim();
        if(s.length()<=limit)return s;int end=limit;if(end>0&&Character.isHighSurrogate(s.charAt(end-1)))end--;return s.substring(0,end);
    }

    /** Headlines in one feed. Anything already known by its address keeps the time it was first seen. */
    static List<Story> rss(byte[] blob,Source s,long now,Map<String,Story> known) throws IOException{
        if(blob.length>MAX_BYTES)throw new IOException("Feed too large");for(byte b:blob)if(b==0)throw new IOException("Unsupported XML encoding");
        String head=new String(blob,StandardCharsets.ISO_8859_1).toUpperCase(Locale.ROOT);
        if(head.contains("<!DOCTYPE")||head.contains("<!ENTITY"))throw new IOException("Not accepted");
        int at=0;while(at<blob.length&&(blob[at]<=32||(blob[at]&255)==0xEF||(blob[at]&255)==0xBB||(blob[at]&255)==0xBF))at++;
        List<Story> out=new ArrayList<>();Set<String> seen=new HashSet<>();
        try{
            SAXParserFactory.newInstance().newSAXParser().parse(new InputSource(new ByteArrayInputStream(blob,at,blob.length-at)),new DefaultHandler(){
                @Override public InputSource resolveEntity(String publicId,String systemId) throws SAXException {throw new SAXException("External entity refused");}
                private int depth,item=-1;private String title,link,date;private final StringBuilder tags=new StringBuilder(),text=new StringBuilder();
                private String name(String q){int c=q.lastIndexOf(':');return c<0?q:q.substring(c+1);}
                @Override public void startElement(String u,String l,String q,Attributes a){
                    depth++;text.setLength(0);String n=name(q);
                    if(item<0&&(n.equals("item")||n.equals("entry"))){item=depth;title=link=date=null;tags.setLength(0);}
                    else if(depth==item+1&&item>0){
                        if(n.equals("link")&&a.getValue("href")!=null&&(a.getValue("rel")==null||a.getValue("rel").equals("alternate"))&&link==null)link=a.getValue("href");
                        if(n.equals("category")&&a.getValue("term")!=null)tags.append(' ').append(a.getValue("term"));
                    }
                }
                @Override public void characters(char[] c,int from,int n){if(item>0&&text.length()<20_000)text.append(c,from,n);}
                @Override public void endElement(String u,String l,String q){
                    String n=name(q),v=text.toString().trim();text.setLength(0);
                    if(item>0&&depth==item+1&&!v.isEmpty())switch(n){
                        case "title":if(title==null)title=v;break;
                        case "link":link=v;break;
                        case "pubDate":case "published":date=v;break;
                        case "updated":case "date":if(date==null)date=v;break;
                        case "category":if(tags.length()<600)tags.append(' ').append(plain(v,65));break;
                        default:break;
                    }
                    if(depth==item){item=-1;add();}
                    depth--;
                }
                private void add(){
                    String t=plain(title,220),url=safe(link,s);if(t.isEmpty()||url==null||out.size()>=PER_SOURCE||!seen.add(url))return;
                    long when=date(date,now);if(when>0&&when<now-AGE)return;
                    Story old=known.get(url);out.add(new Story(s.id,t,url,s.lang,topic(t,tags.toString(),url,s),when>0?when:old!=null?old.time:now-out.size()*1000L,when>0));      // new ones stay in the publisher's order
                }
            });
        }catch(SAXException|ParserConfigurationException e){throw new IOException("Not a feed",e);}
        return out;
    }
    /** All stories once each, newest first, without those over five days old. Later lists win. */
    @SafeVarargs static List<Story> merge(long now,Collection<Story>... lists){
        Map<String,Story> by=new HashMap<>();for(Collection<Story> l:lists)for(Story s:l)if(s.time>=now-AGE)by.put(s.url,s);
        List<Story> out=new ArrayList<>(by.values());out.sort((a,b)->a.time!=b.time?Long.compare(b.time,a.time):a.url.compareTo(b.url));return out;
    }
    /** The newest few, with no more than two from one publisher. */
    static List<Story> mix(List<Story> from,int max){
        List<Story> out=new ArrayList<>();Map<String,Integer> n=new HashMap<>();
        for(Story s:from){if(out.size()>=max)break;int c=n.merge(s.source,1,Integer::sum);if(c<=2)out.add(s);}
        return out;
    }
    static String ago(long then,long now){
        long m=Math.max(0,(now-then)/60_000);
        return m<1?"just now":m<60?m+" min ago":m<1440?m/60+(m<120?" hour ago":" hours ago"):m/1440+(m<2880?" day ago":" days ago");
    }
    private PublisherFeeds(){}
}
