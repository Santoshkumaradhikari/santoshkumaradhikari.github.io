package np.com.santoshkumaradhikari.patropreview;
import java.util.*;
import java.io.*;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
public class PublisherFeedChecks {
 static int checks;static void ok(boolean b){if(!b)throw new AssertionError("Check "+checks);checks++;}
 static byte[] bytes(String x){return x.getBytes(StandardCharsets.UTF_8);}
 public static void main(String[] args)throws Exception{
  long now=Instant.parse("2026-12-28T12:00:00Z").toEpochMilli();
  PublisherFeeds.Source src=PublisherFeeds.source("onlinekhabar");
  ok(PublisherFeeds.SOURCES.size()==20);
  ok(PublisherFeeds.safe("https://www.onlinekhabar.com/story?utm_source=x&a=1#x",src).equals("https://www.onlinekhabar.com/story?a=1"));
  for(String s:new String[]{"https://www.onlinekhabar.com.evil.test/story","https://evil.test/story","https://user@www.onlinekhabar.com/story","https://www.onlinekhabar.com:555/story","https://www.onlinekhabar.com/"})ok(PublisherFeeds.safe(s,src)==null);
  String item="<item><title>Football headline</title><link>https://www.onlinekhabar.com/sport/1</link><pubDate>Mon, 28 Dec 2026 11:30:00 GMT</pubDate></item>";
  List<PublisherFeeds.Story> stories=PublisherFeeds.rss(bytes("<rss><channel>"+item+item+"</channel></rss>"),src,now,Map.of());
  ok(stories.size()==1);ok(stories.get(0).topic.equals("sports"));ok(stories.get(0).dated);
  String a="<feed xmlns=\"http://www.w3.org/2005/Atom\"><entry><title>News</title><link href=\"https://www.onlinekhabar.com/news/1\"/><updated>2026-12-28T10:00:00Z</updated></entry></feed>";
  ok(PublisherFeeds.rss(bytes(a),src,now,Map.of()).size()==1);
  String undated="<rss><channel><item><title>One</title><link>https://www.onlinekhabar.com/news/2</link></item></channel></rss>";
  List<PublisherFeeds.Story> first=PublisherFeeds.rss(bytes(undated),src,now,Map.of());ok(!first.get(0).dated);
  ok(PublisherFeeds.rss(bytes(undated),src,now+100000,Map.of(first.get(0).url,first.get(0))).get(0).time==now);
  for(byte[] bad:new byte[][]{bytes("<!DOCTYPE rss [<!ENTITY x SYSTEM 'file:///etc/passwd'>]><rss/>"),"<rss/>".getBytes(StandardCharsets.UTF_16),new byte[PublisherFeeds.MAX_BYTES+1]}){try{PublisherFeeds.rss(bad,src,now,Map.of());throw new AssertionError("unsafe feed accepted");}catch(IOException expected){checks++;}}
  System.out.println(checks+" direct publisher fallback checks passed");
 }
}
