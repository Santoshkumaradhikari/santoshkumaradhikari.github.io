package np.com.santoshkumaradhikari.battery;

import org.junit.Test;
import static org.junit.Assert.*;

public class ChargeDisplayTest {
    @Test public void positivePowerUsesCorrectUnits() {
        assertEquals("+5.49 W",ChargeDisplayValues.watts(ScientificMetrics.watts(1350,4066)));
    }
    @Test public void smallCurrentNeverRoundsToFalseZero() {
        assertEquals("+40.7 mW",ChargeDisplayValues.watts(ScientificMetrics.watts(10,4066)));
    }
    @Test public void zeroAndUnavailableAreDistinguished() {
        assertEquals("0 W (reported)",ChargeDisplayValues.watts(0));
        assertEquals("Unavailable",ChargeDisplayValues.watts(Double.NaN));
        assertEquals("Unavailable",ChargeDisplayValues.watts(Double.POSITIVE_INFINITY));
        assertTrue(ChargeDisplayValues.inconsistentZero(0,250));
        assertFalse(ChargeDisplayValues.inconsistentZero(0,Double.NaN));
        assertFalse(ChargeDisplayValues.inconsistentZero(1,250));
    }
    @Test public void staleSamplesRejected() {
        assertTrue(ChargeDisplayValues.fresh(12000,0));
        assertFalse(ChargeDisplayValues.fresh(12001,0));
        assertFalse(ChargeDisplayValues.fresh(5,6));
        assertFalse(ChargeDisplayValues.fresh(5,-1));
    }
    @Test public void absentAverageNotInvented() {
        Calibrator c=new Calibrator();
        assertTrue(Double.isNaN(ChargeDisplayValues.avgMa(Long.MIN_VALUE,c,true,true)));
        assertEquals(1350,ChargeDisplayValues.avgMa(1350000,c,true,true),.001);
    }
    @Test public void standardSignedReverseFlowRemainsNegative() {
        Calibrator c=new Calibrator();
        for(int i=0;i<20;i++){c.observe(1000000,true,false);c.observe(-500000,false,true);}
        assertEquals(Calibrator.SIGN_NORMAL,c.sign());
        assertEquals(-250,c.toMilliAmps(-250000,true,true),.001);
        assertEquals("-1.02 W",ChargeDisplayValues.watts(ScientificMetrics.watts(-250,4066)));
    }
    @Test public void invalidReadingsCannotPoisonSignLearning() {
        Calibrator c=new Calibrator();
        for(int i=0;i<20;i++)c.observe(-100000000,true,false);
        assertEquals(0,c.samples);
    }
}
