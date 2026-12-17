package np.com.santoshkumaradhikari.budbridge;
import org.junit.Test;
import static org.junit.Assert.*;
public final class ControlGeometryTest {
    @Test public void onlyHitInsideSegmentStrip() {
        assertEquals(-1, ControlGeometry.segment(-1,200,4));
        assertEquals(-1, ControlGeometry.segment(201,200,4));
        assertEquals(-1, ControlGeometry.segment(0,0,4));
        assertEquals(-1, ControlGeometry.segment(Float.NaN,200,4));
        assertEquals(0, ControlGeometry.segment(0,200,4));
        assertEquals(2, ControlGeometry.segment(100,200,4));
        assertEquals(3, ControlGeometry.segment(200,200,4));
    }
    @Test public void clampValidSlidersAndRejectCollapsedTrack() {
        assertEquals(0, ControlGeometry.percent(-10,100,14));
        assertEquals(50, ControlGeometry.percent(50,100,14));
        assertEquals(100, ControlGeometry.percent(120,100,14));
        assertEquals(-1, ControlGeometry.percent(14,28,14));
        assertEquals(-1, ControlGeometry.percent(Float.POSITIVE_INFINITY,100,14));
    }
}
