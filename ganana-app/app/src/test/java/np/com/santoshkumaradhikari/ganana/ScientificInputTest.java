package np.com.santoshkumaradhikari.ganana;

import static org.junit.Assert.*;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Paths;
import org.junit.Test;

public class ScientificInputTest {
    @Test public void listParserNeverSilentlyDropsMistypedValues() {
        assertArrayEquals(new double[] {1.5, -2, 3}, Calc.nums("१.५, -2; 3"), 0);
        assertThrows(NumberFormatException.class, () -> Calc.nums("2, mistyped, 8"));
        assertThrows(NumberFormatException.class, () -> Calc.nums("2 NaN 8"));
        assertThrows(NumberFormatException.class, () -> Calc.nums("1e999 8"));
    }

    @Test public void shiftsRespectWholeNumberInputsAndCalendarBounds() throws Exception {
        Patro p = new Patro(new String(Files.readAllBytes(Paths.get("src/main/assets/patro.txt")), StandardCharsets.UTF_8));
        int start = p.toN(2083, 1, 10);
        assertEquals(p.toN(2083, 2, 11), DateCalcTool.shift(p, start, 1, 0, 1, 1));
        assertEquals(p.toN(2083, 1, 9), DateCalcTool.shift(p, start, -1, 0, 0, 1));
        assertEquals(-1, DateCalcTool.shift(p, 0, -1, 0, 0, 1));
        assertEquals(-1, DateCalcTool.shift(p, start, 1, Integer.MAX_VALUE, 0, 1));
        assertFalse(DateCalcTool.validOffset(0.5));
        assertFalse(DateCalcTool.validOffset(Double.NaN));
    }
    @Test public void unreasonableFinanceTermsAreRejectedBeforeLoops() {
        for (String id : new String[]{"rentvsbuy", "bond", "k401", "college", "retire"}) {
            Calc c = Catalog.get(id);
            Calc.V v = new Calc.V();
            for (Calc.In in : c.ins) {
                if (in.type == Calc.NUM) v.set(in.key, Double.parseDouble(in.def));
                if (in.type == Calc.CHOICE) v.pick(in.key, Integer.parseInt(in.def));
            }
            v.set("rentvsbuy".equals(id) ? "stay" : "college".equals(id) ? "study" : "retire".equals(id) ? "life" : "years", 100_000_000);
            Calc.Out out = new Calc.Out();
            c.fn.run(v, out);
            assertNotNull(id, out.error);
        }
    }

}
