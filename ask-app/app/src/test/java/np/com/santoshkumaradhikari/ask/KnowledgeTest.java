package np.com.santoshkumaradhikari.ask;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import org.json.JSONArray;
import org.json.JSONObject;
import org.junit.BeforeClass;
import org.junit.Test;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Paths;
import java.time.LocalDate;

public class KnowledgeTest {
    static Knowledge k;
    static NepaliDate nd;

    static String asset(String n) throws Exception {
        return new String(Files.readAllBytes(Paths.get("src/main/assets", n)), StandardCharsets.UTF_8);
    }

    @BeforeClass public static void load() throws Exception {
        nd = new NepaliDate(new JSONObject(asset("patro.json")));
        k = new Knowledge(new JSONArray(asset("facts.json")), new JSONArray(asset("glossary.json")), nd);
    }

    static String a(String q) { Knowledge.Hit h = k.answer(q); return h == null ? null : h.text; }
    static String src(String q) { Knowledge.Hit h = k.answer(q); return h == null ? null : h.source; }

    @Test public void maths() {
        assertEquals("2 + 3 * 4 = 14", a("2 + 3 * 4"));
        assertTrue(a("what is 15% of 2400").endsWith("= 360"));
        assertTrue(a("sqrt(144)").endsWith("= 12"));
        assertTrue(a("(10+5)/3").endsWith("= 5"));
        assertTrue(a("2^10").endsWith("= 1,024"));
        assertTrue(a("१२ + ८").endsWith("= 20"));
        assertTrue(a("30 c to f").contains("86 °F"));
        assertTrue(a("5 km to miles").contains("3.106856 miles"));
        assertTrue(a("1 ropani to sq ft").contains("5,475.8"));
        assertTrue(a("how many aana in a ropani").contains("16 aana"));
        assertTrue(a("2 tola to g").contains("23.3276 g"));
        assertTrue(a("what percent is 50 of 200").contains("25%"));
        assertNull(Calc.answer("2024"));               // a bare number is not maths
        assertTrue(a("is 2024 a leap year").startsWith("Yes"));
        assertTrue(a("is 1900 a leap year").startsWith("No"));
    }

    @Test public void dates() {
        // Known New Year days: 1 Baisakh 2081 = 13 April 2024, 1 Baisakh 2082 = 14 April 2025.
        assertEquals(LocalDate.of(2024, 4, 13), nd.nToAd(nd.bsToN(2081, 1, 1)));
        assertEquals(LocalDate.of(2025, 4, 14), nd.nToAd(nd.bsToN(2082, 1, 1)));
        int[] b = nd.nToBs(nd.adToN(LocalDate.of(2025, 4, 14)));
        assertEquals(2082, b[0]); assertEquals(1, b[1]); assertEquals(1, b[2]);
        assertTrue(a("2081-01-01 in AD").contains("13 April 2024"));
        assertTrue(a("2025-04-14 in bs").contains("Baisakh 1, 2082 BS"));
        assertTrue(a("14 april 2025 in nepali date").contains("2082"));
        assertTrue(a("today's nepali date").startsWith("Today in Nepal"));
        assertEquals("Nepali Patro", src("aaja ko gate"));
        assertEquals("Nepali Patro", src("आजको मिति"));
        assertTrue(a("what time is it in nepal").contains("UTC+5:45"));
        String d = a("when is dashain");
        assertNotNull(d);
        assertTrue(d, d.contains("Dashain Tika"));
        assertTrue(a("tihar kahile").contains("Laxmi Puja"));
        assertTrue(a("दशैं कहिले हो").contains("Dashain"));
    }

    @Test public void facts() {
        assertTrue(a("What is the capital of Nepal?").contains("Kathmandu"));
        assertTrue(a("how many provinces are there in nepal").contains("Koshi"));
        assertTrue(a("capital of gandaki province").contains("Pokhara"));
        assertTrue(a("नेपालको राजधानी").contains("काठमाडौं"));
        assertTrue(a("how tall is mount everest").contains("8,848.86"));
        assertTrue(a("namaste").startsWith("Namaste"));
        assertTrue(a("police number nepal").contains("100"));
        assertTrue(a("How many planets are there?").contains("Neptune"));
    }

    @Test public void glossary() {
        assertEquals("Investor's Canon glossary", src("what is EPS"));
        assertNotNull(a("define book value"));
        assertNotNull(a("ipo meaning"));
        assertTrue(a("what is nepse index").startsWith("NEPSE index"));
    }

    @Test public void staysQuietWhenUnsure() {
        // These must go to the offline AI or online, never to a wrong built-in answer.
        assertNull(a("write a poem about the himalayas"));
        assertNull(a("how do I make momo"));
        assertNull(a("who is the prime minister of nepal"));
        assertNull(a("explain photosynthesis in simple words"));
        assertNull(a("what is the capital of france"));
        assertNull(a("why is the sky blue"));
        assertNull(a("compare nabil bank and nic asia for long term investment"));
        assertNull(a("help me write a leave application"));
    }

    @Test public void liveQuestionsGoOnline() {
        assertTrue(MainActivity.needsLive("latest news in nepal"));
        assertTrue(MainActivity.needsLive("gold price today"));
        assertTrue(MainActivity.needsLive("आजको समाचार"));
        assertTrue(MainActivity.needsLive("weather in pokhara"));
        assertFalse(MainActivity.needsLive("what is the capital of nepal"));
        assertFalse(MainActivity.needsLive("explain photosynthesis"));
    }
}
