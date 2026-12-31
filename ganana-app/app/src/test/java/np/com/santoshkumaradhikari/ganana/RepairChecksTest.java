package np.com.santoshkumaradhikari.ganana;
import java.util.*;
public class RepairChecksTest {
 @org.junit.Test public void regression(){main(new String[0]);}
 static int n;
 static void ok(boolean b){n++;if(!b)throw new AssertionError("case "+n);}
 static void expectBad(String q){boolean bad=false;try{CalcMath.Expr.eval(q,true);}catch(IllegalArgumentException e){bad=true;}ok(bad);}
 static Calc find(String id){for(Calc c:Catalog.all())if(c.id.equals(id))return c;throw new AssertionError(id);}
 static Calc.Out run(String id,Calc.V v){Calc.Out o=new Calc.Out();find(id).fn.run(v,o);return o;}
 public static void main(String[] args){
    ok(CalcMath.det(new double[][]{{1e6,0},{0,1e6}})==1e12);
    ok(CalcMath.det(new double[][]{{1e-13,0},{0,1}})==1e-13);
    double[][] iv=CalcMath.inverse(new double[][]{{1e-13,0},{0,1}});
    ok(iv!=null&&iv[0][0]==1e13);
    ok(CalcMath.inverse(new double[][]{{1,2},{2,4}})==null);
    double[][] flat={{1,2,3},{4,5,6},{7,8,9}},tenths={{0.1,0.2},{0.3,0.6}};
    ok(CalcMath.det(flat)==0);ok(CalcMath.inverse(flat)==null);ok(CalcMath.det(tenths)==0);ok(CalcMath.inverse(tenths)==null);
    ok(Math.abs(CalcMath.det(new double[][]{{1,2},{3,4}})+2)<1e-12);ok(CalcMath.inverse(new double[][]{{1,2},{3,4}})!=null);
    ok(!CalcMath.mText(new double[][]{{1e15}}).contains("922337"));
    expectBad("9007199254740993-9007199254740992");
    expectBad("1e-300*1e-300");expectBad("1/0");expectBad("0^0");
    ok(CalcMath.Expr.eval("-2^2",true)==-4);
    Calc.Out o=run("permcomb",new Calc.V().set("n",5.5).set("r",2));ok(o.error!=null);
    o=run("random",new Calc.V().set("min",1).set("max",200).set("n",200).pick("rep",1));ok(o.error==null);
    Set<String> drawn=new HashSet<>(Arrays.asList(o.heroBig.split(", ")));
    ok(drawn.size()==200); for(String x:drawn)ok(Integer.parseInt(x)>=1&&Integer.parseInt(x)<=200);
    ok(run("random",new Calc.V().set("min",-1e30).set("max",1e30).set("n",100)).error!=null);
    ok(run("random",new Calc.V().set("min",1).set("max",2).set("n",3).pick("rep",1)).error!=null);
    ok(run("retire",new Calc.V().set("age",30).set("rage",60).set("life",-1e9).set("ret",8).set("infl",6).set("need",50000)).error!=null);   // hung before 0.4.5
    ok(run("retire",new Calc.V().set("age",30).set("rage",60).set("life",85).set("ret",8).set("infl",6).set("need",50000)).error==null);
    ok(run("pythagoras",new Calc.V().set("a",3)).error!=null);
    System.out.println(n+" Ganana repair checks passed");
 }
}
