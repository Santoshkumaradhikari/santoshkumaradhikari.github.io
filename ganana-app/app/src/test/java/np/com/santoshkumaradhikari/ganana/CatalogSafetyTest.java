package np.com.santoshkumaradhikari.ganana;

import static org.junit.Assert.*;
import static np.com.santoshkumaradhikari.ganana.CatalogTest.run;
import org.junit.BeforeClass;
import org.junit.Test;

public class CatalogSafetyTest {
    @BeforeClass public static void load() throws Exception { CatalogTest.load(); }

    @Test public void egfrNamesAnEstimateAndMatchesCreatinineUnits() {
        Calc.Out x = run("gfr", "scr", 1.0), y = run("gfr", "unit", 1, "scr", 88.4);
        assertEquals("92 mL/min/1.73 m²", x.heroBig);
        assertEquals(x.heroBig, y.heroBig);
        assertEquals("Estimate, not a diagnosis", x.heroSmall);
        assertNotNull(run("gfr", "age", 17).error);
    }

    @Test public void bacNeverOffersClearanceOrTimeToSobriety() {
        Calc.Out x = run("bac", "drinks", 0, "hours", 20);
        assertEquals("0 %", x.heroBig);
        assertEquals("Not a sobriety or driving test", x.heroSmall);
        assertEquals("0.033 %", run("bac").heroBig);
        assertNotNull(run("bac", "kg", 0).error);
        assertNotNull(run("bac", "hours", -1).error);
    }

    @Test public void cdcUnderweightTwinsRangeIsNotNormalWeightRange() {
        assertEquals("22.7–28.1 kg", run("pregweight", "twins", 1, "kg", 42).heroBig);
        assertEquals("16.8–24.5 kg", run("pregweight", "twins", 1).heroBig);
    }
}
