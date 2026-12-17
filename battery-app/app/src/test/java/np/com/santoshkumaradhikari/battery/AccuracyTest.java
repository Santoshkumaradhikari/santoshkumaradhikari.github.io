package np.com.santoshkumaradhikari.battery;

import static org.junit.Assert.*;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;
import org.junit.Test;

/**
 * Accuracy checks against a simulated battery with a known true capacity.
 * The simulated phone reports integer %, noisy current, a CHARGE_COUNTER, and in some tests
 * the "wrong" unit or sign, the way real phones do.
 */
public class AccuracyTest {

    /** Simulates charging a battery of trueMah from startPct to endPct; returns the meter. */
    static SessionMeter simulateCharge(double trueMah, double startPct, double endPct, long stepMs,
                                       Calibrator cal, boolean milliUnit, boolean flipped, double noise, long seed,
                                       long gapAtMs) {
        Random rnd = new Random(seed);
        SessionMeter m = new SessionMeter(true);
        double soc = startPct / 100.0 * trueMah; // mAh in battery
        long t = 0;
        while (soc / trueMah * 100 < endPct) {
            double pct = soc / trueMah * 100;
            double ma = pct < 80 ? 2500 : 2500 * (1 - (pct - 80) / 22.0); // CC then taper
            double measured = ma * (1 + noise * rnd.nextGaussian());
            long raw = Math.round((milliUnit ? measured : measured * 1000) * (flipped ? -1 : 1));
            cal.observe(raw, true, false);
            long counter = Math.round(soc * 1000); // µAh, the fuel gauge's own view
            boolean skip = gapAtMs > 0 && t > gapAtMs && t < gapAtMs + 10 * 60_000;
            if (!skip) m.add(t, (int) Math.floor(pct), cal.toMilliAmps(raw, true), counter, 4000, 30);
            soc += ma * stepMs / 3_600_000.0;
            t += stepMs;
        }
        return m;
    }

    static Calibrator learnedNormal() {
        Calibrator c = new Calibrator();
        for (int i = 0; i < 50; i++) c.observe(-300_000, false, true); // a µA phone, discharging
        return c;
    }

    @Test public void coulombCapacityWithin1Percent() {
        Calibrator cal = learnedNormal();
        SessionMeter m = simulateCharge(4500, 20.3, 95, 10_000, cal, false, false, 0.05, 1, 0);
        double cap = m.capacityCoulomb();
        assertFalse(Double.isNaN(cap));
        assertEquals(4500, cap, 45); // ±1 %
        assertEquals(4500, m.capacityCounter(), 45);
    }

    @Test public void edgeToEdgeBeatsNaivePercent() {
        Calibrator cal = learnedNormal();
        // Start at 30.99 %: a naive (end-start) span would be off by almost a full percent.
        SessionMeter m = simulateCharge(5000, 30.99, 50.2, 10_000, cal, false, false, 0.0, 2, 0);
        double cap = m.capacityCoulomb();
        assertEquals(5000, cap, 50); // ±1 % even on a short 19 % span
        double naive = m.totalMah * 100.0 / (m.lastLevel - m.startLevel);
        assertTrue("naive estimate should be worse", Math.abs(naive - 5000) > Math.abs(cap - 5000));
    }

    @Test public void detectsMilliampPhone() {
        Calibrator cal = new Calibrator();
        // Long charge in mA; magnitude never exceeds 30 000 → probable mA after enough samples.
        SessionMeter m = simulateCharge(4000, 10, 95, 10_000, cal, true, false, 0.03, 3, 0);
        assertEquals(Calibrator.UNIT_MILLI, cal.unit);
        // first samples were read with the µA guess; fresh session after learning is exact:
        SessionMeter m2 = simulateCharge(4000, 10, 95, 10_000, cal, true, false, 0.03, 4, 0);
        assertEquals(4000, m2.capacityCoulomb(), 40);
        assertNotNull(m);
    }

    @Test public void counterRateConfirmsUnit() {
        Calibrator cal = new Calibrator();
        cal.observeCounterRate(1500, 1_500_000); // raw 1500 while counter says 1.5 A → mA phone
        assertEquals(Calibrator.UNIT_MILLI, cal.unit);
        assertEquals(Calibrator.BY_COUNTER, cal.unitBy);
        cal.observe(2_000_000, true, false); // a big reading must not overrule counter evidence
        assertEquals(Calibrator.UNIT_MILLI, cal.unit);
    }

    @Test public void correctsFlippedSign() {
        Calibrator cal = new Calibrator();
        for (int i = 0; i < 20; i++) cal.observe(-2_000_000, true, false);  // negative while charging
        for (int i = 0; i < 20; i++) cal.observe(400_000, false, true);     // positive while unplugged
        assertEquals(Calibrator.SIGN_FLIPPED, cal.sign());
        assertEquals(2000, cal.toMilliAmps(-2_000_000, true), 0.01);
        SessionMeter m = simulateCharge(4500, 15, 90, 10_000, cal, false, true, 0.05, 5, 0);
        assertEquals(4500, m.capacityCoulomb(), 45);
    }

    @Test public void absoluteMagnitudePhone() {
        Calibrator cal = new Calibrator();
        for (int i = 0; i < 20; i++) cal.observe(2_000_000, true, false);
        for (int i = 0; i < 20; i++) cal.observe(400_000, false, true);
        assertEquals(Calibrator.SIGN_ABS_POS, cal.sign());
        assertEquals(-400, cal.toMilliAmps(400_000, false), 0.01);
    }

    @Test public void gapClosesSegmentButStaysAccurate() {
        Calibrator cal = learnedNormal();
        SessionMeter m = simulateCharge(4500, 10, 95, 10_000, cal, false, false, 0.05, 6, 40 * 60_000L);
        assertTrue(m.gapMs >= 10 * 60_000L);
        assertEquals(4500, m.capacityCoulomb(), 45);
    }

    @Test public void shortSessionIsNotUsed() {
        Calibrator cal = learnedNormal();
        SessionMeter m = simulateCharge(4500, 50, 60, 10_000, cal, false, false, 0.05, 7, 0);
        assertTrue(Double.isNaN(m.capacityCoulomb()));
    }

    @Test public void oneSidedEvidenceDoesNotFlipCharging() {
        // Emulator-like phone: positive magnitude both ways. Unplugged data alone must not make charging negative.
        Calibrator cal = new Calibrator();
        for (int i = 0; i < 20; i++) cal.observe(900_000, false, true);
        assertFalse(cal.confident());
        assertEquals(900, cal.toMilliAmps(900_000, true, true), 0.01);
        assertEquals(-900, cal.toMilliAmps(900_000, false, false), 0.01);
        for (int i = 0; i < 20; i++) cal.observe(900_000, true, false);
        assertEquals(Calibrator.SIGN_ABS_POS, cal.sign());
        assertTrue(cal.confident());
        assertEquals(900, cal.toMilliAmps(900_000, true, true), 0.01);
    }

    @Test public void persistenceRoundTrip() {
        Calibrator cal = learnedNormal();
        SessionMeter m = simulateCharge(4500, 20, 70, 10_000, cal, false, false, 0.05, 8, 0);
        SessionMeter r = SessionMeter.load(m.save());
        assertNotNull(r);
        assertEquals(m.capacityCoulomb(), r.capacityCoulomb(), 1e-6);
        Calibrator c2 = Calibrator.load(cal.save());
        assertEquals(cal.sign(), c2.sign());
    }

    @Test public void confidenceLabels() {
        List<CapacityModel.Point> p = new ArrayList<>();
        assertEquals(CapacityModel.LEARNING, CapacityModel.combine(p).confidence);
        p.add(new CapacityModel.Point(4480, 4500, 60));
        assertEquals(CapacityModel.ESTIMATED, CapacityModel.combine(p).confidence);
        p.add(new CapacityModel.Point(4520, 4510, 70));
        p.add(new CapacityModel.Point(4500, 4495, 50));
        CapacityModel.Result r = CapacityModel.combine(p);
        assertEquals(CapacityModel.VERIFIED, r.confidence);
        assertEquals(4500, r.capacityMah, 15);
        p.add(new CapacityModel.Point(3500, 4500, 60)); // a bad session drops it back
        assertEquals(CapacityModel.ESTIMATED, CapacityModel.combine(p).confidence);
    }

    @Test public void repeatedReadingsWithoutGaugeAreNotVerified() {
        List<CapacityModel.Point> p = new ArrayList<>();
        for (int i=0; i<5; i++) p.add(new CapacityModel.Point(4500, Double.NaN, 50));
        assertEquals(CapacityModel.ESTIMATED, CapacityModel.combine(p).confidence);
    }

    @Test public void opposingGaugeErrorsDoNotCancelIntoVerification() {
        List<CapacityModel.Point> p = java.util.Arrays.asList(new CapacityModel.Point(4500,4000,50),
                new CapacityModel.Point(4500,5000,50),new CapacityModel.Point(4500,4500,50));
        assertEquals(CapacityModel.ESTIMATED, CapacityModel.combine(p).confidence);
    }

    @Test public void reverseCounterDoesNotBecomePositiveCharge() {
        SessionMeter m = new SessionMeter(true);
        for (int i=0;i<25;i++) m.add(10000L*i,30+i,1800,2500000-45000L*i,3900,25);
        assertTrue(Double.isNaN(m.capacityCounter()));
    }

    @Test public void missingCounterDoesNotLeaveLastMeasurementAttachedToNewEdge() {
        SessionMeter m = new SessionMeter(true);
        for (int i=0;i<25;i++) m.add(10000L*i,30+i,1800,i<24?1500000+45000L*i:Long.MIN_VALUE,3900,25);
        assertTrue(Double.isNaN(m.capacityCounter()));
    }

    @Test public void signedCurrentDoesNotEraseReverseFlow() {
        SessionMeter m = new SessionMeter(true);
        m.add(0,50,-1000,1000000,3900,28);
        m.add(60000,50,-1000,990000,3900,28);
        assertEquals(-1000.0/60.0,m.totalMah,1e-8);
    }

    @Test public void constantCurrentProjectionRequiresValidInputs() {
        assertEquals(1800000L,CapacityModel.timeToFullMs(90,5000,1000)+0);
        assertEquals(-1,CapacityModel.timeToFullMs(90,Double.NaN,1000));
        assertEquals(-1,CapacityModel.timeToFullMs(90,5000,Double.NaN));
        assertEquals(-1,CapacityModel.timeToFullMs(-1,5000,1000));
    }

}
