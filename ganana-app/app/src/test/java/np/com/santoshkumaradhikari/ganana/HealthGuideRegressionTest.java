package np.com.santoshkumaradhikari.ganana;

import static org.junit.Assert.*;
import static np.com.santoshkumaradhikari.ganana.CatalogTest.run;

import org.junit.BeforeClass;
import org.junit.Test;

public class HealthGuideRegressionTest {
    @BeforeClass public static void initialise() throws Exception { CatalogTest.load(); }

    @Test public void hydrationUsesPopulationReferenceNotAnExercisePrescription() {
        assertEquals("3.7 L/day", run("water").heroBig);
        assertEquals("2.7 L/day", run("water", "reference", 1).heroBig);
        assertEquals("About 2.2 L", run("water", "reference", 1).get("From drinks in reference data"));
    }

    private static Calc.Out runWithPeriod(String id, int day) {
        Calc calc = Catalog.get(id);
        Calc.V inputs = CatalogTest.defaults(calc).pick("lmp", day);
        Calc.Out out = new Calc.Out();
        calc.fn.run(inputs, out);
        return out;
    }

    @Test public void fertilityWindowHasSixDaysEndingOnModelledOvulation() {
        Patro p = CatalogTest.p;
        int day = p.nOf(java.time.LocalDate.of(2026, 4, 1));
        String want = Patro.adText(p.ad(day + 9)) + " – " + Patro.adText(p.ad(day + 14));
        assertEquals(want, runWithPeriod("ovulation", day).get("Cycle 1 fertile window"));
        assertEquals(want, runWithPeriod("conception", day).get("Fertile window"));
        assertNotNull(run("ovulation", "luteal", 40).error);
        assertNotNull(run("period", "len", 0).error);
        assertNotNull(run("duedate", "m", 4, "ud", 7).error);
    }

    @Test public void noWeightLossPromiseAndInvalidHealthInputsDoNotShowAnswers() {
        assertNull(run("calorie").get("Lose 0.5 kg a week"));
        assertNotNull(run("calorie", "age", 10).error);
        assertNotNull(run("heartzones", "rest", 190).error);
        assertNotNull(run("pregweight", "kg", 0).error);
        assertNotNull(run("onerep", "reps", 5.5).error);
        assertNotNull(run("bodytype", "hip", 0).error);
    }

    @Test public void guideIdsMatchAllHealthCalculators() throws Exception {
        java.util.Set<String> expected = new java.util.HashSet<>();
        java.util.Set<String> guide = new java.util.HashSet<>();
        for (Calc c : Catalog.all()) if (Catalog.HEALTH.equals(c.cat)) expected.add(c.id);
        for (String line : java.nio.file.Files.readAllLines(java.nio.file.Paths.get("src/main/assets/ganana_guides_health.tsv"))) {
            String[] cols = line.split("\t", -1);
            assertEquals(4, cols.length);
            assertTrue(guide.add(cols[0]));
            for (String col : cols) assertFalse(col.isBlank());
        }
        assertEquals(expected, guide);
    }
}
