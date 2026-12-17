package np.com.santoshkumaradhikari.ganana;

import static org.junit.Assert.*;

import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Paths;
import java.time.LocalDate;
import java.util.List;

import org.junit.BeforeClass;
import org.junit.Test;

public class PatroTest {
    static Patro p;

    @BeforeClass public static void load() throws Exception {
        p = new Patro(new String(Files.readAllBytes(Paths.get("src/main/assets/patro.txt")), StandardCharsets.UTF_8));
    }

    /** Month lengths 2000-2083 must equal an independent published table, month by month. */
    @Test public void monthLengthsMatchPublishedTable() throws Exception {
        InputStream in = getClass().getClassLoader().getResourceAsStream("bs_reference.csv");
        assertNotNull(in);
        String[] lines = new String(in.readAllBytes(), StandardCharsets.UTF_8).split("\n");
        int years = 0;
        for (String l : lines) {
            if (l.startsWith("#") || l.isBlank()) continue;
            String[] f = l.trim().split(",");
            int y = Integer.parseInt(f[0]);
            for (int m = 1; m <= 12; m++) assertEquals("BS " + y + " month " + m, Integer.parseInt(f[m]), p.monthLength(y, m));
            assertFalse("published year marked as calculated: " + y, p.calculated(y));
            years++;
        }
        assertEquals(84, years);
    }

    private Patro.Festival findFestival(int n, String key) {
        return p.festivalsOn(n).stream().filter(f -> key.equals(f.key)).findFirst().orElseThrow();
    }

    @Test public void gazetteHolidayOverridesAreScopedToTheDateAndEvent() {
        int christmas = p.toN(2083, 9, 10), womens = p.toN(2083, 11, 24);
        assertEquals(LocalDate.of(2026, 12, 25), p.ad(christmas));
        assertEquals(LocalDate.of(2027, 3, 8), p.ad(womens));
        assertTrue(findFestival(christmas, "christmas").officialNationwide);
        assertTrue(findFestival(womens, "womens").officialNationwide);
        assertTrue(p.redDay(christmas));
        assertTrue(p.redDay(womens));
        assertEquals("H", findFestival(p.nOf(LocalDate.of(2025, 12, 25)), "christmas").type);
        assertEquals("H", findFestival(p.nOf(LocalDate.of(2026, 3, 8)), "womens").type);
        assertFalse(findFestival(p.toN(2083, 5, 19), "gaura").holiday());
        assertTrue(p.redDay(p.toN(2083, 5, 19)));
        assertTrue(p.redDay(p.toN(2083, 6, 3)));
        assertTrue(p.redDay(p.toN(2083, 10, 1)));
        assertFalse(p.redDay(p.nOf(LocalDate.of(2026, 12, 28))));
    }

    @Test public void everyYearIsSaneLength() {
        for (int y = p.y0; y <= p.y1; y++) {
            int len = p.yearLength(y);
            assertTrue("BS " + y + " has " + len + " days", len == 365 || len == 366);
            for (int m = 1; m <= 12; m++) assertTrue(p.monthLength(y, m) >= 29 && p.monthLength(y, m) <= 32);
        }
        assertTrue(p.calculated(2084));
    }

    @Test public void knownNewYears() {
        assertEquals(LocalDate.of(1943, 4, 14), p.bsToAd(2000, 1, 1));
        assertEquals(LocalDate.of(2024, 4, 13), p.bsToAd(2081, 1, 1));
        assertEquals(LocalDate.of(2025, 4, 14), p.bsToAd(2082, 1, 1));
        assertEquals(LocalDate.of(2026, 4, 14), p.bsToAd(2083, 1, 1));
    }

    @Test public void roundTripEveryDay() {
        for (int n = 0; n < p.total; n++) {
            int[] b = p.fromN(n);
            assertEquals(n, p.toN(b[0], b[1], b[2]));
            assertEquals(n, p.nOf(p.ad(n)));
        }
        assertEquals(LocalDate.of(2026, 12, 15), p.bsToAd(2083, 8, 29));
        assertArrayEquals(new int[]{2083, 8, 29}, p.adToBs(LocalDate.of(2026, 12, 15)));
        assertEquals(2, p.weekday(p.nOf(LocalDate.of(2026, 12, 15)))); // Tuesday
    }

    @Test(expected = IllegalArgumentException.class) public void rejectsBadDate() { p.toN(2083, 2, 33); }

    @Test public void tithiAndFestivals() {
        int dashami = p.nOf(LocalDate.of(2025, 10, 2));
        assertEquals(10, p.tithi(dashami));
        assertTrue(names(p.festivalsOn(dashami)).contains("dashami"));
        int buddha = p.toN(2083, 1, 18);              // Government list 2083: Buddha Jayanti on Baisakh 18
        assertEquals(15, p.tithi(buddha));
        assertTrue(names(p.festivalsOn(buddha)).contains("buddha"));
        assertTrue(p.redDay(buddha));
        assertEquals("Baisakh Shukla Purnima", p.lunarDate(buddha, false));
    }

    @Test public void nepalSambat() {
        // NS 1146 began on Kartik Shukla Pratipada, 22 Oct 2025 (Mha Puja)
        assertEquals(1146, p.nsYear(p.nOf(LocalDate.of(2025, 10, 22))));
        assertEquals(1145, p.nsYear(p.nOf(LocalDate.of(2025, 10, 21))));
        assertEquals("Nepal Sambat 1146 Kachhala Thwa 1", p.nepalSambat(p.nOf(LocalDate.of(2025, 10, 22)), false));
    }

    @Test public void panchangToday() {
        LocalDate d = LocalDate.of(2026, 12, 15);
        int n = p.nOf(d);
        Astro.Day a = Astro.day(d.toEpochDay(), p.weekday(n), p.tithi(n), Astro.KTM_LAT, Astro.KTM_LON);
        // Kathmandu mid-December: sunrise about 06:50, sunset about 17:10
        assertEquals(6 * 60 + 50, a.sunrise, 8);
        assertEquals(17 * 60 + 10, a.sunset, 8);
        assertTrue(a.tithiEnd > a.sunrise && a.tithiEnd < a.sunrise + 1440);
        assertEquals(7, a.sunRashi); // solar Mangsir = Sun in Vrishchika (sidereal)
    }

    static java.util.Set<String> names(List<Patro.Festival> l) {
        java.util.Set<String> s = new java.util.HashSet<>();
        for (Patro.Festival f : l) s.add(f.key);
        return s;
    }
}
