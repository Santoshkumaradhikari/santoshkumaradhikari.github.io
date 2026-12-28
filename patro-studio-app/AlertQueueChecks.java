package np.com.santoshkumaradhikari.patropreview;
import java.util.*;
public class AlertQueueChecks {
 static int checks;
 static void ok(boolean b){if(!b)throw new AssertionError("Check "+checks);checks++;}
 static AlertQueue.Article article(int i){return new AlertQueue.Article(String.format("%024x",i),"onlinekhabar","sports","Headline "+i);}
 public static void main(String[] args){
  Set<String> healthy=Set.of("onlinekhabar"),cats=Set.of("sports"),src=healthy;
  AlertQueue q=new AlertQueue(false,List.of(),List.of());
  q.ingest(List.of(article(1)),healthy,src,cats,false);ok(!q.baseline);ok(q.seen.isEmpty());
  q.ingest(List.of(article(1)),Set.of(),src,cats,true);ok(!q.baseline);
  q.ingest(List.of(article(1)),healthy,src,cats,true);ok(q.baseline);ok(q.pending.isEmpty());ok(q.seen.contains(article(1).id));
  List<AlertQueue.Article> a=new ArrayList<>();for(int i=2;i<102;i++)a.add(article(i));
  q.ingest(a,healthy,src,cats,true);ok(q.pending.size()==100);ok(q.next(false).size()==5);
  q.ingest(a,healthy,src,cats,true);ok(q.pending.size()==100);
  // A restart and unsuccessful notification must retain every unacknowledged item.
  q=new AlertQueue(q.baseline,q.seen,q.pending.values());ok(q.pending.size()==100);ok(q.next(false).size()==5);
  List<AlertQueue.Article> first=q.next(false);q.acknowledged(first.subList(0,2));ok(q.pending.size()==98);
  q=new AlertQueue(q.baseline,q.seen,q.pending.values());ok(q.pending.size()==98);q.ingest(a,healthy,src,cats,false);ok(q.pending.size()==98);
  q.ingest(a,healthy,src,cats,true);ok(q.pending.size()==98);
  q.acknowledged(q.next(true));ok(q.pending.isEmpty());
  List<AlertQueue.Article> big=new ArrayList<>();for(int i=102;i<2202;i++)big.add(article(i));
  q.ingest(big,healthy,src,cats,true);ok(q.pending.size()==2000);ok(q.deferred==100);
  q.acknowledged(q.next(true));q.ingest(big,healthy,src,cats,true);ok(q.pending.size()==100);ok(q.deferred==0);
  q.acknowledged(q.next(true));q.ingest(List.of(article(9999)),healthy,src,Set.of("world"),true);ok(q.pending.isEmpty());
  q.ingest(List.of(article(10000)),Set.of(),src,cats,true);ok(!q.seen.contains(article(10000).id));
  q.ingest(List.of(article(10000)),healthy,src,cats,true);ok(q.pending.size()==1);
  System.out.println(checks+" durable queue checks passed");
 }
}
