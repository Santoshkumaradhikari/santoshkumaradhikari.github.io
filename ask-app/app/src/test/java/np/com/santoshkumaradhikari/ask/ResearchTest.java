package np.com.santoshkumaradhikari.ask;
import org.junit.Test;
import static org.junit.Assert.*;
import java.util.Arrays;

public class ResearchTest {
    @Test public void configuredRoutesOnly(){
        assertEquals(Arrays.asList("gemini","groq","router"),FreeRouting.order(true,true,true,true,true));
        assertEquals(Arrays.asList("groq"),FreeRouting.order(false,true,true,true,false));
        assertEquals(Arrays.asList("custom"),FreeRouting.order(false,false,false,true,true));
        assertTrue(FreeRouting.order(false,false,false,false,true).isEmpty());
        for(int x:new int[]{401,402,403,404,408,429,500,503})assertTrue(FreeRouting.retryable(x));
        for(int x:new int[]{200,400,405,422,451})assertFalse(FreeRouting.retryable(x));
        assertTrue(FreeRouting.refusal("SAFETY"));assertTrue(FreeRouting.refusal("content_filter"));
        assertEquals("openrouter/free",FreeRouting.ROUTER_MODEL);
    }
    static String visual(String type,String fields){return "{\"type\":\""+type+"\",\"title\":\"Example\",\"note\":\"Hypothetical data\","+fields+"}";}
    static void rejects(String json){try{ResearchVisual.parse(json);fail("Accepted malformed data");}catch(Exception expected){}}
    @Test public void charts()throws Exception{
        ResearchVisual p=ResearchVisual.parse(visual("pie","\"labels\":[\"A\",\"B\"],\"values\":[1,3]"));
        assertEquals(4,p.total(),0);assertEquals(.75,p.values.get(1)/p.total(),0);
        assertEquals(-3,ResearchVisual.parse(visual("bar","\"labels\":[\"A\",\"B\"],\"values\":[-3,4]")).values.get(0),0);
        rejects(visual("pie","\"labels\":[\"A\",\"B\"],\"values\":[-1,3]"));
        rejects(visual("pie","\"labels\":[\"A\",\"B\"],\"values\":[0,0]"));
        rejects(visual("line","\"labels\":[\"A\",\"B\"],\"values\":[1]"));
        rejects(visual("bar","\"labels\":[\"A\",\"B\"],\"values\":[\"1\",3]"));
        rejects(visual("bar","\"labels\":[\"A\",\"B\"],\"values\":[1e200,3]"));
    }
    @Test public void tableMapAndDiagram()throws Exception{
        assertEquals("2",ResearchVisual.parse(visual("table","\"columns\":[\"A\",\"B\"],\"rows\":[[\"x\",2]]")).rows.get(0).get(1));
        rejects(visual("table","\"columns\":[\"A\",\"B\"],\"rows\":[[\"x\"]]"));
        assertEquals(27.7,ResearchVisual.parse(visual("map","\"points\":[{\"label\":\"Kathmandu\",\"lat\":27.7,\"lon\":85.3}]")).lats.get(0),0);
        rejects(visual("map","\"points\":[{\"label\":\"X\",\"lat\":91,\"lon\":0}]"));
        rejects(visual("map","\"points\":[{\"label\":\"X\",\"lat\":0,\"lon\":181}]"));
        assertEquals(2,ResearchVisual.parse(visual("diagram","\"labels\":[\"Question\",\"Evidence\"]")).labels.size());
        rejects(visual("html","\"html\":\"<script>alert(1)</script>\""));
    }
    @Test public void fences() {
        String good="```nepal-visual\n"+visual("line","\"labels\":[\"A\",\"B\"],\"values\":[1,3]")+"\n```\n";
        assertEquals(2,ResearchVisual.extract("Intro\n"+good+good+good).size());
        assertTrue(ResearchVisual.plain("Intro\n"+good).contains("Intro"));
        assertTrue(ResearchVisual.plain("Intro\n```nepal-visual\n{}\n```").contains("could not be validated"));
    }
}
