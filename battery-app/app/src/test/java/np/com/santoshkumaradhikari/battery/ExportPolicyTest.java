package np.com.santoshkumaradhikari.battery;
import java.io.ByteArrayInputStream;
import java.io.IOException;
import org.junit.Test;
import static org.junit.Assert.*;
public final class ExportPolicyTest {
    @Test public void knownTextIsSafeToQuote() {
        assertEquals("\"Charging pad\"", Exporter.q("Charging pad"));
        assertEquals("\"USB, \"\"blue\"\"\"", Exporter.q("USB, \"blue\""));
        assertEquals("", Exporter.q(null));
    }
    @Test public void spreadsheetPrefixesAreKeptAsText() {
        assertEquals("\"'=label\"", Exporter.q("=label"));
        assertEquals("\"'  +label\"", Exporter.q("  +label"));
        assertEquals("\"'\tlabel\"", Exporter.q("\tlabel"));
        assertEquals("\"'＝label\"", Exporter.q("＝label"));
    }
    @Test public void inputIsLimitedBeforeParsing() throws IOException {
        assertArrayEquals(new byte[]{1,2}, Exporter.readLimited(new ByteArrayInputStream(new byte[]{1,2}),2));
        assertThrows(IOException.class, () -> Exporter.readLimited(new ByteArrayInputStream(new byte[]{1,2,3}),2));
        assertThrows(IOException.class, () -> Exporter.readLimited(null,2));
    }
}
