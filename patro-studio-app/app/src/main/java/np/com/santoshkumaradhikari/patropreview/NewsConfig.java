package np.com.santoshkumaradhikari.patropreview;
import java.util.*;
final class NewsConfig {
 static final String[] SOURCE_IDS={"onlinekhabar","onlinekhabar-en","setopati","nepalitimes","khabarhub","khabarhub-en","nepalnews","nepalnews-en","business360","bizmandu","arthasansar","nepalekhabar","nepalkhabar","kathmandupost","annapurna","risingnepal","gorkhapatra","deshsanchar","news24","imagekhabar"};
 static final String[] SOURCE_NAMES={"OnlineKhabar","OnlineKhabar English","Setopati","Nepali Times","Khabarhub","Khabarhub English","Nepal News","Nepal News English","Business 360","Bizmandu","Arthasansar","Nepal eKhabar","Nepal Khabar","The Kathmandu Post","Annapurna Post","The Rising Nepal","Gorkhapatra","Desh Sanchar","News24 Nepal","Image Khabar"};
 static final String[] CAT_IDS={"general","politics","business","sports","world","local","health","education","technology","culture","travel","environment","society"};
 static final String[] CAT_NAMES={"General / समाचार","Politics / राजनीति","Business & finance / अर्थ","Sports / खेलकुद","World / विश्व","Local & provinces / प्रदेश","Health / स्वास्थ्य","Education / शिक्षा","Technology / प्रविधि","Culture & entertainment / संस्कृति","Travel / पर्यटन","Environment & weather / वातावरण","Society / समाज"};
 static final Object LOCK=new Object();
 static final String PREF="news_alerts";
 static final String DATA="https://raw.githubusercontent.com/Santoshkumaradhikari/santoshkumaradhikari.github.io/patro-news-data/latest.json";
 static Set<String> all(String[] a){return new HashSet<>(Arrays.asList(a));}
 static boolean matches(String source,String category,Set<String> sources,Set<String> cats){return all(SOURCE_IDS).contains(source)&&all(CAT_IDS).contains(category)&&sources.contains(source)&&cats.contains(category);}
 static String name(String id){int i=Arrays.asList(SOURCE_IDS).indexOf(id);return i<0?"Publisher":SOURCE_NAMES[i];}
 static boolean id(String id){return id!=null&&id.matches("[0-9a-f]{24}");}
 static LinkedHashSet<String> remember(List<String> ids,Set<String> old){LinkedHashSet<String> s=new LinkedHashSet<>();for(String v:ids)if(id(v)&&s.size()<3000)s.add(v);for(String v:old)if(id(v)&&s.size()<3000)s.add(v);return s;}
}
