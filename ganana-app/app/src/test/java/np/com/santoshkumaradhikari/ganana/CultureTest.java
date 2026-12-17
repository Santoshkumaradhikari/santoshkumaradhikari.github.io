package np.com.santoshkumaradhikari.ganana;

import static org.junit.Assert.*;

import org.junit.BeforeClass;
import org.junit.Test;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Paths;
import java.util.HashSet;
import java.util.Set;

/** Culture data is consistent with the calendar, and the rashi rules follow the classical counts. */
public class CultureTest {
    static Patro p;

    @BeforeClass public static void load() throws Exception {
        p = new Patro(new String(Files.readAllBytes(Paths.get("src/main/assets/patro.txt")), StandardCharsets.UTF_8));
    }

    @Test public void everyGuideFestivalIsInTheCalendarEveryYear() {
        Set<String> keys = new HashSet<>();
        for (Patro.Festival f : p.festivals) keys.add(f.key);
        Set<String> ids = new HashSet<>();
        int start = p.toN(2083, 1, 1);
        for (Culture.Fest f : Culture.FESTS) {
            assertTrue("duplicate " + f.id, ids.add(f.id));
            for (String k : f.keys) assertTrue(f.id + ": unknown festival key " + k, keys.contains(k));
            int n = CultureTools.next(p, f, start);
            assertTrue(f.id + " not found within a year of 1 Baishakh 2083", n >= start && n < start + 400);
            assertFalse(f.id + " has no days", f.days.length == 0);
        }
        // Dashain 2083: Vijaya Dashami falls in Ashwin or Kartik
        int d = CultureTools.next(p, "dashami", start);
        int m = p.fromN(d)[1];
        assertTrue(m == 6 || m == 7);
    }

    @Test public void chandraBalHouses() {
        assertEquals(1, Culture.house(0, 0));
        assertEquals(3, Culture.house(0, 2));   // Mesha, moon in Mithuna
        assertEquals(12, Culture.house(1, 0));  // Vrishabha, moon in Mesha
        assertEquals(8, Culture.house(11, 6));  // Meena, moon in Tula
        int good = 0;
        for (int h = 1; h <= 12; h++) if (Culture.chandraBal(h)) good++;
        assertEquals(6, good);
        assertFalse(Culture.chandraBal(8));
        assertTrue(Culture.chandraBal(11));
    }

    @Test public void rashiFromName() {
        assertEquals(6, Culture.rashiOfName("राम"));    // रा: Tula
        assertEquals(10, Culture.rashiOfName("सन्तोष")); // bare स = सा: Kumbha
        assertEquals(0, Culture.rashiOfName("लक्ष्मी"));  // bare ल = ला: Mesha
        assertEquals(5, Culture.rashiOfName("पिन्की"));   // पि = पी: Kanya
        assertEquals(1, Culture.rashiOfName("ऊषा"));     // ऊ = उ: Vrishabha
        assertEquals(4, Culture.rashiOfName("मोहन"));    // मो: Simha
        assertEquals(1, Culture.rashiOfName("उमा"));     // उ: Vrishabha
        assertEquals(-1, Culture.rashiOfName("Ram"));
    }

    @Test public void dailyContentIsWellFormed() {
        for (String[] r : Culture.UKHAN) { assertEquals(2, r.length); assertFalse(r[0].isEmpty() || r[1].isEmpty()); }
        for (String[] r : Culture.WORDS) assertEquals(3, r.length);
        int d = 0; for (String[] r : Culture.PROVINCES) d += Integer.parseInt(r[3]);
        assertEquals(77, d);
        assertEquals(8, Culture.PEAKS.length);
        assertEquals(12, Culture.NAMAKSHAR.length);
    }
}
