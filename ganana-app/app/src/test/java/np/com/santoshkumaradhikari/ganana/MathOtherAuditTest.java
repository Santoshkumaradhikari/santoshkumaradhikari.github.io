package np.com.santoshkumaradhikari.ganana;

import static org.junit.Assert.*;
import static np.com.santoshkumaradhikari.ganana.CatalogTest.run;

import org.junit.BeforeClass;
import org.junit.Test;

public class MathOtherAuditTest {
    @BeforeClass public static void load() throws Exception { CatalogTest.load(); }

    @Test public void scientificErrorsAreReportedInsteadOfInfinityOrAStackOverflow() {
        assertNotNull(run("scientific", "x", "1/0").error);
        assertNotNull(run("scientific", "x", "tan(90)").error);
        assertNotNull(run("scientific", "x", "(-2)!").error);
        assertNotNull(run("scientific", "x", "(".repeat(500)).error);
        assertEquals(6, CalcMath.Expr.eval("3!", true), 0);
        assertNotNull(run("rounding", "dp", 2147483647).error);
        assertNotNull(run("rounding", "x", "1e1000000000").error);
    }

    @Test public void validDecayAndSamplingArePreserved() {
        assertEquals("5730", run("halflife", "solve", 1, "h", 0).heroBig);
        assertNotNull(run("halflife", "h", 0).error);
        assertNotNull(run("halflife", "solve", 1, "n", 105).error);
        assertEquals("0", run("halflife", "solve", 2, "n", 100).heroBig);
        assertEquals("385", run("samplesize").heroBig);
        assertEquals("1", run("samplesize", "pop", 1).heroBig);
        assertNotNull(run("samplesize", "p", 101).error);
        assertNotNull(run("confidence", "s", -1).error);
    }

    @Test public void ambiguousTrianglesShowBothActualSolutions() {
        Calc.Out o = run("triangle", "a", 10, "b", 12, "c", 0, "A", 30);
        assertNull(o.error);
        assertTrue(o.heroSmall.contains("solution 1 of 2"));
        double[][] t = CalcMath.ssaSolutions(10,12,0,30,0,0);
        assertEquals(2, t.length);
        assertEquals(36.86989765, t[0][4], 1e-7);
        assertEquals(143.13010235, t[1][4], 1e-7);
        assertNotNull(o.get("Solution 2: area"));
        assertNotNull(run("slope","x2",1,"y2",2).error);
        assertNotNull(run("distance","m",1,"x1",92).error);
        assertEquals("Not unique for coincident or antipodal points",run("distance","m",1,"x1",0,"y1",0,"x2",0,"y2",180).get("Initial bearing"));
    }

    @Test public void signedDurationsAndClockTimesAreDistinct() {
        assertEquals(-1,CalcOther.secs("-0:00:01"));
        assertEquals(CalcOther.BAD_TIME,CalcOther.secs("15 pm"));
        assertEquals(CalcOther.BAD_TIME,CalcOther.secs("9:00:"));
        assertNotNull(run("timecalc","a","-broken").error);
        assertEquals("4:06:15", run("timecalc").heroBig);
        assertEquals("−0:00:01", run("timecalc","a","-0:00:01","b","0").heroBig);
        assertNotNull(run("hours","end","25:00").error);
        assertNotNull(run("timecard","days","9:00, 9:15, 30").error);
        assertNotNull(run("timecard","days","9:00, 16:00, -30").error);
    }

    @Test public void scientificModelsRejectImpossibleInputs() {
        assertNotNull(run("molarity","m",2,"c",0.5,"mass",1).error);
        assertEquals("400.00 mL", run("molarity","m",2,"c",2,"mass",0.5,"vol",100).heroBig);
        assertNotNull(run("density","v",0).error);
        assertNotNull(run("speed","t",0).error);
        assertNotNull(run("parcel","div",0).error);
        assertNotNull(run("heatindex","rh",104).error);
        assertEquals(21.7805556, CalcOther.heatIndex(22, 50), 1e-6);
    }
}
