package np.com.santoshkumaradhikari.patropreview;
import java.util.*;
/** Pure queue rules; durable storage and Android notification dispatch live in NewsJob. */
final class AlertQueue {
 static final int MAX_PENDING=2000, MAX_SEEN=12000, BATCH=5;
 static final class Article {
  final String id,source,category,title;
  Article(String i,String s,String c,String t){id=i;source=s;category=c;title=t;}
  boolean valid(){return NewsConfig.id(id)&&NewsConfig.all(NewsConfig.SOURCE_IDS).contains(source)&&NewsConfig.all(NewsConfig.CAT_IDS).contains(category)&&title!=null&&!title.trim().isEmpty()&&title.length()<=220;}
 }
 final LinkedHashSet<String> seen=new LinkedHashSet<>();
 final LinkedHashMap<String,Article> pending=new LinkedHashMap<>();
 boolean baseline;int deferred;
 AlertQueue(boolean initial,Collection<String> prior,Collection<Article> queue){
  baseline=initial;for(String id:prior)if(NewsConfig.id(id)&&seen.size()<MAX_SEEN)seen.add(id);
  for(Article a:queue)if(a.valid()&&pending.size()<MAX_PENDING){pending.putIfAbsent(a.id,a);seen.add(a.id);}
 }
 void ingest(List<Article> articles,Set<String> healthy,Set<String> sources,Set<String> categories,boolean fresh){
  if(!fresh)return;
  deferred=0;boolean found=false;Set<String> local=new HashSet<>();List<Article> reversed=new ArrayList<>(articles);Collections.reverse(reversed);
  for(Article a:reversed){
   if(!a.valid()||!healthy.contains(a.source)||!local.add(a.id))continue;found=true;
   if(baseline&&!seen.contains(a.id)&&NewsConfig.matches(a.source,a.category,sources,categories)){
    if(!pending.containsKey(a.id)&&pending.size()>=MAX_PENDING){deferred++;continue;}
    pending.putIfAbsent(a.id,a);
   }
   // Keep newest observed IDs at the end; never consume an overflowed alert.
   seen.remove(a.id);seen.add(a.id);
  }
  if(found)baseline=true;
  Iterator<String> i=seen.iterator();while(seen.size()>MAX_SEEN&&i.hasNext()){String id=i.next();if(!pending.containsKey(id))i.remove();}
 }
 List<Article> next(boolean summary){List<Article> out=new ArrayList<>();for(Article a:pending.values()){if(!summary&&out.size()>=BATCH)break;out.add(a);}return out;}
 void acknowledged(Collection<Article> delivered){for(Article a:delivered)pending.remove(a.id);}
}
