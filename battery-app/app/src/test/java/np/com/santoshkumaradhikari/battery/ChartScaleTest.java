package np.com.santoshkumaradhikari.battery;
import org.junit.Test;
import static org.junit.Assert.*;
public final class ChartScaleTest {
    @Test public void invalidReadingsAreMissing() {
        assertNull(ChartScale.of(new double[]{Double.NaN,Double.POSITIVE_INFINITY}, false));
    }
    @Test public void signedBarsMeetZeroAtItsActualPosition() {
        ChartScale axis = ChartScale.of(new double[]{-4,2,Double.NaN}, true);
        assertEquals(-4,axis.min,0); assertEquals(2,axis.max,0);
        assertEquals(2.0/3,axis.fraction(0),1e-10);
        assertEquals(0,ChartScale.of(new double[]{-4,-1},true).max,0);
    }
    @Test public void flatAndZeroSeriesHaveFiniteScales() {
        assertEquals(.5,ChartScale.of(new double[]{38,38}, false).fraction(38),1e-10);
        assertEquals(0,ChartScale.of(new double[]{0,0},true).fraction(0),0);
    }
    @Test public void spacingUsesElapsedTimeAndRespectsGaps() {
        assertEquals(.05,ChartScale.timeFraction(5_000,0,100_000),1e-10);
        assertTrue(Double.isNaN(ChartScale.timeFraction(5_000,0,0)));
        assertTrue(ChartScale.canConnect(0,60_000));
        assertFalse(ChartScale.canConnect(0,150_001));
        assertFalse(ChartScale.canConnect(20,15));
    }
}
